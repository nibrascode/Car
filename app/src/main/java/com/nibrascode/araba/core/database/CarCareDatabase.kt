package com.nibrascode.araba.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    VehicleEntity::class,
    MaintenanceScheduleEntity::class,
    MaintenanceRecordEntity::class,
    FuelLogEntity::class,
    ExpenseRecordEntity::class,
    RepairRecordEntity::class,
    TireRecordEntity::class,
    VehicleDocumentEntity::class,
    ReminderEntity::class,
    TripLogEntity::class,
    ChecklistRunEntity::class,
    RoadsideIncidentEntity::class,
    ParkingSpotEntity::class,
    EvChargingSessionEntity::class,
    SeasonalPrepEntity::class,
    ExpenseBudgetEntity::class,
    WorkshopEntity::class,
    PartWarrantyEntity::class,
    TrafficFineEntity::class,
    InspectionReportEntity::class,
    VehicleTechSpecEntity::class,
  ],
  version = 8,
  exportSchema = false,
)
abstract class CarCareDatabase : RoomDatabase() {
  abstract fun vehicleDao(): VehicleDao
  abstract fun maintenanceDao(): MaintenanceDao
  abstract fun fuelDao(): FuelDao
  abstract fun expenseDao(): ExpenseDao
  abstract fun repairDao(): RepairDao
  abstract fun tireDao(): TireDao
  abstract fun documentDao(): DocumentDao
  abstract fun reminderDao(): ReminderDao
  abstract fun tripDao(): TripDao
  abstract fun checklistDao(): ChecklistDao
  abstract fun roadsideIncidentDao(): RoadsideIncidentDao
  abstract fun parkingSpotDao(): ParkingSpotDao
  abstract fun evChargingDao(): EvChargingDao
  abstract fun seasonalPrepDao(): SeasonalPrepDao
  abstract fun expenseBudgetDao(): ExpenseBudgetDao
  abstract fun workshopDao(): WorkshopDao
  abstract fun partWarrantyDao(): PartWarrantyDao
  abstract fun trafficFineDao(): TrafficFineDao
  abstract fun inspectionReportDao(): InspectionReportDao
  abstract fun vehicleTechSpecDao(): VehicleTechSpecDao

