package com.nibrascode.araba

import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VoiceQuickLogType
import com.nibrascode.araba.core.scanner.ReceiptAndVinParser
import com.nibrascode.araba.data.calculator.FuelAnalyticsCalculator
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.calculator.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class HealthFuelReceiptAndVoiceUnitTest {

  private val now = 1_780_000_000_000L

  private fun testVehicle(odoKm: Int = 90_000) = Vehicle(
    id = 1L,
    manufacturer = "Hyundai",
    model = "Elantra",
    modelYear = 2021,
    fuelType = FuelType.PETROL,
    transmission = TransmissionType.AUTOMATIC,
    currentOdometerKm = odoKm,
    registrationPlate = "77-BB-777",
  )

  @Test
  fun healthCalculator_computesUnifiedHealthScorePercent() {
    val vehicle = testVehicle(odoKm = 90_000)
    val allUnknown = VehicleHealthCalculator.evaluate(
      vehicle = vehicle,
      schedules = emptyList(),
      maintenanceRecords = emptyList(),
      tireRecords = emptyList(),
      documents = emptyList(),
      nowMillis = now,
    )
    assertEquals(50, allUnknown.overallScorePercent)

    val overdueOil = MaintenanceSchedule(
      id = 1L,
      vehicleId = 1L,
      itemType = MaintenanceItemType.ENGINE_OIL,
      nextServiceMileageKm = 88_000,
    )
    val validIns = VehicleDocument(
      id = 1L,
      vehicleId = 1L,
      category = DocumentCategory.INSURANCE,
      title = "Kasko",
      expiryDateMillis = now + TimeUnit.DAYS.toMillis(90),
    )
    val mixedReport = VehicleHealthCalculator.evaluate(
      vehicle = vehicle,
      schedules = listOf(overdueOil),
      maintenanceRecords = emptyList(),
      tireRecords = emptyList(),
      documents = listOf(validIns),
      nowMillis = now,
    )
    assertTrue(mixedReport.overallScorePercent in 35..75)
  }

  @Test
  fun fuelAnalytics_detectsConsumptionSpikeAndImprovedEconomy() {
    val baseTime = now - TimeUnit.DAYS.toMillis(40)
    val logs = listOf(
      FuelLog(id = 1L, vehicleId = 1L, dateMillis = baseTime, odometerKm = 10_000, liters = 40.0, pricePerLiter = 1.0, totalAmount = 40.0, isFullTank = true),
      // 500km / 40L -> 8.0 L/100km
      FuelLog(id = 2L, vehicleId = 1L, dateMillis = baseTime + TimeUnit.DAYS.toMillis(10), odometerKm = 10_500, liters = 40.0, pricePerLiter = 1.0, totalAmount = 40.0, isFullTank = true),
      // 500km / 40L -> 8.0 L/100km
      FuelLog(id = 3L, vehicleId = 1L, dateMillis = baseTime + TimeUnit.DAYS.toMillis(20), odometerKm = 11_000, liters = 40.0, pricePerLiter = 1.0, totalAmount = 40.0, isFullTank = true),
      // 400km / 48L -> 12.0 L/100km (+50% spike over 8.0 baseline!)
      FuelLog(id = 4L, vehicleId = 1L, dateMillis = baseTime + TimeUnit.DAYS.toMillis(30), odometerKm = 11_400, liters = 48.0, pricePerLiter = 1.0, totalAmount = 48.0, isFullTank = true),
    )

    val summary = FuelAnalyticsCalculator.compute(logs, currentVehicleOdometerKm = 11_450, nowMillis = now)
    assertEquals(12.0, summary.latestLitersPer100Km ?: 0.0, 0.01)
    assertEquals(50.0, summary.consumptionSpikePercent ?: 0.0, 0.1)
  }

  @Test
  fun receiptParser_handlesSpacedThousandsAndIgnoresOctaneGrades() {
    val rawReceipt = """
      SOCAR PETROL
      AI-95 Euro
      35.50 L
      BİRİM 1.60
      TOPLAM 1 250,50
      ODO: 124500
    """.trimIndent()

    val parsed = ReceiptAndVinParser.parseReceiptText(rawReceipt)
    assertEquals("SOCAR PETROL", parsed.stationHint)
    assertEquals(35.50, parsed.liters ?: 0.0, 0.01)
    assertEquals(1250.50, parsed.totalAmount ?: 0.0, 0.01)
    assertEquals(124500, parsed.odometerKm)
  }

  @Test
  fun voiceCommandParser_detectsRepairIntentAndSystemCategoryAcrossLanguages() {
    val azRepair = VoiceCommandParser.parse("Təmir əyləc nakladkası 120")
    assertEquals(VoiceQuickLogType.REPAIR, azRepair.actionType)
    assertEquals(120.0, azRepair.amount ?: 0.0, 0.01)
    assertEquals(MaintenanceGroup.BRAKES, azRepair.repairCategory)

    val ruRepair = VoiceCommandParser.parse("Ремонт генератора 4500")
    assertEquals(VoiceQuickLogType.REPAIR, ruRepair.actionType)
    assertNotNull(ruRepair.repairCategory)

    val trRepair = VoiceCommandParser.parse("Onarım şanzıman 8500")
    assertEquals(VoiceQuickLogType.REPAIR, trRepair.actionType)
    assertEquals(MaintenanceGroup.TRANSMISSION, trRepair.repairCategory)
  }
}
