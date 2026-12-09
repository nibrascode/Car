package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.ResalePassportOptions
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VehicleHealthReport

object ResaleReadinessCalculator {

  fun computeReadinessScore(
    health: VehicleHealthReport?,
    maintenanceRecords: List<MaintenanceRecord>,
    repairRecords: List<RepairRecord>,
    tireRecords: List<TireRecord>,
    documents: List<VehicleDocument>,
  ): Int {
    var score = 20
    score += when (health?.overallState) {
      HealthState.HEALTHY -> 30
      HealthState.ATTENTION_REQUIRED -> 18
      HealthState.OVERDUE -> 5
      HealthState.UNKNOWN, null -> 10
    }
    score += (maintenanceRecords.size.coerceAtMost(5) * 4) // up to +20
    if (tireRecords.isNotEmpty()) score += 10
    if (documents.isNotEmpty()) score += 10
    if (repairRecords.any { it.confirmedDiagnosis.isNotBlank() || it.workshop.isNotBlank() } || repairRecords.isEmpty()) {
      score += 10
    }
    return score.coerceIn(0, 100)
  }

  fun buildShareableSummary(
    vehicle: Vehicle,
    readinessScore: Int,
    health: VehicleHealthReport?,
    maintenanceCount: Int,
    repairCount: Int,
    tireCount: Int,
    docCount: Int,
    options: ResalePassportOptions,
    strings: AppStrings,
  ): String = buildString {
    appendLine("${vehicle.modelYear} ${vehicle.displayTitle} (${vehicle.trim})")
    if (!options.maskPlateAndVin) {
      if (vehicle.registrationPlate.isNotBlank()) appendLine("Plate: ${vehicle.registrationPlate}")
      if (vehicle.vin.isNotBlank()) appendLine("VIN: ${vehicle.vin}")
    }
    appendLine("${strings.dashboardCurrentOdometer}: ${vehicle.currentOdometerKm} ${strings.unitKm}")
    appendLine("${strings.passportReadinessScoreLabel}: $readinessScore%")
    health?.let {
      appendLine("${strings.healthScoreLabel}: ${it.overallScorePercent}% (${strings.healthStateLabel(it.overallState)})")
    }
    appendLine("${strings.maintTabHistory}: $maintenanceCount")
    appendLine("${strings.repairTitle}: $repairCount")
    appendLine("${strings.tireTitle}: $tireCount")
    append("${strings.docVaultTitle}: $docCount")
  }.trim()
}
