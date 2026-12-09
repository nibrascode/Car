package com.nibrascode.araba.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.firebase.FirebaseAvailability
import com.nibrascode.araba.data.repository.AccountDeletionOutcome
import com.nibrascode.araba.data.repository.AccountDeletionRepository
import com.nibrascode.araba.data.repository.FirestoreSyncRepository
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DataDeletionStatus {
  data object Idle : DataDeletionStatus
  data object Working : DataDeletionStatus
  data object AccountDeleted : DataDeletionStatus
  data object LocalDeleted : DataDeletionStatus
  data class Failed(val message: String) : DataDeletionStatus
}

@HiltViewModel
class AboutPrivacyViewModel @Inject constructor(
  private val deletionRepository: AccountDeletionRepository,
  syncRepository: Lazy<FirestoreSyncRepository>,
  firebaseAvailability: FirebaseAvailability,
) : ViewModel() {

  val cloudConfigured: Boolean = firebaseAvailability.isConfigured

  /** Email (or uid) of the signed-in cloud account, or null when signed out / not configured. */
  val signedInAccount: StateFlow<String?> =
    (if (cloudConfigured) syncRepository.get().observeAuthState() else flowOf(null))
      .map { user -> user?.let { it.email?.takeIf(String::isNotBlank) ?: it.uid } }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  private val _status = MutableStateFlow<DataDeletionStatus>(DataDeletionStatus.Idle)
  val status: StateFlow<DataDeletionStatus> = _status.asStateFlow()

  fun deleteAccount(activityContext: Context) {
    if (_status.value == DataDeletionStatus.Working) return
    viewModelScope.launch {
      _status.value = DataDeletionStatus.Working
      _status.value = when (val outcome = deletionRepository.deleteAccountAndCloudData(activityContext)) {
        AccountDeletionOutcome.Deleted -> DataDeletionStatus.AccountDeleted
        AccountDeletionOutcome.NotSignedIn, AccountDeletionOutcome.ReauthCancelled -> DataDeletionStatus.Idle
        is AccountDeletionOutcome.Failed -> DataDeletionStatus.Failed(outcome.message)
      }
    }
  }

  fun deleteLocalData() {
    if (_status.value == DataDeletionStatus.Working) return
    viewModelScope.launch {
      _status.value = DataDeletionStatus.Working
      deletionRepository.deleteAllLocalData()
      // If the system wipe was unavailable the process is still alive; report completion.
      _status.value = DataDeletionStatus.LocalDeleted
    }
  }
}
