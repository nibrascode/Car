package com.nibrascode.araba.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.nibrascode.araba.core.model.ChecklistRun
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.IncidentSeverity
import com.nibrascode.araba.core.model.RoadsideIncident
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "trip_logs",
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
    Index(value = ["startDateMillis"]),
  ],
)
data class TripLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val title: String,
  val tripType: String,
  val startDateMillis: Long,
  val endDateMillis: Long? = null,
  val startOdometerKm: Int? = null,
  val endOdometerKm: Int? = null,
  val distanceKm: Int,
  val fuelUsedLiters: Double? = null,
  val extraCosts: Double = 0.0,
  val currency: String,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "checklist_runs",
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
    Index(value = ["completedAtMillis"]),
  ],
)
data class ChecklistRunEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val completedAtMillis: Long,
  val odometerKm: Int,
  val checkedKeysCsv: String,
  val totalCount: Int,
  val notes: String = "",
)

@Entity(
  tableName = "roadside_incidents",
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
data class RoadsideIncidentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val dateMillis: Long,
  val title: String,
  val locationNote: String = "",
  val otherPartyOrTow: String = "",
  val severity: String = "minor",
  val notes: String = "",
  val photoPathsCsv: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface TripDao {
  @Query("SELECT * FROM trip_logs WHERE vehicleId = :vehicleId ORDER BY startDateMillis DESC, id DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<TripLogEntity>>

  @Query("SELECT * FROM trip_logs ORDER BY startDateMillis DESC, id DESC")
  fun observeAll(): Flow<List<TripLogEntity>>

  @Query("SELECT * FROM trip_logs")
  suspend fun getAll(): List<TripLogEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: TripLogEntity): Long

  @Query("DELETE FROM trip_logs WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface ChecklistDao {
  @Query("SELECT * FROM checklist_runs WHERE vehicleId = :vehicleId ORDER BY completedAtMillis DESC, id DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<ChecklistRunEntity>>

  @Query("SELECT * FROM checklist_runs")
  suspend fun getAll(): List<ChecklistRunEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: ChecklistRunEntity): Long

  @Query("DELETE FROM checklist_runs WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface RoadsideIncidentDao {
  @Query("SELECT * FROM roadside_incidents WHERE vehicleId = :vehicleId ORDER BY dateMillis DESC, id DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<RoadsideIncidentEntity>>

  @Query("SELECT * FROM roadside_incidents")
  suspend fun getAll(): List<RoadsideIncidentEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: RoadsideIncidentEntity): Long

  @Query("DELETE FROM roadside_incidents WHERE id = :id")
  suspend fun deleteById(id: Long)
}

fun TripLogEntity.toDomain(): TripLog = TripLog(
  id = id,
  vehicleId = vehicleId,
  title = title,
  tripType = TripType.fromKey(tripType),
  startDateMillis = startDateMillis,
  endDateMillis = endDateMillis,
  startOdometerKm = startOdometerKm,
  endOdometerKm = endOdometerKm,
  distanceKm = distanceKm,
  fuelUsedLiters = fuelUsedLiters,
  extraCosts = extraCosts,
  currency = CurrencyCode.fromCode(currency),
  notes = notes,
  createdAt = createdAt,
)

fun TripLog.toEntity(): TripLogEntity = TripLogEntity(
  id = id,
  vehicleId = vehicleId,
  title = title,
  tripType = tripType.key,
  startDateMillis = startDateMillis,
  endDateMillis = endDateMillis,
  startOdometerKm = startOdometerKm,
  endOdometerKm = endOdometerKm,
  distanceKm = distanceKm,
  fuelUsedLiters = fuelUsedLiters,
  extraCosts = extraCosts,
  currency = currency.code,
  notes = notes,
  createdAt = createdAt,
)

fun ChecklistRunEntity.toDomain(): ChecklistRun = ChecklistRun(
  id = id,
  vehicleId = vehicleId,
  completedAtMillis = completedAtMillis,
  odometerKm = odometerKm,
  checkedKeys = checkedKeysCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
  totalCount = totalCount,
  notes = notes,
)

fun ChecklistRun.toEntity(): ChecklistRunEntity = ChecklistRunEntity(
  id = id,
  vehicleId = vehicleId,
  completedAtMillis = completedAtMillis,
  odometerKm = odometerKm,
  checkedKeysCsv = checkedKeys.joinToString(","),
  totalCount = totalCount,
  notes = notes,
)

fun RoadsideIncidentEntity.toDomain(): RoadsideIncident = RoadsideIncident(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  title = title,
  locationNote = locationNote,
  otherPartyOrTow = otherPartyOrTow,
  severity = IncidentSeverity.fromKey(severity),
  notes = notes,
  photoPaths = photoPathsCsv.split('|').map { it.trim() }.filter { it.isNotEmpty() },
  createdAt = createdAt,
)

fun RoadsideIncident.toEntity(): RoadsideIncidentEntity = RoadsideIncidentEntity(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  title = title,
  locationNote = locationNote,
  otherPartyOrTow = otherPartyOrTow,
  severity = severity.key,
  notes = notes,
  photoPathsCsv = photoPaths.joinToString("|"),
  createdAt = createdAt,
)
