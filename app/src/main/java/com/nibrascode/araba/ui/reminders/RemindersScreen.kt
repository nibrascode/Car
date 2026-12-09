package com.nibrascode.araba.ui.reminders

import com.nibrascode.araba.core.designsystem.PermissionPurpose
import com.nibrascode.araba.core.designsystem.rememberPermissionDisclosure
import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderStatus
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.ui.theme.semanticColors
import java.util.concurrent.TimeUnit

@Composable
fun RemindersScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: RemindersViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val permissionDisclosure = rememberPermissionDisclosure()
  val context = LocalContext.current
  var showAddDialog by remember { mutableStateOf(false) }

  var hasNotificationPermission by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else true,
    )
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasNotificationPermission = granted
    if (granted) viewModel.scheduleBackgroundChecks()
  }

  val vehicle = uiState.activeVehicle

  if (showAddDialog && vehicle != null) {
    AddReminderDialog(
      preferences = preferences,
      onDismiss = { showAddDialog = false },
      onSave = { title, desc, dueDate, dueOdoKm, repeatDays, repeatKm ->
        viewModel.addCustomReminder(vehicle.id, title, desc, dueDate, dueOdoKm, repeatDays, repeatKm)
        showAddDialog = false
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.reminderTitle,
        subtitle = vehicle?.displayTitle,
        onNavigateBack = onNavigateBack,
      )
    },
    floatingActionButton = {
      if (vehicle != null) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("reminder_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.reminderAddBtn)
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
            icon = Icons.Default.Notifications,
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
          if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
              CarCareSurfaceCard {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = strings.reminderPermissionBannerTitle,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(modifier = Modifier.size(8.dp))
                  Button(
                    onClick = { permissionDisclosure.request(PermissionPurpose.NOTIFICATIONS, Manifest.permission.POST_NOTIFICATIONS) { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) } },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Text(strings.reminderPermissionBannerAction)
                  }
                }
              }
            }
          }

          if (uiState.reminders.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.Notifications,
                title = strings.reminderTitle,
                description = strings.reminderEmpty,
                actionLabel = strings.reminderAddBtn,
                onAction = { showAddDialog = true },
              )
            }
          } else {
            items(uiState.reminders, key = { it.id }) { reminder ->
              ReminderCard(
                reminder = reminder,
                currentOdometerKm = vehicle.currentOdometerKm,
                preferences = preferences,
                onSnooze = { viewModel.snooze(reminder.id) },
                onComplete = { viewModel.markCompleted(reminder.id, vehicle.currentOdometerKm) },
                onDelete = { viewModel.deleteReminder(reminder.id) },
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
private fun ReminderCard(
  reminder: ReminderItem,
  currentOdometerKm: Int,
  preferences: UserPreferences,
  onSnooze: () -> Unit,
  onComplete: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val now = System.currentTimeMillis()
  val daysLeft = reminder.dueDateMillis?.let { TimeUnit.MILLISECONDS.toDays(it - now).toInt() }
  val kmLeft = reminder.dueOdometerKm?.minus(currentOdometerKm)

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = reminder.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (reminder.description.isNotBlank()) {
          Text(
            text = reminder.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      val (bg, fg, pillText) = when {
        reminder.status == ReminderStatus.COMPLETED ->
          Triple(MaterialTheme.semanticColors.healthyContainer, MaterialTheme.semanticColors.onHealthyContainer, strings.reminderCompletedBadge)
        reminder.status == ReminderStatus.SNOOZED ->
          Triple(MaterialTheme.semanticColors.unknownContainer, MaterialTheme.colorScheme.onSurfaceVariant, strings.reminderSnoozedBadge)
        (daysLeft != null && daysLeft <= 0) || (kmLeft != null && kmLeft <= 0) ->
          Triple(MaterialTheme.semanticColors.overdueContainer, MaterialTheme.semanticColors.onOverdueContainer, strings.healthStateOverdue)
        (daysLeft != null && daysLeft <= 30) || (kmLeft != null && kmLeft <= 1000) ->
          Triple(MaterialTheme.semanticColors.attentionContainer, MaterialTheme.semanticColors.onAttentionContainer, strings.maintStatusDueSoon)
        else ->
          Triple(MaterialTheme.semanticColors.healthyContainer, MaterialTheme.semanticColors.onHealthyContainer, strings.maintStatusUpcoming)
      }
      StatusPill(text = pillText, containerColor = bg, contentColor = fg)
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }

    val targets = buildList {
      reminder.dueDateMillis?.let { add(FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)) }
      reminder.dueOdometerKm?.let {
        add(FormattingUtils.formatDistance(it, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle))
      }
    }
    if (targets.isNotEmpty()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(text = targets.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }

    if (reminder.status != ReminderStatus.COMPLETED) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onSnooze, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(strings.reminderSnoozeBtn)
        }
        Button(onClick = onComplete, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(strings.reminderCompleteBtn)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDialog(
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (String, String, Long?, Int?, Int?, Int?) -> Unit,
) {
  val strings = LocalAppStrings.current
  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var dueDateMillis by remember { mutableStateOf<Long?>(null) }
  var dueOdometerInput by remember { mutableStateOf("") }
  var repeatDaysInput by remember { mutableStateOf("") }
  var repeatKmInput by remember { mutableStateOf("") }
  var showDatePicker by remember { mutableStateOf(false) }

  if (showDatePicker) {
    val state = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          dueDateMillis = state.selectedDateMillis
          showDatePicker = false
        }) { Text(strings.confirm) }
      },
      dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) } },
    ) { DatePicker(state = state) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.reminderAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.maintCustomTitleLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("reminder_title_input"),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text(strings.commonNotes) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          val dateStr = dueDateMillis?.let {
            FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)
          } ?: strings.regSelectDate
          Text("${strings.reminderDueDateLabel}: $dateStr")
        }
        OutlinedTextField(
          value = dueOdometerInput,
          onValueChange = { if (it.all(Char::isDigit)) dueOdometerInput = it },
          label = { Text(strings.reminderDueOdometerLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = repeatDaysInput,
            onValueChange = { if (it.all(Char::isDigit)) repeatDaysInput = it },
            label = { Text(strings.reminderRepeatDaysLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = repeatKmInput,
            onValueChange = { if (it.all(Char::isDigit)) repeatKmInput = it },
            label = { Text(strings.reminderRepeatKmLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isNotBlank()) {
            val dueKm = dueOdometerInput.toIntOrNull()?.let { FormattingUtils.displayValueToKm(it, preferences.distanceUnit) }
            val repKm = repeatKmInput.toIntOrNull()?.let { FormattingUtils.displayValueToKm(it, preferences.distanceUnit) }
            onSave(title, description, dueDateMillis, dueKm, repeatDaysInput.toIntOrNull(), repKm)
          }
        },
        modifier = Modifier.testTag("reminder_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}
