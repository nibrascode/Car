package com.nibrascode.araba.ui.compare

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.VehicleComparisonMetrics
import com.nibrascode.araba.data.calculator.VehicleComparisonCalculator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.ExpenseRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.TripRepository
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

data class VehicleComparisonUiState(
  val isLoading: Boolean = true,
  val metrics: List<VehicleComparisonMetrics> = emptyList(),
  val lowestCostVehicleId: Long? = null,
  val bestHealthVehicleId: Long? = null,
  val mostEfficientVehicleId: Long? = null,
  val aiVerdictText: String = "",
  val isGeneratingAiVerdict: Boolean = false,
  val aiVerdictError: String? = null,
)

@HiltViewModel
class VehicleComparisonViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  fuelRepository: FuelRepository,
  evChargingRepository: EvChargingRepository,
  maintenanceRepository: MaintenanceRepository,
  tireRepository: TireRepository,
  repairRepository: RepairRepository,
  expenseRepository: ExpenseRepository,
  documentRepository: DocumentRepository,
  tripRepository: TripRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val aiTextFlow = MutableStateFlow("")
  private val isBusyFlow = MutableStateFlow(false)
  private val aiErrorFlow = MutableStateFlow<String?>(null)
  private val languageFlow = MutableStateFlow(AppLanguage.ENGLISH)
  private var aiJob: Job? = null

  private val costFlows = combine(
    vehicleRepository.observeActiveVehicles(),
    fuelRepository.observeAll(),
    evChargingRepository.observeAll(),
    maintenanceRepository.observeAllRecords(),
    maintenanceRepository.observeAllSchedules(),
  ) { vehicles, fuel, ev, maint, schedules ->
    CostBundle(vehicles, fuel, ev, maint, schedules)
  }

  private val conditionFlows = combine(
    tireRepository.observeAll(),
    repairRepository.observeAll(),
    expenseRepository.observeAll(),
    documentRepository.observeAll(),
    tripRepository.observeAll(),
  ) { tires, repairs, expenses, docs, trips ->
    ConditionBundle(tires, repairs, expenses, docs, trips)
  }

  private val aiMetaFlow = combine(
    preferencesRepository.preferences,
    aiTextFlow,
    isBusyFlow,
    aiErrorFlow,
  ) { prefs, text, busy, err ->
    languageFlow.value = prefs.language
    Triple(text, busy, err)
  }

  val uiState: StateFlow<VehicleComparisonUiState> = combine(costFlows, conditionFlows, aiMetaFlow) { cost, cond, (aiText, isBusy, aiErr) ->
    val metrics = VehicleComparisonCalculator.compareVehicles(
      vehicles = cost.vehicles,
      fuelLogs = cost.fuel,
      evSessions = cost.ev,
      maintenanceRecords = cost.maint,
      schedules = cost.schedules,
      tireRecords = cond.tires,
      repairRecords = cond.repairs,
      manualExpenses = cond.expenses,
      documents = cond.docs,
      trips = cond.trips,
    )
    val lowestCostId = if (metrics.size >= 2) {
      metrics
        .filter { it.totalOwnershipCost > 0.0 }
        .minByOrNull { it.costPer100Km ?: it.totalOwnershipCost }
        ?.vehicle
        ?.id
    } else null
    val bestHealthId = if (metrics.size >= 2) {
      metrics.maxByOrNull { it.healthScorePercent }?.vehicle?.id
    } else null
    val mostEfficientId = if (metrics.size >= 2) {
      metrics
        .filter { it.avgLitersPer100Km != null || it.avgKwhPer100Km != null }
        .minByOrNull { it.avgLitersPer100Km ?: (it.avgKwhPer100Km ?: Double.MAX_VALUE) }
        ?.vehicle
        ?.id
    } else null

    VehicleComparisonUiState(
      isLoading = false,
      metrics = metrics,
      lowestCostVehicleId = lowestCostId,
      bestHealthVehicleId = bestHealthId,
      mostEfficientVehicleId = mostEfficientId,
      aiVerdictText = aiText,
      isGeneratingAiVerdict = isBusy,
      aiVerdictError = aiErr,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VehicleComparisonUiState())

  fun requestAiFleetVerdict() {
    val metrics = uiState.value.metrics
    if (metrics.isEmpty()) return
    aiJob?.cancel()
    aiTextFlow.value = ""
    aiErrorFlow.value = null
    isBusyFlow.value = true
    val lang = languageFlow.value

    aiJob = viewModelScope.launch {
      try {
        aiRepository.streamFleetComparisonVerdict(
          language = lang,
          metricsList = metrics,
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

  private data class CostBundle(
    val vehicles: List<com.nibrascode.araba.core.model.Vehicle>,
    val fuel: List<com.nibrascode.araba.core.model.FuelLog>,
    val ev: List<com.nibrascode.araba.core.model.EvChargingSession>,
    val maint: List<com.nibrascode.araba.core.model.MaintenanceRecord>,
    val schedules: List<com.nibrascode.araba.core.model.MaintenanceSchedule>,
  )

  private data class ConditionBundle(
    val tires: List<com.nibrascode.araba.core.model.TireRecord>,
    val repairs: List<com.nibrascode.araba.core.model.RepairRecord>,
    val expenses: List<com.nibrascode.araba.core.model.ExpenseRecord>,
    val docs: List<com.nibrascode.araba.core.model.VehicleDocument>,
    val trips: List<com.nibrascode.araba.core.model.TripLog>,
  )
}
