package com.nibrascode.araba.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nibrascode.araba.MainActivity
import com.nibrascode.araba.R
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.stringsForLanguage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class CarBluetoothTriggerReceiver : BroadcastReceiver() {

  @Inject
  lateinit var preferencesRepository: UserPreferencesRepository

  @SuppressLint("MissingPermission")
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (action != BluetoothDevice.ACTION_ACL_CONNECTED &&
      action != BluetoothDevice.ACTION_ACL_DISCONNECTED
    ) {
      return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val hasBtPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.BLUETOOTH_CONNECT,
      ) == PackageManager.PERMISSION_GRANTED
      if (!hasBtPerm) return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val hasNotifPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!hasNotifPerm) return
    }

    val device: BluetoothDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
    } else {
      @Suppress("DEPRECATION")
      intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
    } ?: return

    val deviceAddress = runCatching { device.address }.getOrNull() ?: return
    val pendingResult = goAsync()
    val appContext = context.applicationContext

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.notificationsEnabled || !prefs.btTriggerEnabled) return@launch
        val savedAddress = prefs.btCarDeviceAddress?.trim().orEmpty()
        if (savedAddress.isEmpty() || !savedAddress.equals(deviceAddress, ignoreCase = true)) {
          return@launch
        }

        ReminderCheckWorker.ensureNotificationChannel(appContext, prefs.language.code)
        val strings = stringsForLanguage(prefs.language)
        val deviceLabel = prefs.btCarDeviceName.orEmpty()
          .ifBlank { runCatching { device.name }.getOrNull().orEmpty() }
          .ifBlank { savedAddress }

        val isConnect = action == BluetoothDevice.ACTION_ACL_CONNECTED
        val notificationId = if (isConnect) 400_101 else 400_102
        val title = if (isConnect) {
          "${strings.btTriggerConnectNotifTitle} ($deviceLabel)"
        } else {
          "${strings.btTriggerDisconnectNotifTitle} ($deviceLabel)"
        }
        val body = if (isConnect) {
          strings.btTriggerConnectNotifBody
        } else {
          strings.btTriggerDisconnectNotifBody
        }
        val openRoute = if (isConnect) "trips_bt" else "parking_bt"

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
          putExtra("open_route", openRoute)
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
          appContext,
          notificationId,
          launchIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, ReminderCheckWorker.CHANNEL_ID)
          .setSmallIcon(R.drawable.ic_stat_notification)
          .setContentTitle(title)
          .setContentText(body)
          .setPriority(NotificationCompat.PRIORITY_DEFAULT)
          .setAutoCancel(true)
          .setContentIntent(pendingIntent)
          .build()

        runCatching {
          NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
