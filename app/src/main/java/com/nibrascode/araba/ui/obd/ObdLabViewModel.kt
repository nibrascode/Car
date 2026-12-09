package com.nibrascode.araba.ui.obd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.IncidentSeverity
import com.nibrascode.araba.core.model.RoadsideIncident
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.obd.ObdBluetoothManager
import com.nibrascode.araba.core.obd.ObdConnectionState
import com.nibrascode.araba.core.obd.ObdDeviceInfo
import com.nibrascode.araba.core.obd.ObdLiveTelemetry
import com.nibrascode.araba.core.obd.ObdOperationResult
import com.nibrascode.araba.data.calculator.DecodedObdDtc
import com.nibrascode.araba.data.calculator.ObdDtcCatalog
import com.nibrascode.araba.data.calculator.ObdTelemetryAlert
import com.nibrascode.araba.data.calculator.ObdTelemetrySafetyEvaluator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.RoadsideIncidentRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class ObdLabInteractiveState(
  val dtcInput: String = "",
  val aiDiagnosisText: String = "",
  val isGeneratingAi: Boolean = false,
  val aiError: String? = null,
  val isAutoPolling: Boolean = false,
  val isHudMode: Boolean = false,
  val audibleAlarmEnabled: Boolean = true,
)

data class ObdLabUiState(
  val isBluetoothSupported: Boolean = false,
  val isBluetoothEnabled: Boolean = false,
  val connectionState: ObdConnectionState = ObdConnectionState.DISCONNECTED,
  val connectedDevice: ObdDeviceInfo? = null,
  val devices: List<ObdDeviceInfo> = emptyList(),
  val telemetry: ObdLiveTelemetry? = null,
  val safetyAlerts: List<ObdTelemetryAlert> = emptyList(),
  val isBusy: Boolean = false,
  val lastErrorKey: String? = null,
  val lastErrorDetail: String? = null,
  val activeVehicle: Vehicle? = null,
  val dtcInput: String = "",
  val decodedDtcs: List<DecodedObdDtc> = emptyList(),
  val aiObdDiagnosisText: String = "",
  val isGeneratingAiDiagnosis: Boolean = false,
  val aiDiagnosisError: String? = null,
  val isAutoPolling: Boolean = false,
  val isHudMode: Boolean = false,
  val audibleAlarmEnabled: Boolean = true,
)

