package com.motologic.garage.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GarageDao {

    // --- VEHICLES ---

    @Query("SELECT * FROM cached_vehicles WHERE user_id = :userId ORDER BY updated_at_millis ASC")
    fun observeVehicles(userId: String): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM cached_vehicles WHERE user_id = :userId ORDER BY updated_at_millis ASC")
    suspend fun getVehiclesOnce(userId: String): List<VehicleEntity>

    @Query("SELECT * FROM cached_vehicles ORDER BY updated_at_millis ASC")
    suspend fun getAllVehiclesOnce(): List<VehicleEntity>

    @Query("SELECT * FROM cached_vehicles WHERE id = :vehicleId LIMIT 1")
    suspend fun getVehicleById(vehicleId: String): VehicleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVehicle(vehicle: VehicleEntity)

    @Upsert
    suspend fun upsertVehicles(vehicles: List<VehicleEntity>)

    @Update
    suspend fun updateVehicle(vehicle: VehicleEntity)

    @Delete
    suspend fun deleteVehicle(vehicle: VehicleEntity)

    @Query("DELETE FROM cached_vehicles WHERE id = :vehicleId")
    suspend fun deleteVehicleById(vehicleId: String)

    @Query("DELETE FROM cached_vehicles WHERE user_id = :userId")
    suspend fun clearVehiclesForUser(userId: String)

    @Query("DELETE FROM cached_vehicles WHERE user_id = :userId AND id NOT IN (:activeIds)")
    suspend fun deleteRemovedVehiclesForUser(userId: String, activeIds: List<String>)

    @Transaction
    suspend fun syncVehiclesForUser(userId: String, vehicles: List<VehicleEntity>) {
        if (vehicles.isEmpty()) {
            clearVehiclesForUser(userId)
        } else {
            deleteRemovedVehiclesForUser(userId, vehicles.map { it.id })
            upsertVehicles(vehicles)
        }
    }

    // --- COMPONENTS ---

    @Query("SELECT * FROM cached_components WHERE vehicle_id = :vehicleId ORDER BY name ASC")
    fun observeComponents(vehicleId: String): Flow<List<ComponentEntity>>

    @Query("SELECT * FROM cached_components WHERE vehicle_id = :vehicleId ORDER BY name ASC")
    suspend fun getComponentsOnce(vehicleId: String): List<ComponentEntity>

    @Query("SELECT * FROM cached_components")
    suspend fun getAllComponentsOnce(): List<ComponentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComponents(components: List<ComponentEntity>)

    @Update
    suspend fun updateComponent(component: ComponentEntity)

    @Delete
    suspend fun deleteComponent(component: ComponentEntity)

    @Query("DELETE FROM cached_components WHERE id = :componentId")
    suspend fun deleteComponentById(componentId: String)

    @Query("DELETE FROM cached_components WHERE vehicle_id = :vehicleId")
    suspend fun clearComponentsForVehicle(vehicleId: String)

    @Query("DELETE FROM cached_components WHERE vehicle_id = :vehicleId")
    suspend fun deleteComponentsByVehicleId(vehicleId: String)

    @Transaction
    suspend fun replaceComponentsForVehicle(vehicleId: String, components: List<ComponentEntity>) {
        clearComponentsForVehicle(vehicleId)
        if (components.isNotEmpty()) {
            insertComponents(components)
        }
    }

    // --- SERVICE RECORDS ---

    @Query("SELECT * FROM cached_service_records WHERE vehicle_id = :vehicleId ORDER BY date_millis DESC")
    fun observeServiceRecords(vehicleId: String): Flow<List<ServiceRecordEntity>>

    @Query("SELECT * FROM cached_service_records WHERE vehicle_id = :vehicleId ORDER BY date_millis DESC")
    suspend fun getServiceRecordsOnce(vehicleId: String): List<ServiceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceRecord(record: ServiceRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceRecords(records: List<ServiceRecordEntity>)

    @Update
    suspend fun updateServiceRecord(record: ServiceRecordEntity)

    @Delete
    suspend fun deleteServiceRecord(record: ServiceRecordEntity)

    @Query("DELETE FROM cached_service_records WHERE vehicle_id = :vehicleId")
    suspend fun clearServiceRecordsForVehicle(vehicleId: String)

    @Transaction
    suspend fun replaceServiceRecordsForVehicle(vehicleId: String, records: List<ServiceRecordEntity>) {
        clearServiceRecordsForVehicle(vehicleId)
        if (records.isNotEmpty()) {
            insertServiceRecords(records)
        }
    }

    // --- CLEAR ALL (LOGOUT) ---

    @Query("DELETE FROM cached_vehicles")
    suspend fun clearAllCachedVehicles()
}
