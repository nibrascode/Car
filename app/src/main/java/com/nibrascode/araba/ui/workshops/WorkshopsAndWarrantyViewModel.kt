package com.nibrascode.araba.ui.workshops

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.PartWarrantyEvaluation
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.WorkshopContact
import com.nibrascode.araba.core.model.WorkshopSpecialty
import com.nibrascode.araba.data.calculator.WorkshopWarrantyCalculator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.PartWarrantyRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import com.nibrascode.araba.data.repository.WorkshopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class WorkshopSpendStats(
  val visitCount: Int = 0,
  val totalSpend: Double = 0.0,
)

data class WorkshopItemUi(
  val workshop: WorkshopContact,
  val stats: WorkshopSpendStats,
)

data class QuoteAuditInteractiveState(
  val selectedQuoteImageUri: Uri? = null,
  val quoteAuditText: String = "",
  val isAuditingQuote: Boolean = false,
  val quoteAuditError: String? = null,
)

data class WorkshopsAndWarrantyUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val workshops: List<WorkshopItemUi> = emptyList(),
  val warrantyEvaluations: List<PartWarrantyEvaluation> = emptyList(),
  val selectedQuoteImageUri: Uri? = null,
  val quoteAuditText: String = "",
  val isAuditingQuote: Boolean = false,
  val quoteAuditError: String? = null,
)

