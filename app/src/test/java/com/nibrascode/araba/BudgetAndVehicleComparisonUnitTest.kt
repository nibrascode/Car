package com.nibrascode.araba

import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.RepairVsKeepAdvice
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.BudgetEvaluator
import com.nibrascode.araba.data.calculator.VehicleComparisonCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class BudgetAndVehicleComparisonUnitTest {

  @Test
  fun `budget evaluator distinguishes approaching 80 percent and exceeded 100 percent`() {
    val zone = ZoneOffset.UTC
    val now = ZonedDateTime.of(2026, 6, 15, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    val inMonth = ZonedDateTime.of(2026, 6, 10, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    val prevMonthSameYear = ZonedDateTime.of(2026, 5, 10, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

    val car = Vehicle(
      id = 1L,
      manufacturer = "Toyota",
      model = "Corolla",
      modelYear = 2023,
      registrationPlate = "10-AA-100",
      fuelType = FuelType.HYBRID,
      transmission = TransmissionType.CVT,
      currentOdometerKm = 30_000,
    )

    val budgets = listOf(
      ExpenseBudget(
        id = 1L,
        vehicleId = 1L,
        category = ExpenseCategory.FUEL,
        period = BudgetPeriod.MONTHLY,
        limitAmount = 100.0,
      ),
      ExpenseBudget(
        id = 2L,
        vehicleId = null,
        category = null,
        period = BudgetPeriod.YEARLY,
        limitAmount = 200.0,
      ),
    )

    val expenses = listOf(
      UnifiedExpenseItem(
        sourceId = 1L,
        sourceType = "fuel",
        vehicleId = 1L,
        vehicleName = car.displayTitle,
        category = ExpenseCategory.FUEL,
        title = "Fuel June",
        amount = 85.0,
        currency = CurrencyCode.USD,
        dateMillis = inMonth,
        odometerKm = 30_000,
      ),
      UnifiedExpenseItem(
        sourceId = 2L,
        sourceType = "repair",
        vehicleId = 1L,
        vehicleName = car.displayTitle,
        category = ExpenseCategory.REPAIRS,
        title = "Repair May",
        amount = 140.0,
        currency = CurrencyCode.USD,
        dateMillis = prevMonthSameYear,
        odometerKm = 29_500,
      ),
    )

    val evals = BudgetEvaluator.evaluateAll(budgets, expenses, listOf(car), nowMillis = now, zoneId = zone)
    assertEquals(2, evals.size)

    val monthlyFuel = evals[0]
    assertEquals(85.0, monthlyFuel.spentAmount, 0.01)
    assertEquals(15.0, monthlyFuel.remainingAmount, 0.01)
    assertEquals(BudgetAlertStatus.APPROACHING_80, monthlyFuel.status)
    assertEquals("2026-06", monthlyFuel.periodKey)

    val yearlyAll = evals[1]
    assertEquals(225.0, yearlyAll.spentAmount, 0.01)
    assertEquals(0.0, yearlyAll.remainingAmount, 0.01)
    assertEquals(BudgetAlertStatus.EXCEEDED_100, yearlyAll.status)
    assertEquals("2026", yearlyAll.periodKey)
  }

  @Test
  fun `vehicle comparison calculator evaluates cost per 100km and repair vs keep advice`() {
    val now = ZonedDateTime.of(2026, 6, 15, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    val efficientCar = Vehicle(
      id = 1L,
      manufacturer = "Hyundai",
      model = "Ioniq",
      modelYear = 2025,
      registrationPlate = "AZ 01 111",
      fuelType = FuelType.HYBRID,
      transmission = TransmissionType.DCT,
      currentOdometerKm = 12_000,
      purchasePrice = 30_000.0,
    )

    val agingCar = Vehicle(
      id = 2L,
      manufacturer = "BMW",
      model = "528i",
      modelYear = 2012,
      registrationPlate = "AZ 02 222",
      fuelType = FuelType.PETROL,
      transmission = TransmissionType.AUTOMATIC,
      currentOdometerKm = 180_000,
      purchasePrice = 20_000.0,
    )

    val fuelLogs = listOf(
      FuelLog(
        id = 1L,
        vehicleId = 1L,
        dateMillis = now - 86_400_000L * 10,
        odometerKm = 11_000,
        liters = 45.0,
        pricePerLiter = 1.0,
        totalAmount = 45.0,
        isFullTank = true,
      ),
      FuelLog(
        id = 2L,
        vehicleId = 1L,
        dateMillis = now - 86_400_000L * 2,
        odometerKm = 12_000,
        liters = 40.0,
        pricePerLiter = 1.0,
        totalAmount = 40.0,
        isFullTank = true,
      ),
    )

    val repairs = listOf(
      RepairRecord(
        id = 1L,
        vehicleId = 2L,
        dateMillis = now - 86_400_000L * 5,
        odometerKm = 179_500,
        systemCategory = MaintenanceGroup.ENGINE,
        problemDescription = "Timing chain & turbo overhaul",
        laborCost = 1_500.0,
        partsCost = 2_000.0,
      ),
    )

    val results = VehicleComparisonCalculator.compareVehicles(
      vehicles = listOf(efficientCar, agingCar),
      fuelLogs = fuelLogs,
      evSessions = emptyList(),
      maintenanceRecords = emptyList(),
      schedules = emptyList(),
      tireRecords = emptyList(),
      repairRecords = repairs,
      manualExpenses = emptyList(),
      documents = emptyList(),
      trips = emptyList(),
      nowMillis = now,
    )

    assertEquals(2, results.size)
    val first = results.first { it.vehicle.id == 1L }
    assertEquals(85.0, first.totalOwnershipCost, 0.01)
    assertEquals(1_000, first.totalLoggedDistanceKm)
    assertNotNull(first.costPer100Km)
    assertEquals(8.5, first.costPer100Km!!, 0.01)
    assertEquals(RepairVsKeepAdvice.KEEP_HEALTHY, first.advice)

    val second = results.first { it.vehicle.id == 2L }
    assertNotNull(second.estimatedMarketValue)
    assertNotNull(second.repairToValueRatioPercent)
    assertTrue(second.repairToValueRatioPercent!! >= 50.0)
    assertEquals(RepairVsKeepAdvice.CONSIDER_REPLACEMENT, second.advice)
  }
}
