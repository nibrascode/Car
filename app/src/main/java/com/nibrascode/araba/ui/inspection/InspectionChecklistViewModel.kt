package com.nibrascode.araba.ui.inspection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.InspectionReport
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleModelAdvisory
import com.nibrascode.araba.data.calculator.InspectionChecklistCatalog
import com.nibrascode.araba.data.calculator.InspectionEvaluationSummary
import com.nibrascode.araba.data.calculator.ModelAdvisoryEngine
import com.nibrascode.araba.data.calculator.ModelSpecificInspectionItem
import com.nibrascode.araba.data.catalog.VehicleCatalog
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.InspectionRepository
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

enum class InspectionTargetMode {
  GARAGE,
  CANDIDATE,
}

data class CandidateVehicleSelection(
  val manufacturer: String = "Toyota",
  val model: String = VehicleCatalog.modelsForMake("Toyota").firstOrNull() ?: "Camry",
  val modelYear: Int = 2020,
  val fuelType: FuelType = FuelType.PETROL,
  val transmission: TransmissionType = TransmissionType.AUTOMATIC,
  val odometerKm: Int = 110_000,
) {
  fun toVirtualVehicle(hostVehicleId: Long): Vehicle = Vehicle(
    id = hostVehicleId,
    manufacturer = manufacturer,
    model = model,
    modelYear = modelYear,
    fuelType = fuelType,
    transmission = transmission,
    currentOdometerKm = odometerKm,
    registrationPlate = "PRE-BUY",
  )
}