@HiltViewModel
class ObdLabViewModel @Inject constructor(
  private val obdManager: ObdBluetoothManager,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val aiRepository: AiAutomotiveRepository,
  private val incidentRepository: RoadsideIncidentRepository,
) : ViewModel() {

  private val busyFlow = MutableStateFlow(false)
  private val errorFlow = MutableStateFlow<Pair<String, String?>?>(null)
  private val interactiveFlow = MutableStateFlow(ObdLabInteractiveState())

  private val vehicleAndLangFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { vehicles, prefs ->
    val active = vehicles.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: vehicles.firstOrNull { it.isPrimary }
      ?: vehicles.firstOrNull()
    active to prefs.language
  }

  val uiState: StateFlow<ObdLabUiState> = combine(
    obdManager.connectionState,
    obdManager.connectedDevice,
    obdManager.discoveredDevices,
    obdManager.telemetry,
    busyFlow,
    errorFlow,
    vehicleAndLangFlow,
    interactiveFlow,
  ) { values ->
    val connState = values[0] as ObdConnectionState
    val connected = values[1] as ObdDeviceInfo?
    @Suppress("UNCHECKED_CAST")
    val devices = values[2] as List<ObdDeviceInfo>
    val telemetry = values[3] as ObdLiveTelemetry?
    val busy = values[4] as Boolean
    @Suppress("UNCHECKED_CAST")
    val err = values[5] as Pair<String, String?>?
    @Suppress("UNCHECKED_CAST")
    val vehicleAndLang = values[6] as Pair<Vehicle?, AppLanguage>
    val interactive = values[7] as ObdLabInteractiveState

    val allCodes = (telemetry?.dtcCodes.orEmpty() + ObdDtcCatalog.normalizeCodes(interactive.dtcInput)).distinct()
    val decoded = allCodes.mapNotNull { code -> ObdDtcCatalog.decode(code, vehicleAndLang.second) }

    ObdLabUiState(
      isBluetoothSupported = obdManager.isBluetoothSupported(),
      isBluetoothEnabled = obdManager.isBluetoothEnabled(),
      connectionState = connState,
      connectedDevice = connected,
      devices = devices,
      telemetry = telemetry,
      safetyAlerts = ObdTelemetrySafetyEvaluator.evaluate(telemetry),
      isBusy = busy,
      lastErrorKey = err?.first,
      lastErrorDetail = err?.second,
      activeVehicle = vehicleAndLang.first,
      dtcInput = interactive.dtcInput,
      decodedDtcs = decoded,
      aiObdDiagnosisText = interactive.aiDiagnosisText,
      isGeneratingAiDiagnosis = interactive.isGeneratingAi,
      aiDiagnosisError = interactive.aiError,
      isAutoPolling = interactive.isAutoPolling && connState == ObdConnectionState.CONNECTED,
      isHudMode = interactive.isHudMode,
      audibleAlarmEnabled = interactive.audibleAlarmEnabled,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = ObdLabUiState(
      isBluetoothSupported = obdManager.isBluetoothSupported(),
      isBluetoothEnabled = obdManager.isBluetoothEnabled(),
    ),
  )

  private var autoPollJob: Job? = null

  fun scanDevices() {
    errorFlow.value = null
    if (!obdManager.isBluetoothSupported()) {
      errorFlow.value = "bt_unsupported" to null
      return
    }
    if (!obdManager.isBluetoothEnabled()) {
      errorFlow.value = "bt_disabled" to null
      return
    }
    obdManager.refreshBondedDevices()
    obdManager.startBleScan()
  }

  fun connect(device: ObdDeviceInfo) {
    viewModelScope.launch {
      busyFlow.value = true
      errorFlow.value = null
      when (val res = obdManager.connect(device)) {
        ObdOperationResult.Success -> {
          readTelemetry()
        }
        is ObdOperationResult.Failure -> {
          errorFlow.value = res.reasonKey to res.detail
        }
      }
      busyFlow.value = false
    }
  }

  fun readTelemetry() {
    viewModelScope.launch {
      busyFlow.value = true
      errorFlow.value = null
      when (val res = obdManager.readSupportedPidsAndTelemetry()) {
        ObdOperationResult.Success -> Unit
        is ObdOperationResult.Failure -> {
          errorFlow.value = res.reasonKey to res.detail
        }
      }
      busyFlow.value = false
    }
  }

  fun disconnect() {
    toggleAutoPolling(false)
    obdManager.disconnect()
    errorFlow.value = null
  }

  fun toggleAutoPolling(enabled: Boolean) {
    autoPollJob?.cancel()
    autoPollJob = null
    interactiveFlow.update { it.copy(isAutoPolling = enabled) }
    if (!enabled) return
    autoPollJob = viewModelScope.launch {
      while (isActive && obdManager.connectionState.value == ObdConnectionState.CONNECTED) {
        if (!busyFlow.value) {
          when (val res = obdManager.readSupportedPidsAndTelemetry()) {
            ObdOperationResult.Success -> Unit
            is ObdOperationResult.Failure -> {
              errorFlow.value = res.reasonKey to res.detail
              interactiveFlow.update { it.copy(isAutoPolling = false) }
              break
            }
          }
        }
        delay(2_000L)
      }
      interactiveFlow.update { it.copy(isAutoPolling = false) }
    }
  }

  fun toggleHudMode(enabled: Boolean) {
    interactiveFlow.update { it.copy(isHudMode = enabled) }
  }

  fun toggleAudibleAlarm(enabled: Boolean) {
    interactiveFlow.update { it.copy(audibleAlarmEnabled = enabled) }
  }

  fun clearDtcCodes(onClearedSuccess: () -> Unit) {
    viewModelScope.launch {
      busyFlow.value = true
      errorFlow.value = null
      when (val res = obdManager.clearTroubleCodes()) {
        ObdOperationResult.Success -> onClearedSuccess()
        is ObdOperationResult.Failure -> {
          errorFlow.value = res.reasonKey to res.detail
        }
      }
      busyFlow.value = false
    }
  }

  fun updateDtcInput(input: String) {
    interactiveFlow.update {
      it.copy(
        dtcInput = input.uppercase(),
        aiError = null,
      )
    }
  }

  fun appendSampleDtc(code: String) {
    val clean = code.trim().uppercase()
    val existing = ObdDtcCatalog.normalizeCodes(interactiveFlow.value.dtcInput)
    val next = if (clean in existing) {
      existing
    } else {
      existing + clean
    }
    interactiveFlow.update {
      it.copy(
        dtcInput = next.joinToString(", "),
        aiDiagnosisText = "",
        aiError = null,
      )
    }
  }

  fun diagnoseDtcsWithAi(language: AppLanguage) {
    val state = uiState.value
    val codes = state.decodedDtcs.map { it.code }
    if (codes.isEmpty() || state.isGeneratingAiDiagnosis) return

    interactiveFlow.update {
      it.copy(
        isGeneratingAi = true,
        aiDiagnosisText = "",
        aiError = null,
      )
    }

    viewModelScope.launch {
      try {
        aiRepository.streamObdDtcDiagnosis(
          language = language,
          vehicle = state.activeVehicle,
          dtcCodes = codes,
          telemetry = state.telemetry,
        ).collect { text ->
          interactiveFlow.update { it.copy(aiDiagnosisText = text) }
        }
        interactiveFlow.update { it.copy(isGeneratingAi = false) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        interactiveFlow.update {
          it.copy(
            isGeneratingAi = false,
            aiError = e.localizedMessage ?: e.javaClass.simpleName,
          )
        }
      }
    }
  }

  fun saveDtcToIncidents(onSaved: () -> Unit) {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    val decoded = state.decodedDtcs
    if (decoded.isEmpty()) return

    val severity = when {
      decoded.any { it.severity == WarningSeverity.CRITICAL_STOP } -> IncidentSeverity.SEVERE
      decoded.any { it.severity == WarningSeverity.CAUTION_SERVICE } -> IncidentSeverity.MODERATE
      else -> IncidentSeverity.MINOR
    }

    val title = "OBD-II: ${decoded.joinToString(", ") { it.code }}"
    val noteBody = buildString {
      decoded.forEach { d ->
        appendLine("${d.code} — ${d.title}")
        appendLine(d.causeSummary)
      }
      state.telemetry?.let { t ->
        appendLine("---")
        appendLine(
          listOfNotNull(
            t.batteryVoltageV?.let { "Bat=${"%.2f".format(it)}V" },
            t.coolantTempC?.let { "Coolant=${it}C" },
            t.stftPercent?.let { "STFT=${"%.1f".format(it)}%" },
            t.ltftPercent?.let { "LTFT=${"%.1f".format(it)}%" },
          ).joinToString(" | "),
        )
      }
      if (state.aiObdDiagnosisText.isNotBlank()) {
        appendLine("---")
        append(state.aiObdDiagnosisText.take(800))
      }
    }.trim()

    viewModelScope.launch {
      incidentRepository.saveIncident(
        RoadsideIncident(
          vehicleId = vehicle.id,
          dateMillis = System.currentTimeMillis(),
          title = title,
          locationNote = "${vehicle.currentOdometerKm} km",
          severity = severity,
          notes = noteBody,
        ),
      )
      onSaved()
    }
  }

  override fun onCleared() {
    autoPollJob?.cancel()
    obdManager.stopBleScan()
    super.onCleared()
  }
}
