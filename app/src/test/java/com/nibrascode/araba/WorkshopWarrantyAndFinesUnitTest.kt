package com.nibrascode.araba

import com.nibrascode.araba.core.database.PartWarrantyEntity
import com.nibrascode.araba.core.database.TrafficFineEntity
import com.nibrascode.araba.core.database.WorkshopEntity
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.database.toEntity
import com.nibrascode.araba.core.export.BackupDataSnapshot
import com.nibrascode.araba.core.export.BackupPartWarrantyDto
import com.nibrascode.araba.core.export.BackupTrafficFineDto
import com.nibrascode.araba.core.export.BackupWorkshopDto
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.ViolationRecordType
import com.nibrascode.araba.core.model.WarrantyStatus
import com.nibrascode.araba.core.model.WorkshopContact
import com.nibrascode.araba.core.model.WorkshopSpecialty
import com.nibrascode.araba.data.calculator.WorkshopWarrantyCalculator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class WorkshopWarrantyAndFinesUnitTest {

  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun `warranty calculator evaluates active, expiring soon, and expired by date and km`() {
    val now = 1_780_000_000_000L
    val dayMs = TimeUnit.DAYS.toMillis(1)

    val activeWarranty = PartWarranty(
      id = 1L,
      vehicleId = 10L,
      partName = "Bosch Alternator",
      installedAtMillis = now - 60 * dayMs,
      installedOdometerKm = 50_000,
      warrantyMonths = 12,
      warrantyKm = 20_000,
      expiresAtMillis = now + 90 * dayMs,
      expiresOdometerKm = 70_000,
    )
    val evalActive = WorkshopWarrantyCalculator.evaluate(activeWarranty, currentVehicleOdometerKm = 55_000, nowMillis = now)
    assertEquals(WarrantyStatus.ACTIVE, evalActive.status)
    assertEquals(90, evalActive.daysRemaining)
    assertEquals(15_000, evalActive.kmRemaining)
    assertNull(WorkshopWarrantyCalculator.evaluateDueMilestone(evalActive))

    val expiringByDays = activeWarranty.copy(expiresAtMillis = now + 15 * dayMs)
    val evalSoonDate = WorkshopWarrantyCalculator.evaluate(expiringByDays, currentVehicleOdometerKm = 55_000, nowMillis = now)
    assertEquals(WarrantyStatus.EXPIRING_SOON, evalSoonDate.status)
    assertEquals(30, WorkshopWarrantyCalculator.evaluateDueMilestone(evalSoonDate))

    val expiringByKm = activeWarranty.copy(expiresOdometerKm = 56_200)
    val evalSoonKm = WorkshopWarrantyCalculator.evaluate(expiringByKm, currentVehicleOdometerKm = 55_000, nowMillis = now)
    assertEquals(WarrantyStatus.EXPIRING_SOON, evalSoonKm.status)
    assertEquals(1_200, evalSoonKm.kmRemaining)

    val expiredByKm = activeWarranty.copy(expiresOdometerKm = 55_000)
    val evalExpiredKm = WorkshopWarrantyCalculator.evaluate(expiredByKm, currentVehicleOdometerKm = 55_000, nowMillis = now)
    assertEquals(WarrantyStatus.EXPIRED, evalExpiredKm.status)
    assertEquals(-1, WorkshopWarrantyCalculator.evaluateDueMilestone(evalExpiredKm))

    val alreadyNotifiedSoon = expiringByDays.copy(expiresAtMillis = now + 5 * dayMs, lastNotifiedMilestoneDays = 30)
    val evalWeek = WorkshopWarrantyCalculator.evaluate(alreadyNotifiedSoon, currentVehicleOdometerKm = 55_000, nowMillis = now)
    assertEquals(7, WorkshopWarrantyCalculator.evaluateDueMilestone(evalWeek))
    val deduplicated = evalWeek.copy(warranty = alreadyNotifiedSoon.copy(lastNotifiedMilestoneDays = 7))
    assertNull(WorkshopWarrantyCalculator.evaluateDueMilestone(deduplicated))
  }

  @Test
  fun `workshop warranty and fine entity domain roundtrip preserves clamped fields`() {
    val workshop = WorkshopContact(
      id = 3L,
      name = "  Baku Auto Lab  ",
      specialty = WorkshopSpecialty.ELECTRICAL,
      phone = " +994501234567 ",
      address = " Babek Ave 42 ",
      rating = 9,
      isFavorite = true,
      notes = " Hybrid battery specialist ",
      updatedAt = 123456L,
    )
    val mappedWorkshop = workshop.toEntity().toDomain()
    assertEquals("Baku Auto Lab", mappedWorkshop.name)
    assertEquals(WorkshopSpecialty.ELECTRICAL, mappedWorkshop.specialty)
    assertEquals(5, mappedWorkshop.rating)
    assertTrue(mappedWorkshop.isFavorite)

    val fine = TrafficFineAndClaim(
      id = 8L,
      vehicleId = 2L,
      recordType = ViolationRecordType.INSURANCE_CLAIM,
      title = " Windshield stone chip ",
      referenceNumber = " CLM-9042 ",
      issueDateMillis = 100_000L,
      dueDateMillis = 200_000L,
      amount = 340.5,
      currency = CurrencyCode.AZN,
      penaltyPoints = -3,
      status = ViolationRecordStatus.IN_REVIEW,
      authorityOrInsurer = " PASHA Insurance ",
    )
    val mappedFine = fine.toEntity().toDomain()
    assertEquals("Windshield stone chip", mappedFine.title)
    assertEquals("CLM-9042", mappedFine.referenceNumber)
    assertEquals(0, mappedFine.penaltyPoints)
    assertEquals(ViolationRecordType.INSURANCE_CLAIM, mappedFine.recordType)
    assertEquals(ViolationRecordStatus.IN_REVIEW, mappedFine.status)
  }

  @Test
  fun `backup schema v6 roundtrip preserves stage 10 data and parses v5 backups safely`() {
    val v6 = BackupDataSnapshot(
      schemaVersion = 6,
      exportedAtMillis = 1_780_000_000_000L,
      vehicles = emptyList(),
      schedules = emptyList(),
      maintenanceRecords = emptyList(),
      fuelLogs = emptyList(),
      expenses = emptyList(),
      repairs = emptyList(),
      tires = emptyList(),
      documents = emptyList(),
      reminders = emptyList(),
      workshops = listOf(
        BackupWorkshopDto(
          name = "Master Garage",
          specialty = "engine",
          phone = "+994500000000",
          rating = 5,
          isFavorite = true,
          updatedAt = 1_780_000_000_000L,
        ),
      ),
      partWarranties = listOf(
        BackupPartWarrantyDto(
          vehicleId = 1L,
          partName = "Timing Belt",
          installedAtMillis = 1_770_000_000_000L,
          installedOdometerKm = 100_000,
          warrantyMonths = 24,
          currency = "AZN",
          createdAt = 1_770_000_000_000L,
        ),
      ),
      finesAndClaims = listOf(
        BackupTrafficFineDto(
          vehicleId = 1L,
          recordType = "traffic_fine",
          title = "Speed camera",
          issueDateMillis = 1_775_000_000_000L,
          amount = 60.0,
          currency = "AZN",
          penaltyPoints = 2,
          status = "unpaid",
          createdAt = 1_775_000_000_000L,
          updatedAt = 1_775_000_000_000L,
        ),
      ),
    )

    val encoded = json.encodeToString(v6)
    val decodedV6 = json.decodeFromString<BackupDataSnapshot>(encoded)
    assertEquals(6, decodedV6.schemaVersion)
    assertEquals(1, decodedV6.workshops.size)
    assertEquals("Master Garage", decodedV6.workshops.first().name)
    assertEquals(1, decodedV6.partWarranties.size)
    assertEquals(1, decodedV6.finesAndClaims.size)

    val legacyV5Json = """
      {
        "schemaVersion": 5,
        "exportedAtMillis": 1700000000000,
        "vehicles": [],
        "schedules": [],
        "maintenanceRecords": [],
        "fuelLogs": [],
        "expenses": [],
        "repairs": [],
        "tires": [],
        "documents": [],
        "reminders": []
      }
    """.trimIndent()
    val decodedV5 = json.decodeFromString<BackupDataSnapshot>(legacyV5Json)
    assertEquals(5, decodedV5.schemaVersion)
    assertTrue(decodedV5.workshops.isEmpty())
    assertTrue(decodedV5.partWarranties.isEmpty())
    assertTrue(decodedV5.finesAndClaims.isEmpty())
  }
}