  companion object {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `maintenance_schedules` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `itemType` TEXT NOT NULL,
            `customTitle` TEXT NOT NULL,
            `intervalKm` INTEGER,
            `intervalDays` INTEGER,
            `lastServiceDateMillis` INTEGER,
            `lastServiceOdometerKm` INTEGER,
            `nextServiceDateMillis` INTEGER,
            `nextServiceMileageKm` INTEGER,
            `intervalSourceNote` TEXT NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_schedules_vehicleId` ON `maintenance_schedules` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_schedules_vehicleId_itemType` ON `maintenance_schedules` (`vehicleId`, `itemType`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `maintenance_records` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `itemType` TEXT NOT NULL,
            `customTitle` TEXT NOT NULL,
            `serviceDateMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `nextServiceDateMillis` INTEGER,
            `nextServiceMileageKm` INTEGER,
            `cost` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `workshop` TEXT NOT NULL,
            `partsUsed` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `attachmentPath` TEXT,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_vehicleId` ON `maintenance_records` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_serviceDateMillis` ON `maintenance_records` (`serviceDateMillis`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_vehicleId_itemType` ON `maintenance_records` (`vehicleId`, `itemType`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `fuel_logs` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `dateMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `liters` REAL NOT NULL,
            `pricePerLiter` REAL NOT NULL,
            `totalAmount` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `station` TEXT NOT NULL,
            `isFullTank` INTEGER NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_fuel_logs_vehicleId` ON `fuel_logs` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_fuel_logs_dateMillis` ON `fuel_logs` (`dateMillis`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_fuel_logs_vehicleId_odometerKm` ON `fuel_logs` (`vehicleId`, `odometerKm`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `expense_records` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `category` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `amount` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `dateMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER,
            `vendor` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_vehicleId` ON `expense_records` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_dateMillis` ON `expense_records` (`dateMillis`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_category` ON `expense_records` (`category`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `repair_records` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `dateMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `systemCategory` TEXT NOT NULL,
            `problemDescription` TEXT NOT NULL,
            `symptoms` TEXT NOT NULL,
            `suspectedCause` TEXT NOT NULL,
            `confirmedDiagnosis` TEXT NOT NULL,
            `repairPerformed` TEXT NOT NULL,
            `replacedParts` TEXT NOT NULL,
            `laborCost` REAL NOT NULL,
            `partsCost` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `workshop` TEXT NOT NULL,
            `warrantyUntilMillis` INTEGER,
            `warrantyNotes` TEXT NOT NULL,
            `attachmentPath` TEXT,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_records_vehicleId` ON `repair_records` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_records_dateMillis` ON `repair_records` (`dateMillis`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_records_systemCategory` ON `repair_records` (`systemCategory`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `tire_records` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `actionType` TEXT NOT NULL,
            `positionLabel` TEXT NOT NULL,
            `brand` TEXT NOT NULL,
            `model` TEXT NOT NULL,
            `size` TEXT NOT NULL,
            `dotCode` TEXT NOT NULL,
            `dateMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `treadDepthMm` REAL,
            `pressurePsi` REAL,
            `conditionStatus` TEXT NOT NULL,
            `cost` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `workshop` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tire_records_vehicleId` ON `tire_records` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tire_records_dateMillis` ON `tire_records` (`dateMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `vehicle_documents` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `category` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `documentNumber` TEXT NOT NULL,
            `issuer` TEXT NOT NULL,
            `issueDateMillis` INTEGER,
            `expiryDateMillis` INTEGER,
            `vaultFilePath` TEXT,
            `mimeType` TEXT,
            `originalFileName` TEXT,
            `isEncrypted` INTEGER NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_vehicle_documents_vehicleId` ON `vehicle_documents` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_vehicle_documents_category` ON `vehicle_documents` (`category`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_vehicle_documents_expiryDateMillis` ON `vehicle_documents` (`expiryDateMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reminders` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `type` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `description` TEXT NOT NULL,
            `dueDateMillis` INTEGER,
            `dueOdometerKm` INTEGER,
            `repeatIntervalDays` INTEGER,
            `repeatIntervalKm` INTEGER,
            `status` TEXT NOT NULL,
            `snoozedUntilMillis` INTEGER,
            `linkedEntityType` TEXT,
            `linkedEntityId` INTEGER,
            `lastNotifiedMilestoneDays` INTEGER,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_vehicleId` ON `reminders` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_status` ON `reminders` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_dueDateMillis` ON `reminders` (`dueDateMillis`)")
      }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `trip_logs` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `title` TEXT NOT NULL,
            `tripType` TEXT NOT NULL,
            `startDateMillis` INTEGER NOT NULL,
            `endDateMillis` INTEGER,
            `startOdometerKm` INTEGER,
            `endOdometerKm` INTEGER,
            `distanceKm` INTEGER NOT NULL,
            `fuelUsedLiters` REAL,
            `extraCosts` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_logs_vehicleId` ON `trip_logs` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_logs_startDateMillis` ON `trip_logs` (`startDateMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `checklist_runs` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `completedAtMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `checkedKeysCsv` TEXT NOT NULL,
            `totalCount` INTEGER NOT NULL,
            `notes` TEXT NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_checklist_runs_vehicleId` ON `checklist_runs` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_checklist_runs_completedAtMillis` ON `checklist_runs` (`completedAtMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `roadside_incidents` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `dateMillis` INTEGER NOT NULL,
            `title` TEXT NOT NULL,
            `locationNote` TEXT NOT NULL,
            `otherPartyOrTow` TEXT NOT NULL,
            `severity` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `photoPathsCsv` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadside_incidents_vehicleId` ON `roadside_incidents` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadside_incidents_dateMillis` ON `roadside_incidents` (`dateMillis`)")
      }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `parking_spots` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `parkedAtMillis` INTEGER NOT NULL,
            `latitude` REAL,
            `longitude` REAL,
            `zoneOrFloor` TEXT NOT NULL,
            `meterExpiresAtMillis` INTEGER,
            `reminderSent` INTEGER NOT NULL,
            `photoPath` TEXT,
            `notes` TEXT NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_parking_spots_vehicleId` ON `parking_spots` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_parking_spots_parkedAtMillis` ON `parking_spots` (`parkedAtMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `ev_charging_sessions` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `dateMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `chargerType` TEXT NOT NULL,
            `energyKwh` REAL NOT NULL,
            `pricePerKwh` REAL NOT NULL,
            `totalCost` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `startSocPercent` INTEGER,
            `endSocPercent` INTEGER,
            `stationName` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_ev_charging_sessions_vehicleId` ON `ev_charging_sessions` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_ev_charging_sessions_dateMillis` ON `ev_charging_sessions` (`dateMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `seasonal_prep_records` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `season` TEXT NOT NULL,
            `seasonYear` INTEGER NOT NULL,
            `checkedKeysCsv` TEXT NOT NULL,
            `updatedAtMillis` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_seasonal_prep_records_vehicleId_season_seasonYear` ON `seasonal_prep_records` (`vehicleId`, `season`, `seasonYear`)")
      }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `expense_budgets` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER,
            `category` TEXT,
            `period` TEXT NOT NULL,
            `limitAmount` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `alertAt80Percent` INTEGER NOT NULL,
            `alertAt100Percent` INTEGER NOT NULL,
            `lastNotifiedPeriodKey` TEXT,
            `lastNotifiedThreshold` INTEGER,
            `updatedAt` INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_budgets_vehicleId` ON `expense_budgets` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_budgets_period` ON `expense_budgets` (`period`)")
      }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `workshops` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name` TEXT NOT NULL,
            `specialty` TEXT NOT NULL,
            `phone` TEXT NOT NULL,
            `address` TEXT NOT NULL,
            `rating` INTEGER NOT NULL,
            `isFavorite` INTEGER NOT NULL,
            `notes` TEXT NOT NULL,
            `updatedAt` INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workshops_isFavorite` ON `workshops` (`isFavorite`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workshops_name` ON `workshops` (`name`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `part_warranties` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `partName` TEXT NOT NULL,
            `brand` TEXT NOT NULL,
            `workshopName` TEXT NOT NULL,
            `installedAtMillis` INTEGER NOT NULL,
            `installedOdometerKm` INTEGER NOT NULL,
            `warrantyMonths` INTEGER,
            `warrantyKm` INTEGER,
            `expiresAtMillis` INTEGER,
            `expiresOdometerKm` INTEGER,
            `cost` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `lastNotifiedMilestoneDays` INTEGER,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_part_warranties_vehicleId` ON `part_warranties` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_part_warranties_expiresAtMillis` ON `part_warranties` (`expiresAtMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `traffic_fines_claims` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `recordType` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `referenceNumber` TEXT NOT NULL,
            `issueDateMillis` INTEGER NOT NULL,
            `dueDateMillis` INTEGER,
            `amount` REAL NOT NULL,
            `currency` TEXT NOT NULL,
            `penaltyPoints` INTEGER NOT NULL,
            `status` TEXT NOT NULL,
            `authorityOrInsurer` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `lastNotifiedMilestoneDays` INTEGER,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_traffic_fines_claims_vehicleId` ON `traffic_fines_claims` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_traffic_fines_claims_status` ON `traffic_fines_claims` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_traffic_fines_claims_dueDateMillis` ON `traffic_fines_claims` (`dueDateMillis`)")
      }
    }

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `inspection_reports` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `vehicleId` INTEGER NOT NULL,
            `title` TEXT NOT NULL,
            `inspectorOrSeller` TEXT NOT NULL,
            `inspectedAtMillis` INTEGER NOT NULL,
            `odometerKm` INTEGER NOT NULL,
            `itemStatusesJson` TEXT NOT NULL,
            `scorePercent` INTEGER NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inspection_reports_vehicleId` ON `inspection_reports` (`vehicleId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inspection_reports_inspectedAtMillis` ON `inspection_reports` (`inspectedAtMillis`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `vehicle_tech_specs` (
            `vehicleId` INTEGER PRIMARY KEY NOT NULL,
            `oilViscosity` TEXT NOT NULL,
            `oilCapacityLiters` TEXT NOT NULL,
            `coolantSpec` TEXT NOT NULL,
            `brakeFluidSpec` TEXT NOT NULL,
            `tirePressureFrontPsi` TEXT NOT NULL,
            `tirePressureRearPsi` TEXT NOT NULL,
            `wheelBoltPattern` TEXT NOT NULL,
            `wiperSizes` TEXT NOT NULL,
            `headlightBulb` TEXT NOT NULL,
            `batterySpec` TEXT NOT NULL,
            `sparkPlugCode` TEXT NOT NULL,
            `filterCodes` TEXT NOT NULL,
            `notes` TEXT NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
      }
    }

    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE vehicles ADD COLUMN assemblyCountry TEXT NOT NULL DEFAULT ''")
      }
    }
  }
}
