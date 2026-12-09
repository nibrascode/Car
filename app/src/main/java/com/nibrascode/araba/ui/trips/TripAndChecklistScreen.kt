package com.nibrascode.araba.ui.trips

import com.nibrascode.araba.core.designsystem.LOCATION_PERMISSIONS
import com.nibrascode.araba.core.designsystem.PermissionPurpose
import com.nibrascode.araba.core.designsystem.rememberPermissionDisclosure
import android.Manifest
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
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.LiveTripState
import com.nibrascode.araba.core.model.LiveTripStatus
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.calculator.TripCalculator
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TripAndChecklistScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: TripViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val liveTripState by viewModel.liveTripState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val permissionDisclosure = rememberPermissionDisclosure()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTab by remember { mutableIntStateOf(0) }
  var showAddTripDialog by remember { mutableStateOf(false) }
  var showSaveLiveDialog by remember { mutableStateOf(false) }
  var liveElapsedMillis by remember { mutableLongStateOf(0L) }

  val checkedItems = remember {
    mutableStateMapOf<String, Boolean>().apply {
      TripCalculator.checklistItemKeys.forEach { put(it, false) }
    }
  }
  var checklistNotes by remember { mutableStateOf("") }

  val vehicle = uiState.activeVehicle

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { results ->
    viewModel.refreshLocationPermission()
    val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted && vehicle != null) {
      viewModel.startLiveTrip(vehicle.id)
    } else if (!granted) {
      scope.launch { snackbarHostState.showSnackbar(strings.parkingPermissionHint) }
    }
  }

  LaunchedEffect(liveTripState.status, liveTripState.accumulatedElapsedMillis, liveTripState.lastResumedAtMillis) {
    while (liveTripState.status == LiveTripStatus.RECORDING) {
      liveElapsedMillis = viewModel.currentLiveElapsedMillis()
      delay(1_000L)
    }
    liveElapsedMillis = viewModel.currentLiveElapsedMillis()
  }

  val csvExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv"),
  ) { uri ->
    if (uri != null) {
      viewModel.exportTripsCsv(uri) { ok ->
        scope.launch {
          snackbarHostState.showSnackbar(if (ok) strings.expenseExportSuccess else strings.expenseExportFailed)
        }
      }
    }
  }

  if (showAddTripDialog && vehicle != null) {
    AddTripDialog(
      currentOdometerKm = vehicle.currentOdometerKm,
      preferences = preferences,
      onDismiss = { showAddTripDialog = false },
      onSave = { title, type, startKm, endKm, distKm, liters, extra, notes ->
        viewModel.addTrip(vehicle.id, title, type, startKm, endKm, distKm, liters, extra, notes)
        showAddTripDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.tripSavedMsg) }
      },
    )
  }

  if (showSaveLiveDialog && vehicle != null) {
    SaveLiveTripDialog(
      liveTripState = liveTripState,
      elapsedMillis = liveElapsedMillis,
      preferences = preferences,
      onDismiss = { showSaveLiveDialog = false },
      onSave = { title, tripType, notes ->
        viewModel.finishAndSaveLiveTrip(title, tripType, notes)
        showSaveLiveDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.tripSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.tripTitle,
        subtitle = vehicle?.displayTitle ?: strings.tripSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (selectedTab == 0 && vehicle != null) {
        FloatingActionButton(
          onClick = { showAddTripDialog = true },
          modifier = Modifier.testTag("trip_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.tripAddBtn)
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(strings.tripTabLogbook) },
          modifier = Modifier.testTag("trip_tab_logbook"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text(strings.tripTabChecklist) },
          modifier = Modifier.testTag("trip_tab_checklist"),
        )
      }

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
          if (selectedTab == 0) {
            item {
              LiveGpsTripCard(
                liveState = liveTripState,
                elapsedMillis = liveElapsedMillis,
                preferences = preferences,
                onStart = {
                  if (liveTripState.hasLocationPermission) {
                    viewModel.startLiveTrip(vehicle.id)
                  } else {
                    permissionDisclosure.request(PermissionPurpose.LOCATION, LOCATION_PERMISSIONS) { locationPermissionLauncher.launch(
                      arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                      ),
                    ) }
                  }
                },
                onPause = viewModel::pauseLiveTrip,
                onResume = viewModel::resumeLiveTrip,
                onFinish = { showSaveLiveDialog = true },
                onDiscard = viewModel::discardLiveTrip,
              )
            }

            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.tripTotalTripsLabel,
                  value = FormattingUtils.formatInt(uiState.summary.totalTrips, preferences.numeralStyle),
                  icon = Icons.Default.Route,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.tripBusinessKmLabel,
                  value = FormattingUtils.formatDistance(
                    uiState.summary.businessDistanceKm,
                    preferences.distanceUnit,
                    strings.unitKm,
                    strings.unitMi,
                    preferences.numeralStyle,
                  ),
                  icon = Icons.Default.Route,
                  modifier = Modifier.weight(1f),
                  accentColor = MaterialTheme.colorScheme.secondary,
                )
              }
            }

            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.tripDistanceLabel,
                  value = FormattingUtils.formatDistance(
                    uiState.summary.totalDistanceKm,
                    preferences.distanceUnit,
                    strings.unitKm,
                    strings.unitMi,
                    preferences.numeralStyle,
                  ),
                  icon = Icons.Default.DirectionsCar,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.tripEstCostLabel,
                  value = FormattingUtils.formatCurrency(
                    uiState.summary.estimatedTotalCost,
                    preferences.defaultCurrency,
                    preferences.language,
                    preferences.numeralStyle,
                  ),
                  icon = Icons.Default.Route,
                  modifier = Modifier.weight(1f),
                  accentColor = MaterialTheme.colorScheme.secondary,
                )
              }
            }

            if (uiState.summary.avgLitersPer100Km != null || uiState.summary.costPerKm != null) {
              item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  TelemetryMetricTile(
                    label = strings.tripAvgEconomyLabel,
                    value = uiState.summary.avgLitersPer100Km?.let {
                      "${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)} L/100${strings.unitKm}"
                    } ?: "—",
                    icon = Icons.Default.LocalGasStation,
                    modifier = Modifier.weight(1f),
                  )
                  TelemetryMetricTile(
                    label = strings.tripCostPerKmLabel,
                    value = uiState.summary.costPerKm?.let {
                      FormattingUtils.formatCurrency(it, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
                    } ?: "—",
                    icon = Icons.Default.Speed,
                    modifier = Modifier.weight(1f),
                    accentColor = MaterialTheme.colorScheme.secondary,
                  )
                }
              }
            }

            if (uiState.trips.isNotEmpty()) {
              item {
                OutlinedButton(
                  onClick = { csvExportLauncher.launch("nibras_araba_trips.csv") },
                  modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(strings.tripExportCsvBtn)
                }
              }
            }

            if (uiState.trips.isEmpty()) {
              item {
                EmptyStatePanel(
                  icon = Icons.Default.Route,
                  title = strings.tripTabLogbook,
                  description = strings.tripEmpty,
                  actionLabel = strings.tripAddBtn,
                  onAction = { showAddTripDialog = true },
                )
              }
            } else {
              val latestPricePerLiter = uiState.fuelLogs.maxByOrNull { it.dateMillis }?.pricePerLiter
              val avgL100Baseline = uiState.summary.avgLitersPer100Km
              items(uiState.trips, key = { it.id }) { trip ->
                val distStr = FormattingUtils.formatDistance(
                  trip.distanceKm,
                  preferences.distanceUnit,
                  strings.unitKm,
                  strings.unitMi,
                  preferences.numeralStyle,
                )
                val dateStr = FormattingUtils.formatDate(trip.startDateMillis, preferences.language, preferences.numeralStyle)
                val tripL100 = TripCalculator.perTripLitersPer100Km(trip)
                val tripCost = TripCalculator.estimateTripCost(trip, avgL100Baseline, latestPricePerLiter)
                val isEco = tripL100 != null && avgL100Baseline != null && avgL100Baseline > 0.0 && tripL100 <= avgL100Baseline * 0.95
                val detailParts = buildList {
                  add("$dateStr • $distStr")
                  if (tripL100 != null) {
                    add("${FormattingUtils.formatDecimal(tripL100, 1, preferences.numeralStyle)} L/100${strings.unitKm}")
                  }
                  if (tripCost > 0.0) {
                    add(FormattingUtils.formatCurrency(tripCost, trip.currency, preferences.language, preferences.numeralStyle))
                  }
                }
                CarCareSurfaceCard {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(text = trip.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                      Text(
                        text = detailParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    StatusPill(
                      text = strings.tripTypeLabel(trip.tripType),
                      containerColor = if (trip.tripType == TripType.BUSINESS) {
                        MaterialTheme.colorScheme.primaryContainer
                      } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                      },
                      contentColor = if (trip.tripType == TripType.BUSINESS) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                      } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      },
                    )
                    IconButton(
                      onClick = { viewModel.deleteTrip(trip.id) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
                    }
                  }
                  if (isEco) {
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(
                      text = strings.tripEfficiencyBadge,
                      containerColor = MaterialTheme.semanticColors.healthyContainer,
                      contentColor = MaterialTheme.semanticColors.onHealthyContainer,
                      icon = Icons.Default.LocalGasStation,
                    )
                  }
                  if (trip.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = trip.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          } else {
            val totalCount = TripCalculator.checklistItemKeys.size
            val checkedCount = checkedItems.values.count { it }
            item {
              CarCareSurfaceCard {
                Text(text = strings.checklistTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                  progress = { if (totalCount == 0) 0f else checkedCount.toFloat() / totalCount.toFloat() },
                  modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "$checkedCount / $totalCount",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            items(TripCalculator.checklistItemKeys) { key ->
              val isChecked = checkedItems[key] == true
              CarCareSurfaceCard(onClick = { checkedItems[key] = !isChecked }) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Checkbox(
                    checked = isChecked,
                    onCheckedChange = { checkedItems[key] = it },
                  )
                  Text(text = strings.checklistItemLabel(key), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
              }
            }

            item {
              OutlinedTextField(
                value = checklistNotes,
                onValueChange = { checklistNotes = it },
                label = { Text(strings.commonNotes) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Button(
                onClick = {
                  val selectedKeys = checkedItems.filterValues { it }.keys
                  viewModel.saveChecklistRun(vehicle.id, vehicle.currentOdometerKm, selectedKeys, checklistNotes)
                  checklistNotes = ""
                  scope.launch { snackbarHostState.showSnackbar(strings.checklistSavedMsg) }
                },
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("checklist_save_run_btn"),
              ) {
                Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.checklistSaveRunBtn)
              }
            }

            if (uiState.checklistRuns.isNotEmpty()) {
              item { SectionHeader(title = strings.checklistHistoryTitle) }
              items(uiState.checklistRuns, key = { it.id }) { run ->
                val date = FormattingUtils.formatDate(run.completedAtMillis, preferences.language, preferences.numeralStyle)
                val odo = FormattingUtils.formatDistance(run.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
                CarCareSurfaceCard {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(text = "$date • $odo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                      if (run.notes.isNotBlank()) {
                        Text(text = run.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                    }
                    StatusPill(
                      text = "${run.checkedKeys.size}/${run.totalCount}",
                      containerColor = if (run.checkedKeys.size == run.totalCount) {
                        MaterialTheme.semanticColors.healthyContainer
                      } else {
                        MaterialTheme.semanticColors.attentionContainer
                      },
                      contentColor = if (run.checkedKeys.size == run.totalCount) {
                        MaterialTheme.semanticColors.onHealthyContainer
                      } else {
                        MaterialTheme.semanticColors.onAttentionContainer
                      },
                    )
                    IconButton(onClick = { viewModel.deleteChecklistRun(run.id) }) {
                      Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
                    }
                  }
                }
              }
            }
          }
          item { Spacer(modifier = Modifier.height(64.dp)) }
        }
      }
    }
  }
}

@Composable
private fun AddTripDialog(
  currentOdometerKm: Int,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (String, TripType, Int?, Int?, Int, Double?, Double, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var title by remember { mutableStateOf("") }
  var tripType by remember { mutableStateOf(TripType.PERSONAL) }
  var startOdoInput by remember {
    mutableStateOf(FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit).toString())
  }
  var endOdoInput by remember { mutableStateOf("") }
  var distanceInput by remember { mutableStateOf("") }
  var litersInput by remember { mutableStateOf("") }
  var extraCostInput by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.tripAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.tripTitleLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("trip_title_input"),
        )
        CompactOutlinedPickerField(
          label = strings.tripTabLogbook,
          selectedValueText = strings.tripTypeLabel(tripType),
          options = TripType.entries.map { PickerOption(it, strings.tripTypeLabel(it)) },
          selectedValue = tripType,
          onSelect = { tripType = it },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = startOdoInput,
            onValueChange = {
              if (it.all(Char::isDigit)) {
                startOdoInput = it
                val s = it.toIntOrNull()
                val e = endOdoInput.toIntOrNull()
                if (s != null && e != null && e >= s) {
                  distanceInput = (e - s).toString()
                }
              }
            },
            label = { Text(strings.tripStartOdoLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endOdoInput,
            onValueChange = {
              if (it.all(Char::isDigit)) {
                endOdoInput = it
                val s = startOdoInput.toIntOrNull()
                val e = it.toIntOrNull()
                if (s != null && e != null && e >= s) {
                  distanceInput = (e - s).toString()
                }
              }
            },
            label = { Text(strings.tripEndOdoLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = distanceInput,
          onValueChange = { if (it.all(Char::isDigit)) distanceInput = it },
          label = { Text(strings.tripDistanceLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("trip_distance_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = litersInput,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,5}(\\.\\d{0,2})?$"))) litersInput = it },
            label = { Text(strings.tripFuelLitersLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = extraCostInput,
            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d{0,7}(\\.\\d{0,2})?$"))) extraCostInput = it },
            label = { Text(strings.tripExtraCostsLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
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
          val distVal = distanceInput.toIntOrNull()
          if (title.isNotBlank() && distVal != null && distVal > 0) {
            val startKm = startOdoInput.toIntOrNull()?.let { FormattingUtils.displayValueToKm(it, preferences.distanceUnit) }
            val endKm = endOdoInput.toIntOrNull()?.let { FormattingUtils.displayValueToKm(it, preferences.distanceUnit) }
            val distKm = FormattingUtils.displayValueToKm(distVal, preferences.distanceUnit)
            val liters = litersInput.toDoubleOrNull()
            val extra = extraCostInput.toDoubleOrNull() ?: 0.0
            onSave(title, tripType, startKm, endKm, distKm, liters, extra, notes)
          }
        },
        modifier = Modifier.testTag("trip_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun LiveGpsTripCard(
  liveState: LiveTripState,
  elapsedMillis: Long,
  preferences: UserPreferences,
  onStart: () -> Unit,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onFinish: () -> Unit,
  onDiscard: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val isIdle = liveState.status == LiveTripStatus.IDLE
  val isRecording = liveState.status == LiveTripStatus.RECORDING
  val distanceKm = liveState.distanceMeters / 1000.0
  val displayDistance = if (preferences.distanceUnit == DistanceUnit.MILES) {
    distanceKm / 1.609344
  } else {
    distanceKm
  }
  val distUnitLabel = if (preferences.distanceUnit == DistanceUnit.MILES) strings.unitMi else strings.unitKm
  val displayAvgSpeed = if (preferences.distanceUnit == DistanceUnit.MILES) {
    liveState.avgSpeedKmh / 1.609344
  } else {
    liveState.avgSpeedKmh
  }

  CarCareSurfaceCard(
    modifier = Modifier.testTag("live_trip_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = Icons.Default.GpsFixed,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = strings.liveTripCardTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }
      if (!isIdle) {
        StatusPill(
          text = if (isRecording) strings.liveTripRecordingBadge else strings.liveTripPausedBadge,
          containerColor = if (isRecording) {
            MaterialTheme.semanticColors.healthyContainer
          } else {
            MaterialTheme.semanticColors.attentionContainer
          },
          contentColor = if (isRecording) {
            MaterialTheme.semanticColors.onHealthyContainer
          } else {
            MaterialTheme.semanticColors.onAttentionContainer
          },
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (isIdle) {
      Button(
        onClick = onStart,
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("live_trip_start_btn"),
      ) {
        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text(strings.liveTripStartBtn)
      }
    } else {
      if (liveState.gpsWaiting && isRecording) {
        Text(
          text = strings.liveTripWaitingGps,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.liveTripElapsedLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = formatDurationHms(elapsedMillis, preferences),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.tripDistanceLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "${FormattingUtils.formatDecimal(displayDistance, 2, preferences.numeralStyle)} $distUnitLabel",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.liveTripAvgSpeedLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "${FormattingUtils.formatDecimal(displayAvgSpeed, 0, preferences.numeralStyle)} $distUnitLabel/h",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "${strings.liveTripGpsPointsLabel}: ${FormattingUtils.formatInt(liveState.pointsCount, preferences.numeralStyle)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = if (isRecording) onPause else onResume,
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("live_trip_pause_resume_btn"),
        ) {
          Icon(
            imageVector = if (isRecording) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.size(4.dp))
          Text(if (isRecording) strings.liveTripPauseBtn else strings.liveTripResumeBtn, maxLines = 1)
        }
        Button(
          onClick = onFinish,
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("live_trip_finish_btn"),
        ) {
          Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(4.dp))
          Text(strings.liveTripFinishSaveBtn, maxLines = 1)
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      TextButton(
        onClick = onDiscard,
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("live_trip_discard_btn"),
      ) {
        Text(strings.liveTripDiscardBtn, color = MaterialTheme.colorScheme.error)
      }
    }
  }
}

@Composable
private fun SaveLiveTripDialog(
  liveTripState: LiveTripState,
  elapsedMillis: Long,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (String, TripType, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var title by remember { mutableStateOf(strings.liveTripDefaultTitle) }
  var tripType by remember { mutableStateOf(TripType.PERSONAL) }
  var notes by remember { mutableStateOf("") }
  val kmRounded = (liveTripState.distanceMeters / 1000.0).let { kotlin.math.round(it).toInt() }
  val distSummary = FormattingUtils.formatDistance(
    km = kmRounded,
    distanceUnit = preferences.distanceUnit,
    kmLabel = strings.unitKm,
    milesLabel = strings.unitMi,
    numeralStyle = preferences.numeralStyle,
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.liveTripFinishSaveBtn) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "${strings.tripDistanceLabel}: $distSummary • ${strings.liveTripElapsedLabel}: ${formatDurationHms(elapsedMillis, preferences)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.tripTitleLabel) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("live_trip_title_input"),
        )
        CompactOutlinedPickerField(
          label = strings.tripTabLogbook,
          selectedValueText = strings.tripTypeLabel(tripType),
          options = TripType.entries.map { PickerOption(it, strings.tripTypeLabel(it)) },
          selectedValue = tripType,
          onSelect = { tripType = it },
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
        onClick = { onSave(title, tripType, notes) },
        modifier = Modifier.testTag("live_trip_confirm_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

private fun formatDurationHms(elapsedMillis: Long, preferences: UserPreferences): String {
  val totalSec = (elapsedMillis / 1000L).coerceAtLeast(0L)
  val hrs = totalSec / 3600L
  val mins = (totalSec % 3600L) / 60L
  val secs = totalSec % 60L
  val raw = "%02d:%02d:%02d".format(hrs, mins, secs)
  return FormattingUtils.applyNumeralStyle(raw, preferences.numeralStyle)
}
