package com.nibrascode.araba.ui.trips

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.location.LiveTripRecorder
import com.nibrascode.araba.core.model.ChecklistRun
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.LiveTripState
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.TripCalculator
import com.nibrascode.araba.data.calculator.TripSummary
import com.nibrascode.araba.data.repository.ChecklistRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.TripRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.roundToInt

data class TripUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val trips: List<TripLog> = emptyList(),
  val checklistRuns: List<ChecklistRun> = emptyList(),
  val fuelLogs: List<FuelLog> = emptyList(),
  val summary: TripSummary = TripSummary(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TripViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val tripRepository: TripRepository,
  private val checklistRepository: ChecklistRepository,
  private val fuelRepository: FuelRepository,
  private val liveTripRecorder: LiveTripRecorder,
) : ViewModel() {

  val liveTripState: StateFlow<LiveTripState> = liveTripRecorder.state

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val tripsFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else tripRepository.observeForVehicle(v.id)
  }

  private val checklistFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else checklistRepository.observeForVehicle(v.id)
  }

  private val fuelFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else fuelRepository.observeForVehicle(v.id)
  }

  val uiState: StateFlow<TripUiState> = combine(
    activeVehicleFlow,
    tripsFlow,
    checklistFlow,
    fuelFlow,
  ) { vehicle, trips, checks, fuelLogs ->
    TripUiState(
      isLoading = false,
      activeVehicle = vehicle,
      trips = trips,
      checklistRuns = checks,
      fuelLogs = fuelLogs,
      summary = TripCalculator.summarize(trips, fuelLogs),
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TripUiState())

  fun refreshLocationPermission() {
    liveTripRecorder.refreshPermissionState()
  }

  fun startLiveTrip(vehicleId: Long): Boolean = liveTripRecorder.start(vehicleId)

  fun pauseLiveTrip() {
    liveTripRecorder.pause()
  }

  fun resumeLiveTrip() {
    liveTripRecorder.resume()
  }

  fun discardLiveTrip() {
    liveTripRecorder.discard()
  }

  fun currentLiveElapsedMillis(): Long = liveTripRecorder.currentElapsedMillis()

  fun finishAndSaveLiveTrip(
    title: String,
    tripType: TripType,
    notes: String,
  ) {
    val snap = liveTripRecorder.state.value
    val targetVehicleId = snap.vehicleId ?: uiState.value.activeVehicle?.id ?: return
    val elapsedMs = liveTripRecorder.currentElapsedMillis()
    val distanceKm = (snap.distanceMeters / 1000.0).roundToInt().coerceAtLeast(0)
    val now = System.currentTimeMillis()
    val startMillis = snap.startedAtMillis ?: (now - elapsedMs)
    liveTripRecorder.discard()

    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val vehicle = vehicleRepository.getVehicle(targetVehicleId)
      val startOdo = vehicle?.currentOdometerKm
      val endOdo = startOdo?.plus(distanceKm)
      tripRepository.saveTrip(
        TripLog(
          vehicleId = targetVehicleId,
          title = title.trim().ifBlank { "GPS Trip" },
          tripType = tripType,
          startDateMillis = startMillis,
          endDateMillis = now,
          startOdometerKm = startOdo,
          endOdometerKm = endOdo,
          distanceKm = distanceKm,
          fuelUsedLiters = null,
          extraCosts = 0.0,
          currency = currency,
          notes = notes.trim(),
        ),
      )
      if (vehicle != null && endOdo != null && endOdo > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(targetVehicleId, endOdo)
      }
    }
  }

  fun addTrip(
    vehicleId: Long,
    title: String,
    tripType: TripType,
    startOdoKm: Int?,
    endOdoKm: Int?,
    distanceKm: Int,
    fuelUsedLiters: Double?,
    extraCosts: Double,
    notes: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val now = System.currentTimeMillis()
      tripRepository.saveTrip(
        TripLog(
          vehicleId = vehicleId,
          title = title.trim(),
          tripType = tripType,
          startDateMillis = now,
          endDateMillis = now,
          startOdometerKm = startOdoKm,
          endOdometerKm = endOdoKm,
          distanceKm = distanceKm,
          fuelUsedLiters = fuelUsedLiters,
          extraCosts = extraCosts,
          currency = currency,
          notes = notes.trim(),
        ),
      )
      val vehicle = vehicleRepository.getVehicle(vehicleId)
      if (vehicle != null && endOdoKm != null && endOdoKm > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(vehicleId, endOdoKm)
      }
    }
  }

  fun deleteTrip(id: Long) {
    viewModelScope.launch { tripRepository.deleteTrip(id) }
  }

  fun saveChecklistRun(vehicleId: Long, odometerKm: Int, checkedKeys: Set<String>, notes: String) {
    viewModelScope.launch {
      checklistRepository.saveRun(
        ChecklistRun(
          vehicleId = vehicleId,
          completedAtMillis = System.currentTimeMillis(),
          odometerKm = odometerKm,
          checkedKeys = checkedKeys,
          totalCount = TripCalculator.checklistItemKeys.size,
          notes = notes.trim(),
        ),
      )
    }
  }

  fun deleteChecklistRun(id: Long) {
    viewModelScope.launch { checklistRepository.deleteRun(id) }
  }

  fun exportTripsCsv(uri: Uri, onComplete: (Boolean) -> Unit) {
    val state = uiState.value
    viewModelScope.launch {
      val prefs = preferencesRepository.preferences.first()
      val ok = withContext(Dispatchers.IO) {
        runCatching {
          val sb = StringBuilder()
          sb.appendLine("Date,Title,Type,DistanceKm,FuelLiters,ExtraCosts,Currency,Notes")
          state.trips.forEach { t ->
            val date = FormattingUtils.formatDate(t.startDateMillis, prefs.language, prefs.numeralStyle)
            sb.append("\"$date\",")
            sb.append("\"${t.title.replace("\"", "\"\"")}\",")
            sb.append("${t.tripType.key},")
            sb.append("${t.distanceKm},")
            sb.append("${t.fuelUsedLiters ?: ""},")
            sb.append("${t.extraCosts},")
            sb.append("${t.currency.code},")
            sb.appendLine("\"${t.notes.replace("\"", "\"\"")}\"")
          }
          context.contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) } != null
        }.getOrDefault(false)
      }
      onComplete(ok)
    }
  }
}
