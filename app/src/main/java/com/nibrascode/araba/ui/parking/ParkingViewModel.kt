package com.nibrascode.araba.ui.parking

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.location.GeoPoint
import com.nibrascode.araba.core.location.ParkingGeoMath
import com.nibrascode.araba.core.location.ParkingLocationHelper
import com.nibrascode.araba.core.model.ParkingSpot
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.notifications.ParkingTimerScheduler
import com.nibrascode.araba.core.scanner.SmartScannerManager
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.repository.ParkingRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ParkingUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val savedSpot: ParkingSpot? = null,
  val currentUserLocation: GeoPoint? = null,
  val compassAzimuthDeg: Float = 0f,
  val distanceMeters: Double? = null,
  val arrowRotationDeg: Float? = null,
  val isFetchingGps: Boolean = false,
  val hasLocationPermission: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ParkingViewModel @Inject constructor(
  @ApplicationContext private val appContext: Context,
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  private val parkingRepository: ParkingRepository,
  private val locationHelper: ParkingLocationHelper,
  private val timerScheduler: ParkingTimerScheduler,
  private val privateImageStorage: PrivateImageStorage,
  private val scannerManager: SmartScannerManager,
) : ViewModel() {

  private val currentLocationFlow = MutableStateFlow<GeoPoint?>(null)
  private val isFetchingGps = MutableStateFlow(false)
  private val permissionState = MutableStateFlow(locationHelper.hasLocationPermission())

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { vehicles, prefs ->
    vehicles.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: vehicles.firstOrNull { it.isPrimary }
      ?: vehicles.firstOrNull()
  }

  private val savedSpotFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(null) else parkingRepository.observeLatestForVehicle(v.id)
  }

  private val compassFlow = locationHelper.observeCompassAzimuth().catch { emit(0f) }

  val uiState: StateFlow<ParkingUiState> = combine(
    activeVehicleFlow,
    savedSpotFlow,
    currentLocationFlow,
    compassFlow,
    isFetchingGps,
    permissionState,
  ) { flows ->
    val vehicle = flows[0] as Vehicle?
    val spot = flows[1] as ParkingSpot?
    val userLoc = flows[2] as GeoPoint?
    val azimuth = flows[3] as Float
    val fetching = flows[4] as Boolean
    val hasPerm = flows[5] as Boolean

    val dist = if (userLoc != null && spot?.latitude != null && spot.longitude != null) {
      ParkingGeoMath.distanceMeters(userLoc.latitude, userLoc.longitude, spot.latitude, spot.longitude)
    } else null

    val arrow = if (userLoc != null && spot?.latitude != null && spot.longitude != null) {
      val bearing = ParkingGeoMath.bearingDegrees(userLoc.latitude, userLoc.longitude, spot.latitude, spot.longitude)
      ParkingGeoMath.relativeArrowAngle(bearing, azimuth)
    } else null

    ParkingUiState(
      isLoading = false,
      activeVehicle = vehicle,
      savedSpot = spot,
      currentUserLocation = userLoc,
      compassAzimuthDeg = azimuth,
      distanceMeters = dist,
      arrowRotationDeg = arrow,
      isFetchingGps = fetching,
      hasLocationPermission = hasPerm,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ParkingUiState())

  fun refreshPermissionState() {
    permissionState.value = locationHelper.hasLocationPermission()
  }

  fun captureCurrentGps(onComplete: (GeoPoint?) -> Unit = {}) {
    permissionState.value = locationHelper.hasLocationPermission()
    viewModelScope.launch {
      isFetchingGps.value = true
      val loc = locationHelper.fetchCurrentLocation()
      currentLocationFlow.value = loc
      isFetchingGps.value = false
      onComplete(loc)
    }
  }

  fun createTempPhotoUri(): Uri = scannerManager.createTempCameraUri("parking_spot")

  fun saveParkingSpot(
    zoneOrFloor: String,
    meterMinutes: Int?,
    notes: String,
    photoUri: Uri?,
    existingPhotoPath: String?,
    latitude: Double?,
    longitude: Double?,
    onSaved: () -> Unit,
  ) {
    val vehicle = uiState.value.activeVehicle ?: return
    viewModelScope.launch {
      val copiedPhoto = photoUri?.let { privateImageStorage.copyFromUri(it) } ?: existingPhotoPath
      val now = System.currentTimeMillis()
      val expiresAt = meterMinutes?.takeIf { it > 0 }?.let { now + it * 60_000L }
      val spot = ParkingSpot(
        vehicleId = vehicle.id,
        parkedAtMillis = now,
        latitude = latitude,
        longitude = longitude,
        zoneOrFloor = zoneOrFloor.trim(),
        meterExpiresAtMillis = expiresAt,
        reminderSent = false,
        photoPath = copiedPhoto,
        notes = notes.trim(),
      )
      parkingRepository.saveSpot(spot)
      if (expiresAt != null) {
        timerScheduler.scheduleMeterAlert(appContext, vehicle.id, expiresAt)
      } else {
        timerScheduler.cancelMeterAlert(appContext, vehicle.id)
      }
      onSaved()
    }
  }

  fun extendMeter(extraMinutes: Int = 30, onExtended: () -> Unit = {}) {
    val vehicle = uiState.value.activeVehicle ?: return
    val currentSpot = uiState.value.savedSpot ?: return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val baseTime = maxOf(currentSpot.meterExpiresAtMillis ?: now, now)
      val newExpiresAt = baseTime + extraMinutes * 60_000L
      parkingRepository.saveSpot(
        currentSpot.copy(
          meterExpiresAtMillis = newExpiresAt,
          reminderSent = false,
        ),
      )
      timerScheduler.scheduleMeterAlert(appContext, vehicle.id, newExpiresAt)
      onExtended()
    }
  }

  fun clearSpot(onCleared: () -> Unit) {
    val vehicle = uiState.value.activeVehicle ?: return
    viewModelScope.launch {
      parkingRepository.clearVehicleSpot(vehicle.id)
      timerScheduler.cancelMeterAlert(appContext, vehicle.id)
      onCleared()
    }
  }
}
