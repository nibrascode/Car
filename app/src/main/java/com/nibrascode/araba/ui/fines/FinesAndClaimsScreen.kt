package com.nibrascode.araba.ui.fines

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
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
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.ViolationRecordType
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinesAndClaimsScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: FinesAndClaimsViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showAddDialog by remember { mutableStateOf(false) }

  val vehicle = uiState.activeVehicle

  if (showAddDialog && vehicle != null) {
    AddFineOrClaimDialog(
      onDismiss = { showAddDialog = false },
      onSave = { type, title, refNo, authority, amount, points, dueDays, status, notes ->
        viewModel.saveRecord(
          vehicleId = vehicle.id,
          recordType = type,
          title = title,
          referenceNumber = refNo,
          authorityOrInsurer = authority,
          amount = amount,
          penaltyPoints = points,
          dueInDays = dueDays,
          status = status,
          notes = notes,
        )
        showAddDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.finesSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.finesTitle,
        subtitle = vehicle?.displayTitle ?: strings.finesSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("fines_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.finesAddBtn)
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
            icon = Icons.Default.DirectionsCar,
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
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              TelemetryMetricTile(
                label = strings.finesUnpaidTotalLabel,
                value = FormattingUtils.formatCurrency(
                  amount = uiState.summary.unpaidTotalAmount,
                  currency = preferences.defaultCurrency,
                  language = preferences.language,
                  numeralStyle = preferences.numeralStyle,
                ),
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                accentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.finesPointsLabel,
                value = FormattingUtils.formatInt(uiState.summary.totalPenaltyPoints, preferences.numeralStyle),
                icon = Icons.Default.Warning,
                accentColor = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.finesOpenClaimsLabel,
                value = FormattingUtils.formatInt(uiState.summary.openClaimsCount, preferences.numeralStyle),
                icon = Icons.Default.Policy,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
            }
          }

          item {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = uiState.selectedTypeFilter == null,
                onClick = { viewModel.setTypeFilter(null) },
                label = { Text(strings.commonFilterAll) },
                modifier = Modifier.testTag("fines_filter_all"),
              )
              ViolationRecordType.entries.forEach { type ->
                FilterChip(
                  selected = uiState.selectedTypeFilter == type,
                  onClick = { viewModel.setTypeFilter(type) },
                  label = { Text(strings.violationTypeLabel(type)) },
                  modifier = Modifier.testTag("fines_filter_${type.key}"),
                )
              }
            }
          }

          if (uiState.records.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.Gavel,
                title = strings.finesTitle,
                description = strings.finesEmpty,
                actionLabel = strings.finesAddBtn,
                actionTag = "fines_empty_add_btn",
                onAction = { showAddDialog = true },
              )
            }
          } else {
            items(uiState.records, key = { it.id }) { item ->
              FineAndClaimCard(
                item = item,
                preferences = preferences,
                onMarkStatus = { newStatus -> viewModel.updateStatus(item.id, newStatus) },
                onDelete = { viewModel.deleteRecord(item.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FineAndClaimCard(
  item: TrafficFineAndClaim,
  preferences: UserPreferences,
  onMarkStatus: (ViolationRecordStatus) -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val (containerColor, contentColor) = when (item.status) {
    ViolationRecordStatus.PAID, ViolationRecordStatus.SETTLED ->
      MaterialTheme.semanticColors.healthyContainer to MaterialTheme.semanticColors.onHealthyContainer
    ViolationRecordStatus.DISPUTED, ViolationRecordStatus.IN_REVIEW ->
      MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
    ViolationRecordStatus.UNPAID ->
      MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("fine_card_${item.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          StatusPill(
            text = strings.violationTypeLabel(item.recordType),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          StatusPill(
            text = strings.violationStatusLabel(item.status),
            containerColor = containerColor,
            contentColor = contentColor,
          )
        }
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("fine_delete_${item.id}"),
      ) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }

    val meta = listOf(item.referenceNumber, item.authorityOrInsurer)
      .filter { it.isNotBlank() }
      .joinToString(" • ")
    if (meta.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = meta,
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
      val dateTxt = FormattingUtils.formatDate(item.issueDateMillis, preferences.language, preferences.numeralStyle)
      val dueTxt = item.dueDateMillis?.let {
        " → ${FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)}"
      }.orEmpty()
      Text(
        text = "$dateTxt$dueTxt",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = FormattingUtils.formatCurrency(
          amount = item.amount,
          currency = item.currency,
          language = preferences.language,
          numeralStyle = preferences.numeralStyle,
        ),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }

    if (item.penaltyPoints > 0) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "${strings.finesPointsLabel}: ${FormattingUtils.formatInt(item.penaltyPoints, preferences.numeralStyle)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.error,
      )
    }

    if (item.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = item.notes,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    val targetDoneStatus = if (item.recordType == ViolationRecordType.INSURANCE_CLAIM) {
      ViolationRecordStatus.SETTLED
    } else {
      ViolationRecordStatus.PAID
    }
    if (item.status != targetDoneStatus && item.status != ViolationRecordStatus.PAID && item.status != ViolationRecordStatus.SETTLED) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = { onMarkStatus(targetDoneStatus) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("fine_resolve_${item.id}"),
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text(
          if (item.recordType == ViolationRecordType.INSURANCE_CLAIM) {
            strings.finesMarkSettledBtn
          } else {
            strings.finesMarkPaidBtn
          },
        )
      }
    }
  }
}

@Composable
private fun AddFineOrClaimDialog(
  onDismiss: () -> Unit,
  onSave: (ViolationRecordType, String, String, String, Double, Int, Int?, ViolationRecordStatus, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var recordType by remember { mutableStateOf(ViolationRecordType.TRAFFIC_FINE) }
  var status by remember { mutableStateOf(ViolationRecordStatus.UNPAID) }
  var title by remember { mutableStateOf("") }
  var refNumber by remember { mutableStateOf("") }
  var authority by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var pointsText by remember { mutableStateOf("0") }
  var dueDaysText by remember { mutableStateOf("10") }
  var notes by remember { mutableStateOf("") }

  val typeOptions = ViolationRecordType.entries.map {
    PickerOption(it, strings.violationTypeLabel(it), testTag = "fine_type_opt_${it.key}")
  }
  val statusOptions = ViolationRecordStatus.entries.map {
    PickerOption(it, strings.violationStatusLabel(it), testTag = "fine_status_opt_${it.key}")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.finesAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.finesTypeLabel,
          selectedValueText = strings.violationTypeLabel(recordType),
          options = typeOptions,
          selectedValue = recordType,
          onSelect = {
            recordType = it
            status = if (it == ViolationRecordType.INSURANCE_CLAIM) {
              ViolationRecordStatus.IN_REVIEW
            } else {
              ViolationRecordStatus.UNPAID
            }
          },
          fieldTestTag = "fine_type_picker",
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.finesRecordTitleLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fine_title_input"),
        )
        OutlinedTextField(
          value = refNumber,
          onValueChange = { refNumber = it },
          label = { Text("${strings.finesRefNumberLabel} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fine_ref_input"),
        )
        OutlinedTextField(
          value = authority,
          onValueChange = { authority = it },
          label = { Text("${strings.finesAuthorityLabel} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fine_authority_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(strings.commonCost) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("fine_amount_input"),
          )
          OutlinedTextField(
            value = pointsText,
            onValueChange = { pointsText = it.filter { c -> c.isDigit() } },
            label = { Text(strings.finesPointsLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("fine_points_input"),
          )
        }
        OutlinedTextField(
          value = dueDaysText,
          onValueChange = { dueDaysText = it.filter { c -> c.isDigit() } },
          label = { Text(strings.finesDueDateDaysLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fine_due_days_input"),
        )
        CompactOutlinedPickerField(
          label = strings.finesStatusLabel,
          selectedValueText = strings.violationStatusLabel(status),
          options = statusOptions,
          selectedValue = status,
          onSelect = { status = it },
          fieldTestTag = "fine_status_picker",
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("${strings.commonNotes} (${strings.commonOptional})") },
          modifier = Modifier.fillMaxWidth().testTag("fine_notes_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
          val points = pointsText.toIntOrNull() ?: 0
          val dueDays = dueDaysText.toIntOrNull()
          onSave(recordType, title, refNumber, authority, amount, points, dueDays, status, notes)
        },
        enabled = title.isNotBlank(),
        modifier = Modifier.testTag("fine_save_btn"),
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
