package com.nibrascode.araba.ui.dashboard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.ModelAdvisoryCard
import com.nibrascode.araba.core.designsystem.VehicleHeroPhoto
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.ParsedVoiceCommand
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VoiceQuickLogType
import com.nibrascode.araba.ui.vehicle.OdometerUpdateDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
  preferences: UserPreferences,
  onNavigateToGarage: () -> Unit,
  onNavigateToAddVehicle: () -> Unit,
  onNavigateToVehicleProfile: (Long) -> Unit,
  onOpenSettings: () -> Unit = {},
  onOpenSearch: () -> Unit = {},
  onOpenFuel: () -> Unit = {},
  onOpenMaintenance: () -> Unit = {},
  onOpenRepairs: () -> Unit = {},
  onOpenTires: () -> Unit = {},
  onOpenDocuments: () -> Unit = {},
  onOpenReminders: () -> Unit = {},
  onOpenHealth: () -> Unit = {},
  onOpenAiAssistant: () -> Unit = {},
  onOpenObdLab: () -> Unit = {},
  onOpenRoadsideSos: () -> Unit = {},
  onOpenTrips: () -> Unit = {},
  onOpenScanner: () -> Unit = {},
  onOpenPassport: (Long) -> Unit = {},
  onOpenParking: () -> Unit = {},
  onOpenEvCharging: () -> Unit = {},
  onOpenForecast: () -> Unit = {},
  onOpenAnalytics: () -> Unit = {},
  onOpenWorkshops: () -> Unit = {},
  onOpenFines: () -> Unit = {},
  onOpenSharedGarage: () -> Unit = {},
  onOpenInspection: () -> Unit = {},
  onOpenAutoCareGuide: (Int) -> Unit = {},
  onOpenDriveVoiceLab: () -> Unit = {},
  onOpenCarMode: () -> Unit = {},
  onUpdateQuickActions: (List<String>) -> Unit = {},
  viewModel: DashboardViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showOdometerDialog by remember { mutableStateOf(false) }
  var showVoiceDialog by remember { mutableStateOf(false) }
  var voiceCommandText by remember { mutableStateOf("") }
  var showCustomizeQaDialog by remember { mutableStateOf(false) }

  val selectedVehicle = uiState.selectedVehicle

  val speechLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
      voiceCommandText = spoken
    }
    showVoiceDialog = true
  }

  if (showOdometerDialog && selectedVehicle != null) {
    OdometerUpdateDialog(
      currentOdometerKm = selectedVehicle.currentOdometerKm,
      distanceUnit = preferences.distanceUnit,
      onDismiss = { showOdometerDialog = false },
      onConfirm = { newOdometer ->
        viewModel.updateOdometer(selectedVehicle.id, newOdometer)
        showOdometerDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.msgOdometerUpdated) }
      },
    )
  }

  if (showVoiceDialog && selectedVehicle != null) {
    VoiceQuickLogDialog(
      commandText = voiceCommandText,
      onCommandTextChange = { voiceCommandText = it },
      vehicle = selectedVehicle,
      preferences = preferences,
      onDismiss = { showVoiceDialog = false },
      onConfirm = { parsed ->
        showVoiceDialog = false
        handleVoiceQuickLog(
          parsed = parsed,
          vehicle = selectedVehicle,
          viewModel = viewModel,
          strings = strings,
          scope = scope,
          snackbarHostState = snackbarHostState,
          onOpenOdometerDialog = { showOdometerDialog = true },
          onOpenFuel = onOpenFuel,
          onOpenMaintenance = onOpenMaintenance,
          onOpenRepairs = onOpenRepairs,
          onOpenAnalytics = onOpenAnalytics,
        )
      },
    )
  }

  if (showCustomizeQaDialog) {
    CustomizeQuickActionsDialog(
      currentKeys = preferences.resolvedQuickActionKeys(),
      onDismiss = { showCustomizeQaDialog = false },
      onSave = { updated ->
        onUpdateQuickActions(updated)
        showCustomizeQaDialog = false
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.dashboardTitle,
        actions = {
          IconButton(
            onClick = onOpenSearch,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("dashboard_search_btn"),
          ) {
            Icon(Icons.Default.Search, contentDescription = strings.searchTitle)
          }
          IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("nav_settings"),
          ) {
            Icon(Icons.Default.Settings, contentDescription = strings.navSettings)
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
      } else if (selectedVehicle == null) {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          item {
            VehicleHeroPhoto(
              imagePath = null,
              contentDescription = strings.onboardingHeroContentDesc,
              modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            )
          }
          item {
            EmptyStatePanel(
              icon = Icons.Default.DirectionsCar,
              title = strings.dashboardEmptyTitle,
              description = strings.dashboardEmptyDesc,
              actionLabel = strings.dashboardAddFirstVehicle,
              actionTag = "dashboard_add_first_vehicle",
              onAction = onNavigateToAddVehicle,
            )
          }
          item {
            GarageOverviewRow(
              activeCount = uiState.activeVehicles.size,
              archivedCount = uiState.archivedCount,
              preferences = preferences,
              onOpenGarage = onNavigateToGarage,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          if (uiState.activeVehicles.size > 1) {
            item {
              VehicleSwitcherBar(
                vehicles = uiState.activeVehicles,
                selectedId = selectedVehicle.id,
                onSelect = viewModel::selectVehicle,
              )
            }
          }

          if (uiState.budgetAlertCount > 0) {
            item {
              DashboardBudgetAlertBanner(
                alertCount = uiState.budgetAlertCount,
                hasExceededBudget = uiState.hasExceededBudget,
                preferences = preferences,
                onOpenAnalytics = onOpenAnalytics,
              )
            }
          }

          item {
            ActiveVehicleHeroCard(
              vehicle = selectedVehicle,
              techSpecs = uiState.techSpecs,
              preferences = preferences,
              totalDrivenTripsKm = uiState.totalDrivenTripsKm,
              onUpdateOdometer = { showOdometerDialog = true },
              onOpenProfile = { onNavigateToVehicleProfile(selectedVehicle.id) },
            )
          }

          uiState.drivingPace?.let { pace ->
            item {
              DrivingPaceEtaCard(
                prediction = pace,
                totalDrivenTripsKm = uiState.totalDrivenTripsKm,
                preferences = preferences,
                onOpenMaintenance = onOpenMaintenance,
              )
            }
          }

          uiState.modelAdvisory?.let { advisory ->
            item {
              ModelAdvisoryCard(
                advisory = advisory,
                aiAdvisoryText = uiState.aiAdvisoryText,
                isGeneratingAi = uiState.isGeneratingAiAdvisory,
                aiError = uiState.aiAdvisoryError,
                onRequestAiDeepAudit = viewModel::requestAiDeepAdvisory,
                onOpenAutoCareGuide = { onOpenAutoCareGuide(1) },
                cardTestTag = "dashboard_model_advisory_card",
                aiButtonTestTag = "dashboard_ai_advisory_btn",
                initiallyExpanded = true,
              )
            }
          }

          item {
            DashboardQuickActionsSection(
              selectedVehicleId = selectedVehicle.id,
              activeRemindersCount = uiState.activeRemindersCount,
              preferences = preferences,
              onVoiceQuickLogClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferences.language.code)
                  putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceLogHint)
                }
                try {
                  speechLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                  voiceCommandText = ""
                  showVoiceDialog = true
                }
              },
              onCustomizeQuickActionsClick = { showCustomizeQaDialog = true },
              onNavigateToVehicleProfile = onNavigateToVehicleProfile,
              onNavigateToAddVehicle = onNavigateToAddVehicle,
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
          }

          item {
            GarageOverviewRow(
              activeCount = uiState.activeVehicles.size,
              archivedCount = uiState.archivedCount,
              preferences = preferences,
              onOpenGarage = onNavigateToGarage,
            )
          }

          item {
            DashboardHealthStatusSection(
              overallState = uiState.healthReport?.overallState ?: HealthState.UNKNOWN,
              preferences = preferences,
              onOpenHealth = onOpenHealth,
            )
          }
        }
      }
    }
  }
}

