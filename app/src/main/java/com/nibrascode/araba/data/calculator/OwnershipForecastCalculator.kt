package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.OwnershipForecastSummary
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.Vehicle
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object OwnershipForecastCalculator {
  val summerKeys: List<String> = listOf("ac", "coolant", "tires", "battery", "wipers")
  val winterKeys: List<String> = listOf("battery", "antifreeze", "tires", "defrost", "kit")

  fun compute(
    vehicle: Vehicle,
    fuelLogs: List<FuelLog>,
    evSessions: List<EvChargingSession>,
    maintenanceRecords: List<MaintenanceRecord>,
    schedules: List<MaintenanceSchedule>,
    trips: List<TripLog> = emptyList(),
    nowMillis: Long = System.currentTimeMillis(),
  ): OwnershipForecastSummary {
    val odoSamples = buildList {
      fuelLogs.forEach { add(it.dateMillis to it.odometerKm) }
      evSessions.forEach { add(it.dateMillis to it.odometerKm) }
      maintenanceRecords.forEach { add(it.serviceDateMillis to it.odometerKm) }
      trips.forEach { tr ->
        val endOdo = tr.endOdometerKm
        if (endOdo != null) add(tr.startDateMillis to endOdo)
      }
    }.sortedBy { it.first }

    val earliest = odoSamples.firstOrNull()
    val latest = odoSamples.lastOrNull()
    val daysSpan = if (earliest != null && latest != null) {
      ((latest.first - earliest.first).toDouble() / TimeUnit.DAYS.toMillis(1)).coerceAtLeast(0.0)
    } else 0.0
    val kmSpan = if (earliest != null && latest != null) {
      (latest.second - earliest.second).coerceAtLeast(0)
    } else 0

    if (daysSpan < 1.0 || kmSpan <= 0) {
      return OwnershipForecastSummary(hasReliableTelemetry = false)
    }

    val monthlyKmDouble = (kmSpan.toDouble() / daysSpan) * 30.0
    val monthlyKm = monthlyKmDouble.roundToInt().coerceAtLeast(1)

    val fuelSummary = FuelAnalyticsCalculator.compute(fuelLogs, vehicle.currentOdometerKm, nowMillis)
    val evSummary = EvChargingAnalyticsCalculator.compute(evSessions, fuelLogs)

    val fuelCostPerKm = fuelSummary.costPerKm ?: if (fuelLogs.size >= 2) {
      val sortedFuel = fuelLogs.sortedBy { it.odometerKm }
      val span = (sortedFuel.last().odometerKm - sortedFuel.first().odometerKm)
      if (span > 0) sortedFuel.drop(1).sumOf { it.totalAmount } / span.toDouble() else 0.0
    } else 0.0
    val evCostPerKm = (evSummary.costPer100Km ?: 0.0) / 100.0
    val energyCostPerKm = fuelCostPerKm + evCostPerKm

    val projectedFuel6M = energyCostPerKm * monthlyKmDouble * 6.0
    val projectedFuel12M = energyCostPerKm * monthlyKmDouble * 12.0

    val avgCostByItem = maintenanceRecords
      .filter { it.cost > 0.0 }
      .groupBy { it.itemType }
      .mapValues { (_, list) -> list.map { it.cost }.average() }
    val globalAvgMaintCost = maintenanceRecords.filter { it.cost > 0.0 }.map { it.cost }.takeIf { it.isNotEmpty() }?.average() ?: 0.0

    val horizon6MDate = nowMillis + TimeUnit.DAYS.toMillis(180)
    val horizon12MDate = nowMillis + TimeUnit.DAYS.toMillis(365)
    val horizon6MOdo = vehicle.currentOdometerKm + (monthlyKmDouble * 6.0).roundToInt()
    val horizon12MOdo = vehicle.currentOdometerKm + (monthlyKmDouble * 12.0).roundToInt()

    var due6Count = 0
    val due6Items = mutableListOf<MaintenanceItemType>()
    var maint6Cost = 0.0
    var maint12Cost = 0.0

    for (sch in schedules) {
      val estItemCost = avgCostByItem[sch.itemType] ?: globalAvgMaintCost
      val isDue6M = (sch.nextServiceDateMillis != null && sch.nextServiceDateMillis <= horizon6MDate) ||
        (sch.nextServiceMileageKm != null && sch.nextServiceMileageKm <= horizon6MOdo)
      val isDue12M = isDue6M ||
        (sch.nextServiceDateMillis != null && sch.nextServiceDateMillis <= horizon12MDate) ||
        (sch.nextServiceMileageKm != null && sch.nextServiceMileageKm <= horizon12MOdo)
      if (isDue6M) {
        due6Count += 1
        due6Items += sch.itemType
        maint6Cost += estItemCost
      }
      if (isDue12M) {
        maint12Cost += estItemCost
      }
    }

    return OwnershipForecastSummary(
      estimatedMonthlyKm = monthlyKm,
      projectedFuelCost6M = projectedFuel6M,
      projectedFuelCost12M = projectedFuel12M,
      projectedMaintenanceCost6M = maint6Cost,
      projectedMaintenanceCost12M = maint12Cost,
      projectedTotal6M = projectedFuel6M + maint6Cost,
      projectedTotal12M = projectedFuel12M + maint12Cost,
      estimatedDueItemsNext6M = due6Count,
      dueItemTypesNext6M = due6Items.distinct(),
      hasReliableTelemetry = true,
    )
  }

  data class OwnershipCostInsight(
    val projectedCostPerKm: Double? = null,
    val repairSpendLast12M: Double = 0.0,
    val annualizedTotalEstimate: Double = 0.0,
  )

  fun computeCostInsight(
    forecast: OwnershipForecastSummary,
    repairs: List<com.nibrascode.araba.core.model.RepairRecord>,
    nowMillis: Long = System.currentTimeMillis(),
  ): OwnershipCostInsight {
    val cutoff12M = nowMillis - TimeUnit.DAYS.toMillis(365)
    val repair12M = repairs.filter { it.dateMillis >= cutoff12M }.sumOf { it.totalCost }
    val annualKm = forecast.estimatedMonthlyKm * 12.0
    val annualizedTotal = forecast.projectedTotal12M + repair12M
    val costPerKm = if (forecast.hasReliableTelemetry && annualKm > 0.0 && annualizedTotal > 0.0) {
      annualizedTotal / annualKm
    } else null
    return OwnershipCostInsight(
      projectedCostPerKm = costPerKm,
      repairSpendLast12M = repair12M,
      annualizedTotalEstimate = annualizedTotal,
    )
  }
}
