package com.nibrascode.araba.data.repository

import com.nibrascode.araba.core.database.DocumentDao
import com.nibrascode.araba.core.database.ExpenseDao
import com.nibrascode.araba.core.database.FuelDao
import com.nibrascode.araba.core.database.MaintenanceDao
import com.nibrascode.araba.core.database.RepairDao
import com.nibrascode.araba.core.database.ReminderDao
import com.nibrascode.araba.core.database.TireDao
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.database.toEntity
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderStatus
import com.nibrascode.araba.core.model.ReminderType
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.storage.PrivateDocumentVaultStorage
import com.nibrascode.araba.core.storage.PrivateImageStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MaintenanceRepository @Inject constructor(
  private val dao: MaintenanceDao,
  private val reminderDao: ReminderDao,
  private val privateImageStorage: PrivateImageStorage,
) {
  fun observeSchedules(vehicleId: Long): Flow<List<MaintenanceSchedule>> =
    dao.observeSchedulesForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAllSchedules(): Flow<List<MaintenanceSchedule>> =
    dao.observeAllSchedules().map { list -> list.map { it.toDomain() } }

  fun observeRecords(vehicleId: Long): Flow<List<MaintenanceRecord>> =
    dao.observeRecordsForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAllRecords(): Flow<List<MaintenanceRecord>> =
    dao.observeAllRecords().map { list -> list.map { it.toDomain() } }

  suspend fun saveSchedule(schedule: MaintenanceSchedule): Long {
    val existing = if (schedule.id == 0L && schedule.itemType != MaintenanceItemType.CUSTOM) {
      dao.getScheduleForItem(schedule.vehicleId, schedule.itemType.key)
    } else null
    val merged = schedule.copy(
      id = existing?.id ?: schedule.id,
      updatedAt = System.currentTimeMillis(),
    )
    val savedId = dao.upsertSchedule(merged.toEntity())
    syncScheduleReminder(merged.copy(id = if (merged.id > 0) merged.id else savedId))
    return savedId
  }

  suspend fun logServiceAndUpdateSchedule(
    record: MaintenanceRecord,
    intervalKm: Int?,
    intervalDays: Int?,
  ): Long {
    val nextDate = record.nextServiceDateMillis ?: intervalDays?.let {
      record.serviceDateMillis + TimeUnit.DAYS.toMillis(it.toLong())
    }
    val nextKm = record.nextServiceMileageKm ?: intervalKm?.let { record.odometerKm + it }

    val finalizedRecord = record.copy(
      nextServiceDateMillis = nextDate,
      nextServiceMileageKm = nextKm,
    )
    val recordId = dao.insertRecord(finalizedRecord.toEntity())

    val existingSchedule = if (record.itemType != MaintenanceItemType.CUSTOM) {
      dao.getScheduleForItem(record.vehicleId, record.itemType.key)?.toDomain()
    } else null

    val scheduleToSave = MaintenanceSchedule(
      id = existingSchedule?.id ?: 0L,
      vehicleId = record.vehicleId,
      itemType = record.itemType,
      customTitle = record.customTitle,
      intervalKm = intervalKm ?: existingSchedule?.intervalKm ?: record.itemType.suggestedKmInterval,
      intervalDays = intervalDays ?: existingSchedule?.intervalDays ?: record.itemType.suggestedDaysInterval,
      lastServiceDateMillis = record.serviceDateMillis,
      lastServiceOdometerKm = record.odometerKm,
      nextServiceDateMillis = nextDate,
      nextServiceMileageKm = nextKm,
      intervalSourceNote = existingSchedule?.intervalSourceNote ?: "user_configured",
      updatedAt = System.currentTimeMillis(),
    )
    val scheduleId = dao.upsertSchedule(scheduleToSave.toEntity())
    syncScheduleReminder(scheduleToSave.copy(id = if (scheduleToSave.id > 0) scheduleToSave.id else scheduleId))
    return recordId
  }

  suspend fun deleteRecord(record: MaintenanceRecord) {
    privateImageStorage.deleteIfInternal(record.attachmentPath)
    dao.deleteRecord(record.id)
  }

  suspend fun deleteSchedule(id: Long) {
    dao.deleteSchedule(id)
  }

  private suspend fun syncScheduleReminder(schedule: MaintenanceSchedule) {
    if (schedule.nextServiceDateMillis == null && schedule.nextServiceMileageKm == null) return
    val existing = reminderDao.getAll().firstOrNull {
      it.linkedEntityType == "maintenance_schedule" && it.linkedEntityId == schedule.id
    }
    val title = schedule.customTitle.ifBlank { schedule.itemType.key }
    val entity = ReminderItem(
      id = existing?.id ?: 0L,
      vehicleId = schedule.vehicleId,
      type = ReminderType.MAINTENANCE_DUE,
      title = title,
      description = schedule.intervalSourceNote,
      dueDateMillis = schedule.nextServiceDateMillis,
      dueOdometerKm = schedule.nextServiceMileageKm,
      repeatIntervalDays = schedule.intervalDays,
      repeatIntervalKm = schedule.intervalKm,
      status = ReminderStatus.ACTIVE,
      linkedEntityType = "maintenance_schedule",
      linkedEntityId = schedule.id,
      lastNotifiedMilestoneDays = null,
      createdAt = existing?.createdAt ?: System.currentTimeMillis(),
      updatedAt = System.currentTimeMillis(),
    )
    reminderDao.insert(entity.toEntity())
  }
}

