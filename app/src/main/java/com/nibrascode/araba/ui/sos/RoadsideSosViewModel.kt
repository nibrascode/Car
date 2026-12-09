package com.nibrascode.araba.ui.sos

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.IncidentSeverity
import com.nibrascode.araba.core.model.RoadsideIncident
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.scanner.SmartScannerManager
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.RoadsideIncidentRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RoadsideSosUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val insuranceDocs: List<VehicleDocument> = emptyList(),
  val incidents: List<RoadsideIncident> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoadsideSosViewModel @Inject constructor(
  vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  private val documentRepository: DocumentRepository,
  private val incidentRepository: RoadsideIncidentRepository,
  private val privateImageStorage: PrivateImageStorage,
  private val scannerManager: SmartScannerManager,
) : ViewModel() {

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val docsFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else documentRepository.observeForVehicle(v.id)
  }

  private val incidentsFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else incidentRepository.observeForVehicle(v.id)
  }

  val uiState: StateFlow<RoadsideSosUiState> = combine(
    activeVehicleFlow,
    docsFlow,
    incidentsFlow,
  ) { vehicle, docs, incidents ->
    RoadsideSosUiState(
      isLoading = false,
      activeVehicle = vehicle,
      insuranceDocs = docs.filter { it.category == DocumentCategory.INSURANCE },
      incidents = incidents,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = RoadsideSosUiState(isLoading = true),
  )

  fun createTempIncidentPhotoUri(): Uri = scannerManager.createTempCameraUri("incident")

  suspend fun copyIncidentPhoto(uri: Uri): String? = privateImageStorage.copyFromUri(uri)

  fun saveIncident(
    vehicleId: Long,
    title: String,
    locationNote: String,
    otherPartyOrTow: String,
    severity: IncidentSeverity,
    notes: String,
    photoPaths: List<String>,
  ) {
    viewModelScope.launch {
      incidentRepository.saveIncident(
        RoadsideIncident(
          vehicleId = vehicleId,
          dateMillis = System.currentTimeMillis(),
          title = title.trim(),
          locationNote = locationNote.trim(),
          otherPartyOrTow = otherPartyOrTow.trim(),
          severity = severity,
          notes = notes.trim(),
          photoPaths = photoPaths,
        ),
      )
    }
  }

  fun deleteIncident(incident: RoadsideIncident) {
    viewModelScope.launch {
      incidentRepository.deleteIncident(incident)
    }
  }
}
