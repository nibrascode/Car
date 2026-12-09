package com.nibrascode.araba.data.repository

import com.nibrascode.araba.core.database.PartWarrantyDao
import com.nibrascode.araba.core.database.TrafficFineDao
import com.nibrascode.araba.core.database.WorkshopDao
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.database.toEntity
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.WorkshopContact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkshopRepository @Inject constructor(
  private val dao: WorkshopDao,
) {
  fun observeAll(): Flow<List<WorkshopContact>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun getAllSnapshot(): List<WorkshopContact> = dao.getAll().map { it.toDomain() }

  suspend fun saveWorkshop(workshop: WorkshopContact): Long =
    dao.upsert(workshop.copy(updatedAt = System.currentTimeMillis()).toEntity())

  suspend fun deleteWorkshop(id: Long) = dao.deleteById(id)
}

@Singleton
class PartWarrantyRepository @Inject constructor(
  private val dao: PartWarrantyDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<PartWarranty>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<PartWarranty>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun getAllSnapshot(): List<PartWarranty> = dao.getAll().map { it.toDomain() }

  suspend fun saveWarranty(warranty: PartWarranty): Long =
    dao.upsert(warranty.toEntity())

  suspend fun updateMilestoneNotified(id: Long, milestone: Int) =
    dao.updateMilestoneNotified(id, milestone)

  suspend fun deleteWarranty(id: Long) = dao.deleteById(id)
}

@Singleton
class TrafficFineRepository @Inject constructor(
  private val dao: TrafficFineDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<TrafficFineAndClaim>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<TrafficFineAndClaim>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun getAllSnapshot(): List<TrafficFineAndClaim> = dao.getAll().map { it.toDomain() }

  suspend fun saveRecord(record: TrafficFineAndClaim): Long =
    dao.upsert(record.copy(updatedAt = System.currentTimeMillis()).toEntity())

  suspend fun updateStatus(id: Long, status: ViolationRecordStatus) {
    val existing = dao.getById(id)?.toDomain() ?: return
    dao.update(
      existing.copy(
        status = status,
        updatedAt = System.currentTimeMillis(),
      ).toEntity(),
    )
  }

  suspend fun updateMilestoneNotified(id: Long, milestone: Int) =
    dao.updateMilestoneNotified(id, milestone, System.currentTimeMillis())

  suspend fun deleteRecord(id: Long) = dao.deleteById(id)
}
