package com.motologic.garage.data.model

enum class VehicleBodyType(val displayLabel: String) {
    MATIC_COMPACT("Matic Compact"),
    MATIC_MAXI("Matic Maxi"),
    UNDERBONE("Bebek / Underbone"),
    SPORT("Sport"),
    TRAIL("Trail");

    companion object {
        fun fromDbValue(raw: String?): VehicleBodyType {
            val normalized = raw?.trim()?.uppercase()
            return entries.firstOrNull { it.name == normalized } ?: MATIC_COMPACT
        }
    }
}

enum class ComponentHealthStatus(val label: String) {
    AMAN("Aman"),
    SEGERA("Segera Servis"),
    KRITIS("Kritis"),
}

enum class QueueStatus(val label: String) {
    SEPI("Sepi"),
    SEDANG("Sedang"),
    RAMAI("Ramai"),
}

enum class ServiceRecordSource(val dbValue: String, val label: String) {
    MANUAL("MANUAL", "Manual"),
    WORKSHOP_SYNC("WORKSHOP_SYNC", "Nota Bengkel");

    companion object {
        fun fromDbValue(raw: String?): ServiceRecordSource {
            val normalized = raw?.trim()?.uppercase()
            return entries.firstOrNull { it.dbValue == normalized } ?: MANUAL
        }
    }
}

data class Vehicle(
    val id: String,
    val brand: String,
    val model: String,
    val plateNumber: String,
    val bodyType: VehicleBodyType,
    val odometerKm: Int,
) {
    val fullName: String
        get() = "$brand $model".trim()
}

data class VehicleComponent(
    val id: String,
    val vehicleId: String,
    val name: String,
    val category: String,
    val lastServiceKm: Int,
    val lastServiceDateMillis: Long,
    val intervalKm: Int,
    val intervalMonths: Int,
)

data class ComponentHealthReport(
    val component: VehicleComponent,
    val healthPercent: Int,
    val kmPercent: Int,
    val monthPercent: Int,
    val remainingKm: Int,
    val remainingDays: Int,
    val status: ComponentHealthStatus,
    val isOverdue: Boolean,
)

data class ServiceRecord(
    val id: String,
    val vehicleId: String,
    val dateMillis: Long,
    val odometerKm: Int,
    val serviceType: String,
    val providerName: String,
    val isWorkshop: Boolean,
    val cost: Long,
    val notes: String = "",
    val source: ServiceRecordSource = ServiceRecordSource.MANUAL,
    val externalTransactionId: String? = null,
    val complaint: String? = null,
    val mechanicNotes: String? = null,
    val mechanicName: String? = null,
)

data class WorkshopPartner(
    val id: String,
    val name: String,
    val address: String,
    val distanceKm: Double? = null,
    val activeQueueCount: Int = 0,
    val queueStatus: QueueStatus = QueueStatus.SEPI,
    val isLivePartner: Boolean = true,
)

data class WorkshopPartnersLoadResult(
    val workshops: List<WorkshopPartner>,
    val isFallback: Boolean = false,
)

data class WorkshopSyncResult(
    val newlySyncedCount: Int,
    val matchedTransactionCount: Int,
    val backfilledCount: Int = 0,
    val resetComponentNames: List<String> = emptyList(),
)

data class ServicePackage(
    val id: String,
    val name: String,
    val description: String,
    val estimatedCost: Long,
    val estimatedMinutes: Int,
)

data class BookingEstimate(
    val selectedCount: Int,
    val totalEstimatedCost: Long,
    val totalEstimatedMinutes: Int,
    val summaryText: String,
)

data class ActiveBooking(
    val id: String,
    val vehicleId: String,
    val workshopName: String,
    val serviceSummary: String,
    val estimatedCost: Long,
    val status: String = "queued",
    val transactionId: String? = null,
    val scheduledDate: String? = null,
    val scheduledTime: String? = null,
) {
    val displayScheduledSlot: String?
        get() {
            val datePart = com.motologic.garage.domain.BookingRecommendationEngine
                .formatIndonesianDate(scheduledDate)
            val rawTime = scheduledTime?.trim()?.takeIf { it.isNotBlank() && it != "-" }
            val timePart = rawTime?.let { t ->
                if (t.endsWith("WIB", ignoreCase = true)) t else "$t WIB"
            }
            val parts = listOfNotNull(datePart, timePart)
            return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
        }
}

