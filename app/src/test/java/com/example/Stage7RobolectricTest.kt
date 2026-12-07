package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CarCareDatabase
import com.example.core.export.BackupImportResult
import com.example.core.export.BackupManager
import com.example.core.export.ResalePassportExporter
import com.example.core.i18n.StringsEn
import com.example.core.model.ChecklistRun
import com.example.core.model.CurrencyCode
import com.example.core.model.FuelType
import com.example.core.model.IncidentSeverity
import com.example.core.model.MaintenanceItemType
import com.example.core.model.MaintenanceRecord
import com.example.core.model.ResalePassportOptions
import com.example.core.model.RoadsideIncident
import com.example.core.model.TransmissionType
import com.example.core.model.TripLog
import com.example.core.model.TripType
import com.example.core.model.UserPreferences
import com.example.core.model.Vehicle
import com.example.core.storage.PrivateImageStorage
import com.example.data.calculator.VehicleHealthCalculator
import com.example.data.repository.ChecklistRepository
import com.example.data.repository.RoadsideIncidentRepository
import com.example.data.repository.TripRepository
import com.example.data.repository.VehicleRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage7RobolectricTest {

  private lateinit var context: Context
  private lateinit var database: CarCareDatabase
  private lateinit var vehicleRepository: VehicleRepositoryImpl
  private lateinit var tripRepository: TripRepository
  private lateinit var checklistRepository: ChecklistRepository
  private lateinit var incidentRepository: RoadsideIncidentRepository
  private lateinit var backupManager: BackupManager

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, CarCareDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val imageStorage = PrivateImageStorage(context)
    vehicleRepository = VehicleRepositoryImpl(database.vehicleDao(), imageStorage)
    tripRepository = TripRepository(database.tripDao())
    checklistRepository = ChecklistRepository(database.checklistDao())
    incidentRepository = RoadsideIncidentRepository(database.roadsideIncidentDao(), imageStorage)
    backupManager = BackupManager(context, database)
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `trip checklist and roadside incident repositories persist and roundtrip in backup v3`() = runTest {
    val now = 1_750_000_000_000L
    val vid = vehicleRepository.saveVehicle(
      Vehicle(
        manufacturer = "Toyota",
        model = "Land Cruiser",
        modelYear = 2024,
        vin = "JTMHV05J004123456",
        registrationPlate = "SAU 2024",
        fuelType = FuelType.PETROL,
        transmission = TransmissionType.AUTOMATIC,
        currentOdometerKm = 14_200,
        currency = CurrencyCode.SAR,
      ),
    )

    tripRepository.saveTrip(
      TripLog(
        vehicleId = vid,
        title = "Riyadh - Dammam",
        tripType = TripType.BUSINESS,
        startDateMillis = now,
        distanceKm = 400,
        extraCosts = 25.0,
        currency = CurrencyCode.SAR,
      ),
    )
    checklistRepository.saveRun(
      ChecklistRun(
        vehicleId = vid,
        completedAtMillis = now,
        odometerKm = 14_200,
        checkedKeys = setOf("tires", "oil", "coolant", "brakes"),
        totalCount = 10,
        notes = "Ready for highway",
      ),
    )
    incidentRepository.saveIncident(
      RoadsideIncident(
        vehicleId = vid,
        dateMillis = now,
        title = "Rear Tire Puncture",
        locationNote = "Highway 40 KM 82",
        otherPartyOrTow = "Tow #441",
        severity = IncidentSeverity.MODERATE,
      ),
    )

    assertEquals(1, tripRepository.observeForVehicle(vid).first().size)
    assertEquals(1, checklistRepository.observeForVehicle(vid).first().size)
    assertEquals(1, incidentRepository.observeForVehicle(vid).first().size)

    val exportedJson = backupManager.exportSnapshotJson(passphrase = null)
    database.clearAllTables()
    assertEquals(0, tripRepository.observeAll().first().size)

    val result = backupManager.importFromJsonString(exportedJson, passphrase = null)
    assertTrue(result is BackupImportResult.Success)

    val restoredVehicles = vehicleRepository.observeActiveVehicles().first()
    assertEquals(1, restoredVehicles.size)
    val restoredVid = restoredVehicles.first().id

    val restoredTrips = tripRepository.observeForVehicle(restoredVid).first()
    val restoredRuns = checklistRepository.observeForVehicle(restoredVid).first()
    val restoredIncidents = incidentRepository.observeForVehicle(restoredVid).first()

    assertEquals(1, restoredTrips.size)
    assertEquals("Riyadh - Dammam", restoredTrips.first().title)
    assertEquals(1, restoredRuns.size)
    assertEquals(setOf("tires", "oil", "coolant", "brakes"), restoredRuns.first().checkedKeys)
    assertEquals(1, restoredIncidents.size)
    assertEquals("Rear Tire Puncture", restoredIncidents.first().title)
  }

  @Test
  fun `resale passport exporter builds structured lines and enforces privacy toggles`() {
    val vehicle = Vehicle(
      id = 1L,
      manufacturer = "Toyota",
      model = "Camry",
      modelYear = 2023,
      vin = "JTDKN3DU7K0123456",
      registrationPlate = "10 AA 777",
      fuelType = FuelType.HYBRID,
      transmission = TransmissionType.AUTOMATIC,
      currentOdometerKm = 32_000,
      currency = CurrencyCode.USD,
      purchasePrice = 29_500.0,
    )
    val maintList = listOf(
      MaintenanceRecord(
        id = 1L,
        vehicleId = 1L,
        itemType = MaintenanceItemType.ENGINE_OIL,
        serviceDateMillis = 1_750_000_000_000L,
        odometerKm = 30_000,
        cost = 85.0,
        currency = CurrencyCode.USD,
        workshop = "Toyota Service Center",
      ),
    )
    val health = VehicleHealthCalculator.evaluate(
      vehicle = vehicle,
      schedules = emptyList(),
      maintenanceRecords = maintList,
      tireRecords = emptyList(),
      documents = emptyList(),
    )

    val exporter = ResalePassportExporter(context)
    val redactedLines = exporter.buildPassportLines(
      vehicle = vehicle,
      health = health,
      maintenanceRecords = maintList,
      repairRecords = emptyList(),
      tireRecords = emptyList(),
      documents = emptyList(),
      options = ResalePassportOptions(
        maskPlateAndVin = true,
        includeFinancialCosts = false,
        includeWorkshops = false,
      ),
      strings = StringsEn,
      preferences = UserPreferences(),
    ).joinToString("\n") { it.text }

    assertTrue(redactedLines.contains("Toyota Camry"))
    assertTrue(redactedLines.contains("JTD***56"))
    assertTrue(redactedLines.contains("10 ***77"))
    assertTrue(!redactedLines.contains("JTDKN3DU7K0123456"))
    assertTrue(!redactedLines.contains("Toyota Service Center"))
    assertTrue(!redactedLines.contains("85.00"))
    assertTrue(!redactedLines.contains("29,500"))

    val fullLines = exporter.buildPassportLines(
      vehicle = vehicle,
      health = health,
      maintenanceRecords = maintList,
      repairRecords = emptyList(),
      tireRecords = emptyList(),
      documents = emptyList(),
      options = ResalePassportOptions(
        maskPlateAndVin = false,
        includeFinancialCosts = true,
        includeWorkshops = true,
      ),
      strings = StringsEn,
      preferences = UserPreferences(),
    ).joinToString("\n") { it.text }

    assertTrue(fullLines.contains("JTDKN3DU7K0123456"))
    assertTrue(fullLines.contains("10 AA 777"))
    assertTrue(fullLines.contains("Toyota Service Center"))
    assertTrue(fullLines.contains("85"))
  }
}
