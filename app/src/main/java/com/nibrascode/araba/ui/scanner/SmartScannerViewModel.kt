package com.nibrascode.araba.ui.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.IncidentSeverity
import com.nibrascode.araba.core.model.RoadsideIncident
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.scanner.ParsedReceiptResult
import com.nibrascode.araba.core.scanner.ParsedVinResult
import com.nibrascode.araba.core.scanner.PendingScanHandoff
import com.nibrascode.araba.core.scanner.SmartScannerManager
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.DashboardLightDiagnosisResult
import com.nibrascode.araba.data.repository.RoadsideIncidentRepository
import com.nibrascode.araba.data.repository.VehicleDamageDiagnosisResult
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val TAG = "SmartScannerVM"

enum class ScannerMode(val key: String) {
  DASHBOARD_LIGHT("dash_light"),
  DAMAGE("damage"),
  RECEIPT("receipt"),
  VIN("vin");

  companion object {
    fun fromKey(key: String?): ScannerMode =
      entries.firstOrNull { it.key == key } ?: DASHBOARD_LIGHT
  }
}

data class SmartScannerUiState(
  val mode: ScannerMode = ScannerMode.DASHBOARD_LIGHT,
  val isScanning: Boolean = false,
  val selectedImageUri: Uri? = null,
  val userContextNote: String = "",
  val rawText: String = "",
  val parsedVin: ParsedVinResult? = null,
  val parsedReceipt: ParsedReceiptResult? = null,
  val dashboardDiagnosis: DashboardLightDiagnosisResult? = null,
  val damageDiagnosis: VehicleDamageDiagnosisResult? = null,
  val errorMessage: String? = null,
  val activeVehicle: Vehicle? = null,
  val isSavingIncident: Boolean = false,
  val incidentSavedForCurrentScan: Boolean = false,
)

