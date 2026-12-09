package com.nibrascode.araba.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
  @Query("SELECT * FROM vehicles WHERE isArchived = 0 ORDER BY isPrimary DESC, updatedAt DESC")
  fun observeActiveVehicles(): Flow<List<VehicleEntity>>

  @Query("SELECT * FROM vehicles WHERE isArchived = 1 ORDER BY updatedAt DESC")
  fun observeArchivedVehicles(): Flow<List<VehicleEntity>>

  @Query("SELECT * FROM vehicles ORDER BY isArchived ASC, isPrimary DESC, updatedAt DESC")
  fun observeAllVehicles(): Flow<List<VehicleEntity>>

  @Query("SELECT * FROM vehicles WHERE id = :id LIMIT 1")
  fun observeVehicleById(id: Long): Flow<VehicleEntity?>

  @Query("SELECT * FROM vehicles WHERE id = :id LIMIT 1")
  suspend fun getVehicleById(id: Long): VehicleEntity?

  @Query("SELECT COUNT(*) FROM vehicles WHERE isArchived = 0")
  suspend fun countActiveVehicles(): Int

  @Query("SELECT * FROM vehicles WHERE isArchived = 0 ORDER BY updatedAt DESC LIMIT 1")
  suspend fun getFirstActiveVehicle(): VehicleEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertVehicle(entity: VehicleEntity): Long

  @Update
  suspend fun updateVehicle(entity: VehicleEntity)

  @Query("UPDATE vehicles SET currentOdometerKm = :odometerKm, odometerUpdatedAt = :updatedAt, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateOdometer(id: Long, odometerKm: Int, updatedAt: Long)

  @Query("UPDATE vehicles SET isArchived = :archived, isPrimary = CASE WHEN :archived = 1 THEN 0 ELSE isPrimary END, updatedAt = :updatedAt WHERE id = :id")
  suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long)

  @Query("UPDATE vehicles SET isPrimary = 0")
  suspend fun clearPrimaryFlags()

  @Query("UPDATE vehicles SET isPrimary = 1, updatedAt = :updatedAt WHERE id = :id")
  suspend fun setPrimaryFlag(id: Long, updatedAt: Long)

  @Query("DELETE FROM vehicles WHERE id = :id")
  suspend fun deleteVehicleById(id: Long)

  @Transaction
  suspend fun markAsPrimary(id: Long, updatedAt: Long) {
    clearPrimaryFlags()
    setPrimaryFlag(id, updatedAt)
  }
}
