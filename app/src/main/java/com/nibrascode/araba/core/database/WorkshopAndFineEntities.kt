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
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.ViolationRecordType
import com.nibrascode.araba.core.model.WorkshopContact
import com.nibrascode.araba.core.model.WorkshopSpecialty
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "workshops",
  indices = [
    Index(value = ["isFavorite"]),
    Index(value = ["name"]),
  ],
)
data class WorkshopEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val specialty: String = WorkshopSpecialty.GENERAL.key,
  val phone: String = "",
  val address: String = "",
  val rating: Int = 5,
  val isFavorite: Boolean = false,
  val notes: String = "",
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "part_warranties",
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
    Index(value = ["expiresAtMillis"]),
  ],
)
data class PartWarrantyEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val partName: String,
  val brand: String = "",
  val workshopName: String = "",
  val installedAtMillis: Long,
  val installedOdometerKm: Int,
  val warrantyMonths: Int? = null,
  val warrantyKm: Int? = null,
  val expiresAtMillis: Long? = null,
  val expiresOdometerKm: Int? = null,
  val cost: Double = 0.0,
  val currency: String = CurrencyCode.USD.code,
  val notes: String = "",
  val lastNotifiedMilestoneDays: Int? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "traffic_fines_claims",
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
data class TrafficFineEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long,
  val recordType: String = ViolationRecordType.TRAFFIC_FINE.key,
  val title: String,
  val referenceNumber: String = "",
  val issueDateMillis: Long,
  val dueDateMillis: Long? = null,
  val amount: Double = 0.0,
  val currency: String = CurrencyCode.USD.code,
  val penaltyPoints: Int = 0,
  val status: String = ViolationRecordStatus.UNPAID.key,
  val authorityOrInsurer: String = "",
  val notes: String = "",
  val lastNotifiedMilestoneDays: Int? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

fun WorkshopEntity.toDomain(): WorkshopContact = WorkshopContact(
  id = id,
  name = name,
  specialty = WorkshopSpecialty.fromKey(specialty),
  phone = phone,
  address = address,
  rating = rating.coerceIn(1, 5),
  isFavorite = isFavorite,
  notes = notes,
  updatedAt = updatedAt,
)

fun WorkshopContact.toEntity(): WorkshopEntity = WorkshopEntity(
  id = id,
  name = name.trim(),
  specialty = specialty.key,
  phone = phone.trim(),
  address = address.trim(),
  rating = rating.coerceIn(1, 5),
  isFavorite = isFavorite,
  notes = notes.trim(),
  updatedAt = updatedAt,
)

fun PartWarrantyEntity.toDomain(): PartWarranty = PartWarranty(
  id = id,
  vehicleId = vehicleId,
  partName = partName,
  brand = brand,
  workshopName = workshopName,
  installedAtMillis = installedAtMillis,
  installedOdometerKm = installedOdometerKm,
  warrantyMonths = warrantyMonths,
  warrantyKm = warrantyKm,
  expiresAtMillis = expiresAtMillis,
  expiresOdometerKm = expiresOdometerKm,
  cost = cost,
  currency = CurrencyCode.fromCode(currency),
  notes = notes,
  lastNotifiedMilestoneDays = lastNotifiedMilestoneDays,
  createdAt = createdAt,
)

fun PartWarranty.toEntity(): PartWarrantyEntity = PartWarrantyEntity(
  id = id,
  vehicleId = vehicleId,
  partName = partName.trim(),
  brand = brand.trim(),
  workshopName = workshopName.trim(),
  installedAtMillis = installedAtMillis,
  installedOdometerKm = installedOdometerKm,
  warrantyMonths = warrantyMonths,
  warrantyKm = warrantyKm,
  expiresAtMillis = expiresAtMillis,
  expiresOdometerKm = expiresOdometerKm,
  cost = cost,
  currency = currency.code,
  notes = notes.trim(),
  lastNotifiedMilestoneDays = lastNotifiedMilestoneDays,
  createdAt = createdAt,
)

fun TrafficFineEntity.toDomain(): TrafficFineAndClaim = TrafficFineAndClaim(
  id = id,
  vehicleId = vehicleId,
  recordType = ViolationRecordType.fromKey(recordType),
  title = title,
  referenceNumber = referenceNumber,
  issueDateMillis = issueDateMillis,
  dueDateMillis = dueDateMillis,
  amount = amount,
  currency = CurrencyCode.fromCode(currency),
  penaltyPoints = penaltyPoints,
  status = ViolationRecordStatus.fromKey(status),
  authorityOrInsurer = authorityOrInsurer,
  notes = notes,
  lastNotifiedMilestoneDays = lastNotifiedMilestoneDays,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

fun TrafficFineAndClaim.toEntity(): TrafficFineEntity = TrafficFineEntity(
  id = id,
  vehicleId = vehicleId,
  recordType = recordType.key,
  title = title.trim(),
  referenceNumber = referenceNumber.trim(),
  issueDateMillis = issueDateMillis,
  dueDateMillis = dueDateMillis,
  amount = amount,
  currency = currency.code,
  penaltyPoints = penaltyPoints.coerceAtLeast(0),
  status = status.key,
  authorityOrInsurer = authorityOrInsurer.trim(),
  notes = notes.trim(),
  lastNotifiedMilestoneDays = lastNotifiedMilestoneDays,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

@Dao
interface WorkshopDao {
  @Query("SELECT * FROM workshops ORDER BY isFavorite DESC, rating DESC, name ASC")
  fun observeAll(): Flow<List<WorkshopEntity>>

  @Query("SELECT * FROM workshops ORDER BY isFavorite DESC, name ASC")
  suspend fun getAll(): List<WorkshopEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: WorkshopEntity): Long

  @Query("DELETE FROM workshops WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface PartWarrantyDao {
  @Query("SELECT * FROM part_warranties WHERE vehicleId = :vehicleId ORDER BY installedAtMillis DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<PartWarrantyEntity>>

  @Query("SELECT * FROM part_warranties ORDER BY installedAtMillis DESC")
  fun observeAll(): Flow<List<PartWarrantyEntity>>

  @Query("SELECT * FROM part_warranties")
  suspend fun getAll(): List<PartWarrantyEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: PartWarrantyEntity): Long

  @Query("UPDATE part_warranties SET lastNotifiedMilestoneDays = :milestone WHERE id = :id")
  suspend fun updateMilestoneNotified(id: Long, milestone: Int)

  @Query("DELETE FROM part_warranties WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface TrafficFineDao {
  @Query("SELECT * FROM traffic_fines_claims WHERE vehicleId = :vehicleId ORDER BY issueDateMillis DESC")
  fun observeForVehicle(vehicleId: Long): Flow<List<TrafficFineEntity>>

  @Query("SELECT * FROM traffic_fines_claims ORDER BY issueDateMillis DESC")
  fun observeAll(): Flow<List<TrafficFineEntity>>

  @Query("SELECT * FROM traffic_fines_claims")
  suspend fun getAll(): List<TrafficFineEntity>

  @Query("SELECT * FROM traffic_fines_claims WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): TrafficFineEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: TrafficFineEntity): Long

  @Update
  suspend fun update(entity: TrafficFineEntity)

  @Query("UPDATE traffic_fines_claims SET lastNotifiedMilestoneDays = :milestone, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateMilestoneNotified(id: Long, milestone: Int, updatedAt: Long)

  @Query("DELETE FROM traffic_fines_claims WHERE id = :id")
  suspend fun deleteById(id: Long)
}
