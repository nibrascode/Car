package com.nibrascode.araba.data.repository

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.room.withTransaction
import com.nibrascode.araba.R
import com.nibrascode.araba.core.database.CarCareDatabase
import com.nibrascode.araba.core.database.ChecklistRunEntity
import com.nibrascode.araba.core.database.EvChargingSessionEntity
import com.nibrascode.araba.core.database.ExpenseBudgetEntity
import com.nibrascode.araba.core.database.ExpenseRecordEntity
import com.nibrascode.araba.core.database.FuelLogEntity
import com.nibrascode.araba.core.database.InspectionReportEntity
import com.nibrascode.araba.core.database.MaintenanceRecordEntity
import com.nibrascode.araba.core.database.MaintenanceScheduleEntity
import com.nibrascode.araba.core.database.ParkingSpotEntity
import com.nibrascode.araba.core.database.PartWarrantyEntity
import com.nibrascode.araba.core.database.ReminderEntity
import com.nibrascode.araba.core.database.RepairRecordEntity
import com.nibrascode.araba.core.database.RoadsideIncidentEntity
import com.nibrascode.araba.core.database.SeasonalPrepEntity
import com.nibrascode.araba.core.database.TireRecordEntity
import com.nibrascode.araba.core.database.TrafficFineEntity
import com.nibrascode.araba.core.database.TripLogEntity
import com.nibrascode.araba.core.database.VehicleDocumentEntity
import com.nibrascode.araba.core.database.VehicleEntity
import com.nibrascode.araba.core.database.VehicleTechSpecEntity
import com.nibrascode.araba.core.database.WorkshopEntity
import com.nibrascode.araba.core.firebase.FirebaseAvailability
import com.nibrascode.araba.core.firebase.FirebaseNotConfiguredException
import com.nibrascode.araba.core.firebase.SyncedRecordDoc
import com.nibrascode.araba.core.i18n.LocalizedStringsProvider
import com.nibrascode.araba.core.firebase.SyncedVehicleDoc
import com.nibrascode.araba.core.firebase.UserSyncProfileDoc
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import dagger.Lazy
import javax.inject.Inject
import javax.inject.Singleton

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

sealed interface CloudSyncSummaryState {
  data object SignedOut : CloudSyncSummaryState
  data object Loading : CloudSyncSummaryState
  data class Ready(
    val cloudVehicleCount: Int,
    val cloudRecordCount: Int,
    val lastSyncedAtMillis: Long?,
  ) : CloudSyncSummaryState
  data class Error(val message: String) : CloudSyncSummaryState
}

sealed interface GoogleSignInOutcome {
  data class Success(val user: FirebaseUser) : GoogleSignInOutcome
  data object Cancelled : GoogleSignInOutcome
  data class Failure(val message: String) : GoogleSignInOutcome
}

data class CloudSyncTransferResult(
  val vehicleCount: Int,
  val recordCount: Int,
)

