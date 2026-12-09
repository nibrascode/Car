package com.nibrascode.araba

import com.nibrascode.araba.core.location.ParkingGeoMath
import com.nibrascode.araba.core.model.ChargerType
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.scanner.ParsedReceiptResult
import com.nibrascode.araba.core.scanner.ParsedVinResult
import com.nibrascode.araba.core.scanner.PendingScanHandoff
import com.nibrascode.araba.data.calculator.EvChargingAnalyticsCalculator
import com.nibrascode.araba.data.calculator.ExpenseAggregator
import com.nibrascode.araba.data.calculator.OwnershipForecastCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ParkingEvForecastAndScanHandoffUnitTest {

  @Test
  fun `parking geo math computes accurate haversine distance, bearings, and arrow wraparound`() {
    // Approx 0.001 deg latitude near equator is ~111.19 meters
    val dNorth = ParkingGeoMath.distanceMeters(40.4093, 49.8671, 40.4103, 49.8671)
    assertTrue("Expected ~111m north delta, got $dNorth", dNorth in 105.0..118.0)

    val bearingNorth = ParkingGeoMath.bearingDegrees(40.4093, 49.8671, 40.4103, 49.8671)
    assertTrue("Expected North bearing near 0/360, got $bearingNorth", bearingNorth < 2f || bearingNorth > 358f)

    val bearingEast = ParkingGeoMath.bearingDegrees(40.4093, 49.8671, 40.4093, 49.8681)
    assertTrue("Expected East bearing near 90, got $bearingEast", bearingEast in 88f..92f)

    val bearingSouth = ParkingGeoMath.bearingDegrees(40.4103, 49.8671, 40.4093, 49.8671)
    assertTrue("Expected South bearing near 180, got $bearingSouth", bearingSouth in 178f..182f)

    // Relative angle wrap-around: target 10 deg, phone facing 350 deg -> turn +20 deg right
    assertEquals(20f, ParkingGeoMath.relativeArrowAngle(10f, 350f), 0.01f)
    // Target 350 deg, phone facing 10 deg -> turn -20 deg left
    assertEquals(-20f, ParkingGeoMath.relativeArrowAngle(350f, 10f), 0.01f)
  }

  @Test
  fun `ev charging analytics calculates efficiency, cost per 100km, and petrol savings`() {
    val sessions = listOf(
      EvChargingSession(
        id = 1L,
        vehicleId = 1L,
        dateMillis = 1_750_000_000_000L,
        odometerKm = 10_000,
        chargerType = ChargerType.AC_HOME,
        energyKwh = 40.0,
        pricePerKwh = 0.08,
        totalCost = 3.20,
      ),
      EvChargingSession(
        id = 2L,
        vehicleId = 1L,
        dateMillis = 1_750_500_000_000L,
        odometerKm = 10_250,
        chargerType = ChargerType.DC_FAST,
        energyKwh = 45.0,
        pricePerKwh = 0.30,
        totalCost = 13.50,
      ),
    )

    val withoutPetrol = EvChargingAnalyticsCalculator.compute(sessions, emptyList())
    assertEquals(2, withoutPetrol.sessionCount)
    assertEquals(85.0, withoutPetrol.totalEnergyKwh, 0.01)
    assertEquals(16.70, withoutPetrol.totalCost, 0.01)
    // 45 kWh over 250 km = 18.0 kWh / 100 km
    assertEquals(18.0, withoutPetrol.averageKwhPer100Km ?: 0.0, 0.01)
    // 13.50 over 250 km = 5.40 / 100 km
    assertEquals(5.40, withoutPetrol.costPer100Km ?: 0.0, 0.01)
    assertNull(withoutPetrol.estimatedPetrolBaselineCostSavings)

    val petrolBaseline = listOf(
      FuelLog(
        id = 1L,
        vehicleId = 1L,
        dateMillis = 1_749_000_000_000L,
        odometerKm = 9_000,
        liters = 40.0,
        pricePerLiter = 1.10,
        totalAmount = 44.0,
        isFullTank = true,
      ),
      FuelLog(
        id = 2L,
        vehicleId = 1L,
        dateMillis = 1_749_500_000_000L,
        odometerKm = 9_500,
        liters = 45.0,
        pricePerLiter = 1.10,
        totalAmount = 49.50,
        isFullTank = true,
      ),
    )
    val withPetrol = EvChargingAnalyticsCalculator.compute(sessions, petrolBaseline)
    assertNotNull(withPetrol.estimatedPetrolBaselineCostSavings)
    // Petrol cost/km = 49.50 / 500 = 0.099 -> 250 km equivalent = 24.75 vs EV 13.50 -> 11.25 savings
    assertEquals(11.25, withPetrol.estimatedPetrolBaselineCostSavings ?: 0.0, 0.05)
  }

  @Test
  fun `ownership forecast returns insufficient telemetry cleanly and projects multi-month costs when populated`() {
    val now = 1_755_000_000_000L
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val vehicle = Vehicle(
      id = 1L,
      manufacturer = "Hyundai",
      model = "Ioniq 5",
      modelYear = 2024,
      registrationPlate = "99 EV 500",
      fuelType = FuelType.HYBRID,
      transmission = TransmissionType.AUTOMATIC,
      currentOdometerKm = 13_000,
      currency = CurrencyCode.USD,
    )

    val emptyForecast = OwnershipForecastCalculator.compute(
      vehicle = vehicle,
      fuelLogs = emptyList(),
      evSessions = emptyList(),
      maintenanceRecords = emptyList(),
      schedules = emptyList(),
      nowMillis = now,
    )
    assertFalse(emptyForecast.hasReliableTelemetry)

    // 30 days ago at 11,500 km -> now at 13,000 km = 1,500 km/month
    val fuelLogs = listOf(
      FuelLog(
        id = 1L,
        vehicleId = 1L,
        dateMillis = now - 30 * dayMs,
        odometerKm = 11_500,
        liters = 45.0,
        pricePerLiter = 1.0,
        totalAmount = 45.0,
        isFullTank = true,
      ),
      FuelLog(
        id = 2L,
        vehicleId = 1L,
        dateMillis = now,
        odometerKm = 13_000,
        liters = 90.0,
        pricePerLiter = 1.0,
        totalAmount = 90.0,
        isFullTank = true,
      ),
    )
    val maintRecords = listOf(
      MaintenanceRecord(
        id = 1L,
        vehicleId = 1L,
        itemType = MaintenanceItemType.ENGINE_OIL,
        serviceDateMillis = now - 25 * dayMs,
        odometerKm = 11_800,
        cost = 120.0,
      ),
    )
    val schedules = listOf(
      MaintenanceSchedule(
        id = 1L,
        vehicleId = 1L,
        itemType = MaintenanceItemType.ENGINE_OIL,
        nextServiceDateMillis = now + 90 * dayMs,
        nextServiceMileageKm = 18_000,
      ),
      MaintenanceSchedule(
        id = 2L,
        vehicleId = 1L,
        itemType = MaintenanceItemType.CABIN_FILTER,
        nextServiceDateMillis = now + 260 * dayMs,
        nextServiceMileageKm = 25_000,
      ),
    )

    val forecast = OwnershipForecastCalculator.compute(
      vehicle = vehicle,
      fuelLogs = fuelLogs,
      evSessions = emptyList(),
      maintenanceRecords = maintRecords,
      schedules = schedules,
      nowMillis = now,
    )

    assertTrue(forecast.hasReliableTelemetry)
    assertEquals(1500, forecast.estimatedMonthlyKm)
    // fuel cost/km = 90 / 1500 = 0.06 -> 1500 * 6 * 0.06 = 540 (6M), 1080 (12M)
    assertEquals(540.0, forecast.projectedFuelCost6M, 1.0)
    assertEquals(1080.0, forecast.projectedFuelCost12M, 1.0)
    // Engine oil due within 6M (120), cabin filter due within 12M (fallback global avg 120 -> 240 total 12M)
    assertEquals(1, forecast.estimatedDueItemsNext6M)
    assertEquals(listOf(MaintenanceItemType.ENGINE_OIL), forecast.dueItemTypesNext6M)
    assertEquals(120.0, forecast.projectedMaintenanceCost6M, 0.1)
    assertEquals(240.0, forecast.projectedMaintenanceCost12M, 0.1)
    assertEquals(660.0, forecast.projectedTotal6M, 1.0)
    assertEquals(1320.0, forecast.projectedTotal12M, 1.0)
  }

  @Test
  fun `expense aggregator includes ev charging sessions cleanly`() {
    val vehicle = Vehicle(
      id = 5L,
      manufacturer = "BYD",
      model = "Seal",
      modelYear = 2025,
      registrationPlate = "99 EV 555",
      fuelType = FuelType.ELECTRIC,
      transmission = TransmissionType.SINGLE_SPEED,
      currentOdometerKm = 12_000,
      currency = CurrencyCode.USD,
    )
    val evSession = EvChargingSession(
      id = 9L,
      vehicleId = 5L,
      dateMillis = 1_755_000_000_000L,
      odometerKm = 12_000,
      chargerType = ChargerType.DC_FAST,
      energyKwh = 50.0,
      pricePerKwh = 0.28,
      totalCost = 14.0,
      currency = CurrencyCode.USD,
      stationName = "FastCharge Hub",
    )

    val feed = ExpenseAggregator.buildUnifiedFeed(
      vehicles = listOf(vehicle),
      fuelLogs = emptyList(),
      maintenanceRecords = emptyList(),
      repairRecords = emptyList(),
      tireRecords = emptyList(),
      manualExpenses = emptyList(),
      evChargingSessions = listOf(evSession),
    )

    assertEquals(1, feed.size)
    assertEquals("ev_charging", feed.first().sourceType)
    assertEquals(ExpenseCategory.FUEL, feed.first().category)
    assertEquals("FastCharge Hub", feed.first().title)
    assertEquals(14.0, feed.first().amount, 0.001)
  }

  @Test
  fun `pending scan handoff delivers receipt and vin results once and clears`() {
    val handoff = PendingScanHandoff()
    assertNull(handoff.consumeReceipt())
    assertNull(handoff.consumeVin())

    val receipt = ParsedReceiptResult(totalAmount = 42.50, liters = 35.4, pricePerLiter = 1.20, odometerKm = 82_100, stationHint = "SOCAR")
    handoff.stageReceipt(receipt)
    assertEquals(receipt, handoff.consumeReceipt())
    assertNull(handoff.consumeReceipt())

    val vin = ParsedVinResult(vin = "JTDKN3DU7K0123456", suggestedManufacturer = "Toyota", suggestedYear = 2019)
    handoff.stageVin(vin)
    assertEquals(vin, handoff.consumeVin())
    assertNull(handoff.consumeVin())
  }
}
