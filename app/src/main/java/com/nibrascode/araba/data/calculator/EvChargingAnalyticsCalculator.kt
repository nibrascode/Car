package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.EvChargingAnalyticsSummary
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.FuelLog

object EvChargingAnalyticsCalculator {
  fun compute(
    sessions: List<EvChargingSession>,
    fuelLogs: List<FuelLog> = emptyList(),
  ): EvChargingAnalyticsSummary {
    if (sessions.isEmpty()) return EvChargingAnalyticsSummary()

    val totalEnergy = sessions.sumOf { it.energyKwh }
    val totalCost = sessions.sumOf { it.totalCost }

    val sorted = sessions.sortedWith(compareBy<EvChargingSession> { it.odometerKm }.thenBy { it.dateMillis })
    var intervalKwh = 0.0
    var intervalCost = 0.0
    var intervalKm = 0

    for (i in 1 until sorted.size) {
      val prev = sorted[i - 1]
      val curr = sorted[i]
      val deltaKm = curr.odometerKm - prev.odometerKm
      if (deltaKm > 0) {
        intervalKm += deltaKm
        intervalKwh += curr.energyKwh
        intervalCost += curr.totalCost
      }
    }

    val avgKwhPer100 = if (intervalKm > 0 && intervalKwh > 0.0) {
      (intervalKwh / intervalKm) * 100.0
    } else null

    val costPer100 = if (intervalKm > 0 && intervalCost >= 0.0) {
      (intervalCost / intervalKm) * 100.0
    } else null

    val petrolCostPerKm = FuelAnalyticsCalculator.compute(fuelLogs, null).costPerKm
    val savings = if (petrolCostPerKm != null && intervalKm > 0) {
      val equivalentPetrolCost = petrolCostPerKm * intervalKm
      (equivalentPetrolCost - intervalCost).takeIf { it > 0.0 }
    } else null

    return EvChargingAnalyticsSummary(
      sessionCount = sessions.size,
      totalEnergyKwh = totalEnergy,
      totalCost = totalCost,
      averageKwhPer100Km = avgKwhPer100,
      costPer100Km = costPer100,
      estimatedPetrolBaselineCostSavings = savings,
    )
  }
}
