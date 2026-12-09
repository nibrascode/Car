package com.nibrascode.araba.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.GlobalSearchResultItem
import com.nibrascode.araba.core.model.InspectionReport
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.SearchResultCategory
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.WorkshopContact
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.ExpenseRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.InspectionRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.PartWarrantyRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.TrafficFineRepository
import com.nibrascode.araba.data.repository.TripRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import com.nibrascode.araba.data.repository.WorkshopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import javax.inject.Inject

data class GlobalSearchUiState(
  val isLoading: Boolean = true,
  val query: String = "",
  val selectedCategory: SearchResultCategory = SearchResultCategory.ALL,
  val results: List<GlobalSearchResultItem> = emptyList(),
  val totalUnfilteredCount: Int = 0,
)

@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  maintenanceRepository: MaintenanceRepository,
  fuelRepository: FuelRepository,
  repairRepository: RepairRepository,
  tireRepository: TireRepository,
  expenseRepository: ExpenseRepository,
  trafficFineRepository: TrafficFineRepository,
  partWarrantyRepository: PartWarrantyRepository,
  workshopRepository: WorkshopRepository,
  documentRepository: DocumentRepository,
  tripRepository: TripRepository,
  evChargingRepository: EvChargingRepository,
  inspectionRepository: InspectionRepository,
) : ViewModel() {

  private val queryFlow = MutableStateFlow("")
  private val categoryFlow = MutableStateFlow(SearchResultCategory.ALL)

  private data class CoreRecords(
    val vehicles: List<Vehicle>,
    val maint: List<MaintenanceRecord>,
    val fuel: List<FuelLog>,
    val repairs: List<RepairRecord>,
    val tires: List<TireRecord>,
  )

  private data class FinanceServiceRecords(
    val expenses: List<ExpenseRecord>,
    val fines: List<TrafficFineAndClaim>,
    val warranties: List<PartWarranty>,
    val workshops: List<WorkshopContact>,
    val documents: List<VehicleDocument>,
  )

  private data class ActivityRecords(
    val trips: List<TripLog>,
    val evSessions: List<EvChargingSession>,
    val inspections: List<InspectionReport>,
  )

  private val coreFlow = combine(
    vehicleRepository.observeAllVehicles(),
    maintenanceRepository.observeAllRecords(),
    fuelRepository.observeAll(),
    repairRepository.observeAll(),
    tireRepository.observeAll(),
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    CoreRecords(
      vehicles = arr[0] as List<Vehicle>,
      maint = arr[1] as List<MaintenanceRecord>,
      fuel = arr[2] as List<FuelLog>,
      repairs = arr[3] as List<RepairRecord>,
      tires = arr[4] as List<TireRecord>,
    )
  }

  private val financeServiceFlow = combine(
    expenseRepository.observeAll(),
    trafficFineRepository.observeAll(),
    partWarrantyRepository.observeAll(),
    workshopRepository.observeAll(),
    documentRepository.observeAll(),
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    FinanceServiceRecords(
      expenses = arr[0] as List<ExpenseRecord>,
      fines = arr[1] as List<TrafficFineAndClaim>,
      warranties = arr[2] as List<PartWarranty>,
      workshops = arr[3] as List<WorkshopContact>,
      documents = arr[4] as List<VehicleDocument>,
    )
  }

  private val activityFlow = combine(
    tripRepository.observeAll(),
    evChargingRepository.observeAll(),
    inspectionRepository.observeAll(),
  ) { trips, evSessions, inspections ->
    ActivityRecords(trips, evSessions, inspections)
  }

  val uiState: StateFlow<GlobalSearchUiState> = combine(
    coreFlow,
    financeServiceFlow,
    activityFlow,
    preferencesRepository.preferences,
    queryFlow,
    categoryFlow,
  ) { arr ->
    val core = arr[0] as CoreRecords
    val fin = arr[1] as FinanceServiceRecords
    val act = arr[2] as ActivityRecords
    val prefs = arr[3] as UserPreferences
    val query = arr[4] as String
    val selectedCategory = arr[5] as SearchResultCategory

    val strings = stringsForLanguage(prefs.language)
    val vehicleMap = core.vehicles.associateBy { it.id }

    fun vName(vehicleId: Long): String = vehicleMap[vehicleId]?.displayTitle.orEmpty()
    fun fmtCost(amount: Double, currency: com.nibrascode.araba.core.model.CurrencyCode): String? =
      if (amount > 0.0) FormattingUtils.formatCurrency(amount, currency, prefs.language, prefs.numeralStyle) else null

    val allItems = buildList {
      core.maint.forEach { m ->
        val label = if (m.itemType == MaintenanceItemType.CUSTOM && m.customTitle.isNotBlank()) {
          m.customTitle
        } else {
          strings.maintenanceItemLabel(m.itemType)
        }
        val subtitle = listOf(m.workshop, m.partsUsed, m.notes).filter { it.isNotBlank() }.joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "maint_${m.id}",
            category = SearchResultCategory.MAINTENANCE,
            title = label,
            subtitle = subtitle,
            vehicleName = vName(m.vehicleId),
            dateMillis = m.serviceDateMillis,
            amountLabel = fmtCost(m.cost, m.currency),
            routeKey = "maintenance",
          ),
        )
      }

      core.fuel.forEach { f ->
        val title = f.station.ifBlank { strings.quickActionLogFuel }
        val litersStr = "${FormattingUtils.formatDecimal(f.liters, 1, prefs.numeralStyle)} ${strings.unitLiters}"
        val subtitle = listOf(litersStr, f.notes).filter { it.isNotBlank() }.joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "fuel_${f.id}",
            category = SearchResultCategory.FUEL,
            title = title,
            subtitle = subtitle,
            vehicleName = vName(f.vehicleId),
            dateMillis = f.dateMillis,
            amountLabel = fmtCost(f.totalAmount, f.currency),
            routeKey = "fuel",
          ),
        )
      }

      core.repairs.forEach { r ->
        val subtitle = listOf(r.repairPerformed, r.replacedParts, r.confirmedDiagnosis, r.workshop)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "repair_${r.id}",
            category = SearchResultCategory.REPAIR,
            title = r.problemDescription,
            subtitle = subtitle,
            vehicleName = vName(r.vehicleId),
            dateMillis = r.dateMillis,
            amountLabel = fmtCost(r.totalCost, r.currency),
            routeKey = "repairs",
          ),
        )
      }

      core.tires.forEach { t ->
        val title = listOf(t.brand, t.model, t.size).filter { it.isNotBlank() }.joinToString(" ")
          .ifBlank { strings.tireActionLabel(t.actionType) }
        val subtitle = listOf(
          strings.tireActionLabel(t.actionType),
          t.positionLabel,
          t.workshop,
          t.notes,
        ).filter { it.isNotBlank() }.joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "tire_${t.id}",
            category = SearchResultCategory.TIRE,
            title = title,
            subtitle = subtitle,
            vehicleName = vName(t.vehicleId),
            dateMillis = t.dateMillis,
            amountLabel = fmtCost(t.cost, t.currency),
            routeKey = "tires",
          ),
        )
      }

      fin.expenses.forEach { e ->
        val subtitle = listOf(strings.expenseCategoryLabel(e.category), e.vendor, e.notes)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "exp_${e.id}",
            category = SearchResultCategory.EXPENSE,
            title = e.title,
            subtitle = subtitle,
            vehicleName = vName(e.vehicleId),
            dateMillis = e.dateMillis,
            amountLabel = fmtCost(e.amount, e.currency),
            routeKey = "analytics",
          ),
        )
      }

      fin.fines.forEach { fc ->
        val subtitle = listOf(
          strings.violationTypeLabel(fc.recordType),
          strings.violationStatusLabel(fc.status),
          fc.referenceNumber,
          fc.authorityOrInsurer,
          fc.notes,
        ).filter { it.isNotBlank() }.joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "fine_${fc.id}",
            category = SearchResultCategory.FINES,
            title = fc.title,
            subtitle = subtitle,
            vehicleName = vName(fc.vehicleId),
            dateMillis = fc.issueDateMillis,
            amountLabel = fmtCost(fc.amount, fc.currency),
            routeKey = "fines",
          ),
        )
      }

      fin.warranties.forEach { pw ->
        val subtitle = listOf(pw.brand, pw.workshopName, pw.notes)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "war_${pw.id}",
            category = SearchResultCategory.WARRANTY,
            title = pw.partName,
            subtitle = subtitle,
            vehicleName = vName(pw.vehicleId),
            dateMillis = pw.installedAtMillis,
            amountLabel = fmtCost(pw.cost, pw.currency),
            routeKey = "workshops",
          ),
        )
      }

      fin.workshops.forEach { ws ->
        val subtitle = listOf(strings.workshopSpecialtyLabel(ws.specialty), ws.phone, ws.address, ws.notes)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "ws_${ws.id}",
            category = SearchResultCategory.WORKSHOP,
            title = ws.name,
            subtitle = subtitle,
            vehicleName = "",
            dateMillis = ws.updatedAt,
            amountLabel = null,
            routeKey = "workshops",
          ),
        )
      }

      fin.documents.forEach { doc ->
        val subtitle = listOf(
          strings.documentCategoryLabel(doc.category),
          doc.documentNumber,
          doc.issuer,
          doc.notes,
        ).filter { it.isNotBlank() }.joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "doc_${doc.id}",
            category = SearchResultCategory.DOCUMENT,
            title = doc.title,
            subtitle = subtitle,
            vehicleName = vName(doc.vehicleId),
            dateMillis = doc.issueDateMillis ?: doc.updatedAt,
            amountLabel = null,
            routeKey = "documents",
          ),
        )
      }

      act.trips.forEach { t ->
        val distStr = FormattingUtils.formatDistance(
          t.distanceKm,
          prefs.distanceUnit,
          strings.unitKm,
          strings.unitMi,
          prefs.numeralStyle,
        )
        val subtitle = listOf(strings.tripTypeLabel(t.tripType), distStr, t.notes)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "trip_${t.id}",
            category = SearchResultCategory.TRIP,
            title = t.title,
            subtitle = subtitle,
            vehicleName = vName(t.vehicleId),
            dateMillis = t.startDateMillis,
            amountLabel = fmtCost(t.extraCosts, t.currency),
            routeKey = "trips",
          ),
        )
      }

      act.evSessions.forEach { ev ->
        val kwhStr = "${FormattingUtils.formatDecimal(ev.energyKwh, 1, prefs.numeralStyle)} kWh"
        val title = ev.stationName.ifBlank { strings.evTitle }
        val subtitle = listOf(strings.chargerTypeLabel(ev.chargerType), kwhStr, ev.notes)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "ev_${ev.id}",
            category = SearchResultCategory.EV,
            title = title,
            subtitle = subtitle,
            vehicleName = vName(ev.vehicleId),
            dateMillis = ev.dateMillis,
            amountLabel = fmtCost(ev.totalCost, ev.currency),
            routeKey = "ev",
          ),
        )
      }

      act.inspections.forEach { ir ->
        val scoreStr = "${strings.inspectionScoreLabel}: ${FormattingUtils.formatInt(ir.scorePercent, prefs.numeralStyle)}%"
        val subtitle = listOf(scoreStr, ir.inspectorOrSeller, ir.notes)
          .filter { it.isNotBlank() }
          .joinToString(" • ")
        add(
          GlobalSearchResultItem(
            uniqueId = "insp_${ir.id}",
            category = SearchResultCategory.INSPECTION,
            title = ir.title,
            subtitle = subtitle,
            vehicleName = vName(ir.vehicleId),
            dateMillis = ir.inspectedAtMillis,
            amountLabel = null,
            routeKey = "inspection",
          ),
        )
      }
    }

    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val sorted = allItems.sortedByDescending { it.dateMillis ?: 0L }
    val filtered = sorted.filter { item ->
      val catOk = selectedCategory == SearchResultCategory.ALL || item.category == selectedCategory
      val qOk = normalizedQuery.isEmpty() ||
        item.title.lowercase(Locale.ROOT).contains(normalizedQuery) ||
        item.subtitle.lowercase(Locale.ROOT).contains(normalizedQuery) ||
        item.vehicleName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
        (item.amountLabel?.lowercase(Locale.ROOT)?.contains(normalizedQuery) == true)
      catOk && qOk
    }

    GlobalSearchUiState(
      isLoading = false,
      query = query,
      selectedCategory = selectedCategory,
      results = filtered,
      totalUnfilteredCount = allItems.size,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = GlobalSearchUiState(isLoading = true),
  )

  fun updateQuery(newQuery: String) {
    queryFlow.value = newQuery
  }

  fun selectCategory(category: SearchResultCategory) {
    categoryFlow.value = category
  }
}
