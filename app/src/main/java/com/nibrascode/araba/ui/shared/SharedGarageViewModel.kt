package com.nibrascode.araba.ui.shared

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.firebase.SharedGarageDoc
import com.nibrascode.araba.core.firebase.SharedLogDoc
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.repository.FirestoreSyncRepository
import com.nibrascode.araba.data.repository.GoogleSignInOutcome
import com.nibrascode.araba.data.repository.SharedGarageRepository
import com.nibrascode.araba.data.repository.SharedGaragesStreamState
import com.nibrascode.araba.data.repository.SharedLogsStreamState
import com.nibrascode.araba.data.repository.VehicleRepository
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SharedGarageActionStatus {
  data object Idle : SharedGarageActionStatus
  data object Busy : SharedGarageActionStatus
  data object GarageCreated : SharedGarageActionStatus
  data object JoinedGarage : SharedGarageActionStatus
  data object JoinFailed : SharedGarageActionStatus
  data object SignInCancelled : SharedGarageActionStatus
  data class Error(val message: String) : SharedGarageActionStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SharedGarageViewModel @Inject constructor(
  private val firestoreSyncRepository: FirestoreSyncRepository,
  private val sharedGarageRepository: SharedGarageRepository,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

  private val _selectedGarageId = MutableStateFlow<String?>(null)
  private val _actionStatus = MutableStateFlow<SharedGarageActionStatus>(SharedGarageActionStatus.Idle)
  val actionStatus: StateFlow<SharedGarageActionStatus> = _actionStatus.asStateFlow()

  /** False when the build has no google-services.json. */
  val isCloudConfigured: Boolean get() = firestoreSyncRepository.isCloudConfigured

  val authUser: StateFlow<FirebaseUser?> = firestoreSyncRepository.observeAuthState()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val localVehicles: StateFlow<List<Vehicle>> = vehicleRepository.observeActiveVehicles()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val garagesState: StateFlow<SharedGaragesStreamState> = authUser
    .flatMapLatest { user ->
      if (user == null || user.uid.isBlank()) {
        flowOf(SharedGaragesStreamState.Ready(emptyList()))
      } else {
        sharedGarageRepository.observeMyGarages(user.uid)
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SharedGaragesStreamState.Loading)

  val selectedGarage: StateFlow<SharedGarageDoc?> = combine(
    garagesState,
    _selectedGarageId,
  ) { state, selectedId ->
    val garages = (state as? SharedGaragesStreamState.Ready)?.garages.orEmpty()
    garages.firstOrNull { it.id == selectedId } ?: garages.firstOrNull()
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val logsState: StateFlow<SharedLogsStreamState> = combine(authUser, selectedGarage) { user, garage ->
    user?.uid to garage
  }.flatMapLatest { (uid, garage) ->
    if (uid.isNullOrBlank() || garage == null) {
      flowOf(SharedLogsStreamState.Ready(emptyList()))
    } else {
      sharedGarageRepository.observeGarageLogs(garage.id, uid)
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SharedLogsStreamState.Ready(emptyList()))

  fun selectGarage(garageId: String) {
    _selectedGarageId.value = garageId
  }

  fun syncMembersIfNeeded(garage: SharedGarageDoc, logs: List<SharedLogDoc>) {
    viewModelScope.launch {
      sharedGarageRepository.syncLogMembership(garage, logs)
    }
  }

  fun signInWithGoogle(context: Context) {
    viewModelScope.launch {
      _actionStatus.value = SharedGarageActionStatus.Busy
      when (val res = firestoreSyncRepository.signInWithGoogle(context)) {
        is GoogleSignInOutcome.Success -> _actionStatus.value = SharedGarageActionStatus.Idle
        GoogleSignInOutcome.Cancelled -> _actionStatus.value = SharedGarageActionStatus.SignInCancelled
        is GoogleSignInOutcome.Failure -> _actionStatus.value = SharedGarageActionStatus.Error(res.message)
      }
    }
  }

  fun createGarage(name: String, primaryVehicleSummary: String) {
    viewModelScope.launch {
      _actionStatus.value = SharedGarageActionStatus.Busy
      val res = sharedGarageRepository.createGarage(name, primaryVehicleSummary)
      res.fold(
        onSuccess = { doc ->
          _selectedGarageId.value = doc.id
          _actionStatus.value = SharedGarageActionStatus.GarageCreated
        },
        onFailure = { err ->
          _actionStatus.value = SharedGarageActionStatus.Error(err.localizedMessage ?: "Failed")
        },
      )
    }
  }

  fun joinByInviteCode(code: String) {
    viewModelScope.launch {
      _actionStatus.value = SharedGarageActionStatus.Busy
      val res = sharedGarageRepository.joinByInviteCode(code)
      res.fold(
        onSuccess = { garageId ->
          _selectedGarageId.value = garageId
          _actionStatus.value = SharedGarageActionStatus.JoinedGarage
        },
        onFailure = {
          _actionStatus.value = SharedGarageActionStatus.JoinFailed
        },
      )
    }
  }

  fun addSharedLog(
    garage: SharedGarageDoc,
    category: String,
    vehicleLabel: String,
    title: String,
    odometerKm: Int?,
    amount: Double?,
    notes: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency.code
      val res = sharedGarageRepository.addSharedLog(
        garage = garage,
        category = category,
        vehicleLabel = vehicleLabel,
        title = title,
        odometerKm = odometerKm,
        amount = amount,
        currency = currency,
        notes = notes,
      )
      res.onFailure { err ->
        _actionStatus.value = SharedGarageActionStatus.Error(err.localizedMessage ?: "Failed")
      }
    }
  }

  fun deleteSharedLog(garageId: String, logId: String) {
    viewModelScope.launch {
      sharedGarageRepository.deleteSharedLog(garageId, logId)
    }
  }

  fun leaveGarage(garage: SharedGarageDoc) {
    viewModelScope.launch {
      _actionStatus.value = SharedGarageActionStatus.Busy
      sharedGarageRepository.leaveGarage(garage)
        .onSuccess {
          _selectedGarageId.value = null
          _actionStatus.value = SharedGarageActionStatus.Idle
        }
        .onFailure { err ->
          _actionStatus.value = SharedGarageActionStatus.Error(err.localizedMessage ?: "Failed")
        }
    }
  }

  fun deleteGarage(garage: SharedGarageDoc) {
    viewModelScope.launch {
      _actionStatus.value = SharedGarageActionStatus.Busy
      sharedGarageRepository.deleteGarage(garage)
        .onSuccess {
          _selectedGarageId.value = null
          _actionStatus.value = SharedGarageActionStatus.Idle
        }
        .onFailure { err ->
          _actionStatus.value = SharedGarageActionStatus.Error(err.localizedMessage ?: "Failed")
        }
    }
  }

  fun clearActionStatus() {
    _actionStatus.value = SharedGarageActionStatus.Idle
  }
}
