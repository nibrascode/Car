package com.nibrascode.araba.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class SharedGarageDoc(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val name: String = "",
  val primaryVehicleSummary: String = "",
  val inviteCode: String = "",
  val memberUids: List<String> = emptyList(),
  val memberNames: Map<String, String> = emptyMap(),
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
    put("ownerId", ownerId)
    put("name", name.trim().take(100))
    if (primaryVehicleSummary.isNotBlank()) {
      put("primaryVehicleSummary", primaryVehicleSummary.trim().take(150))
    }
    put("inviteCode", inviteCode.trim().uppercase().take(16))
    put("memberUids", memberUids)
    put("memberNames", memberNames)
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class GarageInviteDoc(
  @DocumentId val id: String = "",
  val garageId: String = "",
  val ownerId: String = "",
  val garageName: String = "",
  val createdAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = mapOf(
    "garageId" to garageId,
    "ownerId" to ownerId,
    "garageName" to garageName.trim().take(100),
    "createdAt" to FieldValue.serverTimestamp(),
  )
}

@Keep
@IgnoreExtraProperties
data class SharedLogDoc(
  @DocumentId val id: String = "",
  val garageId: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val memberUids: List<String> = emptyList(),
  val category: String = "note",
  val vehicleLabel: String = "",
  val title: String = "",
  val odometerKm: Int? = null,
  val amount: Double? = null,
  val currency: String = "USD",
  val notes: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
    put("garageId", garageId)
    put("authorId", authorId)
    put("authorName", authorName.trim().ifBlank { "Driver" }.take(100))
    put("memberUids", memberUids)
    put("category", category)
    if (vehicleLabel.isNotBlank()) put("vehicleLabel", vehicleLabel.trim().take(120))
    put("title", title.trim().take(200))
    if (odometerKm != null && odometerKm >= 0) put("odometerKm", odometerKm.coerceIn(0, 10_000_000))
    if (amount != null && amount >= 0.0) put("amount", amount.coerceIn(0.0, 10_000_000.0))
    put("currency", currency.ifBlank { "USD" }.take(10))
    if (notes.isNotBlank()) put("notes", notes.trim().take(1000))
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }.filterValues { it != null }.mapValues { it.value!! }
}
