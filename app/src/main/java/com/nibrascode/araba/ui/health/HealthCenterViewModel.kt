package com.nibrascode.araba.ui.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.data.calculator.ClimateSeason
import com.nibrascode.araba.data.calculator.ModelSpecificKnowledgeBase
import com.nibrascode.araba.data.calculator.SeasonalReadinessCalculator
import com.nibrascode.araba.data.calculator.SeasonalReadinessReport
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HealthCenterUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val report: VehicleHealthReport? = null,
  val schedules: List<MaintenanceSchedule> = emptyList(),
  val modelWeakPoints: List<String> = emptyList(),
  val selectedSeason: ClimateSeason = ClimateSeason.WINTER_FROST,
  val seasonalReport: SeasonalReadinessReport? = null,
  val aiPlanText: String = "",
  val isGeneratingAiPlan: Boolean = false,
  val aiPlanError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HealthCenterViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  maintenanceRepository: MaintenanceRepository,
  tireRepository: TireRepository,
  documentRepository: DocumentRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val aiPlanTextFlow = MutableStateFlow("")
  private val isGeneratingFlow = MutableStateFlow(false)
  private val aiPlanErrorFlow = MutableStateFlow<String?>(null)
  private val selectedSeasonFlow = MutableStateFlow(ClimateSeason.WINTER_FROST)
  private val languageFlow = MutableStateFlow(AppLanguage.ENGLISH)
  private var aiJob: Job? = null

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    languageFlow.value = prefs.language
    (active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()) to prefs.language
  }

  private val interactiveMetaFlow = combine(
    aiPlanTextFlow,
    isGeneratingFlow,
    aiPlanErrorFlow,
    selectedSeasonFlow,
  ) { text, busy, err, season ->
    QuadMeta(text, busy, err, season)
  }

  val uiState: StateFlow<HealthCenterUiState> = activeVehicleFlow.flatMapLatest { (vehicle, lang) ->
    if (vehicle == null) {
      flowOf(HealthCenterUiState(isLoading = false))
    } else {
      combine(
        maintenanceRepository.observeSchedules(vehicle.id),
        maintenanceRepository.observeRecords(vehicle.id),
        tireRepository.observeForVehicle(vehicle.id),
        documentRepository.observeForVehicle(vehicle.id),
        interactiveMetaFlow,
      ) { schedules, records, tires, docs, meta ->
        val report = VehicleHealthCalculator.evaluate(
          vehicle = vehicle,
          schedules = schedules,
          maintenanceRecords = records,
          tireRecords = tires,
          documents = docs,
        )
        val seasonalReport = SeasonalReadinessCalculator.evaluate(
          season = meta.season,
          vehicle = vehicle,
          healthReport = report,
          tires = tires,
          maintenanceRecords = records,
          lang = lang,
        )
        val (issues, _) = ModelSpecificKnowledgeBase.lookup(
          makeRaw = vehicle.manufacturer,
          modelRaw = vehicle.model,
          year = vehicle.modelYear,
          fuel = vehicle.fuelType,
          transmission = vehicle.transmission,
          lang = lang,
        )
        HealthCenterUiState(
          isLoading = false,
          activeVehicle = vehicle,
          report = report,
          schedules = schedules,
          modelWeakPoints = issues.take(4),
          selectedSeason = meta.season,
          seasonalReport = seasonalReport,
          aiPlanText = meta.aiText,
          isGeneratingAiPlan = meta.isBusy,
          aiPlanError = meta.aiError,
        )
      }
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = HealthCenterUiState(isLoading = true),
  )

  fun selectSeason(season: ClimateSeason) {
    selectedSeasonFlow.value = season
  }

  fun requestAiHealthPlan() {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    aiJob?.cancel()
    aiPlanTextFlow.value = ""
    aiPlanErrorFlow.value = null
    isGeneratingFlow.value = true

    val lang = languageFlow.value
    aiJob = viewModelScope.launch {
      try {
        aiRepository.streamHealthAndServicePlan(
          language = lang,
          vehicle = vehicle,
          healthReport = state.report,
          schedules = state.schedules,
        ).collect { chunked ->
          aiPlanTextFlow.value = chunked
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        aiPlanErrorFlow.value = e.localizedMessage ?: "AI health briefing error"
      } finally {
        isGeneratingFlow.value = false
      }
    }
  }

  private data class QuadMeta(
    val aiText: String,
    val isBusy: Boolean,
    val aiError: String?,
    val season: ClimateSeason,
  )
}
