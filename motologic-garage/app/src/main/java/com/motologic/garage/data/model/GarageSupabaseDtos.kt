package com.motologic.garage.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GarageVehicleDto(
    @SerialName("id")
    val id: String,
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("brand")
    val brand: String = "",
    @SerialName("model")
    val model: String = "",
    @SerialName("plate_number")
    val plateNumber: String = "",
    @SerialName("body_type")
    val bodyType: String = VehicleBodyType.MATIC_COMPACT.name,
    @SerialName("odometer_km")
    val odometerKm: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
)

@Serializable
data class GarageVehicleInsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("brand")
    val brand: String,
    @SerialName("model")
    val model: String,
    @SerialName("plate_number")
    val plateNumber: String,
    @SerialName("body_type")
    val bodyType: String,
    @SerialName("odometer_km")
    val odometerKm: Int,
)

@Serializable
data class GarageVehicleOdometerUpdateDto(
    @SerialName("odometer_km")
    val odometerKm: Int,
)

@Serializable
data class GarageComponentDto(
    @SerialName("id")
    val id: String,
    @SerialName("vehicle_id")
    val vehicleId: String,
    @SerialName("name")
    val name: String,
    @SerialName("category")
    val category: String = "umum",
    @SerialName("last_service_km")
    val lastServiceKm: Int = 0,
    @SerialName("interval_km")
    val intervalKm: Int = 2_000,
    @SerialName("interval_months")
    val intervalMonths: Int = 2,
    @SerialName("last_service_date")
    val lastServiceDate: String? = null,
)

@Serializable
data class GarageComponentInsertDto(
    @SerialName("vehicle_id")
    val vehicleId: String,
    @SerialName("name")
    val name: String,
    @SerialName("category")
    val category: String,
    @SerialName("last_service_km")
    val lastServiceKm: Int,
    @SerialName("interval_km")
    val intervalKm: Int,
    @SerialName("interval_months")
    val intervalMonths: Int,
    @SerialName("last_service_date")
    val lastServiceDate: String,
)

@Serializable
data class GarageComponentResetUpdateDto(
    @SerialName("last_service_km")
    val lastServiceKm: Int,
    @SerialName("last_service_date")
    val lastServiceDate: String,
)

@Serializable
data class GarageServiceRecordDto(
    @SerialName("id")
    val id: String,
    @SerialName("vehicle_id")
    val vehicleId: String,
    @SerialName("service_date")
    val serviceDate: String? = null,
    @SerialName("odometer_km")
    val odometerKm: Int = 0,
    @SerialName("title")
    val title: String = "",
    @SerialName("workshop_name")
    val workshopName: String = "Catat Mandiri",
    @SerialName("cost")
    val cost: Long = 0L,
    @SerialName("notes")
    val notes: String = "",
    @SerialName("source")
    val source: String = ServiceRecordSource.MANUAL.dbValue,
    @SerialName("external_transaction_id")
    val externalTransactionId: String? = null,
    @SerialName("complaint")
    val complaint: String? = null,
    @SerialName("mechanic_notes")
    val mechanicNotes: String? = null,
    @SerialName("mechanic_name")
    val mechanicName: String? = null,
)

@Serializable
data class GarageServiceRecordInsertDto(
    @SerialName("vehicle_id")
    val vehicleId: String,
    @SerialName("service_date")
    val serviceDate: String,
    @SerialName("odometer_km")
    val odometerKm: Int,
    @SerialName("title")
    val title: String,
    @SerialName("workshop_name")
    val workshopName: String,
    @SerialName("cost")
    val cost: Long,
    @SerialName("notes")
    val notes: String,
    @SerialName("source")
    val source: String,
    @SerialName("external_transaction_id")
    val externalTransactionId: String? = null,
    @SerialName("complaint")
    val complaint: String? = null,
    @SerialName("mechanic_notes")
    val mechanicNotes: String? = null,
    @SerialName("mechanic_name")
    val mechanicName: String? = null,
)

@Serializable
data class GarageServiceRecordLegacyInsertDto(
    @SerialName("vehicle_id")
    val vehicleId: String,
    @SerialName("service_date")
    val serviceDate: String,
    @SerialName("odometer_km")
    val odometerKm: Int,
    @SerialName("title")
    val title: String,
    @SerialName("workshop_name")
    val workshopName: String,
    @SerialName("cost")
    val cost: Long,
    @SerialName("notes")
    val notes: String,
    @SerialName("source")
    val source: String,
    @SerialName("external_transaction_id")
    val externalTransactionId: String? = null,
)

