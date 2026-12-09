package com.nibrascode.araba.ui.voice

import com.nibrascode.araba.core.designsystem.PermissionPurpose
import com.nibrascode.araba.core.designsystem.rememberPermissionDisclosure
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.audio.AcousticPatternVerdict
import com.nibrascode.araba.core.audio.EngineSoundCondition
import com.nibrascode.araba.core.audio.EngineSoundSample
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriveVoiceScreen(
  preferences: UserPreferences,
  onNavigateBack: () -> Unit,
  viewModel: DriveVoiceViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val permissionDisclosure = rememberPermissionDisclosure()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var textQuery by remember { mutableStateOf("") }
  var ttsReady by remember { mutableStateOf(false) }

  val tts = remember(context) {
    var instance: TextToSpeech? = null
    instance = TextToSpeech(context) { status ->
      if (status == TextToSpeech.SUCCESS) {
        ttsReady = true
        instance?.language = Locale.forLanguageTag(preferences.language.code)
      }
    }
    instance
  }

  LaunchedEffect(preferences.language, ttsReady) {
    if (ttsReady) {
      tts.language = Locale.forLanguageTag(preferences.language.code)
    }
  }

  LaunchedEffect(uiState.voiceLogSavedTrigger) {
    if (uiState.voiceLogSavedTrigger > 0L) {
      snackbarHostState.showSnackbar(strings.voiceLogSavedMsg)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      viewModel.stopSoundRecording()
      runCatching { tts.stop() }
      runCatching { tts.shutdown() }
    }
  }

  LaunchedEffect(uiState.responseCompletedTrigger) {
    if (uiState.responseCompletedTrigger > 0L && uiState.readAloudEnabled && ttsReady && uiState.aiResponse.isNotBlank()) {
      tts.speak(uiState.aiResponse, TextToSpeech.QUEUE_FLUSH, null, "carcare_voice_${uiState.responseCompletedTrigger}")
    }
  }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      viewModel.startSoundRecording()
    } else {
      scope.launch { snackbarHostState.showSnackbar(strings.soundPermissionRequired) }
    }
  }

  val speechLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        .orEmpty()
      if (spoken.isNotBlank()) {
        textQuery = spoken
        viewModel.askVoiceQuestion(spoken, includeAcousticReading = uiState.soundSample.hasMeasuredData)
      }
    }
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.voiceLabTitle,
        subtitle = uiState.selectedVehicle?.displayTitle ?: strings.voiceLabSubtitle,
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item(key = "engine_sound_analyzer_card") {
          EngineSoundMeterCard(
            sample = uiState.soundSample,
            lang = preferences.language,
            strings = strings,
            isAnalyzingAi = uiState.isAnalyzingAi,
            onSelectCondition = viewModel::setSoundCondition,
            onToggleCapture = {
              val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
              ) == PackageManager.PERMISSION_GRANTED
              if (hasPerm) {
                viewModel.toggleSoundRecording()
              } else {
                permissionDisclosure.request(PermissionPurpose.MICROPHONE, Manifest.permission.RECORD_AUDIO) { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
              }
            },
            onAnalyzeWithAi = viewModel::analyzeMeasuredEngineSound,
          )
        }

        item(key = "hands_free_voice_card") {
          CarCareSurfaceCard(modifier = Modifier.testTag("drive_voice_assistant_card")) {
            SectionHeader(
              title = strings.voiceLabTitle,
              icon = Icons.Default.Mic,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = strings.voiceLabSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = {
                if (uiState.soundSample.isRecording) {
                  viewModel.stopSoundRecording()
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferences.language.code)
                  putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceListeningNow)
                }
                try {
                  speechLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                  scope.launch { snackbarHostState.showSnackbar(strings.voiceSpeechUnavailable) }
                }
              },
              modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("voice_tap_speak_btn"),
            ) {
              Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(22.dp))
              Spacer(modifier = Modifier.size(10.dp))
              Text(
                text = strings.voiceTapToSpeakBtn,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = strings.voiceReadAloudLabel,
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
              Switch(
                checked = uiState.readAloudEnabled,
                onCheckedChange = { enabled ->
                  viewModel.setReadAloud(enabled)
                  if (!enabled) runCatching { tts.stop() }
                },
                modifier = Modifier.testTag("voice_read_aloud_switch"),
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              quickVoicePrompts(preferences.language).forEach { prompt ->
                AssistChip(
                  onClick = {
                    textQuery = prompt
                    viewModel.askVoiceQuestion(prompt, includeAcousticReading = uiState.soundSample.hasMeasuredData)
                  },
                  label = { Text(prompt, maxLines = 1) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = textQuery,
                onValueChange = {
                  textQuery = it
                  viewModel.inspectTextForQuickLog(it)
                },
                placeholder = { Text(strings.aiInputHint) },
                maxLines = 2,
                modifier = Modifier
                  .weight(1f)
                  .testTag("voice_query_input"),
              )
              IconButton(
                onClick = {
                  viewModel.askVoiceQuestion(
                    textQuery,
                    includeAcousticReading = uiState.soundSample.hasMeasuredData,
                  )
                },
                enabled = textQuery.isNotBlank() && !uiState.isAnalyzingAi,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("voice_ask_submit_btn"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.aiSendBtn)
              }
            }

            val detectedLog = uiState.detectedVoiceLog
            if (detectedLog != null && uiState.selectedVehicle != null) {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    val actionLabel = if (detectedLog.actionType == com.nibrascode.araba.core.model.VoiceQuickLogType.REPAIR) {
                      strings.voiceQuickRepairSavedType
                    } else {
                      detectedLog.actionType.name
                    }
                    Text(
                      text = "$actionLabel • ${uiState.selectedVehicle!!.displayTitle}",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    val detailParts = buildList {
                      detectedLog.amount?.let {
                        add(FormattingUtils.formatCurrency(it, preferences.defaultCurrency, preferences.language, preferences.numeralStyle))
                      }
                      detectedLog.liters?.let { add("${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)} L") }
                      detectedLog.odometerKm?.let { add("$it ${strings.unitKm}") }
                    }.joinToString(" • ")
                    if (detailParts.isNotEmpty()) {
                      Text(
                        text = detailParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                    }
                  }
                  Button(
                    onClick = viewModel::executeDetectedVoiceLog,
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("voice_execute_log_btn"),
                  ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(strings.voiceQuickLogExecuteBtn, maxLines = 1)
                  }
                }
              }
            }
          }
        }

        if (uiState.isAnalyzingAi || uiState.aiResponse.isNotBlank() || !uiState.aiError.isNullOrBlank()) {
          item(key = "voice_ai_response_card") {
            CarCareSurfaceCard(modifier = Modifier.testTag("voice_ai_response_card")) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Text(
                    text = strings.aiTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (uiState.aiResponse.isNotBlank() && ttsReady) {
                  OutlinedButton(
                    onClick = {
                      tts.speak(uiState.aiResponse, TextToSpeech.QUEUE_FLUSH, null, "carcare_manual_read")
                    },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(strings.voiceReadAloudLabel, maxLines = 1)
                  }
                }
              }
              Spacer(modifier = Modifier.height(8.dp))
              if (uiState.lastQuery.isNotBlank()) {
                Text(
                  text = uiState.lastQuery,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(6.dp))
              }
              if (uiState.isAnalyzingAi && uiState.aiResponse.isBlank()) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                  Text(strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                }
              } else if (!uiState.aiError.isNullOrBlank() && uiState.aiResponse.isBlank()) {
                Text(
                  text = uiState.aiError.orEmpty(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              } else {
                Text(
                  text = uiState.aiResponse,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
    }
  }
}

@Composable
private fun EngineSoundMeterCard(
  sample: EngineSoundSample,
  lang: AppLanguage,
  strings: AppStrings,
  isAnalyzingAi: Boolean,
  onSelectCondition: (EngineSoundCondition) -> Unit,
  onToggleCapture: () -> Unit,
  onAnalyzeWithAi: () -> Unit,
) {
  val statusColors = when (sample.patternVerdict) {
    AcousticPatternVerdict.DEEP_KNOCK_THUMP, AcousticPatternVerdict.HIGH_PITCH_SQUEAL ->
      MaterialTheme.semanticColors.overdueContainer to MaterialTheme.semanticColors.onOverdueContainer
    AcousticPatternVerdict.METALLIC_TICK_CHAIN, AcousticPatternVerdict.BELT_BEARING_WHINE ->
      MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
    AcousticPatternVerdict.NORMAL_HUM ->
      MaterialTheme.semanticColors.healthyContainer to MaterialTheme.semanticColors.onHealthyContainer
    AcousticPatternVerdict.WAITING ->
      MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
  }
  val barAccentColor = when {
    sample.patternVerdict == AcousticPatternVerdict.DEEP_KNOCK_THUMP || sample.currentDb >= 88 -> Color(0xFFFF5252)
    sample.isRecording -> Color(0xFF00E5FF)
    else -> MaterialTheme.colorScheme.primary
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("drive_sound_meter_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
          text = strings.soundMeterTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
      StatusPill(
        text = if (sample.hasMeasuredData) sample.patternVerdict.localizedLabel(lang) else "-- dB",
        containerColor = statusColors.first,
        contentColor = statusColors.second,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(EngineSoundCondition.entries) { cond ->
        val label = when (cond) {
          EngineSoundCondition.IDLE -> strings.soundModeIdle
          EngineSoundCondition.REV_2000 -> strings.soundModeRev
          EngineSoundCondition.DRIVING -> strings.soundModeDrive
          EngineSoundCondition.UNDER_HOOD -> strings.soundModeHood
        }
        FilterChip(
          selected = sample.condition == cond,
          onClick = { onSelectCondition(cond) },
          label = { Text(label, maxLines = 1) },
          modifier = Modifier.minimumInteractiveComponentSize(),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Surface(
      shape = MaterialTheme.shapes.medium,
      color = Color(0xFF0B111A),
      modifier = Modifier
        .fillMaxWidth()
        .height(78.dp),
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        val bars = sample.waveformLevels
        val count = bars.size.coerceAtLeast(1)
        val slotW = size.width / count
        val barW = slotW * 0.62f
        bars.forEachIndexed { idx, level ->
          val h = (size.height * level).coerceAtLeast(6f)
          val x = idx * slotW + (slotW - barW) / 2f
          val y = (size.height - h) / 2f
          drawRoundRect(
            color = barAccentColor,
            topLeft = Offset(x, y),
            size = Size(barW, h),
            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AcousticMetricTile(
        label = strings.soundLevelLabel,
        value = if (sample.hasMeasuredData) "${sample.avgDb}/${sample.peakDb} dB" else "-- dB",
        modifier = Modifier.weight(1f),
      )
      AcousticMetricTile(
        label = strings.soundDominantFreqLabel,
        value = if (sample.hasMeasuredData && sample.dominantHz > 0) "${sample.dominantHz} Hz" else "-- Hz",
        modifier = Modifier.weight(1f),
      )
      AcousticMetricTile(
        label = strings.soundKnockSpikesLabel,
        value = if (sample.hasMeasuredData) "${sample.spikeCount} (${"%.1f".format(sample.spikesPerSec)}/s)" else "0",
        modifier = Modifier.weight(1f),
      )
    }

    if (sample.hasMeasuredData) {
      Spacer(modifier = Modifier.height(10.dp))
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SpectralBandMeter(strings.soundBandKnockLabel, sample.knockBandPct, Color(0xFFFF7043))
        SpectralBandMeter(strings.soundBandChainLabel, sample.chainBandPct, Color(0xFFFFB300))
        SpectralBandMeter(strings.soundBandWhineLabel, sample.whineBandPct, Color(0xFF00E5FF))
        SpectralBandMeter(strings.soundBandSquealLabel, sample.squealBandPct, Color(0xFFE040FB))
      }
    }

    sample.errorMessage?.let { err ->
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = if (err == "microphone_permission_required") strings.soundPermissionRequired else err,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = onToggleCapture,
        colors = if (sample.isRecording) {
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          )
        } else {
          ButtonDefaults.buttonColors()
        },
        modifier = Modifier
          .weight(1f)
          .minimumInteractiveComponentSize()
          .testTag("sound_toggle_btn"),
      ) {
        Icon(
          imageVector = if (sample.isRecording) Icons.Default.Stop else Icons.Default.GraphicEq,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
          text = if (sample.isRecording) strings.soundStopMeasureBtn else strings.soundStartMeasureBtn,
          maxLines = 1,
        )
      }

      if (sample.hasMeasuredData) {
        OutlinedButton(
          onClick = onAnalyzeWithAi,
          enabled = !isAnalyzingAi,
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("sound_ai_analyze_btn"),
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(strings.soundAnalyzeWithAiBtn, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun SpectralBandMeter(
  label: String,
  percent: Int,
  color: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(text = "$percent%", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold)
    }
    LinearProgressIndicator(
      progress = { (percent / 100f).coerceIn(0f, 1f) },
      color = color,
      trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      modifier = Modifier
        .fillMaxWidth()
        .height(5.dp),
    )
  }
}

@Composable
private fun AcousticMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        fontFamily = MonoFontFamily,
        maxLines = 1,
      )
    }
  }
}

private fun quickVoicePrompts(lang: AppLanguage): List<String> = when (lang) {
  AppLanguage.AZERBAIJANI -> listOf(
    "Soyuq xodda tıqqıltı nədəndir?",
    "Tormoz basanda səs gəlir",
    "Sürətlənmədə titrəmə var",
    "Paneldə sarı mühərrik işığı yandı",
  )
  AppLanguage.TURKISH -> listOf(
    "Soğuk çalıştırmada şakırtı neden olur?",
    "Frene basınca ciyaklama var",
    "Hızlanırken titreme oluyor",
    "Motor arıza lambası yandı",
  )
  AppLanguage.RUSSIAN -> listOf(
    "Стук на холодную — опасно ли ехать?",
    "Свист при торможении",
    "Вибрация при разгоне",
    "Загорелся Check Engine",
  )
  AppLanguage.ARABIC -> listOf(
    "طقطقة المحرك عند التشغيل البارد",
    "صفير عند الضغط على الفرامل",
    "اهتزاز أثناء التسارع",
    "ظهور لمبة فحص المحرك",
  )
  else -> listOf(
    "Cold start ticking — safe to drive?",
    "Brakes squealing when slowing down",
    "Vibration during acceleration",
    "Check Engine light just came on",
  )
}