data class InspectionChecklistUiState(
  val isLoading: Boolean = true,
  val vehicles: List<Vehicle> = emptyList(),
  val selectedVehicle: Vehicle? = null,
  val targetMode: InspectionTargetMode = InspectionTargetMode.GARAGE,
  val candidateConfig: CandidateVehicleSelection = CandidateVehicleSelection(),
  val effectiveVehicle: Vehicle? = null,
  val modelSpecificItems: List<ModelSpecificInspectionItem> = emptyList(),
  val modelAdvisory: VehicleModelAdvisory? = null,
  val reports: List<InspectionReport> = emptyList(),
  val draftStatuses: Map<String, InspectionStatus> = InspectionChecklistCatalog.defaultStatuses(),
  val liveScorePercent: Int = 100,
  val evaluation: InspectionEvaluationSummary = InspectionEvaluationSummary(),
  val aiVerdictText: String = "",
  val isGeneratingAiVerdict: Boolean = false,
  val aiVerdictError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InspectionChecklistViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val inspectionRepository: InspectionRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  private val draftStatusesFlow = MutableStateFlow(InspectionChecklistCatalog.defaultStatuses())
  private val targetModeFlow = MutableStateFlow(InspectionTargetMode.GARAGE)
  private val candidateConfigFlow = MutableStateFlow(CandidateVehicleSelection())
  private val aiVerdictTextFlow = MutableStateFlow("")
  private val isGeneratingVerdictFlow = MutableStateFlow(false)
  private val aiVerdictErrorFlow = MutableStateFlow<String?>(null)
  private var aiVerdictJob: Job? = null

  private val vehicleSelectionFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    val selected = active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
    Triple(active, selected, prefs.language)
  }

  private val aiStateFlow = combine(aiVerdictTextFlow, isGeneratingVerdictFlow, aiVerdictErrorFlow) { text, busy, err ->
    Triple(text, busy, err)
  }

  val uiState: StateFlow<InspectionChecklistUiState> = vehicleSelectionFlow
    .flatMapLatest { (vehicles, selected, lang) ->
      val reportsFlow = if (selected != null) {
        inspectionRepository.observeForVehicle(selected.id)
      } else {
        flowOf(emptyList())
      }
      combine(
        reportsFlow,
        draftStatusesFlow,
        targetModeFlow,
        candidateConfigFlow,
        aiStateFlow,
      ) { reports, draft, mode, candidate, aiState ->
        val effectiveMode = if (selected == null) InspectionTargetMode.CANDIDATE else mode
        val effectiveVehicle = when (effectiveMode) {
          InspectionTargetMode.GARAGE -> selected ?: candidate.toVirtualVehicle(0L)
          InspectionTargetMode.CANDIDATE -> candidate.toVirtualVehicle(selected?.id ?: 0L)
        }
        val specificItems = InspectionChecklistCatalog.buildModelSpecificItems(
          vehicle = effectiveVehicle,
          language = lang,
        )
        val advisory = ModelAdvisoryEngine.analyze(
          vehicle = effectiveVehicle,
          language = lang,
        )
        val extraKeys = specificItems.map { it.key }
        val normalizedDraft = buildMap {
          putAll(InspectionChecklistCatalog.defaultStatuses(extraKeys))
          draft.forEach { (k, v) -> put(k, v) }
        }
        val eval = InspectionChecklistCatalog.evaluateInspection(
          statuses = normalizedDraft,
          extraKeys = extraKeys,
        )
        InspectionChecklistUiState(
          isLoading = false,
          vehicles = vehicles,
          selectedVehicle = selected,
          targetMode = effectiveMode,
          candidateConfig = candidate,
          effectiveVehicle = effectiveVehicle,
          modelSpecificItems = specificItems,
          modelAdvisory = advisory,
          reports = reports,
          draftStatuses = normalizedDraft,
          liveScorePercent = eval.weightedScorePercent,
          evaluation = eval,
          aiVerdictText = aiState.first,
          isGeneratingAiVerdict = aiState.second,
          aiVerdictError = aiState.third,
        )
      }
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = InspectionChecklistUiState(isLoading = true),
    )

  fun selectVehicle(vehicleId: Long) {
    targetModeFlow.value = InspectionTargetMode.GARAGE
    clearAiVerdict()
    viewModelScope.launch {
      preferencesRepository.setSelectedVehicleId(vehicleId)
    }
  }

  fun setTargetMode(mode: InspectionTargetMode) {
    targetModeFlow.value = mode
    clearModelSpecificStatuses()
    clearAiVerdict()
  }

  fun setCandidateManufacturer(make: String) {
    val models = VehicleCatalog.modelsForMake(make)
    val nextModel = models.firstOrNull() ?: ""
    val years = VehicleCatalog.yearsFor(make, nextModel)
    val currYear = candidateConfigFlow.value.modelYear
    val nextYear = if (currYear in years) currYear else years.firstOrNull() ?: 2020
    val typicalFuel = VehicleCatalog.typicalFuelFor(make, nextModel)
    val typicalTrans = VehicleCatalog.findModelSpec(make, nextModel)?.typicalTransmission
      ?: candidateConfigFlow.value.transmission
    candidateConfigFlow.value = candidateConfigFlow.value.copy(
      manufacturer = make,
      model = nextModel,
      modelYear = nextYear,
      fuelType = typicalFuel,
      transmission = typicalTrans,
    )
    clearModelSpecificStatuses()
    clearAiVerdict()
  }

  fun setCandidateModel(model: String) {
    val make = candidateConfigFlow.value.manufacturer
    val years = VehicleCatalog.yearsFor(make, model)
    val currYear = candidateConfigFlow.value.modelYear
    val nextYear = if (currYear in years) currYear else years.firstOrNull() ?: 2020
    val typicalFuel = VehicleCatalog.typicalFuelFor(make, model)
    val typicalTrans = VehicleCatalog.findModelSpec(make, model)?.typicalTransmission
      ?: candidateConfigFlow.value.transmission
    candidateConfigFlow.value = candidateConfigFlow.value.copy(
      model = model,
      modelYear = nextYear,
      fuelType = typicalFuel,
      transmission = typicalTrans,
    )
    clearModelSpecificStatuses()
    clearAiVerdict()
  }

  fun setCandidateYear(year: Int) {
    candidateConfigFlow.value = candidateConfigFlow.value.copy(modelYear = year)
    clearModelSpecificStatuses()
    clearAiVerdict()
  }

  fun setCandidateFuel(fuel: FuelType) {
    candidateConfigFlow.value = candidateConfigFlow.value.copy(fuelType = fuel)
    clearModelSpecificStatuses()
    clearAiVerdict()
  }

  fun setCandidateTransmission(transmission: TransmissionType) {
    candidateConfigFlow.value = candidateConfigFlow.value.copy(transmission = transmission)
    clearModelSpecificStatuses()
    clearAiVerdict()
  }

  fun setCandidateOdometerKm(odoKm: Int) {
    candidateConfigFlow.value = candidateConfigFlow.value.copy(odometerKm = odoKm.coerceAtLeast(0))
  }

  private fun clearModelSpecificStatuses() {
    draftStatusesFlow.value = draftStatusesFlow.value.filterKeys {
      !it.startsWith(InspectionChecklistCatalog.MODEL_SPEC_PREFIX)
    }
  }

  private fun clearAiVerdict() {
    aiVerdictJob?.cancel()
    aiVerdictTextFlow.value = ""
    isGeneratingVerdictFlow.value = false
    aiVerdictErrorFlow.value = null
  }

  fun setItemStatus(itemKey: String, status: InspectionStatus) {
    val updated = draftStatusesFlow.value.toMutableMap()
    updated[itemKey] = status
    draftStatusesFlow.value = updated
  }

  fun resetDraft() {
    draftStatusesFlow.value = InspectionChecklistCatalog.defaultStatuses()
    clearAiVerdict()
  }

  fun requestAiBuyVerdict() {
    val state = uiState.value
    aiVerdictJob?.cancel()
    aiVerdictJob = viewModelScope.launch {
      val language: AppLanguage = preferencesRepository.preferences.first().language
      val strings = stringsForLanguage(language)
      val eval = state.evaluation
      val evalSummary = """
        Weighted Score: ${eval.weightedScorePercent}% (Raw: ${eval.rawScorePercent}%)
        Critical Red Flags (FAIL): ${eval.criticalFailCount}
        Major Failures: ${eval.majorFailCount}
        Critical Warnings (ATTENTION): ${eval.criticalAttentionCount}
        Deal-Breaker Alert: ${eval.isDealBreaker}
        Suggested Negotiation Buffer: ${eval.suggestedDiscountPercent}%
      """.trimIndent()

      val specificLabels = state.modelSpecificItems.associate { it.key to it.label }
      val flagged = state.draftStatuses.entries
        .filter { it.value != InspectionStatus.PASS }
        .joinToString("\n") { (key, status) ->
          val weight = InspectionChecklistCatalog.weightForKey(key).name
          val label = specificLabels[key] ?: strings.inspectionItemLabel(key)
          "- [${status.name} | $weight] $label"
        }

      isGeneratingVerdictFlow.value = true
      aiVerdictErrorFlow.value = null
      aiVerdictTextFlow.value = ""
      try {
        aiRepository.streamInspectionNegotiationAdvice(
          language = language,
          vehicle = state.effectiveVehicle,
          evaluationSummaryText = evalSummary,
          flaggedItemsText = flagged,
        ).collect { chunk ->
          aiVerdictTextFlow.value = chunk
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        aiVerdictErrorFlow.value = e.localizedMessage ?: e.javaClass.simpleName
      } finally {
        isGeneratingVerdictFlow.value = false
      }
    }
  }

  fun saveInspectionReport(
    vehicleId: Long,
    title: String,
    party: String,
    odometerKm: Int,
    notes: String,
    onSaved: () -> Unit = {},
  ) {
    val state = uiState.value
    val extraKeys = state.modelSpecificItems.map { it.key }
    val currentStatuses = state.draftStatuses
    val eval = InspectionChecklistCatalog.evaluateInspection(currentStatuses, extraKeys)

    val modelTargetHeader = state.effectiveVehicle?.let { v ->
      "${v.modelYear} ${v.displayTitle} (${v.fuelType.key}, ${v.transmission.key})"
    }.orEmpty()
    val modelSpecificSummary = state.modelSpecificItems.joinToString("\n") { item ->
      val st = currentStatuses[item.key] ?: InspectionStatus.PASS
      "- [${st.name}] ${item.label}"
    }
    val combinedNotes = listOfNotNull(
      notes.trim().takeIf { it.isNotBlank() },
      modelTargetHeader.takeIf { it.isNotBlank() },
      modelSpecificSummary.takeIf { it.isNotBlank() },
      state.aiVerdictText.takeIf { it.isNotBlank() },
    ).joinToString("\n\n")

    viewModelScope.launch {
      inspectionRepository.saveReport(
        InspectionReport(
          vehicleId = vehicleId,
          title = title.trim(),
          inspectorOrSeller = party.trim(),
          inspectedAtMillis = System.currentTimeMillis(),
          odometerKm = odometerKm.coerceAtLeast(0),
          itemStatuses = currentStatuses,
          scorePercent = eval.weightedScorePercent,
          notes = combinedNotes.trim(),
        ),
      )
      draftStatusesFlow.value = InspectionChecklistCatalog.defaultStatuses()
      clearAiVerdict()
      onSaved()
    }
  }

  fun deleteReport(id: Long) {
    viewModelScope.launch {
      inspectionRepository.deleteReport(id)
    }
  }
}
