package com.nibrascode.araba

import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.HealthArea
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderStatus
import com.nibrascode.araba.core.model.ReminderType
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.obd.ObdBluetoothManager
import com.nibrascode.araba.data.calculator.ExpenseAggregator
import com.nibrascode.araba.data.calculator.FuelAnalyticsCalculator
import com.nibrascode.araba.data.calculator.ReminderSchedulerEngine
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class DomainCalculatorsAndObdTest {

  private fun sampleVehicle(odometerKm: Int = 50_000) = Vehicle(
    id = 1L,
    manufacturer = "Toyota",
    model = "Camry",
    modelYear = 2023,
    registrationPlate = "10 AA 100",
    fuelType = FuelType.PETROL,
    transmission = TransmissionType.AUTOMATIC,
    currentOdometerKm = odometerKm,
    currency = CurrencyCode.USD,
  )

  @Test
  fun `fuel analytics requires at least two consistent full tank fills and skips anomalies`() {
    val now = 1_750_000_000_000L
    val day = TimeUnit.DAYS.toMillis(1)

    // Single full tank log cannot determine consumption
    val singleFull = listOf(
      FuelLog(id = 1L, vehicleId = 1L, dateMillis = now - 5 * day, odometerKm = 10_000, liters = 50.0, pricePerLiter = 1.0, totalAmount = 50.0, isFullTank = true),
    )
    val singleSummary = FuelAnalyticsCalculator.compute(singleFull, currentVehicleOdometerKm = 10_200, nowMillis = now)
    assertFalse(singleSummary.hasConsistentData)
    assertNull(singleSummary.averageLitersPer100Km)
    assertNull(singleSummary.estimatedRemainingRangeKm)

    // Full -> Partial -> Full accumulates liters across the interval properly
    val multiFull = listOf(
      FuelLog(id = 1L, vehicleId = 1L, dateMillis = now - 10 * day, odometerKm = 10_000, liters = 50.0, pricePerLiter = 1.0, totalAmount = 50.0, isFullTank = true),
      FuelLog(id = 2L, vehicleId = 1L, dateMillis = now - 5 * day, odometerKm = 10_250, liters = 20.0, pricePerLiter = 1.0, totalAmount = 20.0, isFullTank = false),
      FuelLog(id = 3L, vehicleId = 1L, dateMillis = now - 1 * day, odometerKm = 10_500, liters = 30.0, pricePerLiter = 1.0, totalAmount = 30.0, isFullTank = true),
    )
    val multiSummary = FuelAnalyticsCalculator.compute(multiFull, currentVehicleOdometerKm = 10_600, nowMillis = now)
    assertTrue(multiSummary.hasConsistentData)
    assertFalse(multiSummary.hasOdometerInconsistency)
    // 50L over 500 km = 10.0 L/100km, 10.0 km/L, 0.10 cost/km
    assertEquals(10.0, multiSummary.averageLitersPer100Km!!, 0.01)
    assertEquals(10.0, multiSummary.averageKmPerLiter!!, 0.01)
    assertEquals(0.10, multiSummary.costPerKm!!, 0.001)
    assertNotNull(multiSummary.estimatedRemainingRangeKm)
  }

  @Test
  fun `vehicle health calculator remains unknown with no records and detects overdue states`() {
    val now = 1_750_000_000_000L
    val vehicle = sampleVehicle(odometerKm = 52_000)

    val emptyReport = VehicleHealthCalculator.evaluate(
      vehicle = vehicle,
      schedules = emptyList(),
      maintenanceRecords = emptyList(),
      tireRecords = emptyList(),
      documents = emptyList(),
      nowMillis = now,
    )
    assertEquals(HealthState.UNKNOWN, emptyReport.overallState)
    assertTrue(emptyReport.areas.all { it.state == HealthState.UNKNOWN })

    // Now add an overdue oil schedule and worn tire record
    val overdueSchedule = MaintenanceSchedule(
      id = 1L,
      vehicleId = 1L,
      itemType = MaintenanceItemType.ENGINE_OIL,
      nextServiceMileageKm = 50_000, // 2000 km past due
    )
    val criticalTire = TireRecord(
      id = 1L,
      vehicleId = 1L,
      actionType = TireActionType.INSPECTION,
      dateMillis = now,
      odometerKm = 52_000,
      treadDepthMm = 1.6,
      conditionStatus = TireConditionStatus.REPLACE_SOON,
    )
    val validDoc = VehicleDocument(
      id = 1L,
      vehicleId = 1L,
      category = DocumentCategory.INSURANCE,
      title = "Motor Policy",
      expiryDateMillis = now + TimeUnit.DAYS.toMillis(120),
    )

    val evaluated = VehicleHealthCalculator.evaluate(
      vehicle = vehicle,
      schedules = listOf(overdueSchedule),
      maintenanceRecords = emptyList(),
      tireRecords = listOf(criticalTire),
      documents = listOf(validDoc),
      nowMillis = now,
    )
    assertEquals(HealthState.OVERDUE, evaluated.overallState)
    assertEquals(HealthState.OVERDUE, evaluated.areas.first { it.area == HealthArea.OIL }.state)
    assertEquals(HealthState.OVERDUE, evaluated.areas.first { it.area == HealthArea.TIRES }.state)
    assertEquals(HealthState.HEALTHY, evaluated.areas.first { it.area == HealthArea.INSURANCE }.state)
  }

  @Test
  fun `reminder scheduler evaluates document milestones mileage trigger and snooze`() {
    val now = 1_750_000_000_000L
    val docReminder = ReminderItem(
      id = 1L,
      vehicleId = 1L,
      type = ReminderType.DOCUMENT_EXPIRY,
      title = "Insurance",
      dueDateMillis = now + TimeUnit.DAYS.toMillis(25),
      lastNotifiedMilestoneDays = 90,
    )
    assertEquals(30, ReminderSchedulerEngine.evaluateDueMilestone(docReminder, currentOdometerKm = 10_000, nowMillis = now))

    val snoozed = docReminder.copy(
      status = ReminderStatus.SNOOZED,
      snoozedUntilMillis = now + TimeUnit.DAYS.toMillis(2),
    )
    assertNull(ReminderSchedulerEngine.evaluateDueMilestone(snoozed, currentOdometerKm = 10_000, nowMillis = now))

    val mileageReminder = ReminderItem(
      id = 2L,
      vehicleId = 1L,
      type = ReminderType.MAINTENANCE_DUE,
      title = "Oil",
      dueOdometerKm = 60_000,
    )
    assertEquals(-1, ReminderSchedulerEngine.evaluateDueMilestone(mileageReminder, currentOdometerKm = 60_100, nowMillis = now))
  }

  @Test
  fun `expense aggregator combines sources without duplicates`() {
    val vehicle = sampleVehicle()
    val feed = ExpenseAggregator.buildUnifiedFeed(
      vehicles = listOf(vehicle),
      fuelLogs = listOf(FuelLog(1L, 1L, 100L, 1000, 40.0, 2.0, 80.0)),
      maintenanceRecords = listOf(MaintenanceRecord(2L, 1L, MaintenanceItemType.ENGINE_OIL, serviceDateMillis = 200L, odometerKm = 1100, cost = 120.0)),
      repairRecords = listOf(RepairRecord(3L, 1L, 300L, 1200, problemDescription = "Alternator", laborCost = 100.0, partsCost = 200.0)),
      tireRecords = listOf(TireRecord(4L, 1L, TireActionType.ALIGNMENT, dateMillis = 400L, odometerKm = 1300, cost = 60.0)),
      manualExpenses = listOf(ExpenseRecord(5L, 1L, ExpenseCategory.PARKING, "Airport Parking", 25.0, dateMillis = 500L)),
    )
    assertEquals(5, feed.size)
    assertEquals(585.0, feed.sumOf { it.amount }, 0.001)
  }

  @Test
  fun `obd elm327 pid and dtc parsers decode real hex frames accurately`() {
    assertEquals("BE3EB813", ObdBluetoothManager.parseSupportedPidsHex("41 00 BE 3E B8 13"))
    assertEquals(2000, ObdBluetoothManager.parseRpm("41 0C 1F 40"))
    assertEquals(85, ObdBluetoothManager.parseSingleBytePid("41 0D 55", "410D"))
    assertEquals(90, ObdBluetoothManager.parseSingleBytePid("41 05 82", "4105")?.minus(40))
    assertEquals(listOf("P0301", "C0123"), ObdBluetoothManager.parseDtcCodes("43 03 01 41 23 00 00"))
    assertTrue(ObdBluetoothManager.parseDtcCodes("NO DATA").isEmpty())
  }
}
