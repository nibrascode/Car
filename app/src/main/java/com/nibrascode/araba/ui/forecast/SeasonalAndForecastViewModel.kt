package com.nibrascode.araba.ui.forecast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.OwnershipForecastSummary
import com.nibrascode.araba.core.model.PrepSeason
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.SeasonalPrepRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.OwnershipForecastCalculator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.SeasonalPrepRepository
import com.nibrascode.araba.data.repository.TripRepository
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
import java.util.Calendar
import javax.inject.Inject

data class SeasonalAndForecastUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val forecast: OwnershipForecastSummary = OwnershipForecastSummary(),
  val costInsight: OwnershipForecastCalculator.OwnershipCostInsight = OwnershipForecastCalculator.OwnershipCostInsight(),
  val repairs: List<RepairRecord> = emptyList(),
  val seasonalRecords: List<SeasonalPrepRecord> = emptyList(),
  val currentYear: Int = Calendar.getInstance().get(Calendar.YEAR),
  val aiForecastText: String = "",
  val isGeneratingAiForecast: Boolean = false,
  val aiForecastError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SeasonalAndForecastViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  private val fuelRepository: FuelRepository,
  private val evChargingRepository: EvChargingRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val tripRepository: TripRepository,
  private val seasonalPrepRepository: SeasonalPrepRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val aiTextFlow = MutableStateFlow("")
  private val isBusyFlow = MutableStateFlow(false)
  private val aiErrorFlow = MutableStateFlow<String?>(null)
  private val languageFlow = MutableStateFlow(AppLanguage.ENGLISH)
  private var aiJob: Job? = null

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { vehicles, prefs ->
    languageFlow.value = prefs.language
    vehicles.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: vehicles.firstOrNull { it.isPrimary }
      ?: vehicles.firstOrNull()
  }

  private val aiMetaFlow = combine(aiTextFlow, isBusyFlow, aiErrorFlow) { text, busy, err ->
    Triple(text, busy, err)
  }

  val uiState: StateFlow<SeasonalAndForecastUiState> = activeVehicleFlow.flatMapLatest { vehicle ->
    if (vehicle == null) {
      flowOf(SeasonalAndForecastUiState(isLoading = false))
    } else {
      val coreFlow = combine(
        fuelRepository.observeForVehicle(vehicle.id),
        evChargingRepository.observeForVehicle(vehicle.id),
        maintenanceRepository.observeRecords(vehicle.id),
        maintenanceRepository.observeSchedules(vehicle.id),
        repairRepository.observeForVehicle(vehicle.id),
      ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreData(
          fuels = arr[0] as List<com.nibrascode.araba.core.model.FuelLog>,
          evs = arr[1] as List<com.nibrascode.araba.core.model.EvChargingSession>,
          maint = arr[2] as List<com.nibrascode.araba.core.model.MaintenanceRecord>,
          schedules = arr[3] as List<com.nibrascode.araba.core.model.MaintenanceSchedule>,
          repairs = arr[4] as List<RepairRecord>,
        )
      }

      combine(
        coreFlow,
        tripRepository.observeForVehicle(vehicle.id),
        seasonalPrepRepository.observeForVehicle(vehicle.id),
        aiMetaFlow,
      ) { core, trips, seasonal, (aiText, isBusy, aiErr) ->
        val forecast = OwnershipForecastCalculator.compute(
          vehicle = vehicle,
          fuelLogs = core.fuels,
          evSessions = core.evs,
          maintenanceRecords = core.maint,
          schedules = core.schedules,
          trips = trips,
        )
        val insight = OwnershipForecastCalculator.computeCostInsight(
          forecast = forecast,
          repairs = core.repairs,
        )
        SeasonalAndForecastUiState(
          isLoading = false,
          activeVehicle = vehicle,
          forecast = forecast,
          costInsight = insight,
          repairs = core.repairs,
          seasonalRecords = seasonal,
          aiForecastText = aiText,
          isGeneratingAiForecast = isBusy,
          aiForecastError = aiErr,
        )
      }
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SeasonalAndForecastUiState())

  private data class CoreData(
    val fuels: List<com.nibrascode.araba.core.model.FuelLog>,
    val evs: List<com.nibrascode.araba.core.model.EvChargingSession>,
    val maint: List<com.nibrascode.araba.core.model.MaintenanceRecord>,
    val schedules: List<com.nibrascode.araba.core.model.MaintenanceSchedule>,
    val repairs: List<RepairRecord>,
  )

  fun requestAiOwnershipForecast() {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    aiJob?.cancel()
    aiTextFlow.value = ""
    aiErrorFlow.value = null
    isBusyFlow.value = true
    val lang = languageFlow.value

    aiJob = viewModelScope.launch {
      try {
        aiRepository.streamOwnershipCostForecast(
          language = lang,
          vehicle = vehicle,
          forecast = state.forecast,
          repairs = state.repairs,
          repairSpend12M = state.costInsight.repairSpendLast12M,
        ).collect { accumulated ->
          aiTextFlow.value = accumulated
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        aiErrorFlow.value = e.localizedMessage ?: "AI request failed"
      } finally {
        isBusyFlow.value = false
      }
    }
  }

  fun saveSeasonalProgress(
    season: PrepSeason,
    checkedKeys: Set<String>,
    onSaved: () -> Unit,
  ) {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    val existingId = state.seasonalRecords.firstOrNull {
      it.season == season && it.seasonYear == state.currentYear
    }?.id ?: 0L
    viewModelScope.launch {
      seasonalPrepRepository.upsertChecklist(
        existingId = existingId,
        vehicleId = vehicle.id,
        season = season,
        year = state.currentYear,
        checkedKeys = checkedKeys,
      )
      onSaved()
    }
  }
}
