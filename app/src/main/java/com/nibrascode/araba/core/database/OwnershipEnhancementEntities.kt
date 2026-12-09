package com.nibrascode.araba.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.ChargerType
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ParkingSpot
import com.nibrascode.araba.core.model.PrepSeason
import com.nibrascode.araba.core.model.SeasonalPrepRecord
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "parking_spots",
  foreignKeys = [
    ForeignKey(
      entity = VehicleEntity::class,
      parentColumns = ["id"],
      childColumns = ["vehicleId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index("vehicleId"),
    Index("parkedAtMillis"),
  ],
)
data class ParkingSpotEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val parkedAtMillis: Long,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val zoneOrFloor: String = "",
  val meterExpiresAtMillis: Long? = null,
  val reminderSent: Boolean = false,
  val photoPath: String? = null,
  val notes: String = "",
)

@Entity(
  tableName = "ev_charging_sessions",
  foreignKeys = [
    ForeignKey(
      entity = VehicleEntity::class,
      parentColumns = ["id"],
      childColumns = ["vehicleId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index("vehicleId"),
    Index("dateMillis"),
  ],
)
data class EvChargingSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val dateMillis: Long,
  val odometerKm: Int,
  val chargerType: String,
  val energyKwh: Double,
  val pricePerKwh: Double,
  val totalCost: Double,
  val currency: String,
  val startSocPercent: Int? = null,
  val endSocPercent: Int? = null,
  val stationName: String = "",
  val notes: String = "",
  val createdAt: Long,
)

@Entity(
  tableName = "seasonal_prep_records",
  foreignKeys = [
    ForeignKey(
      entity = VehicleEntity::class,
      parentColumns = ["id"],
      childColumns = ["vehicleId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["vehicleId", "season", "seasonYear"], unique = true),
  ],
)
data class SeasonalPrepEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val season: String,
  val seasonYear: Int,
  val checkedKeysCsv: String,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "expense_budgets",
  indices = [
    Index("vehicleId"),
    Index("period"),
  ],
)
data class ExpenseBudgetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long? = null,
  val category: String? = null,
  val period: String,
  val limitAmount: Double,
  val currency: String,
  val alertAt80Percent: Boolean = true,
  val alertAt100Percent: Boolean = true,
  val lastNotifiedPeriodKey: String? = null,
  val lastNotifiedThreshold: Int? = null,
  val updatedAt: Long,
)

@Dao
interface ParkingSpotDao {
  @Query("SELECT * FROM parking_spots WHERE vehicleId = :vehicleId ORDER BY parkedAtMillis DESC LIMIT 1")
  fun observeLatestForVehicle(vehicleId: Long): Flow<ParkingSpotEntity?>

  @Query("SELECT * FROM parking_spots ORDER BY parkedAtMillis DESC")
  suspend fun getAll(): List<ParkingSpotEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: ParkingSpotEntity): Long

  @Query("UPDATE parking_spots SET reminderSent = 1 WHERE id = :id")
  suspend fun markReminderSent(id: Long)

  @Query("DELETE FROM parking_spots WHERE vehicleId = :vehicleId")
  suspend fun clearForVehicle(vehicleId: Long)

  @Query("DELETE FROM parking_spots WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM parking_spots")
  suspend fun deleteAll()
}

@Dao
interface EvChargingDao {
  @Query("SELECT * FROM ev_charging_sessions WHERE vehicleId = :vehicleId ORDER BY dateMillis DESC, odometerKm DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<EvChargingSessionEntity>>

  @Query("SELECT * FROM ev_charging_sessions ORDER BY dateMillis DESC")
  fun observeAll(): Flow<List<EvChargingSessionEntity>>

  @Query("SELECT * FROM ev_charging_sessions ORDER BY dateMillis DESC")
  suspend fun getAll(): List<EvChargingSessionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: EvChargingSessionEntity): Long

  @Query("DELETE FROM ev_charging_sessions WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM ev_charging_sessions")
  suspend fun deleteAll()
}

@Dao
interface SeasonalPrepDao {
  @Query("SELECT * FROM seasonal_prep_records WHERE vehicleId = :vehicleId ORDER BY seasonYear DESC, updatedAtMillis DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<SeasonalPrepEntity>>

  @Query("SELECT * FROM seasonal_prep_records ORDER BY updatedAtMillis DESC")
  suspend fun getAll(): List<SeasonalPrepEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: SeasonalPrepEntity): Long

  @Query("DELETE FROM seasonal_prep_records")
  suspend fun deleteAll()
}

