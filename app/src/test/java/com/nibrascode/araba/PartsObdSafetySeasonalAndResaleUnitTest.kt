package com.nibrascode.araba

import com.nibrascode.araba.core.i18n.StringsAz
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.HealthArea
import com.nibrascode.araba.core.model.HealthAreaAssessment
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.ResalePassportOptions
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.obd.ObdLiveTelemetry
import com.nibrascode.araba.data.calculator.ClimateSeason
import com.nibrascode.araba.data.calculator.ObdSafetyAlertType
import com.nibrascode.araba.data.calculator.ObdTelemetrySafetyEvaluator
import com.nibrascode.araba.data.calculator.OemPartsCatalog
import com.nibrascode.araba.data.calculator.ResaleReadinessCalculator
import com.nibrascode.araba.data.calculator.SeasonalReadinessCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartsObdSafetySeasonalAndResaleUnitTest {

  private fun sampleVehicle(
    make: String = "Toyota",
    model: String = "Camry",
    year: Int = 2020,
  ) = Vehicle(
    id = 1L,
    manufacturer = make,
    model = model,
    modelYear = year,
    registrationPlate = "99-AA-999",
    vin = "4T1B11HKXLU000001",
    fuelType = FuelType.PETROL,
    transmission = TransmissionType.AUTOMATIC,
    currentOdometerKm = 82_000,
  )

  @Test
  fun oemPartsCatalog_matchesSpecificMakesAndFilters() {
    val toyota = OemPartsCatalog.recommendForVehicle(sampleVehicle("Toyota", "Camry"))
    assertTrue(toyota.oilFilterCode.contains("90915"))

    val merc = OemPartsCatalog.recommendForVehicle(sampleVehicle("Mercedes-Benz", "C200"))
    assertTrue(merc.oilFilterCode.contains("A270") || merc.oilFilterCode.contains("A274"))

    val chevy = OemPartsCatalog.recommendForVehicle(sampleVehicle("Chevrolet", "Cruze"))
    assertTrue(chevy.coolantAndBrakeFluidNote.contains("Dex-Cool"))
  }

  @Test
  fun obdSafetyEvaluator_detectsOverheatLowVoltageAndTrimAnomaly() {
    val criticalTelemetry = ObdLiveTelemetry(
      rpm = 2400,
      speedKmh = 70,
      coolantTempC = 114,
      batteryVoltageV = 11.4,
      stftPercent = 14.5,
      ltftPercent = 7.0,
    )
    val alerts = ObdTelemetrySafetyEvaluator.evaluate(criticalTelemetry)
    assertTrue(alerts.any { it.type == ObdSafetyAlertType.OVERHEAT_CRITICAL && it.severity == WarningSeverity.CRITICAL_STOP })
    assertTrue(alerts.any { it.type == ObdSafetyAlertType.VOLTAGE_LOW && it.severity == WarningSeverity.CRITICAL_STOP })
    assertTrue(alerts.any { it.type == ObdSafetyAlertType.FUEL_TRIM_ANOMALY })

    val healthyTelemetry = ObdLiveTelemetry(
      rpm = 750,
      speedKmh = 0,
      coolantTempC = 90,
      batteryVoltageV = 14.2,
      stftPercent = 1.5,
      ltftPercent = -2.0,
    )
    assertTrue(ObdTelemetrySafetyEvaluator.evaluate(healthyTelemetry).isEmpty())
  }

  @Test
  fun seasonalReadinessCalculator_scoresAndFlagsIssuesCorrectly() {
    val now = 1_765_000_000_000L
    val vehicle = sampleVehicle("Hyundai", "Tucson")
    val health = VehicleHealthReport(
      vehicleId = 1L,
      overallState = HealthState.HEALTHY,
      overallScorePercent = 90,
      areas = listOf(
        HealthAreaAssessment(HealthArea.BATTERY, HealthState.HEALTHY, 1, "healthy"),
        HealthAreaAssessment(HealthArea.MAINTENANCE, HealthState.HEALTHY, 1, "healthy"),
        HealthAreaAssessment(HealthArea.TIRES, HealthState.HEALTHY, 1, "healthy"),
        HealthAreaAssessment(HealthArea.BRAKES, HealthState.ATTENTION_REQUIRED, 1, "attention"),
      ),
    )
    val maint = listOf(
      MaintenanceRecord(
        vehicleId = 1L,
        itemType = MaintenanceItemType.AC_MAINTENANCE,
        serviceDateMillis = now - 30L * 24 * 3600_000L,
        odometerKm = 80_000,
      ),
      MaintenanceRecord(
        vehicleId = 1L,
        itemType = MaintenanceItemType.WIPERS,
        serviceDateMillis = now - 15L * 24 * 3600_000L,
        odometerKm = 81_000,
      ),
    )
    val tires = listOf(
      TireRecord(
        vehicleId = 1L,
        actionType = TireActionType.REPLACEMENT,
        dateMillis = now,
        odometerKm = 70_000,
        dotCode = "2424",
      ),
    )

    val winter = SeasonalReadinessCalculator.evaluate(
      season = ClimateSeason.WINTER_FROST,
      vehicle = vehicle,
      healthReport = health,
      tires = tires,
      maintenanceRecords = maint,
      lang = AppLanguage.AZERBAIJANI,
      nowMillis = now,
    )
    assertEquals(100, winter.scorePercent)

    val summer = SeasonalReadinessCalculator.evaluate(
      season = ClimateSeason.SUMMER_HEAT,
      vehicle = vehicle,
      healthReport = health,
      tires = tires,
      maintenanceRecords = maint,
      lang = AppLanguage.ENGLISH,
      nowMillis = now,
    )
    assertEquals(75, summer.scorePercent) // brakes not HEALTHY
  }

  @Test
  fun resaleReadinessCalculator_scoresAndMasksIdsCorrectly() {
    val vehicle = sampleVehicle("Toyota", "RAV4")
    val health = VehicleHealthReport(1L, HealthState.HEALTHY, emptyList(), overallScorePercent = 92)
    val maint = List(4) {
      MaintenanceRecord(vehicleId = 1L, itemType = MaintenanceItemType.ENGINE_OIL, serviceDateMillis = 1000L, odometerKm = 50_000 + it * 5000)
    }
    val docs = listOf(VehicleDocument(vehicleId = 1L, category = DocumentCategory.REGISTRATION, title = "Registration"))
    val tires = listOf(TireRecord(vehicleId = 1L, actionType = TireActionType.REPLACEMENT, dateMillis = 1000L, odometerKm = 60_000))
    val repairs = listOf(RepairRecord(vehicleId = 1L, dateMillis = 1000L, odometerKm = 70_000, problemDescription = "Front pad swap", workshop = "Bosch"))

    val score = ResaleReadinessCalculator.computeReadinessScore(health, maint, repairs, tires, docs)
    assertEquals(96, score)

    val maskedText = ResaleReadinessCalculator.buildShareableSummary(
      vehicle = vehicle,
      readinessScore = score,
      health = health,
      maintenanceCount = maint.size,
      repairCount = repairs.size,
      tireCount = tires.size,
      docCount = docs.size,
      options = ResalePassportOptions(maskPlateAndVin = true),
      strings = StringsAz,
    )
    assertFalse(maskedText.contains("99-AA-999"))
    assertFalse(maskedText.contains("4T1B11HKXLU000001"))
    assertTrue(maskedText.contains("96%"))
  }
}
