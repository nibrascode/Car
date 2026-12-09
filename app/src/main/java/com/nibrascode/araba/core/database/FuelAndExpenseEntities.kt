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
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "fuel_logs",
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
    Index(value = ["vehicleId", "odometerKm"]),
  ],
)
data class FuelLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val dateMillis: Long,
  val odometerKm: Int,
  val liters: Double,
  val pricePerLiter: Double,
  val totalAmount: Double,
  val currency: String = CurrencyCode.USD.code,
  val station: String = "",
  val isFullTank: Boolean = true,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "expense_records",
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
    Index(value = ["category"]),
  ],
)
data class ExpenseRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val category: String,
  val title: String,
  val amount: Double,
  val currency: String = CurrencyCode.USD.code,
  val dateMillis: Long,
  val odometerKm: Int? = null,
  val vendor: String = "",
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

fun FuelLogEntity.toDomain(): FuelLog = FuelLog(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  liters = liters,
  pricePerLiter = pricePerLiter,
  totalAmount = totalAmount,
  currency = CurrencyCode.fromCode(currency),
  station = station,
  isFullTank = isFullTank,
  notes = notes,
  createdAt = createdAt,
)

fun FuelLog.toEntity(): FuelLogEntity = FuelLogEntity(
  id = id,
  vehicleId = vehicleId,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  liters = liters,
  pricePerLiter = pricePerLiter,
  totalAmount = totalAmount,
  currency = currency.code,
  station = station.trim(),
  isFullTank = isFullTank,
  notes = notes.trim(),
  createdAt = createdAt,
)

fun ExpenseRecordEntity.toDomain(): ExpenseRecord = ExpenseRecord(
  id = id,
  vehicleId = vehicleId,
  category = ExpenseCategory.fromKey(category),
  title = title,
  amount = amount,
  currency = CurrencyCode.fromCode(currency),
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  vendor = vendor,
  notes = notes,
  createdAt = createdAt,
)

fun ExpenseRecord.toEntity(): ExpenseRecordEntity = ExpenseRecordEntity(
  id = id,
  vehicleId = vehicleId,
  category = category.key,
  title = title.trim(),
  amount = amount,
  currency = currency.code,
  dateMillis = dateMillis,
  odometerKm = odometerKm,
  vendor = vendor.trim(),
  notes = notes.trim(),
  createdAt = createdAt,
)

@Dao
interface FuelDao {
  @Query("SELECT * FROM fuel_logs WHERE vehicleId = :vehicleId ORDER BY dateMillis DESC, odometerKm DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<FuelLogEntity>>

  @Query("SELECT * FROM fuel_logs ORDER BY dateMillis DESC")
  fun observeAll(): Flow<List<FuelLogEntity>>

  @Query("SELECT * FROM fuel_logs")
  suspend fun getAll(): List<FuelLogEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: FuelLogEntity): Long

  @Query("DELETE FROM fuel_logs WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface ExpenseDao {
  @Query("SELECT * FROM expense_records WHERE vehicleId = :vehicleId ORDER BY dateMillis DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<ExpenseRecordEntity>>

  @Query("SELECT * FROM expense_records ORDER BY dateMillis DESC")
  fun observeAll(): Flow<List<ExpenseRecordEntity>>

  @Query("SELECT * FROM expense_records")
  suspend fun getAll(): List<ExpenseRecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: ExpenseRecordEntity): Long

  @Query("DELETE FROM expense_records WHERE id = :id")
  suspend fun deleteById(id: Long)
}
