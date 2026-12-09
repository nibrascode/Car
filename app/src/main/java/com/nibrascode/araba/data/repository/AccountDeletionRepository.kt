package com.nibrascode.araba.data.repository

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.nibrascode.araba.core.database.CarCareDatabase
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AccountDeletionOutcome {
  data object Deleted : AccountDeletionOutcome
  data object NotSignedIn : AccountDeletionOutcome
  data object ReauthCancelled : AccountDeletionOutcome
  data class Failed(val message: String) : AccountDeletionOutcome
}

/**
 * Implements the "delete my account" and "delete local data" controls required by
 * Google Play's account-deletion and User Data policies.
 */
@Singleton
class AccountDeletionRepository @Inject constructor(
  @ApplicationContext private val appContext: Context,
  private val firestore: Lazy<FirebaseFirestore>,
  private val auth: Lazy<FirebaseAuth>,
  private val syncRepository: Lazy<FirestoreSyncRepository>,
  private val database: CarCareDatabase,
) {

  /**
   * Deletes all Firestore data owned by the signed-in user (synced vehicles/records, profile,
   * owned shared garages + invites, own entries in other garages, membership) and then the
   * Firebase Auth user. [activityContext] is needed if Google re-authentication is required.
   */
  suspend fun deleteAccountAndCloudData(activityContext: Context): AccountDeletionOutcome {
    val user = auth.get().currentUser ?: return AccountDeletionOutcome.NotSignedIn
    val uid = user.uid
    return try {
      // Re-authenticate up front when the session is old, so we never end up with cloud data
      // deleted but the auth user still present.
      if (!reauthenticateIfNeeded(activityContext)) return AccountDeletionOutcome.ReauthCancelled
      deleteSharedGarageData(uid)
      deleteUserTree(uid)
      try {
        user.delete().await()
      } catch (e: FirebaseAuthRecentLoginRequiredException) {
        if (!reauthenticate(activityContext)) return AccountDeletionOutcome.ReauthCancelled
        auth.get().currentUser?.delete()?.await()
      }
      runCatching { CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest()) }
      auth.get().signOut()
      AccountDeletionOutcome.Deleted
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Account deletion failed", e)
      AccountDeletionOutcome.Failed(e.localizedMessage ?: e.javaClass.simpleName)
    }
  }

  private suspend fun reauthenticateIfNeeded(activityContext: Context): Boolean {
    val user = auth.get().currentUser ?: return false
    val lastSignIn = user.metadata?.lastSignInTimestamp ?: 0L
    val fresh = System.currentTimeMillis() - lastSignIn < REAUTH_WINDOW_MS
    return fresh || reauthenticate(activityContext)
  }

  private suspend fun reauthenticate(activityContext: Context): Boolean {
    return when (val token = syncRepository.get().requestGoogleIdToken(activityContext)) {
      is FirestoreSyncRepository.GoogleIdTokenResult.Token -> {
        val credential = GoogleAuthProvider.getCredential(token.idToken, null)
        auth.get().currentUser?.reauthenticate(credential)?.await()
        true
      }
      FirestoreSyncRepository.GoogleIdTokenResult.Cancelled -> false
      is FirestoreSyncRepository.GoogleIdTokenResult.Failure -> throw IllegalStateException(token.message)
    }
  }

  private suspend fun deleteSharedGarageData(uid: String) {
    val db = firestore.get()
    val garages = db.collection("shared_garages").whereArrayContains("memberUids", uid).get().await()
    for (garage in garages.documents) {
      val garageRef = garage.reference
      val logs = garageRef.collection("shared_logs").whereArrayContains("memberUids", uid).get().await()
      val ownerId = garage.getString("ownerId")
      if (ownerId == uid) {
        val refs = logs.documents.map { it.reference }.toMutableList()
        garage.getString("inviteCode")?.takeIf { it.isNotBlank() }?.let {
          refs += db.collection("garage_invites").document(it)
        }
        deleteInBatches(refs)
        garageRef.delete().await()
      } else {
        deleteInBatches(logs.documents.filter { it.getString("authorId") == uid }.map { it.reference })
        garageRef.update(
          mapOf(
            "memberUids" to FieldValue.arrayRemove(uid),
            "memberNames.$uid" to FieldValue.delete(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        ).await()
      }
    }
  }

  private suspend fun deleteUserTree(uid: String) {
    val userDoc = firestore.get().collection("users").document(uid)
    for (sub in listOf("synced_vehicles", "synced_records")) {
      while (true) {
        val page = userDoc.collection(sub).limit(PAGE_SIZE.toLong()).get().await()
        if (page.isEmpty) break
        deleteInBatches(page.documents.map { it.reference })
        if (page.size() < PAGE_SIZE) break
      }
    }
    userDoc.delete().await()
  }

  private suspend fun deleteInBatches(refs: List<DocumentReference>) {
    refs.chunked(BATCH_LIMIT).forEach { chunk ->
      val batch = firestore.get().batch()
      chunk.forEach { batch.delete(it) }
      batch.commit().await()
    }
  }

  /**
   * Wipes everything this app stores on the device. On a real device this uses
   * [ActivityManager.clearApplicationUserData], which also closes the app. Returns false if the
   * system call was unavailable and only the manual wipe could run.
   */
  suspend fun deleteAllLocalData(): Boolean = withContext(Dispatchers.IO) {
    runCatching { WorkManager.getInstance(appContext).cancelAllWork() }
    runCatching { database.clearAllTables() }
    val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val cleared = runCatching { am?.clearApplicationUserData() == true }.getOrDefault(false)
    if (!cleared) {
      // Fallback (e.g. tests): remove app files manually.
      listOf(appContext.filesDir, appContext.cacheDir, appContext.noBackupFilesDir)
        .forEach { dir -> dir.listFiles()?.forEach(File::deleteRecursively) }
      File(appContext.applicationInfo.dataDir, "shared_prefs").listFiles()?.forEach(File::delete)
    }
    cleared
  }

  private companion object {
    const val TAG = "AccountDeletion"
    const val BATCH_LIMIT = 400
    const val PAGE_SIZE = 400
    const val REAUTH_WINDOW_MS = 5 * 60 * 1000L
  }
}
