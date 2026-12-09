package com.nibrascode.araba.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.BudgetEvaluation
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.BudgetEvaluator
import com.nibrascode.araba.data.calculator.ExpenseAggregator
import com.nibrascode.araba.data.calculator.ExpenseInsightsCalculator
import com.nibrascode.araba.data.calculator.ExpenseInsightsSummary
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.ExpenseBudgetRepository
import com.nibrascode.araba.data.repository.ExpenseRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.PartWarrantyRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.TrafficFineRepository
import com.nibrascode.araba.data.repository.TripRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class ExpensePeriodFilter { ALL, LAST_30_DAYS, THIS_YEAR }

data class ExpenseAnalyticsUiState(
  val isLoading: Boolean = true,
  val vehicles: List<Vehicle> = emptyList(),
  val selectedVehicleId: Long? = null,
  val selectedCategory: ExpenseCategory? = null,
  val selectedPeriod: ExpensePeriodFilter = ExpensePeriodFilter.ALL,
  val items: List<UnifiedExpenseItem> = emptyList(),
  val totalAmount: Double = 0.0,
  val insights: ExpenseInsightsSummary = ExpenseInsightsSummary(),
  val paceWarningBudgetIds: Set<Long> = emptySet(),
  val byCategory: List<Pair<ExpenseCategory, Double>> = emptyList(),
  val byMonth: List<Pair<String, Double>> = emptyList(),
  val byVehicle: List<Pair<String, Double>> = emptyList(),
  val budgets: List<BudgetEvaluation> = emptyList(),
  val trips: List<TripLog> = emptyList(),
  val businessTripKm: Int = 0,
  val personalTripKm: Int = 0,
)

