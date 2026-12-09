package com.nibrascode.araba.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.DrivingPacePrediction
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.ParkingSpot
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderStatus
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.core.model.VehicleModelAdvisory
import com.nibrascode.araba.core.model.VehicleTechnicalSpecs
import com.nibrascode.araba.data.calculator.BudgetEvaluator
import com.nibrascode.araba.data.calculator.DrivingPaceCalculator
import com.nibrascode.araba.data.calculator.ExpenseAggregator
import com.nibrascode.araba.data.calculator.ModelAdvisoryEngine
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.ExpenseBudgetRepository
import com.nibrascode.araba.data.repository.ExpenseRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.ParkingRepository
import com.nibrascode.araba.data.repository.PartWarrantyRepository
import com.nibrascode.araba.data.repository.ReminderRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.TrafficFineRepository
import com.nibrascode.araba.data.repository.TripRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import com.nibrascode.araba.data.repository.VehicleTechSpecRepository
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
  val isLoading: Boolean = true,
  val activeVehicles: List<Vehicle> = emptyList(),
  val archivedCount: Int = 0,
  val selectedVehicle: Vehicle? = null,
  val techSpecs: VehicleTechnicalSpecs? = null,
  val healthReport: VehicleHealthReport? = null,
  val drivingPace: DrivingPacePrediction? = null,
  val totalDrivenTripsKm: Int = 0,
  val modelAdvisory: VehicleModelAdvisory? = null,
  val aiAdvisoryText: String? = null,
  val isGeneratingAiAdvisory: Boolean = false,
  val aiAdvisoryError: String? = null,
  val activeRemindersCount: Int = 0,
  val budgetAlertCount: Int = 0,
  val hasExceededBudget: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val tireRepository: TireRepository,
  private val documentRepository: DocumentRepository,
  private val reminderRepository: ReminderRepository,
  private val fuelRepository: FuelRepository,
  private val repairRepository: RepairRepository,
  private val expenseRepository: ExpenseRepository,
  private val evChargingRepository: EvChargingRepository,
  private val expenseBudgetRepository: ExpenseBudgetRepository,
  private val tripRepository: TripRepository,
  private val trafficFineRepository: TrafficFineRepository,
  private val partWarrantyRepository: PartWarrantyRepository,
  private val parkingRepository: ParkingRepository,
  private val vehicleTechSpecRepository: VehicleTechSpecRepository,
  private val aiAutomotiveRepository: AiAutomotiveRepository,
) : ViewModel() {

  private data class AiAdvisoryState(
    val vehicleId: Long? = null,
    val language: AppLanguage? = null,
    val text: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
  )

  private val aiAdvisoryState = MutableStateFlow(AiAdvisoryState())

  private val baseFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    vehicleRepository.observeArchivedVehicles(),
    preferencesRepository.preferences,
  ) { active, archived, prefs ->
    val selected = active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
    BaseSelection(active, archived.size, selected, prefs.language, prefs.distanceUnit)
  }

  private val expenseInputsFlow = combine(
    fuelRepository.observeAll(),
    maintenanceRepository.observeAllRecords(),
    repairRepository.observeAll(),
    tireRepository.observeAll(),
    expenseRepository.observeAll(),
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    val fuel = arr[0] as List<FuelLog>
    @Suppress("UNCHECKED_CAST")
    val maint = arr[1] as List<MaintenanceRecord>
    @Suppress("UNCHECKED_CAST")
    val repairs = arr[2] as List<RepairRecord>
    @Suppress("UNCHECKED_CAST")
    val tires = arr[3] as List<TireRecord>
    @Suppress("UNCHECKED_CAST")
    val manual = arr[4] as List<ExpenseRecord>
    ExpenseInputs(fuel, maint, repairs, tires, manual)
  }

  private val finesAndWarrantiesFlow = combine(
    evChargingRepository.observeAll(),
    trafficFineRepository.observeAll(),
    partWarrantyRepository.observeAll(),
  ) { ev, fines, warranties ->
    Triple(ev, fines, warranties)
  }

  private val budgetAlertsFlow = combine(
    vehicleRepository.observeAllVehicles(),
    expenseBudgetRepository.observeAll(),
    expenseInputsFlow,
    finesAndWarrantiesFlow,
  ) { vehicles, budgets, exp, extra ->
    if (budgets.isEmpty()) {
      0 to false
    } else {
      val (evSessions, fines, warranties) = extra
      val feed = ExpenseAggregator.buildUnifiedFeed(
        vehicles = vehicles,
        fuelLogs = exp.fuel,
        maintenanceRecords = exp.maint,
        repairRecords = exp.repairs,
        tireRecords = exp.tires,
        manualExpenses = exp.manual,
        evChargingSessions = evSessions,
        finesAndClaims = fines,
        partWarranties = warranties,
      )
      val evals = BudgetEvaluator.evaluateAll(budgets, feed, vehicles)
      val alertCount = evals.count { it.status != BudgetAlertStatus.ON_TRACK }
      val exceeded = evals.any { it.status == BudgetAlertStatus.EXCEEDED_100 }
      alertCount to exceeded
    }
  }

  val uiState: StateFlow<DashboardUiState> = combine(
    baseFlow,
    budgetAlertsFlow,
  ) { baseSel, (alertCount, hasExceeded) ->
    DashboardBase(
      active = baseSel.active,
      archivedCount = baseSel.archivedCount,
      selected = baseSel.selected,
      language = baseSel.language,
      distanceUnit = baseSel.distanceUnit,
      budgetAlertCount = alertCount,
      hasExceededBudget = hasExceeded,
    )
  }.flatMapLatest { base ->
    val selected = base.selected
    if (selected == null) {
      flowOf(
        DashboardUiState(
          isLoading = false,
          activeVehicles = base.active,
          archivedCount = base.archivedCount,
          selectedVehicle = null,
          healthReport = null,
          drivingPace = null,
          totalDrivenTripsKm = 0,
          modelAdvisory = null,
          activeRemindersCount = 0,
          budgetAlertCount = base.budgetAlertCount,
          hasExceededBudget = base.hasExceededBudget,
        ),
      )
    } else {
      val vehicleCoreFlow = combine(
        maintenanceRepository.observeSchedules(selected.id),
        maintenanceRepository.observeRecords(selected.id),
        tireRepository.observeForVehicle(selected.id),
        documentRepository.observeForVehicle(selected.id),
        reminderRepository.observeForVehicle(selected.id),
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        val schedules = values[0] as List<MaintenanceSchedule>
        @Suppress("UNCHECKED_CAST")
        val maintRecords = values[1] as List<MaintenanceRecord>
        @Suppress("UNCHECKED_CAST")
        val tires = values[2] as List<TireRecord>
        @Suppress("UNCHECKED_CAST")
        val docs = values[3] as List<VehicleDocument>
        @Suppress("UNCHECKED_CAST")
        val reminders = values[4] as List<ReminderItem>
        VehicleCoreData(schedules, maintRecords, tires, docs, reminders)
      }

      val paceInputsFlow = combine(
        fuelRepository.observeForVehicle(selected.id),
        evChargingRepository.observeForVehicle(selected.id),
        tripRepository.observeForVehicle(selected.id),
        repairRepository.observeForVehicle(selected.id),
        vehicleTechSpecRepository.observeForVehicle(selected.id),
      ) { fuelLogs, evSessions, trips, repairs, techSpecs ->
        PaceAndRepairs(fuelLogs, evSessions, trips, repairs, techSpecs)
      }

      combine(vehicleCoreFlow, paceInputsFlow, aiAdvisoryState) { core, extra, aiState ->
        val health = VehicleHealthCalculator.evaluate(
          vehicle = selected,
          schedules = core.schedules,
          maintenanceRecords = core.maintRecords,
          tireRecords = core.tires,
          documents = core.docs,
        )
        val pace = DrivingPaceCalculator.compute(
          vehicle = selected,
          fuelLogs = extra.fuelLogs,
          evSessions = extra.evSessions,
          trips = extra.trips,
          schedules = core.schedules,
        )
        val totalTripsKm = extra.trips.sumOf { it.distanceKm }
        val advisory = ModelAdvisoryEngine.analyze(
          vehicle = selected,
          language = base.language,
          distanceUnit = base.distanceUnit,
          schedules = core.schedules,
          repairs = extra.repairs,
          maintenanceRecords = core.maintRecords,
        )
        val sameContextAi = aiState.vehicleId == selected.id && aiState.language == base.language
        val pendingReminders = core.reminders.count { it.status != ReminderStatus.COMPLETED }
        DashboardUiState(
          isLoading = false,
          activeVehicles = base.active,
          archivedCount = base.archivedCount,
          selectedVehicle = selected,
          techSpecs = extra.techSpecs,
          healthReport = health,
          drivingPace = pace,
          totalDrivenTripsKm = totalTripsKm,
          modelAdvisory = advisory,
          aiAdvisoryText = if (sameContextAi) aiState.text else null,
          isGeneratingAiAdvisory = if (sameContextAi) aiState.isLoading else false,
          aiAdvisoryError = if (sameContextAi) aiState.error else null,
          activeRemindersCount = pendingReminders,
          budgetAlertCount = base.budgetAlertCount,
          hasExceededBudget = base.hasExceededBudget,
        )
      }
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = DashboardUiState(isLoading = true),
  )

  fun requestAiDeepAdvisory() {
    val current = uiState.value
    val vehicle = current.selectedVehicle ?: return
    viewModelScope.launch {
      val lang = preferencesRepository.preferences.first().language
      aiAdvisoryState.value = AiAdvisoryState(
        vehicleId = vehicle.id,
        language = lang,
        text = null,
        isLoading = true,
        error = null,
      )
      val schedules = maintenanceRepository.observeSchedules(vehicle.id).first()
      val repairs = repairRepository.observeForVehicle(vehicle.id).first()
      val result = aiAutomotiveRepository.generateModelAdvisory(
        language = lang,
        vehicle = vehicle,
        schedules = schedules,
        repairs = repairs,
      )
      aiAdvisoryState.update { state ->
        if (result.isSuccess) {
          state.copy(text = result.getOrNull(), isLoading = false, error = null)
        } else {
          state.copy(isLoading = false, error = result.exceptionOrNull()?.localizedMessage ?: "AI advisory failed")
        }
      }
    }
  }

  fun selectVehicle(vehicleId: Long) {
    viewModelScope.launch {
      preferencesRepository.setSelectedVehicleId(vehicleId)
    }
  }

  fun updateOdometer(vehicleId: Long, newOdometerKm: Int) {
    viewModelScope.launch {
      vehicleRepository.updateOdometer(vehicleId, newOdometerKm)
    }
  }

  fun quickLogFuel(
    vehicle: Vehicle,
    liters: Double?,
    totalAmount: Double?,
    odometerKm: Int?,
    note: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val targetOdo = odometerKm?.coerceAtLeast(0) ?: vehicle.currentOdometerKm
      val safeLiters = liters?.coerceAtLeast(0.0) ?: 0.0
      val safeTotal = totalAmount?.coerceAtLeast(0.0) ?: 0.0
      val ppl = if (safeLiters > 0.0 && safeTotal > 0.0) safeTotal / safeLiters else 0.0
      fuelRepository.saveFuelLog(
        FuelLog(
          vehicleId = vehicle.id,
          dateMillis = System.currentTimeMillis(),
          odometerKm = targetOdo,
          liters = safeLiters,
          pricePerLiter = ppl,
          totalAmount = safeTotal,
          currency = currency,
          notes = note.trim(),
        ),
      )
      if (odometerKm != null && odometerKm > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(vehicle.id, odometerKm)
      }
    }
  }

  fun quickLogExpense(
    vehicleId: Long,
    title: String,
    amount: Double,
    category: ExpenseCategory = ExpenseCategory.OTHER,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      expenseRepository.saveExpense(
        ExpenseRecord(
          vehicleId = vehicleId,
          category = category,
          title = title.trim().ifBlank { "Expense" },
          amount = amount.coerceAtLeast(0.0),
          currency = currency,
          dateMillis = System.currentTimeMillis(),
        ),
      )
    }
  }

  fun quickLogParking(vehicleId: Long, note: String) {
    viewModelScope.launch {
      parkingRepository.saveSpot(
        ParkingSpot(
          vehicleId = vehicleId,
          parkedAtMillis = System.currentTimeMillis(),
          zoneOrFloor = note.trim().take(60),
          notes = note.trim(),
        ),
      )
    }
  }

  fun quickLogRepair(
    vehicle: Vehicle,
    problemDescription: String,
    totalAmount: Double?,
    category: com.nibrascode.araba.core.model.MaintenanceGroup?,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      repairRepository.saveRepair(
        RepairRecord(
          vehicleId = vehicle.id,
          dateMillis = System.currentTimeMillis(),
          odometerKm = vehicle.currentOdometerKm,
          systemCategory = category ?: com.nibrascode.araba.core.model.MaintenanceGroup.OTHER,
          problemDescription = problemDescription.trim().ifBlank { "Repair" },
          partsCost = totalAmount?.coerceAtLeast(0.0) ?: 0.0,
          currency = currency,
        ),
      )
    }
  }

  private data class BaseSelection(
    val active: List<Vehicle>,
    val archivedCount: Int,
    val selected: Vehicle?,
    val language: AppLanguage,
    val distanceUnit: DistanceUnit,
  )

  private data class ExpenseInputs(
    val fuel: List<FuelLog>,
    val maint: List<MaintenanceRecord>,
    val repairs: List<RepairRecord>,
    val tires: List<TireRecord>,
    val manual: List<ExpenseRecord>,
  )

  private data class VehicleCoreData(
    val schedules: List<MaintenanceSchedule>,
    val maintRecords: List<MaintenanceRecord>,
    val tires: List<TireRecord>,
    val docs: List<VehicleDocument>,
    val reminders: List<ReminderItem>,
  )

  private data class PaceAndRepairs(
    val fuelLogs: List<FuelLog>,
    val evSessions: List<EvChargingSession>,
    val trips: List<TripLog>,
    val repairs: List<RepairRecord>,
    val techSpecs: VehicleTechnicalSpecs?,
  )

  private data class DashboardBase(
    val active: List<Vehicle>,
    val archivedCount: Int,
    val selected: Vehicle?,
    val language: AppLanguage,
    val distanceUnit: DistanceUnit,
    val budgetAlertCount: Int,
    val hasExceededBudget: Boolean,
  )
}
