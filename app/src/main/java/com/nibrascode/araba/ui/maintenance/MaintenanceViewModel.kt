package com.nibrascode.araba.ui.maintenance

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.calculator.VehicleOilScheduleSummary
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MaintenanceUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val selectedGroup: MaintenanceGroup? = null,
  val schedules: List<MaintenanceSchedule> = emptyList(),
  val records: List<MaintenanceRecord> = emptyList(),
  val pendingAttachmentPath: String? = null,
  val oilSpecSummary: VehicleOilScheduleSummary? = null,
  val aiPlanText: String = "",
  val isGeneratingAiPlan: Boolean = false,
  val aiPlanError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MaintenanceViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val privateImageStorage: PrivateImageStorage,
  private val tireRepository: TireRepository,
  private val documentRepository: DocumentRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val selectedGroupFlow = MutableStateFlow<MaintenanceGroup?>(null)
  private val pendingAttachmentFlow = MutableStateFlow<String?>(null)
  private val aiPlanTextFlow = MutableStateFlow("")
  private val isGeneratingFlow = MutableStateFlow(false)
  private val aiErrorFlow = MutableStateFlow<String?>(null)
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

  private val schedulesFlow = activeVehicleFlow.flatMapLatest { (v, _) ->
    if (v == null) flowOf(emptyList()) else maintenanceRepository.observeSchedules(v.id)
  }

  private val recordsFlow = activeVehicleFlow.flatMapLatest { (v, _) ->
    if (v == null) flowOf(emptyList()) else maintenanceRepository.observeRecords(v.id)
  }

  private val aiMetaFlow = combine(aiPlanTextFlow, isGeneratingFlow, aiErrorFlow) { text, busy, err ->
    Triple(text, busy, err)
  }

  val uiState: StateFlow<MaintenanceUiState> = combine(
    activeVehicleFlow,
    selectedGroupFlow,
    schedulesFlow,
    recordsFlow,
    pendingAttachmentFlow,
    aiMetaFlow,
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    val (vehicle, lang) = arr[0] as Pair<Vehicle?, AppLanguage>
    val group = arr[1] as MaintenanceGroup?
    @Suppress("UNCHECKED_CAST")
    val schedules = arr[2] as List<MaintenanceSchedule>
    @Suppress("UNCHECKED_CAST")
    val records = arr[3] as List<MaintenanceRecord>
    val attachment = arr[4] as String?
    @Suppress("UNCHECKED_CAST")
    val aiMeta = arr[5] as Triple<String, Boolean, String?>
    MaintenanceUiState(
      isLoading = false,
      activeVehicle = vehicle,
      selectedGroup = group,
      schedules = if (group == null) schedules else schedules.filter { it.itemType.group == group },
      records = if (group == null) records else records.filter { it.itemType.group == group },
      pendingAttachmentPath = attachment,
      oilSpecSummary = vehicle?.let { AutoCareOilAndAttentionCatalog.recommendForVehicle(it, lang) },
      aiPlanText = aiMeta.first,
      isGeneratingAiPlan = aiMeta.second,
      aiPlanError = aiMeta.third,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = MaintenanceUiState(isLoading = true),
  )

  fun requestAiServicePlan() {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    aiJob?.cancel()
    aiPlanTextFlow.value = ""
    aiErrorFlow.value = null
    isGeneratingFlow.value = true

    val lang = languageFlow.value
    aiJob = viewModelScope.launch {
      try {
        val allSchedules = maintenanceRepository.observeSchedules(vehicle.id).first()
        val allRecords = maintenanceRepository.observeRecords(vehicle.id).first()
        val allTires = tireRepository.observeForVehicle(vehicle.id).first()
        val allDocs = documentRepository.observeForVehicle(vehicle.id).first()
        val health = VehicleHealthCalculator.evaluate(vehicle, allSchedules, allRecords, allTires, allDocs)
        aiRepository.streamHealthAndServicePlan(
          language = lang,
          vehicle = vehicle,
          healthReport = health,
          schedules = allSchedules,
        ).collect { text ->
          aiPlanTextFlow.value = text
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        aiErrorFlow.value = e.localizedMessage ?: "AI plan error"
      } finally {
        isGeneratingFlow.value = false
      }
    }
  }

  fun selectGroup(group: MaintenanceGroup?) {
    selectedGroupFlow.value = group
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

  fun saveSchedule(
    vehicleId: Long,
    itemType: MaintenanceItemType,
    customTitle: String,
    intervalKm: Int?,
    intervalDays: Int?,
  ) {
    viewModelScope.launch {
      val vehicle = vehicleRepository.getVehicle(vehicleId)
      val baseOdo = vehicle?.currentOdometerKm ?: 0
      val now = System.currentTimeMillis()
      val nextKm = intervalKm?.let { baseOdo + it }
      val nextDate = intervalDays?.let { now + it * 86_400_000L }
      maintenanceRepository.saveSchedule(
        MaintenanceSchedule(
          vehicleId = vehicleId,
          itemType = itemType,
          customTitle = customTitle,
          intervalKm = intervalKm,
          intervalDays = intervalDays,
          nextServiceMileageKm = nextKm,
          nextServiceDateMillis = nextDate,
          intervalSourceNote = "editable_general_guideline",
        ),
      )
    }
  }

  fun logService(
    vehicleId: Long,
    itemType: MaintenanceItemType,
    customTitle: String,
    serviceDateMillis: Long,
    odometerKm: Int,
    intervalKm: Int?,
    intervalDays: Int?,
    cost: Double,
    workshop: String,
    partsUsed: String,
    notes: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val attachment = pendingAttachmentFlow.value
      maintenanceRepository.logServiceAndUpdateSchedule(
        record = MaintenanceRecord(
          vehicleId = vehicleId,
          itemType = itemType,
          customTitle = customTitle,
          serviceDateMillis = serviceDateMillis,
          odometerKm = odometerKm,
          cost = cost,
          currency = currency,
          workshop = workshop,
          partsUsed = partsUsed,
          notes = notes,
          attachmentPath = attachment,
        ),
        intervalKm = intervalKm,
        intervalDays = intervalDays,
      )
      val vehicle = vehicleRepository.getVehicle(vehicleId)
      if (vehicle != null && odometerKm > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(vehicleId, odometerKm)
      }
      pendingAttachmentFlow.value = null
    }
  }

  fun deleteRecord(record: MaintenanceRecord) {
    viewModelScope.launch {
      maintenanceRepository.deleteRecord(record)
    }
  }

  fun deleteSchedule(id: Long) {
    viewModelScope.launch {
      maintenanceRepository.deleteSchedule(id)
    }
  }
}