data class WorkshopServiceRecommendation(
    val vehicleId: String,
    val workOrderId: String,
    val workshopId: String? = null,
    val workshopName: String? = null,
    val mechanicName: String? = null,
    val nextServiceNote: String? = null,
    val nextServiceKm: Int? = null,
    val nextServiceDate: String? = null,
    val nextServiceEstimatedPrice: Long? = null,
    val recordedOdometerKm: Int? = null,
    val updatedAt: String? = null,
) {
    val hasContent: Boolean
        get() = !nextServiceNote.isNullOrBlank() ||
            (nextServiceKm != null && nextServiceKm > 0) ||
            !nextServiceDate.isNullOrBlank() ||
            (nextServiceEstimatedPrice != null && nextServiceEstimatedPrice > 0L)
}

enum class RecommendationBadgeType(val label: String) {
    MECHANIC("Saran Mekanik"),
    RECOMMENDED("Disarankan"),
    OPTIONAL("Opsional"),
}

data class BookingServiceRecommendation(
    val id: String,
    val packageId: String? = null,
    val title: String,
    val reason: String,
    val badgeType: RecommendationBadgeType,
    val isPreselected: Boolean,
    val estimatedCost: Long = 0L,
    val estimatedMinutes: Int = 0,
) {
    val badgeLabel: String
        get() = badgeType.label
}

enum class SparePartPriority(val label: String) {
    PRIORITY("Prioritas"),
    ROUTINE("Rutin"),
}

data class SparePartRecommendation(
    val id: String,
    val partName: String,
    val category: String,
    val specHint: String,
    val priority: SparePartPriority,
    val reason: String,
    val healthPercent: Int? = null,
) {
    val priorityLabel: String
        get() = priority.label
}

enum class CatalogStockStatus(val label: String) {
    AVAILABLE("Tersedia"),
    LOW("Stok Tipis"),
    OUT_OF_STOCK("Habis");

    companion object {
        fun fromDbValue(raw: String?, stockQty: Int = 0): CatalogStockStatus {
            return when (raw?.trim()?.uppercase()) {
                "AVAILABLE" -> AVAILABLE
                "LOW" -> LOW
                "OUT_OF_STOCK" -> OUT_OF_STOCK
                else -> when {
                    stockQty <= 0 -> OUT_OF_STOCK
                    stockQty <= 3 -> LOW
                    else -> AVAILABLE
                }
            }
        }
    }
}

data class WorkshopCatalogItem(
    val id: String,
    val workshopId: String,
    val name: String,
    val category: String,
    val sellingPrice: Long,
    val stockQty: Int,
    val stockStatus: CatalogStockStatus,
    val compatibleVehicleTypes: List<String> = listOf("Universal"),
    val compatibleModels: String? = null,
    val description: String? = null,
) {
    val normalizedCompatibleTypes: List<String>
        get() {
            val cleaned = compatibleVehicleTypes
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            return cleaned.ifEmpty { listOf("Universal") }
        }

    val displayCompatibleTypes: String
        get() = normalizedCompatibleTypes.joinToString(" • ")

    val displayCompatibleModels: String?
        get() = compatibleModels?.trim()?.takeIf { it.isNotBlank() && it != "-" }

    val displayDescription: String?
        get() = description?.trim()?.takeIf { it.isNotBlank() && it != "-" }

    val isOrderable: Boolean
        get() = stockStatus != CatalogStockStatus.OUT_OF_STOCK
}

val BOOKING_TIME_SLOTS: List<String> = listOf(
    "08:00",
    "09:00",
    "10:00",
    "11:00",
    "13:00",
    "14:00",
    "15:00",
    "16:00",
)

data class CatalogCartItem(
    val item: WorkshopCatalogItem,
    val quantity: Int = 1,
) {
    val safeQuantity: Int
        get() = quantity.coerceAtLeast(1)

    val subtotal: Long
        get() = item.sellingPrice.coerceAtLeast(0L) * safeQuantity
}

data class WorkshopServicedComponentUpdate(
    val workOrderId: String,
    val vehicleId: String? = null,
    val transactionId: String? = null,
    val nopol: String = "",
    val workshopName: String? = null,
    val mechanicName: String? = null,
    val odometerKm: Int? = null,
    val servicedComponents: List<String> = emptyList(),
    val bookingItems: List<BookingCartItemDto> = emptyList(),
    val updatedAt: String? = null,
)
