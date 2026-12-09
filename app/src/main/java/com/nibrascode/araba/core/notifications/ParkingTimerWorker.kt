package com.nibrascode.araba.core.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nibrascode.araba.MainActivity
import com.nibrascode.araba.R
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.data.repository.ParkingRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class ParkingMeterNotificationWorker @AssistedInject constructor(
  @Assisted private val appContext: Context,
  @Assisted params: WorkerParameters,
  private val parkingRepository: ParkingRepository,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val prefs = preferencesRepository.preferences.first()
    if (!prefs.notificationsEnabled) return Result.success()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        appContext,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return Result.success()
    }

    val vehicleId = inputData.getLong(KEY_VEHICLE_ID, -1L)
    if (vehicleId <= 0L) return Result.success()

    val spot = parkingRepository.observeLatestForVehicle(vehicleId).first() ?: return Result.success()
    if (spot.reminderSent || spot.meterExpiresAtMillis == null) return Result.success()

    val vehicle = vehicleRepository.getVehicle(vehicleId)
    val strings = stringsForLanguage(prefs.language)
    ReminderCheckWorker.ensureNotificationChannel(appContext, prefs.language.code)

    val launchIntent = Intent(appContext, MainActivity::class.java).apply {
      putExtra("open_route", "parking")
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      appContext,
      NOTIF_BASE_ID + vehicleId.toInt(),
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val bodyText = buildString {
      if (vehicle != null) append("${vehicle.displayTitle} • ")
      if (spot.zoneOrFloor.isNotBlank()) append("${spot.zoneOrFloor} • ")
      append(strings.parkingRemainingLabel)
    }

    val notification = NotificationCompat.Builder(appContext, ReminderCheckWorker.CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_notification)
      .setContentTitle(strings.parkingTitle)
      .setContentText(bodyText)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    runCatching {
      NotificationManagerCompat.from(appContext).notify(NOTIF_BASE_ID + vehicleId.toInt(), notification)
    }
    parkingRepository.markReminderSent(spot.id)
    return Result.success()
  }

  companion object {
    const val KEY_VEHICLE_ID = "vehicle_id"
    private const val NOTIF_BASE_ID = 42_000
  }
}

@Singleton
class ParkingTimerScheduler @Inject constructor() {
  fun scheduleMeterAlert(context: Context, vehicleId: Long, expiresAtMillis: Long) {
    val leadMillis = expiresAtMillis - TimeUnit.MINUTES.toMillis(10)
    val delayMillis = (leadMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
    val request = OneTimeWorkRequestBuilder<ParkingMeterNotificationWorker>()
      .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
      .setInputData(
        Data.Builder()
          .putLong(ParkingMeterNotificationWorker.KEY_VEHICLE_ID, vehicleId)
          .build(),
      )
      .build()
    WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
      workName(vehicleId),
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }

  fun cancelMeterAlert(context: Context, vehicleId: Long) {
    WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(vehicleId))
  }

  private fun workName(vehicleId: Long) = "parking_meter_alert_$vehicleId"
}
