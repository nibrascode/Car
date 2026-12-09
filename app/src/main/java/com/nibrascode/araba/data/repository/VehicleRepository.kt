package com.nibrascode.araba.data.repository

import com.nibrascode.araba.core.database.VehicleDao
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.database.toEntity
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.storage.PrivateImageStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface VehicleRepository {
  fun observeActiveVehicles(): Flow<List<Vehicle>>
  fun observeArchivedVehicles(): Flow<List<Vehicle>>
  fun observeAllVehicles(): Flow<List<Vehicle>>
  fun observeVehicle(id: Long): Flow<Vehicle?>
  suspend fun getVehicle(id: Long): Vehicle?
  suspend fun saveVehicle(vehicle: Vehicle): Long
  suspend fun updateOdometer(id: Long, newOdometerKm: Int)
  suspend fun archiveVehicle(id: Long)
  suspend fun restoreVehicle(id: Long)
  suspend fun setPrimaryVehicle(id: Long)
  suspend fun deleteVehicle(id: Long)
}

@Singleton
class VehicleRepositoryImpl @Inject constructor(
  private val vehicleDao: VehicleDao,
  private val privateImageStorage: PrivateImageStorage,
) : VehicleRepository {

  override fun observeActiveVehicles(): Flow<List<Vehicle>> =
    vehicleDao.observeActiveVehicles().map { list -> list.map { it.toDomain() } }

  override fun observeArchivedVehicles(): Flow<List<Vehicle>> =
    vehicleDao.observeArchivedVehicles().map { list -> list.map { it.toDomain() } }

  override fun observeAllVehicles(): Flow<List<Vehicle>> =
    vehicleDao.observeAllVehicles().map { list -> list.map { it.toDomain() } }

  override fun observeVehicle(id: Long): Flow<Vehicle?> =
    vehicleDao.observeVehicleById(id).map { it?.toDomain() }

  override suspend fun getVehicle(id: Long): Vehicle? =
    vehicleDao.getVehicleById(id)?.toDomain()

  override suspend fun saveVehicle(vehicle: Vehicle): Long {
    val now = System.currentTimeMillis()
    val isNew = vehicle.id == 0L
    val shouldBePrimary = if (isNew) {
      vehicle.isPrimary || vehicleDao.countActiveVehicles() == 0
    } else {
      vehicle.isPrimary
    }

    if (shouldBePrimary) {
      vehicleDao.clearPrimaryFlags()
    }

    return if (isNew) {
      val entity = vehicle.copy(
        isPrimary = shouldBePrimary,
        createdAt = now,
        updatedAt = now,
        odometerUpdatedAt = now,
      ).toEntity()
      vehicleDao.insertVehicle(entity)
    } else {
      val existing = vehicleDao.getVehicleById(vehicle.id)
      val odometerChanged = existing != null && existing.currentOdometerKm != vehicle.currentOdometerKm
      if (existing != null && existing.imagePath != null && existing.imagePath != vehicle.imagePath) {
        privateImageStorage.deleteIfInternal(existing.imagePath)
      }
      val entity = vehicle.copy(
        isPrimary = shouldBePrimary,
        createdAt = existing?.createdAt ?: vehicle.createdAt,
        odometerUpdatedAt = if (odometerChanged) now else (existing?.odometerUpdatedAt ?: now),
        updatedAt = now,
      ).toEntity()
      vehicleDao.updateVehicle(entity)
      vehicle.id
    }
  }

  override suspend fun updateOdometer(id: Long, newOdometerKm: Int) {
    require(newOdometerKm >= 0) { "Odometer cannot be negative" }
    vehicleDao.updateOdometer(id, newOdometerKm, System.currentTimeMillis())
  }

  override suspend fun archiveVehicle(id: Long) {
    val now = System.currentTimeMillis()
    val existing = vehicleDao.getVehicleById(id)
    vehicleDao.setArchived(id, archived = true, updatedAt = now)
    if (existing?.isPrimary == true) {
      vehicleDao.getFirstActiveVehicle()?.let { next ->
        vehicleDao.markAsPrimary(next.id, now)
      }
    }
  }

  override suspend fun restoreVehicle(id: Long) {
    val now = System.currentTimeMillis()
    val hasAnyActive = vehicleDao.countActiveVehicles() > 0
    vehicleDao.setArchived(id, archived = false, updatedAt = now)
    if (!hasAnyActive) {
      vehicleDao.markAsPrimary(id, now)
    }
  }

  override suspend fun setPrimaryVehicle(id: Long) {
    vehicleDao.markAsPrimary(id, System.currentTimeMillis())
  }

  override suspend fun deleteVehicle(id: Long) {
    val existing = vehicleDao.getVehicleById(id)
    vehicleDao.deleteVehicleById(id)
    privateImageStorage.deleteIfInternal(existing?.imagePath)
    if (existing?.isPrimary == true) {
      vehicleDao.getFirstActiveVehicle()?.let { next ->
        vehicleDao.markAsPrimary(next.id, System.currentTimeMillis())
      }
    }
  }
}
