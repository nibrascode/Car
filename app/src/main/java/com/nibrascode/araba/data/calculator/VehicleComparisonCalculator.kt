package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.RepairVsKeepAdvice
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleComparisonMetrics
import com.nibrascode.araba.core.model.VehicleDocument
import java.time.Instant
import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.roundToInt

object VehicleComparisonCalculator {

  fun compareVehicles(
    vehicles: List<Vehicle>,
    fuelLogs: List<FuelLog>,
    evSessions: List<EvChargingSession>,
    maintenanceRecords: List<MaintenanceRecord>,
    schedules: List<MaintenanceSchedule>,
    tireRecords: List<TireRecord>,
    repairRecords: List<RepairRecord>,
    manualExpenses: List<ExpenseRecord>,
    documents: List<VehicleDocument>,
    trips: List<TripLog>,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<VehicleComparisonMetrics> {
    val currentYear = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).year

    return vehicles.map { vehicle ->
      val vFuel = fuelLogs.filter { it.vehicleId == vehicle.id }
      val vEv = evSessions.filter { it.vehicleId == vehicle.id }
      val vMaint = maintenanceRecords.filter { it.vehicleId == vehicle.id }
      val vSched = schedules.filter { it.vehicleId == vehicle.id }
      val vTires = tireRecords.filter { it.vehicleId == vehicle.id }
      val vRepairs = repairRecords.filter { it.vehicleId == vehicle.id }
      val vManual = manualExpenses.filter { it.vehicleId == vehicle.id }
      val vDocs = documents.filter { it.vehicleId == vehicle.id }
      val vTrips = trips.filter { it.vehicleId == vehicle.id }

      val fuelAndEvCost = vFuel.sumOf { it.totalAmount } + vEv.sumOf { it.totalCost }
      val maintAndTireCost = vMaint.sumOf { it.cost } + vTires.sumOf { it.cost }
      val repairCost = vRepairs.sumOf { it.totalCost }
      val otherCost = vManual.sumOf { it.amount }
      val totalCost = fuelAndEvCost + maintAndTireCost + repairCost + otherCost

      val allOdos = buildList {
        addAll(vFuel.map { it.odometerKm })
        addAll(vEv.map { it.odometerKm })
        addAll(vMaint.map { it.odometerKm })
        addAll(vTires.map { it.odometerKm })
        addAll(vRepairs.map { it.odometerKm })
        if (vehicle.currentOdometerKm > 0) add(vehicle.currentOdometerKm)
      }.filter { it > 0 }

      val odoSpanKm = if (allOdos.size >= 2) (allOdos.max() - allOdos.min()).coerceAtLeast(0) else 0
      val tripDistKm = vTrips.sumOf { it.distanceKm }
      val loggedDistanceKm = maxOf(odoSpanKm, tripDistKm)

      val costPer100Km = if (loggedDistanceKm > 0 && totalCost > 0.0) {
        (totalCost / loggedDistanceKm.toDouble()) * 100.0
      } else null

      val fuelSummary = FuelAnalyticsCalculator.compute(vFuel, vehicle.currentOdometerKm)
      val evSummary = EvChargingAnalyticsCalculator.compute(vEv, vFuel)

      val healthReport = VehicleHealthCalculator.evaluate(
        vehicle = vehicle,
        schedules = vSched,
        maintenanceRecords = vMaint,
        tireRecords = vTires,
        documents = vDocs,
        nowMillis = nowMillis,
      )
      val knownAreas = healthReport.areas.filter { it.state != HealthState.UNKNOWN }
      val healthScore = if (knownAreas.isEmpty()) {
        50
      } else {
        val raw = knownAreas.sumOf { area ->
          when (area.state) {
            HealthState.HEALTHY -> 100
            HealthState.ATTENTION_REQUIRED -> 60
            HealthState.OVERDUE -> 20
            HealthState.UNKNOWN -> 50
          }
        }.toDouble() / knownAreas.size.toDouble()
        raw.roundToInt().coerceIn(0, 100)
      }

      val ageYears = (currentYear - vehicle.modelYear).coerceAtLeast(0)
      val basePrice = vehicle.purchasePrice?.takeIf { it > 0.0 }
      val estimatedValue = basePrice?.let { price ->
        val depreciated = price * (0.88).pow(ageYears.coerceAtMost(15))
        depreciated.coerceAtLeast(price * 0.15)
      }

      val repairToValueRatio = if (estimatedValue != null && estimatedValue > 0.0) {
        (repairCost / estimatedValue) * 100.0
      } else null

      val advice = when {
        repairToValueRatio != null && repairToValueRatio >= 50.0 -> RepairVsKeepAdvice.CONSIDER_REPLACEMENT
        repairToValueRatio != null && repairToValueRatio >= 25.0 -> RepairVsKeepAdvice.MONITOR_COSTS
        totalCost > 0.0 && repairCost > totalCost * 0.55 && vRepairs.size >= 3 -> RepairVsKeepAdvice.CONSIDER_REPLACEMENT
        vRepairs.size >= 3 || (knownAreas.isNotEmpty() && healthScore < 55) -> RepairVsKeepAdvice.MONITOR_COSTS
        else -> RepairVsKeepAdvice.KEEP_HEALTHY
      }

      VehicleComparisonMetrics(
        vehicle = vehicle,
        totalOwnershipCost = totalCost,
        fuelAndEvCost = fuelAndEvCost,
        maintenanceAndTireCost = maintAndTireCost,
        repairCost = repairCost,
        repairCount = vRepairs.size,
        totalLoggedDistanceKm = loggedDistanceKm,
        costPer100Km = costPer100Km,
        avgLitersPer100Km = fuelSummary.averageLitersPer100Km,
        avgKwhPer100Km = evSummary.averageKwhPer100Km,
        healthScorePercent = healthScore,
        estimatedMarketValue = estimatedValue,
        repairToValueRatioPercent = repairToValueRatio,
        advice = advice,
      )
    }
  }
}