private data class ServiceLogsAggregateInput(
  val maintenance: List<com.nibrascode.araba.core.model.MaintenanceRecord>,
  val repairs: List<RepairRecord>,
  val tires: List<com.nibrascode.araba.core.model.TireRecord>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WorkshopsAndWarrantyViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val workshopRepository: WorkshopRepository,
  private val partWarrantyRepository: PartWarrantyRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val tireRepository: TireRepository,
  private val aiAutomotiveRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val quoteAuditStateFlow = MutableStateFlow(QuoteAuditInteractiveState())
  private val latestRepairsFlow = MutableStateFlow<List<RepairRecord>>(emptyList())
  private var auditJob: Job? = null

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val warrantiesFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else partWarrantyRepository.observeForVehicle(v.id)
  }

  private val serviceLogsFlow = combine(
    maintenanceRepository.observeAllRecords(),
    repairRepository.observeAll(),
    tireRepository.observeAll(),
  ) { maint, repairs, tires ->
    ServiceLogsAggregateInput(maint, repairs, tires)
  }

  val uiState: StateFlow<WorkshopsAndWarrantyUiState> = combine(
    activeVehicleFlow,
    workshopRepository.observeAll(),
    warrantiesFlow,
    serviceLogsFlow,
    quoteAuditStateFlow,
  ) { vehicle, workshops, warranties, serviceLogs, auditState ->
    val spendByKey = mutableMapOf<String, Pair<Int, Double>>()
    fun accumulate(rawName: String, cost: Double) {
      val key = rawName.trim().lowercase()
      if (key.isEmpty()) return
      val prev = spendByKey[key] ?: (0 to 0.0)
      spendByKey[key] = (prev.first + 1) to (prev.second + cost.coerceAtLeast(0.0))
    }

    serviceLogs.maintenance.forEach { accumulate(it.workshop, it.cost) }
    serviceLogs.repairs.forEach { accumulate(it.workshop, it.totalCost) }
    serviceLogs.tires.forEach { accumulate(it.workshop, it.cost) }

    val vehicleRepairs = if (vehicle == null) emptyList() else serviceLogs.repairs.filter { it.vehicleId == vehicle.id }
    latestRepairsFlow.value = vehicleRepairs

    val workshopItems = workshops.map { w ->
      val key = w.name.trim().lowercase()
      val pair = spendByKey[key] ?: (0 to 0.0)
      WorkshopItemUi(
        workshop = w,
        stats = WorkshopSpendStats(visitCount = pair.first, totalSpend = pair.second),
      )
    }

    val now = System.currentTimeMillis()
    val evaluations = warranties.map { warranty ->
      WorkshopWarrantyCalculator.evaluate(
        warranty = warranty,
        currentVehicleOdometerKm = vehicle?.currentOdometerKm,
        nowMillis = now,
      )
    }

    WorkshopsAndWarrantyUiState(
      isLoading = false,
      activeVehicle = vehicle,
      workshops = workshopItems,
      warrantyEvaluations = evaluations,
      selectedQuoteImageUri = auditState.selectedQuoteImageUri,
      quoteAuditText = auditState.quoteAuditText,
      isAuditingQuote = auditState.isAuditingQuote,
      quoteAuditError = auditState.quoteAuditError,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = WorkshopsAndWarrantyUiState(),
  )

  fun setQuotePhoto(uri: Uri?) {
    quoteAuditStateFlow.update { it.copy(selectedQuoteImageUri = uri, quoteAuditError = null) }
  }

  fun clearQuotePhoto() {
    quoteAuditStateFlow.update { it.copy(selectedQuoteImageUri = null) }
  }

  fun auditWorkshopQuote(quoteText: String, language: AppLanguage) {
    val cleanQuote = quoteText.trim()
    val photoUri = quoteAuditStateFlow.value.selectedQuoteImageUri
    if (cleanQuote.isEmpty() && photoUri == null) return

    auditJob?.cancel()
    quoteAuditStateFlow.update {
      it.copy(
        quoteAuditText = "",
        isAuditingQuote = true,
        quoteAuditError = null,
      )
    }

    auditJob = viewModelScope.launch {
      try {
        val bitmap = photoUri?.let { decodeBitmap(it) }
        aiAutomotiveRepository.streamWorkshopQuoteAudit(
          language = language,
          vehicle = uiState.value.activeVehicle,
          quoteText = cleanQuote,
          repairs = latestRepairsFlow.value,
          attachedBitmap = bitmap,
        ).collect { chunk ->
          quoteAuditStateFlow.update { it.copy(quoteAuditText = chunk) }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        quoteAuditStateFlow.update {
          it.copy(quoteAuditError = e.localizedMessage ?: e.javaClass.simpleName)
        }
      } finally {
        quoteAuditStateFlow.update { it.copy(isAuditingQuote = false) }
      }
    }
  }

  private suspend fun decodeBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          val maxDim = 1280
          val w = info.size.width
          val h = info.size.height
          if (w > maxDim || h > maxDim) {
            val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
            decoder.setTargetSize(
              (w * scale).toInt().coerceAtLeast(1),
              (h * scale).toInt().coerceAtLeast(1),
            )
          }
          decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
      } else {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
      }
    }.getOrNull()
  }

  fun saveWorkshop(
    id: Long = 0L,
    name: String,
    specialty: WorkshopSpecialty,
    phone: String,
    address: String,
    rating: Int,
    isFavorite: Boolean,
    notes: String,
  ) {
    if (name.isBlank()) return
    viewModelScope.launch {
      workshopRepository.saveWorkshop(
        WorkshopContact(
          id = id,
          name = name.trim(),
          specialty = specialty,
          phone = phone.trim(),
          address = address.trim(),
          rating = rating.coerceIn(1, 5),
          isFavorite = isFavorite,
          notes = notes.trim(),
        ),
      )
    }
  }

  fun toggleFavorite(workshop: WorkshopContact) {
    viewModelScope.launch {
      workshopRepository.saveWorkshop(workshop.copy(isFavorite = !workshop.isFavorite))
    }
  }

  fun deleteWorkshop(id: Long) {
    viewModelScope.launch { workshopRepository.deleteWorkshop(id) }
  }

  fun savePartWarranty(
    vehicleId: Long,
    partName: String,
    brand: String,
    workshopName: String,
    installedOdometerKm: Int,
    warrantyMonths: Int?,
    warrantyKm: Int?,
    cost: Double,
    notes: String,
  ) {
    if (partName.isBlank()) return
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val now = System.currentTimeMillis()
      val expiresAt = warrantyMonths?.takeIf { it > 0 }?.let { months ->
        now + TimeUnit.DAYS.toMillis(months.toLong() * 30L)
      }
      val expiresOdo = warrantyKm?.takeIf { it > 0 }?.let { km ->
        installedOdometerKm + km
      }
      partWarrantyRepository.saveWarranty(
        PartWarranty(
          vehicleId = vehicleId,
          partName = partName.trim(),
          brand = brand.trim(),
          workshopName = workshopName.trim(),
          installedAtMillis = now,
          installedOdometerKm = installedOdometerKm.coerceAtLeast(0),
          warrantyMonths = warrantyMonths?.takeIf { it > 0 },
          warrantyKm = warrantyKm?.takeIf { it > 0 },
          expiresAtMillis = expiresAt,
          expiresOdometerKm = expiresOdo,
          cost = cost.coerceAtLeast(0.0),
          currency = currency,
          notes = notes.trim(),
        ),
      )
    }
  }

  fun deleteWarranty(id: Long) {
    viewModelScope.launch { partWarrantyRepository.deleteWarranty(id) }
  }
}
