package com.nibrascode.araba.ui.ev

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.ChargerType
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun EvChargingScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: EvChargingViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showAddDialog by remember { mutableStateOf(false) }

  val vehicle = uiState.activeVehicle

  if (showAddDialog && vehicle != null) {
    AddChargingSessionDialog(
      vehicle = vehicle,
      preferences = preferences,
      onDismiss = { showAddDialog = false },
      onSave = { odoKm, chargerType, kwh, price, total, startSoc, endSoc, station, notes ->
        viewModel.addSession(odoKm, chargerType, kwh, price, total, startSoc, endSoc, station, notes) {
          showAddDialog = false
          scope.launch { snackbarHostState.showSnackbar(strings.evSavedMsg) }
        }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.evTitle,
        subtitle = vehicle?.displayTitle ?: strings.evSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("ev_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.evAddSessionBtn)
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
        val summary = uiState.summary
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
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              TelemetryMetricTile(
                label = strings.evTotalKwhLabel,
                value = "${FormattingUtils.formatDecimal(summary.totalEnergyKwh, 1, preferences.numeralStyle)} kWh",
                icon = Icons.Default.ElectricBolt,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.evAvgKwh100Label,
                value = summary.averageKwhPer100Km?.let {
                  FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)
                } ?: "—",
                icon = Icons.Default.Speed,
                modifier = Modifier.weight(1f),
              )
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              TelemetryMetricTile(
                label = strings.evCost100KmLabel,
                value = summary.costPer100Km?.let {
                  FormattingUtils.formatCurrency(it, vehicle.currency, preferences.language, preferences.numeralStyle)
                } ?: "—",
                icon = Icons.Default.BatteryChargingFull,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.expenseTotalLabel,
                value = FormattingUtils.formatCurrency(summary.totalCost, vehicle.currency, preferences.language, preferences.numeralStyle),
                icon = Icons.Default.AttachMoney,
                modifier = Modifier.weight(1f),
              )
            }
          }

          if (summary.estimatedPetrolBaselineCostSavings != null) {
            item {
              CarCareSurfaceCard {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(strings.evPetrolSavingsLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                  StatusPill(
                    text = FormattingUtils.formatCurrency(
                      summary.estimatedPetrolBaselineCostSavings,
                      vehicle.currency,
                      preferences.language,
                      preferences.numeralStyle,
                    ),
                    containerColor = MaterialTheme.semanticColors.healthyContainer,
                    contentColor = MaterialTheme.semanticColors.healthy,
                  )
                }
              }
            }
          }

          if (uiState.sessions.size >= 2) {
            item {
              ChargingEnergyBarChart(sessions = uiState.sessions.take(10).reversed())
            }
          }

          item {
            SectionHeader(title = "${strings.evTitle} (${uiState.sessions.size})")
          }

          if (uiState.sessions.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.ElectricBolt,
                title = strings.evTitle,
                description = strings.evEmpty,
                actionLabel = strings.evAddSessionBtn,
                onAction = { showAddDialog = true },
              )
            }
          } else {
            items(uiState.sessions, key = { it.id }) { session ->
              ChargingSessionCard(
                session = session,
                preferences = preferences,
                onDelete = { viewModel.deleteSession(session.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChargingEnergyBarChart(sessions: List<EvChargingSession>) {
  val barColor = MaterialTheme.colorScheme.primary
  val trackColor = MaterialTheme.colorScheme.surfaceVariant
  val maxKwh = (sessions.maxOfOrNull { it.energyKwh } ?: 1.0).coerceAtLeast(1.0)
  CarCareSurfaceCard {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(92.dp),
    ) {
      val slotWidth = size.width / sessions.size.coerceAtLeast(1)
      val barWidth = (slotWidth * 0.56f).coerceAtMost(36.dp.toPx())
      sessions.forEachIndexed { idx, s ->
        val ratio = (s.energyKwh / maxKwh).toFloat().coerceIn(0.08f, 1f)
        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(x, 0f),
          size = Size(barWidth, size.height),
          cornerRadius = CornerRadius(6.dp.toPx()),
        )
        val barH = size.height * ratio
        drawRoundRect(
          color = barColor,
          topLeft = Offset(x, size.height - barH),
          size = Size(barWidth, barH),
          cornerRadius = CornerRadius(6.dp.toPx()),
        )
      }
    }
  }
}

@Composable
private fun ChargingSessionCard(
  session: EvChargingSession,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val dist = FormattingUtils.formatDistance(session.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
  val cost = FormattingUtils.formatCurrency(session.totalCost, session.currency, preferences.language, preferences.numeralStyle)
  val socText = if (session.startSocPercent != null && session.endSocPercent != null) {
    " • ${session.startSocPercent}% → ${session.endSocPercent}%"
  } else ""

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(
            text = "${FormattingUtils.formatDecimal(session.energyKwh, 1, preferences.numeralStyle)} kWh • $cost",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Text(
          text = "${strings.chargerTypeLabel(session.chargerType)}$socText",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${FormattingUtils.formatDate(session.dateMillis, preferences.language, preferences.numeralStyle)} • $dist",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (session.stationName.isNotBlank()) {
          Text(
            text = session.stationName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete, tint = MaterialTheme.colorScheme.error)
      }
    }
  }
}

@Composable
private fun AddChargingSessionDialog(
  vehicle: Vehicle,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (
    odoKm: Int,
    chargerType: ChargerType,
    energyKwh: Double,
    pricePerKwh: Double,
    totalCost: Double,
    startSoc: Int?,
    endSoc: Int?,
    station: String,
    notes: String,
  ) -> Unit,
) {
  val strings = LocalAppStrings.current
  val defaultOdo = FormattingUtils.kmToDisplayValue(vehicle.currentOdometerKm, preferences.distanceUnit).toString()

  var odoText by remember { mutableStateOf(defaultOdo) }
  var chargerType by remember { mutableStateOf(ChargerType.AC_HOME) }
  var kwhText by remember { mutableStateOf("") }
  var priceText by remember { mutableStateOf("") }
  var totalText by remember { mutableStateOf("") }
  var startSocText by remember { mutableStateOf("") }
  var endSocText by remember { mutableStateOf("") }
  var stationText by remember { mutableStateOf("") }
  var notesText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.evAddSessionBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.evChargerTypeLabel,
          selectedValueText = strings.chargerTypeLabel(chargerType),
          options = ChargerType.entries.map { PickerOption(it, strings.chargerTypeLabel(it)) },
          selectedValue = chargerType,
          onSelect = { chargerType = it },
          fieldTestTag = "ev_charger_picker",
        )
        OutlinedTextField(
          value = odoText,
          onValueChange = { odoText = it.filter { ch -> ch.isDigit() } },
          label = { Text(strings.dashboardCurrentOdometer) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ev_odo_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = kwhText,
            onValueChange = { v ->
              kwhText = v
              val kwh = v.toDoubleOrNull()
              val p = priceText.toDoubleOrNull()
              if (kwh != null && p != null) {
                totalText = String.format(java.util.Locale.US, "%.2f", kwh * p)
              }
            },
            label = { Text(strings.evEnergyKwhLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("ev_kwh_input"),
          )
          OutlinedTextField(
            value = priceText,
            onValueChange = { v ->
              priceText = v
              val kwh = kwhText.toDoubleOrNull()
              val p = v.toDoubleOrNull()
              if (kwh != null && p != null) {
                totalText = String.format(java.util.Locale.US, "%.2f", kwh * p)
              }
            },
            label = { Text(strings.evPricePerKwhLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("ev_price_input"),
          )
        }
        OutlinedTextField(
          value = totalText,
          onValueChange = { totalText = it },
          label = { Text(strings.fuelTotalAmountLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ev_total_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = startSocText,
            onValueChange = { startSocText = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text(strings.evStartSocLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endSocText,
            onValueChange = { endSocText = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text(strings.evEndSocLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = stationText,
          onValueChange = { stationText = it },
          label = { Text(strings.evStationLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notesText,
          onValueChange = { notesText = it },
          label = { Text(strings.commonNotes) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val kwh = kwhText.toDoubleOrNull() ?: return@Button
          if (kwh <= 0.0) return@Button
          val odoDisplay = odoText.toIntOrNull() ?: return@Button
          val odoKm = FormattingUtils.displayValueToKm(odoDisplay, preferences.distanceUnit)
          val price = priceText.toDoubleOrNull() ?: 0.0
          val total = totalText.toDoubleOrNull() ?: (kwh * price)
          onSave(
            odoKm,
            chargerType,
            kwh,
            price,
            total,
            startSocText.toIntOrNull()?.coerceIn(0, 100),
            endSocText.toIntOrNull()?.coerceIn(0, 100),
            stationText,
            notesText,
          )
        },
        modifier = Modifier.testTag("ev_save_btn"),
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
