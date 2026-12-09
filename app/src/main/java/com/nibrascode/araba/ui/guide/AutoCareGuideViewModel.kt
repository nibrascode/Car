package com.nibrascode.araba.ui.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AutoCareGuideUiState(
  val vehicles: List<Vehicle> = emptyList(),
  val selectedVehicle: Vehicle? = null,
  val oemAiLookupText: String = "",
  val isLoadingOemAi: Boolean = false,
  val oemAiError: String? = null,
)

@HiltViewModel
class AutoCareGuideViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val oemAiTextFlow = MutableStateFlow("")
  private val isLoadingOemFlow = MutableStateFlow(false)
  private val oemAiErrorFlow = MutableStateFlow<String?>(null)
  private val languageFlow = MutableStateFlow(AppLanguage.ENGLISH)
  private var oemAiJob: Job? = null

  private val baseFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    languageFlow.value = prefs.language
    val selected = active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
    active to selected
  }

  val uiState: StateFlow<AutoCareGuideUiState> = combine(
    baseFlow,
    oemAiTextFlow,
    isLoadingOemFlow,
    oemAiErrorFlow,
  ) { (active, selected), aiText, loading, err ->
    AutoCareGuideUiState(
      vehicles = active,
      selectedVehicle = selected,
      oemAiLookupText = aiText,
      isLoadingOemAi = loading,
      oemAiError = err,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = AutoCareGuideUiState(),
  )

  fun lookupOemPartsWithAi(queryFilter: String = "") {
    val vehicle = uiState.value.selectedVehicle
    oemAiJob?.cancel()
    oemAiTextFlow.value = ""
    oemAiErrorFlow.value = null
    isLoadingOemFlow.value = true
    val lang = languageFlow.value
    oemAiJob = viewModelScope.launch {
      try {
        aiRepository.streamOemPartsLookup(
          language = lang,
          vehicle = vehicle,
          searchFilter = queryFilter,
        ).collect { text ->
          oemAiTextFlow.value = text
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        oemAiErrorFlow.value = e.localizedMessage ?: "AI OEM lookup error"
      } finally {
        isLoadingOemFlow.value = false
      }
    }
  }
}