@HiltViewModel
class ExpenseAnalyticsViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val fuelRepository: FuelRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val tireRepository: TireRepository,
  private val expenseRepository: ExpenseRepository,
  private val evChargingRepository: EvChargingRepository,
  private val expenseBudgetRepository: ExpenseBudgetRepository,
  private val trafficFineRepository: TrafficFineRepository,
  private val partWarrantyRepository: PartWarrantyRepository,
  private val tripRepository: TripRepository,
) : ViewModel() {

  private val vehicleFilterFlow = MutableStateFlow<Long?>(null)
  private val categoryFilterFlow = MutableStateFlow<ExpenseCategory?>(null)
  private val periodFilterFlow = MutableStateFlow(ExpensePeriodFilter.ALL)

  private val coreSourcesFlow = combine(
    vehicleRepository.observeAllVehicles(),
    fuelRepository.observeAll(),
    maintenanceRepository.observeAllRecords(),
    repairRepository.observeAll(),
    tireRepository.observeAll(),
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    val vehicles = arr[0] as List<Vehicle>
    @Suppress("UNCHECKED_CAST")
    val fuel = arr[1] as List<com.nibrascode.araba.core.model.FuelLog>
    @Suppress("UNCHECKED_CAST")
    val maint = arr[2] as List<com.nibrascode.araba.core.model.MaintenanceRecord>
    @Suppress("UNCHECKED_CAST")
    val repairs = arr[3] as List<RepairRecord>
    @Suppress("UNCHECKED_CAST")
    val tires = arr[4] as List<TireRecord>
    CoreSources(vehicles, fuel, maint, repairs, tires)
  }

  private val extraSourcesFlow = combine(
    expenseRepository.observeAll(),
    evChargingRepository.observeAll(),
    trafficFineRepository.observeAll(),
    partWarrantyRepository.observeAll(),
    tripRepository.observeAll(),
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    val manual = arr[0] as List<ExpenseRecord>
    @Suppress("UNCHECKED_CAST")
    val evSessions = arr[1] as List<EvChargingSession>
    @Suppress("UNCHECKED_CAST")
    val fines = arr[2] as List<TrafficFineAndClaim>
    @Suppress("UNCHECKED_CAST")
    val warranties = arr[3] as List<PartWarranty>
    @Suppress("UNCHECKED_CAST")
    val trips = arr[4] as List<TripLog>
    ExtraSources(manual, evSessions, fines, warranties, trips)
  }

  private val rawSourcesFlow = combine(coreSourcesFlow, extraSourcesFlow) { core, extra ->
    val feed = ExpenseAggregator.buildUnifiedFeed(
      vehicles = core.vehicles,
      fuelLogs = core.fuel,
      maintenanceRecords = core.maint,
      repairRecords = core.repairs,
      tireRecords = core.tires,
      manualExpenses = extra.manual,
      evChargingSessions = extra.evSessions,
      finesAndClaims = extra.fines,
      partWarranties = extra.warranties,
    )
    Triple(core.vehicles, feed, extra.trips)
  }

  val uiState: StateFlow<ExpenseAnalyticsUiState> = combine(
    rawSourcesFlow,
    expenseBudgetRepository.observeAll(),
    vehicleFilterFlow,
    categoryFilterFlow,
    periodFilterFlow,
  ) { (vehicles, allItems, allTrips), savedBudgets, vId, cat, period ->
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val currentYear = Instant.ofEpochMilli(now).atZone(zone).year
    val filtered = allItems.filter { item ->
      val vOk = vId == null || item.vehicleId == vId
      val cOk = cat == null || item.category == cat
      val pOk = when (period) {
        ExpensePeriodFilter.ALL -> true
        ExpensePeriodFilter.LAST_30_DAYS -> item.dateMillis >= now - 30L * 86_400_000L
        ExpensePeriodFilter.THIS_YEAR -> Instant.ofEpochMilli(item.dateMillis).atZone(zone).year == currentYear
      }
      vOk && cOk && pOk
    }

    val filteredTrips = allTrips.filter { t ->
      val vOk = vId == null || t.vehicleId == vId
      val pOk = when (period) {
        ExpensePeriodFilter.ALL -> true
        ExpensePeriodFilter.LAST_30_DAYS -> t.startDateMillis >= now - 30L * 86_400_000L
        ExpensePeriodFilter.THIS_YEAR -> Instant.ofEpochMilli(t.startDateMillis).atZone(zone).year == currentYear
      }
      vOk && pOk
    }
    val businessKm = filteredTrips.filter { it.tripType == TripType.BUSINESS }.sumOf { it.distanceKm }
    val personalKm = filteredTrips.filter { it.tripType == TripType.PERSONAL }.sumOf { it.distanceKm }

    val byCat = filtered.groupBy { it.category }
      .mapValues { (_, list) -> list.sumOf { it.amount } }
      .entries.sortedByDescending { it.value }
      .map { it.key to it.value }

    val byMonth = filtered.groupBy { item ->
      val zdt = Instant.ofEpochMilli(item.dateMillis).atZone(zone)
      YearMonth.of(zdt.year, zdt.monthValue)
    }.entries.sortedBy { it.key }.takeLast(6).map { (ym, list) ->
      "${ym.year}-${ym.monthValue.toString().padStart(2, '0')}" to list.sumOf { it.amount }
    }

    val byVeh = filtered.groupBy { it.vehicleName.ifBlank { "#${it.vehicleId}" } }
      .mapValues { (_, list) -> list.sumOf { it.amount } }
      .entries.sortedByDescending { it.value }
      .map { it.key to it.value }

    val evaluatedBudgets = BudgetEvaluator.evaluateAll(
      budgets = savedBudgets,
      expenses = allItems,
      vehicles = vehicles,
      nowMillis = now,
      zoneId = zone,
    )
    val paceWarnings = evaluatedBudgets
      .filter { ExpenseInsightsCalculator.isBudgetPaceOverrun(it, nowMillis = now, zoneId = zone) }
      .map { it.budget.id }
      .toSet()

    val tripDistSum = filteredTrips.sumOf { it.distanceKm }
    val insights = ExpenseInsightsCalculator.compute(
      items = filtered,
      tripsDistanceKm = tripDistSum,
      zoneId = zone,
    )

    ExpenseAnalyticsUiState(
      isLoading = false,
      vehicles = vehicles,
      selectedVehicleId = vId,
      selectedCategory = cat,
      selectedPeriod = period,
      items = filtered,
      totalAmount = filtered.sumOf { it.amount },
      insights = insights,
      paceWarningBudgetIds = paceWarnings,
      byCategory = byCat,
      byMonth = byMonth,
      byVehicle = byVeh,
      budgets = evaluatedBudgets,
      trips = filteredTrips,
      businessTripKm = businessKm,
      personalTripKm = personalKm,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = ExpenseAnalyticsUiState(isLoading = true),
  )

  private data class CoreSources(
    val vehicles: List<Vehicle>,
    val fuel: List<com.nibrascode.araba.core.model.FuelLog>,
    val maint: List<com.nibrascode.araba.core.model.MaintenanceRecord>,
    val repairs: List<RepairRecord>,
    val tires: List<TireRecord>,
  )

  private data class ExtraSources(
    val manual: List<ExpenseRecord>,
    val evSessions: List<EvChargingSession>,
    val fines: List<TrafficFineAndClaim>,
    val warranties: List<PartWarranty>,
    val trips: List<TripLog>,
  )

  fun selectVehicle(id: Long?) { vehicleFilterFlow.value = id }
  fun selectCategory(cat: ExpenseCategory?) { categoryFilterFlow.value = cat }
  fun selectPeriod(period: ExpensePeriodFilter) { periodFilterFlow.value = period }

  fun addManualExpense(
    vehicleId: Long,
    category: ExpenseCategory,
    title: String,
    amount: Double,
    vendor: String,
    notes: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      expenseRepository.saveExpense(
        ExpenseRecord(
          vehicleId = vehicleId,
          category = category,
          title = title,
          amount = amount,
          currency = currency,
          dateMillis = System.currentTimeMillis(),
          vendor = vendor,
          notes = notes,
        ),
      )
    }
  }

  fun deleteManualExpense(id: Long) {
    viewModelScope.launch { expenseRepository.deleteExpense(id) }
  }

  fun saveBudget(
    existingId: Long = 0L,
    vehicleId: Long?,
    category: ExpenseCategory?,
    period: BudgetPeriod,
    limitAmount: Double,
    alertAt80: Boolean,
    alertAt100: Boolean,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      expenseBudgetRepository.saveBudget(
        ExpenseBudget(
          id = existingId,
          vehicleId = vehicleId,
          category = category,
          period = period,
          limitAmount = limitAmount,
          currency = currency,
          alertAt80Percent = alertAt80,
          alertAt100Percent = alertAt100,
          updatedAt = System.currentTimeMillis(),
        ),
      )
    }
  }

  fun deleteBudget(id: Long) {
    viewModelScope.launch { expenseBudgetRepository.deleteBudget(id) }
  }
}
