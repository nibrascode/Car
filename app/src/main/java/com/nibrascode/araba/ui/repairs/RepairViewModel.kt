package com.nibrascode.araba.ui.repairs

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.RepairRepository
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface TimelineEvent {
  val dateMillis: Long
  val odometerKm: Int

  data class MaintenanceEvent(val record: MaintenanceRecord) : TimelineEvent {
    override val dateMillis: Long get() = record.serviceDateMillis
    override val odometerKm: Int get() = record.odometerKm
  }

  data class RepairEvent(val record: RepairRecord) : TimelineEvent {
    override val dateMillis: Long get() = record.dateMillis
    override val odometerKm: Int get() = record.odometerKm
  }

  data class FuelEvent(val log: FuelLog) : TimelineEvent {
    override val dateMillis: Long get() = log.dateMillis
    override val odometerKm: Int get() = log.odometerKm
  }

  data class TireEvent(val record: TireRecord) : TimelineEvent {
    override val dateMillis: Long get() = record.dateMillis
    override val odometerKm: Int get() = record.odometerKm
  }
}

data class RepairUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val repairs: List<RepairRecord> = emptyList(),
  val recurringCategories: Set<MaintenanceGroup> = emptySet(),
  val timeline: List<TimelineEvent> = emptyList(),
  val pendingAttachmentPath: String? = null,
  val totalLaborCost: Double = 0.0,
  val totalPartsCost: Double = 0.0,
  val aiAuditText: String = "",
  val isGeneratingAiAudit: Boolean = false,
  val aiAuditError: String? = null,
) {
  val totalRepairCost: Double get() = totalLaborCost + totalPartsCost
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RepairViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val repairRepository: RepairRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val fuelRepository: FuelRepository,
  private val tireRepository: TireRepository,
  private val privateImageStorage: PrivateImageStorage,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val pendingAttachmentFlow = MutableStateFlow<String?>(null)
  private val aiAuditTextFlow = MutableStateFlow("")
  private val isGeneratingFlow = MutableStateFlow(false)
  private val aiAuditErrorFlow = MutableStateFlow<String?>(null)
  private val languageFlow = MutableStateFlow(AppLanguage.ENGLISH)
  private var aiJob: Job? = null

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    languageFlow.value = prefs.language
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val aiMetaFlow = combine(aiAuditTextFlow, isGeneratingFlow, aiAuditErrorFlow) { t, b, e ->
    Triple(t, b, e)
  }

  val uiState: StateFlow<RepairUiState> = activeVehicleFlow.flatMapLatest { vehicle ->
    if (vehicle == null) {
      flowOf(RepairUiState(isLoading = false, activeVehicle = null))
    } else {
      combine(
        repairRepository.observeForVehicle(vehicle.id),
        maintenanceRepository.observeRecords(vehicle.id),
        fuelRepository.observeForVehicle(vehicle.id),
        tireRepository.observeForVehicle(vehicle.id),
        pendingAttachmentFlow,
        aiMetaFlow,
      ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val repairs = arr[0] as List<RepairRecord>
        @Suppress("UNCHECKED_CAST")
        val maint = arr[1] as List<MaintenanceRecord>
        @Suppress("UNCHECKED_CAST")
        val fuel = arr[2] as List<FuelLog>
        @Suppress("UNCHECKED_CAST")
        val tires = arr[3] as List<TireRecord>
        val attachment = arr[4] as String?
        @Suppress("UNCHECKED_CAST")
        val aiMeta = arr[5] as Triple<String, Boolean, String?>
        val recurring = repairs.groupingBy { it.systemCategory }.eachCount()
          .filterValues { it >= 2 }.keys
        val timeline = (
          repairs.map { TimelineEvent.RepairEvent(it) } +
            maint.map { TimelineEvent.MaintenanceEvent(it) } +
            fuel.map { TimelineEvent.FuelEvent(it) } +
            tires.map { TimelineEvent.TireEvent(it) }
          ).sortedByDescending { it.dateMillis }
        RepairUiState(
          isLoading = false,
          activeVehicle = vehicle,
          repairs = repairs,
          recurringCategories = recurring,
          timeline = timeline,
          pendingAttachmentPath = attachment,
          totalLaborCost = repairs.sumOf { it.laborCost },
          totalPartsCost = repairs.sumOf { it.partsCost },
          aiAuditText = aiMeta.first,
          isGeneratingAiAudit = aiMeta.second,
          aiAuditError = aiMeta.third,
        )
      }
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = RepairUiState(isLoading = true),
  )

  fun requestAiRepairAudit() {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    if (state.repairs.isEmpty()) return
    aiJob?.cancel()
    aiAuditTextFlow.value = ""
    aiAuditErrorFlow.value = null
    isGeneratingFlow.value = true

    val lang = languageFlow.value
    aiJob = viewModelScope.launch {
      try {
        aiRepository.streamRepairPatternAudit(
          language = lang,
          vehicle = vehicle,
          repairs = state.repairs,
        ).collect { text ->
          aiAuditTextFlow.value = text
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        aiAuditErrorFlow.value = e.localizedMessage ?: "AI repair audit failed"
      } finally {
        isGeneratingFlow.value = false
      }
    }
  }

  fun onPickAttachment(uri: Uri?) {
    if (uri == null) return
    viewModelScope.launch {
      pendingAttachmentFlow.value = privateImageStorage.copyFromUri(uri)
    }
  }

  fun clearPendingAttachment() {
    pendingAttachmentFlow.value = null
  }

  fun saveRepair(
    vehicleId: Long,
    systemCategory: MaintenanceGroup,
    problemDescription: String,
    symptoms: String,
    suspectedCause: String,
    confirmedDiagnosis: String,
    repairPerformed: String,
    replacedParts: String,
    laborCost: Double,
    partsCost: Double,
    workshop: String,
    warrantyNotes: String,
    odometerKm: Int,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      repairRepository.saveRepair(
        RepairRecord(
          vehicleId = vehicleId,
          dateMillis = System.currentTimeMillis(),
          odometerKm = odometerKm,
          systemCategory = systemCategory,
          problemDescription = problemDescription,
          symptoms = symptoms,
          suspectedCause = suspectedCause,
          confirmedDiagnosis = confirmedDiagnosis,
          repairPerformed = repairPerformed,
          replacedParts = replacedParts,
          laborCost = laborCost,
          partsCost = partsCost,
          currency = currency,
          workshop = workshop,
          warrantyNotes = warrantyNotes,
          attachmentPath = pendingAttachmentFlow.value,
        ),
      )
      val vehicle = vehicleRepository.getVehicle(vehicleId)
      if (vehicle != null && odometerKm > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(vehicleId, odometerKm)
      }
      pendingAttachmentFlow.value = null
    }
  }

  fun deleteRepair(record: RepairRecord) {
    viewModelScope.launch {
      repairRepository.deleteRepair(record)
    }
  }
}
