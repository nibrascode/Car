package com.nibrascode.araba.ui.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.audio.EngineSoundAnalyzer
import com.nibrascode.araba.core.audio.EngineSoundCondition
import com.nibrascode.araba.core.audio.EngineSoundSample
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.ParkingSpot
import com.nibrascode.araba.core.model.ParsedVoiceCommand
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VoiceQuickLogType
import com.nibrascode.araba.data.calculator.VoiceCommandParser
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.ExpenseRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.ParkingRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DriveVoiceUiState(
  val selectedVehicle: Vehicle? = null,
  val soundSample: EngineSoundSample = EngineSoundSample(),
  val readAloudEnabled: Boolean = true,
  val lastQuery: String = "",
  val aiResponse: String = "",
  val isAnalyzingAi: Boolean = false,
  val aiError: String? = null,
  val responseCompletedTrigger: Long = 0L,
  val detectedVoiceLog: ParsedVoiceCommand? = null,
  val voiceLogSavedTrigger: Long = 0L,
)

@HiltViewModel
class DriveVoiceViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val engineSoundAnalyzer: EngineSoundAnalyzer,
  private val aiRepository: AiAutomotiveRepository,
  private val fuelRepository: FuelRepository,
  private val expenseRepository: ExpenseRepository,
  private val parkingRepository: ParkingRepository,
  private val repairRepository: RepairRepository,
) : ViewModel() {

  private val readAloudFlow = MutableStateFlow(true)
  private val lastQueryFlow = MutableStateFlow("")
  private val aiResponseFlow = MutableStateFlow("")
  private val isAnalyzingFlow = MutableStateFlow(false)
  private val aiErrorFlow = MutableStateFlow<String?>(null)
  private val completedTriggerFlow = MutableStateFlow(0L)
  private val detectedLogFlow = MutableStateFlow<ParsedVoiceCommand?>(null)
  private val logSavedTriggerFlow = MutableStateFlow(0L)
  private val languageFlow = MutableStateFlow(AppLanguage.ENGLISH)

  private var activeAiJob: Job? = null

  private val selectedVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    languageFlow.value = prefs.language
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val aiMetaFlow = combine(
    lastQueryFlow,
    aiResponseFlow,
    isAnalyzingFlow,
    aiErrorFlow,
    completedTriggerFlow,
  ) { query, answer, busy, err, trigger ->
    AiMeta(query, answer, busy, err, trigger)
  }

  private val logMetaFlow = combine(detectedLogFlow, logSavedTriggerFlow) { cmd, ts -> cmd to ts }

  val uiState: StateFlow<DriveVoiceUiState> = combine(
    selectedVehicleFlow,
    engineSoundAnalyzer.sample,
    readAloudFlow,
    aiMetaFlow,
    logMetaFlow,
  ) { vehicle, sound, readAloud, meta, logMeta ->
    DriveVoiceUiState(
      selectedVehicle = vehicle,
      soundSample = sound,
      readAloudEnabled = readAloud,
      lastQuery = meta.query,
      aiResponse = meta.answer,
      isAnalyzingAi = meta.busy,
      aiError = meta.err,
      responseCompletedTrigger = meta.trigger,
      detectedVoiceLog = logMeta.first,
      voiceLogSavedTrigger = logMeta.second,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DriveVoiceUiState())

  fun setSoundCondition(condition: EngineSoundCondition) {
    engineSoundAnalyzer.setCondition(condition)
  }

  fun toggleSoundRecording() {
    if (engineSoundAnalyzer.sample.value.isRecording) {
      engineSoundAnalyzer.stop()
    } else {
      engineSoundAnalyzer.start()
    }
  }

  fun startSoundRecording() {
    engineSoundAnalyzer.start()
  }

  fun stopSoundRecording() {
    engineSoundAnalyzer.stop()
  }

  fun setReadAloud(enabled: Boolean) {
    readAloudFlow.value = enabled
  }

  fun inspectTextForQuickLog(text: String) {
    val parsed = VoiceCommandParser.parse(text)
    val actionable = parsed.actionType != VoiceQuickLogType.UNKNOWN &&
      (parsed.amount != null || parsed.liters != null || parsed.odometerKm != null || parsed.actionType == VoiceQuickLogType.PARKING)
    detectedLogFlow.value = if (actionable) parsed else null
  }

  fun executeDetectedVoiceLog() {
    val parsed = detectedLogFlow.value ?: return
    val vehicle = uiState.value.selectedVehicle ?: return
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      when (parsed.actionType) {
        VoiceQuickLogType.FUEL -> {
          val safeLiters = parsed.liters?.coerceAtLeast(0.0) ?: 0.0
          val safeTotal = parsed.amount?.coerceAtLeast(0.0) ?: 0.0
          val targetOdo = parsed.odometerKm?.coerceAtLeast(vehicle.currentOdometerKm) ?: vehicle.currentOdometerKm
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
              notes = parsed.titleOrNote,
            ),
          )
          if (targetOdo > vehicle.currentOdometerKm) {
            vehicleRepository.updateOdometer(vehicle.id, targetOdo)
          }
        }
        VoiceQuickLogType.ODOMETER -> {
          val odo = parsed.odometerKm ?: return@launch
          if (odo >= vehicle.currentOdometerKm) {
            vehicleRepository.updateOdometer(vehicle.id, odo)
          }
        }
        VoiceQuickLogType.PARKING -> {
          parkingRepository.saveSpot(
            ParkingSpot(
              vehicleId = vehicle.id,
              parkedAtMillis = System.currentTimeMillis(),
              zoneOrFloor = parsed.titleOrNote.take(60),
              notes = parsed.titleOrNote,
            ),
          )
        }
        VoiceQuickLogType.EXPENSE -> {
          val amt = parsed.amount ?: return@launch
          expenseRepository.saveExpense(
            ExpenseRecord(
              vehicleId = vehicle.id,
              category = ExpenseCategory.OTHER,
              title = parsed.titleOrNote.ifBlank { "Expense" },
              amount = amt,
              currency = currency,
              dateMillis = System.currentTimeMillis(),
              odometerKm = vehicle.currentOdometerKm,
            ),
          )
        }
        VoiceQuickLogType.MAINTENANCE -> {
          val amt = parsed.amount ?: 0.0
          expenseRepository.saveExpense(
            ExpenseRecord(
              vehicleId = vehicle.id,
              category = ExpenseCategory.MAINTENANCE,
              title = parsed.titleOrNote.ifBlank { "Maintenance" },
              amount = amt,
              currency = currency,
              dateMillis = System.currentTimeMillis(),
              odometerKm = parsed.odometerKm ?: vehicle.currentOdometerKm,
            ),
          )
        }
        VoiceQuickLogType.REPAIR -> {
          val targetOdo = parsed.odometerKm?.coerceAtLeast(vehicle.currentOdometerKm) ?: vehicle.currentOdometerKm
          repairRepository.saveRepair(
            RepairRecord(
              vehicleId = vehicle.id,
              dateMillis = System.currentTimeMillis(),
              odometerKm = targetOdo,
              systemCategory = parsed.repairCategory ?: MaintenanceGroup.OTHER,
              problemDescription = parsed.titleOrNote.ifBlank { "Repair" },
              partsCost = parsed.amount ?: 0.0,
              currency = currency,
            ),
          )
          if (targetOdo > vehicle.currentOdometerKm) {
            vehicleRepository.updateOdometer(vehicle.id, targetOdo)
          }
        }
        else -> Unit
      }
      detectedLogFlow.value = null
      logSavedTriggerFlow.value = System.currentTimeMillis()
    }
  }

  fun askVoiceQuestion(prompt: String, includeAcousticReading: Boolean = false) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return

    inspectTextForQuickLog(clean)

    val sound = engineSoundAnalyzer.sample.value
    if (sound.isRecording) {
      engineSoundAnalyzer.stop()
    }
    val acousticContext = if (includeAcousticReading && sound.hasMeasuredData) {
      sound.toAcousticPromptSummary()
    } else {
      null
    }

    activeAiJob?.cancel()
    lastQueryFlow.value = clean
    aiResponseFlow.value = ""
    aiErrorFlow.value = null
    isAnalyzingFlow.value = true

    val vehicle = uiState.value.selectedVehicle
    val lang = languageFlow.value

    activeAiJob = viewModelScope.launch {
      try {
        aiRepository.streamVoiceOrSoundDiagnosis(
          language = lang,
          userPrompt = clean,
          vehicle = vehicle,
          acousticSummary = acousticContext,
        ).collect { streamed ->
          aiResponseFlow.value = streamed
        }
        completedTriggerFlow.value = System.currentTimeMillis()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        aiErrorFlow.value = e.localizedMessage ?: "AI analysis error"
      } finally {
        isAnalyzingFlow.value = false
      }
    }
  }

  fun analyzeMeasuredEngineSound() {
    val sound = engineSoundAnalyzer.sample.value
    if (!sound.hasMeasuredData) return
    if (sound.isRecording) {
      engineSoundAnalyzer.stop()
    }
    val lang = languageFlow.value
    val condLabel = sound.condition.key
    val defaultPrompt = when (lang) {
      AppLanguage.AZERBAIJANI -> "Rejim ($condLabel) zamanı ölçülən 4-band mühərrik səs spektrini dərin təhlil et: norma, tıqqıltı, kəmər vızıltısı yoxsa vuruntu riskidir?"
      AppLanguage.TURKISH -> "Ölçülen ($condLabel) 4-bant motor sesi spektrumunu derin yorumla: normal mi, zincir/supap mı yoksa vuruntu/kayış riski mi?"
      AppLanguage.RUSSIAN -> "Проанализируй 4-полосный спектр звука мотора ($condLabel): это норма или признаки стука, цепи ГРМ или подшипника/ремня?"
      AppLanguage.ARABIC -> "حلل الطيف الرباعي لصوت المحرك المقاس ($condLabel): هل هو طبيعي أم يشير إلى طرق أو جنزير أو سير؟"
      else -> "Analyze this 4-band measured engine acoustic spectrum ($condLabel): normal mechanical hum, timing/lifter tick, belt/bearing whine, or rod knock risk?"
    }
    askVoiceQuestion(defaultPrompt, includeAcousticReading = true)
  }

  override fun onCleared() {
    super.onCleared()
    engineSoundAnalyzer.stop()
  }

  private data class AiMeta(
    val query: String,
    val answer: String,
    val busy: Boolean,
    val err: String?,
    val trigger: Long,
  )
}
