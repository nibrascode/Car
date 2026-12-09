package com.nibrascode.araba.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.nibrascode.araba.core.model.LiveTripState
import com.nibrascode.araba.core.model.LiveTripStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveTripRecorder @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val _state = MutableStateFlow(
    LiveTripState(hasLocationPermission = hasLocationPermission()),
  )
  val state: StateFlow<LiveTripState> = _state.asStateFlow()

  private var locationManager: LocationManager? = null
  private var activeListener: LocationListener? = null
  private var lastAcceptedLocation: Location? = null

  fun hasLocationPermission(): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun refreshPermissionState() {
    _state.update { it.copy(hasLocationPermission = hasLocationPermission()) }
  }

  fun start(vehicleId: Long): Boolean {
    val perm = hasLocationPermission()
    refreshPermissionState()
    if (!perm) return false

    stopUpdatesOnly()
    lastAcceptedLocation = null
    val now = System.currentTimeMillis()
    _state.value = LiveTripState(
      status = LiveTripStatus.RECORDING,
      vehicleId = vehicleId,
      startedAtMillis = now,
      accumulatedElapsedMillis = 0L,
      lastResumedAtMillis = now,
      distanceMeters = 0.0,
      currentSpeedKmh = 0.0,
      avgSpeedKmh = 0.0,
      pointsCount = 0,
      gpsWaiting = true,
      hasLocationPermission = true,
    )
    registerLocationUpdates()
    return true
  }

  fun pause() {
    val current = _state.value
    if (current.status != LiveTripStatus.RECORDING) return
    val now = System.currentTimeMillis()
    val extraElapsed = current.lastResumedAtMillis?.let { (now - it).coerceAtLeast(0L) } ?: 0L
    stopUpdatesOnly()
    _state.update {
      it.copy(
        status = LiveTripStatus.PAUSED,
        accumulatedElapsedMillis = current.accumulatedElapsedMillis + extraElapsed,
        lastResumedAtMillis = null,
        currentSpeedKmh = 0.0,
      )
    }
  }

  fun resume() {
    val current = _state.value
    if (current.status != LiveTripStatus.PAUSED) return
    if (!hasLocationPermission()) return
    val now = System.currentTimeMillis()
    lastAcceptedLocation = null
    _state.update {
      it.copy(
        status = LiveTripStatus.RECORDING,
        lastResumedAtMillis = now,
        gpsWaiting = true,
        hasLocationPermission = true,
      )
    }
    registerLocationUpdates()
  }

  fun discard() {
    stopUpdatesOnly()
    lastAcceptedLocation = null
    _state.value = LiveTripState(hasLocationPermission = hasLocationPermission())
  }

  fun currentElapsedMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val s = _state.value
    val activeDelta = if (s.status == LiveTripStatus.RECORDING && s.lastResumedAtMillis != null) {
      (nowMillis - s.lastResumedAtMillis).coerceAtLeast(0L)
    } else {
      0L
    }
    return s.accumulatedElapsedMillis + activeDelta
  }

  @SuppressLint("MissingPermission")
  private fun registerLocationUpdates() {
    if (!hasLocationPermission()) return
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
    locationManager = manager

    val listener = object : LocationListener {
      override fun onLocationChanged(location: Location) {
        handleIncomingLocation(location)
      }

      @Deprecated("Deprecated in Android API")
      override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }
    activeListener = listener

    val providers = listOf(
      LocationManager.GPS_PROVIDER,
      LocationManager.NETWORK_PROVIDER,
    ).filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }

    val chosen = providers.firstOrNull() ?: LocationManager.PASSIVE_PROVIDER
    runCatching {
      manager.requestLocationUpdates(
        chosen,
        2_000L,
        3f,
        listener,
        Looper.getMainLooper(),
      )
    }
  }

  private fun handleIncomingLocation(location: Location) {
    val current = _state.value
    if (current.status != LiveTripStatus.RECORDING) return
    if (location.hasAccuracy() && location.accuracy > 60f) return

    val prev = lastAcceptedLocation
    var addedMeters = 0.0
    if (prev != null) {
      val segment = ParkingGeoMath.distanceMeters(
        prev.latitude,
        prev.longitude,
        location.latitude,
        location.longitude,
      )
      if (segment in 2.5..1_500.0) {
        addedMeters = segment
      } else if (segment < 2.5) {
        val speedKmh = if (location.hasSpeed()) (location.speed * 3.6).coerceAtLeast(0.0) else 0.0
        _state.update { it.copy(currentSpeedKmh = speedKmh, gpsWaiting = false) }
        return
      }
    }
    lastAcceptedLocation = location

    val newDistance = current.distanceMeters + addedMeters
    val elapsedSec = (currentElapsedMillis() / 1000.0).coerceAtLeast(1.0)
    val avgKmh = (newDistance / elapsedSec) * 3.6
    val speedKmh = if (location.hasSpeed()) {
      (location.speed * 3.6).coerceAtLeast(0.0)
    } else if (prev != null && addedMeters > 0) {
      val dtSec = ((location.time - prev.time) / 1000.0).coerceAtLeast(1.0)
      (addedMeters / dtSec) * 3.6
    } else {
      0.0
    }

    _state.update {
      it.copy(
        distanceMeters = newDistance,
        currentSpeedKmh = speedKmh,
        avgSpeedKmh = avgKmh,
        pointsCount = it.pointsCount + 1,
        gpsWaiting = false,
      )
    }
  }

  private fun stopUpdatesOnly() {
    val listener = activeListener
    val manager = locationManager
    if (listener != null && manager != null) {
      runCatching { manager.removeUpdates(listener) }
    }
    activeListener = null
  }
}