@Singleton
class FuelRepository @Inject constructor(
  private val dao: FuelDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<FuelLog>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<FuelLog>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveFuelLog(log: FuelLog): Long = dao.insert(log.toEntity())

  suspend fun deleteFuelLog(id: Long) = dao.deleteById(id)
}

@Singleton
class RepairRepository @Inject constructor(
  private val dao: RepairDao,
  private val privateImageStorage: PrivateImageStorage,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<RepairRecord>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<RepairRecord>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveRepair(record: RepairRecord): Long = dao.insert(record.toEntity())

  suspend fun deleteRepair(record: RepairRecord) {
    privateImageStorage.deleteIfInternal(record.attachmentPath)
    dao.deleteById(record.id)
  }
}

@Singleton
class TireRepository @Inject constructor(
  private val dao: TireDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<TireRecord>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<TireRecord>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveTireRecord(record: TireRecord): Long = dao.insert(record.toEntity())

  suspend fun deleteTireRecord(id: Long) = dao.deleteById(id)
}

@Singleton
class DocumentRepository @Inject constructor(
  private val dao: DocumentDao,
  private val reminderDao: ReminderDao,
  private val vaultStorage: PrivateDocumentVaultStorage,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<VehicleDocument>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<VehicleDocument>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveDocument(doc: VehicleDocument): Long {
    val existing = if (doc.id > 0L) dao.getById(doc.id)?.toDomain() else null
    if (existing?.vaultFilePath != null && existing.vaultFilePath != doc.vaultFilePath) {
      vaultStorage.deleteVaultFile(existing.vaultFilePath)
    }
    val id = dao.insert(doc.copy(updatedAt = System.currentTimeMillis()).toEntity())
    val finalDoc = doc.copy(id = if (doc.id > 0L) doc.id else id)
    if (finalDoc.expiryDateMillis != null) {
      val existingRem = reminderDao.getAll().firstOrNull {
        it.linkedEntityType == "vehicle_document" && it.linkedEntityId == finalDoc.id
      }
      reminderDao.insert(
        ReminderItem(
          id = existingRem?.id ?: 0L,
          vehicleId = finalDoc.vehicleId,
          type = ReminderType.DOCUMENT_EXPIRY,
          title = finalDoc.title,
          description = finalDoc.category.key,
          dueDateMillis = finalDoc.expiryDateMillis,
          status = ReminderStatus.ACTIVE,
          linkedEntityType = "vehicle_document",
          linkedEntityId = finalDoc.id,
          createdAt = existingRem?.createdAt ?: System.currentTimeMillis(),
          updatedAt = System.currentTimeMillis(),
        ).toEntity(),
      )
    }
    return id
  }

  suspend fun deleteDocument(doc: VehicleDocument) {
    vaultStorage.deleteVaultFile(doc.vaultFilePath)
    dao.deleteById(doc.id)
    val linked = reminderDao.getAll().filter {
      it.linkedEntityType == "vehicle_document" && it.linkedEntityId == doc.id
    }
    linked.forEach { reminderDao.deleteById(it.id) }
  }
}

@Singleton
class ExpenseRepository @Inject constructor(
  private val dao: ExpenseDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<ExpenseRecord>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<ExpenseRecord>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveExpense(record: ExpenseRecord): Long = dao.insert(record.toEntity())

  suspend fun deleteExpense(id: Long) = dao.deleteById(id)
}

@Singleton
class ReminderRepository @Inject constructor(
  private val dao: ReminderDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<ReminderItem>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<ReminderItem>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun getAllSnapshot(): List<ReminderItem> = dao.getAll().map { it.toDomain() }

  suspend fun saveReminder(item: ReminderItem): Long =
    dao.insert(item.copy(updatedAt = System.currentTimeMillis()).toEntity())

  suspend fun snooze(id: Long, snoozeDays: Int = 3) {
    val existing = dao.getById(id)?.toDomain() ?: return
    val snoozedUntil = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(snoozeDays.toLong())
    dao.update(
      existing.copy(
        status = ReminderStatus.SNOOZED,
        snoozedUntilMillis = snoozedUntil,
        updatedAt = System.currentTimeMillis(),
      ).toEntity(),
    )
  }

  suspend fun markCompleted(id: Long, currentVehicleOdometerKm: Int?) {
    val existing = dao.getById(id)?.toDomain() ?: return
    val repeatDays = existing.repeatIntervalDays
    val repeatKm = existing.repeatIntervalKm
    if (repeatDays != null || repeatKm != null) {
      val nextDate = repeatDays?.let { System.currentTimeMillis() + TimeUnit.DAYS.toMillis(it.toLong()) }
      val nextKm = repeatKm?.let { (currentVehicleOdometerKm ?: existing.dueOdometerKm ?: 0) + it }
      dao.update(
        existing.copy(
          dueDateMillis = nextDate,
          dueOdometerKm = nextKm,
          status = ReminderStatus.ACTIVE,
          snoozedUntilMillis = null,
          lastNotifiedMilestoneDays = null,
          updatedAt = System.currentTimeMillis(),
        ).toEntity(),
      )
    } else {
      dao.update(
        existing.copy(
          status = ReminderStatus.COMPLETED,
          updatedAt = System.currentTimeMillis(),
        ).toEntity(),
      )
    }
  }

  suspend fun updateMilestoneNotified(id: Long, milestone: Int) {
    val existing = dao.getById(id)?.toDomain() ?: return
    dao.update(
      existing.copy(
        lastNotifiedMilestoneDays = milestone,
        status = ReminderStatus.ACTIVE,
        updatedAt = System.currentTimeMillis(),
      ).toEntity(),
    )
  }

  suspend fun deleteReminder(id: Long) = dao.deleteById(id)
}
