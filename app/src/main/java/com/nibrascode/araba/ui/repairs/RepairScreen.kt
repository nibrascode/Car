package com.nibrascode.araba.ui.repairs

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.CompactOutlinedPickerField
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun RepairScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: RepairViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAddDialog by remember { mutableStateOf(false) }

  val photoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = viewModel::onPickAttachment,
  )

  val vehicle = uiState.activeVehicle

  if (showAddDialog && vehicle != null) {
    AddRepairDialog(
      currentOdometerKm = vehicle.currentOdometerKm,
      preferences = preferences,
      hasAttachment = uiState.pendingAttachmentPath != null,
      onPickAttachment = {
        photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onDismiss = {
        viewModel.clearPendingAttachment()
        showAddDialog = false
      },
      onSave = { cat, problem, symptoms, suspected, diagnosis, performed, parts, labor, partsCost, workshop, warranty, odoKm ->
        viewModel.saveRepair(
          vehicleId = vehicle.id,
          systemCategory = cat,
          problemDescription = problem,
          symptoms = symptoms,
          suspectedCause = suspected,
          confirmedDiagnosis = diagnosis,
          repairPerformed = performed,
          replacedParts = parts,
          laborCost = labor,
          partsCost = partsCost,
          workshop = workshop,
          warrantyNotes = warranty,
          odometerKm = odoKm,
        )
        showAddDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.repairSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.repairTitle,
        subtitle = vehicle?.displayTitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null && selectedTab == 0) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("repair_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.repairAddBtn)
        }
      }
    },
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
      } else if (vehicle == null) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.Handyman,
            title = strings.dashboardEmptyTitle,
            description = strings.dashboardEmptyDesc,
          )
        }
      } else {
        Column(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        ) {
          TabRow(selectedTabIndex = selectedTab) {
            Tab(
              selected = selectedTab == 0,
              onClick = { selectedTab = 0 },
              text = { Text(strings.repairTabJournal) },
            )
            Tab(
              selected = selectedTab == 1,
              onClick = { selectedTab = 1 },
              text = { Text(strings.repairTabTimeline) },
            )
          }

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (selectedTab == 0) {
              if (uiState.repairs.isEmpty()) {
                item {
                  EmptyStatePanel(
                    icon = Icons.Default.Handyman,
                    title = strings.repairTitle,
                    description = strings.repairEmpty,
                    actionLabel = strings.repairAddBtn,
                    onAction = { showAddDialog = true },
                  )
                }
              } else {
                item {
                  val totalStr = FormattingUtils.formatCurrency(uiState.totalRepairCost, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
                  val laborStr = FormattingUtils.formatCurrency(uiState.totalLaborCost, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
                  val partsStr = FormattingUtils.formatCurrency(uiState.totalPartsCost, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
                  CarCareSurfaceCard {
                    Text(
                      text = strings.repairTotalSummaryLabel,
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = "$totalStr ($laborStr / $partsStr)",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                      onClick = viewModel::requestAiRepairAudit,
                      enabled = !uiState.isGeneratingAiAudit,
                      modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("repair_ai_audit_btn"),
                    ) {
                      if (uiState.isGeneratingAiAudit) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                      } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                      }
                      Spacer(modifier = Modifier.size(6.dp))
                      Text(strings.repairAiPatternBtn, maxLines = 1)
                    }
                  }
                }

                if (uiState.isGeneratingAiAudit || uiState.aiAuditText.isNotBlank() || !uiState.aiAuditError.isNullOrBlank()) {
                  item {
                    CarCareSurfaceCard(modifier = Modifier.testTag("repair_ai_audit_card")) {
                      SectionHeader(title = strings.repairAiPatternBtn, icon = Icons.Default.AutoAwesome)
                      Spacer(modifier = Modifier.height(6.dp))
                      if (uiState.isGeneratingAiAudit && uiState.aiAuditText.isBlank()) {
                        Text(strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                      } else if (!uiState.aiAuditError.isNullOrBlank() && uiState.aiAuditText.isBlank()) {
                        Text(uiState.aiAuditError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                      } else {
                        Text(uiState.aiAuditText, style = MaterialTheme.typography.bodyMedium)
                      }
                    }
                  }
                }

                items(uiState.repairs, key = { it.id }) { repair ->
                  RepairCard(
                    repair = repair,
                    isRecurring = repair.systemCategory in uiState.recurringCategories,
                    preferences = preferences,
                    onDelete = { viewModel.deleteRepair(repair) },
                  )
                }
              }
            } else {
              items(uiState.timeline) { event ->
                TimelineEventCard(event = event, preferences = preferences)
              }
            }
            item { Spacer(modifier = Modifier.height(64.dp)) }
          }
        }
      }
    }
  }
}

