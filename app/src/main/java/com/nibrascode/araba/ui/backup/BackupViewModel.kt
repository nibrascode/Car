package com.nibrascode.araba.ui.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.export.BackupImportResult
import com.nibrascode.araba.core.export.BackupManager
import com.nibrascode.araba.data.repository.CloudSyncSummaryState
import com.nibrascode.araba.data.repository.FirestoreSyncRepository
import com.nibrascode.araba.data.repository.GoogleSignInOutcome
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BackupUiStatus {
  data object Idle : BackupUiStatus
  data object Busy : BackupUiStatus
  data object ExportSuccess : BackupUiStatus
  data object ExportFailed : BackupUiStatus
  data class ImportSuccess(val vehicles: Int, val records: Int) : BackupUiStatus
  data object ImportCorrupted : BackupUiStatus
  data object ImportWrongPassphrase : BackupUiStatus
}

sealed interface CloudTransferUiStatus {
  data object Idle : CloudTransferUiStatus
  data object SigningIn : CloudTransferUiStatus
  data object Syncing : CloudTransferUiStatus
  data object SignInCancelled : CloudTransferUiStatus
  data class PushSuccess(val vehicles: Int, val records: Int) : CloudTransferUiStatus
  data class PullSuccess(val vehicles: Int, val records: Int) : CloudTransferUiStatus
  data class Error(val message: String) : CloudTransferUiStatus
}

@HiltViewModel
class BackupViewModel @Inject constructor(
  private val backupManager: BackupManager,
  private val firestoreSyncRepository: FirestoreSyncRepository,
) : ViewModel() {

  private val _status = MutableStateFlow<BackupUiStatus>(BackupUiStatus.Idle)
  val status: StateFlow<BackupUiStatus> = _status.asStateFlow()

  private val _cloudTransferStatus = MutableStateFlow<CloudTransferUiStatus>(CloudTransferUiStatus.Idle)
  val cloudTransferStatus: StateFlow<CloudTransferUiStatus> = _cloudTransferStatus.asStateFlow()

  private val _localCounts = MutableStateFlow(0 to 0)
  val localCounts: StateFlow<Pair<Int, Int>> = _localCounts.asStateFlow()

  /** False when the build has no google-services.json. */
  val isCloudConfigured: Boolean get() = firestoreSyncRepository.isCloudConfigured

  val authUser: StateFlow<FirebaseUser?> = firestoreSyncRepository.observeAuthState()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val cloudSummary: StateFlow<CloudSyncSummaryState> = authUser
    .flatMapLatest { user ->
      if (user == null || user.uid.isBlank()) {
        flowOf(CloudSyncSummaryState.SignedOut)
      } else {
        firestoreSyncRepository.observeCloudSyncSummary(user.uid)
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudSyncSummaryState.SignedOut)

  init {
    refreshLocalCounts()
  }

  fun refreshLocalCounts() {
    viewModelScope.launch {
      runCatching { firestoreSyncRepository.getLocalEntityCounts() }
        .onSuccess { _localCounts.value = it }
    }
  }

  fun signInWithGoogle(context: Context) {
    viewModelScope.launch {
      _cloudTransferStatus.value = CloudTransferUiStatus.SigningIn
      when (val outcome = firestoreSyncRepository.signInWithGoogle(context)) {
        is GoogleSignInOutcome.Success -> {
          _cloudTransferStatus.value = CloudTransferUiStatus.Idle
          refreshLocalCounts()
        }
        GoogleSignInOutcome.Cancelled -> {
          _cloudTransferStatus.value = CloudTransferUiStatus.SignInCancelled
        }
        is GoogleSignInOutcome.Failure -> {
          _cloudTransferStatus.value = CloudTransferUiStatus.Error(outcome.message)
        }
      }
    }
  }

  fun signOut(context: Context) {
    viewModelScope.launch {
      _cloudTransferStatus.value = CloudTransferUiStatus.Idle
      firestoreSyncRepository.signOut(context)
    }
  }

  fun pushToCloud() {
    viewModelScope.launch {
      _cloudTransferStatus.value = CloudTransferUiStatus.Syncing
      val res = firestoreSyncRepository.pushToCloud()
      _cloudTransferStatus.value = res.fold(
        onSuccess = { CloudTransferUiStatus.PushSuccess(it.vehicleCount, it.recordCount) },
        onFailure = { CloudTransferUiStatus.Error(it.localizedMessage ?: "Cloud sync failed") },
      )
      refreshLocalCounts()
    }
  }

  fun pullFromCloud() {
    viewModelScope.launch {
      _cloudTransferStatus.value = CloudTransferUiStatus.Syncing
      val res = firestoreSyncRepository.pullFromCloud()
      _cloudTransferStatus.value = res.fold(
        onSuccess = { CloudTransferUiStatus.PullSuccess(it.vehicleCount, it.recordCount) },
        onFailure = { CloudTransferUiStatus.Error(it.localizedMessage ?: "Cloud restore failed") },
      )
      refreshLocalCounts()
    }
  }

  fun clearCloudStatus() {
    _cloudTransferStatus.value = CloudTransferUiStatus.Idle
  }

  fun exportToUri(uri: Uri, passphrase: String) {
    viewModelScope.launch {
      _status.value = BackupUiStatus.Busy
      val ok = backupManager.exportToUri(uri, passphrase.ifBlank { null })
      _status.value = if (ok) BackupUiStatus.ExportSuccess else BackupUiStatus.ExportFailed
    }
  }

  fun importFromUri(uri: Uri, passphrase: String) {
    viewModelScope.launch {
      _status.value = BackupUiStatus.Busy
      _status.value = when (val res = backupManager.importFromUri(uri, passphrase.ifBlank { null })) {
        is BackupImportResult.Success -> {
          refreshLocalCounts()
          BackupUiStatus.ImportSuccess(res.vehicleCount, res.recordCount)
        }
        BackupImportResult.CorruptedOrInvalid -> BackupUiStatus.ImportCorrupted
        BackupImportResult.WrongPassphraseOrEncrypted -> BackupUiStatus.ImportWrongPassphrase
      }
    }
  }
}
