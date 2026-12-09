package com.nibrascode.araba.data.repository

import com.nibrascode.araba.core.database.ChecklistDao
import com.nibrascode.araba.core.database.RoadsideIncidentDao
import com.nibrascode.araba.core.database.TripDao
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.database.toEntity
import com.nibrascode.araba.core.model.ChecklistRun
import com.nibrascode.araba.core.model.RoadsideIncident
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.storage.PrivateImageStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TripRepository @Inject constructor(
  private val dao: TripDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<TripLog>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<TripLog>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveTrip(trip: TripLog): Long = dao.insert(trip.toEntity())

  suspend fun deleteTrip(id: Long) = dao.deleteById(id)
}

@Singleton
class ChecklistRepository @Inject constructor(
  private val dao: ChecklistDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<ChecklistRun>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  suspend fun saveRun(run: ChecklistRun): Long = dao.insert(run.toEntity())

  suspend fun deleteRun(id: Long) = dao.deleteById(id)
}

@Singleton
class RoadsideIncidentRepository @Inject constructor(
  private val dao: RoadsideIncidentDao,
  private val privateImageStorage: PrivateImageStorage,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<RoadsideIncident>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  suspend fun saveIncident(incident: RoadsideIncident): Long = dao.insert(incident.toEntity())

  suspend fun deleteIncident(incident: RoadsideIncident) {
    incident.photoPaths.forEach { path ->
      privateImageStorage.deleteIfInternal(path)
    }
    dao.deleteById(incident.id)
  }
}