private fun handleVoiceQuickLog(
  parsed: ParsedVoiceCommand,
  vehicle: Vehicle,
  viewModel: DashboardViewModel,
  strings: AppStrings,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  onOpenOdometerDialog: () -> Unit,
  onOpenFuel: () -> Unit,
  onOpenMaintenance: () -> Unit,
  onOpenRepairs: () -> Unit,
  onOpenAnalytics: () -> Unit,
) {
  when (parsed.actionType) {
    VoiceQuickLogType.FUEL -> {
      if (parsed.amount != null || parsed.liters != null) {
        viewModel.quickLogFuel(
          vehicle = vehicle,
          liters = parsed.liters,
          totalAmount = parsed.amount,
          odometerKm = parsed.odometerKm,
          note = parsed.titleOrNote,
        )
        scope.launch { snackbarHostState.showSnackbar(strings.voiceLogSavedMsg) }
      } else {
        onOpenFuel()
      }
    }
    VoiceQuickLogType.EXPENSE -> {
      if (parsed.amount != null) {
        viewModel.quickLogExpense(
          vehicleId = vehicle.id,
          title = parsed.titleOrNote,
          amount = parsed.amount,
          category = ExpenseCategory.OTHER,
        )
        scope.launch { snackbarHostState.showSnackbar(strings.voiceLogSavedMsg) }
      } else {
        onOpenAnalytics()
      }
    }
    VoiceQuickLogType.ODOMETER -> {
      val odo = parsed.odometerKm
      if (odo != null && odo >= vehicle.currentOdometerKm) {
        viewModel.updateOdometer(vehicle.id, odo)
        scope.launch { snackbarHostState.showSnackbar(strings.msgOdometerUpdated) }
      } else {
        onOpenOdometerDialog()
      }
    }
    VoiceQuickLogType.PARKING -> {
      viewModel.quickLogParking(vehicle.id, parsed.titleOrNote)
      scope.launch { snackbarHostState.showSnackbar(strings.voiceLogSavedMsg) }
    }
    VoiceQuickLogType.MAINTENANCE -> onOpenMaintenance()
    VoiceQuickLogType.REPAIR -> {
      if (parsed.amount != null || parsed.titleOrNote.isNotBlank()) {
        viewModel.quickLogRepair(
          vehicle = vehicle,
          problemDescription = parsed.titleOrNote,
          totalAmount = parsed.amount,
          category = parsed.repairCategory,
        )
        scope.launch { snackbarHostState.showSnackbar(strings.voiceLogSavedMsg) }
      } else {
        onOpenRepairs()
      }
    }
    VoiceQuickLogType.UNKNOWN -> {
      if (parsed.amount != null) {
        viewModel.quickLogExpense(vehicle.id, parsed.titleOrNote, parsed.amount)
        scope.launch { snackbarHostState.showSnackbar(strings.voiceLogSavedMsg) }
      } else {
        onOpenAnalytics()
      }
    }
  }
}
