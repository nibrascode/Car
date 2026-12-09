package com.nibrascode.araba.ui.maintenance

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.ScheduleStatus
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun MaintenanceScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: MaintenanceViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTab by remember { mutableIntStateOf(0) }
  var showLogDialog by remember { mutableStateOf(false) }
  var showScheduleDialog by remember { mutableStateOf(false) }

  val photoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = viewModel::onPickAttachment,
  )

  val vehicle = uiState.activeVehicle

  if (showScheduleDialog && vehicle != null) {
    ConfigureScheduleDialog(
      preferences = preferences,
      onDismiss = { showScheduleDialog = false },
      onSave = { itemType, customTitle, intervalKm, intervalDays ->
        viewModel.saveSchedule(vehicle.id, itemType, customTitle, intervalKm, intervalDays)
        showScheduleDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.maintSavedMsg) }
      },
    )
  }

  if (showLogDialog && vehicle != null) {
    LogServiceDialog(
      currentOdometerKm = vehicle.currentOdometerKm,
      preferences = preferences,
      hasAttachment = uiState.pendingAttachmentPath != null,
      onPickAttachment = {
        photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onDismiss = {
        viewModel.clearPendingAttachment()
        showLogDialog = false
      },
      onSave = { itemType, customTitle, odoKm, intKm, intDays, cost, workshop, parts, notes ->
        viewModel.logService(
          vehicleId = vehicle.id,
          itemType = itemType,
          customTitle = customTitle,
          serviceDateMillis = System.currentTimeMillis(),
          odometerKm = odoKm,
          intervalKm = intKm,
          intervalDays = intDays,
          cost = cost,
          workshop = workshop,
          partsUsed = parts,
          notes = notes,
        )
        showLogDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.maintSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.maintTitle,
        subtitle = vehicle?.displayTitle,
        onNavigateBack = onNavigateBack,
        actions = {
          if (vehicle != null) {
            TextButton(
              onClick = { showScheduleDialog = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("maint_configure_btn"),
            ) {
              Text(strings.maintConfigureScheduleBtn, maxLines = 1)
            }
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null) {
        FloatingActionButton(
          onClick = { showLogDialog = true },
          modifier = Modifier.testTag("maint_log_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.maintLogServiceBtn)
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
            icon = Icons.Default.Build,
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
              text = { Text(strings.maintTabSchedule) },
              modifier = Modifier.testTag("maint_tab_schedule"),
            )
            Tab(
              selected = selectedTab == 1,
              onClick = { selectedTab = 1 },
              text = { Text(strings.maintTabHistory) },
              modifier = Modifier.testTag("maint_tab_history"),
            )
          }

          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            item {
              FilterChip(
                selected = uiState.selectedGroup == null,
                onClick = { viewModel.selectGroup(null) },
                label = { Text(strings.commonFilterAll) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              )
            }
            items(MaintenanceGroup.entries) { group ->
              FilterChip(
                selected = uiState.selectedGroup == group,
                onClick = { viewModel.selectGroup(group) },
                label = { Text(strings.maintenanceGroupLabel(group)) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              )
            }
          }

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            uiState.oilSpecSummary?.let { spec ->
              item {
                CarCareSurfaceCard {
                  SectionHeader(
                    title = "${strings.maintModelSpecCardTitle} • ${vehicle.displayTitle}",
                    icon = Icons.Default.Info,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = "${strings.guideEngineOilLabel}: ${spec.engineOilInterval}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "${strings.guideOilSpecLabel}: ${spec.engineOilSpec}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = "${strings.guideGearboxOilLabel}: ${spec.gearboxOilInterval}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = spec.gearboxOilSpec,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                  OutlinedButton(
                    onClick = viewModel::requestAiServicePlan,
                    enabled = !uiState.isGeneratingAiPlan,
                    modifier = Modifier
                      .fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("maint_ai_plan_btn"),
                  ) {
                    if (uiState.isGeneratingAiPlan) {
                      CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                      Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(strings.maintAiPlanBtn, maxLines = 1)
                  }
                }
              }
            }

            if (uiState.isGeneratingAiPlan || uiState.aiPlanText.isNotBlank() || !uiState.aiPlanError.isNullOrBlank()) {
              item {
                CarCareSurfaceCard(modifier = Modifier.testTag("maint_ai_plan_card")) {
                  SectionHeader(title = strings.maintAiPlanBtn, icon = Icons.Default.AutoAwesome)
                  Spacer(modifier = Modifier.height(6.dp))
                  if (uiState.isGeneratingAiPlan && uiState.aiPlanText.isBlank()) {
                    Text(strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                  } else if (!uiState.aiPlanError.isNullOrBlank() && uiState.aiPlanText.isBlank()) {
                    Text(uiState.aiPlanError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                  } else {
                    Text(uiState.aiPlanText, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }

            if (selectedTab == 0) {
              if (uiState.schedules.isEmpty()) {
                item {
                  EmptyStatePanel(
                    icon = Icons.Default.Schedule,
                    title = strings.maintTabSchedule,
                    description = strings.maintEmptySchedules,
                    actionLabel = strings.maintConfigureScheduleBtn,
                    onAction = { showScheduleDialog = true },
                  )
                }
              } else {
                items(uiState.schedules, key = { it.id }) { schedule ->
                  ScheduleCard(
                    schedule = schedule,
                    currentOdometerKm = vehicle.currentOdometerKm,
                    preferences = preferences,
                    onDelete = { viewModel.deleteSchedule(schedule.id) },
                  )
                }
              }
            } else {
              if (uiState.records.isEmpty()) {
                item {
                  EmptyStatePanel(
                    icon = Icons.Default.Build,
                    title = strings.maintTabHistory,
                    description = strings.maintEmptyHistory,
                    actionLabel = strings.maintLogServiceBtn,
                    onAction = { showLogDialog = true },
                  )
                }
              } else {
                items(uiState.records, key = { it.id }) { record ->
                  MaintenanceRecordCard(
                    record = record,
                    preferences = preferences,
                    onDelete = { viewModel.deleteRecord(record) },
                  )
                }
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
private fun ScheduleCard(
  schedule: MaintenanceSchedule,
  currentOdometerKm: Int,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val status = VehicleHealthCalculator.scheduleStatus(schedule, currentOdometerKm)
  val title = schedule.customTitle.ifBlank { strings.maintenanceItemLabel(schedule.itemType) }

  val (bg, fg) = when (status) {
    ScheduleStatus.UPCOMING -> MaterialTheme.semanticColors.healthyContainer to MaterialTheme.semanticColors.onHealthyContainer
    ScheduleStatus.DUE_SOON -> MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
    ScheduleStatus.OVERDUE -> MaterialTheme.semanticColors.overdueContainer to MaterialTheme.semanticColors.onOverdueContainer
    ScheduleStatus.UNKNOWN -> MaterialTheme.semanticColors.unknownContainer to MaterialTheme.colorScheme.onSurfaceVariant
  }

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          text = strings.maintenanceGroupLabel(schedule.itemType.group),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(text = strings.scheduleStatusLabel(status), containerColor = bg, contentColor = fg)
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
    schedule.lastServiceOdometerKm?.let { odo ->
      val odoStr = FormattingUtils.formatDistance(odo, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
      val dateStr = schedule.lastServiceDateMillis?.let {
        FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)
      } ?: "-"
      Text(
        text = "${strings.maintLastServiceLabel}: $odoStr • $dateStr",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    val nextParts = buildList {
      schedule.nextServiceMileageKm?.let { nextKm ->
        add(FormattingUtils.formatDistance(nextKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle))
      }
      schedule.nextServiceDateMillis?.let { nextDate ->
        add(FormattingUtils.formatDate(nextDate, preferences.language, preferences.numeralStyle))
      }
    }
    if (nextParts.isNotEmpty()) {
      Text(
        text = "${strings.maintNextServiceLabel}: ${nextParts.joinToString(" • ")}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    schedule.nextServiceMileageKm?.let { nextKm ->
      val deltaKm = nextKm - currentOdometerKm
      val deltaText = FormattingUtils.formatDistance(
        kotlin.math.abs(deltaKm),
        preferences.distanceUnit,
        strings.unitKm,
        strings.unitMi,
        preferences.numeralStyle,
      )
      Text(
        text = if (deltaKm <= 0) "−$deltaText" else "+$deltaText",
        style = MaterialTheme.typography.labelSmall,
        color = if (deltaKm <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun MaintenanceRecordCard(
  record: MaintenanceRecord,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val title = record.customTitle.ifBlank { strings.maintenanceItemLabel(record.itemType) }
  val dateStr = FormattingUtils.formatDate(record.serviceDateMillis, preferences.language, preferences.numeralStyle)
  val odoStr = FormattingUtils.formatDistance(record.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
  val costStr = FormattingUtils.formatCurrency(record.cost, record.currency, preferences.language, preferences.numeralStyle)

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          text = "$dateStr • $odoStr",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = costStr,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }
    if (record.workshop.isNotBlank()) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(text = "${strings.commonWorkshop}: ${record.workshop}", style = MaterialTheme.typography.bodySmall)
    }
    if (record.partsUsed.isNotBlank()) {
      Text(text = "${strings.maintPartsUsedLabel}: ${record.partsUsed}", style = MaterialTheme.typography.bodySmall)
    }
    if (record.notes.isNotBlank()) {
      Text(
        text = record.notes,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ConfigureScheduleDialog(
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (MaintenanceItemType, String, Int?, Int?) -> Unit,
) {
  val strings = LocalAppStrings.current
  var itemType by remember { mutableStateOf(MaintenanceItemType.ENGINE_OIL) }
  var customTitle by remember { mutableStateOf("") }
  var intervalKm by remember(itemType) { mutableStateOf(itemType.suggestedKmInterval?.toString().orEmpty()) }
  var intervalDays by remember(itemType) { mutableStateOf(itemType.suggestedDaysInterval?.toString().orEmpty()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.maintConfigureScheduleBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.maintTitle,
          selectedValueText = strings.maintenanceItemLabel(itemType),
          options = MaintenanceItemType.entries.map {
            PickerOption(it, strings.maintenanceItemLabel(it), strings.maintenanceGroupLabel(it.group))
          },
          selectedValue = itemType,
          onSelect = { itemType = it },
          fieldTestTag = "maint_schedule_item_picker",
        )
        if (itemType == MaintenanceItemType.CUSTOM) {
          OutlinedTextField(
            value = customTitle,
            onValueChange = { customTitle = it },
            label = { Text(strings.maintCustomTitleLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        OutlinedTextField(
          value = intervalKm,
          onValueChange = { if (it.all(Char::isDigit)) intervalKm = it },
          label = { Text(strings.maintIntervalKmLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = intervalDays,
          onValueChange = { if (it.all(Char::isDigit)) intervalDays = it },
          label = { Text(strings.maintIntervalDaysLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = strings.maintRecommendationSourceNote,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            itemType,
            customTitle,
            intervalKm.toIntOrNull()?.let { FormattingUtils.displayValueToKm(it, preferences.distanceUnit) },
            intervalDays.toIntOrNull(),
          )
        },
        modifier = Modifier.testTag("maint_schedule_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun LogServiceDialog(
  currentOdometerKm: Int,
  preferences: UserPreferences,
  hasAttachment: Boolean,
  onPickAttachment: () -> Unit,
  onDismiss: () -> Unit,
  onSave: (MaintenanceItemType, String, Int, Int?, Int?, Double, String, String, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var itemType by remember { mutableStateOf(MaintenanceItemType.ENGINE_OIL) }
  var customTitle by remember { mutableStateOf("") }
  var odometerInput by remember {
    mutableStateOf(FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit).toString())
  }
  var intervalKm by remember(itemType) { mutableStateOf(itemType.suggestedKmInterval?.toString().orEmpty()) }
  var intervalDays by remember(itemType) { mutableStateOf(itemType.suggestedDaysInterval?.toString().orEmpty()) }
  var costInput by remember { mutableStateOf("") }
  var workshop by remember { mutableStateOf("") }
  var partsUsed by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.maintLogServiceBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.maintTitle,
          selectedValueText = strings.maintenanceItemLabel(itemType),
          options = MaintenanceItemType.entries.map {
            PickerOption(it, strings.maintenanceItemLabel(it), strings.maintenanceGroupLabel(it.group))
          },
          selectedValue = itemType,
          onSelect = { itemType = it },
          fieldTestTag = "maint_log_item_picker",
        )
        if (itemType == MaintenanceItemType.CUSTOM) {
          OutlinedTextField(
            value = customTitle,
            onValueChange = { customTitle = it },
            label = { Text(strings.maintCustomTitleLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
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
            value = costInput,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) costInput = it },
            label = { Text("${strings.commonCost} (${preferences.defaultCurrency.code})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = intervalKm,
            onValueChange = { if (it.all(Char::isDigit)) intervalKm = it },
            label = { Text(strings.maintIntervalKmLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = intervalDays,
            onValueChange = { if (it.all(Char::isDigit)) intervalDays = it },
            label = { Text(strings.maintIntervalDaysLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = workshop,
          onValueChange = { workshop = it },
          label = { Text(strings.commonWorkshop) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = partsUsed,
          onValueChange = { partsUsed = it },
          label = { Text(strings.maintPartsUsedLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(strings.commonNotes) },
          maxLines = 2,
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
          val odoVal = odometerInput.toIntOrNull() ?: 0
          onSave(
            itemType,
            customTitle,
            FormattingUtils.displayValueToKm(odoVal, preferences.distanceUnit),
            intervalKm.toIntOrNull(),
            intervalDays.toIntOrNull(),
            costInput.toDoubleOrNull() ?: 0.0,
            workshop,
            partsUsed,
            notes,
          )
        },
        modifier = Modifier.testTag("maint_log_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
