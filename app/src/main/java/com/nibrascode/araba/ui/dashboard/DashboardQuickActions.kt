package com.nibrascode.araba.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CarRepair
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.ParsedVoiceCommand
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.VoiceCommandParser

@Composable
internal fun DashboardQuickActionsSection(
  selectedVehicleId: Long,
  activeRemindersCount: Int,
  preferences: UserPreferences,
  onVoiceQuickLogClick: () -> Unit,
  onCustomizeQuickActionsClick: () -> Unit,
  onNavigateToVehicleProfile: (Long) -> Unit,
  onNavigateToAddVehicle: () -> Unit,
  onOpenFuel: () -> Unit,
  onOpenMaintenance: () -> Unit,
  onOpenRepairs: () -> Unit,
  onOpenTires: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenReminders: () -> Unit,
  onOpenHealth: () -> Unit,
  onOpenAiAssistant: () -> Unit,
  onOpenObdLab: () -> Unit,
  onOpenRoadsideSos: () -> Unit,
  onOpenTrips: () -> Unit,
  onOpenScanner: () -> Unit,
  onOpenPassport: (Long) -> Unit,
  onOpenParking: () -> Unit,
  onOpenEvCharging: () -> Unit,
  onOpenForecast: () -> Unit,
  onOpenWorkshops: () -> Unit,
  onOpenFines: () -> Unit,
  onOpenSharedGarage: () -> Unit,
  onOpenInspection: () -> Unit,
  onOpenAutoCareGuide: (Int) -> Unit,
  onOpenDriveVoiceLab: () -> Unit,
  onOpenCarMode: () -> Unit,
) {
  val strings = LocalAppStrings.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SectionHeader(
      title = strings.dashboardQuickActions,
      modifier = Modifier.weight(1f),
    )
    Row {
      OutlinedButton(
        onClick = onVoiceQuickLogClick,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("dashboard_voice_log_btn"),
      ) {
        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(4.dp))
        Text(strings.voiceLogBtn, maxLines = 1)
      }
      IconButton(
        onClick = onCustomizeQuickActionsClick,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("qa_customize_btn"),
      ) {
        Icon(Icons.Default.Tune, contentDescription = strings.quickActionsCustomizeBtn)
      }
    }
  }
  Spacer(modifier = Modifier.height(10.dp))
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Button(
      onClick = { onNavigateToVehicleProfile(selectedVehicleId) },
      modifier = Modifier
        .weight(1f)
        .minimumInteractiveComponentSize()
        .testTag("dashboard_view_profile"),
    ) {
      Text(strings.dashboardViewProfile, maxLines = 1)
    }
    OutlinedButton(
      onClick = onNavigateToAddVehicle,
      modifier = Modifier
        .weight(1f)
        .minimumInteractiveComponentSize()
        .testTag("dashboard_add_vehicle"),
    ) {
      Icon(
        imageVector = Icons.Default.Add,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.size(6.dp))
      Text(strings.dashboardAddVehicle, maxLines = 1)
    }
  }
  Spacer(modifier = Modifier.height(10.dp))
  val quickKeys = preferences.resolvedQuickActionKeys()
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(quickKeys, key = { it }) { key ->
      val actionInfo = resolveQuickActionChip(
        key = key,
        activeRemindersCount = activeRemindersCount,
        selectedVehicleId = selectedVehicleId,
        preferences = preferences,
        strings = strings,
        onOpenFuel = onOpenFuel,
        onOpenMaintenance = onOpenMaintenance,
        onOpenRepairs = onOpenRepairs,
        onOpenTires = onOpenTires,
        onOpenDocuments = onOpenDocuments,
        onOpenReminders = onOpenReminders,
        onOpenHealth = onOpenHealth,
        onOpenAiAssistant = onOpenAiAssistant,
        onOpenObdLab = onOpenObdLab,
        onOpenRoadsideSos = onOpenRoadsideSos,
        onOpenTrips = onOpenTrips,
        onOpenScanner = onOpenScanner,
        onOpenPassport = onOpenPassport,
        onOpenParking = onOpenParking,
        onOpenEvCharging = onOpenEvCharging,
        onOpenForecast = onOpenForecast,
        onOpenWorkshops = onOpenWorkshops,
        onOpenFines = onOpenFines,
        onOpenSharedGarage = onOpenSharedGarage,
        onOpenInspection = onOpenInspection,
        onOpenAutoCareGuide = onOpenAutoCareGuide,
        onOpenDriveVoiceLab = onOpenDriveVoiceLab,
        onOpenCarMode = onOpenCarMode,
      )
      AssistChip(
        onClick = actionInfo.onClick,
        label = { Text(actionInfo.label) },
        leadingIcon = { Icon(actionInfo.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("qa_$key"),
      )
    }
  }
}

