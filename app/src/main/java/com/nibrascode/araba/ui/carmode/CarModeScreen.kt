package com.nibrascode.araba.ui.carmode

import com.nibrascode.araba.core.designsystem.PermissionPurpose
import com.nibrascode.araba.core.designsystem.rememberPermissionDisclosure
import android.Manifest
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.LiveTripStatus
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.obd.ObdConnectionState
import com.nibrascode.araba.data.calculator.ObdSafetyAlertType
import com.nibrascode.araba.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CarModeScreen(
  preferences: UserPreferences,
  onNavigateBack: () -> Unit,
  onOpenDriveVoiceLab: () -> Unit = {},
  onOpenObdLab: () -> Unit = {},
  onOpenRoadsideSos: () -> Unit = {},
  viewModel: CarModeViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val permissionDisclosure = rememberPermissionDisclosure()
  val context = LocalContext.current
  var ttsReady by remember { mutableStateOf(false) }

  val tts = remember(context) {
    var engine: TextToSpeech? = null
    engine = TextToSpeech(context) { status ->
      if (status == TextToSpeech.SUCCESS) {
        ttsReady = true
        engine?.language = Locale.forLanguageTag(preferences.language.code)
      }
    }
    engine
  }

  LaunchedEffect(preferences.language, ttsReady) {
    if (ttsReady) {
      tts.language = Locale.forLanguageTag(preferences.language.code)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { tts.stop() }
      runCatching { tts.shutdown() }
    }
  }

  val locationLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    viewModel.refreshPermissionState()
    if (granted) {
      viewModel.toggleLiveGpsTrip()
    }
  }

  val speakText: (String) -> Unit = remember(tts, ttsReady) {
    { message ->
      if (ttsReady && message.isNotBlank()) {
        runCatching {
          tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "carmode_${System.currentTimeMillis()}")
        }
      }
    }
  }

  val alertSignature = uiState.safetyAlerts.joinToString(",") { "${it.type.name}:${it.measuredValue}" }
  LaunchedEffect(alertSignature, uiState.ttsAlertsEnabled) {
    val critical = uiState.safetyAlerts.firstOrNull { it.severity == WarningSeverity.CRITICAL_STOP }
    if (uiState.ttsAlertsEnabled && critical != null) {
      val alertLabel = when (critical.type) {
        ObdSafetyAlertType.OVERHEAT_CRITICAL, ObdSafetyAlertType.OVERHEAT_CAUTION -> strings.obdAlertOverheatCritical
        ObdSafetyAlertType.VOLTAGE_LOW, ObdSafetyAlertType.VOLTAGE_OVERCHARGE -> strings.obdAlertVoltageIssue
        ObdSafetyAlertType.FUEL_TRIM_ANOMALY -> strings.obdAlertFuelTrimIssue
      }
      runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
        delay(280)
        tone.release()
      }
      speakText("$alertLabel. ${critical.measuredValue}.")
    }
  }

  val hudBg = Color(0xFF0B0F17)
  val hudSurface = Color(0xFF151C28)
  val hudTextPrimary = Color(0xFFF3F6FC)
  val hudTextSecondary = Color(0xFF9AA7BD)
  val hudAccent = Color(0xFF4CC9F0)

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.carModeTitle,
        subtitle = uiState.activeVehicle?.displayTitle ?: strings.carModeSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    containerColor = hudBg,
  ) { innerPadding ->
    if (uiState.isLoading) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = hudAccent)
      }
    } else {
      val speedDisplay = if (preferences.distanceUnit == DistanceUnit.MILES) {
        (uiState.displaySpeedKmh * 0.621371).roundToInt()
      } else {
        uiState.displaySpeedKmh
      }
      val speedUnit = if (preferences.distanceUnit == DistanceUnit.MILES) "MPH" else "KM/H"
      val telemetry = uiState.obdTelemetry
      val healthPercent = uiState.healthReport?.overallScorePercent
      val trip = uiState.liveTripState

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        item {
          Card(
            modifier = Modifier
              .widthIn(max = 720.dp)
              .fillMaxWidth()
              .testTag("car_mode_speed_card"),
            colors = CardDefaults.cardColors(containerColor = hudSurface),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = FormattingUtils.formatInt(speedDisplay, preferences.numeralStyle),
                fontSize = 76.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = MonoFontFamily,
                color = hudAccent,
              )
              Text(
                text = "$speedUnit • ${strings.carModeGpsSpeedLabel}",
                style = MaterialTheme.typography.titleMedium,
                color = hudTextSecondary,
              )
              Spacer(modifier = Modifier.height(16.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
              ) {
                CockpitMetric(
                  label = strings.carModeRpmLabel,
                  value = telemetry?.rpm?.toString() ?: "--",
                  labelColor = hudTextSecondary,
                  valueColor = hudTextPrimary,
                )
                CockpitMetric(
                  label = strings.carModeCoolantLabel,
                  value = telemetry?.coolantTempC?.let { "$it°C" } ?: "--",
                  labelColor = hudTextSecondary,
                  valueColor = hudTextPrimary,
                )
                CockpitMetric(
                  label = strings.carModeVoltLabel,
                  value = telemetry?.batteryVoltageV?.let { "%.1fV".format(it) } ?: "--",
                  labelColor = hudTextSecondary,
                  valueColor = hudTextPrimary,
                )
                CockpitMetric(
                  label = strings.healthScoreLabel,
                  value = healthPercent?.let { "$it%" } ?: "--",
                  labelColor = hudTextSecondary,
                  valueColor = hudAccent,
                )
              }
            }
          }
        }

        if (uiState.safetyAlerts.isNotEmpty()) {
          item {
            Card(
              modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .testTag("car_mode_alerts_card"),
              colors = CardDefaults.cardColors(containerColor = Color(0xFF4A151B)),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                uiState.safetyAlerts.forEach { alert ->
                  val label = when (alert.type) {
                    ObdSafetyAlertType.OVERHEAT_CRITICAL, ObdSafetyAlertType.OVERHEAT_CAUTION -> strings.obdAlertOverheatCritical
                    ObdSafetyAlertType.VOLTAGE_LOW, ObdSafetyAlertType.VOLTAGE_OVERCHARGE -> strings.obdAlertVoltageIssue
                    ObdSafetyAlertType.FUEL_TRIM_ANOMALY -> strings.obdAlertFuelTrimIssue
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFFB4AB))
                    Text(
                      text = "$label (${alert.measuredValue})",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFFFFDAD6),
                    )
                  }
                }
              }
            }
          }
        } else {
          item {
            Surface(
              modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
              color = hudSurface,
              shape = MaterialTheme.shapes.medium,
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80))
                  Text(
                    text = strings.obdSafeTelemetryBadge,
                    style = MaterialTheme.typography.bodyMedium,
                    color = hudTextPrimary,
                  )
                }
                StatusPill(
                  text = if (uiState.obdConnectionState == ObdConnectionState.CONNECTED) {
                    strings.obdStatusConnected
                  } else {
                    "GPS"
                  },
                  containerColor = Color(0xFF1E293B),
                  contentColor = hudAccent,
                )
              }
            }
          }
        }

        item {
          Card(
            modifier = Modifier
              .widthIn(max = 720.dp)
              .fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = hudSurface),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = strings.carModeTtsToggleLabel,
                  style = MaterialTheme.typography.bodyLarge,
                  color = hudTextPrimary,
                  modifier = Modifier.weight(1f),
                )
                Switch(
                  checked = uiState.ttsAlertsEnabled,
                  onCheckedChange = viewModel::setTtsAlertsEnabled,
                  modifier = Modifier.testTag("car_mode_tts_switch"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = {
                    val vName = uiState.activeVehicle?.displayTitle.orEmpty()
                    val hText = healthPercent?.let { "${strings.healthScoreLabel}: $it%." }.orEmpty()
                    val sText = "${strings.carModeGpsSpeedLabel}: $speedDisplay $speedUnit."
                    val aText = if (uiState.safetyAlerts.isEmpty()) strings.obdSafeTelemetryBadge else strings.obdAlertOverheatCritical
                    speakText("$vName. $sText $hText $aText")
                  },
                  modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("car_mode_speak_btn"),
                ) {
                  Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                  Spacer(modifier = Modifier.size(8.dp))
                  Text(strings.carModeSpeakStatusBtn, maxLines = 1)
                }

                val isRecording = trip.status == LiveTripStatus.RECORDING
                OutlinedButton(
                  onClick = {
                    if (trip.hasLocationPermission) {
                      viewModel.toggleLiveGpsTrip()
                    } else {
                      permissionDisclosure.request(PermissionPurpose.LOCATION, Manifest.permission.ACCESS_FINE_LOCATION) { locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
                    }
                  },
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = hudAccent),
                  modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("car_mode_trip_btn"),
                ) {
                  Icon(
                    imageVector = if (isRecording) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                  )
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(
                    text = if (isRecording) "${strings.carModeLiveTripBtn} • ${FormattingUtils.formatDecimal(trip.distanceMeters / 1000.0, 1, preferences.numeralStyle)} km" else strings.carModeLiveTripBtn,
                    maxLines = 1,
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onOpenDriveVoiceLab,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = hudTextPrimary),
                  modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("car_mode_voice_lab_btn"),
                ) {
                  Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.voiceLabTitle, maxLines = 1)
                }
                OutlinedButton(
                  onClick = onOpenObdLab,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = hudTextPrimary),
                  modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("car_mode_obd_btn"),
                ) {
                  Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.obdTitle, maxLines = 1)
                }
                OutlinedButton(
                  onClick = onOpenRoadsideSos,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A80)),
                  modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("car_mode_sos_btn"),
                ) {
                  Icon(Icons.Default.Emergency, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.sosTitle, maxLines = 1)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CockpitMetric(
  label: String,
  value: String,
  labelColor: Color,
  valueColor: Color,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      fontFamily = MonoFontFamily,
      color = valueColor,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = labelColor,
    )
  }
}
