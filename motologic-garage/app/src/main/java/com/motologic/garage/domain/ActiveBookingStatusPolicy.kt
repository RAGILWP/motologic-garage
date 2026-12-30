package com.motologic.garage.domain

/**
 * Aturan tunggal penentuan apakah sebuah booking/work order masih aktif
 * dan layak ditampilkan di banner "Booking Servis Aktif".
 *
 * - Aktif (case-insensitive): `pending`, `queued`, `confirmed`, `in_progress`
 * - Selesai / Batal (case-insensitive): `done`, `completed`, `finished`, `cancelled`, `canceled`, `rejected`
 * - Jika `transactionId` sudah terisi (sudah dibayar di Kasir), selalu dianggap selesai.
 */
object ActiveBookingStatusPolicy {

    private val ACTIVE_STATUSES = setOf(
        "pending",
        "queued",
        "confirmed",
        "in_progress",
    )

    private val TERMINAL_STATUSES = setOf(
        "done",
        "completed",
        "finished",
        "cancelled",
        "canceled",
        "rejected",
    )

    fun isActive(
        status: String?,
        transactionId: String? = null,
    ): Boolean {
        if (!transactionId.isNullOrBlank()) return false
        val normalized = status?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank() || normalized in TERMINAL_STATUSES) return false
        return normalized in ACTIVE_STATUSES
    }
}
