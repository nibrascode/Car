package com.nibrascode.araba.data.repository

import com.nibrascode.araba.core.database.EvChargingDao
import com.nibrascode.araba.core.database.ExpenseBudgetDao
import com.nibrascode.araba.core.database.ParkingSpotDao
import com.nibrascode.araba.core.database.SeasonalPrepDao
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.database.toEntity
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.ParkingSpot
import com.nibrascode.araba.core.model.PrepSeason
import com.nibrascode.araba.core.model.SeasonalPrepRecord
import com.nibrascode.araba.core.storage.PrivateImageStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ParkingRepository @Inject constructor(
  private val dao: ParkingSpotDao,
  private val privateImageStorage: PrivateImageStorage,
) {
  fun observeLatestForVehicle(vehicleId: Long): Flow<ParkingSpot?> =
    dao.observeLatestForVehicle(vehicleId).map { it?.toDomain() }

  suspend fun getAllSnapshot(): List<ParkingSpot> = dao.getAll().map { it.toDomain() }

  suspend fun saveSpot(spot: ParkingSpot): Long {
    // Keep one active parked spot per vehicle cleanly without orphaning prior photos
    dao.getAll().filter { it.vehicleId == spot.vehicleId }.forEach { existing ->
      if (existing.photoPath != null && existing.photoPath != spot.photoPath) {
        privateImageStorage.deleteIfInternal(existing.photoPath)
      }
    }
    dao.clearForVehicle(spot.vehicleId)
    return dao.insert(spot.toEntity())
  }

  suspend fun markReminderSent(id: Long) = dao.markReminderSent(id)

  suspend fun clearVehicleSpot(vehicleId: Long) {
    dao.getAll().filter { it.vehicleId == vehicleId }.forEach { existing ->
      privateImageStorage.deleteIfInternal(existing.photoPath)
    }
    dao.clearForVehicle(vehicleId)
  }
}

@Singleton
class EvChargingRepository @Inject constructor(
  private val dao: EvChargingDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<EvChargingSession>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<EvChargingSession>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveSession(session: EvChargingSession): Long = dao.insert(session.toEntity())

  suspend fun deleteSession(id: Long) = dao.deleteById(id)
}

@Singleton
class SeasonalPrepRepository @Inject constructor(
  private val dao: SeasonalPrepDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<SeasonalPrepRecord>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  suspend fun upsertChecklist(
    existingId: Long,
    vehicleId: Long,
    season: PrepSeason,
    year: Int,
    checkedKeys: Set<String>,
  ): Long = dao.upsert(
    SeasonalPrepRecord(
      id = existingId,
      vehicleId = vehicleId,
      season = season,
      seasonYear = year,
      checkedKeys = checkedKeys,
      updatedAtMillis = System.currentTimeMillis(),
    ).toEntity(),
  )
}

@Singleton
class ExpenseBudgetRepository @Inject constructor(
  private val dao: ExpenseBudgetDao,
) {
  fun observeAll(): Flow<List<ExpenseBudget>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun getAllSnapshot(): List<ExpenseBudget> =
    dao.getAll().map { it.toDomain() }

  suspend fun saveBudget(budget: ExpenseBudget): Long =
    dao.upsert(budget.toEntity())

  suspend fun deleteBudget(id: Long) =
    dao.deleteById(id)

  suspend fun markThresholdNotified(id: Long, periodKey: String, threshold: Int) =
    dao.markThresholdNotified(id, periodKey, threshold)
}
