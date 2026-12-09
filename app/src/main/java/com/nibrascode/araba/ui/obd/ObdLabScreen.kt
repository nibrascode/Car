package com.nibrascode.araba.ui.obd

import com.nibrascode.araba.core.designsystem.PermissionPurpose
import com.nibrascode.araba.core.designsystem.rememberPermissionDisclosure
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.obd.ObdConnectionState
import com.nibrascode.araba.data.calculator.ObdSafetyAlertType
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

private val SAMPLE_DTCS = listOf("P0420", "P0300", "P0171", "P0128", "P0562", "P0700", "U0100")

@Composable
fun ObdLabScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: ObdLabViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val permissionDisclosure = rememberPermissionDisclosure()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showClearDtcConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(uiState.safetyAlerts, uiState.audibleAlarmEnabled) {
    if (uiState.audibleAlarmEnabled && uiState.safetyAlerts.any { it.severity == WarningSeverity.CRITICAL_STOP }) {
      runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 320)
        kotlinx.coroutines.delay(350)
        tone.release()
      }
    }
  }

  if (showClearDtcConfirm) {
    AlertDialog(
      onDismissRequest = { showClearDtcConfirm = false },
      title = { Text(strings.obdClearDtcBtn) },
      text = { Text(strings.obdClearDtcConfirmMsg) },
      confirmButton = {
        Button(
          onClick = {
            showClearDtcConfirm = false
            viewModel.clearDtcCodes {
              scope.launch { snackbarHostState.showSnackbar(strings.obdClearedDtcMsg) }
            }
          },
          modifier = Modifier.testTag("obd_clear_dtc_confirm_btn"),
        ) {
          Text(strings.obdClearDtcBtn)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearDtcConfirm = false }) {
          Text(strings.cancel)
        }
      },
    )
  }

  val requiredPermissions = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
      )
    } else {
      arrayOf(Manifest.permission.BLUETOOTH)
    }
  }

  var hasPermissions by remember {
    mutableStateOf(
      requiredPermissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
      },
    )
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { result ->
    hasPermissions = result.values.all { it }
    if (hasPermissions) {
      viewModel.scanDevices()
    }
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.obdTitle,
        subtitle = uiState.activeVehicle?.displayTitle ?: strings.obdSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 720.dp)
          .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          val (bg, fg, label, icon) = when (uiState.connectionState) {
            ObdConnectionState.CONNECTED -> listOf(
              MaterialTheme.semanticColors.healthyContainer,
              MaterialTheme.semanticColors.onHealthyContainer,
              strings.obdStatusConnected,
              Icons.Default.BluetoothConnected,
            )
            ObdConnectionState.CONNECTING -> listOf(
              MaterialTheme.semanticColors.attentionContainer,
              MaterialTheme.semanticColors.onAttentionContainer,
              strings.obdStatusConnecting,
              Icons.Default.Bluetooth,
            )
            ObdConnectionState.ERROR -> listOf(
              MaterialTheme.semanticColors.overdueContainer,
              MaterialTheme.semanticColors.onOverdueContainer,
              strings.obdStatusError,
              Icons.Default.BluetoothDisabled,
            )
            ObdConnectionState.DISCONNECTED -> listOf(
              MaterialTheme.semanticColors.unknownContainer,
              MaterialTheme.colorScheme.onSurfaceVariant,
              strings.obdStatusDisconnected,
              Icons.Default.Bluetooth,
            )
          }

          CarCareSurfaceCard {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = uiState.connectedDevice?.name ?: strings.obdTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                uiState.connectedDevice?.address?.let { addr ->
                  Text(
                    text = addr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              StatusPill(
                text = label as String,
                containerColor = bg as androidx.compose.ui.graphics.Color,
                contentColor = fg as androidx.compose.ui.graphics.Color,
                icon = icon as androidx.compose.ui.graphics.vector.ImageVector,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  if (hasPermissions) viewModel.scanDevices() else permissionDisclosure.request(PermissionPurpose.BLUETOOTH, (requiredPermissions).toList()) { permissionLauncher.launch(requiredPermissions) }
                },
                enabled = !uiState.isBusy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("obd_scan_btn"),
              ) {
                Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.obdScanBtn, maxLines = 1)
              }
              if (uiState.connectionState == ObdConnectionState.CONNECTED) {
                OutlinedButton(
                  onClick = viewModel::readTelemetry,
                  enabled = !uiState.isBusy,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("obd_read_btn"),
                ) {
                  Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.obdReadTelemetryBtn, maxLines = 1)
                }
              }
            }
            if (uiState.connectionState == ObdConnectionState.CONNECTED) {
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = strings.obdAutoPollLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  modifier = Modifier.weight(1f),
                )
                Switch(
                  checked = uiState.isAutoPolling,
                  onCheckedChange = viewModel::toggleAutoPolling,
                  modifier = Modifier.testTag("obd_autopoll_switch"),
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { showClearDtcConfirm = true },
                  enabled = !uiState.isBusy,
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("obd_clear_dtc_btn"),
                ) {
                  Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(4.dp))
                  Text(strings.obdClearDtcBtn, maxLines = 1)
                }
                OutlinedButton(
                  onClick = viewModel::disconnect,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(strings.obdDisconnectBtn, maxLines = 1)
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = strings.obdAudibleAlarmLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  modifier = Modifier.weight(1f),
                )
                Switch(
                  checked = uiState.audibleAlarmEnabled,
                  onCheckedChange = viewModel::toggleAudibleAlarm,
                  modifier = Modifier.testTag("obd_alarm_switch"),
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              OutlinedButton(
                onClick = { viewModel.toggleHudMode(!uiState.isHudMode) },
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("obd_hud_toggle_btn"),
              ) {
                Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.obdHudToggleBtn, maxLines = 1)
              }
            }
          }
        }

        if (!hasPermissions) {
          item {
            CarCareSurfaceCard {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = strings.obdPermissionTitle,
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Button(
                  onClick = { permissionDisclosure.request(PermissionPurpose.BLUETOOTH, (requiredPermissions).toList()) { permissionLauncher.launch(requiredPermissions) } },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("obd_grant_perm_btn"),
                ) {
                  Text(strings.obdPermissionAction)
                }
              }
            }
          }
        }

        uiState.lastErrorKey?.let { errKey ->
          val msg = when (errKey) {
            "bt_unsupported" -> strings.obdBtUnsupportedMsg
            "bt_disabled" -> strings.obdBtDisabledMsg
            else -> uiState.lastErrorDetail ?: strings.obdStatusError
          }
          item {
            CarCareSurfaceCard {
              Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        if (uiState.isBusy) {
          item {
            Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
        }

        uiState.telemetry?.let { t ->
          if (uiState.safetyAlerts.isNotEmpty()) {
            item {
              uiState.safetyAlerts.forEach { alert ->
                val isCritical = alert.severity == WarningSeverity.CRITICAL_STOP
                val alertTitle = when (alert.type) {
                  ObdSafetyAlertType.OVERHEAT_CRITICAL,
                  ObdSafetyAlertType.OVERHEAT_CAUTION -> strings.obdAlertOverheatCritical
                  ObdSafetyAlertType.VOLTAGE_LOW,
                  ObdSafetyAlertType.VOLTAGE_OVERCHARGE -> strings.obdAlertVoltageIssue
                  ObdSafetyAlertType.FUEL_TRIM_ANOMALY -> strings.obdAlertFuelTrimIssue
                }
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = if (isCritical) MaterialTheme.semanticColors.overdueContainer else MaterialTheme.semanticColors.attentionContainer,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("obd_safety_alert_card"),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Default.NotificationsActive,
                      contentDescription = null,
                      tint = if (isCritical) MaterialTheme.semanticColors.onOverdueContainer else MaterialTheme.semanticColors.onAttentionContainer,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = alertTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isCritical) MaterialTheme.semanticColors.onOverdueContainer else MaterialTheme.semanticColors.onAttentionContainer,
                      )
                      Text(
                        text = alert.measuredValue,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isCritical) MaterialTheme.semanticColors.onOverdueContainer else MaterialTheme.semanticColors.onAttentionContainer,
                      )
                    }
                  }
                }
              }
            }
          } else {
            item {
              StatusPill(
                text = strings.obdSafeTelemetryBadge,
                containerColor = MaterialTheme.semanticColors.healthyContainer,
                contentColor = MaterialTheme.semanticColors.onHealthyContainer,
                icon = Icons.Default.CheckCircle,
              )
            }
          }

          if (uiState.isHudMode) {
            item {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.inverseSurface,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("obd_live_hud_card"),
              ) {
                Column(
                  modifier = Modifier.padding(18.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Text(
                    text = strings.obdHudToggleBtn,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.inversePrimary,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column {
                      Text(
                        text = t.speedKmh?.toString() ?: "--",
                        style = MaterialTheme.typography.displayMedium,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                      )
                      Text(
                        text = strings.obdSpeedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f),
                      )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = t.rpm?.toString() ?: "--",
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.inversePrimary,
                      )
                      Text(
                        text = strings.obdRpmLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f),
                      )
                    }
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "${strings.obdCoolantLabel}: ${t.coolantTempC?.let { "$it °C" } ?: "--"}",
                      style = MaterialTheme.typography.titleMedium,
                      fontFamily = MonoFontFamily,
                      color = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                    Text(
                      text = "${strings.obdBatteryVoltageLabel}: ${t.batteryVoltageV?.let { "%.2f V".format(it) } ?: "--"}",
                      style = MaterialTheme.typography.titleMedium,
                      fontFamily = MonoFontFamily,
                      color = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                  }
                }
              }
            }
          }

          item {
            SectionHeader(title = strings.obdReadTelemetryBtn, icon = Icons.Default.Speed)
          }
          item {
            val na = strings.obdNotSupportedValue
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.obdRpmLabel,
                  value = t.rpm?.let { FormattingUtils.formatInt(it, preferences.numeralStyle) } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.obdSpeedLabel,
                  value = t.speedKmh?.let { FormattingUtils.formatInt(it, preferences.numeralStyle) } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.obdCoolantLabel,
                  value = t.coolantTempC?.let { "${FormattingUtils.formatInt(it, preferences.numeralStyle)} °C" } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.obdIntakeLabel,
                  value = t.intakeTempC?.let { "${FormattingUtils.formatInt(it, preferences.numeralStyle)} °C" } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.obdThrottleLabel,
                  value = t.throttlePercent?.let { "${FormattingUtils.formatInt(it, preferences.numeralStyle)}%" } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.obdEngineLoadLabel,
                  value = t.engineLoadPercent?.let { "${FormattingUtils.formatInt(it, preferences.numeralStyle)}%" } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.obdBatteryVoltageLabel,
                  value = t.batteryVoltageV?.let { "${FormattingUtils.formatDecimal(it, 2, preferences.numeralStyle)} V" } ?: na,
                  icon = Icons.Default.BatteryChargingFull,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.obdStftLabel,
                  value = t.stftPercent?.let {
                    val sign = if (it >= 0.0) "+" else ""
                    "$sign${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)}%"
                  } ?: na,
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                )
              }
              TelemetryMetricTile(
                label = strings.obdLtftLabel,
                value = t.ltftPercent?.let {
                  val sign = if (it >= 0.0) "+" else ""
                  "$sign${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)}%"
                } ?: na,
                icon = Icons.Default.Speed,
                modifier = Modifier.fillMaxWidth(),
              )
              CarCareSurfaceCard {
                Text(
                  text = strings.obdDtcLabel,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = if (t.dtcCodes.isEmpty()) strings.obdDtcNone else t.dtcCodes.joinToString(", "),
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
        }

        // Pro DTC Trouble Code Decoder & AI Root-Cause Analyzer (works live or offline workshop entry)
        item {
          SectionHeader(title = strings.obdDtcLookupTitle, icon = Icons.Default.Build)
        }
        item {
          CarCareSurfaceCard {
            OutlinedTextField(
              value = uiState.dtcInput,
              onValueChange = viewModel::updateDtcInput,
              label = { Text(strings.obdDtcInputHint) },
              placeholder = { Text("P0420, P0300, P0171") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("obd_dtc_input"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(SAMPLE_DTCS) { code ->
                AssistChip(
                  onClick = { viewModel.appendSampleDtc(code) },
                  label = { Text(code) },
                  modifier = Modifier.testTag("obd_sample_dtc_$code"),
                )
              }
            }
            if (uiState.decodedDtcs.isNotEmpty()) {
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { viewModel.diagnoseDtcsWithAi(preferences.language) },
                  enabled = !uiState.isGeneratingAiDiagnosis,
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("obd_ai_diagnose_btn"),
                ) {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.obdAiDiagnoseBtn, maxLines = 1)
                }
                if (uiState.activeVehicle != null) {
                  OutlinedButton(
                    onClick = {
                      viewModel.saveDtcToIncidents {
                        scope.launch { snackbarHostState.showSnackbar(strings.obdSavedIncidentMsg) }
                      }
                    },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("obd_save_incident_btn"),
                  ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(strings.obdSaveIncidentBtn, maxLines = 1)
                  }
                }
              }
            }
          }
        }

        items(uiState.decodedDtcs, key = { it.code }) { dtc ->
          val sevLabel = strings.warningSeverityLabel(dtc.severity)
          val (pillBg, pillFg, sevIcon) = when (dtc.severity) {
            WarningSeverity.CRITICAL_STOP -> Triple(
              MaterialTheme.semanticColors.overdueContainer,
              MaterialTheme.semanticColors.onOverdueContainer,
              Icons.Default.ErrorOutline,
            )
            WarningSeverity.CAUTION_SERVICE -> Triple(
              MaterialTheme.semanticColors.attentionContainer,
              MaterialTheme.semanticColors.onAttentionContainer,
              Icons.Default.Warning,
            )
            WarningSeverity.INFO_ADVISORY -> Triple(
              MaterialTheme.semanticColors.healthyContainer,
              MaterialTheme.semanticColors.onHealthyContainer,
              Icons.Default.Info,
            )
          }
          CarCareSurfaceCard {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = dtc.code,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              StatusPill(
                text = sevLabel,
                containerColor = pillBg,
                contentColor = pillFg,
                icon = sevIcon,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = dtc.system,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = dtc.title,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = dtc.causeSummary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = dtc.nextAction,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        if (uiState.isGeneratingAiDiagnosis || uiState.aiObdDiagnosisText.isNotBlank() || uiState.aiDiagnosisError != null) {
          item {
            CarCareSurfaceCard {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.AutoAwesome,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = strings.obdAiDiagnoseBtn,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              if (uiState.isGeneratingAiDiagnosis && uiState.aiObdDiagnosisText.isBlank()) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                  Text(text = strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                }
              } else if (uiState.aiDiagnosisError != null) {
                Text(
                  text = uiState.aiDiagnosisError.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              } else {
                Text(
                  text = uiState.aiObdDiagnosisText,
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
        }

        if (uiState.devices.isNotEmpty()) {
          item {
            SectionHeader(title = strings.obdScanBtn, icon = Icons.Default.Bluetooth)
          }
          items(uiState.devices, key = { it.address }) { dev ->
            CarCareSurfaceCard(
              onClick = {
                if (hasPermissions) viewModel.connect(dev) else permissionDisclosure.request(PermissionPurpose.BLUETOOTH, (requiredPermissions).toList()) { permissionLauncher.launch(requiredPermissions) }
              },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = dev.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = dev.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusPill(
                  text = if (dev.isBle) "BLE" else "SPP",
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
        } else if (uiState.telemetry == null && uiState.decodedDtcs.isEmpty()) {
          item {
            EmptyStatePanel(
              icon = Icons.Default.Bluetooth,
              title = strings.obdTitle,
              description = strings.obdNoDevicesMsg,
            )
          }
        }

        item {
          CarCareSurfaceCard {
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Column {
                Text(text = strings.obdGuideTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = strings.obdGuideBody,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }
    }
  }
}