@Serializable
data class GarageServiceRecordBackfillDto(
    @SerialName("complaint")
    val complaint: String? = null,
    @SerialName("mechanic_notes")
    val mechanicNotes: String? = null,
    @SerialName("mechanic_name")
    val mechanicName: String? = null,
)

@Serializable
data class RiderWorkOrderDetailDto(
    @SerialName("transaction_id")
    val transactionId: String,
    @SerialName("complaint")
    val complaint: String? = null,
    @SerialName("mechanic_notes")
    val mechanicNotes: String? = null,
    @SerialName("mechanic_name")
    val mechanicName: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

@Serializable
data class RiderNextServiceRecommendationRpcDto(
    @SerialName("work_order_id")
    val workOrderId: String = "",
    @SerialName("vehicle_id")
    val vehicleId: String? = null,
    @SerialName("workshop_id")
    val workshopId: String? = null,
    @SerialName("nopol")
    val nopol: String? = null,
    @SerialName("workshop_name")
    val workshopName: String? = null,
    @SerialName("mechanic_name")
    val mechanicName: String? = null,
    @SerialName("odometer_km")
    val recordedOdometerKm: Int? = null,
    @SerialName("next_service_note")
    val nextServiceNote: String? = null,
    @SerialName("next_service_km")
    val nextServiceKm: Int? = null,
    @SerialName("next_service_date")
    val nextServiceDate: String? = null,
    @SerialName("next_service_estimated_price")
    val nextServiceEstimatedPrice: Long? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

@Serializable
data class WorkshopPublicCatalogRpcDto(
    @SerialName("id")
    val id: String,
    @SerialName("workshop_id")
    val workshopId: String = "",
    @SerialName("name")
    val name: String = "Item Bengkel",
    @SerialName("category")
    val category: String = "Sparepart",
    @SerialName("selling_price")
    val sellingPrice: Long = 0L,
    @SerialName("stock_qty")
    val stockQty: Int = 0,
    @SerialName("stock_status")
    val stockStatus: String = "AVAILABLE",
    @SerialName("compatible_vehicle_types")
    val compatibleVehicleTypes: List<String>? = null,
    @SerialName("compatible_models")
    val compatibleModels: String? = null,
    @SerialName("description")
    val description: String? = null,
)

@Serializable
data class PublicWorkshopRpcDto(
    @SerialName("id")
    val id: String,
    @SerialName("name")
    val name: String? = null,
    @SerialName("address")
    val address: String? = null,
    @SerialName("active_queue_count")
    val activeQueueCount: Long = 0L,
)

@Serializable
data class WorkshopTableDto(
    @SerialName("id")
    val id: String,
    @SerialName("name")
    val name: String? = null,
    @SerialName("address")
    val address: String? = null,
)

@Serializable
data class WorkshopNameRefDto(
    @SerialName("name")
    val name: String? = null,
)

@Serializable
data class WorkshopTransactionItemDto(
    @SerialName("snapshot_name")
    val snapshotName: String = "Item",
    @SerialName("snapshot_price")
    val snapshotPrice: Double = 0.0,
    @SerialName("quantity")
    val quantity: Int = 1,
)

@Serializable
data class WorkshopTransactionSyncDto(
    @SerialName("id")
    val id: String,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("nopol")
    val nopol: String? = null,
    @SerialName("total_amount")
    val totalAmount: Double = 0.0,
    @SerialName("status")
    val status: String? = null,
    @SerialName("workshop_id")
    val workshopId: String? = null,
    @SerialName("workshops")
    val workshop: WorkshopNameRefDto? = null,
    @SerialName("transaction_items")
    val items: List<WorkshopTransactionItemDto> = emptyList(),
) {
    val resolvedWorkshopName: String
        get() = workshop?.name?.trim()?.takeIf { it.isNotBlank() } ?: "Bengkel Mitra MotoLogic"

    val resolvedTitle: String
        get() {
            if (items.isEmpty()) return "Servis Bengkel MotoLogic"
            val summary = items
                .take(3)
                .joinToString(", ") { item ->
                    if (item.quantity > 1) "${item.snapshotName} x${item.quantity}" else item.snapshotName
                }
            val extra = items.size - 3
            return if (extra > 0) "$summary (+$extra item)" else summary
        }

    val resolvedNotes: String
        get() = items.joinToString("; ") { item ->
            "${item.snapshotName} (${item.quantity}x)"
        }
}

@Serializable
data class BookingCartItemDto(
    @SerialName("id")
    val id: String? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("qty")
    val qty: Int? = null,
    @SerialName("price")
    val price: Long? = null,
    @SerialName("checked")
    val checked: Boolean? = null,
    @SerialName("is_service")
    val isService: Boolean? = null,
) {
    val safeName: String
        get() = name?.trim().orEmpty()

    val safeQty: Int
        get() = (qty ?: 1).coerceAtLeast(1)

    val safePrice: Long
        get() = (price ?: 0L).coerceAtLeast(0L)

    val isChecked: Boolean
        get() = checked != false

    val isServiceItem: Boolean
        get() = isService == true
}

@Serializable
data class RiderServicedComponentUpdateRpcDto(
    @SerialName("work_order_id")
    val workOrderId: String? = null,
    @SerialName("vehicle_id")
    val vehicleId: String? = null,
    @SerialName("transaction_id")
    val transactionId: String? = null,
    @SerialName("nopol")
    val nopol: String? = null,
    @SerialName("workshop_name")
    val workshopName: String? = null,
    @SerialName("mechanic_name")
    val mechanicName: String? = null,
    @SerialName("odometer_km")
    val odometerKm: Int? = null,
    @SerialName("serviced_components")
    val servicedComponents: List<String>? = null,
    @SerialName("booking_items")
    val bookingItems: List<BookingCartItemDto>? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

@Serializable
data class WorkOrderBookingInsertDto(
    @SerialName("workshop_id")
    val workshopId: String,
    @SerialName("nopol")
    val nopol: String,
    @SerialName("customer_name")
    val customerName: String?,
    @SerialName("whatsapp")
    val whatsapp: String?,
    @SerialName("complaint")
    val complaint: String,
    @SerialName("status")
    val status: String = "queued",
    @SerialName("created_by")
    val createdBy: String,
    @SerialName("vehicle_brand")
    val vehicleBrand: String? = null,
    @SerialName("vehicle_model")
    val vehicleModel: String? = null,
    @SerialName("vehicle_type")
    val vehicleType: String? = null,
    @SerialName("odometer_km")
    val odometerKm: Int? = null,
    @SerialName("scheduled_date")
    val scheduledDate: String? = null,
    @SerialName("scheduled_time")
    val scheduledTime: String? = null,
    @SerialName("booking_items")
    val bookingItems: List<BookingCartItemDto>? = null,
    @SerialName("estimated_total")
    val estimatedTotal: Long? = null,
)

@Serializable
data class WorkOrderBookingVehicleSnapshotInsertDto(
    @SerialName("workshop_id")
    val workshopId: String,
    @SerialName("nopol")
    val nopol: String,
    @SerialName("customer_name")
    val customerName: String?,
    @SerialName("whatsapp")
    val whatsapp: String?,
    @SerialName("complaint")
    val complaint: String,
    @SerialName("status")
    val status: String = "queued",
    @SerialName("created_by")
    val createdBy: String,
    @SerialName("vehicle_brand")
    val vehicleBrand: String? = null,
    @SerialName("vehicle_model")
    val vehicleModel: String? = null,
    @SerialName("vehicle_type")
    val vehicleType: String? = null,
    @SerialName("odometer_km")
    val odometerKm: Int? = null,
)

@Serializable
data class WorkOrderBookingLegacyInsertDto(
    @SerialName("workshop_id")
    val workshopId: String,
    @SerialName("nopol")
    val nopol: String,
    @SerialName("customer_name")
    val customerName: String?,
    @SerialName("whatsapp")
    val whatsapp: String?,
    @SerialName("complaint")
    val complaint: String,
    @SerialName("status")
    val status: String = "queued",
    @SerialName("created_by")
    val createdBy: String,
)

@Serializable
data class WorkOrderBookingDto(
    @SerialName("id")
    val id: String,
    @SerialName("workshop_id")
    val workshopId: String = "",
    @SerialName("nopol")
    val nopol: String = "",
    @SerialName("complaint")
    val complaint: String = "",
    @SerialName("status")
    val status: String = "queued",
    @SerialName("transaction_id")
    val transactionId: String? = null,
    @SerialName("scheduled_date")
    val scheduledDate: String? = null,
    @SerialName("scheduled_time")
    val scheduledTime: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("workshops")
    val workshop: WorkshopNameRefDto? = null,
)

@Serializable
data class WorkOrderCancelUpdateDto(
    @SerialName("status")
    val status: String = "cancelled",
)
