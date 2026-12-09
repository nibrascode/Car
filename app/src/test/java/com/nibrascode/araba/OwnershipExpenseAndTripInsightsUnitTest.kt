package com.nibrascode.araba

import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.BudgetEvaluation
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.OwnershipForecastSummary
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.data.calculator.ExpenseInsightsCalculator
import com.nibrascode.araba.data.calculator.OwnershipForecastCalculator
import com.nibrascode.araba.data.calculator.TripCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class OwnershipExpenseAndTripInsightsUnitTest {

  @Test
  fun ownershipCostInsight_computes12MonthRepairsAndProjectedCostPerKm() {
    val now = 1_765_000_000_000L
    val forecast = OwnershipForecastSummary(
      estimatedMonthlyKm = 1_000,
      projectedTotal12M = 1_800.0,
      hasReliableTelemetry = true,
    )
    val repairs = listOf(
      RepairRecord(
        vehicleId = 1L,
        dateMillis = now - 30L * 86_400_000L,
        odometerKm = 60_000,
        problemDescription = "Alternator belt",
        laborCost = 100.0,
        partsCost = 200.0,
      ),
      RepairRecord(
        vehicleId = 1L,
        dateMillis = now - 500L * 86_400_000L, // > 12M ago
        odometerKm = 40_000,
        problemDescription = "Old brake job",
        laborCost = 300.0,
        partsCost = 300.0,
      ),
    )

    val insight = OwnershipForecastCalculator.computeCostInsight(forecast, repairs, now)
    assertEquals(300.0, insight.repairSpendLast12M, 0.01)
    assertEquals(2100.0, insight.annualizedTotalEstimate, 0.01)
    assertNotNull(insight.projectedCostPerKm)
    assertEquals(2100.0 / 12_000.0, insight.projectedCostPerKm!!, 0.001)
  }

  @Test
  fun expenseInsightsCalculator_computesMonthlyAvgTopCategoryCostPerKmAndPaceOverrun() {
    val zone = ZoneOffset.UTC
    val jan5 = ZonedDateTime.of(2026, 1, 5, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    val feb10 = ZonedDateTime.of(2026, 2, 10, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    val items = listOf(
      UnifiedExpenseItem(1L, "fuel", 1L, "Camry", ExpenseCategory.FUEL, "SOCAR", 200.0, CurrencyCode.USD, jan5, 50_000),
      UnifiedExpenseItem(2L, "fuel", 1L, "Camry", ExpenseCategory.FUEL, "SOCAR", 100.0, CurrencyCode.USD, feb10, 51_000),
      UnifiedExpenseItem(3L, "maint", 1L, "Camry", ExpenseCategory.MAINTENANCE, "Oil", 100.0, CurrencyCode.USD, feb10, 51_000),
    )

    val summary = ExpenseInsightsCalculator.compute(items, tripsDistanceKm = 500, zoneId = zone)
    assertEquals(2, summary.activeMonthsCount)
    assertEquals(200.0, summary.monthlyAverageSpend, 0.01)
    assertEquals(ExpenseCategory.FUEL, summary.topCategory)
    assertEquals(75, summary.topCategorySharePercent)
    assertEquals(0.40, summary.costPerKm!!, 0.001)

    val day10 = ZonedDateTime.of(2026, 3, 10, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    val paceRiskBudget = BudgetEvaluation(
      budget = ExpenseBudget(id = 1L, period = BudgetPeriod.MONTHLY, limitAmount = 300.0),
      spentAmount = 200.0, // 200 in 10 days -> ~620/mo (> 300 * 1.1)
      remainingAmount = 100.0,
      progressRatio = 0.67f,
      percentUsed = 67,
      status = BudgetAlertStatus.ON_TRACK,
      periodKey = "2026-03",
    )
    assertTrue(ExpenseInsightsCalculator.isBudgetPaceOverrun(paceRiskBudget, nowMillis = day10, zoneId = zone))

    val safeBudget = paceRiskBudget.copy(spentAmount = 50.0, percentUsed = 17, progressRatio = 0.17f)
    assertFalse(ExpenseInsightsCalculator.isBudgetPaceOverrun(safeBudget, nowMillis = day10, zoneId = zone))
  }

  @Test
  fun tripCalculator_computesEconomyCostPerKmAndEcoTrips() {
    val fuelLogs = listOf(
      FuelLog(id = 1L, vehicleId = 1L, dateMillis = 1000L, odometerKm = 10_000, liters = 40.0, pricePerLiter = 1.0, totalAmount = 40.0, isFullTank = true),
    )
    val trips = listOf(
      TripLog(id = 1L, vehicleId = 1L, title = "Highway Eco", tripType = TripType.PERSONAL, startDateMillis = 2000L, endDateMillis = 3000L, distanceKm = 200, fuelUsedLiters = 12.0),
      TripLog(id = 2L, vehicleId = 1L, title = "City Rush", tripType = TripType.BUSINESS, startDateMillis = 4000L, endDateMillis = 5000L, distanceKm = 100, fuelUsedLiters = 12.0, extraCosts = 6.0),
    )

    val summary = TripCalculator.summarize(trips, fuelLogs)
    assertEquals(2, summary.totalTrips)
    assertEquals(300, summary.totalDistanceKm)
    // Direct fuel = 24 L over 300 km = 8.0 L/100km
    assertEquals(8.0, summary.avgLitersPer100Km!!, 0.01)
    // Cost = 12 + (12 + 6) = 30 over 300 km = 0.10 / km
    assertEquals(30.0, summary.estimatedTotalCost, 0.01)
    assertEquals(0.10, summary.costPerKm!!, 0.001)
    // Trip 1 is 6.0 L/100km <= 8.0 * 0.95 -> eco
    assertEquals(1, summary.ecoTripCount)
  }
}
