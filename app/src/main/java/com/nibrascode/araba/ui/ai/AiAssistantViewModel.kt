package com.nibrascode.araba.ui.ai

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
import com.nibrascode.araba.core.model.FuelAnalyticsSummary
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.data.calculator.FuelAnalyticsCalculator
import com.nibrascode.araba.data.calculator.ModelSpecificKnowledgeBase
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.AiChatTurn
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private data class AiSessionState(
  val messages: List<AiChatTurn> = emptyList(),
  val streamingText: String = "",
  val isStreaming: Boolean = false,
  val errorMessage: String? = null,
  val attachedPhotoUri: Uri? = null,
  val attachedBitmap: Bitmap? = null,
)

private data class VehicleAiContextData(
  val vehicle: Vehicle?,
  val schedules: List<MaintenanceSchedule>,
  val repairs: List<RepairRecord>,
  val fuelSummary: FuelAnalyticsSummary?,
  val healthReport: VehicleHealthReport?,
  val modelRiskHighlights: List<String> = emptyList(),
)

data class AiAssistantUiState(
  val activeVehicle: Vehicle? = null,
  val modelRiskHighlights: List<String> = emptyList(),
  val messages: List<AiChatTurn> = emptyList(),
  val streamingText: String = "",
  val isStreaming: Boolean = false,
  val errorMessage: String? = null,
  val attachedPhotoUri: Uri? = null,
  val hasAttachedPhoto: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AiAssistantViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val fuelRepository: FuelRepository,
  private val tireRepository: TireRepository,
  private val documentRepository: DocumentRepository,
  private val aiRepository: AiAutomotiveRepository,
) : ViewModel() {

  /** False when the build has no Firebase configuration; the screen then explains why AI is off. */
  val isAiConfigured: Boolean get() = aiRepository.isConfigured

  private val session = MutableStateFlow(AiSessionState())

  private val vehicleContextFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { vehicles, prefs ->
    val vehicle = vehicles.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: vehicles.firstOrNull { it.isPrimary }
      ?: vehicles.firstOrNull()
    vehicle to prefs.language
  }.flatMapLatest { (vehicle, lang) ->
    if (vehicle == null) {
      flowOf(VehicleAiContextData(null, emptyList(), emptyList(), null, null, emptyList()))
    } else {
      val (issues, _) = ModelSpecificKnowledgeBase.lookup(
        makeRaw = vehicle.manufacturer,
        modelRaw = vehicle.model,
        year = vehicle.modelYear,
        fuel = vehicle.fuelType,
        transmission = vehicle.transmission,
        lang = lang,
      )
      combine(
        maintenanceRepository.observeSchedules(vehicle.id),
        maintenanceRepository.observeRecords(vehicle.id),
        repairRepository.observeForVehicle(vehicle.id),
        fuelRepository.observeForVehicle(vehicle.id),
        tireRepository.observeForVehicle(vehicle.id),
        documentRepository.observeForVehicle(vehicle.id),
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        val schedules = values[0] as List<MaintenanceSchedule>
        @Suppress("UNCHECKED_CAST")
        val maintRecords = values[1] as List<com.nibrascode.araba.core.model.MaintenanceRecord>
        @Suppress("UNCHECKED_CAST")
        val repairs = values[2] as List<RepairRecord>
        @Suppress("UNCHECKED_CAST")
        val fuelLogs = values[3] as List<com.nibrascode.araba.core.model.FuelLog>
        @Suppress("UNCHECKED_CAST")
        val tires = values[4] as List<com.nibrascode.araba.core.model.TireRecord>
        @Suppress("UNCHECKED_CAST")
        val docs = values[5] as List<com.nibrascode.araba.core.model.VehicleDocument>

        val fuelSummary = FuelAnalyticsCalculator.compute(fuelLogs, vehicle.currentOdometerKm)
        val healthReport = VehicleHealthCalculator.evaluate(
          vehicle = vehicle,
          schedules = schedules,
          maintenanceRecords = maintRecords,
          tireRecords = tires,
          documents = docs,
        )
        VehicleAiContextData(vehicle, schedules, repairs, fuelSummary, healthReport, issues.take(2))
      }
    }
  }

  private val latestContext = vehicleContextFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = VehicleAiContextData(null, emptyList(), emptyList(), null, null, emptyList()),
  )

  val uiState: StateFlow<AiAssistantUiState> = combine(vehicleContextFlow, session) { ctx, s ->
    AiAssistantUiState(
      activeVehicle = ctx.vehicle,
      modelRiskHighlights = ctx.modelRiskHighlights,
      messages = s.messages,
      streamingText = s.streamingText,
      isStreaming = s.isStreaming,
      errorMessage = s.errorMessage,
      attachedPhotoUri = s.attachedPhotoUri,
      hasAttachedPhoto = s.attachedBitmap != null,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = AiAssistantUiState(),
  )

  fun attachPhoto(uri: Uri?) {
    if (uri == null) {
      session.update { it.copy(attachedPhotoUri = null, attachedBitmap = null) }
      return
    }
    viewModelScope.launch {
      val bitmap = decodeBitmap(uri)
      session.update { it.copy(attachedPhotoUri = uri, attachedBitmap = bitmap) }
    }
  }

  fun sendMessage(prompt: String, language: AppLanguage) {
    val clean = prompt.trim()
    if (clean.isEmpty() || session.value.isStreaming) return

    val priorHistory = session.value.messages
    val bitmapToSend = session.value.attachedBitmap
    val updatedMessages = priorHistory + AiChatTurn(isUser = true, text = clean)

    session.update {
      it.copy(
        messages = updatedMessages,
        streamingText = "",
        isStreaming = true,
        errorMessage = null,
        attachedPhotoUri = null,
        attachedBitmap = null,
      )
    }

    val ctx = latestContext.value
    viewModelScope.launch {
      var latestAnswer = ""
      try {
        aiRepository.streamDiagnosis(
          language = language,
          userPrompt = clean,
          history = priorHistory,
          vehicle = ctx.vehicle,
          schedules = ctx.schedules,
          repairs = ctx.repairs,
          fuelSummary = ctx.fuelSummary,
          healthReport = ctx.healthReport,
          attachedBitmap = bitmapToSend,
        ).collect { accumulated ->
          latestAnswer = accumulated
          session.update { it.copy(streamingText = accumulated) }
        }
        session.update {
          it.copy(
            messages = it.messages + AiChatTurn(isUser = false, text = latestAnswer),
            streamingText = "",
            isStreaming = false,
            errorMessage = null,
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        session.update {
          it.copy(
            streamingText = "",
            isStreaming = false,
            errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
          )
        }
      }
    }
  }

  fun clearError() {
    session.update { it.copy(errorMessage = null) }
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
            decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
          }
          decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
      } else {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
      }
    }.getOrNull()
  }
}
