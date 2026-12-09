package com.nibrascode.araba

import com.nibrascode.araba.core.audio.EngineSoundMath
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.HealthArea
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VoiceQuickLogType
import com.nibrascode.araba.core.obd.ObdBluetoothManager
import com.nibrascode.araba.core.scanner.ReceiptAndVinParser
import com.nibrascode.araba.data.calculator.DrivingPaceCalculator
import com.nibrascode.araba.data.calculator.FuelAnalyticsCalculator
import com.nibrascode.araba.data.calculator.ObdDtcCatalog
import com.nibrascode.araba.data.calculator.TripCalculator
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import com.nibrascode.araba.data.calculator.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class ParserAndCalculatorEdgeCasesUnitTest {

  private val now = 1_790_000_000_000L
  private val dayMs = TimeUnit.DAYS.toMillis(1)

  private fun vehicle(odoKm: Int = 95_000) = Vehicle(
    id = 1L,
    manufacturer = "Toyota",
    model = "Camry",
    modelYear = 2020,
    fuelType = FuelType.PETROL,
    transmission = TransmissionType.AUTOMATIC,
    currentOdometerKm = odoKm,
    odometerUpdatedAt = now,
    registrationPlate = "77-CC-777",
  )

  @Test
  fun voiceCommandParser_disambiguatesLargeCurrencyAmountsFromOdometer() {
    val ruRepair = VoiceCommandParser.parse("Ремонт генератора 4500 руб")
    assertEquals(VoiceQuickLogType.REPAIR, ruRepair.actionType)
    assertEquals(4500.0, ruRepair.amount ?: 0.0, 0.01)
    assertNull(ruRepair.odometerKm)
    assertEquals(MaintenanceGroup.ENGINE, ruRepair.repairCategory)

    val azRepairNoCurrency = VoiceCommandParser.parse("Təmir karobka 1500")
    assertEquals(VoiceQuickLogType.REPAIR, azRepairNoCurrency.actionType)
    assertEquals(1500.0, azRepairNoCurrency.amount ?: 0.0, 0.01)
    assertNull(azRepairNoCurrency.odometerKm)
    assertEquals(MaintenanceGroup.TRANSMISSION, azRepairNoCurrency.repairCategory)

    val fuelWithExplicitOdoAndCurrency = VoiceCommandParser.parse("Benzin 40 L 82 AZN 125400 km")
    assertEquals(VoiceQuickLogType.FUEL, fuelWithExplicitOdoAndCurrency.actionType)
    assertEquals(40.0, fuelWithExplicitOdoAndCurrency.liters ?: 0.0, 0.01)
    assertEquals(82.0, fuelWithExplicitOdoAndCurrency.amount ?: 0.0, 0.01)
    assertEquals(125_400, fuelWithExplicitOdoAndCurrency.odometerKm)
  }

  @Test
  fun vinAndReceiptParser_validatesIso3779VinAndFiltersVatNoise() {
    // 1HGCM82633A004352 has valid ISO-3779 check digit '3'
    assertTrue(ReceiptAndVinParser.isValidIso3779Vin("1HGCM82633A004352"))
    assertFalse(ReceiptAndVinParser.isValidIso3779Vin("1HGCM82693A004352"))

    val extracted = ReceiptAndVinParser.extractVin(
      barcodes = emptyList(),
      ocrText = "PART NO: A1B2C3D4E5F6G7H89\nVIN: 1HGCM82633A004352",
    )
    assertNotNull(extracted)
    assertEquals("1HGCM82633A004352", extracted!!.vin)
    assertEquals("Honda", extracted.suggestedManufacturer)

    val receiptWithoutTotalKeyword = """
      AZPETROL
      04.05.2026 14:25
      32.00 L
      QİYMƏT: 1.60
      ƏDV 18%: 95.00
      ÖDƏNİŞ: 51.20 AZN
    """.trimIndent()
    val parsed = ReceiptAndVinParser.parseReceiptText(receiptWithoutTotalKeyword)
    assertEquals(32.0, parsed.liters ?: 0.0, 0.01)
    assertEquals(1.60, parsed.pricePerLiter ?: 0.0, 0.01)
    assertEquals(51.20, parsed.totalAmount ?: 0.0, 0.01)
  }

  @Test
  fun obdPendingDtcAndCatalog_decodeExpandedFaultSet() {
    val pendingRaw = "7E8 04 47 02 02 99 07 41"
    val pending = ObdBluetoothManager.parsePendingDtcCodes(pendingRaw)
    assertEquals(listOf("P0299", "P0741"), pending)

    AppLanguage.entries.filter { it in listOf(AppLanguage.AZERBAIJANI, AppLanguage.TURKISH, AppLanguage.RUSSIAN, AppLanguage.ARABIC, AppLanguage.ENGLISH) }
      .forEach { lang ->
        val p0299 = ObdDtcCatalog.decode("P0299", lang)
        val u0155 = ObdDtcCatalog.decode("U0155", lang)
        assertTrue(p0299 != null && p0299.isExactCatalogMatch)
        assertTrue(u0155 != null && u0155.isExactCatalogMatch)
      }
  }

  @Test
  fun engineSoundMath_removesDcBiasAndSeparatesToneWithHannWindow() {
    val sampleRate = 16_000
    // Large DC offset (+4000) on top of 1100 Hz whine tone should not pollute RMS as quiet floor, and should peak in whine band
    val whineWithDc = ShortArray(1024) { i ->
      (4000.0 + sin(2.0 * PI * 1100.0 * i / sampleRate) * 2500.0).roundToInt().toShort()
    }
    val metrics = EngineSoundMath.analyzeFrame(whineWithDc, whineWithDc.size, sampleRate, 1500.0)
    assertTrue(metrics.dominantHz in 650..1600)
    assertTrue(metrics.whineEnergy > metrics.knockEnergy * 5.0)
    assertTrue(metrics.whineEnergy > metrics.squealEnergy * 5.0)
  }

  @Test
  fun fuelAndTripCalculators_recoverFromOldOdoTypoAndMissingPricePerLiter() {
    val logs = listOf(
      // Ancient typo higher than subsequent logs
      FuelLog(id = 1L, vehicleId = 1L, dateMillis = now - 40 * dayMs, odometerKm = 12_000, liters = 30.0, pricePerLiter = 0.0, totalAmount = 48.0, isFullTank = true),
      FuelLog(id = 2L, vehicleId = 1L, dateMillis = now - 20 * dayMs, odometerKm = 10_000, liters = 50.0, pricePerLiter = 0.0, totalAmount = 80.0, isFullTank = true),
      FuelLog(id = 3L, vehicleId = 1L, dateMillis = now - 10 * dayMs, odometerKm = 10_500, liters = 50.0, pricePerLiter = 0.0, totalAmount = 80.0, isFullTank = true),
    )

    val analytics = FuelAnalyticsCalculator.compute(logs, currentVehicleOdometerKm = 10_600, nowMillis = now)
    assertTrue(analytics.hasOdometerInconsistency)
    assertNotNull(analytics.estimatedRemainingRangeKm)

    val trips = listOf(
      TripLog(id = 1L, vehicleId = 1L, title = "City", tripType = TripType.PERSONAL, startDateMillis = now, distanceKm = 100),
    )
    val tripSummary = TripCalculator.summarize(trips, logs)
    // 10.0 L/100km * 1.60/L * 100km = 16.0
    assertEquals(16.0, tripSummary.estimatedTotalCost, 0.1)
  }

  @Test
  fun drivingPaceAndTireHealth_ignoreAncientTyposAndUnresolvedTireRisk() {
    val v = vehicle(odoKm = 48_000)
    val logs = listOf(
      // Old inflated typo
      FuelLog(id = 1L, vehicleId = 1L, dateMillis = now - 60 * dayMs, odometerKm = 999_999, liters = 40.0, pricePerLiter = 1.6, totalAmount = 64.0),
      // Valid recent baseline 20 days ago -> 46_000 -> 48_000 = 100 km/day
      FuelLog(id = 2L, vehicleId = 1L, dateMillis = now - 20 * dayMs, odometerKm = 46_000, liters = 40.0, pricePerLiter = 1.6, totalAmount = 64.0),
    )
    val pace = DrivingPaceCalculator.compute(v, logs, emptyList(), emptyList(), emptyList(), nowMillis = now)
    assertNotNull(pace)
    assertEquals(100.0, pace!!.averageDailyKm, 0.5)

    // Unresolved REPLACE_SOON followed by a minor pressure check should still report OVERDUE
    val unresolvedTires = listOf(
      TireRecord(id = 1L, vehicleId = 1L, actionType = TireActionType.INSPECTION, dateMillis = now - 5 * dayMs, odometerKm = 47_500, treadDepthMm = 1.5, conditionStatus = TireConditionStatus.REPLACE_SOON),
      TireRecord(id = 2L, vehicleId = 1L, actionType = TireActionType.PRESSURE_CHECK, dateMillis = now - 1 * dayMs, odometerKm = 47_900, pressurePsi = 33.0, conditionStatus = TireConditionStatus.GOOD),
    )
    val reportUnresolved = VehicleHealthCalculator.evaluate(v, emptyList(), emptyList(), unresolvedTires, emptyList(), nowMillis = now)
    val tireHealth = reportUnresolved.areas.first { it.area == HealthArea.TIRES }
    assertEquals(HealthState.OVERDUE, tireHealth.state)

    // Full REPLACEMENT after worn record clears old fault
    val replacedTires = unresolvedTires + TireRecord(
      id = 3L,
      vehicleId = 1L,
      actionType = TireActionType.REPLACEMENT,
      dateMillis = now,
      odometerKm = 48_000,
      treadDepthMm = 8.0,
      conditionStatus = TireConditionStatus.GOOD,
      currency = CurrencyCode.AZN,
    )
    val reportCleared = VehicleHealthCalculator.evaluate(v, emptyList(), emptyList(), replacedTires, emptyList(), nowMillis = now)
    assertEquals(HealthState.HEALTHY, reportCleared.areas.first { it.area == HealthArea.TIRES }.state)
  }

  @Test
  fun expandedLanguageCatalog_covers76LanguagesWithNativeTranslations() {
    val entries = AppLanguage.entries
    assertEquals(76, entries.size)
    assertEquals(entries.size, entries.map { it.code.lowercase() }.distinct().size)

    val rtlExpected = setOf(
      AppLanguage.ARABIC,
      AppLanguage.PERSIAN,
      AppLanguage.HEBREW,
      AppLanguage.URDU,
      AppLanguage.PASHTO,
    )
    entries.forEach { lang ->
      assertEquals("RTL mismatch for ${lang.code}", lang in rtlExpected, lang.isRtl)
      assertTrue("${lang.code} nativeName blank", lang.nativeName.isNotBlank())
      assertTrue("${lang.code} englishName blank", lang.englishName.isNotBlank())
      val s = com.nibrascode.araba.core.i18n.stringsForLanguage(lang)
      assertTrue("${lang.code} navDashboard blank", s.navDashboard.isNotBlank())
      assertTrue("${lang.code} onboardingTitle blank", s.onboardingTitle.isNotBlank())
      assertTrue("${lang.code} fuelTitle blank", s.fuelTitle.isNotBlank())
      assertTrue("${lang.code} obdTitle blank", s.obdTitle.isNotBlank())
      assertTrue("${lang.code} carModeTitle blank", s.carModeTitle.isNotBlank())
      if (lang != AppLanguage.ENGLISH) {
        assertFalse(
          "Expected native navDashboard/onboardingTitle translation for ${lang.code}",
          s.navDashboard == com.nibrascode.araba.core.i18n.StringsEn.navDashboard &&
            s.onboardingTitle == com.nibrascode.araba.core.i18n.StringsEn.onboardingTitle,
        )
      }
    }
    assertEquals(AppLanguage.PASHTO, AppLanguage.fromCode("ps"))
    assertEquals(AppLanguage.CHINESE_TRADITIONAL, AppLanguage.fromCode("zh-TW"))
  }
}
