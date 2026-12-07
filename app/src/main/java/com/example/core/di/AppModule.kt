package com.example.core.di

import android.content.Context
import androidx.room.Room
import com.example.core.database.CarCareDatabase
import com.example.core.database.ChecklistDao
import com.example.core.database.DocumentDao
import com.example.core.database.EvChargingDao
import com.example.core.database.ExpenseBudgetDao
import com.example.core.database.ExpenseDao
import com.example.core.database.FuelDao
import com.example.core.database.InspectionReportDao
import com.example.core.database.MaintenanceDao
import com.example.core.database.ParkingSpotDao
import com.example.core.database.PartWarrantyDao
import com.example.core.database.RepairDao
import com.example.core.database.ReminderDao
import com.example.core.database.RoadsideIncidentDao
import com.example.core.database.SeasonalPrepDao
import com.example.core.database.TireDao
import com.example.core.database.TrafficFineDao
import com.example.core.database.TripDao
import com.example.core.database.VehicleDao
import com.example.core.database.VehicleTechSpecDao
import com.example.core.database.WorkshopDao
import com.example.data.repository.VehicleRepository
import com.example.data.repository.VehicleRepositoryImpl
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

  @Provides
  @Singleton
  fun provideCarCareDatabase(
    @ApplicationContext context: Context,
  ): CarCareDatabase = Room.databaseBuilder(
    context,
    CarCareDatabase::class.java,
    "carcare_saudi.db",
  )
    .addMigrations(
      CarCareDatabase.MIGRATION_1_2,
      CarCareDatabase.MIGRATION_2_3,
      CarCareDatabase.MIGRATION_3_4,
      CarCareDatabase.MIGRATION_4_5,
      CarCareDatabase.MIGRATION_5_6,
      CarCareDatabase.MIGRATION_6_7,
      CarCareDatabase.MIGRATION_7_8,
    )
    .build()

  @Provides
  fun provideVehicleDao(database: CarCareDatabase): VehicleDao = database.vehicleDao()

  @Provides
  fun provideMaintenanceDao(database: CarCareDatabase): MaintenanceDao = database.maintenanceDao()

  @Provides
  fun provideFuelDao(database: CarCareDatabase): FuelDao = database.fuelDao()

  @Provides
  fun provideExpenseDao(database: CarCareDatabase): ExpenseDao = database.expenseDao()

  @Provides
  fun provideRepairDao(database: CarCareDatabase): RepairDao = database.repairDao()

  @Provides
  fun provideTireDao(database: CarCareDatabase): TireDao = database.tireDao()

  @Provides
  fun provideDocumentDao(database: CarCareDatabase): DocumentDao = database.documentDao()

  @Provides
  fun provideReminderDao(database: CarCareDatabase): ReminderDao = database.reminderDao()

  @Provides
  fun provideTripDao(database: CarCareDatabase): TripDao = database.tripDao()

  @Provides
  fun provideChecklistDao(database: CarCareDatabase): ChecklistDao = database.checklistDao()

  @Provides
  fun provideRoadsideIncidentDao(database: CarCareDatabase): RoadsideIncidentDao = database.roadsideIncidentDao()

  @Provides
  fun provideParkingSpotDao(database: CarCareDatabase): ParkingSpotDao = database.parkingSpotDao()

  @Provides
  fun provideEvChargingDao(database: CarCareDatabase): EvChargingDao = database.evChargingDao()

  @Provides
  fun provideSeasonalPrepDao(database: CarCareDatabase): SeasonalPrepDao = database.seasonalPrepDao()

  @Provides
  fun provideExpenseBudgetDao(database: CarCareDatabase): ExpenseBudgetDao = database.expenseBudgetDao()

  @Provides
  fun provideWorkshopDao(database: CarCareDatabase): WorkshopDao = database.workshopDao()

  @Provides
  fun providePartWarrantyDao(database: CarCareDatabase): PartWarrantyDao = database.partWarrantyDao()

  @Provides
  fun provideTrafficFineDao(database: CarCareDatabase): TrafficFineDao = database.trafficFineDao()

  @Provides
  fun provideInspectionReportDao(database: CarCareDatabase): InspectionReportDao = database.inspectionReportDao()

  @Provides
  fun provideVehicleTechSpecDao(database: CarCareDatabase): VehicleTechSpecDao = database.vehicleTechSpecDao()

  @Provides
  @Singleton
  fun provideFirebaseFirestore(
    @ApplicationContext context: Context,
  ): FirebaseFirestore {
    val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
    val databaseId = if (resId != 0) {
      context.getString(resId)
    } else {
      "ai-studio-android-carcares-c997156e-887e-403b-b75f-e4290cd24790"
    }
    return FirebaseFirestore.getInstance(databaseId)
  }

  @Provides
  @Singleton
  fun provideFirebaseAuth(): FirebaseAuth = Firebase.auth
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

  @Binds
  @Singleton
  abstract fun bindVehicleRepository(impl: VehicleRepositoryImpl): VehicleRepository
}
