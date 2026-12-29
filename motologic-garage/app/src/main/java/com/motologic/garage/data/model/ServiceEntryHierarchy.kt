package com.motologic.garage.data.model

/**
 * Hierarki inheritance OOP nyata untuk entri riwayat servis di MotoLogic Garage.
 * Membungkus [ServiceRecord] untuk kebutuhan domain presentasi & polimorfisme
 * tanpa mengubah kontrak data Supabase yang sudah berjalan.
 */
abstract class BaseServiceEntry(
    val id: String,
    val vehicleId: String,
    val serviceDate: Long,
    val odometerKm: Int,
    val title: String,
    val cost: Long,
    val notes: String,
) {
    abstract val sourceBadgeLabel: String
    abstract val providerLabel: String
    abstract val isVerifiedWorkshopReceipt: Boolean

    open fun formatSummary(): String = "$title • $odometerKm km"

    open fun hasAdditionalDetails(): Boolean = notes.isNotBlank()
}

class ManualServiceEntry(
    id: String,
    vehicleId: String,
    serviceDate: Long,
    odometerKm: Int,
    title: String,
    cost: Long,
    notes: String,
    val providerName: String,
    val isWorkshopVisit: Boolean,
) : BaseServiceEntry(
    id = id,
    vehicleId = vehicleId,
    serviceDate = serviceDate,
    odometerKm = odometerKm,
    title = title,
    cost = cost,
    notes = notes,
) {
    override val sourceBadgeLabel: String
        get() = if (isWorkshopVisit) "Bengkel (Manual)" else "Catatan Manual"

    override val providerLabel: String
        get() = providerName.trim().ifBlank {
            if (isWorkshopVisit) "Bengkel Umum" else "Catat Mandiri"
        }

    override val isVerifiedWorkshopReceipt: Boolean = false

    override fun formatSummary(): String = "[Catatan Manual] $title • $providerLabel"
}

class WorkshopSyncedServiceEntry(
    id: String,
    vehicleId: String,
    serviceDate: Long,
    odometerKm: Int,
    title: String,
    cost: Long,
    notes: String,
    val workshopName: String,
    val externalTransactionId: String,
) : BaseServiceEntry(
    id = id,
    vehicleId = vehicleId,
    serviceDate = serviceDate,
    odometerKm = odometerKm,
    title = title,
    cost = cost,
    notes = notes,
) {
    override val sourceBadgeLabel: String = "Nota Bengkel"

    override val providerLabel: String
        get() = workshopName.trim().ifBlank { "Bengkel Mitra MotoLogic" }

    override val isVerifiedWorkshopReceipt: Boolean = true

    val receiptCode: String
        get() = externalTransactionId
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let { "#${it.take(8).uppercase()}" }
            ?: "#SYNC"

    override fun formatSummary(): String = "[Nota Bengkel $receiptCode] $title • $providerLabel"

    override fun hasAdditionalDetails(): Boolean =
        super.hasAdditionalDetails() || externalTransactionId.isNotBlank()
}

fun ServiceRecord.toServiceEntry(): BaseServiceEntry =
    if (source == ServiceRecordSource.WORKSHOP_SYNC) {
        WorkshopSyncedServiceEntry(
            id = id,
            vehicleId = vehicleId,
            serviceDate = dateMillis,
            odometerKm = odometerKm,
            title = serviceType,
            cost = cost,
            notes = notes,
            workshopName = providerName,
            externalTransactionId = externalTransactionId.orEmpty(),
        )
    } else {
        ManualServiceEntry(
            id = id,
            vehicleId = vehicleId,
            serviceDate = dateMillis,
            odometerKm = odometerKm,
            title = serviceType,
            cost = cost,
            notes = notes,
            providerName = providerName,
            isWorkshopVisit = isWorkshop,
        )
    }
