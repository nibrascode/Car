package com.nibrascode.araba.ui.vehicle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleModelAdvisory
import com.nibrascode.araba.core.model.VehicleTechnicalSpecs
import com.nibrascode.araba.data.calculator.ModelAdvisoryEngine
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import com.nibrascode.araba.data.repository.VehicleTechSpecRepository
import com.nibrascode.araba.navigation.AppRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface VehicleProfileUiState {
  data object Loading : VehicleProfileUiState
  data object NotFound : VehicleProfileUiState
  data class Ready(
    val vehicle: Vehicle,
    val techSpecs: VehicleTechnicalSpecs? = null,
    val modelAdvisory: VehicleModelAdvisory? = null,
    val aiAdvisoryText: String? = null,
    val isGeneratingAiAdvisory: Boolean = false,
    val aiAdvisoryError: String? = null,
  ) : VehicleProfileUiState
}

@HiltViewModel
class VehicleProfileViewModel @Inject constructor(
  savedStateHandle: SavedStateHandle,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val techSpecRepository: VehicleTechSpecRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val aiAutomotiveRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val route = savedStateHandle.toRoute<AppRoute.VehicleProfile>()

  private data class AiState(
    val language: AppLanguage? = null,
    val text: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
  )

  private val aiState = MutableStateFlow(AiState())

  private val historyFlow = combine(
    maintenanceRepository.observeSchedules(route.vehicleId),
    maintenanceRepository.observeRecords(route.vehicleId),
    repairRepository.observeForVehicle(route.vehicleId),
  ) { schedules, records, repairs ->
    Triple(schedules, records, repairs)
  }

  val uiState: StateFlow<VehicleProfileUiState> = combine(
    vehicleRepository.observeVehicle(route.vehicleId),
    techSpecRepository.observeForVehicle(route.vehicleId),
    preferencesRepository.preferences,
    historyFlow,
    aiState,
  ) { vehicle, specs, prefs, history, ai ->
    if (vehicle == null) {
      VehicleProfileUiState.NotFound
    } else {
      val (schedules: List<MaintenanceSchedule>, records: List<MaintenanceRecord>, repairs: List<RepairRecord>) = history
      val advisory = ModelAdvisoryEngine.analyze(
        vehicle = vehicle,
        language = prefs.language,
        distanceUnit = prefs.distanceUnit,
        schedules = schedules,
        repairs = repairs,
        maintenanceRecords = records,
      )
      val sameLang = ai.language == prefs.language
      VehicleProfileUiState.Ready(
        vehicle = vehicle,
        techSpecs = specs,
        modelAdvisory = advisory,
        aiAdvisoryText = if (sameLang) ai.text else null,
        isGeneratingAiAdvisory = if (sameLang) ai.isLoading else false,
        aiAdvisoryError = if (sameLang) ai.error else null,
      )
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = VehicleProfileUiState.Loading,
  )

  fun requestAiDeepAdvisory() {
    val ready = uiState.value as? VehicleProfileUiState.Ready ?: return
    viewModelScope.launch {
      val lang = preferencesRepository.preferences.first().language
      aiState.value = AiState(language = lang, isLoading = true)
      val schedules = maintenanceRepository.observeSchedules(ready.vehicle.id).first()
      val repairs = repairRepository.observeForVehicle(ready.vehicle.id).first()
      val result = aiAutomotiveRepository.generateModelAdvisory(
        language = lang,
        vehicle = ready.vehicle,
        schedules = schedules,
        repairs = repairs,
      )
      aiState.update { state ->
        if (result.isSuccess) {
          state.copy(text = result.getOrNull(), isLoading = false, error = null)
        } else {
          state.copy(isLoading = false, error = result.exceptionOrNull()?.localizedMessage ?: "AI advisory failed")
        }
      }
    }
  }

  fun saveTechSpecs(specs: VehicleTechnicalSpecs) {
    viewModelScope.launch {
      techSpecRepository.saveSpecs(
        specs.copy(
          vehicleId = route.vehicleId,
          updatedAt = System.currentTimeMillis(),
        ),
      )
    }
  }

  fun updateOdometer(newOdometerKm: Int) {
    viewModelScope.launch {
      vehicleRepository.updateOdometer(route.vehicleId, newOdometerKm)
    }
  }

  fun setPrimary() {
    viewModelScope.launch {
      vehicleRepository.setPrimaryVehicle(route.vehicleId)
      preferencesRepository.setSelectedVehicleId(route.vehicleId)
    }
  }

  fun selectAsActive() {
    viewModelScope.launch {
      preferencesRepository.setSelectedVehicleId(route.vehicleId)
    }
  }

  fun archive() {
    viewModelScope.launch {
      vehicleRepository.archiveVehicle(route.vehicleId)
    }
  }

  fun restore() {
    viewModelScope.launch {
      vehicleRepository.restoreVehicle(route.vehicleId)
    }
  }

  fun delete(onDeleted: () -> Unit) {
    viewModelScope.launch {
      vehicleRepository.deleteVehicle(route.vehicleId)
      onDeleted()
    }
  }
}
