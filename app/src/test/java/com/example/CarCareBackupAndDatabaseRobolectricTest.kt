package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CarCareDatabase
import com.example.core.export.BackupImportResult
import com.example.core.export.BackupManager
import com.example.core.model.CurrencyCode
import com.example.core.model.DocumentCategory
import com.example.core.model.ExpenseCategory
import com.example.core.model.ExpenseRecord
import com.example.core.model.FuelLog
import com.example.core.model.FuelType
import com.example.core.model.MaintenanceGroup
import com.example.core.model.MaintenanceItemType
import com.example.core.model.MaintenanceRecord
import com.example.core.model.RepairRecord
import com.example.core.model.TireActionType
import com.example.core.model.TireConditionStatus
import com.example.core.model.TireRecord
import com.example.core.model.TransmissionType
import com.example.core.model.Vehicle
import com.example.core.model.VehicleDocument
import com.example.core.storage.PrivateDocumentVaultStorage
import com.example.core.storage.PrivateImageStorage
import com.example.data.repository.DocumentRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FuelRepository
import com.example.data.repository.MaintenanceRepository
import com.example.data.repository.RepairRepository
import com.example.data.repository.TireRepository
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
class CarCareBackupAndDatabaseRobolectricTest {

  private lateinit var context: Context
  private lateinit var database: CarCareDatabase
  private lateinit var vehicleRepository: VehicleRepositoryImpl
  private lateinit var maintenanceRepository: MaintenanceRepository
  private lateinit var fuelRepository: FuelRepository
  private lateinit var repairRepository: RepairRepository
  private lateinit var tireRepository: TireRepository
  private lateinit var documentRepository: DocumentRepository
  private lateinit var expenseRepository: ExpenseRepository
  private lateinit var backupManager: BackupManager

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, CarCareDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val imageStorage = PrivateImageStorage(context)
    val vaultStorage = PrivateDocumentVaultStorage(context)
    vehicleRepository = VehicleRepositoryImpl(database.vehicleDao(), imageStorage)
    maintenanceRepository = MaintenanceRepository(database.maintenanceDao(), database.reminderDao(), imageStorage)
    fuelRepository = FuelRepository(database.fuelDao())
    repairRepository = RepairRepository(database.repairDao(), imageStorage)
    tireRepository = TireRepository(database.tireDao())
    documentRepository = DocumentRepository(database.documentDao(), database.reminderDao(), vaultStorage)
    expenseRepository = ExpenseRepository(database.expenseDao())
    backupManager = BackupManager(context, database)
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `encrypted backup export and import verifies passphrase and checksum roundtrip`() = runTest {
    val now = 1_750_000_000_000L
    val vid = vehicleRepository.saveVehicle(
      Vehicle(
        manufacturer = "Hyundai",
        model = "Sonata",
        modelYear = 2024,
        registrationPlate = "AZ 99 001",
        fuelType = FuelType.HYBRID,
        transmission = TransmissionType.AUTOMATIC,
        currentOdometerKm = 18_500,
        currency = CurrencyCode.AZN,
      ),
    )

    maintenanceRepository.logServiceAndUpdateSchedule(
      record = MaintenanceRecord(
        vehicleId = vid,
        itemType = MaintenanceItemType.ENGINE_OIL,
        serviceDateMillis = now,
        odometerKm = 18_500,
        cost = 110.0,
        currency = CurrencyCode.AZN,
      ),
      intervalKm = 10_000,
      intervalDays = 365,
    )
    fuelRepository.saveFuelLog(
      FuelLog(
        vehicleId = vid,
        dateMillis = now,
        odometerKm = 18_500,
        liters = 42.0,
        pricePerLiter = 1.1,
        totalAmount = 46.2,
        currency = CurrencyCode.AZN,
      ),
    )
    repairRepository.saveRepair(
      RepairRecord(
        vehicleId = vid,
        dateMillis = now,
        odometerKm = 18_500,
        systemCategory = MaintenanceGroup.BRAKES,
        problemDescription = "Rear sensor check",
        laborCost = 30.0,
        partsCost = 50.0,
        currency = CurrencyCode.AZN,
      ),
    )
    tireRepository.saveTireRecord(
      TireRecord(
        vehicleId = vid,
        actionType = TireActionType.PRESSURE_CHECK,
        dateMillis = now,
        odometerKm = 18_500,
        pressurePsi = 33.0,
        conditionStatus = TireConditionStatus.GOOD,
      ),
    )
    documentRepository.saveDocument(
      VehicleDocument(
        vehicleId = vid,
        category = DocumentCategory.INSURANCE,
        title = "Compulsory Motor Insurance",
        expiryDateMillis = now + 86_400_000L * 180,
      ),
    )
    expenseRepository.saveExpense(
      ExpenseRecord(
        vehicleId = vid,
        category = ExpenseCategory.WASHING,
        title = "Detailing",
        amount = 25.0,
        currency = CurrencyCode.AZN,
        dateMillis = now,
      ),
    )

    val encryptedJson = backupManager.exportSnapshotJson(passphrase = "CarCare#2026")

    // Wrong passphrase must fail safely
    val wrongPassResult = backupManager.importFromJsonString(encryptedJson, passphrase = "wrong")
    assertEquals(BackupImportResult.WrongPassphraseOrEncrypted, wrongPassResult)

    // Corrupted JSON must fail checksum/format check
    val corruptedResult = backupManager.importFromJsonString("{bad json", passphrase = "CarCare#2026")
    assertEquals(BackupImportResult.CorruptedOrInvalid, corruptedResult)

    // Clear and restore into clean database
    database.clearAllTables()
    assertTrue(vehicleRepository.observeActiveVehicles().first().isEmpty())

    val restored = backupManager.importFromJsonString(encryptedJson, passphrase = "CarCare#2026")
    assertTrue(restored is BackupImportResult.Success)
    val activeVehicles = vehicleRepository.observeActiveVehicles().first()
    assertEquals(1, activeVehicles.size)
    assertEquals("Hyundai", activeVehicles.first().manufacturer)
    assertEquals(1, fuelRepository.observeAll().first().size)
    assertEquals(1, maintenanceRepository.observeAllRecords().first().size)
    assertEquals(1, repairRepository.observeAll().first().size)
    assertEquals(1, tireRepository.observeAll().first().size)
    assertEquals(1, documentRepository.observeAll().first().size)
    assertEquals(1, expenseRepository.observeAll().first().size)
  }
}
