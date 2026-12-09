package com.nibrascode.araba.data.repository

import android.util.Log
import com.nibrascode.araba.core.firebase.GarageInviteDoc
import com.nibrascode.araba.core.firebase.SharedGarageDoc
import com.nibrascode.araba.core.firebase.SharedLogDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import com.nibrascode.araba.core.firebase.FirebaseAvailability
import com.nibrascode.araba.core.firebase.FirebaseNotConfiguredException
import dagger.Lazy
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SharedGaragesStreamState {
  data object Loading : SharedGaragesStreamState
  data class Ready(val garages: List<SharedGarageDoc>) : SharedGaragesStreamState
  data class Error(val message: String) : SharedGaragesStreamState
}

sealed interface SharedLogsStreamState {
  data object Loading : SharedLogsStreamState
  data class Ready(val logs: List<SharedLogDoc>) : SharedLogsStreamState
  data class Error(val message: String) : SharedLogsStreamState
}

@Singleton
class SharedGarageRepository @Inject constructor(
  private val firestoreProvider: Lazy<FirebaseFirestore>,
  private val authProvider: Lazy<FirebaseAuth>,
  private val availability: FirebaseAvailability,
) {

  private val firestore: FirebaseFirestore
    get() = if (availability.isConfigured) firestoreProvider.get() else throw FirebaseNotConfiguredException("Shared garage is not configured")

  private val auth: FirebaseAuth
    get() = if (availability.isConfigured) authProvider.get() else throw FirebaseNotConfiguredException("Shared garage is not configured")

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Google Sign-In required for Shared Garage.")

  private fun currentUserLabel(): String {
    val user = auth.currentUser
    return user?.displayName?.takeIf { it.isNotBlank() }
      ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
      ?: "Driver"
  }

  fun observeMyGarages(uid: String): Flow<SharedGaragesStreamState> = flow {
    if (!availability.isConfigured || uid.isBlank() || auth.currentUser?.uid != uid) {
      emit(SharedGaragesStreamState.Ready(emptyList()))
      return@flow
    }
    emit(SharedGaragesStreamState.Loading)
    val upstream = firestore.collection("shared_garages")
      .whereArrayContains("memberUids", uid)
      .snapshots()
      .map<_, SharedGaragesStreamState> { snap ->
        val list = snap.documents
          .mapNotNull { it.toObject(SharedGarageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
          .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        SharedGaragesStreamState.Ready(list)
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.e("SharedGarage", "Failed observing garages for $uid", firestoreError ?: error)
        emit(SharedGaragesStreamState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load shared garages"))
      }
    emitAll(upstream)
  }

  fun observeGarageLogs(garageId: String, uid: String): Flow<SharedLogsStreamState> = flow {
    if (!availability.isConfigured) {
      emit(SharedLogsStreamState.Ready(emptyList()))
      return@flow
    }
    if (garageId.isBlank() || uid.isBlank() || auth.currentUser?.uid != uid) {
      emit(SharedLogsStreamState.Ready(emptyList()))
      return@flow
    }
    emit(SharedLogsStreamState.Loading)
    val upstream = firestore.collection("shared_garages")
      .document(garageId)
      .collection("shared_logs")
      .whereArrayContains("memberUids", uid)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map<_, SharedLogsStreamState> { snap ->
        val list = snap.documents.mapNotNull {
          it.toObject(SharedLogDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        SharedLogsStreamState.Ready(list)
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.e("SharedGarage", "Failed observing logs for $garageId", firestoreError ?: error)
        emit(SharedLogsStreamState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load shared logs"))
      }
    emitAll(upstream)
  }

  suspend fun createGarage(name: String, primaryVehicleSummary: String): Result<SharedGarageDoc> {
    return try {
      val uid = requireUserId()
      val cleanName = name.trim().take(100)
      require(cleanName.isNotEmpty()) { "Garage name is required." }

      val garageRef = firestore.collection("shared_garages").document()
      val inviteCode = generateInviteCode()
      val inviteRef = firestore.collection("garage_invites").document(inviteCode)

      val memberLabel = currentUserLabel().take(60)
      val garageDoc = SharedGarageDoc(
        id = garageRef.id,
        ownerId = uid,
        name = cleanName,
        primaryVehicleSummary = primaryVehicleSummary.trim().take(150),
        inviteCode = inviteCode,
        memberUids = listOf(uid),
        memberNames = mapOf(uid to memberLabel),
      )
      val inviteDoc = GarageInviteDoc(
        id = inviteCode,
        garageId = garageRef.id,
        ownerId = uid,
        garageName = cleanName,
      )

      val batch = firestore.batch()
      batch.set(garageRef, garageDoc.toCreateMap())
      batch.set(inviteRef, inviteDoc.toCreateMap())
      batch.commit().await()
      Result.success(garageDoc)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("SharedGarage", "createGarage failed", e)
      Result.failure(e)
    }
  }

  suspend fun joinByInviteCode(rawCode: String): Result<String> {
    return try {
      val uid = requireUserId()
      val normalized = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
      require(normalized.length in 6..16) { "Invalid invite code format." }

      val inviteSnap = firestore.collection("garage_invites").document(normalized).get().await()
      if (!inviteSnap.exists()) {
        return Result.failure(IllegalArgumentException("Invite code not found."))
      }
      val invite = inviteSnap.toObject(GarageInviteDoc::class.java)
        ?: return Result.failure(IllegalStateException("Invalid invite document."))
      val garageId = invite.garageId
      val memberLabel = currentUserLabel().take(60)

      firestore.collection("shared_garages").document(garageId).update(
        mapOf(
          "memberUids" to FieldValue.arrayUnion(uid),
          "memberNames.$uid" to memberLabel,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(garageId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("SharedGarage", "joinByInviteCode failed", e)
      Result.failure(e)
    }
  }

  suspend fun syncLogMembership(garage: SharedGarageDoc, logs: List<SharedLogDoc>) {
    if (!availability.isConfigured) return
    val uid = auth.currentUser?.uid ?: return
    if (uid !in garage.memberUids) return
    val targetSet = garage.memberUids.toSet()
    val stale = logs.filter { it.memberUids.toSet() != targetSet }
    if (stale.isEmpty()) return

    runCatching {
      val logsCol = firestore.collection("shared_garages").document(garage.id).collection("shared_logs")
      stale.chunked(200).forEach { chunk ->
        val batch = firestore.batch()
        chunk.forEach { logDoc ->
          batch.update(
            logsCol.document(logDoc.id),
            mapOf(
              "memberUids" to garage.memberUids,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      }
    }
  }

  suspend fun addSharedLog(
    garage: SharedGarageDoc,
    category: String,
    vehicleLabel: String,
    title: String,
    odometerKm: Int?,
    amount: Double?,
    currency: String,
    notes: String,
  ): Result<Unit> {
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(200)
      require(cleanTitle.isNotEmpty()) { "Title is required." }

      val docRef = firestore.collection("shared_garages")
        .document(garage.id)
        .collection("shared_logs")
        .document()

      val logDoc = SharedLogDoc(
        id = docRef.id,
        garageId = garage.id,
        authorId = uid,
        authorName = currentUserLabel().take(100),
        memberUids = garage.memberUids,
        category = category,
        vehicleLabel = vehicleLabel.trim().take(120),
        title = cleanTitle,
        odometerKm = odometerKm,
        amount = amount,
        currency = currency,
        notes = notes.trim().take(1000),
      )
      docRef.set(logDoc.toCreateMap()).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("SharedGarage", "addSharedLog failed", e)
      Result.failure(e)
    }
  }

  suspend fun deleteSharedLog(garageId: String, logId: String): Result<Unit> {
    return try {
      requireUserId()
      firestore.collection("shared_garages")
        .document(garageId)
        .collection("shared_logs")
        .document(logId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("SharedGarage", "deleteSharedLog failed", e)
      Result.failure(e)
    }
  }

  suspend fun leaveGarage(garage: SharedGarageDoc): Result<Unit> {
    return try {
      val uid = requireUserId()
      if (uid == garage.ownerId) {
        return Result.failure(IllegalStateException("Owner must delete the garage instead of leaving."))
      }
      firestore.collection("shared_garages").document(garage.id).update(
        mapOf(
          "memberUids" to FieldValue.arrayRemove(uid),
          "memberNames.$uid" to FieldValue.delete(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("SharedGarage", "leaveGarage failed", e)
      Result.failure(e)
    }
  }

  suspend fun deleteGarage(garage: SharedGarageDoc): Result<Unit> {
    return try {
      val uid = requireUserId()
      if (uid != garage.ownerId) {
        return Result.failure(IllegalStateException("Only the owner can delete a shared garage."))
      }
      val garageRef = firestore.collection("shared_garages").document(garage.id)
      val logsSnapshot = garageRef.collection("shared_logs")
        .whereArrayContains("memberUids", uid)
        .get()
        .await()

      val batch = firestore.batch()
      logsSnapshot.documents.forEach { batch.delete(it.reference) }
      if (garage.inviteCode.isNotBlank()) {
        batch.delete(firestore.collection("garage_invites").document(garage.inviteCode))
      }
      batch.delete(garageRef)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("SharedGarage", "deleteGarage failed", e)
      Result.failure(e)
    }
  }

  private fun generateInviteCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val random = SecureRandom()
    return buildString(8) {
      repeat(8) {
        append(chars[random.nextInt(chars.length)])
      }
    }
  }
}
