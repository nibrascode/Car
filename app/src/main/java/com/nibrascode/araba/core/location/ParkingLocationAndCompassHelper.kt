package com.nibrascode.araba.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
  val latitude: Double,
  val longitude: Double,
)

object ParkingGeoMath {
  private const val EARTH_RADIUS_METERS = 6_371_000.0

  fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
      cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
      sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return EARTH_RADIUS_METERS * c
  }

  fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val dLambda = Math.toRadians(lon2 - lon1)
    val y = sin(dLambda) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
    val theta = Math.toDegrees(atan2(y, x))
    return ((theta + 360.0) % 360.0).toFloat()
  }

  fun relativeArrowAngle(targetBearingDeg: Float, deviceAzimuthDeg: Float): Float {
    var diff = (targetBearingDeg - deviceAzimuthDeg) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return diff
  }
}

@Singleton
class ParkingLocationHelper @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  fun hasLocationPermission(): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocation(): GeoPoint? {
    if (!hasLocationPermission()) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

    val providers = listOf(
      LocationManager.GPS_PROVIDER,
      LocationManager.NETWORK_PROVIDER,
      LocationManager.PASSIVE_PROVIDER,
    ).filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }

    val bestLastKnown = providers.mapNotNull { provider ->
      runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }

    val freshCutoff = System.currentTimeMillis() - 90_000L
    if (bestLastKnown != null && bestLastKnown.time >= freshCutoff) {
      return GeoPoint(bestLastKnown.latitude, bestLastKnown.longitude)
    }

    val liveFix = withTimeoutOrNull(5_500L) {
      suspendCancellableCoroutine<Location?> { cont ->
        val listener = object : LocationListener {
          override fun onLocationChanged(location: Location) {
            if (cont.isActive) cont.resume(location)
            runCatching { manager.removeUpdates(this) }
          }

          @Deprecated("Deprecated in Android API")
          override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        val activeProvider = providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER }
        if (activeProvider == null) {
          if (cont.isActive) cont.resume(null)
        } else {
          runCatching {
            manager.requestLocationUpdates(activeProvider, 0L, 0f, listener, Looper.getMainLooper())
          }.onFailure {
            if (cont.isActive) cont.resume(null)
          }
          cont.invokeOnCancellation {
            runCatching { manager.removeUpdates(listener) }
          }
        }
      }
    }

    val chosen = liveFix ?: bestLastKnown ?: return null
    return GeoPoint(chosen.latitude, chosen.longitude)
  }

  fun observeCompassAzimuth(): Flow<Float> = callbackFlow {
    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val magnet = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    if (sensorManager == null || accel == null || magnet == null) {
      trySend(0f)
      close()
      return@callbackFlow
    }

    val gravity = FloatArray(3)
    val geomagnetic = FloatArray(3)
    var hasGravity = false
    var hasGeomagnetic = false
    val rotationMatrix = FloatArray(9)
    val orientation = FloatArray(3)

    val listener = object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
          Sensor.TYPE_ACCELEROMETER -> {
            System.arraycopy(event.values, 0, gravity, 0, 3)
            hasGravity = true
          }
          Sensor.TYPE_MAGNETIC_FIELD -> {
            System.arraycopy(event.values, 0, geomagnetic, 0, 3)
            hasGeomagnetic = true
          }
        }
        if (hasGravity && hasGeomagnetic && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
          SensorManager.getOrientation(rotationMatrix, orientation)
          val azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
          trySend(azimuthDeg)
        }
      }

      override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
    sensorManager.registerListener(listener, magnet, SensorManager.SENSOR_DELAY_UI)

    awaitClose {
      sensorManager.unregisterListener(listener)
    }
  }
}
