package com.nibrascode.araba.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "repair_records",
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
    Index(value = ["dateMillis"]),
    Index(value = ["systemCategory"]),
  ],
)
data class RepairRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val dateMillis: Long,
  val odometerKm: Int,
  val systemCategory: String = MaintenanceGroup.ENGINE.key,
  val problemDescription: String,
  val symptoms: String = "",
  val suspectedCause: String = "",
  val confirmedDiagnosis: String = "",
  val repairPerformed: String = "",
  val replacedParts: String = "",
  val laborCost: Double = 0.0,
  val partsCost: Double = 0.0,
  val currency: String = CurrencyCode.USD.code,
  val workshop: String = "",
  val warrantyUntilMillis: Long? = null,
  val warrantyNotes: String = "",
  val attachmentPath: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "tire_records",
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
    Index(value = ["dateMillis"]),
  ],
)
data class TireRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val actionType: String,
  val positionLabel: String = "",
  val brand: String = "",
  val model: String = "",
  val size: String = "",
  val dotCode: String = "",
  val dateMillis: Long,
  val odometerKm: Int,
  val treadDepthMm: Double? = null,
  val pressurePsi: Double? = null,
  val conditionStatus: String = TireConditionStatus.GOOD.key,
  val cost: Double = 0.0,
  val currency: String = CurrencyCode.USD.code,
  val workshop: String = "",
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

fun RepairRecordEntity.toDomain(): RepairRecord = RepairRecord(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  systemCategory = MaintenanceGroup.fromKey(systemCategory),
  problemDescription = problemDescription,
  symptoms = symptoms,
  suspectedCause = suspectedCause,
  confirmedDiagnosis = confirmedDiagnosis,
  repairPerformed = repairPerformed,
  replacedParts = replacedParts,
  laborCost = laborCost,
  partsCost = partsCost,
  currency = CurrencyCode.fromCode(currency),
  workshop = workshop,
  warrantyUntilMillis = warrantyUntilMillis,
  warrantyNotes = warrantyNotes,
  attachmentPath = attachmentPath,
  createdAt = createdAt,
)

fun RepairRecord.toEntity(): RepairRecordEntity = RepairRecordEntity(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  systemCategory = systemCategory.key,
  problemDescription = problemDescription.trim(),
  symptoms = symptoms.trim(),
  suspectedCause = suspectedCause.trim(),
  confirmedDiagnosis = confirmedDiagnosis.trim(),
  repairPerformed = repairPerformed.trim(),
  replacedParts = replacedParts.trim(),
  laborCost = laborCost,
  partsCost = partsCost,
  currency = currency.code,
  workshop = workshop.trim(),
  warrantyUntilMillis = warrantyUntilMillis,
  warrantyNotes = warrantyNotes.trim(),
  attachmentPath = attachmentPath,
  createdAt = createdAt,
)

fun TireRecordEntity.toDomain(): TireRecord = TireRecord(
  id = id,
  vehicleId = vehicleId,
  actionType = TireActionType.fromKey(actionType),
  positionLabel = positionLabel,
  brand = brand,
  model = model,
  size = size,
  dotCode = dotCode,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  treadDepthMm = treadDepthMm,
  pressurePsi = pressurePsi,
  conditionStatus = TireConditionStatus.fromKey(conditionStatus),
  cost = cost,
  currency = CurrencyCode.fromCode(currency),
  workshop = workshop,
  notes = notes,
  createdAt = createdAt,
)

fun TireRecord.toEntity(): TireRecordEntity = TireRecordEntity(
  id = id,
  vehicleId = vehicleId,
  actionType = actionType.key,
  positionLabel = positionLabel.trim(),
  brand = brand.trim(),
  model = model.trim(),
  size = size.trim(),
  dotCode = dotCode.trim().uppercase(),
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  treadDepthMm = treadDepthMm,
  pressurePsi = pressurePsi,
  conditionStatus = conditionStatus.key,
  cost = cost,
  currency = currency.code,
  workshop = workshop.trim(),
  notes = notes.trim(),
  createdAt = createdAt,
)

@Dao
interface RepairDao {
  @Query("SELECT * FROM repair_records WHERE vehicleId = :vehicleId ORDER BY dateMillis DESC, odometerKm DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<RepairRecordEntity>>

  @Query("SELECT * FROM repair_records ORDER BY dateMillis DESC")
  fun observeAll(): Flow<List<RepairRecordEntity>>

  @Query("SELECT * FROM repair_records")
  suspend fun getAll(): List<RepairRecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: RepairRecordEntity): Long

  @Query("DELETE FROM repair_records WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface TireDao {
  @Query("SELECT * FROM tire_records WHERE vehicleId = :vehicleId ORDER BY dateMillis DESC, odometerKm DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<TireRecordEntity>>

  @Query("SELECT * FROM tire_records ORDER BY dateMillis DESC")
  fun observeAll(): Flow<List<TireRecordEntity>>

  @Query("SELECT * FROM tire_records")
  suspend fun getAll(): List<TireRecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: TireRecordEntity): Long

  @Query("DELETE FROM tire_records WHERE id = :id")
  suspend fun deleteById(id: Long)
}
