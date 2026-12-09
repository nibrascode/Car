package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType

data class TripSummary(
  val totalTrips: Int = 0,
  val totalDistanceKm: Int = 0,
  val businessDistanceKm: Int = 0,
  val personalDistanceKm: Int = 0,
  val estimatedTotalCost: Double = 0.0,
  val avgLitersPer100Km: Double? = null,
  val costPerKm: Double? = null,
  val ecoTripCount: Int = 0,
)

object TripCalculator {
  val checklistItemKeys: List<String> = listOf(
    "tires", "spare", "oil", "coolant", "brakes",
    "lights", "wipers", "battery", "docs", "kit",
  )

  fun summarize(trips: List<TripLog>, fuelLogs: List<FuelLog>): TripSummary {
    if (trips.isEmpty()) return TripSummary()
    val analytics = FuelAnalyticsCalculator.compute(fuelLogs, null)
    val latestPricePerLiter = fuelLogs
      .sortedByDescending { it.dateMillis }
      .firstNotNullOfOrNull { log ->
        when {
          log.pricePerLiter > 0.0 -> log.pricePerLiter
          log.liters > 0.0 && log.totalAmount > 0.0 -> log.totalAmount / log.liters
          else -> null
        }
      }
      ?: if (analytics.totalLiters > 0.0 && analytics.totalCost > 0.0) {
        analytics.totalCost / analytics.totalLiters
      } else {
        null
      }
    val baselineAvgL100 = analytics.averageLitersPer100Km

    var totalKm = 0
    var bizKm = 0
    var personalKm = 0
    var totalCost = 0.0
    var directFuelLiters = 0.0
    var directFuelKm = 0

    for (trip in trips) {
      totalKm += trip.distanceKm
      if (trip.tripType == TripType.BUSINESS) {
        bizKm += trip.distanceKm
      } else {
        personalKm += trip.distanceKm
      }
      totalCost += estimateTripCost(trip, baselineAvgL100, latestPricePerLiter)
      val liters = trip.fuelUsedLiters
      if (liters != null && liters > 0.0 && trip.distanceKm > 0) {
        directFuelLiters += liters
        directFuelKm += trip.distanceKm
      }
    }

    val effectiveAvgL100 = if (directFuelKm > 0 && directFuelLiters > 0.0) {
      (directFuelLiters / directFuelKm.toDouble()) * 100.0
    } else {
      baselineAvgL100
    }

    val ecoCount = if (effectiveAvgL100 != null && effectiveAvgL100 > 0.0) {
      trips.count { t ->
        val l100 = perTripLitersPer100Km(t)
        l100 != null && l100 <= effectiveAvgL100 * 0.95
      }
    } else 0

    val costPerKm = if (totalKm > 0 && totalCost > 0.0) totalCost / totalKm.toDouble() else null

    return TripSummary(
      totalTrips = trips.size,
      totalDistanceKm = totalKm,
      businessDistanceKm = bizKm,
      personalDistanceKm = personalKm,
      estimatedTotalCost = totalCost,
      avgLitersPer100Km = effectiveAvgL100,
      costPerKm = costPerKm,
      ecoTripCount = ecoCount,
    )
  }

  fun perTripLitersPer100Km(trip: TripLog): Double? {
    val liters = trip.fuelUsedLiters ?: return null
    if (liters <= 0.0 || trip.distanceKm <= 0) return null
    return (liters / trip.distanceKm.toDouble()) * 100.0
  }

  fun estimateTripCost(
    trip: TripLog,
    avgLitersPer100Km: Double?,
    latestPricePerLiter: Double?,
  ): Double {
    val liters = trip.fuelUsedLiters ?: avgLitersPer100Km?.let { (trip.distanceKm * it) / 100.0 }
    val fuelCost = if (liters != null && latestPricePerLiter != null) liters * latestPricePerLiter else 0.0
    return fuelCost + trip.extraCosts
  }
}
