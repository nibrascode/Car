package com.nibrascode.araba.ui.inspection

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.CompactOutlinedPickerField
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.export.InspectionPdfExporter
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.AdvisoryRiskLevel
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.InspectionReport
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.InspectionChecklistCatalog
import com.nibrascode.araba.data.calculator.InspectionItemWeight
import com.nibrascode.araba.data.catalog.VehicleCatalog
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun InspectionChecklistScreen(
  preferences: UserPreferences,
  onNavigateBack: () -> Unit,
  viewModel: InspectionChecklistViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val pdfExporter = remember(context) { InspectionPdfExporter(context) }

  var titleInput by remember { mutableStateOf("") }
  var partyInput by remember { mutableStateOf("") }
  var odometerInput by remember { mutableStateOf("") }
  var notesInput by remember { mutableStateOf("") }
  var pendingPdfPayload by remember { mutableStateOf<Pair<InspectionReport, Vehicle>?>(null) }

  val selectedVehicle = uiState.selectedVehicle
  val effectiveVehicle = uiState.effectiveVehicle

  LaunchedEffect(uiState.targetMode, selectedVehicle?.id) {
    val baseKm = when (uiState.targetMode) {
      InspectionTargetMode.GARAGE -> selectedVehicle?.currentOdometerKm ?: uiState.candidateConfig.odometerKm
      InspectionTargetMode.CANDIDATE -> uiState.candidateConfig.odometerKm
    }
    odometerInput = FormattingUtils.kmToDisplayValue(
      baseKm,
      preferences.distanceUnit,
    ).toString()
  }

  val pdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf"),
  ) { uri ->
    val payload = pendingPdfPayload
    if (uri != null && payload != null) {
      scope.launch {
        val ok = pdfExporter.exportToUri(uri, payload.first, payload.second, strings, preferences)
        snackbarHostState.showSnackbar(
          if (ok) strings.inspectionExportSuccess else strings.expenseExportFailed,
        )
      }
    }
    pendingPdfPayload = null
  }

  val groupedItems = remember { InspectionChecklistCatalog.items.groupBy { it.category } }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.inspectionTitle,
        subtitle = effectiveVehicle?.let { "${it.modelYear} ${it.displayTitle}" },
        onNavigateBack = onNavigateBack,
        actions = {
          IconButton(
            onClick = { viewModel.resetDraft() },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("inspection_reset_btn"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = strings.quickActionsResetBtn)
          }
        },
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
      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "target_mode_toggle") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (selectedVehicle != null) {
                FilterChip(
                  selected = uiState.targetMode == InspectionTargetMode.GARAGE,
                  onClick = { viewModel.setTargetMode(InspectionTargetMode.GARAGE) },
                  label = { Text(strings.inspMyGarageCarToggle, maxLines = 1) },
                  leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("insp_mode_garage"),
                )
              }
              FilterChip(
                selected = uiState.targetMode == InspectionTargetMode.CANDIDATE,
                onClick = { viewModel.setTargetMode(InspectionTargetMode.CANDIDATE) },
                label = { Text(strings.inspInspectOtherCarToggle, maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("insp_mode_candidate"),
              )
            }
          }

          if (uiState.targetMode == InspectionTargetMode.GARAGE && uiState.vehicles.size > 1 && selectedVehicle != null) {
            item(key = "garage_vehicle_switcher") {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.vehicles, key = { it.id }) { v ->
                  FilterChip(
                    selected = v.id == selectedVehicle.id,
                    onClick = { viewModel.selectVehicle(v.id) },
                    label = { Text("${v.displayTitle} (${v.registrationPlate})") },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  )
                }
              }
            }
          }

          if (uiState.targetMode == InspectionTargetMode.CANDIDATE) {
            item(key = "candidate_vehicle_picker") {
              val cand = uiState.candidateConfig
              val makeOptions = remember {
                VehicleCatalog.makes.map { PickerOption(it.manufacturer, it.manufacturer) }
              }
              val modelOptions = remember(cand.manufacturer) {
                VehicleCatalog.modelsForMake(cand.manufacturer).map { PickerOption(it, it) }
              }
              val yearOptions = remember(cand.manufacturer, cand.model) {
                VehicleCatalog.yearsFor(cand.manufacturer, cand.model).map {
                  PickerOption(it, FormattingUtils.formatInt(it, preferences.numeralStyle, withGrouping = false))
                }
              }

              CarCareSurfaceCard(modifier = Modifier.testTag("insp_candidate_picker_card")) {
                Text(
                  text = strings.inspCandidateSetupTitle,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedPickerField(
                      label = strings.regManufacturer,
                      selectedValueText = cand.manufacturer,
                      options = makeOptions,
                      selectedValue = cand.manufacturer,
                      onSelect = viewModel::setCandidateManufacturer,
                      modifier = Modifier.testTag("insp_cand_make_picker"),
                    )
                  }
                  Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedPickerField(
                      label = strings.regModel,
                      selectedValueText = cand.model,
                      options = modelOptions,
                      selectedValue = cand.model,
                      onSelect = viewModel::setCandidateModel,
                      modifier = Modifier.testTag("insp_cand_model_picker"),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedPickerField(
                      label = strings.regModelYear,
                      selectedValueText = FormattingUtils.formatInt(cand.modelYear, preferences.numeralStyle, withGrouping = false),
                      options = yearOptions,
                      selectedValue = cand.modelYear,
                      onSelect = viewModel::setCandidateYear,
                      modifier = Modifier.testTag("insp_cand_year_picker"),
                    )
                  }
                  Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedPickerField(
                      label = strings.regFuelType,
                      selectedValueText = strings.fuelLabel(cand.fuelType),
                      options = FuelType.entries.map { PickerOption(it, strings.fuelLabel(it)) },
                      selectedValue = cand.fuelType,
                      onSelect = viewModel::setCandidateFuel,
                    )
                  }
                }
                Spacer(modifier = Modifier.height(8.dp))
                CompactOutlinedPickerField(
                  label = strings.regTransmission,
                  selectedValueText = strings.transmissionLabel(cand.transmission),
                  options = TransmissionType.entries.map { PickerOption(it, strings.transmissionLabel(it)) },
                  selectedValue = cand.transmission,
                  onSelect = viewModel::setCandidateTransmission,
                )
              }
            }
          }

          item(key = "score_card") {
            val eval = uiState.evaluation
            val score = eval.weightedScorePercent
            val (bg, fg, barColor, verdict) = when {
              eval.isDealBreaker || score < 60 -> Quad(
                MaterialTheme.semanticColors.overdueContainer,
                MaterialTheme.semanticColors.onOverdueContainer,
                MaterialTheme.semanticColors.overdue,
                strings.inspectionVerdictRisky,
              )
              score >= 85 -> Quad(
                MaterialTheme.semanticColors.healthyContainer,
                MaterialTheme.semanticColors.onHealthyContainer,
                MaterialTheme.semanticColors.healthy,
                strings.inspectionVerdictReady,
              )
              else -> Quad(
                MaterialTheme.semanticColors.attentionContainer,
                MaterialTheme.semanticColors.onAttentionContainer,
                MaterialTheme.semanticColors.attention,
                strings.inspectionVerdictNegotiate,
              )
            }
            val scoreStr = "${FormattingUtils.formatInt(score, preferences.numeralStyle)}%"
            CarCareSurfaceCard(modifier = Modifier.testTag("inspection_score_card")) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.inspectionScoreLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = scoreStr,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
                StatusPill(
                  text = verdict,
                  containerColor = bg,
                  contentColor = fg,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              LinearProgressIndicator(
                progress = { score / 100f },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              val passCount = uiState.draftStatuses.values.count { it == InspectionStatus.PASS }
              val attnCount = uiState.draftStatuses.values.count { it == InspectionStatus.ATTENTION }
              val failCount = uiState.draftStatuses.values.count { it == InspectionStatus.FAIL }
              Text(
                text = "${strings.inspectionStatusPass}: $passCount • ${strings.inspectionStatusAttention}: $attnCount • ${strings.inspectionStatusFail}: $failCount",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              if (eval.criticalFailCount > 0 || eval.suggestedDiscountPercent > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (eval.criticalFailCount > 0) {
                    StatusPill(
                      text = "${strings.inspCriticalRedFlagsLabel}: ${eval.criticalFailCount}",
                      containerColor = MaterialTheme.semanticColors.overdueContainer,
                      contentColor = MaterialTheme.semanticColors.onOverdueContainer,
                      icon = Icons.Default.Error,
                    )
                  }
                  if (eval.suggestedDiscountPercent > 0) {
                    StatusPill(
                      text = "${strings.inspNegotiationDiscountLabel}: -${eval.suggestedDiscountPercent}%",
                      containerColor = MaterialTheme.semanticColors.attentionContainer,
                      contentColor = MaterialTheme.semanticColors.onAttentionContainer,
                    )
                  }
                }
              }

              if (eval.isDealBreaker) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.semanticColors.overdueContainer.copy(alpha = 0.8f),
                ) {
                  Text(
                    text = strings.inspDealBreakerAlert,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.semanticColors.onOverdueContainer,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(10.dp),
                  )
                }
              }

              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = viewModel::requestAiBuyVerdict,
                enabled = !uiState.isGeneratingAiVerdict,
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("inspection_ai_verdict_btn"),
              ) {
                if (uiState.isGeneratingAiVerdict) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.size(8.dp))
                Text(strings.inspAiVerdictBtn)
              }

              if (uiState.aiVerdictError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = uiState.aiVerdictError.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }

              if (uiState.aiVerdictText.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                ) {
                  Text(
                    text = uiState.aiVerdictText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(12.dp)
                      .testTag("inspection_ai_verdict_text"),
                  )
                }
              }
            }
          }

          if (uiState.modelSpecificItems.isNotEmpty()) {
            item(key = "cat_header_model_specific") {
              SectionHeader(
                title = strings.inspCatModelSpecific,
                icon = Icons.Default.VerifiedUser,
              )
            }
            uiState.modelAdvisory?.let { advisory ->
              item(key = "model_risk_overview") {
                val (riskBg, riskFg, riskText) = when (advisory.riskLevel) {
                  AdvisoryRiskLevel.LOW -> Triple(
                    MaterialTheme.semanticColors.healthyContainer,
                    MaterialTheme.semanticColors.onHealthyContainer,
                    strings.advisoryRiskLow,
                  )
                  AdvisoryRiskLevel.MODERATE -> Triple(
                    MaterialTheme.semanticColors.attentionContainer,
                    MaterialTheme.semanticColors.onAttentionContainer,
                    strings.advisoryRiskModerate,
                  )
                  AdvisoryRiskLevel.HIGH -> Triple(
                    MaterialTheme.semanticColors.overdueContainer,
                    MaterialTheme.semanticColors.onOverdueContainer,
                    strings.advisoryRiskHigh,
                  )
                }
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = riskBg.copy(alpha = 0.72f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(Icons.Default.Warning, contentDescription = null, tint = riskFg, modifier = Modifier.size(16.dp))
                      Text(
                        text = riskText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = riskFg,
                      )
                    }
                    Text(
                      text = advisory.overviewNote,
                      style = MaterialTheme.typography.bodySmall,
                      color = riskFg,
                    )
                  }
                }
              }
            }
            item(key = "cat_card_model_specific") {
              CarCareSurfaceCard(modifier = Modifier.testTag("insp_model_specific_card")) {
                uiState.modelSpecificItems.forEachIndexed { idx, specItem ->
                  if (idx > 0) {
                    HorizontalDivider(
                      modifier = Modifier.padding(vertical = 8.dp),
                      color = MaterialTheme.colorScheme.outlineVariant,
                    )
                  }
                  val currentStatus = uiState.draftStatuses[specItem.key] ?: InspectionStatus.PASS
                  val specWeight = InspectionChecklistCatalog.weightForKey(specItem.key)
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.Top,
                    ) {
                      Text(
                        text = specItem.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                      )
                      if (specWeight != InspectionItemWeight.STANDARD) {
                        Spacer(modifier = Modifier.size(6.dp))
                        StatusPill(
                          text = if (specWeight == InspectionItemWeight.CRITICAL) "3x" else "2x",
                          containerColor = if (specWeight == InspectionItemWeight.CRITICAL) {
                            MaterialTheme.semanticColors.overdueContainer
                          } else {
                            MaterialTheme.semanticColors.attentionContainer
                          },
                          contentColor = if (specWeight == InspectionItemWeight.CRITICAL) {
                            MaterialTheme.semanticColors.onOverdueContainer
                          } else {
                            MaterialTheme.semanticColors.onAttentionContainer
                          },
                        )
                      }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      InspectionStatus.entries.forEach { st ->
                        FilterChip(
                          selected = currentStatus == st,
                          onClick = { viewModel.setItemStatus(specItem.key, st) },
                          label = { Text(strings.inspectionStatusLabel(st), maxLines = 1) },
                          modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("insp_item_${specItem.key}_${st.key}"),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          item(key = "report_metadata_form") {
            CarCareSurfaceCard {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = titleInput,
                  onValueChange = { titleInput = it },
                  label = { Text(strings.inspectionReportTitleLabel) },
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspection_title_input"),
                )
                OutlinedTextField(
                  value = partyInput,
                  onValueChange = { partyInput = it },
                  label = { Text(strings.inspectionPartyLabel) },
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspection_party_input"),
                )
                OutlinedTextField(
                  value = odometerInput,
                  onValueChange = { raw ->
                    if (raw.isEmpty() || raw.all(Char::isDigit)) {
                      odometerInput = raw
                      val parsed = raw.toIntOrNull()
                      if (parsed != null && uiState.targetMode == InspectionTargetMode.CANDIDATE) {
                        viewModel.setCandidateOdometerKm(
                          FormattingUtils.displayValueToKm(parsed, preferences.distanceUnit),
                        )
                      }
                    }
                  },
                  label = {
                    Text("${strings.commonOdometer} (${strings.distanceUnitLabel(preferences.distanceUnit)})")
                  },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspection_odometer_input"),
                )
                OutlinedTextField(
                  value = notesInput,
                  onValueChange = { notesInput = it },
                  label = { Text(strings.commonNotes) },
                  maxLines = 2,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspection_notes_input"),
                )
              }
            }
          }

          groupedItems.forEach { (category, defs) ->
            item(key = "cat_header_${category.key}") {
              SectionHeader(
                title = strings.inspectionCategoryLabel(category),
                icon = Icons.Default.FactCheck,
              )
            }
            item(key = "cat_card_${category.key}") {
              CarCareSurfaceCard {
                defs.forEachIndexed { idx, def ->
                  if (idx > 0) {
                    HorizontalDivider(
                      modifier = Modifier.padding(vertical = 8.dp),
                      color = MaterialTheme.colorScheme.outlineVariant,
                    )
                  }
                  val currentStatus = uiState.draftStatuses[def.key] ?: InspectionStatus.PASS
                  val itemWeight = InspectionChecklistCatalog.weightForKey(def.key)
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = strings.inspectionItemLabel(def.key),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                      )
                      if (itemWeight != InspectionItemWeight.STANDARD) {
                        Spacer(modifier = Modifier.size(6.dp))
                        StatusPill(
                          text = if (itemWeight == InspectionItemWeight.CRITICAL) "3x" else "2x",
                          containerColor = if (itemWeight == InspectionItemWeight.CRITICAL) {
                            MaterialTheme.semanticColors.overdueContainer.copy(alpha = 0.7f)
                          } else {
                            MaterialTheme.semanticColors.attentionContainer.copy(alpha = 0.7f)
                          },
                          contentColor = if (itemWeight == InspectionItemWeight.CRITICAL) {
                            MaterialTheme.semanticColors.onOverdueContainer
                          } else {
                            MaterialTheme.semanticColors.onAttentionContainer
                          },
                        )
                      }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      InspectionStatus.entries.forEach { st ->
                        FilterChip(
                          selected = currentStatus == st,
                          onClick = { viewModel.setItemStatus(def.key, st) },
                          label = { Text(strings.inspectionStatusLabel(st), maxLines = 1) },
                          modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("insp_item_${def.key}_${st.key}"),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          item(key = "save_and_export_actions") {
            val rawOdo = odometerInput.toIntOrNull()
              ?: FormattingUtils.kmToDisplayValue(
                effectiveVehicle?.currentOdometerKm ?: 0,
                preferences.distanceUnit,
              )
            val odoKm = FormattingUtils.displayValueToKm(rawOdo, preferences.distanceUnit)
            val defaultTitle = effectiveVehicle?.let { "${it.modelYear} ${it.displayTitle}" }
              ?: strings.inspectionTitle

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (selectedVehicle != null) {
                Button(
                  onClick = {
                    val effectiveTitle = titleInput.trim().ifBlank { defaultTitle }
                    viewModel.saveInspectionReport(
                      vehicleId = selectedVehicle.id,
                      title = effectiveTitle,
                      party = partyInput,
                      odometerKm = odoKm,
                      notes = notesInput,
                      onSaved = {
                        titleInput = ""
                        partyInput = ""
                        notesInput = ""
                        scope.launch { snackbarHostState.showSnackbar(strings.inspectionSavedMsg) }
                      },
                    )
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("inspection_save_btn"),
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(8.dp))
                  Text(strings.save)
                }
              }

              OutlinedButton(
                onClick = {
                  val targetCar = effectiveVehicle ?: return@OutlinedButton
                  val modelSummary = uiState.modelSpecificItems.joinToString("\n") { item ->
                    val st = uiState.draftStatuses[item.key] ?: InspectionStatus.PASS
                    "- [${st.name}] ${item.label}"
                  }
                  val combinedNotes = listOfNotNull(
                    notesInput.trim().takeIf { it.isNotBlank() },
                    modelSummary.takeIf { it.isNotBlank() },
                  ).joinToString("\n")
                  val liveReport = InspectionReport(
                    id = 0L,
                    vehicleId = targetCar.id,
                    title = titleInput.trim().ifBlank { defaultTitle },
                    inspectorOrSeller = partyInput.trim(),
                    inspectedAtMillis = System.currentTimeMillis(),
                    odometerKm = odoKm,
                    itemStatuses = uiState.draftStatuses,
                    scorePercent = uiState.liveScorePercent,
                    notes = combinedNotes,
                  )
                  pendingPdfPayload = liveReport to targetCar
                  pdfLauncher.launch("nibras_araba_inspection_${targetCar.manufacturer.lowercase()}.pdf")
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("inspection_export_live_pdf_btn"),
              ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(strings.inspectionExportPdfBtn)
              }
            }
          }

          if (selectedVehicle != null) {
            item(key = "history_header") {
              SectionHeader(title = strings.inspectionSavedHistoryTitle)
            }

            if (uiState.reports.isEmpty()) {
              item(key = "history_empty") {
                CarCareSurfaceCard {
                  Text(
                    text = strings.inspectionEmptyHistory,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else {
              items(uiState.reports, key = { "report_${it.id}" }) { report ->
                SavedInspectionReportCard(
                  report = report,
                  preferences = preferences,
                  onExportPdf = {
                    val exportCar = effectiveVehicle ?: selectedVehicle
                    pendingPdfPayload = report to exportCar
                    pdfLauncher.launch("nibras_araba_inspection_${report.id}.pdf")
                  },
                  onDelete = { viewModel.deleteReport(report.id) },
                )
              }
            }
          }

          item { Spacer(modifier = Modifier.height(24.dp)) }
        }
      }
    }
  }
}

@Composable
private fun SavedInspectionReportCard(
  report: InspectionReport,
  preferences: UserPreferences,
  onExportPdf: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val dateStr = FormattingUtils.formatDate(report.inspectedAtMillis, preferences.language, preferences.numeralStyle)
  val odoStr = FormattingUtils.formatDistance(
    report.odometerKm,
    preferences.distanceUnit,
    strings.unitKm,
    strings.unitMi,
    preferences.numeralStyle,
  )
  val (bg, fg) = when {
    report.scorePercent >= 85 ->
      MaterialTheme.semanticColors.healthyContainer to MaterialTheme.semanticColors.onHealthyContainer
    report.scorePercent >= 60 ->
      MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
    else ->
      MaterialTheme.semanticColors.overdueContainer to MaterialTheme.semanticColors.onOverdueContainer
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("inspection_report_${report.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = report.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = buildString {
            append(dateStr)
            append(" • ")
            append(odoStr)
            if (report.inspectorOrSeller.isNotBlank()) {
              append(" • ")
              append(report.inspectorOrSeller)
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = "${FormattingUtils.formatInt(report.scorePercent, preferences.numeralStyle)}%",
        containerColor = bg,
        contentColor = fg,
      )
    }

    if (report.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = report.notes,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedButton(
        onClick = onExportPdf,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("inspection_export_pdf_${report.id}"),
      ) {
        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text(strings.inspectionExportPdfBtn)
      }
      TextButton(
        onClick = onDelete,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("inspection_delete_${report.id}"),
      ) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete, tint = MaterialTheme.colorScheme.error)
      }
    }
  }
}

private data class Quad<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
