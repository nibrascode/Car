package com.nibrascode.araba.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.nibrascode.araba.core.model.InspectionReport
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.VehicleTechnicalSpecs
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val stage11Json = Json { ignoreUnknownKeys = true }

@Entity(
  tableName = "inspection_reports",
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
    Index(value = ["inspectedAtMillis"]),
  ],
)
data class InspectionReportEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val title: String,
  val inspectorOrSeller: String = "",
  val inspectedAtMillis: Long,
  val odometerKm: Int = 0,
  val itemStatusesJson: String = "{}",
  val scorePercent: Int = 100,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "vehicle_tech_specs",
  foreignKeys = [
    ForeignKey(
      entity = VehicleEntity::class,
      parentColumns = ["id"],
      childColumns = ["vehicleId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
)
data class VehicleTechSpecEntity(
  @PrimaryKey val vehicleId: Long,
  val oilViscosity: String = "",
  val oilCapacityLiters: String = "",
  val coolantSpec: String = "",
  val brakeFluidSpec: String = "",
  val tirePressureFrontPsi: String = "",
  val tirePressureRearPsi: String = "",
  val wheelBoltPattern: String = "",
  val wiperSizes: String = "",
  val headlightBulb: String = "",
  val batterySpec: String = "",
  val sparkPlugCode: String = "",
  val filterCodes: String = "",
  val notes: String = "",
  val updatedAt: Long = System.currentTimeMillis(),
)

fun InspectionReportEntity.toDomain(): InspectionReport {
  val rawMap = runCatching {
    stage11Json.decodeFromString<Map<String, String>>(itemStatusesJson)
  }.getOrDefault(emptyMap())
  return InspectionReport(
    id = id,
    vehicleId = vehicleId,
    title = title,
    inspectorOrSeller = inspectorOrSeller,
    inspectedAtMillis = inspectedAtMillis,
    odometerKm = odometerKm,
    itemStatuses = rawMap.mapValues { (_, v) -> InspectionStatus.fromKey(v) },
    scorePercent = scorePercent.coerceIn(0, 100),
    notes = notes,
    createdAt = createdAt,
  )
}

fun InspectionReport.toEntity(): InspectionReportEntity {
  val rawMap = itemStatuses.mapValues { (_, v) -> v.key }
  return InspectionReportEntity(
    id = id,
    vehicleId = vehicleId,
    title = title.trim(),
    inspectorOrSeller = inspectorOrSeller.trim(),
    inspectedAtMillis = inspectedAtMillis,
    odometerKm = odometerKm.coerceAtLeast(0),
    itemStatusesJson = stage11Json.encodeToString(rawMap),
    scorePercent = scorePercent.coerceIn(0, 100),
    notes = notes.trim(),
    createdAt = createdAt,
  )
}

fun VehicleTechSpecEntity.toDomain(): VehicleTechnicalSpecs = VehicleTechnicalSpecs(
  vehicleId = vehicleId,
  oilViscosity = oilViscosity,
  oilCapacityLiters = oilCapacityLiters,
  coolantSpec = coolantSpec,
  brakeFluidSpec = brakeFluidSpec,
  tirePressureFrontPsi = tirePressureFrontPsi,
  tirePressureRearPsi = tirePressureRearPsi,
  wheelBoltPattern = wheelBoltPattern,
  wiperSizes = wiperSizes,
  headlightBulb = headlightBulb,
  batterySpec = batterySpec,
  sparkPlugCode = sparkPlugCode,
  filterCodes = filterCodes,
  notes = notes,
  updatedAt = updatedAt,
)

fun VehicleTechnicalSpecs.toEntity(): VehicleTechSpecEntity = VehicleTechSpecEntity(
  vehicleId = vehicleId,
  oilViscosity = oilViscosity.trim(),
  oilCapacityLiters = oilCapacityLiters.trim(),
  coolantSpec = coolantSpec.trim(),
  brakeFluidSpec = brakeFluidSpec.trim(),
  tirePressureFrontPsi = tirePressureFrontPsi.trim(),
  tirePressureRearPsi = tirePressureRearPsi.trim(),
  wheelBoltPattern = wheelBoltPattern.trim(),
  wiperSizes = wiperSizes.trim(),
  headlightBulb = headlightBulb.trim(),
  batterySpec = batterySpec.trim(),
  sparkPlugCode = sparkPlugCode.trim(),
  filterCodes = filterCodes.trim(),
  notes = notes.trim(),
  updatedAt = updatedAt,
)

@Dao
interface InspectionReportDao {
  @Query("SELECT * FROM inspection_reports WHERE vehicleId = :vehicleId ORDER BY inspectedAtMillis DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<InspectionReportEntity>>

  @Query("SELECT * FROM inspection_reports ORDER BY inspectedAtMillis DESC")
  fun observeAll(): Flow<List<InspectionReportEntity>>

  @Query("SELECT * FROM inspection_reports")
  suspend fun getAll(): List<InspectionReportEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: InspectionReportEntity): Long

  @Query("DELETE FROM inspection_reports WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface VehicleTechSpecDao {
  @Query("SELECT * FROM vehicle_tech_specs WHERE vehicleId = :vehicleId LIMIT 1")
  fun observeForVehicle(vehicleId: Long): Flow<VehicleTechSpecEntity?>

  @Query("SELECT * FROM vehicle_tech_specs")
  suspend fun getAll(): List<VehicleTechSpecEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: VehicleTechSpecEntity)

  @Query("DELETE FROM vehicle_tech_specs WHERE vehicleId = :vehicleId")
  suspend fun deleteForVehicle(vehicleId: Long)
}
