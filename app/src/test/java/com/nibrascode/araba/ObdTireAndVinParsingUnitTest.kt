package com.nibrascode.araba

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.HealthArea
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.obd.ObdBluetoothManager
import com.nibrascode.araba.core.scanner.ReceiptAndVinParser
import com.nibrascode.araba.data.calculator.ObdDtcCatalog
import com.nibrascode.araba.data.calculator.TireAgeSafety
import com.nibrascode.araba.data.calculator.TireSafetyCalculator
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdTireAndVinParsingUnitTest {

  @Test
  fun obdBluetoothManager_parsesExtendedTelemetryAndCanMode03Dtcs() {
    assertEquals(14.2, ObdBluetoothManager.parseBatteryVoltage("14.2V") ?: 0.0, 0.01)
    assertEquals(12.6, ObdBluetoothManager.parseBatteryVoltage("12.6") ?: 0.0, 0.01)
    assertNull(ObdBluetoothManager.parseBatteryVoltage("NO DATA"))

    // 0104 -> 41 04 7F => 127 * 100 / 255 = 49%
    assertEquals(49, ObdBluetoothManager.parseSingleBytePid("SEARCHING... 41 04 7F", "4104")?.let { (it * 100) / 255 })

    // STFT 0106: 0x80 (128) => 0.0%, 0x90 (144) => +12.5%, 0x70 (112) => -12.5%
    assertEquals(0.0, ObdBluetoothManager.parseFuelTrimPercent("41 06 80", "4106") ?: 99.0, 0.01)
    assertEquals(12.5, ObdBluetoothManager.parseFuelTrimPercent("41 06 90", "4106") ?: 0.0, 0.01)
    assertEquals(-12.5, ObdBluetoothManager.parseFuelTrimPercent("41 07 70", "4107") ?: 0.0, 0.01)

    // Legacy ISO 9141-2 Mode 03 (padded 4-nibble chunks)
    assertEquals(listOf("P0420", "U0100"), ObdBluetoothManager.parseDtcCodes("43 04 20 C1 00 00 00"))

    // ISO 15765-4 CAN Mode 03 (43 <count_byte> <dtc1> <dtc2>) + SEARCHING/ISO-TP frame labels
    assertEquals(
      listOf("P0171", "P0300"),
      ObdBluetoothManager.parseDtcCodes("SEARCHING...\n0: 43 02 01 71 03 00"),
    )
    assertEquals(emptyList<String>(), ObdBluetoothManager.parseDtcCodes("43 00"))
  }

  @Test
  fun obdDtcCatalog_normalizesAndDecodesCuratedPlusGenericCodes() {
    val normalized = ObdDtcCatalog.normalizeCodes("p0420, invalid, P0300 p0420 u0100")
    assertEquals(listOf("P0420", "P0300", "U0100"), normalized)

    for (lang in listOf(
      AppLanguage.AZERBAIJANI,
      AppLanguage.TURKISH,
      AppLanguage.RUSSIAN,
      AppLanguage.ARABIC,
      AppLanguage.ENGLISH,
    )) {
      val cat = ObdDtcCatalog.decode("P0420", lang)
      assertNotNull(cat)
      assertTrue(cat!!.isExactCatalogMatch)
      assertEquals(WarningSeverity.CAUTION_SERVICE, cat.severity)
      assertTrue(cat.title.isNotBlank())
      assertTrue(cat.causeSummary.isNotBlank())
      assertTrue(cat.nextAction.isNotBlank())

      val misfire = ObdDtcCatalog.decode("P0300", lang)
      assertNotNull(misfire)
      assertEquals(WarningSeverity.CRITICAL_STOP, misfire!!.severity)

      val genericOem = ObdDtcCatalog.decode("P1492", lang)
      assertNotNull(genericOem)
      assertFalse(genericOem!!.isExactCatalogMatch)
      assertTrue(genericOem.system.isNotBlank())
      assertTrue(genericOem.title.isNotBlank())
    }

    assertNull(ObdDtcCatalog.decode("NOTACODE", AppLanguage.ENGLISH))
  }

  @Test
  fun tireSafetyCalculator_andHealthCalculator_catchExpiredDotRubberEvenWithDeepTread() {
    val recent = TireSafetyCalculator.decodeDotCode("DOT H7 2324", referenceYear = 2026, referenceWeek = 49)
    assertNotNull(recent)
    assertEquals(23, recent!!.week)
    assertEquals(2024, recent.year)
    assertEquals(TireAgeSafety.SAFE, recent.safety)

    val aging = TireSafetyCalculator.decodeDotCode("1022", referenceYear = 2026, referenceWeek = 49)
    assertNotNull(aging)
    assertEquals(TireAgeSafety.AGING_INSPECT, aging!!.safety)

    val expired = TireSafetyCalculator.decodeDotCode("1519", referenceYear = 2026, referenceWeek = 49)
    assertNotNull(expired)
    assertEquals(TireAgeSafety.EXPIRED_REPLACE, expired!!.safety)

    assertNull(TireSafetyCalculator.decodeDotCode("9922"))

    assertEquals(TireAgeSafety.EXPIRED_REPLACE, TireSafetyCalculator.combinedSafety(recent, 1.5))
    assertEquals(TireAgeSafety.AGING_INSPECT, TireSafetyCalculator.combinedSafety(recent, 3.2))
    assertEquals(TireAgeSafety.SAFE, TireSafetyCalculator.combinedSafety(recent, 6.0))

    // Health Center check: even if tread depth = 6.5mm and status = GOOD, a 2018 tire (DOT 2318) is OVERDUE!
    val vehicle = Vehicle(
      id = 1L,
      manufacturer = "Toyota",
      model = "Camry",
      modelYear = 2020,
      fuelType = FuelType.PETROL,
      transmission = TransmissionType.AUTOMATIC,
      currentOdometerKm = 80_000,
      registrationPlate = "90-XX-900",
    )
    val now2026Dec = 1_796_500_000_000L // ~Dec 2026
    val expiredDotRecord = TireRecord(
      id = 1L,
      vehicleId = 1L,
      actionType = TireActionType.REPLACEMENT,
      dotCode = "2318",
      dateMillis = now2026Dec - 86_400_000L * 30L,
      odometerKm = 79_000,
      treadDepthMm = 6.5,
      conditionStatus = TireConditionStatus.GOOD,
    )
    val health = VehicleHealthCalculator.evaluate(
      vehicle = vehicle,
      schedules = emptyList(),
      maintenanceRecords = emptyList(),
      tireRecords = listOf(expiredDotRecord),
      documents = emptyList(),
      nowMillis = now2026Dec,
    )
    val tireArea = health.areas.first { it.area == HealthArea.TIRES }
    assertEquals(HealthState.OVERDUE, tireArea.state)
  }

  @Test
  fun receiptAndVinParser_recognizesExpandedRegionalWmisAndYears() {
    val lr = ReceiptAndVinParser.extractVin(emptyList(), "VIN: SALWA2FK28A123456")
    assertNotNull(lr)
    assertEquals("Land Rover", lr!!.suggestedManufacturer)
    assertEquals(2008, lr.suggestedYear)

    val cheryFuture = ReceiptAndVinParser.extractVin(emptyList(), "LVVDB21B1WD000123")
    assertNotNull(cheryFuture)
    assertEquals("Chery", cheryFuture!!.suggestedManufacturer)
    assertEquals(2028, cheryFuture.suggestedYear)
  }
}
