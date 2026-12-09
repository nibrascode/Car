package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.HealthArea
import com.nibrascode.araba.core.model.HealthAreaAssessment
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.ScheduleStatus
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VehicleHealthReport
import java.util.concurrent.TimeUnit

object VehicleHealthCalculator {

  private const val DUE_SOON_DAYS = 14
  private const val DUE_SOON_KM = 1_000
  private const val DOC_ATTENTION_DAYS = 30

  fun scheduleStatus(
    schedule: MaintenanceSchedule,
    currentOdometerKm: Int,
    nowMillis: Long = System.currentTimeMillis(),
  ): ScheduleStatus {
    val nextKm = schedule.nextServiceMileageKm
    val nextDate = schedule.nextServiceDateMillis
    if (nextKm == null && nextDate == null) return ScheduleStatus.UNKNOWN

    val kmRemaining = nextKm?.minus(currentOdometerKm)
    val daysRemaining = nextDate?.let { TimeUnit.MILLISECONDS.toDays(it - nowMillis).toInt() }

    if ((kmRemaining != null && kmRemaining <= 0) || (daysRemaining != null && daysRemaining <= 0)) {
      return ScheduleStatus.OVERDUE
    }
    if ((kmRemaining != null && kmRemaining <= DUE_SOON_KM) || (daysRemaining != null && daysRemaining <= DUE_SOON_DAYS)) {
      return ScheduleStatus.DUE_SOON
    }
    return ScheduleStatus.UPCOMING
  }

  fun evaluate(
    vehicle: Vehicle,
    schedules: List<MaintenanceSchedule>,
    maintenanceRecords: List<MaintenanceRecord>,
    tireRecords: List<TireRecord>,
    documents: List<VehicleDocument>,
    nowMillis: Long = System.currentTimeMillis(),
  ): VehicleHealthReport {
    val areas = listOf(
      evaluateMaintenanceOverall(vehicle, schedules, maintenanceRecords, nowMillis),
      evaluateItemSpecific(
        area = HealthArea.OIL,
        types = setOf(MaintenanceItemType.ENGINE_OIL, MaintenanceItemType.OIL_FILTER),
        vehicle = vehicle,
        schedules = schedules,
        records = maintenanceRecords,
        nowMillis = nowMillis,
      ),
      evaluateTires(vehicle, schedules, maintenanceRecords, tireRecords, nowMillis),
      evaluateItemSpecific(
        area = HealthArea.BRAKES,
        types = setOf(
          MaintenanceItemType.BRAKE_PADS,
          MaintenanceItemType.BRAKE_DISCS,
          MaintenanceItemType.BRAKE_FLUID,
          MaintenanceItemType.BRAKE_INSPECTION,
        ),
        vehicle = vehicle,
        schedules = schedules,
        records = maintenanceRecords,
        nowMillis = nowMillis,
      ),
      evaluateItemSpecific(
        area = HealthArea.BATTERY,
        types = setOf(MaintenanceItemType.BATTERY),
        vehicle = vehicle,
        schedules = schedules,
        records = maintenanceRecords,
        nowMillis = nowMillis,
      ),
      evaluateDocumentCategory(
        area = HealthArea.INSURANCE,
        categories = setOf(DocumentCategory.INSURANCE),
        documents = documents,
        nowMillis = nowMillis,
      ),
      evaluateDocumentCategory(
        area = HealthArea.INSPECTION,
        categories = setOf(DocumentCategory.INSPECTION),
        documents = documents,
        nowMillis = nowMillis,
      ),
      evaluateDocumentCategory(
        area = HealthArea.DOCUMENTS,
        categories = setOf(DocumentCategory.REGISTRATION),
        documents = documents,
        nowMillis = nowMillis,
      ),
    )

    val overall = when {
      areas.any { it.state == HealthState.OVERDUE } -> HealthState.OVERDUE
      areas.any { it.state == HealthState.ATTENTION_REQUIRED } -> HealthState.ATTENTION_REQUIRED
      areas.any { it.state == HealthState.HEALTHY } -> HealthState.HEALTHY
      else -> HealthState.UNKNOWN
    }

    return VehicleHealthReport(
      vehicleId = vehicle.id,
      overallState = overall,
      areas = areas,
      generatedAtMillis = nowMillis,
      overallScorePercent = computeScorePercent(areas),
    )
  }

