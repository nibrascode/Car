package com.nibrascode.araba.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle

@Entity(
  tableName = "vehicles",
  indices = [
    Index(value = ["isArchived"]),
    Index(value = ["isPrimary"]),
    Index(value = ["vin"]),
  ],
)
data class VehicleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val manufacturer: String,
  val model: String,
  val modelYear: Int,
  val assemblyCountry: String = "",
  val trim: String = "",
  val vin: String = "",
  val registrationPlate: String,
  val engineType: String = "",
  val engineCapacityCc: Int? = null,
  val fuelType: String = FuelType.PETROL.key,
  val transmission: String = TransmissionType.AUTOMATIC.key,
  val currentOdometerKm: Int,
  val odometerUpdatedAt: Long,
  val purchaseDateMillis: Long? = null,
  val purchasePrice: Double? = null,
  val currency: String = CurrencyCode.SAR.code,
  val imagePath: String? = null,
  val isArchived: Boolean = false,
  val isPrimary: Boolean = false,
  val notes: String = "",
  val createdAt: Long,
  val updatedAt: Long,
)

fun VehicleEntity.toDomain(): Vehicle = Vehicle(
  id = id,
  manufacturer = manufacturer,
  model = model,
  modelYear = modelYear,
  assemblyCountry = assemblyCountry,
  trim = trim,
  vin = vin,
  registrationPlate = registrationPlate,
  engineType = engineType,
  engineCapacityCc = engineCapacityCc,
  fuelType = FuelType.fromKey(fuelType),
  transmission = TransmissionType.fromKey(transmission),
  currentOdometerKm = currentOdometerKm,
  odometerUpdatedAt = odometerUpdatedAt,
  purchaseDateMillis = purchaseDateMillis,
  purchasePrice = purchasePrice,
  currency = CurrencyCode.fromCode(currency),
  imagePath = imagePath,
  isArchived = isArchived,
  isPrimary = isPrimary,
  notes = notes,
  createdAt = createdAt,
  updatedAt = updatedAt,
)

fun Vehicle.toEntity(): VehicleEntity = VehicleEntity(
  id = id,
  manufacturer = manufacturer.trim(),
  model = model.trim(),
  modelYear = modelYear,
  assemblyCountry = assemblyCountry.trim(),
  trim = trim.trim(),
  vin = vin.trim().uppercase(),
  registrationPlate = registrationPlate.trim().uppercase(),
  engineType = engineType.trim(),
  engineCapacityCc = engineCapacityCc,
  fuelType = fuelType.key,
  transmission = transmission.key,
  currentOdometerKm = currentOdometerKm,
  odometerUpdatedAt = odometerUpdatedAt,
  purchaseDateMillis = purchaseDateMillis,
  purchasePrice = purchasePrice,
  currency = currency.code,
  imagePath = imagePath,
  isArchived = isArchived,
  isPrimary = isPrimary,
  notes = notes.trim(),
  createdAt = createdAt,
  updatedAt = updatedAt,
)
