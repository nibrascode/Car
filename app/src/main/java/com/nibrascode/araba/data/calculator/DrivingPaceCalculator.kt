package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.DrivingPacePrediction
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.Vehicle
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

object DrivingPaceCalculator {

  fun compute(
    vehicle: Vehicle,
    fuelLogs: List<FuelLog>,
    evSessions: List<EvChargingSession>,
    trips: List<TripLog>,
    schedules: List<MaintenanceSchedule>,
    nowMillis: Long = System.currentTimeMillis(),
  ): DrivingPacePrediction? {
    val dayMs = TimeUnit.DAYS.toMillis(1).toDouble()

    val sortedOdoPoints = buildList {
      fuelLogs.filter { it.vehicleId == vehicle.id && it.odometerKm > 0 }
        .forEach { add(it.dateMillis to it.odometerKm) }
      evSessions.filter { it.vehicleId == vehicle.id && it.odometerKm > 0 }
        .forEach { add(it.dateMillis to it.odometerKm) }
      if (vehicle.currentOdometerKm > 0) {
        add(vehicle.odometerUpdatedAt to vehicle.currentOdometerKm)
      }
    }.sortedWith(compareBy<Pair<Long, Int>>({ it.first }, { it.second }))

    val odoPoints = if (sortedOdoPoints.size >= 2) {
      val latestOdo = sortedOdoPoints.last().second
      val filtered = mutableListOf<Pair<Long, Int>>()
      for (pt in sortedOdoPoints) {
        if (pt.second > latestOdo) continue
        val prev = filtered.lastOrNull()
        if (prev == null || pt.second >= prev.second) {
          filtered += pt
        }
      }
      filtered
    } else {
      sortedOdoPoints
    }

    var avgDailyKm = 0.0
    var spanDays = 0

    if (odoPoints.size >= 2) {
      val latest = odoPoints.last()
      val ninetyDaysAgo = nowMillis - TimeUnit.DAYS.toMillis(90)
      val recentAnchor = odoPoints.firstOrNull { pt ->
        pt.first >= ninetyDaysAgo &&
          (latest.first - pt.first) >= TimeUnit.DAYS.toMillis(3) &&
          latest.second > pt.second
      }
      val anchor = recentAnchor ?: odoPoints.first()
      val kmDiff = (latest.second - anchor.second).coerceAtLeast(0)
      val daysDiff = ((latest.first - anchor.first) / dayMs)
      if (kmDiff > 0 && daysDiff >= 1.0) {
        avgDailyKm = kmDiff / daysDiff
        spanDays = daysDiff.roundToInt().coerceAtLeast(1)
      }
    }

    // Fallback to logged trips over recent window if odometer pairs aren't enough
    if (avgDailyKm <= 0.0) {
      val recentTrips = trips.filter { it.vehicleId == vehicle.id && it.distanceKm > 0 }
        .sortedBy { it.startDateMillis }
      if (recentTrips.isNotEmpty()) {
        val totalKm = recentTrips.sumOf { it.distanceKm }
        val minTs = recentTrips.first().startDateMillis
        val daysSinceFirst = (((nowMillis - minTs) / dayMs)).coerceAtLeast(7.0)
        avgDailyKm = totalKm / daysSinceFirst
        spanDays = daysSinceFirst.roundToInt()
      }
    }

    if (avgDailyKm <= 0.1) return null

    // Clamp outlier pace cleanly for sanity
    val safeDaily = avgDailyKm.coerceIn(1.0, 2000.0)
    val weeklyKm = (safeDaily * 7.0).roundToInt()
    val monthlyKm = (safeDaily * 30.0).roundToInt()

    // Find soonest upcoming mileage-based maintenance schedule
    val candidate = schedules
      .filter { it.vehicleId == vehicle.id && it.nextServiceMileageKm != null }
      .map { sch ->
        val remKm = sch.nextServiceMileageKm!! - vehicle.currentOdometerKm
        sch to remKm
      }
      .minByOrNull { it.second }

    val soonestRemaining = candidate?.second
    val estimatedDays = soonestRemaining?.let { rem ->
      if (rem <= 0) 0 else ceil(rem / safeDaily).toInt().coerceAtLeast(1)
    }

    return DrivingPacePrediction(
      averageDailyKm = safeDaily,
      weeklyKm = weeklyKm,
      monthlyKm = monthlyKm,
      sampleSpanDays = spanDays,
      soonestItemType = candidate?.first?.itemType,
      soonestCustomTitle = candidate?.first?.customTitle.orEmpty(),
      soonestRemainingKm = soonestRemaining,
      estimatedDaysUntilDue = estimatedDays,
    )
  }
}
