package com.nibrascode.araba.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserSyncProfileDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val email: String = "",
  val displayName: String = "",
  val deviceName: String = "",
  val vehicleCount: Int = 0,
  val recordCount: Int = 0,
  val schemaVersion: Int = 5,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = mapOf(
    "userId" to userId,
    "email" to email.take(200),
    "displayName" to displayName.take(150),
    "deviceName" to deviceName.take(120),
    "vehicleCount" to vehicleCount.coerceIn(0, 500),
    "recordCount" to recordCount.coerceIn(0, 50000),
    "schemaVersion" to schemaVersion.coerceIn(1, 20),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
  )

  fun toUpdateMap(): Map<String, Any> = mapOf(
    "email" to email.take(200),
    "displayName" to displayName.take(150),
    "deviceName" to deviceName.take(120),
    "vehicleCount" to vehicleCount.coerceIn(0, 500),
    "recordCount" to recordCount.coerceIn(0, 50000),
    "schemaVersion" to schemaVersion.coerceIn(1, 20),
    "updatedAt" to FieldValue.serverTimestamp(),
  )
}

@Keep
@IgnoreExtraProperties
data class SyncedVehicleDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val localVehicleId: Long = 0L,
  val manufacturer: String = "",
  val model: String = "",
  val modelYear: Int = 2020,
  val assemblyCountry: String = "",
  val trim: String = "",
  val vin: String = "",
  val registrationPlate: String = "",
  val engineType: String = "",
  val engineCapacityCc: Int? = null,
  val fuelType: String = "petrol",
  val transmission: String = "automatic",
  val currentOdometerKm: Int = 0,
  val odometerUpdatedAt: Long = 0L,
  val purchaseDateMillis: Long? = null,
  val purchasePrice: Double? = null,
  val currency: String = "USD",
  val archived: Boolean = false,
  val primaryVehicle: Boolean = false,
  val notes: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
    put("userId", userId)
    put("localVehicleId", localVehicleId.coerceAtLeast(0L))
    put("manufacturer", manufacturer.ifBlank { "Vehicle" }.take(100))
    put("model", model.ifBlank { "Model" }.take(100))
    put("modelYear", modelYear.coerceIn(1900, 2100))
    if (assemblyCountry.isNotBlank()) put("assemblyCountry", assemblyCountry.take(80))
    if (trim.isNotBlank()) put("trim", trim.take(100))
    if (vin.isNotBlank()) put("vin", vin.take(64))
    put("registrationPlate", registrationPlate.ifBlank { "N/A" }.take(40))
    if (engineType.isNotBlank()) put("engineType", engineType.take(100))
    if (engineCapacityCc != null && engineCapacityCc >= 0) put("engineCapacityCc", engineCapacityCc.coerceIn(0, 25000))
    put("fuelType", fuelType.ifBlank { "petrol" }.take(40))
    put("transmission", transmission.ifBlank { "automatic" }.take(40))
    put("currentOdometerKm", currentOdometerKm.coerceIn(0, 10_000_000))
    put("odometerUpdatedAt", odometerUpdatedAt.coerceAtLeast(0L))
    if (purchaseDateMillis != null) put("purchaseDateMillis", purchaseDateMillis)
    if (purchasePrice != null && purchasePrice >= 0.0) put("purchasePrice", purchasePrice)
    put("currency", currency.ifBlank { "USD" }.take(10))
    put("archived", archived)
    put("primaryVehicle", primaryVehicle)
    if (notes.isNotBlank()) put("notes", notes.take(1000))
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }.filterValues { it != null }.mapValues { it.value!! }

  fun toUpdateMap(): Map<String, Any> = toCreateMap()
    .filterKeys { it != "userId" && it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class SyncedRecordDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val vehicleSyncId: String = "global",
  val recordType: String = "",
  val title: String = "",
  val timestampMillis: Long = 0L,
  val payload: Map<String, Any> = emptyMap(),
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = mapOf(
    "userId" to userId,
    "vehicleSyncId" to vehicleSyncId.take(128),
    "recordType" to recordType,
    "title" to title.take(200),
    "timestampMillis" to timestampMillis.coerceAtLeast(0L),
    "payload" to payload,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
  )

  fun toUpdateMap(): Map<String, Any> = mapOf(
    "vehicleSyncId" to vehicleSyncId.take(128),
    "recordType" to recordType,
    "title" to title.take(200),
    "timestampMillis" to timestampMillis.coerceAtLeast(0L),
    "payload" to payload,
    "updatedAt" to FieldValue.serverTimestamp(),
  )
}
