package com.nibrascode.araba.ui.passport

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.export.ResalePassportExporter
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.ResalePassportOptions
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import com.nibrascode.araba.navigation.AppRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ResalePassportUiState(
  val isLoading: Boolean = true,
  val vehicle: Vehicle? = null,
  val health: VehicleHealthReport? = null,
  val readinessScore: Int = 0,
  val maintenanceRecords: List<MaintenanceRecord> = emptyList(),
  val repairRecords: List<RepairRecord> = emptyList(),
  val tireRecords: List<TireRecord> = emptyList(),
  val documents: List<VehicleDocument> = emptyList(),
  val options: ResalePassportOptions = ResalePassportOptions(),
  val isExporting: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ResalePassportViewModel @Inject constructor(
  savedStateHandle: SavedStateHandle,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val tireRepository: TireRepository,
  private val documentRepository: DocumentRepository,
  private val exporter: ResalePassportExporter,
) : ViewModel() {

  private val route = runCatching { savedStateHandle.toRoute<AppRoute.ResalePassport>() }.getOrNull()
  private val optionsState = MutableStateFlow(ResalePassportOptions())
  private val exportingState = MutableStateFlow(false)

  private val targetVehicleFlow = combine(
    vehicleRepository.observeAllVehicles(),
    preferencesRepository.preferences,
  ) { all, prefs ->
    val targetId = route?.vehicleId
    if (targetId != null) {
      all.firstOrNull { it.id == targetId }
    } else {
      val active = all.filter { !it.isArchived }
      active.firstOrNull { it.id == prefs.selectedVehicleId }
        ?: active.firstOrNull { it.isPrimary }
        ?: active.firstOrNull()
    }
  }

  private val bundlesFlow = targetVehicleFlow.flatMapLatest { vehicle ->
    if (vehicle == null) {
      flowOf(null)
    } else {
      combine(
        maintenanceRepository.observeSchedules(vehicle.id),
        maintenanceRepository.observeRecords(vehicle.id),
        repairRepository.observeForVehicle(vehicle.id),
        tireRepository.observeForVehicle(vehicle.id),
        documentRepository.observeForVehicle(vehicle.id),
      ) { schedules, records, repairs, tires, docs ->
        val health = VehicleHealthCalculator.evaluate(
          vehicle = vehicle,
          schedules = schedules,
          maintenanceRecords = records,
          tireRecords = tires,
          documents = docs,
        )
        listOf(health, records, repairs, tires, docs)
      }
    }
  }

  @Suppress("UNCHECKED_CAST")
  val uiState: StateFlow<ResalePassportUiState> = combine(
    targetVehicleFlow,
    bundlesFlow,
    optionsState,
    exportingState,
  ) { vehicle, bundle, options, isExporting ->
    if (vehicle == null || bundle == null) {
      ResalePassportUiState(isLoading = false, vehicle = vehicle, options = options, isExporting = isExporting)
    } else {
      val health = bundle[0] as VehicleHealthReport
      val maint = bundle[1] as List<MaintenanceRecord>
      val repairs = bundle[2] as List<RepairRecord>
      val tires = bundle[3] as List<TireRecord>
      val docs = bundle[4] as List<VehicleDocument>
      val readiness = com.nibrascode.araba.data.calculator.ResaleReadinessCalculator.computeReadinessScore(
        health = health,
        maintenanceRecords = maint,
        repairRecords = repairs,
        tireRecords = tires,
        documents = docs,
      )
      ResalePassportUiState(
        isLoading = false,
        vehicle = vehicle,
        health = health,
        readinessScore = readiness,
        maintenanceRecords = maint,
        repairRecords = repairs,
        tireRecords = tires,
        documents = docs,
        options = options,
        isExporting = isExporting,
      )
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ResalePassportUiState())

  fun updateOptions(transform: (ResalePassportOptions) -> ResalePassportOptions) {
    optionsState.value = transform(optionsState.value)
  }

  fun exportPdf(uri: Uri, onComplete: (Boolean) -> Unit) {
    val state = uiState.value
    val vehicle = state.vehicle ?: return
    val health = state.health ?: return
    viewModelScope.launch {
      exportingState.value = true
      val prefs = preferencesRepository.preferences.first()
      val strings = stringsForLanguage(prefs.language)
      val ok = exporter.exportPassportPdfToUri(
        uri = uri,
        vehicle = vehicle,
        health = health,
        maintenanceRecords = state.maintenanceRecords,
        repairRecords = state.repairRecords,
        tireRecords = state.tireRecords,
        documents = state.documents,
        options = state.options,
        strings = strings,
        preferences = prefs,
      )
      exportingState.value = false
      onComplete(ok)
    }
  }
}
