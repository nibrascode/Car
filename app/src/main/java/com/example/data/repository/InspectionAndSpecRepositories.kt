package com.example.data.repository

import com.example.core.database.InspectionReportDao
import com.example.core.database.VehicleTechSpecDao
import com.example.core.database.toDomain
import com.example.core.database.toEntity
import com.example.core.model.InspectionReport
import com.example.core.model.VehicleTechnicalSpecs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InspectionRepository @Inject constructor(
  private val dao: InspectionReportDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<List<InspectionReport>> =
    dao.observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

  fun observeAll(): Flow<List<InspectionReport>> =
    dao.observeAll().map { list -> list.map { it.toDomain() } }

  suspend fun saveReport(report: InspectionReport): Long = dao.upsert(report.toEntity())

  suspend fun deleteReport(id: Long) {
    dao.deleteById(id)
  }
}

@Singleton
class VehicleTechSpecRepository @Inject constructor(
  private val dao: VehicleTechSpecDao,
) {
  fun observeForVehicle(vehicleId: Long): Flow<VehicleTechnicalSpecs?> =
    dao.observeForVehicle(vehicleId).map { it?.toDomain() }

  suspend fun saveSpecs(specs: VehicleTechnicalSpecs) {
    dao.upsert(specs.toEntity())
  }
}
