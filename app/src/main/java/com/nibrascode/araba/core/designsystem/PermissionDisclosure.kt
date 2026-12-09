package com.nibrascode.araba.core.designsystem

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.i18n.PrivacyStrings

/** Why a runtime permission is requested. Drives the prominent-disclosure dialog text. */
enum class PermissionPurpose {
  MICROPHONE,
  LOCATION,
  BLUETOOTH,
  NOTIFICATIONS,
}

fun PermissionPurpose.title(s: PrivacyStrings): String = when (this) {
  PermissionPurpose.MICROPHONE -> s.permMicTitle
  PermissionPurpose.LOCATION -> s.permLocationTitle
  PermissionPurpose.BLUETOOTH -> s.permBluetoothTitle
  PermissionPurpose.NOTIFICATIONS -> s.permNotificationsTitle
}

fun PermissionPurpose.body(s: PrivacyStrings): String = when (this) {
  PermissionPurpose.MICROPHONE -> s.permMicBody
  PermissionPurpose.LOCATION -> s.permLocationBody
  PermissionPurpose.BLUETOOTH -> s.permBluetoothBody
  PermissionPurpose.NOTIFICATIONS -> s.permNotificationsBody
}

private fun PermissionPurpose.icon(): ImageVector = when (this) {
  PermissionPurpose.MICROPHONE -> Icons.Default.Mic
  PermissionPurpose.LOCATION -> Icons.Default.LocationOn
  PermissionPurpose.BLUETOOTH -> Icons.Default.Bluetooth
  PermissionPurpose.NOTIFICATIONS -> Icons.Default.Notifications
}

val LOCATION_PERMISSIONS: List<String> = listOf(
  android.Manifest.permission.ACCESS_COARSE_LOCATION,
  android.Manifest.permission.ACCESS_FINE_LOCATION,
)

fun Context.hasAllPermissions(permissions: Collection<String>): Boolean =
  permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

/**
 * Shows an in-app prominent disclosure before the system permission prompt
 * (Google Play User Data policy). If every permission is already granted the action runs
 * immediately; if the user taps "Not now" nothing is requested and the feature stays off.
 */
@Stable
class PermissionDisclosureState internal constructor(private val context: Context) {
  internal var pending by mutableStateOf<Pair<PermissionPurpose, () -> Unit>?>(null)

  fun request(purpose: PermissionPurpose, permissions: Collection<String>, launch: () -> Unit) {
    if (permissions.isEmpty() || context.hasAllPermissions(permissions)) {
      launch()
    } else {
      pending = purpose to launch
    }
  }

  fun request(purpose: PermissionPurpose, permission: String, launch: () -> Unit) =
    request(purpose, listOf(permission), launch)
}

@Composable
fun rememberPermissionDisclosure(): PermissionDisclosureState {
  val context = LocalContext.current
  val state = remember(context) { PermissionDisclosureState(context) }
  state.pending?.let { (purpose, launch) ->
    PermissionDisclosureDialog(
      purpose = purpose,
      onContinue = {
        state.pending = null
        launch()
      },
      onDismiss = { state.pending = null },
    )
  }
  return state
}

@Composable
fun PermissionDisclosureDialog(
  purpose: PermissionPurpose,
  onContinue: () -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAppStrings.current.privacy
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("permission_disclosure_${purpose.name.lowercase()}"),
    icon = { Icon(purpose.icon(), contentDescription = null) },
    title = { Text(purpose.title(s)) },
    text = { Text(purpose.body(s)) },
    confirmButton = {
      TextButton(onClick = onContinue, modifier = Modifier.testTag("permission_disclosure_continue")) {
        Text(s.permContinue)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(s.permNotNow) }
    },
  )
}