  fun computeScorePercent(areas: List<HealthAreaAssessment>): Int {
    val known = areas.filter { it.state != HealthState.UNKNOWN }
    if (known.isEmpty()) return 50
    val raw = known.sumOf { area ->
      when (area.state) {
        HealthState.HEALTHY -> 100
        HealthState.ATTENTION_REQUIRED -> 58
        HealthState.OVERDUE -> 18
        HealthState.UNKNOWN -> 50
      }
    }.toDouble() / known.size.toDouble()
    return kotlin.math.round(raw).toInt().coerceIn(0, 100)
  }

  private fun evaluateMaintenanceOverall(
    vehicle: Vehicle,
    schedules: List<MaintenanceSchedule>,
    records: List<MaintenanceRecord>,
    nowMillis: Long,
  ): HealthAreaAssessment {
    if (schedules.isEmpty() && records.isEmpty()) {
      return HealthAreaAssessment(HealthArea.MAINTENANCE, HealthState.UNKNOWN, 0, "no_records")
    }
    val statuses = schedules.map { scheduleStatus(it, vehicle.currentOdometerKm, nowMillis) }
    val state = when {
      statuses.any { it == ScheduleStatus.OVERDUE } -> HealthState.OVERDUE
      statuses.any { it == ScheduleStatus.DUE_SOON } -> HealthState.ATTENTION_REQUIRED
      statuses.any { it == ScheduleStatus.UPCOMING } || records.isNotEmpty() -> HealthState.HEALTHY
      else -> HealthState.UNKNOWN
    }
    return HealthAreaAssessment(
      area = HealthArea.MAINTENANCE,
      state = state,
      evidenceCount = schedules.size + records.size,
      detailKey = when (state) {
        HealthState.OVERDUE -> "schedule_overdue"
        HealthState.ATTENTION_REQUIRED -> "schedule_due_soon"
        HealthState.HEALTHY -> "records_up_to_date"
        HealthState.UNKNOWN -> "no_records"
      },
    )
  }

  private fun evaluateItemSpecific(
    area: HealthArea,
    types: Set<MaintenanceItemType>,
    vehicle: Vehicle,
    schedules: List<MaintenanceSchedule>,
    records: List<MaintenanceRecord>,
    nowMillis: Long,
  ): HealthAreaAssessment {
    val matchingSchedules = schedules.filter { it.itemType in types }
    val matchingRecords = records.filter { it.itemType in types }
    if (matchingSchedules.isEmpty() && matchingRecords.isEmpty()) {
      return HealthAreaAssessment(area, HealthState.UNKNOWN, 0, "no_records")
    }
    val statuses = matchingSchedules.map { scheduleStatus(it, vehicle.currentOdometerKm, nowMillis) }
    val nearestDays = matchingSchedules.mapNotNull { s ->
      s.nextServiceDateMillis?.let { TimeUnit.MILLISECONDS.toDays(it - nowMillis).toInt() }
    }.minOrNull()
    val nearestKm = matchingSchedules.mapNotNull { s ->
      s.nextServiceMileageKm?.minus(vehicle.currentOdometerKm)
    }.minOrNull()

    val state = when {
      statuses.any { it == ScheduleStatus.OVERDUE } -> HealthState.OVERDUE
      statuses.any { it == ScheduleStatus.DUE_SOON } -> HealthState.ATTENTION_REQUIRED
      statuses.any { it == ScheduleStatus.UPCOMING } || matchingRecords.isNotEmpty() -> HealthState.HEALTHY
      else -> HealthState.UNKNOWN
    }
    return HealthAreaAssessment(
      area = area,
      state = state,
      evidenceCount = matchingSchedules.size + matchingRecords.size,
      detailKey = when (state) {
        HealthState.OVERDUE -> "schedule_overdue"
        HealthState.ATTENTION_REQUIRED -> "schedule_due_soon"
        HealthState.HEALTHY -> "records_up_to_date"
        HealthState.UNKNOWN -> "no_records"
      },
      daysRemaining = nearestDays,
      kmRemaining = nearestKm,
    )
  }

