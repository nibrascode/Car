package com.nibrascode.araba

import com.nibrascode.araba.core.model.CountryRegion
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.scanner.ReceiptAndVinParser
import com.nibrascode.araba.data.calculator.TripCalculator
import com.nibrascode.araba.data.catalog.RoadsideCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class VinReceiptTripAndRoadsideUnitTest {

  @Test
  fun `vin parser extracts valid 17-char vin and decodes wmi and model year`() {
    val result = ReceiptAndVinParser.extractVin(
      barcodes = emptyList(),
      ocrText = "VEHICLE ID\nVIN: JTDKN3DU7K0123456\nMODEL CAMRY",
    )
    assertNotNull(result)
    assertEquals("JTDKN3DU7K0123456", result!!.vin)
    assertEquals("Toyota", result.suggestedManufacturer)
    assertEquals(2019, result.suggestedYear)
  }

  @Test
  fun `vin parser normalizes OCR O I Q confusions when barcode not present`() {
    val result = ReceiptAndVinParser.extractVin(
      barcodes = emptyList(),
      ocrText = "KMHDU4AD8AUO12345",
    )
    assertNotNull(result)
    assertEquals("KMHDU4AD8AU012345", result!!.vin)
    assertEquals("Hyundai", result.suggestedManufacturer)
    assertEquals(2010, result.suggestedYear)
  }

  @Test
  fun `vin parser prefers barcode candidate and returns null when invalid`() {
    val barcodeVin = ReceiptAndVinParser.extractVin(
      barcodes = listOf("5NPDU4AD8RU654321"),
      ocrText = "NO VIN HERE",
    )
    assertNotNull(barcodeVin)
    assertEquals("5NPDU4AD8RU654321", barcodeVin!!.vin)
    assertEquals("Hyundai", barcodeVin.suggestedManufacturer)
    assertEquals(2024, barcodeVin.suggestedYear)

    val invalid = ReceiptAndVinParser.extractVin(
      barcodes = emptyList(),
      ocrText = "SHORT12345",
    )
    assertNull(invalid)
  }

  @Test
  fun `receipt parser extracts multilingual fuel totals liters price and odometer`() {
    val azReceipt = """
      SOCAR PETROL
      AI-95 PREMIUM
      40,00 L
      QİYMƏT: 1,60 AZN
      CƏMİ: 64,00 AZN
      ODO: 45210
    """.trimIndent()

    val parsedAz = ReceiptAndVinParser.parseReceiptText(azReceipt)
    assertEquals("SOCAR PETROL", parsedAz.stationHint)
    assertEquals(40.0, parsedAz.liters!!, 0.01)
    assertEquals(1.60, parsedAz.pricePerLiter!!, 0.01)
    assertEquals(64.0, parsedAz.totalAmount!!, 0.01)
    assertEquals(45210, parsedAz.odometerKm)

    val ruReceipt = """
      LUKOIL AZS
      35.5 Л
      ИТОГО: 1952.50
      ПРОБЕГ: 112400
    """.trimIndent()
    val parsedRu = ReceiptAndVinParser.parseReceiptText(ruReceipt)
    assertEquals(35.5, parsedRu.liters!!, 0.01)
    assertEquals(1952.50, parsedRu.totalAmount!!, 0.01)
    assertEquals(55.0, parsedRu.pricePerLiter!!, 0.05)
    assertEquals(112400, parsedRu.odometerKm)

    val arReceipt = """
      SASCO STATION
      45 لتر
      الإجمالي: 98.10
    """.trimIndent()
    val parsedAr = ReceiptAndVinParser.parseReceiptText(arReceipt)
    assertEquals(45.0, parsedAr.liters!!, 0.01)
    assertEquals(98.10, parsedAr.totalAmount!!, 0.01)
    assertEquals(2.18, parsedAr.pricePerLiter!!, 0.02)
  }

  @Test
  fun `trip calculator summarizes business personal distances and estimated cost`() {
    val now = 1_750_000_000_000L
    val day = TimeUnit.DAYS.toMillis(1)
    val fuelLogs = listOf(
      FuelLog(
        id = 1L,
        vehicleId = 1L,
        dateMillis = now - 7 * day,
        odometerKm = 10_000,
        liters = 45.0,
        pricePerLiter = 2.0,
        totalAmount = 90.0,
        currency = CurrencyCode.AZN,
        isFullTank = true,
      ),
      FuelLog(
        id = 2L,
        vehicleId = 1L,
        dateMillis = now - 1 * day,
        odometerKm = 10_500,
        liters = 50.0,
        pricePerLiter = 2.0,
        totalAmount = 100.0,
        currency = CurrencyCode.AZN,
        isFullTank = true,
      ),
    )
    // Avg consumption = 50L / 500km = 10.0 L/100km @ 2.0/L => 0.20/km

    val trips = listOf(
      TripLog(
        id = 1L,
        vehicleId = 1L,
        title = "Baku - Ganja Client",
        tripType = TripType.BUSINESS,
        startDateMillis = now,
        distanceKm = 350,
        extraCosts = 10.0,
        currency = CurrencyCode.AZN,
      ),
      TripLog(
        id = 2L,
        vehicleId = 1L,
        title = "Weekend Family",
        tripType = TripType.PERSONAL,
        startDateMillis = now,
        distanceKm = 150,
        fuelUsedLiters = 12.0,
        extraCosts = 5.0,
        currency = CurrencyCode.AZN,
      ),
    )

    val summary = TripCalculator.summarize(trips, fuelLogs)
    assertEquals(2, summary.totalTrips)
    assertEquals(500, summary.totalDistanceKm)
    assertEquals(350, summary.businessDistanceKm)
    assertEquals(150, summary.personalDistanceKm)
    // Trip 1: 350 * 0.20 + 10 = 80.0; Trip 2: 12 * 2.0 + 5 = 29.0 => 109.0
    assertEquals(109.0, summary.estimatedTotalCost, 0.05)
  }

  @Test
  fun `roadside catalog covers 12 ISO warning lights and regional dial numbers`() {
    assertEquals(12, RoadsideCatalog.warningLights.size)
    assertTrue(RoadsideCatalog.warningLights.any { it.severity == WarningSeverity.CRITICAL_STOP })
    assertTrue(RoadsideCatalog.warningLights.any { it.severity == WarningSeverity.CAUTION_SERVICE })
    assertTrue(RoadsideCatalog.warningLights.any { it.severity == WarningSeverity.INFO_ADVISORY })

    val azNumbers = RoadsideCatalog.emergencyContacts(CountryRegion.AZERBAIJAN).map { it.number }
    assertTrue(azNumbers.containsAll(listOf("112", "102", "103")))

    val saNumbers = RoadsideCatalog.emergencyContacts(CountryRegion.SAUDI_ARABIA).map { it.number }
    assertTrue(saNumbers.containsAll(listOf("911", "993", "997")))

    val trNumbers = RoadsideCatalog.emergencyContacts(CountryRegion.TURKEY).map { it.number }
    assertTrue(trNumbers.containsAll(listOf("112", "155")))

    val usNumbers = RoadsideCatalog.emergencyContacts(CountryRegion.UNITED_STATES).map { it.number }
    assertTrue(usNumbers.contains("911"))
  }
}