@Composable
internal fun VoiceQuickLogDialog(
  commandText: String,
  onCommandTextChange: (String) -> Unit,
  vehicle: Vehicle,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onConfirm: (ParsedVoiceCommand) -> Unit,
) {
  val strings = LocalAppStrings.current
  val parsed = remember(commandText) { VoiceCommandParser.parse(commandText) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.voiceLogBtn) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = vehicle.displayTitle,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        OutlinedTextField(
          value = commandText,
          onValueChange = onCommandTextChange,
          label = { Text(strings.voiceLogHint) },
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_command_input"),
        )
        if (commandText.isNotBlank()) {
          val summaryParts = buildList {
            add(parsed.actionType.name)
            parsed.amount?.let {
              add(FormattingUtils.formatCurrency(it, preferences.defaultCurrency, preferences.language, preferences.numeralStyle))
            }
            parsed.liters?.let {
              add("${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)} ${strings.unitLiters}")
            }
            parsed.odometerKm?.let {
              add("${FormattingUtils.formatInt(it, preferences.numeralStyle)} ${strings.unitKm}")
            }
          }
          Text(
            text = summaryParts.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(parsed) },
        enabled = commandText.isNotBlank(),
        modifier = Modifier.testTag("voice_confirm_btn"),
      ) {
        Text(strings.confirm)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
internal fun CustomizeQuickActionsDialog(
  currentKeys: List<String>,
  onDismiss: () -> Unit,
  onSave: (List<String>) -> Unit,
) {
  val strings = LocalAppStrings.current
  val selected = remember(currentKeys) {
    mutableStateListOf<String>().apply { addAll(currentKeys) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.quickActionsCustomizeBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        UserPreferences.ALL_QUICK_ACTIONS.forEach { key ->
          val checked = key in selected
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                if (checked && selected.size > 1) {
                  selected.remove(key)
                } else if (!checked) {
                  selected.add(key)
                }
              }
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = checked,
              onCheckedChange = { isChecked ->
                if (isChecked) {
                  if (key !in selected) selected.add(key)
                } else if (selected.size > 1) {
                  selected.remove(key)
                }
              },
              modifier = Modifier.testTag("qa_toggle_$key"),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
              text = quickActionTitleForKey(key, strings),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(selected.toList()) },
        modifier = Modifier.testTag("qa_save_btn"),
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      Row {
        TextButton(
          onClick = {
            selected.clear()
            selected.addAll(UserPreferences.DEFAULT_QUICK_ACTIONS)
          },
          modifier = Modifier.testTag("qa_reset_btn"),
        ) {
          Text(strings.quickActionsResetBtn)
        }
        TextButton(onClick = onDismiss) { Text(strings.cancel) }
      }
    },
  )
}

internal fun quickActionTitleForKey(
  key: String,
  strings: AppStrings,
): String = when (key) {
  "fuel" -> strings.quickActionLogFuel
  "maintenance" -> strings.maintTitle
  "repairs" -> strings.repairTitle
  "tires" -> strings.tireTitle
  "fines" -> strings.finesTitle
  "workshops" -> strings.workshopTitle
  "shared_garage" -> strings.sharedGarageTitle
  "inspection" -> strings.inspectionTitle
  "guide" -> strings.guideTitle
  "voice_lab" -> strings.voiceLabTitle
  "car_mode" -> strings.carModeTitle
  "parking" -> strings.parkingTitle
  "ev" -> strings.evTitle
  "trips" -> strings.tripTitle
  "documents" -> strings.docVaultTitle
  "reminders" -> strings.reminderTitle
  "scanner" -> strings.scannerTitle
  "sos" -> strings.sosTitle
  "ai" -> strings.aiTitle
  "obd" -> strings.obdTitle
  "health" -> strings.healthTitle
  "passport" -> strings.passportTitle
  "forecast" -> strings.forecastTitle
  else -> key
}

internal data class QuickActionUiItem(
  val label: String,
  val icon: ImageVector,
  val onClick: () -> Unit,
)

internal fun resolveQuickActionChip(
  key: String,
  activeRemindersCount: Int,
  selectedVehicleId: Long,
  preferences: UserPreferences,
  strings: AppStrings,
  onOpenFuel: () -> Unit,
  onOpenMaintenance: () -> Unit,
  onOpenRepairs: () -> Unit,
  onOpenTires: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenReminders: () -> Unit,
  onOpenHealth: () -> Unit,
  onOpenAiAssistant: () -> Unit,
  onOpenObdLab: () -> Unit,
  onOpenRoadsideSos: () -> Unit,
  onOpenTrips: () -> Unit,
  onOpenScanner: () -> Unit,
  onOpenPassport: (Long) -> Unit,
  onOpenParking: () -> Unit,
  onOpenEvCharging: () -> Unit,
  onOpenForecast: () -> Unit,
  onOpenWorkshops: () -> Unit,
  onOpenFines: () -> Unit,
  onOpenSharedGarage: () -> Unit,
  onOpenInspection: () -> Unit,
  onOpenAutoCareGuide: (Int) -> Unit,
  onOpenDriveVoiceLab: () -> Unit,
  onOpenCarMode: () -> Unit,
): QuickActionUiItem = when (key) {
  "fuel" -> QuickActionUiItem(strings.quickActionLogFuel, Icons.Default.LocalGasStation, onOpenFuel)
  "maintenance" -> QuickActionUiItem(strings.maintTitle, Icons.Default.Build, onOpenMaintenance)
  "repairs" -> QuickActionUiItem(strings.repairTitle, Icons.Default.CarRepair, onOpenRepairs)
  "tires" -> QuickActionUiItem(strings.tireTitle, Icons.Default.TireRepair, onOpenTires)
  "fines" -> QuickActionUiItem(strings.finesTitle, Icons.Default.Gavel, onOpenFines)
  "workshops" -> QuickActionUiItem(strings.workshopTitle, Icons.Default.VerifiedUser, onOpenWorkshops)
  "shared_garage" -> QuickActionUiItem(strings.sharedGarageTitle, Icons.Default.Group, onOpenSharedGarage)
  "inspection" -> QuickActionUiItem(strings.inspectionTitle, Icons.Default.FactCheck, onOpenInspection)
  "guide" -> QuickActionUiItem(strings.guideTitle, Icons.Default.MenuBook) { onOpenAutoCareGuide(1) }
  "voice_lab" -> QuickActionUiItem(strings.voiceLabTitle, Icons.Default.GraphicEq, onOpenDriveVoiceLab)
  "car_mode" -> QuickActionUiItem(strings.carModeTitle, Icons.Default.Speed, onOpenCarMode)
  "parking" -> QuickActionUiItem(strings.parkingTitle, Icons.Default.LocalParking, onOpenParking)
  "ev" -> QuickActionUiItem(strings.evTitle, Icons.Default.ElectricBolt, onOpenEvCharging)
  "trips" -> QuickActionUiItem(strings.tripTitle, Icons.Default.Route, onOpenTrips)
  "documents" -> QuickActionUiItem(strings.docVaultTitle, Icons.Default.FolderShared, onOpenDocuments)
  "reminders" -> {
    val label = if (activeRemindersCount > 0) {
      "${strings.reminderTitle} (${FormattingUtils.formatInt(activeRemindersCount, preferences.numeralStyle)})"
    } else {
      strings.reminderTitle
    }
    QuickActionUiItem(label, Icons.Default.Notifications, onOpenReminders)
  }
  "scanner" -> QuickActionUiItem(strings.scannerTitle, Icons.Default.DocumentScanner, onOpenScanner)
  "sos" -> QuickActionUiItem(strings.sosTitle, Icons.Default.Emergency, onOpenRoadsideSos)
  "ai" -> QuickActionUiItem(strings.aiTitle, Icons.Default.AutoAwesome, onOpenAiAssistant)
  "obd" -> QuickActionUiItem(strings.obdTitle, Icons.Default.Bluetooth, onOpenObdLab)
  "health" -> QuickActionUiItem(strings.healthTitle, Icons.Default.HealthAndSafety, onOpenHealth)
  "passport" -> QuickActionUiItem(strings.passportTitle, Icons.Default.PictureAsPdf) { onOpenPassport(selectedVehicleId) }
  "forecast" -> QuickActionUiItem(strings.forecastTitle, Icons.Default.AutoGraph, onOpenForecast)
  else -> QuickActionUiItem(strings.quickActionLogFuel, Icons.Default.LocalGasStation, onOpenFuel)
}
