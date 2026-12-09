package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.FuelAnalyticsSummary
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelTrendPoint
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

object FuelAnalyticsCalculator {

  fun compute(
    logs: List<FuelLog>,
    currentVehicleOdometerKm: Int?,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): FuelAnalyticsSummary {
    if (logs.isEmpty()) return FuelAnalyticsSummary()

    val sorted = logs.sortedWith(compareBy<FuelLog>({ it.dateMillis }, { it.odometerKm }))
    val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()

    var totalLiters = 0.0
    var totalCost = 0.0
    var monthlyCost = 0.0
    var yearlyCost = 0.0
    var hasInconsistency = false
    var previousOdometer: Int? = null

    for (entry in sorted) {
      totalLiters += max(0.0, entry.liters)
      totalCost += max(0.0, entry.totalAmount)

      val entryDate = Instant.ofEpochMilli(entry.dateMillis).atZone(zoneId).toLocalDate()
      if (entryDate.year == nowDate.year) {
        yearlyCost += max(0.0, entry.totalAmount)
        if (entryDate.monthValue == nowDate.monthValue) {
          monthlyCost += max(0.0, entry.totalAmount)
        }
      }

      val prev = previousOdometer
      if (prev != null && entry.odometerKm < prev) {
        hasInconsistency = true
      }
      previousOdometer = entry.odometerKm
    }

    val trendPoints = mutableListOf<FuelTrendPoint>()
    var validSpanDistanceKm = 0
    var validSpanLiters = 0.0
    var validSpanCost = 0.0

    var anchorFullOdometer: Int? = null
    var accumulatedLiters = 0.0
    var accumulatedCost = 0.0

    for (entry in sorted) {
      if (entry.liters <= 0.0 || entry.odometerKm < 0) continue
      if (anchorFullOdometer == null) {
        if (entry.isFullTank) {
          anchorFullOdometer = entry.odometerKm
          accumulatedLiters = 0.0
          accumulatedCost = 0.0
        }
        continue
      }

      if (entry.odometerKm <= anchorFullOdometer) {
        hasInconsistency = true
        if (entry.isFullTank) {
          anchorFullOdometer = entry.odometerKm
          accumulatedLiters = 0.0
          accumulatedCost = 0.0
        }
        continue
      }

      accumulatedLiters += entry.liters
      accumulatedCost += entry.totalAmount

      if (entry.isFullTank) {
        val distanceKm = entry.odometerKm - anchorFullOdometer
        if (distanceKm in 5..5_000 && accumulatedLiters > 0.0) {
          val lPer100 = (accumulatedLiters / distanceKm) * 100.0
          val kmPerL = distanceKm / accumulatedLiters
          trendPoints += FuelTrendPoint(
            dateMillis = entry.dateMillis,
            odometerKm = entry.odometerKm,
            litersPer100Km = lPer100,
            kmPerLiter = kmPerL,
          )
          validSpanDistanceKm += distanceKm
          validSpanLiters += accumulatedLiters
          validSpanCost += accumulatedCost
        } else if (distanceKm > 5_000) {
          // Very large gap likely implies missing intermediate fuel entries; reset anchor without corrupting average
        }
        anchorFullOdometer = entry.odometerKm
        accumulatedLiters = 0.0
        accumulatedCost = 0.0
      }
    }

    val hasConsistentData = trendPoints.isNotEmpty() && validSpanDistanceKm > 0 && validSpanLiters > 0.0
    val avgLPer100 = if (hasConsistentData) (validSpanLiters / validSpanDistanceKm) * 100.0 else null
    val avgKmPerL = if (hasConsistentData) validSpanDistanceKm / validSpanLiters else null
    val costPerKm = if (hasConsistentData) validSpanCost / validSpanDistanceKm else null
    val latestLPer100 = trendPoints.lastOrNull()?.litersPer100Km
    val spikePercent = if (trendPoints.size >= 2 && latestLPer100 != null) {
      val baselineAvg = trendPoints.dropLast(1).map { it.litersPer100Km }.average()
      if (baselineAvg > 0.1) ((latestLPer100 - baselineAvg) / baselineAvg) * 100.0 else null
    } else null

    val maxFullTankLiters = sorted.filter { it.isFullTank && it.liters > 10.0 }.maxOfOrNull { it.liters }
    val lastFullTank = sorted.lastOrNull { it.isFullTank }

    var hasPostLastFullInconsistency = false
    if (lastFullTank != null) {
      var prevAfterLastFull = lastFullTank.odometerKm
      for (entry in sorted) {
        val isAfterLastFull = entry.dateMillis > lastFullTank.dateMillis ||
          (entry.dateMillis == lastFullTank.dateMillis && entry.odometerKm > lastFullTank.odometerKm)
        if (isAfterLastFull) {
          if (entry.odometerKm < prevAfterLastFull) {
            hasPostLastFullInconsistency = true
            break
          }
          prevAfterLastFull = entry.odometerKm
        }
      }
    }

    val estimatedRangeKm = if (
      hasConsistentData &&
      !hasPostLastFullInconsistency &&
      avgKmPerL != null &&
      avgKmPerL > 0.0 &&
      maxFullTankLiters != null &&
      lastFullTank != null &&
      currentVehicleOdometerKm != null &&
      currentVehicleOdometerKm >= lastFullTank.odometerKm
    ) {
      val kmSinceLastFull = currentVehicleOdometerKm - lastFullTank.odometerKm
      val litersAddedSinceLastFull = sorted
        .filter { it.dateMillis > lastFullTank.dateMillis || (it.dateMillis == lastFullTank.dateMillis && it.odometerKm > lastFullTank.odometerKm) }
        .sumOf { max(0.0, it.liters) }
      val estimatedConsumed = kmSinceLastFull / avgKmPerL
      val remainingLiters = (maxFullTankLiters + litersAddedSinceLastFull - estimatedConsumed).coerceIn(0.0, maxFullTankLiters)
      (remainingLiters * avgKmPerL).roundToInt()
    } else {
      null
    }

    return FuelAnalyticsSummary(
      totalLiters = totalLiters,
      totalCost = totalCost,
      monthlyCost = monthlyCost,
      yearlyCost = yearlyCost,
      averageLitersPer100Km = avgLPer100,
      latestLitersPer100Km = latestLPer100,
      consumptionSpikePercent = spikePercent,
      averageKmPerLiter = avgKmPerL,
      costPerKm = costPerKm,
      estimatedRemainingRangeKm = estimatedRangeKm,
      tankCapacityEstimatedLiters = maxFullTankLiters,
      hasConsistentData = hasConsistentData,
      hasOdometerInconsistency = hasInconsistency,
      trendPoints = trendPoints,
    )
  }
}