@HiltViewModel
class SmartScannerViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val scannerManager: SmartScannerManager,
  private val pendingScanHandoff: PendingScanHandoff,
  private val aiRepository: AiAutomotiveRepository,
  vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val incidentRepository: RoadsideIncidentRepository,
  private val privateImageStorage: PrivateImageStorage,
) : ViewModel() {

  private val mode = MutableStateFlow(ScannerMode.DASHBOARD_LIGHT)
  private val isScanning = MutableStateFlow(false)
  private val imageUri = MutableStateFlow<Uri?>(null)
  private val userContextNote = MutableStateFlow("")
  private val rawText = MutableStateFlow("")
  private val parsedVin = MutableStateFlow<ParsedVinResult?>(null)
  private val parsedReceipt = MutableStateFlow<ParsedReceiptResult?>(null)
  private val dashboardDiagnosis = MutableStateFlow<DashboardLightDiagnosisResult?>(null)
  private val damageDiagnosis = MutableStateFlow<VehicleDamageDiagnosisResult?>(null)
  private val errorMsg = MutableStateFlow<String?>(null)
  private val isSavingIncident = MutableStateFlow(false)
  private val incidentSaved = MutableStateFlow(false)

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { vehicles, prefs ->
    vehicles.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: vehicles.firstOrNull { it.isPrimary }
      ?: vehicles.firstOrNull()
  }

  private val aiResultFlow = combine(dashboardDiagnosis, damageDiagnosis) { dash, dmg -> dash to dmg }
  private val ocrResultFlow = combine(rawText, parsedVin, parsedReceipt) { raw, vin, rec -> Triple(raw, vin, rec) }
  private val metaFlow = combine(userContextNote, isSavingIncident, incidentSaved) { note, saving, saved ->
    Triple(note, saving, saved)
  }

  val uiState: StateFlow<SmartScannerUiState> = combine(
    mode,
    isScanning,
    imageUri,
    ocrResultFlow,
    aiResultFlow,
    errorMsg,
    activeVehicleFlow,
    metaFlow,
  ) { flows ->
    @Suppress("UNCHECKED_CAST")
    val ocr = flows[3] as Triple<String, ParsedVinResult?, ParsedReceiptResult?>
    @Suppress("UNCHECKED_CAST")
    val ai = flows[4] as Pair<DashboardLightDiagnosisResult?, VehicleDamageDiagnosisResult?>
    @Suppress("UNCHECKED_CAST")
    val meta = flows[7] as Triple<String, Boolean, Boolean>
    SmartScannerUiState(
      mode = flows[0] as ScannerMode,
      isScanning = flows[1] as Boolean,
      selectedImageUri = flows[2] as Uri?,
      userContextNote = meta.first,
      rawText = ocr.first,
      parsedVin = ocr.second,
      parsedReceipt = ocr.third,
      dashboardDiagnosis = ai.first,
      damageDiagnosis = ai.second,
      errorMessage = flows[5] as String?,
      activeVehicle = flows[6] as Vehicle?,
      isSavingIncident = meta.second,
      incidentSavedForCurrentScan = meta.third,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SmartScannerUiState())

  fun applyInitialMode(modeKey: String?) {
    if (!modeKey.isNullOrBlank()) {
      mode.value = ScannerMode.fromKey(modeKey)
    }
  }

  fun setMode(newMode: ScannerMode) {
    mode.value = newMode
    errorMsg.value = null
  }

  fun updateContextNote(text: String) {
    userContextNote.value = text
  }

  fun toggleQuickContextTag(tag: String) {
    val current = userContextNote.value.trim()
    userContextNote.value = when {
      current.isBlank() -> tag
      tag.lowercase() in current.lowercase() -> current
      else -> "$current, $tag"
    }
  }

  fun createTempCameraUri(): Uri = scannerManager.createTempCameraUri("smart_scan")

  fun scanUri(uri: Uri) {
    imageUri.value = uri
    isScanning.value = true
    errorMsg.value = null
    incidentSaved.value = false
    rawText.value = ""
    parsedVin.value = null
    parsedReceipt.value = null
    dashboardDiagnosis.value = null
    damageDiagnosis.value = null

    val currentMode = mode.value
    val vehicle = uiState.value.activeVehicle
    val note = userContextNote.value.trim()

    viewModelScope.launch {
      try {
        when (currentMode) {
          ScannerMode.DASHBOARD_LIGHT -> {
            val bitmap = decodeBitmap(uri)
              ?: throw IllegalStateException("Could not decode image file")
            val language = preferencesRepository.preferences.first().language
            dashboardDiagnosis.value = aiRepository.analyzeDashboardLightPhoto(
              bitmap = bitmap,
              vehicle = vehicle,
              language = language,
              userContextNote = note,
            )
          }
          ScannerMode.DAMAGE -> {
            val bitmap = decodeBitmap(uri)
              ?: throw IllegalStateException("Could not decode image file")
            val language = preferencesRepository.preferences.first().language
            damageDiagnosis.value = aiRepository.analyzeVehicleDamagePhoto(
              bitmap = bitmap,
              vehicle = vehicle,
              language = language,
              userContextNote = note,
            )
          }
          ScannerMode.RECEIPT, ScannerMode.VIN -> {
            val result = scannerManager.scanImageUri(uri)
            result.onSuccess { output ->
              rawText.value = output.rawText
              parsedVin.value = output.vinResult
              parsedReceipt.value = output.receiptResult
            }.onFailure { err ->
              errorMsg.value = err.message ?: "Scan error"
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Smart scan failed in mode $currentMode", e)
        errorMsg.value = e.localizedMessage ?: e.javaClass.simpleName
      } finally {
        isScanning.value = false
      }
    }
  }

  fun extractReceiptWithAiVision() {
    val uri = imageUri.value ?: return
    if (isScanning.value) return
    isScanning.value = true
    errorMsg.value = null
    viewModelScope.launch {
      try {
        val bitmap = decodeBitmap(uri)
          ?: throw IllegalStateException("Could not decode image file")
        val language = preferencesRepository.preferences.first().language
        val aiReceipt = aiRepository.extractFuelReceiptWithAi(bitmap, language)
        parsedReceipt.value = aiReceipt.copy(rawText = rawText.value)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI Vision receipt extraction failed", e)
        errorMsg.value = e.localizedMessage ?: e.javaClass.simpleName
      } finally {
        isScanning.value = false
      }
    }
  }

  fun saveDiagnosisAsIncident(onSaved: () -> Unit) {
    val state = uiState.value
    val vehicle = state.activeVehicle ?: return
    if (state.isSavingIncident || state.incidentSavedForCurrentScan) return

    val dash = state.dashboardDiagnosis
    val dmg = state.damageDiagnosis
    if (dash == null && dmg == null) return

    viewModelScope.launch {
      isSavingIncident.value = true
      try {
        val copiedPath = state.selectedImageUri?.let { privateImageStorage.copyFromUri(it) }
        val photoPaths = if (copiedPath != null) listOf(copiedPath) else emptyList()

        val title: String
        val severity: IncidentSeverity
        val notes: String

        if (dash != null) {
          title = dash.detectedLightName
          severity = when (dash.severity) {
            WarningSeverity.CRITICAL_STOP -> IncidentSeverity.SEVERE
            WarningSeverity.CAUTION_SERVICE -> IncidentSeverity.MODERATE
            WarningSeverity.INFO_ADVISORY -> IncidentSeverity.MINOR
          }
          notes = buildString {
            if (dash.urgencyWindow.isNotBlank()) appendLine(dash.urgencyWindow)
            if (dash.combinedFaultPattern.isNotBlank()) appendLine(dash.combinedFaultPattern)
            appendLine(dash.meaningSummary)
            if (dash.workshopVerification.isNotBlank()) appendLine(dash.workshopVerification)
          }.trim()
        } else {
          val d = dmg!!
          title = d.detectedArea
          severity = when (d.severity) {
            WarningSeverity.CRITICAL_STOP -> IncidentSeverity.SEVERE
            WarningSeverity.CAUTION_SERVICE -> IncidentSeverity.MODERATE
            WarningSeverity.INFO_ADVISORY -> IncidentSeverity.MINOR
          }
          notes = buildString {
            if (d.urgencyWindow.isNotBlank()) appendLine(d.urgencyWindow)
            appendLine(d.visualFindings)
            if (d.workshopVerification.isNotBlank()) appendLine(d.workshopVerification)
          }.trim()
        }

        incidentRepository.saveIncident(
          RoadsideIncident(
            vehicleId = vehicle.id,
            dateMillis = System.currentTimeMillis(),
            title = title,
            locationNote = "${vehicle.currentOdometerKm} km",
            otherPartyOrTow = "",
            severity = severity,
            notes = notes,
            photoPaths = photoPaths,
          ),
        )
        incidentSaved.value = true
        onSaved()
      } finally {
        isSavingIncident.value = false
      }
    }
  }

  fun stageVinForRegistration() {
    parsedVin.value?.let { pendingScanHandoff.stageVin(it) }
  }

  fun stageReceiptForFuel() {
    parsedReceipt.value?.let { pendingScanHandoff.stageReceipt(it) }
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
}
