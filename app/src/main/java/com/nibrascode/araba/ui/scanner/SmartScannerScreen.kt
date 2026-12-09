package com.nibrascode.araba.ui.scanner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.LiveDashboardLightLens
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.data.repository.DashboardLightDiagnosisResult
import com.nibrascode.araba.data.repository.VehicleDamageDiagnosisResult
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun SmartScannerScreen(
  preferences: UserPreferences,
  initialMode: String = "dash_light",
  onNavigateBack: (() -> Unit)? = null,
  onOpenFuel: () -> Unit = {},
  onOpenRegistration: (Long?) -> Unit = {},
  viewModel: SmartScannerViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  LaunchedEffect(initialMode) {
    viewModel.applyInitialMode(initialMode)
  }

  val pickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) viewModel.scanUri(uri)
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
      viewModel.scanUri(uri)
    }
  }

  val contextQuickTags = remember(uiState.mode, preferences.language) {
    quickContextTagsForMode(uiState.mode, preferences.language)
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.scannerTitle,
        subtitle = uiState.activeVehicle?.displayTitle ?: strings.scannerSubtitle,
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
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              FilterChip(
                selected = uiState.mode == ScannerMode.DASHBOARD_LIGHT,
                onClick = { viewModel.setMode(ScannerMode.DASHBOARD_LIGHT) },
                label = { Text(strings.scannerModeDashboardLight) },
                leadingIcon = { Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("scanner_mode_dash_light"),
              )
            }
            item {
              FilterChip(
                selected = uiState.mode == ScannerMode.DAMAGE,
                onClick = { viewModel.setMode(ScannerMode.DAMAGE) },
                label = { Text(strings.scannerModeDamage) },
                leadingIcon = { Icon(Icons.Default.BuildCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("scanner_mode_damage"),
              )
            }
            item {
              FilterChip(
                selected = uiState.mode == ScannerMode.RECEIPT,
                onClick = { viewModel.setMode(ScannerMode.RECEIPT) },
                label = { Text(strings.scannerModeReceipt) },
                leadingIcon = { Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("scanner_mode_receipt"),
              )
            }
            item {
              FilterChip(
                selected = uiState.mode == ScannerMode.VIN,
                onClick = { viewModel.setMode(ScannerMode.VIN) },
                label = { Text(strings.scannerModeVin) },
                leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("scanner_mode_vin"),
              )
            }
          }
        }

        item {
          CarCareSurfaceCard {
            Text(text = strings.scannerSubtitle, style = MaterialTheme.typography.bodyMedium)

            if (uiState.mode == ScannerMode.DASHBOARD_LIGHT || uiState.mode == ScannerMode.DAMAGE) {
              Spacer(modifier = Modifier.height(10.dp))
              OutlinedTextField(
                value = uiState.userContextNote,
                onValueChange = viewModel::updateContextNote,
                label = { Text(strings.scannerContextNoteLabel) },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("scanner_context_note_input"),
              )
              if (contextQuickTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  items(contextQuickTags) { tag ->
                    AssistChip(
                      onClick = { viewModel.toggleQuickContextTag(tag) },
                      label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("scanner_pick_image_btn"),
              ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.scannerPickPhotoBtn)
              }
              OutlinedButton(
                onClick = {
                  val uri = viewModel.createTempCameraUri()
                  pendingCameraUri = uri
                  cameraLauncher.launch(uri)
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("scanner_take_photo_btn"),
              ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.scannerCameraBtn)
              }
            }
          }
        }

        if (uiState.selectedImageUri != null) {
          item {
            CarCareSurfaceCard {
              AsyncImage(
                model = uiState.selectedImageUri,
                contentDescription = strings.scannerTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(190.dp)
                  .clip(RoundedCornerShape(12.dp)),
              )
            }
          }
        }

        if (uiState.isScanning) {
          item {
            CarCareSurfaceCard {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                Text(text = strings.scannerScanningMsg, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        if (uiState.errorMessage != null) {
          item {
            CarCareSurfaceCard {
              Text(
                text = uiState.errorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }

        uiState.dashboardDiagnosis?.let { diag ->
          item {
            DashboardLightDiagnosisCard(
              diag = diag,
              strings = strings,
              canSaveIncident = uiState.activeVehicle != null,
              isSavingIncident = uiState.isSavingIncident,
              incidentSaved = uiState.incidentSavedForCurrentScan,
              onSaveIncident = {
                viewModel.saveDiagnosisAsIncident {
                  scope.launch { snackbarHostState.showSnackbar(strings.scannerSavedIncidentMsg) }
                }
              },
            )
          }
        }

        uiState.damageDiagnosis?.let { dmg ->
          item {
            DamageDiagnosisCard(
              dmg = dmg,
              strings = strings,
              canSaveIncident = uiState.activeVehicle != null,
              isSavingIncident = uiState.isSavingIncident,
              incidentSaved = uiState.incidentSavedForCurrentScan,
              onSaveIncident = {
                viewModel.saveDiagnosisAsIncident {
                  scope.launch { snackbarHostState.showSnackbar(strings.scannerSavedIncidentMsg) }
                }
              },
            )
          }
        }

        val vin = uiState.parsedVin
        if (vin != null) {
          item {
            CarCareSurfaceCard {
              Text(text = strings.scannerDetectedVinLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.height(4.dp))
              Text(text = vin.vin, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
              val hint = listOfNotNull(vin.suggestedManufacturer, vin.suggestedYear?.toString()).joinToString(" • ")
              if (hint.isNotBlank()) {
                Text(text = hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = {
                  viewModel.stageVinForRegistration()
                  onOpenRegistration(uiState.activeVehicle?.id)
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("scanner_apply_vin_btn"),
              ) {
                Text(strings.scannerApplyToRegBtn)
              }
            }
          }
        }

        val receipt = uiState.parsedReceipt
        if (receipt != null && (receipt.totalAmount != null || receipt.liters != null || receipt.odometerKm != null)) {
          item {
            CarCareSurfaceCard {
              SectionHeader(title = strings.scannerModeReceipt)
              Spacer(modifier = Modifier.height(8.dp))
              receipt.totalAmount?.let { amt ->
                val txt = FormattingUtils.formatCurrency(amt, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
                Text("${strings.scannerDetectedTotalLabel}: $txt", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              }
              receipt.liters?.let { l ->
                Text("${strings.scannerDetectedLitersLabel}: ${FormattingUtils.formatDecimal(l, 2, preferences.numeralStyle)} L", style = MaterialTheme.typography.bodyMedium)
              }
              receipt.pricePerLiter?.let { p ->
                Text("${strings.scannerDetectedPriceLabel}: ${FormattingUtils.formatDecimal(p, 3, preferences.numeralStyle)}", style = MaterialTheme.typography.bodyMedium)
              }
              receipt.odometerKm?.let { odo ->
                Text("${strings.scannerDetectedOdoLabel}: $odo ${strings.unitKm}", style = MaterialTheme.typography.bodyMedium)
              }
              receipt.stationHint?.let { st ->
                Text("${strings.scannerDetectedStationLabel}: $st", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Spacer(modifier = Modifier.height(10.dp))
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = {
                    viewModel.stageReceiptForFuel()
                    onOpenFuel()
                  },
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("scanner_apply_fuel_btn"),
                ) {
                  Icon(Icons.Default.LocalGasStation, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.scannerApplyToFuelBtn, maxLines = 1)
                }
                if (uiState.selectedImageUri != null && !uiState.isScanning) {
                  OutlinedButton(
                    onClick = viewModel::extractReceiptWithAiVision,
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("scanner_ai_receipt_btn"),
                  ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = strings.scannerAiReceiptBtn, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        } else if (
          uiState.selectedImageUri != null &&
          !uiState.isScanning &&
          vin == null &&
          uiState.dashboardDiagnosis == null &&
          uiState.damageDiagnosis == null &&
          uiState.errorMessage == null &&
          (uiState.mode == ScannerMode.RECEIPT || uiState.mode == ScannerMode.VIN)
        ) {
          item {
            CarCareSurfaceCard {
              Text(text = strings.scannerNoMatchMsg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (uiState.mode == ScannerMode.RECEIPT) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                  onClick = viewModel::extractReceiptWithAiVision,
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("scanner_ai_receipt_btn"),
                ) {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.scannerAiReceiptBtn, maxLines = 1)
                }
              }
            }
          }
        }

        if (uiState.rawText.isNotBlank()) {
          item {
            CarCareSurfaceCard {
              SectionHeader(title = strings.scannerRawTextLabel)
              Spacer(modifier = Modifier.height(6.dp))
              Text(text = uiState.rawText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
  }
}

private fun quickContextTagsForMode(mode: ScannerMode, lang: AppLanguage): List<String> = when (mode) {
  ScannerMode.DASHBOARD_LIGHT -> when (lang) {
    AppLanguage.AZERBAIJANI -> listOf("İşıq yanıb-sönür", "2+ işıq eyni anda yanır", "Güc itkisi / titrəmə var")
    AppLanguage.TURKISH -> listOf("Işık yanıp sönüyor", "2+ ikaz aynı anda yanıyor", "Çekiş düşüklüğü / sarsıntı")
    AppLanguage.RUSSIAN -> listOf("Индикатор мигает", "Горят 2+ лампы", "Потеря тяги / вибрация")
    AppLanguage.ARABIC -> listOf("اللمبة تومض", "إضاءة لمبتين معاً", "فقدان عزم / رجة")
    else -> listOf("Flashing light", "2+ lights on", "Power loss / misfire")
  }
  ScannerMode.DAMAGE -> when (lang) {
    AppLanguage.AZERBAIJANI -> listOf("Şin / təkər aşınması", "Əyləc diski / kalodka", "Yağ / antifriz sızması", "Alışdırma şamı")
    AppLanguage.TURKISH -> listOf("Lastik diş / yanak", "Fren diski / balata", "Yağ / antifriz kaçağı", "Buji durumu")
    AppLanguage.RUSSIAN -> listOf("Износ шины", "Тормозной диск / колодка", "Течь масла / антифриза", "Свеча зажигания")
    AppLanguage.ARABIC -> listOf("نقشة الإطار", "هوب / فحمات الفرامل", "تسريب زيت / تبريد", "شمعة احتراق")
    else -> listOf("Tire tread / sidewall", "Brake disc / pad", "Oil / coolant leak", "Spark plug condition")
  }
  else -> emptyList()
}

@Composable
private fun DashboardLightDiagnosisCard(
  diag: DashboardLightDiagnosisResult,
  strings: AppStrings,
  canSaveIncident: Boolean,
  isSavingIncident: Boolean,
  incidentSaved: Boolean,
  onSaveIncident: () -> Unit,
) {
  val (bg, fg, icon) = when (diag.severity) {
    WarningSeverity.CRITICAL_STOP -> Triple(
      MaterialTheme.semanticColors.overdueContainer,
      MaterialTheme.semanticColors.onOverdueContainer,
      Icons.Default.Error,
    )
    WarningSeverity.CAUTION_SERVICE -> Triple(
      MaterialTheme.semanticColors.attentionContainer,
      MaterialTheme.semanticColors.onAttentionContainer,
      Icons.Default.Warning,
    )
    WarningSeverity.INFO_ADVISORY -> Triple(
      MaterialTheme.semanticColors.healthyContainer,
      MaterialTheme.semanticColors.onHealthyContainer,
      Icons.Default.CheckCircle,
    )
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("scanner_dash_light_result")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        LiveDashboardLightLens(
          lightId = diag.matchedLightId,
          severity = diag.severity,
          flashing = true,
          size = 64.dp,
        )
        if (diag.secondaryLightIds.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            diag.secondaryLightIds.take(3).forEach { extraId ->
              LiveDashboardLightLens(
                lightId = extraId,
                severity = diag.severity,
                flashing = false,
                size = 30.dp,
              )
            }
          }
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = diag.detectedLightName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        StatusPill(
          text = if (diag.canDriveSafely) strings.scannerSafeToDrive else strings.scannerStopCarNow,
          containerColor = bg,
          contentColor = fg,
          icon = icon,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StatusPill(
        text = "${strings.scannerConfidenceLabel}: ${diag.confidenceLevel}",
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
      if (diag.urgencyWindow.isNotBlank()) {
        StatusPill(
          text = diag.urgencyWindow,
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (diag.combinedFaultPattern.isNotBlank()) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.semanticColors.attentionContainer.copy(alpha = 0.7f),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
          Text(
            text = strings.scannerCombinedFaultLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.semanticColors.onAttentionContainer,
          )
          Text(
            text = diag.combinedFaultPattern,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.semanticColors.onAttentionContainer,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = diag.meaningSummary,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )

    if (diag.likelyCauses.isNotEmpty()) {
      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = strings.scannerLikelyCausesLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )
      diag.likelyCauses.forEach { cause ->
        Text("• $cause", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
      }
    }

    if (diag.immediateActions.isNotEmpty()) {
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = strings.scannerNextChecksLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.secondary,
      )
      diag.immediateActions.forEach { step ->
        Text("• $step", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
      }
    }

    if (diag.workshopVerification.isNotBlank()) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
          Text(
            text = strings.scannerWorkshopCheckLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = diag.workshopVerification,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    }

    if (canSaveIncident) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onSaveIncident,
        enabled = !isSavingIncident && !incidentSaved,
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("scanner_save_incident_btn"),
      ) {
        Icon(
          imageVector = if (incidentSaved) Icons.Default.BookmarkAdded else Icons.Default.ReportProblem,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(if (incidentSaved) strings.scannerSavedIncidentMsg else strings.scannerSaveIncidentBtn)
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = strings.scannerVisualLimitHint,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun DamageDiagnosisCard(
  dmg: VehicleDamageDiagnosisResult,
  strings: AppStrings,
  canSaveIncident: Boolean,
  isSavingIncident: Boolean,
  incidentSaved: Boolean,
  onSaveIncident: () -> Unit,
) {
  val (bg, fg, icon) = when (dmg.severity) {
    WarningSeverity.CRITICAL_STOP -> Triple(
      MaterialTheme.semanticColors.overdueContainer,
      MaterialTheme.semanticColors.onOverdueContainer,
      Icons.Default.Error,
    )
    WarningSeverity.CAUTION_SERVICE -> Triple(
      MaterialTheme.semanticColors.attentionContainer,
      MaterialTheme.semanticColors.onAttentionContainer,
      Icons.Default.Warning,
    )
    WarningSeverity.INFO_ADVISORY -> Triple(
      MaterialTheme.semanticColors.healthyContainer,
      MaterialTheme.semanticColors.onHealthyContainer,
      Icons.Default.CheckCircle,
    )
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("scanner_damage_result")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = dmg.detectedArea,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f),
      )
      Spacer(modifier = Modifier.size(8.dp))
      StatusPill(
        text = if (dmg.canDriveSafely) strings.scannerSafeToDrive else strings.scannerStopCarNow,
        containerColor = bg,
        contentColor = fg,
        icon = icon,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StatusPill(
        text = "${strings.scannerConfidenceLabel}: ${dmg.confidenceLevel}",
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
      if (dmg.urgencyWindow.isNotBlank()) {
        StatusPill(
          text = dmg.urgencyWindow,
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(text = dmg.visualFindings, style = MaterialTheme.typography.bodyMedium)

    if (dmg.likelyCauses.isNotEmpty()) {
      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = strings.scannerLikelyCausesLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )
      dmg.likelyCauses.forEach { cause ->
        Text("• $cause", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
      }
    }

    if (dmg.immediateActions.isNotEmpty()) {
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = strings.scannerNextChecksLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.secondary,
      )
      dmg.immediateActions.forEach { step ->
        Text("• $step", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
      }
    }

    if (dmg.workshopVerification.isNotBlank()) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
          Text(
            text = strings.scannerWorkshopCheckLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = dmg.workshopVerification,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    }

    if (canSaveIncident) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onSaveIncident,
        enabled = !isSavingIncident && !incidentSaved,
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("scanner_save_damage_incident_btn"),
      ) {
        Icon(
          imageVector = if (incidentSaved) Icons.Default.BookmarkAdded else Icons.Default.ReportProblem,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(if (incidentSaved) strings.scannerSavedIncidentMsg else strings.scannerSaveIncidentBtn)
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = strings.scannerVisualLimitHint,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
