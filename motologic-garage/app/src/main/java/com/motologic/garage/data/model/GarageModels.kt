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
)
