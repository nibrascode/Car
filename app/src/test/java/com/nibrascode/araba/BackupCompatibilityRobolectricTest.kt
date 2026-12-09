package com.nibrascode.araba

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nibrascode.araba.core.database.CarCareDatabase
import com.nibrascode.araba.core.export.BackupImportResult
import com.nibrascode.araba.core.export.BackupManager
import com.nibrascode.araba.core.model.ChargerType
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.ParkingSpot
import com.nibrascode.araba.core.model.PrepSeason
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.ParkingRepository
import com.nibrascode.araba.data.repository.SeasonalPrepRepository
import com.nibrascode.araba.data.repository.VehicleRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupCompatibilityRobolectricTest {

  private lateinit var context: Context
  private lateinit var database: CarCareDatabase
  private lateinit var vehicleRepository: VehicleRepositoryImpl
  private lateinit var parkingRepository: ParkingRepository
  private lateinit var evChargingRepository: EvChargingRepository
  private lateinit var seasonalPrepRepository: SeasonalPrepRepository
  private lateinit var backupManager: BackupManager

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, CarCareDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val imageStorage = PrivateImageStorage(context)
    vehicleRepository = VehicleRepositoryImpl(database.vehicleDao(), imageStorage)
    parkingRepository = ParkingRepository(database.parkingSpotDao(), imageStorage)
    evChargingRepository = EvChargingRepository(database.evChargingDao())
    seasonalPrepRepository = SeasonalPrepRepository(database.seasonalPrepDao())
    backupManager = BackupManager(context, database)
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `stage 8 repositories persist data, enforce single active parking spot, and roundtrip in backup v4`() = runTest {
    val now = 1_755_000_000_000L
    val vid = vehicleRepository.saveVehicle(
      Vehicle(
        manufacturer = "BYD",
        model = "Seal",
        modelYear = 2025,
        registrationPlate = "90 EV 001",
        fuelType = FuelType.ELECTRIC,
        transmission = TransmissionType.SINGLE_SPEED,
        currentOdometerKm = 8_500,
        currency = CurrencyCode.USD,
      ),
    )

    // Saving a second parking spot replaces the prior spot cleanly
    parkingRepository.saveSpot(
      ParkingSpot(
        vehicleId = vid,
        parkedAtMillis = now - 3_600_000L,
        latitude = 40.40,
        longitude = 49.86,
        zoneOrFloor = "Old P1",
      ),
    )
    parkingRepository.saveSpot(
      ParkingSpot(
        vehicleId = vid,
        parkedAtMillis = now,
        latitude = 40.4093,
        longitude = 49.8671,
        zoneOrFloor = "Mall Level B2 - Bay 14",
        meterExpiresAtMillis = now + 7_200_000L,
        notes = "Near elevator",
      ),
    )
    assertEquals(1, parkingRepository.getAllSnapshot().size)
    assertEquals("Mall Level B2 - Bay 14", parkingRepository.observeLatestForVehicle(vid).first()?.zoneOrFloor)

    evChargingRepository.saveSession(
      EvChargingSession(
        vehicleId = vid,
        dateMillis = now,
        odometerKm = 8_500,
        chargerType = ChargerType.DC_FAST,
        energyKwh = 52.5,
        pricePerKwh = 0.25,
        totalCost = 13.125,
        currency = CurrencyCode.USD,
        startSocPercent = 18,
        endSocPercent = 82,
        stationName = "Ionity Hub",
      ),
    )
    assertEquals(1, evChargingRepository.observeForVehicle(vid).first().size)

    val prepId = seasonalPrepRepository.upsertChecklist(
      existingId = 0L,
      vehicleId = vid,
      season = PrepSeason.WINTER,
      year = 2025,
      checkedKeys = setOf("battery", "antifreeze", "tires"),
    )
    assertTrue(prepId > 0L)

    val exportedJson = backupManager.exportSnapshotJson(passphrase = null)
    database.clearAllTables()
    assertTrue(parkingRepository.getAllSnapshot().isEmpty())
    assertTrue(evChargingRepository.observeAll().first().isEmpty())

    val importResult = backupManager.importFromJsonString(exportedJson, passphrase = null)
    assertTrue(importResult is BackupImportResult.Success)

    val restoredVid = vehicleRepository.observeActiveVehicles().first().first().id
    val restoredSpot = parkingRepository.observeLatestForVehicle(restoredVid).first()
    val restoredEv = evChargingRepository.observeForVehicle(restoredVid).first()
    val restoredPrep = seasonalPrepRepository.observeForVehicle(restoredVid).first()

    assertNotNull(restoredSpot)
    assertEquals("Mall Level B2 - Bay 14", restoredSpot?.zoneOrFloor)
    assertEquals(1, restoredEv.size)
    assertEquals("Ionity Hub", restoredEv.first().stationName)
    assertEquals(1, restoredPrep.size)
    assertEquals(PrepSeason.WINTER, restoredPrep.first().season)
    assertEquals(setOf("battery", "antifreeze", "tires"), restoredPrep.first().checkedKeys)
  }

  @Test
  fun `backup importer remains backwards compatible with v3 snapshot missing stage 8 arrays`() = runTest {
    val v3Json = """
      {
        "format": "CARCARE_BACKUP",
        "formatVersion": 1,
        "encrypted": false,
        "checksumSha256": "${sha256Hex("{\"schemaVersion\":3,\"exportedAtMillis\":1750000000000,\"vehicles\":[{\"id\":1,\"manufacturer\":\"Kia\",\"model\":\"Sportage\",\"modelYear\":2023,\"registrationPlate\":\"10 AB 123\",\"fuelType\":\"petrol\",\"transmission\":\"automatic\",\"currentOdometerKm\":20000,\"odometerUpdatedAt\":1750000000000,\"currency\":\"USD\",\"createdAt\":1750000000000,\"updatedAt\":1750000000000}],\"schedules\":[],\"maintenanceRecords\":[],\"fuelLogs\":[],\"expenses\":[],\"repairs\":[],\"tires\":[],\"documents\":[],\"reminders\":[]}")}",
        "payloadTextOrCipherHex": "{\"schemaVersion\":3,\"exportedAtMillis\":1750000000000,\"vehicles\":[{\"id\":1,\"manufacturer\":\"Kia\",\"model\":\"Sportage\",\"modelYear\":2023,\"registrationPlate\":\"10 AB 123\",\"fuelType\":\"petrol\",\"transmission\":\"automatic\",\"currentOdometerKm\":20000,\"odometerUpdatedAt\":1750000000000,\"currency\":\"USD\",\"createdAt\":1750000000000,\"updatedAt\":1750000000000}],\"schedules\":[],\"maintenanceRecords\":[],\"fuelLogs\":[],\"expenses\":[],\"repairs\":[],\"tires\":[],\"documents\":[],\"reminders\":[]}"
      }
    """.trimIndent()

    val result = backupManager.importFromJsonString(v3Json, passphrase = null)
    assertTrue(result is BackupImportResult.Success)
    assertEquals(1, vehicleRepository.observeActiveVehicles().first().size)
  }

  private fun sha256Hex(text: String): String {
    val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