@Composable
private fun RepairCard(
  repair: RepairRecord,
  isRecurring: Boolean,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val dateStr = FormattingUtils.formatDate(repair.dateMillis, preferences.language, preferences.numeralStyle)
  val odoStr = FormattingUtils.formatDistance(repair.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
  val totalStr = FormattingUtils.formatCurrency(repair.totalCost, repair.currency, preferences.language, preferences.numeralStyle)

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = repair.problemDescription, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          text = "${strings.maintenanceGroupLabel(repair.systemCategory)} • $dateStr • $odoStr",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(text = totalStr, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }
    if (isRecurring) {
      Spacer(modifier = Modifier.height(6.dp))
      StatusPill(
        text = strings.repairRecurringAlert,
        containerColor = MaterialTheme.semanticColors.attentionContainer,
        contentColor = MaterialTheme.semanticColors.onAttentionContainer,
        icon = Icons.Default.Warning,
      )
    }
    if (repair.confirmedDiagnosis.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(text = "${strings.repairConfirmedDiagnosisLabel}: ${repair.confirmedDiagnosis}", style = MaterialTheme.typography.bodySmall)
    }
    if (repair.repairPerformed.isNotBlank()) {
      Text(text = "${strings.repairPerformedLabel}: ${repair.repairPerformed}", style = MaterialTheme.typography.bodySmall)
    }
    if (repair.replacedParts.isNotBlank()) {
      Text(text = "${strings.repairPartsLabel}: ${repair.replacedParts}", style = MaterialTheme.typography.bodySmall)
    }
    if (repair.workshop.isNotBlank()) {
      Text(
        text = "${strings.commonWorkshop}: ${repair.workshop}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun TimelineEventCard(
  event: TimelineEvent,
  preferences: UserPreferences,
) {
  val strings = LocalAppStrings.current
  val dateStr = FormattingUtils.formatDate(event.dateMillis, preferences.language, preferences.numeralStyle)
  val odoStr = FormattingUtils.formatDistance(event.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)

  val (icon, title, subtitle) = when (event) {
    is TimelineEvent.MaintenanceEvent -> Triple(
      Icons.Default.Build,
      event.record.customTitle.ifBlank { strings.maintenanceItemLabel(event.record.itemType) },
      FormattingUtils.formatCurrency(event.record.cost, event.record.currency, preferences.language, preferences.numeralStyle),
    )
    is TimelineEvent.RepairEvent -> Triple(
      Icons.Default.Handyman,
      event.record.problemDescription,
      FormattingUtils.formatCurrency(event.record.totalCost, event.record.currency, preferences.language, preferences.numeralStyle),
    )
    is TimelineEvent.FuelEvent -> Triple(
      Icons.Default.LocalGasStation,
      "${FormattingUtils.formatDecimal(event.log.liters, 1, preferences.numeralStyle)} L",
      FormattingUtils.formatCurrency(event.log.totalAmount, event.log.currency, preferences.language, preferences.numeralStyle),
    )
    is TimelineEvent.TireEvent -> Triple(
      Icons.Default.TireRepair,
      strings.tireActionLabel(event.record.actionType),
      event.record.brand.ifBlank { strings.tireConditionLabel(event.record.conditionStatus) },
    )
  }

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
          text = "$dateStr • $odoStr",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
  }
}

@Composable
private fun AddRepairDialog(
  currentOdometerKm: Int,
  preferences: UserPreferences,
  hasAttachment: Boolean,
  onPickAttachment: () -> Unit,
  onDismiss: () -> Unit,
  onSave: (MaintenanceGroup, String, String, String, String, String, String, Double, Double, String, String, Int) -> Unit,
) {
  val strings = LocalAppStrings.current
  var category by remember { mutableStateOf(MaintenanceGroup.ENGINE) }
  var problem by remember { mutableStateOf("") }
  var symptoms by remember { mutableStateOf("") }
  var suspected by remember { mutableStateOf("") }
  var diagnosis by remember { mutableStateOf("") }
  var performed by remember { mutableStateOf("") }
  var parts by remember { mutableStateOf("") }
  var laborCost by remember { mutableStateOf("") }
  var partsCost by remember { mutableStateOf("") }
  var workshop by remember { mutableStateOf("") }
  var warrantyNotes by remember { mutableStateOf("") }
  var odometerInput by remember {
    mutableStateOf(FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit).toString())
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.repairAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.expenseCategoryLabelShort,
          selectedValueText = strings.maintenanceGroupLabel(category),
          options = MaintenanceGroup.entries.map { PickerOption(it, strings.maintenanceGroupLabel(it)) },
          selectedValue = category,
          onSelect = { category = it },
          fieldTestTag = "repair_category_picker",
        )
        OutlinedTextField(
          value = problem,
          onValueChange = { problem = it },
          label = { Text(strings.repairProblemLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("repair_problem_input"),
        )
        OutlinedTextField(
          value = symptoms,
          onValueChange = { symptoms = it },
          label = { Text(strings.repairSymptomsLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = suspected,
          onValueChange = { suspected = it },
          label = { Text(strings.repairSuspectedCauseLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = diagnosis,
          onValueChange = { diagnosis = it },
          label = { Text(strings.repairConfirmedDiagnosisLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = performed,
          onValueChange = { performed = it },
          label = { Text(strings.repairPerformedLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = parts,
          onValueChange = { parts = it },
          label = { Text(strings.repairPartsLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = laborCost,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) laborCost = it },
            label = { Text(strings.repairLaborCostLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = partsCost,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) partsCost = it },
            label = { Text(strings.repairPartsCostLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = odometerInput,
            onValueChange = { if (it.all(Char::isDigit)) odometerInput = it },
            label = { Text(strings.dashboardCurrentOdometer) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = workshop,
            onValueChange = { workshop = it },
            label = { Text(strings.commonWorkshop) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = warrantyNotes,
          onValueChange = { warrantyNotes = it },
          label = { Text(strings.repairWarrantyNotesLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = onPickAttachment, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(if (hasAttachment) "✓ ${strings.maintAttachInvoice}" else strings.maintAttachInvoice)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (problem.isNotBlank()) {
            val odoKm = FormattingUtils.displayValueToKm(odometerInput.toIntOrNull() ?: 0, preferences.distanceUnit)
            onSave(
              category,
              problem,
              symptoms,
              suspected,
              diagnosis,
              performed,
              parts,
              laborCost.toDoubleOrNull() ?: 0.0,
              partsCost.toDoubleOrNull() ?: 0.0,
              workshop,
              warrantyNotes,
              odoKm,
            )
          }
        },
        modifier = Modifier.testTag("repair_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}