  private fun evaluateTires(
    vehicle: Vehicle,
    schedules: List<MaintenanceSchedule>,
    records: List<MaintenanceRecord>,
    tireRecords: List<TireRecord>,
    nowMillis: Long,
  ): HealthAreaAssessment {
    val tireSchedules = schedules.filter { it.itemType.group == MaintenanceGroup.TIRES }
    val tireMaintRecords = records.filter { it.itemType.group == MaintenanceGroup.TIRES }
    val totalEvidence = tireRecords.size + tireSchedules.size + tireMaintRecords.size
    if (totalEvidence == 0) {
      return HealthAreaAssessment(HealthArea.TIRES, HealthState.UNKNOWN, 0, "no_records")
    }

    val lastReplacementMillis = tireRecords
      .filter { it.actionType == TireActionType.REPLACEMENT }
      .maxOfOrNull { it.dateMillis }
    val activeTireRecords = if (lastReplacementMillis != null) {
      tireRecords.filter { it.dateMillis >= lastReplacementMillis }
    } else {
      tireRecords
    }
    val latestDotCode = activeTireRecords.filter { it.dotCode.isNotBlank() }.maxByOrNull { it.dateMillis }?.dotCode
    val dotAgeSafety = latestDotCode?.let { TireSafetyCalculator.decodeDotCodeAtMillis(it, nowMillis)?.safety }

    val statuses = tireSchedules.map { scheduleStatus(it, vehicle.currentOdometerKm, nowMillis) }
    val tireCritical = activeTireRecords.any { record ->
      record.conditionStatus == TireConditionStatus.REPLACE_SOON ||
        (record.treadDepthMm != null && record.treadDepthMm < 2.0)
    } || dotAgeSafety == TireAgeSafety.EXPIRED_REPLACE

    val tireWorn = activeTireRecords.any { record ->
      record.conditionStatus == TireConditionStatus.WORN ||
        record.conditionStatus == TireConditionStatus.FAIR ||
        (record.treadDepthMm != null && record.treadDepthMm < 3.5)
    } || dotAgeSafety == TireAgeSafety.AGING_INSPECT

    val state = when {
      tireCritical || statuses.any { it == ScheduleStatus.OVERDUE } -> HealthState.OVERDUE
      tireWorn || statuses.any { it == ScheduleStatus.DUE_SOON } -> HealthState.ATTENTION_REQUIRED
      else -> HealthState.HEALTHY
    }
    return HealthAreaAssessment(
      area = HealthArea.TIRES,
      state = state,
      evidenceCount = totalEvidence,
      detailKey = when {
        tireCritical -> "tire_replace_critical"
        tireWorn -> "tire_attention"
        state == HealthState.OVERDUE -> "schedule_overdue"
        state == HealthState.ATTENTION_REQUIRED -> "schedule_due_soon"
        else -> "records_up_to_date"
      },
    )
  }

  private fun evaluateDocumentCategory(
    area: HealthArea,
    categories: Set<DocumentCategory>,
    documents: List<VehicleDocument>,
    nowMillis: Long,
  ): HealthAreaAssessment {
    val matching = documents.filter { it.category in categories }
    if (matching.isEmpty()) {
      return HealthAreaAssessment(area, HealthState.UNKNOWN, 0, "no_document")
    }
    val withExpiry = matching.mapNotNull { it.expiryDateMillis }
    if (withExpiry.isEmpty()) {
      return HealthAreaAssessment(area, HealthState.HEALTHY, matching.size, "document_stored_no_expiry")
    }
    val minDays = withExpiry.minOf { TimeUnit.MILLISECONDS.toDays(it - nowMillis).toInt() }
    val state = when {
      minDays < 0 -> HealthState.OVERDUE
      minDays <= DOC_ATTENTION_DAYS -> HealthState.ATTENTION_REQUIRED
      else -> HealthState.HEALTHY
    }
    return HealthAreaAssessment(
      area = area,
      state = state,
      evidenceCount = matching.size,
      detailKey = when (state) {
        HealthState.OVERDUE -> "document_expired"
        HealthState.ATTENTION_REQUIRED -> "document_expiring_soon"
        HealthState.HEALTHY -> "document_valid"
        HealthState.UNKNOWN -> "no_document"
      },
      daysRemaining = minDays,
    )
  }
}