@Dao
interface ExpenseBudgetDao {
  @Query("SELECT * FROM expense_budgets ORDER BY updatedAt DESC")
  fun observeAll(): Flow<List<ExpenseBudgetEntity>>

  @Query("SELECT * FROM expense_budgets ORDER BY updatedAt DESC")
  suspend fun getAll(): List<ExpenseBudgetEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: ExpenseBudgetEntity): Long

  @Query("UPDATE expense_budgets SET lastNotifiedPeriodKey = :periodKey, lastNotifiedThreshold = :threshold WHERE id = :id")
  suspend fun markThresholdNotified(id: Long, periodKey: String, threshold: Int)

  @Query("DELETE FROM expense_budgets WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM expense_budgets")
  suspend fun deleteAll()
}

fun ParkingSpotEntity.toDomain(): ParkingSpot = ParkingSpot(
  id = id,
  vehicleId = vehicleId,
  parkedAtMillis = parkedAtMillis,
  latitude = latitude,
  longitude = longitude,
  zoneOrFloor = zoneOrFloor,
  meterExpiresAtMillis = meterExpiresAtMillis,
  reminderSent = reminderSent,
  photoPath = photoPath,
  notes = notes,
)

fun ParkingSpot.toEntity(): ParkingSpotEntity = ParkingSpotEntity(
  id = id,
  vehicleId = vehicleId,
  parkedAtMillis = parkedAtMillis,
  latitude = latitude,
  longitude = longitude,
  zoneOrFloor = zoneOrFloor,
  meterExpiresAtMillis = meterExpiresAtMillis,
  reminderSent = reminderSent,
  photoPath = photoPath,
  notes = notes,
)

fun EvChargingSessionEntity.toDomain(): EvChargingSession = EvChargingSession(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  chargerType = ChargerType.fromKey(chargerType),
  energyKwh = energyKwh,
  pricePerKwh = pricePerKwh,
  totalCost = totalCost,
  currency = CurrencyCode.fromCode(currency),
  startSocPercent = startSocPercent,
  endSocPercent = endSocPercent,
  stationName = stationName,
  notes = notes,
  createdAt = createdAt,
)

fun EvChargingSession.toEntity(): EvChargingSessionEntity = EvChargingSessionEntity(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  chargerType = chargerType.key,
  energyKwh = energyKwh,
  pricePerKwh = pricePerKwh,
  totalCost = totalCost,
  currency = currency.code,
  startSocPercent = startSocPercent,
  endSocPercent = endSocPercent,
  stationName = stationName,
  notes = notes,
  createdAt = createdAt,
)

fun SeasonalPrepEntity.toDomain(): SeasonalPrepRecord = SeasonalPrepRecord(
  id = id,
  vehicleId = vehicleId,
  season = PrepSeason.fromKey(season),
  seasonYear = seasonYear,
  checkedKeys = checkedKeysCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
  updatedAtMillis = updatedAtMillis,
)

fun SeasonalPrepRecord.toEntity(): SeasonalPrepEntity = SeasonalPrepEntity(
  id = id,
  vehicleId = vehicleId,
  season = season.key,
  seasonYear = seasonYear,
  checkedKeysCsv = checkedKeys.joinToString(","),
  updatedAtMillis = updatedAtMillis,
)

fun ExpenseBudgetEntity.toDomain(): ExpenseBudget = ExpenseBudget(
  id = id,
  vehicleId = vehicleId,
  category = category?.let { ExpenseCategory.fromKey(it) },
  period = BudgetPeriod.fromKey(period),
  limitAmount = limitAmount,
  currency = CurrencyCode.fromCode(currency),
  alertAt80Percent = alertAt80Percent,
  alertAt100Percent = alertAt100Percent,
  lastNotifiedPeriodKey = lastNotifiedPeriodKey,
  lastNotifiedThreshold = lastNotifiedThreshold,
  updatedAt = updatedAt,
)

fun ExpenseBudget.toEntity(): ExpenseBudgetEntity = ExpenseBudgetEntity(
  id = id,
  vehicleId = vehicleId,
  category = category?.key,
  period = period.key,
  limitAmount = limitAmount,
  currency = currency.code,
  alertAt80Percent = alertAt80Percent,
  alertAt100Percent = alertAt100Percent,
  lastNotifiedPeriodKey = lastNotifiedPeriodKey,
  lastNotifiedThreshold = lastNotifiedThreshold,
  updatedAt = updatedAt,
)
