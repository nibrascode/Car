package com.nibrascode.araba.core.export

import android.content.Context
import android.net.Uri
import com.nibrascode.araba.core.database.CarCareDatabase
import com.nibrascode.araba.core.database.ChecklistRunEntity
import com.nibrascode.araba.core.database.EvChargingSessionEntity
import com.nibrascode.araba.core.database.ExpenseBudgetEntity
import com.nibrascode.araba.core.database.ExpenseRecordEntity
import com.nibrascode.araba.core.database.FuelLogEntity
import com.nibrascode.araba.core.database.InspectionReportEntity
import com.nibrascode.araba.core.database.MaintenanceRecordEntity
import com.nibrascode.araba.core.database.MaintenanceScheduleEntity
import com.nibrascode.araba.core.database.ParkingSpotEntity
import com.nibrascode.araba.core.database.PartWarrantyEntity
import com.nibrascode.araba.core.database.ReminderEntity
import com.nibrascode.araba.core.database.RepairRecordEntity
import com.nibrascode.araba.core.database.RoadsideIncidentEntity
import com.nibrascode.araba.core.database.SeasonalPrepEntity
import com.nibrascode.araba.core.database.TireRecordEntity
import com.nibrascode.araba.core.database.TrafficFineEntity
import com.nibrascode.araba.core.database.TripLogEntity
import com.nibrascode.araba.core.database.VehicleDocumentEntity
import com.nibrascode.araba.core.database.VehicleEntity
import com.nibrascode.araba.core.database.VehicleTechSpecEntity
import com.nibrascode.araba.core.database.WorkshopEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupVehicleDto(
  val id: Long,
  val manufacturer: String,
  val model: String,
  val modelYear: Int,
  val assemblyCountry: String = "",
  val trim: String = "",
  val vin: String = "",
  val registrationPlate: String,
  val engineType: String = "",
  val engineCapacityCc: Int? = null,
  val fuelType: String,
  val transmission: String,
  val currentOdometerKm: Int,
  val odometerUpdatedAt: Long,
  val purchaseDateMillis: Long? = null,
  val purchasePrice: Double? = null,
  val currency: String,
  val isArchived: Boolean = false,
  val isPrimary: Boolean = false,
  val notes: String = "",
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class BackupScheduleDto(
  val vehicleId: Long,
  val itemType: String,
  val customTitle: String = "",
  val intervalKm: Int? = null,
  val intervalDays: Int? = null,
  val lastServiceDateMillis: Long? = null,
  val lastServiceOdometerKm: Int? = null,
  val nextServiceDateMillis: Long? = null,
  val nextServiceMileageKm: Int? = null,
  val intervalSourceNote: String = "editable_general_guideline",
  val updatedAt: Long,
)

@Serializable
data class BackupMaintenanceRecordDto(
  val vehicleId: Long,
  val itemType: String,
  val customTitle: String = "",
  val serviceDateMillis: Long,
  val odometerKm: Int,
  val nextServiceDateMillis: Long? = null,
  val nextServiceMileageKm: Int? = null,
  val cost: Double,
  val currency: String,
  val workshop: String = "",
  val partsUsed: String = "",
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupFuelLogDto(
  val vehicleId: Long,
  val dateMillis: Long,
  val odometerKm: Int,
  val liters: Double,
  val pricePerLiter: Double,
  val totalAmount: Double,
  val currency: String,
  val station: String = "",
  val isFullTank: Boolean,
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupExpenseDto(
  val vehicleId: Long,
  val category: String,
  val title: String,
  val amount: Double,
  val currency: String,
  val dateMillis: Long,
  val odometerKm: Int? = null,
  val vendor: String = "",
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupRepairDto(
  val vehicleId: Long,
  val dateMillis: Long,
  val odometerKm: Int,
  val systemCategory: String,
  val problemDescription: String,
  val symptoms: String = "",
  val suspectedCause: String = "",
  val confirmedDiagnosis: String = "",
  val repairPerformed: String = "",
  val replacedParts: String = "",
  val laborCost: Double,
  val partsCost: Double,
  val currency: String,
  val workshop: String = "",
  val warrantyUntilMillis: Long? = null,
  val warrantyNotes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupTireDto(
  val vehicleId: Long,
  val actionType: String,
  val positionLabel: String = "",
  val brand: String = "",
  val model: String = "",
  val size: String = "",
  val dotCode: String = "",
  val dateMillis: Long,
  val odometerKm: Int,
  val treadDepthMm: Double? = null,
  val pressurePsi: Double? = null,
  val conditionStatus: String,
  val cost: Double,
  val currency: String,
  val workshop: String = "",
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupDocumentDto(
  val vehicleId: Long,
  val category: String,
  val title: String,
  val documentNumber: String = "",
  val issuer: String = "",
  val issueDateMillis: Long? = null,
  val expiryDateMillis: Long? = null,
  val notes: String = "",
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class BackupReminderDto(
  val vehicleId: Long,
  val type: String,
  val title: String,
  val description: String = "",
  val dueDateMillis: Long? = null,
  val dueOdometerKm: Int? = null,
  val repeatIntervalDays: Int? = null,
  val repeatIntervalKm: Int? = null,
  val status: String,
  val snoozedUntilMillis: Long? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class BackupTripDto(
  val vehicleId: Long,
  val title: String,
  val tripType: String,
  val startDateMillis: Long,
  val endDateMillis: Long? = null,
  val startOdometerKm: Int? = null,
  val endOdometerKm: Int? = null,
  val distanceKm: Int,
  val fuelUsedLiters: Double? = null,
  val extraCosts: Double = 0.0,
  val currency: String,
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupChecklistRunDto(
  val vehicleId: Long,
  val completedAtMillis: Long,
  val odometerKm: Int,
  val checkedKeysCsv: String,
  val totalCount: Int,
  val notes: String = "",
)

@Serializable
data class BackupIncidentDto(
  val vehicleId: Long,
  val dateMillis: Long,
  val title: String,
  val locationNote: String = "",
  val otherPartyOrTow: String = "",
  val severity: String = "minor",
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupParkingSpotDto(
  val vehicleId: Long,
  val parkedAtMillis: Long,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val zoneOrFloor: String = "",
  val meterExpiresAtMillis: Long? = null,
  val reminderSent: Boolean = false,
  val notes: String = "",
)

@Serializable
data class BackupEvChargingDto(
  val vehicleId: Long,
  val dateMillis: Long,
  val odometerKm: Int,
  val chargerType: String,
  val energyKwh: Double,
  val pricePerKwh: Double,
  val totalCost: Double,
  val currency: String,
  val startSocPercent: Int? = null,
  val endSocPercent: Int? = null,
  val stationName: String = "",
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupSeasonalPrepDto(
  val vehicleId: Long,
  val season: String,
  val seasonYear: Int,
  val checkedKeysCsv: String,
  val updatedAtMillis: Long,
)

@Serializable
data class BackupBudgetDto(
  val vehicleId: Long? = null,
  val category: String? = null,
  val period: String = "monthly",
  val limitAmount: Double,
  val currency: String,
  val alertAt80Percent: Boolean = true,
  val alertAt100Percent: Boolean = true,
  val updatedAt: Long,
)

@Serializable
data class BackupWorkshopDto(
  val name: String,
  val specialty: String = "general",
  val phone: String = "",
  val address: String = "",
  val rating: Int = 5,
  val isFavorite: Boolean = false,
  val notes: String = "",
  val updatedAt: Long,
)

@Serializable
data class BackupPartWarrantyDto(
  val vehicleId: Long,
  val partName: String,
  val brand: String = "",
  val workshopName: String = "",
  val installedAtMillis: Long,
  val installedOdometerKm: Int,
  val warrantyMonths: Int? = null,
  val warrantyKm: Int? = null,
  val expiresAtMillis: Long? = null,
  val expiresOdometerKm: Int? = null,
  val cost: Double = 0.0,
  val currency: String,
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupTrafficFineDto(
  val vehicleId: Long,
  val recordType: String = "traffic_fine",
  val title: String,
  val referenceNumber: String = "",
  val issueDateMillis: Long,
  val dueDateMillis: Long? = null,
  val amount: Double = 0.0,
  val currency: String,
  val penaltyPoints: Int = 0,
  val status: String = "unpaid",
  val authorityOrInsurer: String = "",
  val notes: String = "",
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class BackupInspectionReportDto(
  val vehicleId: Long,
  val title: String,
  val inspectorOrSeller: String = "",
  val inspectedAtMillis: Long,
  val odometerKm: Int = 0,
  val itemStatusesJson: String = "{}",
  val scorePercent: Int = 100,
  val notes: String = "",
  val createdAt: Long,
)

@Serializable
data class BackupVehicleTechSpecDto(
  val vehicleId: Long,
  val oilViscosity: String = "",
  val oilCapacityLiters: String = "",
  val coolantSpec: String = "",
  val brakeFluidSpec: String = "",
  val tirePressureFrontPsi: String = "",
  val tirePressureRearPsi: String = "",
  val wheelBoltPattern: String = "",
  val wiperSizes: String = "",
  val headlightBulb: String = "",
  val batterySpec: String = "",
  val sparkPlugCode: String = "",
  val filterCodes: String = "",
  val notes: String = "",
  val updatedAt: Long,
)

@Serializable
data class BackupDataSnapshot(
  val schemaVersion: Int = 8,
  val exportedAtMillis: Long,
  val vehicles: List<BackupVehicleDto>,
  val schedules: List<BackupScheduleDto>,
  val maintenanceRecords: List<BackupMaintenanceRecordDto>,
  val fuelLogs: List<BackupFuelLogDto>,
  val expenses: List<BackupExpenseDto>,
  val repairs: List<BackupRepairDto>,
  val tires: List<BackupTireDto>,
  val documents: List<BackupDocumentDto>,
  val reminders: List<BackupReminderDto>,
  val trips: List<BackupTripDto> = emptyList(),
  val checklistRuns: List<BackupChecklistRunDto> = emptyList(),
  val roadsideIncidents: List<BackupIncidentDto> = emptyList(),
  val parkingSpots: List<BackupParkingSpotDto> = emptyList(),
  val evChargingSessions: List<BackupEvChargingDto> = emptyList(),
  val seasonalPrepRecords: List<BackupSeasonalPrepDto> = emptyList(),
  val budgets: List<BackupBudgetDto> = emptyList(),
  val workshops: List<BackupWorkshopDto> = emptyList(),
  val partWarranties: List<BackupPartWarrantyDto> = emptyList(),
  val finesAndClaims: List<BackupTrafficFineDto> = emptyList(),
  val inspectionReports: List<BackupInspectionReportDto> = emptyList(),
  val vehicleTechSpecs: List<BackupVehicleTechSpecDto> = emptyList(),
)

@Serializable
data class BackupEnvelope(
  val format: String = "CARCARE_BACKUP",
  val formatVersion: Int = 1,
  val encrypted: Boolean = false,
  val checksumSha256: String,
  val saltHex: String? = null,
  val ivHex: String? = null,
  val payloadTextOrCipherHex: String,
)

sealed interface BackupImportResult {
  data class Success(val vehicleCount: Int, val recordCount: Int) : BackupImportResult
  data object CorruptedOrInvalid : BackupImportResult
  data object WrongPassphraseOrEncrypted : BackupImportResult
}

@Singleton
class BackupManager @Inject constructor(
  @ApplicationContext private val context: Context,
  private val database: CarCareDatabase,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
  }

  suspend fun exportSnapshotJson(passphrase: String? = null): String = withContext(Dispatchers.IO) {
    val snapshot = captureSnapshot()
    serializeEnvelope(snapshot, passphrase)
  }

  suspend fun exportToUri(uri: Uri, passphrase: String? = null): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val content = exportSnapshotJson(passphrase)
      context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(content.toByteArray(Charsets.UTF_8))
      } != null
    }.getOrDefault(false)
  }

  suspend fun importFromUri(uri: Uri, passphrase: String? = null): BackupImportResult = withContext(Dispatchers.IO) {
    val raw = runCatching {
      context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    }.getOrNull() ?: return@withContext BackupImportResult.CorruptedOrInvalid
    importFromJsonString(raw, passphrase)
  }

  suspend fun importFromJsonString(raw: String, passphrase: String? = null): BackupImportResult = withContext(Dispatchers.IO) {
    val envelope = runCatching { json.decodeFromString<BackupEnvelope>(raw) }.getOrNull()
      ?: return@withContext BackupImportResult.CorruptedOrInvalid

    if (envelope.format != "CARCARE_BACKUP" || envelope.checksumSha256.isBlank()) {
      return@withContext BackupImportResult.CorruptedOrInvalid
    }

    val snapshotJson = if (envelope.encrypted) {
      if (passphrase.isNullOrBlank() || envelope.saltHex.isNullOrBlank() || envelope.ivHex.isNullOrBlank()) {
        return@withContext BackupImportResult.WrongPassphraseOrEncrypted
      }
      decryptString(
        cipherHex = envelope.payloadTextOrCipherHex,
        saltHex = envelope.saltHex,
        ivHex = envelope.ivHex,
        passphrase = passphrase,
      ) ?: return@withContext BackupImportResult.WrongPassphraseOrEncrypted
    } else {
      envelope.payloadTextOrCipherHex
    }

    val actualHash = sha256Hex(snapshotJson.toByteArray(Charsets.UTF_8))
    if (!actualHash.equals(envelope.checksumSha256, ignoreCase = true)) {
      return@withContext BackupImportResult.CorruptedOrInvalid
    }

    val snapshot = runCatching { json.decodeFromString<BackupDataSnapshot>(snapshotJson) }.getOrNull()
      ?: return@withContext BackupImportResult.CorruptedOrInvalid

    restoreSnapshot(snapshot)
    val totalRecords = snapshot.schedules.size + snapshot.maintenanceRecords.size + snapshot.fuelLogs.size +
      snapshot.expenses.size + snapshot.repairs.size + snapshot.tires.size + snapshot.documents.size +
      snapshot.reminders.size + snapshot.trips.size + snapshot.checklistRuns.size + snapshot.roadsideIncidents.size +
      snapshot.parkingSpots.size + snapshot.evChargingSessions.size + snapshot.seasonalPrepRecords.size +
      snapshot.budgets.size + snapshot.workshops.size + snapshot.partWarranties.size + snapshot.finesAndClaims.size +
      snapshot.inspectionReports.size + snapshot.vehicleTechSpecs.size
    BackupImportResult.Success(vehicleCount = snapshot.vehicles.size, recordCount = totalRecords)
  }

  fun serializeEnvelope(snapshot: BackupDataSnapshot, passphrase: String? = null): String {
    val compactJson = Json { ignoreUnknownKeys = true }.encodeToString(snapshot)
    val hash = sha256Hex(compactJson.toByteArray(Charsets.UTF_8))
    val cleanPass = passphrase?.trim().orEmpty()
    val envelope = if (cleanPass.isNotEmpty()) {
      val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
      val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
      val cipherBytes = encryptBytes(compactJson.toByteArray(Charsets.UTF_8), cleanPass, salt, iv)
      BackupEnvelope(
        encrypted = true,
        checksumSha256 = hash,
        saltHex = salt.toHex(),
        ivHex = iv.toHex(),
        payloadTextOrCipherHex = cipherBytes.toHex(),
      )
    } else {
      BackupEnvelope(
        encrypted = false,
        checksumSha256 = hash,
        payloadTextOrCipherHex = compactJson,
      )
    }
    return json.encodeToString(envelope)
  }

  private suspend fun captureSnapshot(): BackupDataSnapshot {
    val vehicles = database.vehicleDao().observeAllVehicles().first().map { v ->
      BackupVehicleDto(
        id = v.id,
        manufacturer = v.manufacturer,
        model = v.model,
        modelYear = v.modelYear,
        assemblyCountry = v.assemblyCountry,
        trim = v.trim,
        vin = v.vin,
        registrationPlate = v.registrationPlate,
        engineType = v.engineType,
        engineCapacityCc = v.engineCapacityCc,
        fuelType = v.fuelType,
        transmission = v.transmission,
        currentOdometerKm = v.currentOdometerKm,
        odometerUpdatedAt = v.odometerUpdatedAt,
        purchaseDateMillis = v.purchaseDateMillis,
        purchasePrice = v.purchasePrice,
        currency = v.currency,
        isArchived = v.isArchived,
        isPrimary = v.isPrimary,
        notes = v.notes,
        createdAt = v.createdAt,
        updatedAt = v.updatedAt,
      )
    }
    val schedules = database.maintenanceDao().getAllSchedules().map { s ->
      BackupScheduleDto(
        vehicleId = s.vehicleId,
        itemType = s.itemType,
        customTitle = s.customTitle,
        intervalKm = s.intervalKm,
        intervalDays = s.intervalDays,
        lastServiceDateMillis = s.lastServiceDateMillis,
        lastServiceOdometerKm = s.lastServiceOdometerKm,
        nextServiceDateMillis = s.nextServiceDateMillis,
        nextServiceMileageKm = s.nextServiceMileageKm,
        intervalSourceNote = s.intervalSourceNote,
        updatedAt = s.updatedAt,
      )
    }
    val maintenanceRecords = database.maintenanceDao().getAllRecords().map { m ->
      BackupMaintenanceRecordDto(
        vehicleId = m.vehicleId,
        itemType = m.itemType,
        customTitle = m.customTitle,
        serviceDateMillis = m.serviceDateMillis,
        odometerKm = m.odometerKm,
        nextServiceDateMillis = m.nextServiceDateMillis,
        nextServiceMileageKm = m.nextServiceMileageKm,
        cost = m.cost,
        currency = m.currency,
        workshop = m.workshop,
        partsUsed = m.partsUsed,
        notes = m.notes,
        createdAt = m.createdAt,
      )
    }
    val fuelLogs = database.fuelDao().getAll().map { f ->
      BackupFuelLogDto(
        vehicleId = f.vehicleId,
        dateMillis = f.dateMillis,
        odometerKm = f.odometerKm,
        liters = f.liters,
        pricePerLiter = f.pricePerLiter,
        totalAmount = f.totalAmount,
        currency = f.currency,
        station = f.station,
        isFullTank = f.isFullTank,
        notes = f.notes,
        createdAt = f.createdAt,
      )
    }
    val expenses = database.expenseDao().getAll().map { e ->
      BackupExpenseDto(
        vehicleId = e.vehicleId,
        category = e.category,
        title = e.title,
        amount = e.amount,
        currency = e.currency,
        dateMillis = e.dateMillis,
        odometerKm = e.odometerKm,
        vendor = e.vendor,
        notes = e.notes,
        createdAt = e.createdAt,
      )
    }
    val repairs = database.repairDao().getAll().map { r ->
      BackupRepairDto(
        vehicleId = r.vehicleId,
        dateMillis = r.dateMillis,
        odometerKm = r.odometerKm,
        systemCategory = r.systemCategory,
        problemDescription = r.problemDescription,
        symptoms = r.symptoms,
        suspectedCause = r.suspectedCause,
        confirmedDiagnosis = r.confirmedDiagnosis,
        repairPerformed = r.repairPerformed,
        replacedParts = r.replacedParts,
        laborCost = r.laborCost,
        partsCost = r.partsCost,
        currency = r.currency,
        workshop = r.workshop,
        warrantyUntilMillis = r.warrantyUntilMillis,
        warrantyNotes = r.warrantyNotes,
        createdAt = r.createdAt,
      )
    }
    val tires = database.tireDao().getAll().map { t ->
      BackupTireDto(
        vehicleId = t.vehicleId,
        actionType = t.actionType,
        positionLabel = t.positionLabel,
        brand = t.brand,
        model = t.model,
        size = t.size,
        dotCode = t.dotCode,
        dateMillis = t.dateMillis,
        odometerKm = t.odometerKm,
        treadDepthMm = t.treadDepthMm,
        pressurePsi = t.pressurePsi,
        conditionStatus = t.conditionStatus,
        cost = t.cost,
        currency = t.currency,
        workshop = t.workshop,
        notes = t.notes,
        createdAt = t.createdAt,
      )
    }
    val documents = database.documentDao().getAll().map { d ->
      BackupDocumentDto(
        vehicleId = d.vehicleId,
        category = d.category,
        title = d.title,
        documentNumber = d.documentNumber,
        issuer = d.issuer,
        issueDateMillis = d.issueDateMillis,
        expiryDateMillis = d.expiryDateMillis,
        notes = d.notes,
        createdAt = d.createdAt,
        updatedAt = d.updatedAt,
      )
    }
    val reminders = database.reminderDao().getAll().map { rem ->
      BackupReminderDto(
        vehicleId = rem.vehicleId,
        type = rem.type,
        title = rem.title,
        description = rem.description,
        dueDateMillis = rem.dueDateMillis,
        dueOdometerKm = rem.dueOdometerKm,
        repeatIntervalDays = rem.repeatIntervalDays,
        repeatIntervalKm = rem.repeatIntervalKm,
        status = rem.status,
        snoozedUntilMillis = rem.snoozedUntilMillis,
        createdAt = rem.createdAt,
        updatedAt = rem.updatedAt,
      )
    }
    val trips = database.tripDao().getAll().map { t ->
      BackupTripDto(
        vehicleId = t.vehicleId,
        title = t.title,
        tripType = t.tripType,
        startDateMillis = t.startDateMillis,
        endDateMillis = t.endDateMillis,
        startOdometerKm = t.startOdometerKm,
        endOdometerKm = t.endOdometerKm,
        distanceKm = t.distanceKm,
        fuelUsedLiters = t.fuelUsedLiters,
        extraCosts = t.extraCosts,
        currency = t.currency,
        notes = t.notes,
        createdAt = t.createdAt,
      )
    }
    val checklistRuns = database.checklistDao().getAll().map { c ->
      BackupChecklistRunDto(
        vehicleId = c.vehicleId,
        completedAtMillis = c.completedAtMillis,
        odometerKm = c.odometerKm,
        checkedKeysCsv = c.checkedKeysCsv,
        totalCount = c.totalCount,
        notes = c.notes,
      )
    }
    val incidents = database.roadsideIncidentDao().getAll().map { i ->
      BackupIncidentDto(
        vehicleId = i.vehicleId,
        dateMillis = i.dateMillis,
        title = i.title,
        locationNote = i.locationNote,
        otherPartyOrTow = i.otherPartyOrTow,
        severity = i.severity,
        notes = i.notes,
        createdAt = i.createdAt,
      )
    }
    val parkingSpots = database.parkingSpotDao().getAll().map { p ->
      BackupParkingSpotDto(
        vehicleId = p.vehicleId,
        parkedAtMillis = p.parkedAtMillis,
        latitude = p.latitude,
        longitude = p.longitude,
        zoneOrFloor = p.zoneOrFloor,
        meterExpiresAtMillis = p.meterExpiresAtMillis,
        reminderSent = p.reminderSent,
        notes = p.notes,
      )
    }
    val evChargingSessions = database.evChargingDao().getAll().map { ev ->
      BackupEvChargingDto(
        vehicleId = ev.vehicleId,
        dateMillis = ev.dateMillis,
        odometerKm = ev.odometerKm,
        chargerType = ev.chargerType,
        energyKwh = ev.energyKwh,
        pricePerKwh = ev.pricePerKwh,
        totalCost = ev.totalCost,
        currency = ev.currency,
        startSocPercent = ev.startSocPercent,
        endSocPercent = ev.endSocPercent,
        stationName = ev.stationName,
        notes = ev.notes,
        createdAt = ev.createdAt,
      )
    }
    val seasonalPrepRecords = database.seasonalPrepDao().getAll().map { sp ->
      BackupSeasonalPrepDto(
        vehicleId = sp.vehicleId,
        season = sp.season,
        seasonYear = sp.seasonYear,
        checkedKeysCsv = sp.checkedKeysCsv,
        updatedAtMillis = sp.updatedAtMillis,
      )
    }
    val budgets = database.expenseBudgetDao().getAll().map { b ->
      BackupBudgetDto(
        vehicleId = b.vehicleId,
        category = b.category,
        period = b.period,
        limitAmount = b.limitAmount,
        currency = b.currency,
        alertAt80Percent = b.alertAt80Percent,
        alertAt100Percent = b.alertAt100Percent,
        updatedAt = b.updatedAt,
      )
    }
    val workshops = database.workshopDao().getAll().map { w ->
      BackupWorkshopDto(
        name = w.name,
        specialty = w.specialty,
        phone = w.phone,
        address = w.address,
        rating = w.rating,
        isFavorite = w.isFavorite,
        notes = w.notes,
        updatedAt = w.updatedAt,
      )
    }
    val partWarranties = database.partWarrantyDao().getAll().map { pw ->
      BackupPartWarrantyDto(
        vehicleId = pw.vehicleId,
        partName = pw.partName,
        brand = pw.brand,
        workshopName = pw.workshopName,
        installedAtMillis = pw.installedAtMillis,
        installedOdometerKm = pw.installedOdometerKm,
        warrantyMonths = pw.warrantyMonths,
        warrantyKm = pw.warrantyKm,
        expiresAtMillis = pw.expiresAtMillis,
        expiresOdometerKm = pw.expiresOdometerKm,
        cost = pw.cost,
        currency = pw.currency,
        notes = pw.notes,
        createdAt = pw.createdAt,
      )
    }
    val finesAndClaims = database.trafficFineDao().getAll().map { fc ->
      BackupTrafficFineDto(
        vehicleId = fc.vehicleId,
        recordType = fc.recordType,
        title = fc.title,
        referenceNumber = fc.referenceNumber,
        issueDateMillis = fc.issueDateMillis,
        dueDateMillis = fc.dueDateMillis,
        amount = fc.amount,
        currency = fc.currency,
        penaltyPoints = fc.penaltyPoints,
        status = fc.status,
        authorityOrInsurer = fc.authorityOrInsurer,
        notes = fc.notes,
        createdAt = fc.createdAt,
        updatedAt = fc.updatedAt,
      )
    }
    val inspectionReports = database.inspectionReportDao().getAll().map { ir ->
      BackupInspectionReportDto(
        vehicleId = ir.vehicleId,
        title = ir.title,
        inspectorOrSeller = ir.inspectorOrSeller,
        inspectedAtMillis = ir.inspectedAtMillis,
        odometerKm = ir.odometerKm,
        itemStatusesJson = ir.itemStatusesJson,
        scorePercent = ir.scorePercent,
        notes = ir.notes,
        createdAt = ir.createdAt,
      )
    }
    val vehicleTechSpecs = database.vehicleTechSpecDao().getAll().map { sp ->
      BackupVehicleTechSpecDto(
        vehicleId = sp.vehicleId,
        oilViscosity = sp.oilViscosity,
        oilCapacityLiters = sp.oilCapacityLiters,
        coolantSpec = sp.coolantSpec,
        brakeFluidSpec = sp.brakeFluidSpec,
        tirePressureFrontPsi = sp.tirePressureFrontPsi,
        tirePressureRearPsi = sp.tirePressureRearPsi,
        wheelBoltPattern = sp.wheelBoltPattern,
        wiperSizes = sp.wiperSizes,
        headlightBulb = sp.headlightBulb,
        batterySpec = sp.batterySpec,
        sparkPlugCode = sp.sparkPlugCode,
        filterCodes = sp.filterCodes,
        notes = sp.notes,
        updatedAt = sp.updatedAt,
      )
    }
    return BackupDataSnapshot(
      exportedAtMillis = System.currentTimeMillis(),
      vehicles = vehicles,
      schedules = schedules,
      maintenanceRecords = maintenanceRecords,
      fuelLogs = fuelLogs,
      expenses = expenses,
      repairs = repairs,
      tires = tires,
      documents = documents,
      reminders = reminders,
      trips = trips,
      checklistRuns = checklistRuns,
      roadsideIncidents = incidents,
      parkingSpots = parkingSpots,
      evChargingSessions = evChargingSessions,
      seasonalPrepRecords = seasonalPrepRecords,
      budgets = budgets,
      workshops = workshops,
      partWarranties = partWarranties,
      finesAndClaims = finesAndClaims,
      inspectionReports = inspectionReports,
      vehicleTechSpecs = vehicleTechSpecs,
    )
  }

  private suspend fun restoreSnapshot(snapshot: BackupDataSnapshot) {
    val idMap = mutableMapOf<Long, Long>()
    for (v in snapshot.vehicles) {
      val newId = database.vehicleDao().insertVehicle(
        VehicleEntity(
          id = 0L,
          manufacturer = v.manufacturer,
          model = v.model,
          modelYear = v.modelYear,
          assemblyCountry = v.assemblyCountry,
          trim = v.trim,
          vin = v.vin,
          registrationPlate = v.registrationPlate,
          engineType = v.engineType,
          engineCapacityCc = v.engineCapacityCc,
          fuelType = v.fuelType,
          transmission = v.transmission,
          currentOdometerKm = v.currentOdometerKm,
          odometerUpdatedAt = v.odometerUpdatedAt,
          purchaseDateMillis = v.purchaseDateMillis,
          purchasePrice = v.purchasePrice,
          currency = v.currency,
          imagePath = null,
          isArchived = v.isArchived,
          isPrimary = v.isPrimary,
          notes = v.notes,
          createdAt = v.createdAt,
          updatedAt = v.updatedAt,
        ),
      )
      idMap[v.id] = newId
    }
    for (s in snapshot.schedules) {
      val vid = idMap[s.vehicleId] ?: continue
      database.maintenanceDao().upsertSchedule(
        MaintenanceScheduleEntity(
          vehicleId = vid,
          itemType = s.itemType,
          customTitle = s.customTitle,
          intervalKm = s.intervalKm,
          intervalDays = s.intervalDays,
          lastServiceDateMillis = s.lastServiceDateMillis,
          lastServiceOdometerKm = s.lastServiceOdometerKm,
          nextServiceDateMillis = s.nextServiceDateMillis,
          nextServiceMileageKm = s.nextServiceMileageKm,
          intervalSourceNote = s.intervalSourceNote,
          updatedAt = s.updatedAt,
        ),
      )
    }
    for (m in snapshot.maintenanceRecords) {
      val vid = idMap[m.vehicleId] ?: continue
      database.maintenanceDao().insertRecord(
        MaintenanceRecordEntity(
          vehicleId = vid,
          itemType = m.itemType,
          customTitle = m.customTitle,
          serviceDateMillis = m.serviceDateMillis,
          odometerKm = m.odometerKm,
          nextServiceDateMillis = m.nextServiceDateMillis,
          nextServiceMileageKm = m.nextServiceMileageKm,
          cost = m.cost,
          currency = m.currency,
          workshop = m.workshop,
          partsUsed = m.partsUsed,
          notes = m.notes,
          createdAt = m.createdAt,
        ),
      )
    }
    for (f in snapshot.fuelLogs) {
      val vid = idMap[f.vehicleId] ?: continue
      database.fuelDao().insert(
        FuelLogEntity(
          vehicleId = vid,
          dateMillis = f.dateMillis,
          odometerKm = f.odometerKm,
          liters = f.liters,
          pricePerLiter = f.pricePerLiter,
          totalAmount = f.totalAmount,
          currency = f.currency,
          station = f.station,
          isFullTank = f.isFullTank,
          notes = f.notes,
          createdAt = f.createdAt,
        ),
      )
    }
    for (e in snapshot.expenses) {
      val vid = idMap[e.vehicleId] ?: continue
      database.expenseDao().insert(
        ExpenseRecordEntity(
          vehicleId = vid,
          category = e.category,
          title = e.title,
          amount = e.amount,
          currency = e.currency,
          dateMillis = e.dateMillis,
          odometerKm = e.odometerKm,
          vendor = e.vendor,
          notes = e.notes,
          createdAt = e.createdAt,
        ),
      )
    }
    for (r in snapshot.repairs) {
      val vid = idMap[r.vehicleId] ?: continue
      database.repairDao().insert(
        RepairRecordEntity(
          vehicleId = vid,
          dateMillis = r.dateMillis,
          odometerKm = r.odometerKm,
          systemCategory = r.systemCategory,
          problemDescription = r.problemDescription,
          symptoms = r.symptoms,
          suspectedCause = r.suspectedCause,
          confirmedDiagnosis = r.confirmedDiagnosis,
          repairPerformed = r.repairPerformed,
          replacedParts = r.replacedParts,
          laborCost = r.laborCost,
          partsCost = r.partsCost,
          currency = r.currency,
          workshop = r.workshop,
          warrantyUntilMillis = r.warrantyUntilMillis,
          warrantyNotes = r.warrantyNotes,
          createdAt = r.createdAt,
        ),
      )
    }
    for (t in snapshot.tires) {
      val vid = idMap[t.vehicleId] ?: continue
      database.tireDao().insert(
        TireRecordEntity(
          vehicleId = vid,
          actionType = t.actionType,
          positionLabel = t.positionLabel,
          brand = t.brand,
          model = t.model,
          size = t.size,
          dotCode = t.dotCode,
          dateMillis = t.dateMillis,
          odometerKm = t.odometerKm,
          treadDepthMm = t.treadDepthMm,
          pressurePsi = t.pressurePsi,
          conditionStatus = t.conditionStatus,
          cost = t.cost,
          currency = t.currency,
          workshop = t.workshop,
          notes = t.notes,
          createdAt = t.createdAt,
        ),
      )
    }
    for (d in snapshot.documents) {
      val vid = idMap[d.vehicleId] ?: continue
      database.documentDao().insert(
        VehicleDocumentEntity(
          vehicleId = vid,
          category = d.category,
          title = d.title,
          documentNumber = d.documentNumber,
          issuer = d.issuer,
          issueDateMillis = d.issueDateMillis,
          expiryDateMillis = d.expiryDateMillis,
          notes = d.notes,
          createdAt = d.createdAt,
          updatedAt = d.updatedAt,
        ),
      )
    }
    for (rem in snapshot.reminders) {
      val vid = idMap[rem.vehicleId] ?: continue
      database.reminderDao().insert(
        ReminderEntity(
          vehicleId = vid,
          type = rem.type,
          title = rem.title,
          description = rem.description,
          dueDateMillis = rem.dueDateMillis,
          dueOdometerKm = rem.dueOdometerKm,
          repeatIntervalDays = rem.repeatIntervalDays,
          repeatIntervalKm = rem.repeatIntervalKm,
          status = rem.status,
          snoozedUntilMillis = rem.snoozedUntilMillis,
          createdAt = rem.createdAt,
          updatedAt = rem.updatedAt,
        ),
      )
    }
    for (tr in snapshot.trips) {
      val vid = idMap[tr.vehicleId] ?: continue
      database.tripDao().insert(
        TripLogEntity(
          vehicleId = vid,
          title = tr.title,
          tripType = tr.tripType,
          startDateMillis = tr.startDateMillis,
          endDateMillis = tr.endDateMillis,
          startOdometerKm = tr.startOdometerKm,
          endOdometerKm = tr.endOdometerKm,
          distanceKm = tr.distanceKm,
          fuelUsedLiters = tr.fuelUsedLiters,
          extraCosts = tr.extraCosts,
          currency = tr.currency,
          notes = tr.notes,
          createdAt = tr.createdAt,
        ),
      )
    }
    for (cr in snapshot.checklistRuns) {
      val vid = idMap[cr.vehicleId] ?: continue
      database.checklistDao().insert(
        ChecklistRunEntity(
          vehicleId = vid,
          completedAtMillis = cr.completedAtMillis,
          odometerKm = cr.odometerKm,
          checkedKeysCsv = cr.checkedKeysCsv,
          totalCount = cr.totalCount,
          notes = cr.notes,
        ),
      )
    }
    for (inc in snapshot.roadsideIncidents) {
      val vid = idMap[inc.vehicleId] ?: continue
      database.roadsideIncidentDao().insert(
        RoadsideIncidentEntity(
          vehicleId = vid,
          dateMillis = inc.dateMillis,
          title = inc.title,
          locationNote = inc.locationNote,
          otherPartyOrTow = inc.otherPartyOrTow,
          severity = inc.severity,
          notes = inc.notes,
          createdAt = inc.createdAt,
        ),
      )
    }
    for (p in snapshot.parkingSpots) {
      val vid = idMap[p.vehicleId] ?: continue
      database.parkingSpotDao().insert(
        ParkingSpotEntity(
          vehicleId = vid,
          parkedAtMillis = p.parkedAtMillis,
          latitude = p.latitude,
          longitude = p.longitude,
          zoneOrFloor = p.zoneOrFloor,
          meterExpiresAtMillis = p.meterExpiresAtMillis,
          reminderSent = p.reminderSent,
          notes = p.notes,
        ),
      )
    }
    for (ev in snapshot.evChargingSessions) {
      val vid = idMap[ev.vehicleId] ?: continue
      database.evChargingDao().insert(
        EvChargingSessionEntity(
          vehicleId = vid,
          dateMillis = ev.dateMillis,
          odometerKm = ev.odometerKm,
          chargerType = ev.chargerType,
          energyKwh = ev.energyKwh,
          pricePerKwh = ev.pricePerKwh,
          totalCost = ev.totalCost,
          currency = ev.currency,
          startSocPercent = ev.startSocPercent,
          endSocPercent = ev.endSocPercent,
          stationName = ev.stationName,
          notes = ev.notes,
          createdAt = ev.createdAt,
        ),
      )
    }
    for (sp in snapshot.seasonalPrepRecords) {
      val vid = idMap[sp.vehicleId] ?: continue
      database.seasonalPrepDao().upsert(
        SeasonalPrepEntity(
          vehicleId = vid,
          season = sp.season,
          seasonYear = sp.seasonYear,
          checkedKeysCsv = sp.checkedKeysCsv,
          updatedAtMillis = sp.updatedAtMillis,
        ),
      )
    }
    for (b in snapshot.budgets) {
      val vid = b.vehicleId?.let { idMap[it] }
      if (b.vehicleId != null && vid == null) continue
      database.expenseBudgetDao().upsert(
        ExpenseBudgetEntity(
          vehicleId = vid,
          category = b.category,
          period = b.period,
          limitAmount = b.limitAmount,
          currency = b.currency,
          alertAt80Percent = b.alertAt80Percent,
          alertAt100Percent = b.alertAt100Percent,
          updatedAt = b.updatedAt,
        ),
      )
    }
    for (w in snapshot.workshops) {
      database.workshopDao().upsert(
        WorkshopEntity(
          name = w.name,
          specialty = w.specialty,
          phone = w.phone,
          address = w.address,
          rating = w.rating,
          isFavorite = w.isFavorite,
          notes = w.notes,
          updatedAt = w.updatedAt,
        ),
      )
    }
    for (pw in snapshot.partWarranties) {
      val vid = idMap[pw.vehicleId] ?: continue
      database.partWarrantyDao().upsert(
        PartWarrantyEntity(
          vehicleId = vid,
          partName = pw.partName,
          brand = pw.brand,
          workshopName = pw.workshopName,
          installedAtMillis = pw.installedAtMillis,
          installedOdometerKm = pw.installedOdometerKm,
          warrantyMonths = pw.warrantyMonths,
          warrantyKm = pw.warrantyKm,
          expiresAtMillis = pw.expiresAtMillis,
          expiresOdometerKm = pw.expiresOdometerKm,
          cost = pw.cost,
          currency = pw.currency,
          notes = pw.notes,
          createdAt = pw.createdAt,
        ),
      )
    }
    for (fc in snapshot.finesAndClaims) {
      val vid = idMap[fc.vehicleId] ?: continue
      database.trafficFineDao().upsert(
        TrafficFineEntity(
          vehicleId = vid,
          recordType = fc.recordType,
          title = fc.title,
          referenceNumber = fc.referenceNumber,
          issueDateMillis = fc.issueDateMillis,
          dueDateMillis = fc.dueDateMillis,
          amount = fc.amount,
          currency = fc.currency,
          penaltyPoints = fc.penaltyPoints,
          status = fc.status,
          authorityOrInsurer = fc.authorityOrInsurer,
          notes = fc.notes,
          createdAt = fc.createdAt,
          updatedAt = fc.updatedAt,
        ),
      )
    }
    for (ir in snapshot.inspectionReports) {
      val vid = idMap[ir.vehicleId] ?: continue
      database.inspectionReportDao().upsert(
        InspectionReportEntity(
          vehicleId = vid,
          title = ir.title,
          inspectorOrSeller = ir.inspectorOrSeller,
          inspectedAtMillis = ir.inspectedAtMillis,
          odometerKm = ir.odometerKm,
          itemStatusesJson = ir.itemStatusesJson,
          scorePercent = ir.scorePercent,
          notes = ir.notes,
          createdAt = ir.createdAt,
        ),
      )
    }
    for (sp in snapshot.vehicleTechSpecs) {
      val vid = idMap[sp.vehicleId] ?: continue
      database.vehicleTechSpecDao().upsert(
        VehicleTechSpecEntity(
          vehicleId = vid,
          oilViscosity = sp.oilViscosity,
          oilCapacityLiters = sp.oilCapacityLiters,
          coolantSpec = sp.coolantSpec,
          brakeFluidSpec = sp.brakeFluidSpec,
          tirePressureFrontPsi = sp.tirePressureFrontPsi,
          tirePressureRearPsi = sp.tirePressureRearPsi,
          wheelBoltPattern = sp.wheelBoltPattern,
          wiperSizes = sp.wiperSizes,
          headlightBulb = sp.headlightBulb,
          batterySpec = sp.batterySpec,
          sparkPlugCode = sp.sparkPlugCode,
          filterCodes = sp.filterCodes,
          notes = sp.notes,
          updatedAt = sp.updatedAt,
        ),
      )
    }
  }

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

  private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
    return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
  }

  private fun encryptBytes(plain: ByteArray, passphrase: String, salt: ByteArray, iv: ByteArray): ByteArray {
    val key = deriveKey(passphrase, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
    return cipher.doFinal(plain)
  }

  private fun decryptString(cipherHex: String, saltHex: String, ivHex: String, passphrase: String): String? {
    return runCatching {
      val key = deriveKey(passphrase, saltHex.hexToBytes())
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, ivHex.hexToBytes()))
      String(cipher.doFinal(cipherHex.hexToBytes()), Charsets.UTF_8)
    }.getOrNull()
  }

  private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

  private fun String.hexToBytes(): ByteArray {
    check(length % 2 == 0)
    return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
  }
}
