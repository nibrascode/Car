package com.example.ui.carmode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.UserPreferencesRepository
import com.example.core.location.LiveTripRecorder
import com.example.core.model.LiveTripState
import com.example.core.model.LiveTripStatus
import com.example.core.model.Vehicle
import com.example.core.model.VehicleHealthReport
import com.example.core.obd.ObdBluetoothManager
import com.example.core.obd.ObdConnectionState
import com.example.core.obd.ObdLiveTelemetry
import com.example.data.calculator.ObdTelemetryAlert
import com.example.data.calculator.ObdTelemetrySafetyEvaluator
import com.example.data.calculator.VehicleHealthCalculator
import com.example.data.repository.DocumentRepository
import com.example.data.repository.MaintenanceRepository
import com.example.data.repository.TireRepository
import com.example.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CarModeUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val healthReport: VehicleHealthReport? = null,
  val obdConnectionState: ObdConnectionState = ObdConnectionState.DISCONNECTED,
  val obdTelemetry: ObdLiveTelemetry? = null,
  val safetyAlerts: List<ObdTelemetryAlert> = emptyList(),
  val liveTripState: LiveTripState = LiveTripState(),
  val ttsAlertsEnabled: Boolean = true,
) {
  val displaySpeedKmh: Int
    get() = obdTelemetry?.speedKmh
      ?: if (liveTripState.status == LiveTripStatus.RECORDING) liveTripState.currentSpeedKmh.toInt() else 0
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CarModeViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  maintenanceRepository: MaintenanceRepository,
  tireRepository: TireRepository,
  documentRepository: DocumentRepository,
  private val obdManager: ObdBluetoothManager,
  private val liveTripRecorder: LiveTripRecorder,
) : ViewModel() {

  private val ttsEnabledFlow = MutableStateFlow(true)
  private var obdPollJob: Job? = null

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val healthFlow = activeVehicleFlow.flatMapLatest { vehicle ->
    if (vehicle == null) {
      flowOf(null)
    } else {
      combine(
        maintenanceRepository.observeSchedules(vehicle.id),
        maintenanceRepository.observeRecords(vehicle.id),
        tireRepository.observeForVehicle(vehicle.id),
        documentRepository.observeForVehicle(vehicle.id),
      ) { schedules, records, tires, docs ->
        VehicleHealthCalculator.evaluate(
          vehicle = vehicle,
          schedules = schedules,
          maintenanceRecords = records,
          tireRecords = tires,
          documents = docs,
        )
      }
    }
  }

  val uiState: StateFlow<CarModeUiState> = combine(
    activeVehicleFlow,
    healthFlow,
    obdManager.connectionState,
    obdManager.telemetry,
    liveTripRecorder.state,
    ttsEnabledFlow,
  ) { values ->
    val vehicle = values[0] as Vehicle?
    val health = values[1] as VehicleHealthReport?
    val connState = values[2] as ObdConnectionState
    val telemetry = values[3] as ObdLiveTelemetry?
    val tripState = values[4] as LiveTripState
    val ttsEnabled = values[5] as Boolean

    CarModeUiState(
      isLoading = false,
      activeVehicle = vehicle,
      healthReport = health,
      obdConnectionState = connState,
      obdTelemetry = telemetry,
      safetyAlerts = ObdTelemetrySafetyEvaluator.evaluate(telemetry),
      liveTripState = tripState,
      ttsAlertsEnabled = ttsEnabled,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = CarModeUiState(isLoading = true),
  )

  init {
    obdPollJob = viewModelScope.launch {
      while (isActive) {
        if (obdManager.connectionState.value == ObdConnectionState.CONNECTED) {
          runCatching { obdManager.readSupportedPidsAndTelemetry() }
        }
        delay(2_000L)
      }
    }
  }

  fun setTtsAlertsEnabled(enabled: Boolean) {
    ttsEnabledFlow.value = enabled
  }

  fun toggleLiveGpsTrip() {
    liveTripRecorder.refreshPermissionState()
    val current = liveTripRecorder.state.value
    val vehicleId = uiState.value.activeVehicle?.id ?: return
    when (current.status) {
      LiveTripStatus.IDLE -> liveTripRecorder.start(vehicleId)
      LiveTripStatus.RECORDING -> liveTripRecorder.pause()
      LiveTripStatus.PAUSED -> liveTripRecorder.resume()
    }
  }

  fun refreshPermissionState() {
    liveTripRecorder.refreshPermissionState()
  }

  override fun onCleared() {
    obdPollJob?.cancel()
    super.onCleared()
  }
}
