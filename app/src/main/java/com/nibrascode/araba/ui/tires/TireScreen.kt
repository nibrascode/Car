package com.nibrascode.araba.ui.tires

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.calculator.TireAgeSafety
import com.nibrascode.araba.data.calculator.TireRotationPlan
import com.nibrascode.araba.data.calculator.TireSafetyCalculator
import com.nibrascode.araba.data.calculator.TireSeasonPhase
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun TireScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: TireViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showAddDialog by remember { mutableStateOf(false) }

  val vehicle = uiState.activeVehicle

  if (showAddDialog && vehicle != null) {
    AddTireDialog(
      currentOdometerKm = vehicle.currentOdometerKm,
      preferences = preferences,
      onDismiss = { showAddDialog = false },
      onSave = { action, pos, brand, model, size, dot, odoKm, tread, psi, cond, cost, workshop, notes ->
        viewModel.saveTireRecord(
          vehicleId = vehicle.id,
          actionType = action,
          positionLabel = pos,
          brand = brand,
          model = model,
          size = size,
          dotCode = dot,
          odometerKm = odoKm,
          treadDepthMm = tread,
          pressurePsi = psi,
          conditionStatus = cond,
          cost = cost,
          workshop = workshop,
          notes = notes,
        )
        showAddDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.tireSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.tireTitle,
        subtitle = vehicle?.displayTitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("tire_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.tireAddBtn)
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
            icon = Icons.Default.TireRepair,
            title = strings.dashboardEmptyTitle,
            description = strings.dashboardEmptyDesc,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          uiState.rotationPlan?.let { plan ->
            item {
              TireRotationPlannerCard(
                plan = plan,
                preferences = preferences,
                onLogQuickRotation = {
                  viewModel.logQuickRotation(
                    vehicleId = vehicle.id,
                    odometerKm = vehicle.currentOdometerKm,
                    positionLabel = strings.tireRotationAllWheelsLabel,
                  )
                  scope.launch { snackbarHostState.showSnackbar(strings.tireRotationLoggedMsg) }
                },
              )
            }
          }
          item {
            TireDotDecoderCard(preferences = preferences)
          }
          if (uiState.records.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.TireRepair,
                title = strings.tireTitle,
                description = strings.tireEmpty,
                actionLabel = strings.tireAddBtn,
                onAction = { showAddDialog = true },
              )
            }
          } else {
            items(uiState.records, key = { it.id }) { record ->
              TireRecordCard(
                record = record,
                preferences = preferences,
                onDelete = { viewModel.deleteRecord(record.id) },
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
private fun TireRecordCard(
  record: TireRecord,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val dateStr = FormattingUtils.formatDate(record.dateMillis, preferences.language, preferences.numeralStyle)
  val odoStr = FormattingUtils.formatDistance(record.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
  val (bg, fg) = when (record.conditionStatus) {
    TireConditionStatus.GOOD -> MaterialTheme.semanticColors.healthyContainer to MaterialTheme.semanticColors.onHealthyContainer
    TireConditionStatus.FAIR, TireConditionStatus.WORN -> MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
    TireConditionStatus.REPLACE_SOON -> MaterialTheme.semanticColors.overdueContainer to MaterialTheme.semanticColors.onOverdueContainer
  }

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.tireActionLabel(record.actionType),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "$dateStr • $odoStr",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(text = strings.tireConditionLabel(record.conditionStatus), containerColor = bg, contentColor = fg)
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }
    val specs = listOfNotNull(
      record.brand.takeIf { it.isNotBlank() },
      record.model.takeIf { it.isNotBlank() },
      record.size.takeIf { it.isNotBlank() },
      record.positionLabel.takeIf { it.isNotBlank() },
      record.dotCode.takeIf { it.isNotBlank() }?.let { "DOT: $it" },
    )
    if (specs.isNotEmpty()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(text = specs.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
    }
    val metrics = buildList {
      record.treadDepthMm?.let {
        add("${strings.tireTreadMmLabel}: ${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)}")
      }
      record.pressurePsi?.let {
        add("${strings.tirePressurePsiLabel}: ${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)}")
      }
      if (record.cost > 0) {
        add(FormattingUtils.formatCurrency(record.cost, record.currency, preferences.language, preferences.numeralStyle))
      }
    }
    if (metrics.isNotEmpty()) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(text = metrics.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
    val decodedDot = remember(record.dotCode) {
      if (record.dotCode.isNotBlank()) TireSafetyCalculator.decodeDotCode(record.dotCode) else null
    }
    val combinedSafety = remember(decodedDot, record.treadDepthMm) {
      TireSafetyCalculator.combinedSafety(decodedDot, record.treadDepthMm)
    }
    if (decodedDot != null && combinedSafety != null) {
      Spacer(modifier = Modifier.height(6.dp))
      val (ageBg, ageFg, safetyText) = when (combinedSafety) {
        TireAgeSafety.SAFE -> Triple(
          MaterialTheme.semanticColors.healthyContainer,
          MaterialTheme.semanticColors.onHealthyContainer,
          strings.tireSafetySafe,
        )
        TireAgeSafety.AGING_INSPECT -> Triple(
          MaterialTheme.semanticColors.attentionContainer,
          MaterialTheme.semanticColors.onAttentionContainer,
          strings.tireSafetyAging,
        )
        TireAgeSafety.EXPIRED_REPLACE -> Triple(
          MaterialTheme.semanticColors.overdueContainer,
          MaterialTheme.semanticColors.onOverdueContainer,
          strings.tireSafetyReplace,
        )
      }
      val ageLabel = FormattingUtils.formatDecimal(decodedDot.ageYears, 1, preferences.numeralStyle)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${strings.tireAgeLabel}: $ageLabel (${decodedDot.week}/${decodedDot.year})",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StatusPill(text = safetyText, containerColor = ageBg, contentColor = ageFg)
      }
    }
    if (record.notes.isNotBlank()) {
      Text(text = record.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun TireRotationPlannerCard(
  plan: TireRotationPlan,
  preferences: UserPreferences,
  onLogQuickRotation: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val distLabel = FormattingUtils.formatDistance(
    plan.kmSinceLastRotation,
    preferences.distanceUnit,
    strings.unitKm,
    strings.unitMi,
    preferences.numeralStyle,
  )
  val targetLabel = FormattingUtils.formatDistance(
    plan.targetIntervalKm,
    preferences.distanceUnit,
    strings.unitKm,
    strings.unitMi,
    preferences.numeralStyle,
  )
  val seasonBadge = when (plan.seasonPhase) {
    TireSeasonPhase.WINTER_COLD -> strings.seasonWinterLabel
    TireSeasonPhase.SUMMER_WARM -> strings.seasonSummerLabel
    TireSeasonPhase.SPRING_TRANSITION, TireSeasonPhase.AUTUMN_TRANSITION -> strings.seasonRainLabel
  }

  CarCareSurfaceCard(
    modifier = Modifier.testTag("tire_rotation_planner_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.tireRotationPlannerTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = strings.tireRotationIntervalHint,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = seasonBadge,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "${strings.tireKmSinceRotationLabel}: $distLabel / $targetLabel",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (plan.isRotationDue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
      )
      if (plan.isRotationDue || plan.isDueSoon) {
        StatusPill(
          text = strings.tireRotationDueBadge,
          containerColor = if (plan.isRotationDue) MaterialTheme.semanticColors.overdueContainer else MaterialTheme.semanticColors.attentionContainer,
          contentColor = if (plan.isRotationDue) MaterialTheme.semanticColors.onOverdueContainer else MaterialTheme.semanticColors.onAttentionContainer,
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    LinearProgressIndicator(
      progress = { plan.progressRatio },
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp),
      color = when {
        plan.isRotationDue -> MaterialTheme.colorScheme.error
        plan.isDueSoon -> MaterialTheme.semanticColors.attention
        else -> MaterialTheme.colorScheme.primary
      },
      trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )

    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = "${strings.tireSeasonAdvisorLabel}: ${plan.seasonalAdviceText}",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
      onClick = onLogQuickRotation,
      modifier = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .testTag("tire_quick_rotate_btn"),
    ) {
      Icon(Icons.Default.RotateRight, contentDescription = null)
      Spacer(modifier = Modifier.padding(horizontal = 4.dp))
      Text(strings.tireQuickLogRotationBtn)
    }
  }
}

@Composable
private fun TireDotDecoderCard(
  preferences: UserPreferences,
) {
  val strings = LocalAppStrings.current
  var dotInput by remember { mutableStateOf("") }
  var treadInput by remember { mutableStateOf("") }

  val decodedDot = remember(dotInput) { TireSafetyCalculator.decodeDotCode(dotInput) }
  val parsedTread = treadInput.toDoubleOrNull()
  val safety = remember(decodedDot, parsedTread) { TireSafetyCalculator.combinedSafety(decodedDot, parsedTread) }

  CarCareSurfaceCard(
    modifier = Modifier.testTag("tire_dot_decoder_card"),
  ) {
    Text(
      text = strings.tireDotDecoderTitle,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = strings.tireDotDecoderHint,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = dotInput,
        onValueChange = { dotInput = it.uppercase().take(12) },
        label = { Text(strings.tireDotLabel) },
        placeholder = { Text("2321") },
        singleLine = true,
        modifier = Modifier
          .weight(1f)
          .testTag("tire_dot_decoder_input"),
      )
      OutlinedTextField(
        value = treadInput,
        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,2}(\\.\\d{0,1})?$"))) treadInput = it },
        label = { Text(strings.tireTreadMmLabel) },
        placeholder = { Text("5.5") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier
          .weight(1f)
          .testTag("tire_tread_decoder_input"),
      )
    }
    if (safety != null) {
      Spacer(modifier = Modifier.height(8.dp))
      val (bg, fg, label) = when (safety) {
        TireAgeSafety.SAFE -> Triple(
          MaterialTheme.semanticColors.healthyContainer,
          MaterialTheme.semanticColors.onHealthyContainer,
          strings.tireSafetySafe,
        )
        TireAgeSafety.AGING_INSPECT -> Triple(
          MaterialTheme.semanticColors.attentionContainer,
          MaterialTheme.semanticColors.onAttentionContainer,
          strings.tireSafetyAging,
        )
        TireAgeSafety.EXPIRED_REPLACE -> Triple(
          MaterialTheme.semanticColors.overdueContainer,
          MaterialTheme.semanticColors.onOverdueContainer,
          strings.tireSafetyReplace,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (decodedDot != null) {
          val ageStr = FormattingUtils.formatDecimal(decodedDot.ageYears, 1, preferences.numeralStyle)
          Text(
            text = "${strings.tireAgeLabel}: $ageStr (${decodedDot.week}/${decodedDot.year})",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
          )
        } else {
          Spacer(modifier = Modifier.weight(1f))
        }
        StatusPill(text = label, containerColor = bg, contentColor = fg)
      }
    }
  }
}

@Composable
private fun AddTireDialog(
  currentOdometerKm: Int,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (TireActionType, String, String, String, String, String, Int, Double?, Double?, TireConditionStatus, Double, String, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var actionType by remember { mutableStateOf(TireActionType.PRESSURE_CHECK) }
  var conditionStatus by remember { mutableStateOf(TireConditionStatus.GOOD) }
  var position by remember { mutableStateOf("") }
  var brand by remember { mutableStateOf("") }
  var model by remember { mutableStateOf("") }
  var size by remember { mutableStateOf("") }
  var dotCode by remember { mutableStateOf("") }
  var odoInput by remember {
    mutableStateOf(FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit).toString())
  }
  var treadInput by remember { mutableStateOf("") }
  var psiInput by remember { mutableStateOf("") }
  var costInput by remember { mutableStateOf("") }
  var workshop by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.tireAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.tireTitle,
          selectedValueText = strings.tireActionLabel(actionType),
          options = TireActionType.entries.map { PickerOption(it, strings.tireActionLabel(it)) },
          selectedValue = actionType,
          onSelect = { actionType = it },
          fieldTestTag = "tire_action_picker",
        )
        CompactOutlinedPickerField(
          label = strings.tireCondGood,
          selectedValueText = strings.tireConditionLabel(conditionStatus),
          options = TireConditionStatus.entries.map { PickerOption(it, strings.tireConditionLabel(it)) },
          selectedValue = conditionStatus,
          onSelect = { conditionStatus = it },
          fieldTestTag = "tire_condition_picker",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = brand,
            onValueChange = { brand = it },
            label = { Text(strings.tireBrandLabel) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text(strings.tireModelLabel) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = size,
            onValueChange = { size = it },
            label = { Text(strings.tireSizeLabel) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = dotCode,
            onValueChange = { dotCode = it.uppercase() },
            label = { Text(strings.tireDotLabel) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = treadInput,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,2}(\\.\\d{0,1})?$"))) treadInput = it },
            label = { Text(strings.tireTreadMmLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = psiInput,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,3}(\\.\\d{0,1})?$"))) psiInput = it },
            label = { Text(strings.tirePressurePsiLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = odoInput,
            onValueChange = { if (it.all(Char::isDigit)) odoInput = it },
            label = { Text(strings.dashboardCurrentOdometer) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = costInput,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) costInput = it },
            label = { Text(strings.commonCost) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = position,
          onValueChange = { position = it },
          label = { Text(strings.tirePositionLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = workshop,
          onValueChange = { workshop = it },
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
          val odoKm = FormattingUtils.displayValueToKm(odoInput.toIntOrNull() ?: 0, preferences.distanceUnit)
          onSave(
            actionType,
            position,
            brand,
            model,
            size,
            dotCode,
            odoKm,
            treadInput.toDoubleOrNull(),
            psiInput.toDoubleOrNull(),
            conditionStatus,
            costInput.toDoubleOrNull() ?: 0.0,
            workshop,
            notes,
          )
        },
        modifier = Modifier.testTag("tire_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}
