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
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "maintenance_schedules",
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
    Index(value = ["vehicleId", "itemType"]),
  ],
)
data class MaintenanceScheduleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val itemType: String,
  val customTitle: String = "",
  val intervalKm: Int? = null,
  val intervalDays: Int? = null,
  val lastServiceDateMillis: Long? = null,
  val lastServiceOdometerKm: Int? = null,
  val nextServiceDateMillis: Long? = null,
  val nextServiceMileageKm: Int? = null,
  val intervalSourceNote: String = "editable_general_guideline",
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "maintenance_records",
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
    Index(value = ["serviceDateMillis"]),
    Index(value = ["vehicleId", "itemType"]),
  ],
)
data class MaintenanceRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val itemType: String,
  val customTitle: String = "",
  val serviceDateMillis: Long,
  val odometerKm: Int,
  val nextServiceDateMillis: Long? = null,
  val nextServiceMileageKm: Int? = null,
  val cost: Double = 0.0,
  val currency: String = CurrencyCode.USD.code,
  val workshop: String = "",
  val partsUsed: String = "",
  val notes: String = "",
  val attachmentPath: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

fun MaintenanceScheduleEntity.toDomain(): MaintenanceSchedule = MaintenanceSchedule(
  id = id,
  vehicleId = vehicleId,
  itemType = MaintenanceItemType.fromKey(itemType),
  customTitle = customTitle,
  intervalKm = intervalKm,
  intervalDays = intervalDays,
  lastServiceDateMillis = lastServiceDateMillis,
  lastServiceOdometerKm = lastServiceOdometerKm,
  nextServiceDateMillis = nextServiceDateMillis,
  nextServiceMileageKm = nextServiceMileageKm,
  intervalSourceNote = intervalSourceNote,
  updatedAt = updatedAt,
)

fun MaintenanceSchedule.toEntity(): MaintenanceScheduleEntity = MaintenanceScheduleEntity(
  id = id,
  vehicleId = vehicleId,
  itemType = itemType.key,
  customTitle = customTitle.trim(),
  intervalKm = intervalKm,
  intervalDays = intervalDays,
  lastServiceDateMillis = lastServiceDateMillis,
  lastServiceOdometerKm = lastServiceOdometerKm,
  nextServiceDateMillis = nextServiceDateMillis,
  nextServiceMileageKm = nextServiceMileageKm,
  intervalSourceNote = intervalSourceNote,
  updatedAt = updatedAt,
)

fun MaintenanceRecordEntity.toDomain(): MaintenanceRecord = MaintenanceRecord(
  id = id,
  vehicleId = vehicleId,
  itemType = MaintenanceItemType.fromKey(itemType),
  customTitle = customTitle,
  serviceDateMillis = serviceDateMillis,
  odometerKm = odometerKm,
  nextServiceDateMillis = nextServiceDateMillis,
  nextServiceMileageKm = nextServiceMileageKm,
  cost = cost,
  currency = CurrencyCode.fromCode(currency),
  workshop = workshop,
  partsUsed = partsUsed,
  notes = notes,
  attachmentPath = attachmentPath,
  createdAt = createdAt,
)

fun MaintenanceRecord.toEntity(): MaintenanceRecordEntity = MaintenanceRecordEntity(
  id = id,
  vehicleId = vehicleId,
  itemType = itemType.key,
  customTitle = customTitle.trim(),
  serviceDateMillis = serviceDateMillis,
  odometerKm = odometerKm,
  nextServiceDateMillis = nextServiceDateMillis,
  nextServiceMileageKm = nextServiceMileageKm,
  cost = cost,
  currency = currency.code,
  workshop = workshop.trim(),
  partsUsed = partsUsed.trim(),
  notes = notes.trim(),
  attachmentPath = attachmentPath,
  createdAt = createdAt,
)

@Dao
interface MaintenanceDao {
  @Query("SELECT * FROM maintenance_schedules WHERE vehicleId = :vehicleId ORDER BY nextServiceDateMillis ASC, id ASC")
  fun observeSchedulesForVehicle(vehicleId: Long): Flow<List<MaintenanceScheduleEntity>>

  @Query("SELECT * FROM maintenance_schedules")
  fun observeAllSchedules(): Flow<List<MaintenanceScheduleEntity>>

  @Query("SELECT * FROM maintenance_schedules")
  suspend fun getAllSchedules(): List<MaintenanceScheduleEntity>

  @Query("SELECT * FROM maintenance_schedules WHERE vehicleId = :vehicleId")
  suspend fun getSchedulesForVehicle(vehicleId: Long): List<MaintenanceScheduleEntity>

  @Query("SELECT * FROM maintenance_schedules WHERE vehicleId = :vehicleId AND itemType = :itemType LIMIT 1")
  suspend fun getScheduleForItem(vehicleId: Long, itemType: String): MaintenanceScheduleEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSchedule(entity: MaintenanceScheduleEntity): Long

  @Query("DELETE FROM maintenance_schedules WHERE id = :id")
  suspend fun deleteSchedule(id: Long)

  @Query("SELECT * FROM maintenance_records WHERE vehicleId = :vehicleId ORDER BY serviceDateMillis DESC, odometerKm DESC")
  fun observeRecordsForVehicle(vehicleId: Long): Flow<List<MaintenanceRecordEntity>>

  @Query("SELECT * FROM maintenance_records ORDER BY serviceDateMillis DESC")
  fun observeAllRecords(): Flow<List<MaintenanceRecordEntity>>

  @Query("SELECT * FROM maintenance_records")
  suspend fun getAllRecords(): List<MaintenanceRecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRecord(entity: MaintenanceRecordEntity): Long

  @Update
  suspend fun updateRecord(entity: MaintenanceRecordEntity)

  @Query("DELETE FROM maintenance_records WHERE id = :id")
  suspend fun deleteRecord(id: Long)
}
