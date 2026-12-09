package com.nibrascode.araba.ui.analytics

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.export.ExpenseReportExporter
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.BudgetEvaluation
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun ExpenseAnalyticsScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  onOpenComparison: () -> Unit = {},
  viewModel: ExpenseAnalyticsViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val exporter = remember(context) { ExpenseReportExporter(context) }

  var showAddDialog by remember { mutableStateOf(false) }
  var showBudgetDialog by remember { mutableStateOf(false) }
  var editingBudget by remember { mutableStateOf<ExpenseBudget?>(null) }

  val csvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val ok = exporter.exportCsvToUri(uri, uiState.items, strings, preferences, uiState.trips)
        snackbarHostState.showSnackbar(if (ok) strings.expenseExportSuccess else strings.expenseExportFailed)
      }
    }
  }

  val pdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val ok = exporter.exportPdfToUri(uri, strings.expenseTitle, uiState.items, strings, preferences, uiState.trips)
        snackbarHostState.showSnackbar(if (ok) strings.expenseExportSuccess else strings.expenseExportFailed)
      }
    }
  }

  if (showAddDialog && uiState.vehicles.isNotEmpty()) {
    AddManualExpenseDialog(
      vehicles = uiState.vehicles,
      preferences = preferences,
      onDismiss = { showAddDialog = false },
      onSave = { vehicleId, cat, title, amount, vendor, notes ->
        viewModel.addManualExpense(vehicleId, cat, title, amount, vendor, notes)
        showAddDialog = false
      },
    )
  }

  if (showBudgetDialog) {
    AddOrEditBudgetDialog(
      vehicles = uiState.vehicles,
      preferences = preferences,
      existing = editingBudget,
      onDismiss = {
        showBudgetDialog = false
        editingBudget = null
      },
      onSave = { vehicleId, category, period, limit, alert80, alert100 ->
        viewModel.saveBudget(
          existingId = editingBudget?.id ?: 0L,
          vehicleId = vehicleId,
          category = category,
          period = period,
          limitAmount = limit,
          alertAt80 = alert80,
          alertAt100 = alert100,
        )
        showBudgetDialog = false
        editingBudget = null
        scope.launch { snackbarHostState.showSnackbar(strings.budgetSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.expenseTitle,
        onNavigateBack = onNavigateBack,
        actions = {
          if (uiState.vehicles.isNotEmpty()) {
            IconButton(
              onClick = onOpenComparison,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("expense_open_comparison_btn"),
            ) {
              Icon(Icons.Default.CompareArrows, contentDescription = strings.compareTitle)
            }
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (uiState.vehicles.isNotEmpty()) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("expense_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.expenseAddBtn)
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
      } else {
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
                  selected = uiState.selectedPeriod == ExpensePeriodFilter.ALL,
                  onClick = { viewModel.selectPeriod(ExpensePeriodFilter.ALL) },
                  label = { Text(strings.expensePeriodAll) },
                )
              }
              item {
                FilterChip(
                  selected = uiState.selectedPeriod == ExpensePeriodFilter.LAST_30_DAYS,
                  onClick = { viewModel.selectPeriod(ExpensePeriodFilter.LAST_30_DAYS) },
                  label = { Text(strings.expensePeriod30d) },
                )
              }
              item {
                FilterChip(
                  selected = uiState.selectedPeriod == ExpensePeriodFilter.THIS_YEAR,
                  onClick = { viewModel.selectPeriod(ExpensePeriodFilter.THIS_YEAR) },
                  label = { Text(strings.expensePeriodYear) },
                )
              }
            }
          }

          if (uiState.vehicles.size > 1) {
            item {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                  FilterChip(
                    selected = uiState.selectedVehicleId == null,
                    onClick = { viewModel.selectVehicle(null) },
                    label = { Text(strings.commonFilterAll) },
                  )
                }
                items(uiState.vehicles, key = { it.id }) { v ->
                  FilterChip(
                    selected = uiState.selectedVehicleId == v.id,
                    onClick = { viewModel.selectVehicle(v.id) },
                    label = { Text(v.displayTitle) },
                  )
                }
              }
            }
          }

          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              item {
                FilterChip(
                  selected = uiState.selectedCategory == null,
                  onClick = { viewModel.selectCategory(null) },
                  label = { Text(strings.commonFilterAll) },
                )
              }
              items(ExpenseCategory.entries) { cat ->
                FilterChip(
                  selected = uiState.selectedCategory == cat,
                  onClick = { viewModel.selectCategory(cat) },
                  label = { Text(strings.expenseCategoryLabel(cat)) },
                )
              }
            }
          }

          item {
            TelemetryMetricTile(
              label = strings.expenseTotalLabel,
              value = FormattingUtils.formatCurrency(
                uiState.totalAmount,
                preferences.defaultCurrency,
                preferences.language,
                preferences.numeralStyle,
              ),
              icon = Icons.Default.AttachMoney,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          if (uiState.items.isNotEmpty()) {
            item {
              val ins = uiState.insights
              val topDriverValue = ins.topCategory?.let { cat ->
                "${strings.expenseCategoryLabel(cat)} (${FormattingUtils.formatInt(ins.topCategorySharePercent, preferences.numeralStyle)}%)"
              } ?: "—"
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                TelemetryMetricTile(
                  label = strings.expenseMonthlyAvgLabel,
                  value = FormattingUtils.formatCurrency(
                    ins.monthlyAverageSpend,
                    preferences.defaultCurrency,
                    preferences.language,
                    preferences.numeralStyle,
                  ),
                  icon = Icons.Default.Savings,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.expenseTopDriverLabel,
                  value = topDriverValue,
                  icon = Icons.Default.LocalGasStation,
                  modifier = Modifier.weight(1f),
                )
              }
              if (ins.costPerKm != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryMetricTile(
                  label = strings.expenseCostPerKmLabel,
                  value = FormattingUtils.formatCurrency(
                    ins.costPerKm,
                    preferences.defaultCurrency,
                    preferences.language,
                    preferences.numeralStyle,
                  ),
                  icon = Icons.Default.Speed,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }

          if (uiState.businessTripKm > 0 || uiState.personalTripKm > 0) {
            item {
              val bizStr = FormattingUtils.formatDistance(
                uiState.businessTripKm,
                preferences.distanceUnit,
                strings.unitKm,
                strings.unitMi,
                preferences.numeralStyle,
              )
              val persStr = FormattingUtils.formatDistance(
                uiState.personalTripKm,
                preferences.distanceUnit,
                strings.unitKm,
                strings.unitMi,
                preferences.numeralStyle,
              )
              CarCareSurfaceCard(modifier = Modifier.testTag("analytics_trips_summary")) {
                Text(
                  text = strings.analyticsTripsSummaryLabel,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "${strings.tripTypeBusiness}: $bizStr  •  ${strings.tripTypePersonal}: $persStr",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }

          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = { csvLauncher.launch("nibras_araba_expenses.csv") },
                enabled = uiState.items.isNotEmpty() || uiState.trips.isNotEmpty(),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("expense_export_csv"),
              ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.expenseExportCsvBtn, maxLines = 1)
              }
              OutlinedButton(
                onClick = { pdfLauncher.launch("nibras_araba_expenses.pdf") },
                enabled = uiState.items.isNotEmpty() || uiState.trips.isNotEmpty(),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("expense_export_pdf"),
              ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.expenseExportPdfBtn, maxLines = 1)
              }
            }
          }

          if (uiState.vehicles.isNotEmpty()) {
            item {
              OutlinedButton(
                onClick = onOpenComparison,
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("expense_compare_roi_btn"),
              ) {
                Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(strings.compareTitle, maxLines = 1)
              }
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SectionHeader(
                title = strings.budgetTitle,
                icon = Icons.Default.Savings,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = {
                  editingBudget = null
                  showBudgetDialog = true
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("budget_add_btn"),
              ) {
                Text(strings.budgetAddBtn)
              }
            }
          }

          if (uiState.budgets.isEmpty()) {
            item {
              CarCareSurfaceCard {
                Text(
                  text = strings.budgetEmpty,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            items(uiState.budgets, key = { "budget_${it.budget.id}" }) { eval ->
              BudgetEvaluationCard(
                evaluation = eval,
                isPaceOverrunWarning = eval.budget.id in uiState.paceWarningBudgetIds,
                preferences = preferences,
                onEdit = {
                  editingBudget = eval.budget
                  showBudgetDialog = true
                },
                onDelete = { viewModel.deleteBudget(eval.budget.id) },
              )
            }
          }

          if (uiState.byMonth.isNotEmpty()) {
            item {
              SectionHeader(title = strings.expenseMonthlyBreakdownTitle)
              Spacer(modifier = Modifier.height(6.dp))
              MonthlySpendBars(uiState.byMonth, preferences)
            }
          }

          if (uiState.byCategory.isNotEmpty()) {
            item {
              SectionHeader(title = strings.expenseCategoryBreakdownTitle)
              Spacer(modifier = Modifier.height(6.dp))
              CarCareSurfaceCard {
                val total = uiState.totalAmount.coerceAtLeast(1.0)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  uiState.byCategory.forEach { (cat, amt) ->
                    Column {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = strings.expenseCategoryLabel(cat), style = MaterialTheme.typography.bodyMedium)
                        Text(
                          text = FormattingUtils.formatCurrency(amt, preferences.defaultCurrency, preferences.language, preferences.numeralStyle),
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.SemiBold,
                        )
                      }
                      Spacer(modifier = Modifier.height(4.dp))
                      LinearProgressIndicator(
                        progress = { (amt / total).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          if (uiState.byVehicle.size > 1) {
            item {
              SectionHeader(title = strings.expenseVehicleCompareTitle)
              Spacer(modifier = Modifier.height(6.dp))
              CarCareSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  uiState.byVehicle.forEach { (name, amt) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(text = name, style = MaterialTheme.typography.bodyMedium)
                      Text(
                        text = FormattingUtils.formatCurrency(amt, preferences.defaultCurrency, preferences.language, preferences.numeralStyle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                }
              }
            }
          }

          if (uiState.items.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.AttachMoney,
                title = strings.expenseTitle,
                description = strings.expenseEmpty,
              )
            }
          } else {
            items(uiState.items, key = { "${it.sourceType}_${it.sourceId}" }) { item ->
              ExpenseFeedRow(
                item = item,
                preferences = preferences,
                onDeleteManual = if (item.sourceType == "expense") {
                  { viewModel.deleteManualExpense(item.sourceId) }
                } else null,
              )
            }
          }
          item { Spacer(modifier = Modifier.height(64.dp)) }
        }
      }
    }
  }
}

@Composable
private fun BudgetEvaluationCard(
  evaluation: BudgetEvaluation,
  isPaceOverrunWarning: Boolean,
  preferences: UserPreferences,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val scopeTitle = evaluation.vehicleName ?: strings.budgetScopeAllVehicles
  val categoryTitle = evaluation.budget.category?.let { strings.expenseCategoryLabel(it) }
    ?: strings.budgetScopeAllCategories
  val periodTitle = strings.budgetPeriodLabel(evaluation.budget.period)

  val (bgColor, fgColor, barColor) = when (evaluation.status) {
    BudgetAlertStatus.ON_TRACK -> Triple(
      MaterialTheme.semanticColors.healthyContainer,
      MaterialTheme.semanticColors.onHealthyContainer,
      MaterialTheme.semanticColors.healthy,
    )
    BudgetAlertStatus.APPROACHING_80 -> Triple(
      MaterialTheme.semanticColors.attentionContainer,
      MaterialTheme.semanticColors.onAttentionContainer,
      MaterialTheme.semanticColors.attention,
    )
    BudgetAlertStatus.EXCEEDED_100 -> Triple(
      MaterialTheme.semanticColors.overdueContainer,
      MaterialTheme.semanticColors.onOverdueContainer,
      MaterialTheme.semanticColors.overdue,
    )
  }

  val spentStr = FormattingUtils.formatCurrency(
    evaluation.spentAmount,
    evaluation.budget.currency,
    preferences.language,
    preferences.numeralStyle,
  )
  val limitStr = FormattingUtils.formatCurrency(
    evaluation.budget.limitAmount,
    evaluation.budget.currency,
    preferences.language,
    preferences.numeralStyle,
  )
  val remStr = FormattingUtils.formatCurrency(
    evaluation.remainingAmount,
    evaluation.budget.currency,
    preferences.language,
    preferences.numeralStyle,
  )

  CarCareSurfaceCard(
    modifier = Modifier.testTag("budget_card_${evaluation.budget.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "$scopeTitle • $categoryTitle",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "$periodTitle • ${evaluation.periodKey}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = strings.budgetAlertLabel(evaluation.status),
        containerColor = bgColor,
        contentColor = fgColor,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))
    if (isPaceOverrunWarning) {
      StatusPill(
        text = strings.expenseBudgetOverrunWarn,
        containerColor = MaterialTheme.semanticColors.attentionContainer,
        contentColor = MaterialTheme.semanticColors.onAttentionContainer,
        icon = Icons.Default.Warning,
      )
      Spacer(modifier = Modifier.height(8.dp))
    }
    LinearProgressIndicator(
      progress = { evaluation.progressRatio },
      color = barColor,
      trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${strings.budgetSpentLabel}: $spentStr / $limitStr (${FormattingUtils.formatInt(evaluation.percentUsed, preferences.numeralStyle)}%)",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = "${strings.budgetRemainingLabel}: $remStr",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Row {
        IconButton(
          onClick = onEdit,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("budget_edit_${evaluation.budget.id}"),
        ) {
          Icon(Icons.Default.Edit, contentDescription = strings.garageEditAction)
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("budget_delete_${evaluation.budget.id}"),
        ) {
          Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
        }
      }
    }
  }
}

@Composable
private fun AddOrEditBudgetDialog(
  vehicles: List<Vehicle>,
  preferences: UserPreferences,
  existing: ExpenseBudget?,
  onDismiss: () -> Unit,
  onSave: (Long?, ExpenseCategory?, BudgetPeriod, Double, Boolean, Boolean) -> Unit,
) {
  val strings = LocalAppStrings.current
  var selectedVehicleId by remember(existing) { mutableStateOf(existing?.vehicleId) }
  var selectedCategory by remember(existing) { mutableStateOf(existing?.category) }
  var period by remember(existing) { mutableStateOf(existing?.period ?: BudgetPeriod.MONTHLY) }
  var limitInput by remember(existing) {
    mutableStateOf(existing?.limitAmount?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "")
  }
  var alert80 by remember(existing) { mutableStateOf(existing?.alertAt80Percent ?: true) }
  var alert100 by remember(existing) { mutableStateOf(existing?.alertAt100Percent ?: true) }

  val vehicleOptions = buildList {
    add(PickerOption<Long?>(null, strings.budgetScopeAllVehicles))
    vehicles.forEach { add(PickerOption<Long?>(it.id, it.displayTitle, it.registrationPlate)) }
  }
  val selectedVehicleText = vehicles.firstOrNull { it.id == selectedVehicleId }?.displayTitle
    ?: strings.budgetScopeAllVehicles

  val categoryOptions = buildList {
    add(PickerOption<ExpenseCategory?>(null, strings.budgetScopeAllCategories))
    ExpenseCategory.entries.forEach { add(PickerOption<ExpenseCategory?>(it, strings.expenseCategoryLabel(it))) }
  }
  val selectedCategoryText = selectedCategory?.let { strings.expenseCategoryLabel(it) }
    ?: strings.budgetScopeAllCategories

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.budgetAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          BudgetPeriod.entries.forEachIndexed { idx, p ->
            SegmentedButton(
              selected = period == p,
              onClick = { period = p },
              shape = SegmentedButtonDefaults.itemShape(index = idx, count = BudgetPeriod.entries.size),
              modifier = Modifier.testTag("budget_period_${p.key}"),
            ) {
              Text(strings.budgetPeriodLabel(p))
            }
          }
        }
        CompactOutlinedPickerField(
          label = strings.expenseVehicleCol,
          selectedValueText = selectedVehicleText,
          options = vehicleOptions,
          selectedValue = selectedVehicleId,
          onSelect = { selectedVehicleId = it },
          fieldTestTag = "budget_vehicle_picker",
        )
        CompactOutlinedPickerField(
          label = strings.expenseCategoryLabelShort,
          selectedValueText = selectedCategoryText,
          options = categoryOptions,
          selectedValue = selectedCategory,
          onSelect = { selectedCategory = it },
          fieldTestTag = "budget_category_picker",
        )
        OutlinedTextField(
          value = limitInput,
          onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) limitInput = it },
          label = { Text("${strings.budgetLimitLabel} (${preferences.defaultCurrency.code})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_limit_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.budgetAlert80Toggle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Switch(checked = alert80, onCheckedChange = { alert80 = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.budgetAlert100Toggle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Switch(checked = alert100, onCheckedChange = { alert100 = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val limit = limitInput.toDoubleOrNull()
          if (limit != null && limit > 0.0) {
            onSave(selectedVehicleId, selectedCategory, period, limit, alert80, alert100)
          }
        },
        modifier = Modifier.testTag("budget_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun MonthlySpendBars(
  entries: List<Pair<String, Double>>,
  preferences: UserPreferences,
) {
  val barColor = MaterialTheme.colorScheme.primary
  CarCareSurfaceCard {
    val maxVal = (entries.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(110.dp),
    ) {
      val slotWidth = size.width / entries.size.coerceAtLeast(1)
      val barWidth = (slotWidth * 0.55f).coerceAtLeast(16f)
      entries.forEachIndexed { idx, (_, value) ->
        val barH = ((value / maxVal).toFloat() * (size.height - 16f)).coerceAtLeast(6f)
        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
        val y = size.height - barH
        drawRoundRect(
          color = barColor,
          topLeft = Offset(x, y),
          size = Size(barWidth, barH),
          cornerRadius = CornerRadius(8f, 8f),
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
      entries.forEach { (label, _) ->
        Text(
          text = FormattingUtils.applyNumeralStyle(label.takeLast(5), preferences.numeralStyle),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun ExpenseFeedRow(
  item: UnifiedExpenseItem,
  preferences: UserPreferences,
  onDeleteManual: (() -> Unit)?,
) {
  val strings = LocalAppStrings.current
  val dateStr = FormattingUtils.formatDate(item.dateMillis, preferences.language, preferences.numeralStyle)
  val costStr = FormattingUtils.formatCurrency(item.amount, item.currency, preferences.language, preferences.numeralStyle)
  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
          text = "${strings.expenseCategoryLabel(item.category)} • ${item.vehicleName} • $dateStr",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(text = costStr, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      if (onDeleteManual != null) {
        IconButton(onClick = onDeleteManual, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
        }
      }
    }
  }
}

@Composable
private fun AddManualExpenseDialog(
  vehicles: List<Vehicle>,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (Long, ExpenseCategory, String, Double, String, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var selectedVehicle by remember { mutableStateOf(vehicles.first()) }
  var category by remember { mutableStateOf(ExpenseCategory.WASHING) }
  var title by remember { mutableStateOf("") }
  var amountInput by remember { mutableStateOf("") }
  var vendor by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.expenseAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (vehicles.size > 1) {
          CompactOutlinedPickerField(
            label = strings.expenseVehicleCol,
            selectedValueText = selectedVehicle.displayTitle,
            options = vehicles.map { PickerOption(it, it.displayTitle, it.registrationPlate) },
            selectedValue = selectedVehicle,
            onSelect = { selectedVehicle = it },
            fieldTestTag = "expense_vehicle_picker",
          )
        }
        CompactOutlinedPickerField(
          label = strings.expenseCategoryLabelShort,
          selectedValueText = strings.expenseCategoryLabel(category),
          options = ExpenseCategory.entries.map { PickerOption(it, strings.expenseCategoryLabel(it)) },
          selectedValue = category,
          onSelect = { category = it },
          fieldTestTag = "expense_category_picker",
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.maintCustomTitleLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("expense_title_input"),
        )
        OutlinedTextField(
          value = amountInput,
          onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) amountInput = it },
          label = { Text("${strings.commonCost} (${preferences.defaultCurrency.code})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
        )
        OutlinedTextField(
          value = vendor,
          onValueChange = { vendor = it },
          label = { Text(strings.commonWorkshop) },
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
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amt = amountInput.toDoubleOrNull()
          if (title.isNotBlank() && amt != null && amt > 0) {
            onSave(selectedVehicle.id, category, title, amt, vendor, notes)
          }
        },
        modifier = Modifier.testTag("expense_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}
