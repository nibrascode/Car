package com.nibrascode.araba

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nibrascode.araba.core.database.CarCareDatabase
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.storage.PrivateImageStorage
import com.nibrascode.araba.data.repository.VehicleRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VehicleDatabaseRobolectricTest {

  private lateinit var database: CarCareDatabase
  private lateinit var repository: VehicleRepositoryImpl

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    database = Room.inMemoryDatabaseBuilder(context, CarCareDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repository = VehicleRepositoryImpl(
      vehicleDao = database.vehicleDao(),
      privateImageStorage = PrivateImageStorage(context),
    )
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `empty database emits empty vehicle lists`() = runTest {
    assertTrue(repository.observeActiveVehicles().first().isEmpty())
    assertTrue(repository.observeArchivedVehicles().first().isEmpty())
  }

  @Test
  fun `multi vehicle lifecycle supports primary promotion archive restore and delete`() = runTest {
    val firstId = repository.saveVehicle(
      Vehicle(
        manufacturer = "Toyota",
        model = "Camry",
        modelYear = 2023,
        registrationPlate = "KSA 1001",
        fuelType = FuelType.HYBRID,
        transmission = TransmissionType.CVT,
        currentOdometerKm = 24000,
        currency = CurrencyCode.SAR,
      ),
    )
    val first = repository.getVehicle(firstId)
    assertNotNull(first)
    assertTrue("First vehicle should automatically become primary", first!!.isPrimary)

    val secondId = repository.saveVehicle(
      Vehicle(
        manufacturer = "Lucid",
        model = "Air",
        modelYear = 2025,
        registrationPlate = "EV 8899",
        fuelType = FuelType.ELECTRIC,
        transmission = TransmissionType.SINGLE_SPEED,
        currentOdometerKm = 4200,
        currency = CurrencyCode.SAR,
        isPrimary = true,
      ),
    )
    val second = repository.getVehicle(secondId)!!
    assertTrue(second.isPrimary)
    assertFalse(repository.getVehicle(firstId)!!.isPrimary)

    // Update odometer
    repository.updateOdometer(secondId, 5100)
    assertEquals(5100, repository.getVehicle(secondId)!!.currentOdometerKm)

    // Archive primary promotes remaining active vehicle
    repository.archiveVehicle(secondId)
    assertEquals(1, repository.observeActiveVehicles().first().size)
    assertEquals(1, repository.observeArchivedVehicles().first().size)
    assertTrue(repository.getVehicle(firstId)!!.isPrimary)

    // Restore archived vehicle
    repository.restoreVehicle(secondId)
    assertEquals(2, repository.observeActiveVehicles().first().size)
    assertEquals(0, repository.observeArchivedVehicles().first().size)

    // Delete permanently
    repository.deleteVehicle(secondId)
    assertNull(repository.getVehicle(secondId))
    assertEquals(1, repository.observeActiveVehicles().first().size)
  }
}
