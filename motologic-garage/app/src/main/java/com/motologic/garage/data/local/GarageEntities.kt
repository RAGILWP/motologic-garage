package com.motologic.garage.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent

@Entity(
    tableName = "cached_vehicles",
    indices = [Index(value = ["user_id"])],
)
data class VehicleEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    val brand: String,
    val model: String,
    @ColumnInfo(name = "plate_number")
    val plateNumber: String,
    @ColumnInfo(name = "body_type")
    val bodyType: String,
    @ColumnInfo(name = "odometer_km")
    val odometerKm: Int,
    @ColumnInfo(name = "updated_at_millis")
    val updatedAtMillis: Long = 0L,
)

@Entity(
    tableName = "cached_components",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicle_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["vehicle_id"])],
)
data class ComponentEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "vehicle_id")
    val vehicleId: String,
    val name: String,
    val category: String,
    @ColumnInfo(name = "last_service_km")
    val lastServiceKm: Int,
    @ColumnInfo(name = "last_service_date_millis")
    val lastServiceDateMillis: Long,
    @ColumnInfo(name = "interval_km")
    val intervalKm: Int,
    @ColumnInfo(name = "interval_months")
    val intervalMonths: Int,
)

@Entity(
    tableName = "cached_service_records",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicle_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["vehicle_id", "date_millis"])],
)
data class ServiceRecordEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "vehicle_id")
    val vehicleId: String,
    @ColumnInfo(name = "date_millis")
    val dateMillis: Long,
    @ColumnInfo(name = "odometer_km")
    val odometerKm: Int,
    @ColumnInfo(name = "service_type")
    val serviceType: String,
    @ColumnInfo(name = "provider_name")
    val providerName: String,
    @ColumnInfo(name = "is_workshop")
    val isWorkshop: Boolean,
    val cost: Long,
    val notes: String,
    val source: String,
    @ColumnInfo(name = "external_transaction_id")
    val externalTransactionId: String?,
    val complaint: String? = null,
    @ColumnInfo(name = "mechanic_notes")
    val mechanicNotes: String? = null,
    @ColumnInfo(name = "mechanic_name")
    val mechanicName: String? = null,
)

// --- Mapper Ekstensi Entity <-> Domain Model ---

fun Vehicle.toEntity(
    userId: String,
    updatedAtMillis: Long = System.currentTimeMillis(),
): VehicleEntity = VehicleEntity(
    id = id,
    userId = userId,
    brand = brand,
    model = model,
    plateNumber = plateNumber,
    bodyType = bodyType.name,
    odometerKm = odometerKm.coerceAtLeast(0),
    updatedAtMillis = updatedAtMillis,
)

fun VehicleEntity.toDomain(): Vehicle = Vehicle(
    id = id,
    brand = brand,
    model = model,
    plateNumber = plateNumber,
    bodyType = VehicleBodyType.fromDbValue(bodyType),
    odometerKm = odometerKm.coerceAtLeast(0),
)

fun VehicleComponent.toEntity(): ComponentEntity = ComponentEntity(
    id = id,
    vehicleId = vehicleId,
    name = name,
    category = category,
    lastServiceKm = lastServiceKm.coerceAtLeast(0),
    lastServiceDateMillis = lastServiceDateMillis,
    intervalKm = intervalKm.coerceAtLeast(1),
    intervalMonths = intervalMonths.coerceAtLeast(1),
)

fun ComponentEntity.toDomain(): VehicleComponent = VehicleComponent(
    id = id,
    vehicleId = vehicleId,
    name = name,
    category = category,
    lastServiceKm = lastServiceKm.coerceAtLeast(0),
    lastServiceDateMillis = lastServiceDateMillis,
    intervalKm = intervalKm.coerceAtLeast(1),
    intervalMonths = intervalMonths.coerceAtLeast(1),
)

fun ServiceRecord.toEntity(): ServiceRecordEntity = ServiceRecordEntity(
    id = id,
    vehicleId = vehicleId,
    dateMillis = dateMillis,
    odometerKm = odometerKm.coerceAtLeast(0),
    serviceType = serviceType,
    providerName = providerName,
    isWorkshop = isWorkshop,
    cost = cost.coerceAtLeast(0L),
    notes = notes,
    source = source.dbValue,
    externalTransactionId = externalTransactionId,
    complaint = complaint,
    mechanicNotes = mechanicNotes,
    mechanicName = mechanicName,
)

fun ServiceRecordEntity.toDomain(): ServiceRecord = ServiceRecord(
    id = id,
    vehicleId = vehicleId,
    dateMillis = dateMillis,
    odometerKm = odometerKm.coerceAtLeast(0),
    serviceType = serviceType,
    providerName = providerName,
    isWorkshop = isWorkshop,
    cost = cost.coerceAtLeast(0L),
    notes = notes,
    source = ServiceRecordSource.fromDbValue(source),
    externalTransactionId = externalTransactionId,
    complaint = complaint,
    mechanicNotes = mechanicNotes,
    mechanicName = mechanicName,
)
