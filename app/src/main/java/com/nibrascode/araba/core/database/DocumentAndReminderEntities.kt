package com.nibrascode.araba.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderStatus
import com.nibrascode.araba.core.model.ReminderType
import com.nibrascode.araba.core.model.VehicleDocument
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "vehicle_documents",
  foreignKeys = [
    ForeignKey(
      entity = VehicleEntity::class,
      parentColumns = ["id"],
      childColumns = ["vehicleId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["vehicleId"]),
    Index(value = ["category"]),
    Index(value = ["expiryDateMillis"]),
  ],
)
data class VehicleDocumentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val category: String,
  val title: String,
  val documentNumber: String = "",
  val issuer: String = "",
  val issueDateMillis: Long? = null,
  val expiryDateMillis: Long? = null,
  val vaultFilePath: String? = null,
  val mimeType: String? = null,
  val originalFileName: String? = null,
  val isEncrypted: Boolean = false,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "reminders",
  foreignKeys = [
    ForeignKey(
      entity = VehicleEntity::class,
      parentColumns = ["id"],
      childColumns = ["vehicleId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["vehicleId"]),
    Index(value = ["status"]),
    Index(value = ["dueDateMillis"]),
  ],
)
data class ReminderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val type: String,
  val title: String,
  val description: String = "",
  val dueDateMillis: Long? = null,
  val dueOdometerKm: Int? = null,
  val repeatIntervalDays: Int? = null,
  val repeatIntervalKm: Int? = null,
  val status: String = ReminderStatus.ACTIVE.key,
  val snoozedUntilMillis: Long? = null,
  val linkedEntityType: String? = null,
  val linkedEntityId: Long? = null,
  val lastNotifiedMilestoneDays: Int? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

fun VehicleDocumentEntity.toDomain(): VehicleDocument = VehicleDocument(
  id = id,
  vehicleId = vehicleId,
  category = DocumentCategory.fromKey(category),
  title = title,
  documentNumber = documentNumber,
  issuer = issuer,
  issueDateMillis = issueDateMillis,
  expiryDateMillis = expiryDateMillis,
  vaultFilePath = vaultFilePath,
  mimeType = mimeType,
  originalFileName = originalFileName,
  isEncrypted = isEncrypted,
  notes = notes,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

fun VehicleDocument.toEntity(): VehicleDocumentEntity = VehicleDocumentEntity(
  id = id,
  vehicleId = vehicleId,
  category = category.key,
  title = title.trim(),
  documentNumber = documentNumber.trim(),
  issuer = issuer.trim(),
  issueDateMillis = issueDateMillis,
  expiryDateMillis = expiryDateMillis,
  vaultFilePath = vaultFilePath,
  mimeType = mimeType,
  originalFileName = originalFileName,
  isEncrypted = isEncrypted,
  notes = notes.trim(),
  createdAt = createdAt,
  updatedAt = updatedAt,
)

fun ReminderEntity.toDomain(): ReminderItem = ReminderItem(
  id = id,
  vehicleId = vehicleId,
  type = ReminderType.fromKey(type),
  title = title,
  description = description,
  dueDateMillis = dueDateMillis,
  dueOdometerKm = dueOdometerKm,
  repeatIntervalDays = repeatIntervalDays,
  repeatIntervalKm = repeatIntervalKm,
  status = ReminderStatus.fromKey(status),
  snoozedUntilMillis = snoozedUntilMillis,
  linkedEntityType = linkedEntityType,
  linkedEntityId = linkedEntityId,
  lastNotifiedMilestoneDays = lastNotifiedMilestoneDays,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

fun ReminderItem.toEntity(): ReminderEntity = ReminderEntity(
  id = id,
  vehicleId = vehicleId,
  type = type.key,
  title = title.trim(),
  description = description.trim(),
  dueDateMillis = dueDateMillis,
  dueOdometerKm = dueOdometerKm,
  repeatIntervalDays = repeatIntervalDays,
  repeatIntervalKm = repeatIntervalKm,
  status = status.key,
  snoozedUntilMillis = snoozedUntilMillis,
  linkedEntityType = linkedEntityType,
  linkedEntityId = linkedEntityId,
  lastNotifiedMilestoneDays = lastNotifiedMilestoneDays,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

@Dao
interface DocumentDao {
  @Query("SELECT * FROM vehicle_documents WHERE vehicleId = :vehicleId ORDER BY CASE WHEN expiryDateMillis IS NULL THEN 1 ELSE 0 END, expiryDateMillis ASC, updatedAt DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<VehicleDocumentEntity>>

  @Query("SELECT * FROM vehicle_documents ORDER BY updatedAt DESC")
  fun observeAll(): Flow<List<VehicleDocumentEntity>>

  @Query("SELECT * FROM vehicle_documents")
  suspend fun getAll(): List<VehicleDocumentEntity>

  @Query("SELECT * FROM vehicle_documents WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): VehicleDocumentEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: VehicleDocumentEntity): Long

  @Query("DELETE FROM vehicle_documents WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface ReminderDao {
  @Query("SELECT * FROM reminders WHERE vehicleId = :vehicleId ORDER BY CASE WHEN status = 'completed' THEN 1 ELSE 0 END, dueDateMillis ASC")
  fun observeForVehicle(vehicleId: Long): Flow<List<ReminderEntity>>

  @Query("SELECT * FROM reminders ORDER BY CASE WHEN status = 'completed' THEN 1 ELSE 0 END, dueDateMillis ASC")
  fun observeAll(): Flow<List<ReminderEntity>>

  @Query("SELECT * FROM reminders")
  suspend fun getAll(): List<ReminderEntity>

  @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): ReminderEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: ReminderEntity): Long

  @Update
  suspend fun update(entity: ReminderEntity)

  @Query("DELETE FROM reminders WHERE id = :id")
  suspend fun deleteById(id: Long)
}