@Singleton
class FirestoreSyncRepository @Inject constructor(
  private val firestoreProvider: Lazy<FirebaseFirestore>,
  private val authProvider: Lazy<FirebaseAuth>,
  private val database: CarCareDatabase,
  private val availability: FirebaseAvailability,
  private val localizedStrings: LocalizedStringsProvider,
) {

  /** False when the build has no google-services.json; cloud features then report "not configured". */
  val isCloudConfigured: Boolean get() = availability.isConfigured

  private val firestore: FirebaseFirestore
    get() = if (availability.isConfigured) firestoreProvider.get() else throw FirebaseNotConfiguredException("Cloud sync is not configured")

  private val auth: FirebaseAuth
    get() = if (availability.isConfigured) authProvider.get() else throw FirebaseNotConfiguredException("Cloud sign-in is not configured")

  private suspend fun notConfiguredMessage(): String = localizedStrings.current().privacy.cloudNotConfigured

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeAuthState(): Flow<FirebaseUser?> {
    if (!availability.isConfigured) return flowOf(null)
    return authStateFlow()
  }

  private fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(auth.currentUser)
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
  }

  fun observeCloudSyncSummary(uid: String): Flow<CloudSyncSummaryState> = flow {
    if (!availability.isConfigured || uid.isBlank() || auth.currentUser?.uid != uid) {
      emit(CloudSyncSummaryState.SignedOut)
      return@flow
    }
    val userDocRef = firestore.collection("users").document(uid)
    val vehiclesRef = userDocRef.collection("synced_vehicles")
    val recordsRef = userDocRef.collection("synced_records")

    val combinedFlow = combine(
      userDocRef.snapshots().map { snap ->
        snap.toObject(UserSyncProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      },
      vehiclesRef.snapshots().map { snap -> snap.size() },
      recordsRef.snapshots().map { snap -> snap.size() },
    ) { profile, vehicleCount, recordCount ->
      CloudSyncSummaryState.Ready(
        cloudVehicleCount = maxOf(vehicleCount, profile?.vehicleCount ?: 0),
        cloudRecordCount = maxOf(recordCount, profile?.recordCount ?: 0),
        lastSyncedAtMillis = profile?.updatedAt?.toDate()?.time,
      ) as CloudSyncSummaryState
    }.catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val exceptionToLog = firestoreError ?: (error as? Exception)
      if (exceptionToLog != null && auth.currentUser?.uid == uid) {
        handleFirestoreError(exceptionToLog, OperationType.LIST, "users/$uid")
      }
      val root = firestoreError ?: error
      emit(CloudSyncSummaryState.Error(root.localizedMessage ?: "Failed to observe cloud sync status"))
    }
    emitAll(combinedFlow)
  }

  /** Result of asking Credential Manager for a Google ID token. */
  sealed interface GoogleIdTokenResult {
    data class Token(val idToken: String) : GoogleIdTokenResult
    data object Cancelled : GoogleIdTokenResult
    data class Failure(val message: String) : GoogleIdTokenResult
  }

  /** Shows the Google account chooser and returns an ID token for Firebase Auth. */
  suspend fun requestGoogleIdToken(context: Context): GoogleIdTokenResult {
    val activity = context as? Activity
      ?: return GoogleIdTokenResult.Failure("Activity context is required for Google Sign-In.")
    val clientId = try {
      val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
      if (resId != 0) context.getString(resId) else ""
    } catch (_: Exception) {
      ""
    }
    if (clientId.isBlank()) {
      return GoogleIdTokenResult.Failure("Google Sign-In configuration missing.")
    }
    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(signInOption)
      .build()
    return try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        GoogleIdTokenResult.Token(GoogleIdTokenCredential.createFrom(cred.data).idToken)
      } else {
        GoogleIdTokenResult.Failure("Unexpected credential type.")
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
      GoogleIdTokenResult.Cancelled
    } catch (e: NoCredentialException) {
      Log.w("Auth", "No Google account available for sign-in", e)
      GoogleIdTokenResult.Failure("No Google account found on this device. Add one in Android Settings › Accounts.")
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      GoogleIdTokenResult.Failure(e.localizedMessage ?: "Google Sign-In failed")
    }
  }

  suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
    if (!availability.isConfigured) return GoogleSignInOutcome.Failure(notConfiguredMessage())
    return when (val token = requestGoogleIdToken(context)) {
      GoogleIdTokenResult.Cancelled -> GoogleSignInOutcome.Cancelled
      is GoogleIdTokenResult.Failure -> GoogleSignInOutcome.Failure(token.message)
      is GoogleIdTokenResult.Token -> try {
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token.idToken, null)).await()
        val user = result.user
        if (user != null) {
          GoogleSignInOutcome.Success(user)
        } else {
          GoogleSignInOutcome.Failure("Google sign-in returned no user.")
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("Auth", "Firebase sign-in failed", e)
        GoogleSignInOutcome.Failure(e.localizedMessage ?: "Google Sign-In failed")
      }
    }
  }

  suspend fun signOut(context: Context) {
    if (!availability.isConfigured) return
    withContext(NonCancellable) {
      try {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        auth.signOut()
      }
    }
  }

  suspend fun getLocalEntityCounts(): Pair<Int, Int> {
    val vCount = database.vehicleDao().observeAllVehicles().first().size
    val rCount = database.maintenanceDao().getAllSchedules().size +
      database.maintenanceDao().getAllRecords().size +
      database.fuelDao().getAll().size +
      database.expenseDao().getAll().size +
      database.repairDao().getAll().size +
      database.tireDao().getAll().size +
      database.documentDao().getAll().size +
      database.reminderDao().getAll().size +
      database.tripDao().getAll().size +
      database.checklistDao().getAll().size +
      database.roadsideIncidentDao().getAll().size +
      database.parkingSpotDao().getAll().size +
      database.evChargingDao().getAll().size +
      database.seasonalPrepDao().getAll().size +
      database.expenseBudgetDao().getAll().size +
      database.workshopDao().getAll().size +
      database.partWarrantyDao().getAll().size +
      database.trafficFineDao().getAll().size +
      database.inspectionReportDao().getAll().size +
      database.vehicleTechSpecDao().getAll().size
    return vCount to rCount
  }

  suspend fun pushToCloud(): Result<CloudSyncTransferResult> {
    if (!availability.isConfigured) return Result.failure(FirebaseNotConfiguredException(notConfiguredMessage()))
    var activePath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val user = auth.currentUser!!
      val userDocRef = firestore.collection("users").document(uid)
      val vehiclesCol = userDocRef.collection("synced_vehicles")
      val recordsCol = userDocRef.collection("synced_records")

      val localVehicles = database.vehicleDao().observeAllVehicles().first()
      val vehicleSyncIds = localVehicles.associate { it.id to vehicleDocId(it.id) }

      val recordDocs = buildList {
        database.maintenanceDao().getAllSchedules().forEach { s ->
          val vSync = vehicleSyncIds[s.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "schedule_${s.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "schedule",
              title = s.customTitle.ifBlank { s.itemType }.take(200),
              timestampMillis = s.updatedAt.coerceAtLeast(0L),
              payload = cleanPayload(
                "itemType" to s.itemType,
                "customTitle" to s.customTitle,
                "intervalKm" to s.intervalKm,
                "intervalDays" to s.intervalDays,
                "lastServiceDateMillis" to s.lastServiceDateMillis,
                "lastServiceOdometerKm" to s.lastServiceOdometerKm,
                "nextServiceDateMillis" to s.nextServiceDateMillis,
                "nextServiceMileageKm" to s.nextServiceMileageKm,
                "intervalSourceNote" to s.intervalSourceNote,
                "updatedAt" to s.updatedAt,
              ),
            ),
          )
        }
        database.maintenanceDao().getAllRecords().forEach { m ->
          val vSync = vehicleSyncIds[m.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "maintenance_${m.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "maintenance",
              title = m.customTitle.ifBlank { m.itemType }.take(200),
              timestampMillis = m.serviceDateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "itemType" to m.itemType,
                "customTitle" to m.customTitle,
                "serviceDateMillis" to m.serviceDateMillis,
                "odometerKm" to m.odometerKm,
                "nextServiceDateMillis" to m.nextServiceDateMillis,
                "nextServiceMileageKm" to m.nextServiceMileageKm,
                "cost" to m.cost,
                "currency" to m.currency,
                "workshop" to m.workshop,
                "partsUsed" to m.partsUsed,
                "notes" to m.notes,
                "createdAt" to m.createdAt,
              ),
            ),
          )
        }
        database.fuelDao().getAll().forEach { f ->
          val vSync = vehicleSyncIds[f.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "fuel_${f.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "fuel",
              title = f.station.ifBlank { "Fuel" }.take(200),
              timestampMillis = f.dateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "dateMillis" to f.dateMillis,
                "odometerKm" to f.odometerKm,
                "liters" to f.liters,
                "pricePerLiter" to f.pricePerLiter,
                "totalAmount" to f.totalAmount,
                "currency" to f.currency,
                "station" to f.station,
                "isFullTank" to f.isFullTank,
                "notes" to f.notes,
                "createdAt" to f.createdAt,
              ),
            ),
          )
        }
        database.expenseDao().getAll().forEach { e ->
          val vSync = vehicleSyncIds[e.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "expense_${e.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "expense",
              title = e.title.take(200),
              timestampMillis = e.dateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "category" to e.category,
                "title" to e.title,
                "amount" to e.amount,
                "currency" to e.currency,
                "dateMillis" to e.dateMillis,
                "odometerKm" to e.odometerKm,
                "vendor" to e.vendor,
                "notes" to e.notes,
                "createdAt" to e.createdAt,
              ),
            ),
          )
        }
        database.repairDao().getAll().forEach { r ->
          val vSync = vehicleSyncIds[r.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "repair_${r.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "repair",
              title = r.problemDescription.take(200),
              timestampMillis = r.dateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "dateMillis" to r.dateMillis,
                "odometerKm" to r.odometerKm,
                "systemCategory" to r.systemCategory,
                "problemDescription" to r.problemDescription,
                "symptoms" to r.symptoms,
                "suspectedCause" to r.suspectedCause,
                "confirmedDiagnosis" to r.confirmedDiagnosis,
                "repairPerformed" to r.repairPerformed,
                "replacedParts" to r.replacedParts,
                "laborCost" to r.laborCost,
                "partsCost" to r.partsCost,
                "currency" to r.currency,
                "workshop" to r.workshop,
                "warrantyUntilMillis" to r.warrantyUntilMillis,
                "warrantyNotes" to r.warrantyNotes,
                "createdAt" to r.createdAt,
              ),
            ),
          )
        }
        database.tireDao().getAll().forEach { t ->
          val vSync = vehicleSyncIds[t.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "tire_${t.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "tire",
              title = listOf(t.brand, t.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { t.actionType }.take(200),
              timestampMillis = t.dateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "actionType" to t.actionType,
                "positionLabel" to t.positionLabel,
                "brand" to t.brand,
                "model" to t.model,
                "size" to t.size,
                "dotCode" to t.dotCode,
                "dateMillis" to t.dateMillis,
                "odometerKm" to t.odometerKm,
                "treadDepthMm" to t.treadDepthMm,
                "pressurePsi" to t.pressurePsi,
                "conditionStatus" to t.conditionStatus,
                "cost" to t.cost,
                "currency" to t.currency,
                "workshop" to t.workshop,
                "notes" to t.notes,
                "createdAt" to t.createdAt,
              ),
            ),
          )
        }
        database.documentDao().getAll().forEach { d ->
          val vSync = vehicleSyncIds[d.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "document_${d.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "document",
              title = d.title.take(200),
              timestampMillis = d.updatedAt.coerceAtLeast(0L),
              payload = cleanPayload(
                "category" to d.category,
                "title" to d.title,
                "documentNumber" to d.documentNumber,
                "issuer" to d.issuer,
                "issueDateMillis" to d.issueDateMillis,
                "expiryDateMillis" to d.expiryDateMillis,
                "notes" to d.notes,
                "createdAt" to d.createdAt,
                "updatedAt" to d.updatedAt,
              ),
            ),
          )
        }
        database.reminderDao().getAll().forEach { rem ->
          val vSync = vehicleSyncIds[rem.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "reminder_${rem.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "reminder",
              title = rem.title.take(200),
              timestampMillis = rem.updatedAt.coerceAtLeast(0L),
              payload = cleanPayload(
                "type" to rem.type,
                "title" to rem.title,
                "description" to rem.description,
                "dueDateMillis" to rem.dueDateMillis,
                "dueOdometerKm" to rem.dueOdometerKm,
                "repeatIntervalDays" to rem.repeatIntervalDays,
                "repeatIntervalKm" to rem.repeatIntervalKm,
                "status" to rem.status,
                "snoozedUntilMillis" to rem.snoozedUntilMillis,
                "createdAt" to rem.createdAt,
                "updatedAt" to rem.updatedAt,
              ),
            ),
          )
        }
        database.tripDao().getAll().forEach { tr ->
          val vSync = vehicleSyncIds[tr.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "trip_${tr.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "trip",
              title = tr.title.take(200),
              timestampMillis = tr.startDateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "title" to tr.title,
                "tripType" to tr.tripType,
                "startDateMillis" to tr.startDateMillis,
                "endDateMillis" to tr.endDateMillis,
                "startOdometerKm" to tr.startOdometerKm,
                "endOdometerKm" to tr.endOdometerKm,
                "distanceKm" to tr.distanceKm,
                "fuelUsedLiters" to tr.fuelUsedLiters,
                "extraCosts" to tr.extraCosts,
                "currency" to tr.currency,
                "notes" to tr.notes,
                "createdAt" to tr.createdAt,
              ),
            ),
          )
        }
        database.checklistDao().getAll().forEach { cr ->
          val vSync = vehicleSyncIds[cr.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "checklist_${cr.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "checklist",
              title = "Checklist (${cr.totalCount})".take(200),
              timestampMillis = cr.completedAtMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "completedAtMillis" to cr.completedAtMillis,
                "odometerKm" to cr.odometerKm,
                "checkedKeysCsv" to cr.checkedKeysCsv,
                "totalCount" to cr.totalCount,
                "notes" to cr.notes,
              ),
            ),
          )
        }
        database.roadsideIncidentDao().getAll().forEach { inc ->
          val vSync = vehicleSyncIds[inc.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "incident_${inc.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "incident",
              title = inc.title.take(200),
              timestampMillis = inc.dateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "dateMillis" to inc.dateMillis,
                "title" to inc.title,
                "locationNote" to inc.locationNote,
                "otherPartyOrTow" to inc.otherPartyOrTow,
                "severity" to inc.severity,
                "notes" to inc.notes,
                "createdAt" to inc.createdAt,
              ),
            ),
          )
        }
        database.parkingSpotDao().getAll().forEach { p ->
          val vSync = vehicleSyncIds[p.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "parking_${p.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "parking",
              title = p.zoneOrFloor.ifBlank { "Parking" }.take(200),
              timestampMillis = p.parkedAtMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "parkedAtMillis" to p.parkedAtMillis,
                "latitude" to p.latitude,
                "longitude" to p.longitude,
                "zoneOrFloor" to p.zoneOrFloor,
                "meterExpiresAtMillis" to p.meterExpiresAtMillis,
                "reminderSent" to p.reminderSent,
                "notes" to p.notes,
              ),
            ),
          )
        }
        database.evChargingDao().getAll().forEach { ev ->
          val vSync = vehicleSyncIds[ev.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "ev_charging_${ev.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "ev_charging",
              title = ev.stationName.ifBlank { "EV Charge" }.take(200),
              timestampMillis = ev.dateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "dateMillis" to ev.dateMillis,
                "odometerKm" to ev.odometerKm,
                "chargerType" to ev.chargerType,
                "energyKwh" to ev.energyKwh,
                "pricePerKwh" to ev.pricePerKwh,
                "totalCost" to ev.totalCost,
                "currency" to ev.currency,
                "startSocPercent" to ev.startSocPercent,
                "endSocPercent" to ev.endSocPercent,
                "stationName" to ev.stationName,
                "notes" to ev.notes,
                "createdAt" to ev.createdAt,
              ),
            ),
          )
        }
        database.seasonalPrepDao().getAll().forEach { sp ->
          val vSync = vehicleSyncIds[sp.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "seasonal_prep_${sp.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "seasonal_prep",
              title = "${sp.season} ${sp.seasonYear}".take(200),
              timestampMillis = sp.updatedAtMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "season" to sp.season,
                "seasonYear" to sp.seasonYear,
                "checkedKeysCsv" to sp.checkedKeysCsv,
                "updatedAtMillis" to sp.updatedAtMillis,
              ),
            ),
          )
        }
        database.expenseBudgetDao().getAll().forEach { b ->
          val vSync = b.vehicleId?.let { vehicleSyncIds[it] } ?: "global"
          if (b.vehicleId != null && !vehicleSyncIds.containsKey(b.vehicleId)) return@forEach
          add(
            SyncedRecordDoc(
              id = "budget_${b.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "budget",
              title = "${b.period} ${b.category ?: "all"}".take(200),
              timestampMillis = b.updatedAt.coerceAtLeast(0L),
              payload = cleanPayload(
                "category" to b.category,
                "period" to b.period,
                "limitAmount" to b.limitAmount,
                "currency" to b.currency,
                "alertAt80Percent" to b.alertAt80Percent,
                "alertAt100Percent" to b.alertAt100Percent,
                "updatedAt" to b.updatedAt,
              ),
            ),
          )
        }
        database.workshopDao().getAll().forEach { w ->
          add(
            SyncedRecordDoc(
              id = "workshop_${w.id}",
              userId = uid,
              vehicleSyncId = "global",
              recordType = "workshop",
              title = w.name.take(200),
              timestampMillis = w.updatedAt.coerceAtLeast(0L),
              payload = cleanPayload(
                "name" to w.name,
                "specialty" to w.specialty,
                "phone" to w.phone,
                "address" to w.address,
                "rating" to w.rating,
                "isFavorite" to w.isFavorite,
                "notes" to w.notes,
                "updatedAt" to w.updatedAt,
              ),
            ),
          )
        }
        database.partWarrantyDao().getAll().forEach { pw ->
          val vSync = vehicleSyncIds[pw.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "part_warranty_${pw.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "part_warranty",
              title = pw.partName.take(200),
              timestampMillis = pw.installedAtMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "partName" to pw.partName,
                "brand" to pw.brand,
                "workshopName" to pw.workshopName,
                "installedAtMillis" to pw.installedAtMillis,
                "installedOdometerKm" to pw.installedOdometerKm,
                "warrantyMonths" to pw.warrantyMonths,
                "warrantyKm" to pw.warrantyKm,
                "expiresAtMillis" to pw.expiresAtMillis,
                "expiresOdometerKm" to pw.expiresOdometerKm,
                "cost" to pw.cost,
                "currency" to pw.currency,
                "notes" to pw.notes,
                "createdAt" to pw.createdAt,
              ),
            ),
          )
        }
        database.trafficFineDao().getAll().forEach { fc ->
          val vSync = vehicleSyncIds[fc.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "fine_claim_${fc.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "fine_claim",
              title = fc.title.take(200),
              timestampMillis = fc.issueDateMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "recordType" to fc.recordType,
                "title" to fc.title,
                "referenceNumber" to fc.referenceNumber,
                "issueDateMillis" to fc.issueDateMillis,
                "dueDateMillis" to fc.dueDateMillis,
                "amount" to fc.amount,
                "currency" to fc.currency,
                "penaltyPoints" to fc.penaltyPoints,
                "status" to fc.status,
                "authorityOrInsurer" to fc.authorityOrInsurer,
                "notes" to fc.notes,
                "createdAt" to fc.createdAt,
                "updatedAt" to fc.updatedAt,
              ),
            ),
          )
        }
        database.inspectionReportDao().getAll().forEach { ir ->
          val vSync = vehicleSyncIds[ir.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "inspection_report_${ir.id}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "inspection_report",
              title = ir.title.take(200),
              timestampMillis = ir.inspectedAtMillis.coerceAtLeast(0L),
              payload = cleanPayload(
                "title" to ir.title,
                "inspectorOrSeller" to ir.inspectorOrSeller,
                "inspectedAtMillis" to ir.inspectedAtMillis,
                "odometerKm" to ir.odometerKm,
                "itemStatusesJson" to ir.itemStatusesJson,
                "scorePercent" to ir.scorePercent,
                "notes" to ir.notes,
                "createdAt" to ir.createdAt,
              ),
            ),
          )
        }
        database.vehicleTechSpecDao().getAll().forEach { sp ->
          val vSync = vehicleSyncIds[sp.vehicleId] ?: return@forEach
          add(
            SyncedRecordDoc(
              id = "vehicle_spec_${sp.vehicleId}",
              userId = uid,
              vehicleSyncId = vSync,
              recordType = "vehicle_spec",
              title = "Technical Specs".take(200),
              timestampMillis = sp.updatedAt.coerceAtLeast(0L),
              payload = cleanPayload(
                "oilViscosity" to sp.oilViscosity,
                "oilCapacityLiters" to sp.oilCapacityLiters,
                "coolantSpec" to sp.coolantSpec,
                "brakeFluidSpec" to sp.brakeFluidSpec,
                "tirePressureFrontPsi" to sp.tirePressureFrontPsi,
                "tirePressureRearPsi" to sp.tirePressureRearPsi,
                "wheelBoltPattern" to sp.wheelBoltPattern,
                "wiperSizes" to sp.wiperSizes,
                "headlightBulb" to sp.headlightBulb,
                "batterySpec" to sp.batterySpec,
                "sparkPlugCode" to sp.sparkPlugCode,
                "filterCodes" to sp.filterCodes,
                "notes" to sp.notes,
                "updatedAt" to sp.updatedAt,
              ),
            ),
          )
        }
      }

      activePath = vehiclesCol.path
      val existingVehicleIds = vehiclesCol.get().await().documents.map { it.id }.toSet()
      activePath = recordsCol.path
      val existingRecordIds = recordsCol.get().await().documents.map { it.id }.toSet()
      activePath = userDocRef.path
      val profileExists = userDocRef.get().await().exists()

      val vehicleDocs = localVehicles.map { v ->
        SyncedVehicleDoc(
          id = vehicleDocId(v.id),
          userId = uid,
          localVehicleId = v.id,
          manufacturer = v.manufacturer,
          model = v.model,
          modelYear = v.modelYear,
          assemblyCountry = v.assemblyCountry,
          trim = v.trim,
          vin = v.vin,
          registrationPlate = v.registrationPlate,
          engineType = v.engineType,
          engineCapacityCc = v.engineCapacityCc,
          fuelType = v.fuelType,
          transmission = v.transmission,
          currentOdometerKm = v.currentOdometerKm,
          odometerUpdatedAt = v.odometerUpdatedAt,
          purchaseDateMillis = v.purchaseDateMillis,
          purchasePrice = v.purchasePrice,
          currency = v.currency,
          archived = v.isArchived,
          primaryVehicle = v.isPrimary,
          notes = v.notes,
        )
      }

      val targetVehicleIds = vehicleDocs.map { it.id }.toSet()
      val targetRecordIds = recordDocs.map { it.id }.toSet()

      val ops = mutableListOf<BatchWriteOp>()
      val profileDoc = UserSyncProfileDoc(
        id = uid,
        userId = uid,
        email = user.email.orEmpty(),
        displayName = user.displayName.orEmpty(),
        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        vehicleCount = vehicleDocs.size,
        recordCount = recordDocs.size,
        schemaVersion = 6,
      )
      if (profileExists) {
        ops += BatchWriteOp.Update(userDocRef, profileDoc.toUpdateMap())
      } else {
        ops += BatchWriteOp.Set(userDocRef, profileDoc.toCreateMap())
      }

      for (vDoc in vehicleDocs) {
        val ref = vehiclesCol.document(vDoc.id)
        if (vDoc.id in existingVehicleIds) {
          ops += BatchWriteOp.Update(ref, vDoc.toUpdateMap())
        } else {
          ops += BatchWriteOp.Set(ref, vDoc.toCreateMap())
        }
      }
      for (staleVehId in existingVehicleIds - targetVehicleIds) {
        ops += BatchWriteOp.Delete(vehiclesCol.document(staleVehId))
      }

      for (rDoc in recordDocs) {
        val ref = recordsCol.document(rDoc.id)
        if (rDoc.id in existingRecordIds) {
          ops += BatchWriteOp.Update(ref, rDoc.toUpdateMap())
        } else {
          ops += BatchWriteOp.Set(ref, rDoc.toCreateMap())
        }
      }
      for (staleRecId in existingRecordIds - targetRecordIds) {
        ops += BatchWriteOp.Delete(recordsCol.document(staleRecId))
      }

      for (chunk in ops.chunked(400)) {
        val batch = firestore.batch()
        for (op in chunk) {
          when (op) {
            is BatchWriteOp.Set -> batch.set(op.ref, op.data)
            is BatchWriteOp.Update -> batch.update(op.ref, op.data)
            is BatchWriteOp.Delete -> batch.delete(op.ref)
          }
        }
        batch.commit().await()
      }

      Result.success(
        CloudSyncTransferResult(
          vehicleCount = vehicleDocs.size,
          recordCount = recordDocs.size,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, activePath)
      Result.failure(e)
    }
  }

  suspend fun pullFromCloud(): Result<CloudSyncTransferResult> {
    if (!availability.isConfigured) return Result.failure(FirebaseNotConfiguredException(notConfiguredMessage()))
    var activePath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val userDocRef = firestore.collection("users").document(uid)
      activePath = "${userDocRef.path}/synced_vehicles"
      val vehicleSnapshots = userDocRef.collection("synced_vehicles").get().await()
      activePath = "${userDocRef.path}/synced_records"
      val recordSnapshots = userDocRef.collection("synced_records").get().await()

      val cloudVehicles = vehicleSnapshots.documents.mapNotNull { snap ->
        snap.toObject(SyncedVehicleDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      val cloudRecords = recordSnapshots.documents.mapNotNull { snap ->
        snap.toObject(SyncedRecordDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

      if (cloudVehicles.isEmpty() && cloudRecords.isEmpty()) {
        return Result.success(CloudSyncTransferResult(vehicleCount = 0, recordCount = 0))
      }

      var restoredRecordsCount = 0
      database.withTransaction {
        val existingVehicles = database.vehicleDao().observeAllVehicles().first()
        val idMap = mutableMapOf<String, Long>()

        for (cv in cloudVehicles) {
          val match = existingVehicles.firstOrNull { local ->
            (cv.vin.isNotBlank() && local.vin.equals(cv.vin, ignoreCase = true)) ||
              (local.manufacturer.equals(cv.manufacturer, ignoreCase = true) &&
                local.model.equals(cv.model, ignoreCase = true) &&
                local.registrationPlate.equals(cv.registrationPlate, ignoreCase = true))
          }
          if (match != null) {
            idMap[cv.id] = match.id
            if (cv.currentOdometerKm > match.currentOdometerKm) {
              database.vehicleDao().updateOdometer(match.id, cv.currentOdometerKm, cv.odometerUpdatedAt)
            }
          } else {
            val newId = database.vehicleDao().insertVehicle(
              VehicleEntity(
                id = 0L,
                manufacturer = cv.manufacturer,
                model = cv.model,
                modelYear = cv.modelYear,
                assemblyCountry = cv.assemblyCountry,
                trim = cv.trim,
                vin = cv.vin,
                registrationPlate = cv.registrationPlate,
                engineType = cv.engineType,
                engineCapacityCc = cv.engineCapacityCc,
                fuelType = cv.fuelType,
                transmission = cv.transmission,
                currentOdometerKm = cv.currentOdometerKm,
                odometerUpdatedAt = cv.odometerUpdatedAt,
                purchaseDateMillis = cv.purchaseDateMillis,
                purchasePrice = cv.purchasePrice,
                currency = cv.currency,
                imagePath = null,
                isArchived = cv.archived,
                isPrimary = cv.primaryVehicle,
                notes = cv.notes,
                createdAt = cv.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                updatedAt = cv.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
              ),
            )
            idMap[cv.id] = newId
          }
        }

        val existingSchedules = database.maintenanceDao().getAllSchedules()
        val existingMaint = database.maintenanceDao().getAllRecords()
        val existingFuel = database.fuelDao().getAll()
        val existingExpenses = database.expenseDao().getAll()
        val existingRepairs = database.repairDao().getAll()
        val existingTires = database.tireDao().getAll()
        val existingDocs = database.documentDao().getAll()
        val existingReminders = database.reminderDao().getAll()
        val existingTrips = database.tripDao().getAll()
        val existingChecklists = database.checklistDao().getAll()
        val existingIncidents = database.roadsideIncidentDao().getAll()
        val existingParking = database.parkingSpotDao().getAll()
        val existingEv = database.evChargingDao().getAll()
        val existingSeasonal = database.seasonalPrepDao().getAll()
        val existingBudgets = database.expenseBudgetDao().getAll()
        val existingWorkshops = database.workshopDao().getAll()
        val existingWarranties = database.partWarrantyDao().getAll()
        val existingFines = database.trafficFineDao().getAll()
        val existingInspections = database.inspectionReportDao().getAll()
        val existingSpecs = database.vehicleTechSpecDao().getAll()

        for (rec in cloudRecords) {
          val p = rec.payload
          val vid = if (rec.vehicleSyncId == "global") null else idMap[rec.vehicleSyncId]
          if (rec.recordType !in setOf("budget", "workshop") && vid == null) continue
          if (rec.vehicleSyncId != "global" && vid == null) continue

          when (rec.recordType) {
            "schedule" -> {
              val itemType = p.str("itemType") ?: continue
              val dup = existingSchedules.any { it.vehicleId == vid && it.itemType == itemType && it.customTitle == (p.str("customTitle") ?: "") }
              if (!dup) {
                database.maintenanceDao().upsertSchedule(
                  MaintenanceScheduleEntity(
                    vehicleId = vid!!,
                    itemType = itemType,
                    customTitle = p.str("customTitle").orEmpty(),
                    intervalKm = p.intOrNull("intervalKm"),
                    intervalDays = p.intOrNull("intervalDays"),
                    lastServiceDateMillis = p.longOrNull("lastServiceDateMillis"),
                    lastServiceOdometerKm = p.intOrNull("lastServiceOdometerKm"),
                    nextServiceDateMillis = p.longOrNull("nextServiceDateMillis"),
                    nextServiceMileageKm = p.intOrNull("nextServiceMileageKm"),
                    intervalSourceNote = p.str("intervalSourceNote") ?: "editable_general_guideline",
                    updatedAt = p.longOrNull("updatedAt") ?: System.currentTimeMillis(),
                  ),
                )
                restoredRecordsCount++
              }
            }
            "maintenance" -> {
              val dateMs = p.longOrNull("serviceDateMillis") ?: continue
              val odo = p.intOrNull("odometerKm") ?: 0
              val itemType = p.str("itemType") ?: "custom"
              val dup = existingMaint.any { it.vehicleId == vid && it.serviceDateMillis == dateMs && it.itemType == itemType && it.odometerKm == odo }
              if (!dup) {
                database.maintenanceDao().insertRecord(
                  MaintenanceRecordEntity(
                    vehicleId = vid!!,
                    itemType = itemType,
                    customTitle = p.str("customTitle").orEmpty(),
                    serviceDateMillis = dateMs,
                    odometerKm = odo,
                    nextServiceDateMillis = p.longOrNull("nextServiceDateMillis"),
                    nextServiceMileageKm = p.intOrNull("nextServiceMileageKm"),
                    cost = p.doubleOrNull("cost") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    workshop = p.str("workshop").orEmpty(),
                    partsUsed = p.str("partsUsed").orEmpty(),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "fuel" -> {
              val dateMs = p.longOrNull("dateMillis") ?: continue
              val odo = p.intOrNull("odometerKm") ?: 0
              val liters = p.doubleOrNull("liters") ?: 0.0
              val dup = existingFuel.any { it.vehicleId == vid && it.dateMillis == dateMs && it.odometerKm == odo && it.liters == liters }
              if (!dup) {
                database.fuelDao().insert(
                  FuelLogEntity(
                    vehicleId = vid!!,
                    dateMillis = dateMs,
                    odometerKm = odo,
                    liters = liters,
                    pricePerLiter = p.doubleOrNull("pricePerLiter") ?: 0.0,
                    totalAmount = p.doubleOrNull("totalAmount") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    station = p.str("station").orEmpty(),
                    isFullTank = p.boolOrDefault("isFullTank", true),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "expense" -> {
              val dateMs = p.longOrNull("dateMillis") ?: continue
              val title = p.str("title") ?: rec.title
              val amount = p.doubleOrNull("amount") ?: 0.0
              val dup = existingExpenses.any { it.vehicleId == vid && it.dateMillis == dateMs && it.title == title && it.amount == amount }
              if (!dup) {
                database.expenseDao().insert(
                  ExpenseRecordEntity(
                    vehicleId = vid!!,
                    category = p.str("category") ?: "other",
                    title = title,
                    amount = amount,
                    currency = p.str("currency") ?: "USD",
                    dateMillis = dateMs,
                    odometerKm = p.intOrNull("odometerKm"),
                    vendor = p.str("vendor").orEmpty(),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "repair" -> {
              val dateMs = p.longOrNull("dateMillis") ?: continue
              val desc = p.str("problemDescription") ?: rec.title
              val dup = existingRepairs.any { it.vehicleId == vid && it.dateMillis == dateMs && it.problemDescription == desc }
              if (!dup) {
                database.repairDao().insert(
                  RepairRecordEntity(
                    vehicleId = vid!!,
                    dateMillis = dateMs,
                    odometerKm = p.intOrNull("odometerKm") ?: 0,
                    systemCategory = p.str("systemCategory") ?: "other",
                    problemDescription = desc,
                    symptoms = p.str("symptoms").orEmpty(),
                    suspectedCause = p.str("suspectedCause").orEmpty(),
                    confirmedDiagnosis = p.str("confirmedDiagnosis").orEmpty(),
                    repairPerformed = p.str("repairPerformed").orEmpty(),
                    replacedParts = p.str("replacedParts").orEmpty(),
                    laborCost = p.doubleOrNull("laborCost") ?: 0.0,
                    partsCost = p.doubleOrNull("partsCost") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    workshop = p.str("workshop").orEmpty(),
                    warrantyUntilMillis = p.longOrNull("warrantyUntilMillis"),
                    warrantyNotes = p.str("warrantyNotes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "tire" -> {
              val dateMs = p.longOrNull("dateMillis") ?: continue
              val action = p.str("actionType") ?: "inspection"
              val odo = p.intOrNull("odometerKm") ?: 0
              val dup = existingTires.any { it.vehicleId == vid && it.dateMillis == dateMs && it.actionType == action && it.odometerKm == odo }
              if (!dup) {
                database.tireDao().insert(
                  TireRecordEntity(
                    vehicleId = vid!!,
                    actionType = action,
                    positionLabel = p.str("positionLabel").orEmpty(),
                    brand = p.str("brand").orEmpty(),
                    model = p.str("model").orEmpty(),
                    size = p.str("size").orEmpty(),
                    dotCode = p.str("dotCode").orEmpty(),
                    dateMillis = dateMs,
                    odometerKm = odo,
                    treadDepthMm = p.doubleOrNull("treadDepthMm"),
                    pressurePsi = p.doubleOrNull("pressurePsi"),
                    conditionStatus = p.str("conditionStatus") ?: "good",
                    cost = p.doubleOrNull("cost") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    workshop = p.str("workshop").orEmpty(),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "document" -> {
              val title = p.str("title") ?: rec.title
              val cat = p.str("category") ?: "other"
              val createdAt = p.longOrNull("createdAt") ?: rec.timestampMillis
              val dup = existingDocs.any { it.vehicleId == vid && it.category == cat && it.title == title && it.createdAt == createdAt }
              if (!dup) {
                database.documentDao().insert(
                  VehicleDocumentEntity(
                    vehicleId = vid!!,
                    category = cat,
                    title = title,
                    documentNumber = p.str("documentNumber").orEmpty(),
                    issuer = p.str("issuer").orEmpty(),
                    issueDateMillis = p.longOrNull("issueDateMillis"),
                    expiryDateMillis = p.longOrNull("expiryDateMillis"),
                    notes = p.str("notes").orEmpty(),
                    createdAt = createdAt,
                    updatedAt = p.longOrNull("updatedAt") ?: createdAt,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "reminder" -> {
              val title = p.str("title") ?: rec.title
              val createdAt = p.longOrNull("createdAt") ?: rec.timestampMillis
              val dup = existingReminders.any { it.vehicleId == vid && it.title == title && it.createdAt == createdAt }
              if (!dup) {
                database.reminderDao().insert(
                  ReminderEntity(
                    vehicleId = vid!!,
                    type = p.str("type") ?: "custom",
                    title = title,
                    description = p.str("description").orEmpty(),
                    dueDateMillis = p.longOrNull("dueDateMillis"),
                    dueOdometerKm = p.intOrNull("dueOdometerKm"),
                    repeatIntervalDays = p.intOrNull("repeatIntervalDays"),
                    repeatIntervalKm = p.intOrNull("repeatIntervalKm"),
                    status = p.str("status") ?: "active",
                    snoozedUntilMillis = p.longOrNull("snoozedUntilMillis"),
                    createdAt = createdAt,
                    updatedAt = p.longOrNull("updatedAt") ?: createdAt,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "trip" -> {
              val startMs = p.longOrNull("startDateMillis") ?: continue
              val title = p.str("title") ?: rec.title
              val dist = p.intOrNull("distanceKm") ?: 0
              val dup = existingTrips.any { it.vehicleId == vid && it.startDateMillis == startMs && it.title == title && it.distanceKm == dist }
              if (!dup) {
                database.tripDao().insert(
                  TripLogEntity(
                    vehicleId = vid!!,
                    title = title,
                    tripType = p.str("tripType") ?: "personal",
                    startDateMillis = startMs,
                    endDateMillis = p.longOrNull("endDateMillis"),
                    startOdometerKm = p.intOrNull("startOdometerKm"),
                    endOdometerKm = p.intOrNull("endOdometerKm"),
                    distanceKm = dist,
                    fuelUsedLiters = p.doubleOrNull("fuelUsedLiters"),
                    extraCosts = p.doubleOrNull("extraCosts") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: startMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "checklist" -> {
              val completedMs = p.longOrNull("completedAtMillis") ?: continue
              val dup = existingChecklists.any { it.vehicleId == vid && it.completedAtMillis == completedMs }
              if (!dup) {
                database.checklistDao().insert(
                  ChecklistRunEntity(
                    vehicleId = vid!!,
                    completedAtMillis = completedMs,
                    odometerKm = p.intOrNull("odometerKm") ?: 0,
                    checkedKeysCsv = p.str("checkedKeysCsv").orEmpty(),
                    totalCount = p.intOrNull("totalCount") ?: 0,
                    notes = p.str("notes").orEmpty(),
                  ),
                )
                restoredRecordsCount++
              }
            }
            "incident" -> {
              val dateMs = p.longOrNull("dateMillis") ?: continue
              val title = p.str("title") ?: rec.title
              val dup = existingIncidents.any { it.vehicleId == vid && it.dateMillis == dateMs && it.title == title }
              if (!dup) {
                database.roadsideIncidentDao().insert(
                  RoadsideIncidentEntity(
                    vehicleId = vid!!,
                    dateMillis = dateMs,
                    title = title,
                    locationNote = p.str("locationNote").orEmpty(),
                    otherPartyOrTow = p.str("otherPartyOrTow").orEmpty(),
                    severity = p.str("severity") ?: "minor",
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "parking" -> {
              val parkedMs = p.longOrNull("parkedAtMillis") ?: continue
              val dup = existingParking.any { it.vehicleId == vid && it.parkedAtMillis == parkedMs }
              if (!dup) {
                database.parkingSpotDao().insert(
                  ParkingSpotEntity(
                    vehicleId = vid!!,
                    parkedAtMillis = parkedMs,
                    latitude = p.doubleOrNull("latitude"),
                    longitude = p.doubleOrNull("longitude"),
                    zoneOrFloor = p.str("zoneOrFloor").orEmpty(),
                    meterExpiresAtMillis = p.longOrNull("meterExpiresAtMillis"),
                    reminderSent = p.boolOrDefault("reminderSent", false),
                    notes = p.str("notes").orEmpty(),
                  ),
                )
                restoredRecordsCount++
              }
            }
            "ev_charging" -> {
              val dateMs = p.longOrNull("dateMillis") ?: continue
              val kwh = p.doubleOrNull("energyKwh") ?: 0.0
              val dup = existingEv.any { it.vehicleId == vid && it.dateMillis == dateMs && it.energyKwh == kwh }
              if (!dup) {
                database.evChargingDao().insert(
                  EvChargingSessionEntity(
                    vehicleId = vid!!,
                    dateMillis = dateMs,
                    odometerKm = p.intOrNull("odometerKm") ?: 0,
                    chargerType = p.str("chargerType") ?: "ac_home",
                    energyKwh = kwh,
                    pricePerKwh = p.doubleOrNull("pricePerKwh") ?: 0.0,
                    totalCost = p.doubleOrNull("totalCost") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    startSocPercent = p.intOrNull("startSocPercent"),
                    endSocPercent = p.intOrNull("endSocPercent"),
                    stationName = p.str("stationName").orEmpty(),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: dateMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "seasonal_prep" -> {
              val season = p.str("season") ?: continue
              val year = p.intOrNull("seasonYear") ?: continue
              val dup = existingSeasonal.any { it.vehicleId == vid && it.season == season && it.seasonYear == year }
              if (!dup) {
                database.seasonalPrepDao().upsert(
                  SeasonalPrepEntity(
                    vehicleId = vid!!,
                    season = season,
                    seasonYear = year,
                    checkedKeysCsv = p.str("checkedKeysCsv").orEmpty(),
                    updatedAtMillis = p.longOrNull("updatedAtMillis") ?: System.currentTimeMillis(),
                  ),
                )
                restoredRecordsCount++
              }
            }
            "budget" -> {
              val period = p.str("period") ?: "monthly"
              val category = p.str("category")
              val limitAmount = p.doubleOrNull("limitAmount") ?: continue
              val dup = existingBudgets.any {
                it.vehicleId == vid && it.category == category && it.period == period && it.limitAmount == limitAmount
              }
              if (!dup) {
                database.expenseBudgetDao().upsert(
                  ExpenseBudgetEntity(
                    vehicleId = vid,
                    category = category,
                    period = period,
                    limitAmount = limitAmount,
                    currency = p.str("currency") ?: "USD",
                    alertAt80Percent = p.boolOrDefault("alertAt80Percent", true),
                    alertAt100Percent = p.boolOrDefault("alertAt100Percent", true),
                    updatedAt = p.longOrNull("updatedAt") ?: System.currentTimeMillis(),
                  ),
                )
                restoredRecordsCount++
              }
            }
            "workshop" -> {
              val name = p.str("name") ?: rec.title
              val phone = p.str("phone").orEmpty()
              val dup = existingWorkshops.any {
                it.name.equals(name, ignoreCase = true) && it.phone == phone
              }
              if (!dup) {
                database.workshopDao().upsert(
                  WorkshopEntity(
                    name = name,
                    specialty = p.str("specialty") ?: "general",
                    phone = phone,
                    address = p.str("address").orEmpty(),
                    rating = (p.intOrNull("rating") ?: 5).coerceIn(1, 5),
                    isFavorite = p.boolOrDefault("isFavorite", false),
                    notes = p.str("notes").orEmpty(),
                    updatedAt = p.longOrNull("updatedAt") ?: System.currentTimeMillis(),
                  ),
                )
                restoredRecordsCount++
              }
            }
            "part_warranty" -> {
              val partName = p.str("partName") ?: rec.title
              val installedMs = p.longOrNull("installedAtMillis") ?: continue
              val dup = existingWarranties.any {
                it.vehicleId == vid && it.partName.equals(partName, ignoreCase = true) && it.installedAtMillis == installedMs
              }
              if (!dup) {
                database.partWarrantyDao().upsert(
                  PartWarrantyEntity(
                    vehicleId = vid!!,
                    partName = partName,
                    brand = p.str("brand").orEmpty(),
                    workshopName = p.str("workshopName").orEmpty(),
                    installedAtMillis = installedMs,
                    installedOdometerKm = p.intOrNull("installedOdometerKm") ?: 0,
                    warrantyMonths = p.intOrNull("warrantyMonths"),
                    warrantyKm = p.intOrNull("warrantyKm"),
                    expiresAtMillis = p.longOrNull("expiresAtMillis"),
                    expiresOdometerKm = p.intOrNull("expiresOdometerKm"),
                    cost = p.doubleOrNull("cost") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: installedMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "fine_claim" -> {
              val title = p.str("title") ?: rec.title
              val issueMs = p.longOrNull("issueDateMillis") ?: continue
              val dup = existingFines.any {
                it.vehicleId == vid && it.title == title && it.issueDateMillis == issueMs
              }
              if (!dup) {
                database.trafficFineDao().upsert(
                  TrafficFineEntity(
                    vehicleId = vid!!,
                    recordType = p.str("recordType") ?: "traffic_fine",
                    title = title,
                    referenceNumber = p.str("referenceNumber").orEmpty(),
                    issueDateMillis = issueMs,
                    dueDateMillis = p.longOrNull("dueDateMillis"),
                    amount = p.doubleOrNull("amount") ?: 0.0,
                    currency = p.str("currency") ?: "USD",
                    penaltyPoints = p.intOrNull("penaltyPoints") ?: 0,
                    status = p.str("status") ?: "unpaid",
                    authorityOrInsurer = p.str("authorityOrInsurer").orEmpty(),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: issueMs,
                    updatedAt = p.longOrNull("updatedAt") ?: issueMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "inspection_report" -> {
              val title = p.str("title") ?: rec.title
              val inspectedMs = p.longOrNull("inspectedAtMillis") ?: continue
              val dup = existingInspections.any {
                it.vehicleId == vid && it.title == title && it.inspectedAtMillis == inspectedMs
              }
              if (!dup) {
                database.inspectionReportDao().upsert(
                  InspectionReportEntity(
                    vehicleId = vid!!,
                    title = title,
                    inspectorOrSeller = p.str("inspectorOrSeller").orEmpty(),
                    inspectedAtMillis = inspectedMs,
                    odometerKm = p.intOrNull("odometerKm") ?: 0,
                    itemStatusesJson = p.str("itemStatusesJson") ?: "{}",
                    scorePercent = (p.intOrNull("scorePercent") ?: 100).coerceIn(0, 100),
                    notes = p.str("notes").orEmpty(),
                    createdAt = p.longOrNull("createdAt") ?: inspectedMs,
                  ),
                )
                restoredRecordsCount++
              }
            }
            "vehicle_spec" -> {
              val dup = existingSpecs.any { it.vehicleId == vid }
              if (!dup) {
                database.vehicleTechSpecDao().upsert(
                  VehicleTechSpecEntity(
                    vehicleId = vid!!,
                    oilViscosity = p.str("oilViscosity").orEmpty(),
                    oilCapacityLiters = p.str("oilCapacityLiters").orEmpty(),
                    coolantSpec = p.str("coolantSpec").orEmpty(),
                    brakeFluidSpec = p.str("brakeFluidSpec").orEmpty(),
                    tirePressureFrontPsi = p.str("tirePressureFrontPsi").orEmpty(),
                    tirePressureRearPsi = p.str("tirePressureRearPsi").orEmpty(),
                    wheelBoltPattern = p.str("wheelBoltPattern").orEmpty(),
                    wiperSizes = p.str("wiperSizes").orEmpty(),
                    headlightBulb = p.str("headlightBulb").orEmpty(),
                    batterySpec = p.str("batterySpec").orEmpty(),
                    sparkPlugCode = p.str("sparkPlugCode").orEmpty(),
                    filterCodes = p.str("filterCodes").orEmpty(),
                    notes = p.str("notes").orEmpty(),
                    updatedAt = p.longOrNull("updatedAt") ?: rec.timestampMillis,
                  ),
                )
                restoredRecordsCount++
              }
            }
          }
        }
      }

      Result.success(
        CloudSyncTransferResult(
          vehicleCount = cloudVehicles.size,
          recordCount = restoredRecordsCount,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, activePath)
      Result.failure(e)
    }
  }

  private fun vehicleDocId(localVehicleId: Long): String = "veh_${localVehicleId.coerceAtLeast(0L)}"

  private fun cleanPayload(vararg entries: Pair<String, Any?>): Map<String, Any> {
    val map = linkedMapOf<String, Any>()
    for ((k, v) in entries) {
      if (v != null) {
        map[k] = when (v) {
          is String -> v.take(1000)
          else -> v
        }
      }
    }
    return map
  }

  private fun Map<String, Any>.str(key: String): String? = this[key] as? String
  private fun Map<String, Any>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()
  private fun Map<String, Any>.longOrNull(key: String): Long? = (this[key] as? Number)?.toLong()
  private fun Map<String, Any>.doubleOrNull(key: String): Double? = (this[key] as? Number)?.toDouble()
  private fun Map<String, Any>.boolOrDefault(key: String, default: Boolean): Boolean = (this[key] as? Boolean) ?: default

  private sealed interface BatchWriteOp {
    data class Set(val ref: com.google.firebase.firestore.DocumentReference, val data: Map<String, Any>) : BatchWriteOp
    data class Update(val ref: com.google.firebase.firestore.DocumentReference, val data: Map<String, Any>) : BatchWriteOp
    data class Delete(val ref: com.google.firebase.firestore.DocumentReference) : BatchWriteOp
  }

  private fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

    val currentUser = auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
      put("userId", currentUser?.uid)
      put("email", currentUser?.email)
      put("emailVerified", currentUser?.isEmailVerified)
      put("tenantId", currentUser?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
  }
}
