package com.motologic.garage.domain

import com.motologic.garage.data.model.BookingEstimate
import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.QueueStatus
import com.motologic.garage.data.model.ServicePackage
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import kotlin.math.roundToInt

data class DefaultComponentSpec(
    val name: String,
    val category: String,
    val intervalKm: Int,
    val intervalMonths: Int,
)

/**
 * Kalkulator murni kesehatan komponen motor (0–100%) & estimasi biaya booking.
 * - AMAN   : > 30%
 * - SEGERA : 15% – 30%
 * - KRITIS : < 15%
 */
object ComponentHealthCalculator {

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val DAYS_PER_MONTH = 30

    val defaultComponents: List<DefaultComponentSpec> = listOf(
        DefaultComponentSpec("Oli Mesin", "pelumas", intervalKm = 2_000, intervalMonths = 2),
        DefaultComponentSpec("Kampas Rem", "pengereman", intervalKm = 10_000, intervalMonths = 6),
        DefaultComponentSpec("CVT / Rantai", "transmisi", intervalKm = 8_000, intervalMonths = 6),
        DefaultComponentSpec("Filter Udara", "udara", intervalKm = 12_000, intervalMonths = 12),
        DefaultComponentSpec("Aki", "kelistrikan", intervalKm = 20_000, intervalMonths = 12),
        DefaultComponentSpec("Busi", "pengapian", intervalKm = 8_000, intervalMonths = 6),
    )

    /**
     * Menghasilkan 6 komponen default yang disesuaikan dengan [bodyType] motor:
     * - Matic (MATIC_COMPACT / MATIC_MAXI) -> "Servis CVT"
     * - Manual/Kopling (UNDERBONE / SPORT / TRAIL) -> "Rantai & Gir"
     */
    fun defaultComponentsFor(bodyType: VehicleBodyType): List<DefaultComponentSpec> {
        val isMatic = bodyType == VehicleBodyType.MATIC_COMPACT || bodyType == VehicleBodyType.MATIC_MAXI
        val transmissionName = if (isMatic) "Servis CVT" else "Rantai & Gir"
        val transmissionIntervalKm = if (bodyType == VehicleBodyType.TRAIL) 4_000 else 8_000
        val oilIntervalKm = if (bodyType == VehicleBodyType.TRAIL) 1_500 else 2_000

        return listOf(
            DefaultComponentSpec("Oli Mesin", "pelumas", intervalKm = oilIntervalKm, intervalMonths = 2),
            DefaultComponentSpec("Kampas Rem", "pengereman", intervalKm = 10_000, intervalMonths = 6),
            DefaultComponentSpec(transmissionName, "transmisi", intervalKm = transmissionIntervalKm, intervalMonths = 6),
            DefaultComponentSpec("Filter Udara", "udara", intervalKm = 12_000, intervalMonths = 12),
            DefaultComponentSpec("Aki", "kelistrikan", intervalKm = 20_000, intervalMonths = 12),
            DefaultComponentSpec("Busi", "pengapian", intervalKm = 8_000, intervalMonths = 6),
        )
    }

    val defaultServicePackages: List<ServicePackage> = listOf(
        ServicePackage(
            id = "pkg_oli",
            name = "Ganti Oli Mesin",
            description = "Penggantian oli mesin + pemeriksaan kebocoran",
            estimatedCost = 65_000L,
            estimatedMinutes = 20,
        ),
        ServicePackage(
            id = "pkg_rem",
            name = "Ganti Kampas Rem",
            description = "Penggantian kampas rem depan/belakang & cek cakram",
            estimatedCost = 85_000L,
            estimatedMinutes = 30,
        ),
        ServicePackage(
            id = "pkg_cvt",
            name = "Servis CVT / Rantai",
            description = "Pembersihan ruang CVT, cek roller/V-belt atau setel rantai",
            estimatedCost = 95_000L,
            estimatedMinutes = 45,
        ),
        ServicePackage(
            id = "pkg_filter",
            name = "Ganti Filter Udara",
            description = "Pembersihan box filter & penggantian elemen filter udara",
            estimatedCost = 55_000L,
            estimatedMinutes = 15,
        ),
        ServicePackage(
            id = "pkg_aki",
            name = "Cek & Ganti Aki",
            description = "Uji tegangan pengisian & penggantian aki kering",
            estimatedCost = 210_000L,
            estimatedMinutes = 25,
        ),
        ServicePackage(
            id = "pkg_busi",
            name = "Ganti Busi & Tune Up",
            description = "Penggantian busi standar & penyetelan ringan mesin",
            estimatedCost = 75_000L,
            estimatedMinutes = 30,
        ),
    )

    fun evaluate(
        component: VehicleComponent,
        currentOdometerKm: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): ComponentHealthReport {
        val distanceUsed = currentOdometerKm - component.lastServiceKm
        val remainingKm = component.intervalKm - distanceUsed
        val rawKmPercent = if (component.intervalKm > 0) {
            (remainingKm.toFloat() / component.intervalKm.toFloat()) * 100f
        } else {
            0f
        }

        val intervalDays = (component.intervalMonths * DAYS_PER_MONTH).coerceAtLeast(1)
        val daysUsed = ((nowMillis - component.lastServiceDateMillis) / MILLIS_PER_DAY)
            .coerceAtLeast(0L)
            .toInt()
        val remainingDays = intervalDays - daysUsed
        val rawMonthPercent = (remainingDays.toFloat() / intervalDays.toFloat()) * 100f

        val worstRawPercent = minOf(rawKmPercent, rawMonthPercent)
        val clampedPercent = worstRawPercent.roundToInt().coerceIn(0, 100)
        val isOverdue = remainingKm <= 0 || remainingDays <= 0 || worstRawPercent <= 0f

        val status = when {
            clampedPercent > 30 -> ComponentHealthStatus.AMAN
            clampedPercent >= 15 -> ComponentHealthStatus.SEGERA
            else -> ComponentHealthStatus.KRITIS
        }

        return ComponentHealthReport(
            component = component,
            healthPercent = clampedPercent,
            kmPercent = rawKmPercent.roundToInt().coerceIn(0, 100),
            monthPercent = rawMonthPercent.roundToInt().coerceIn(0, 100),
            remainingKm = remainingKm,
            remainingDays = remainingDays,
            status = status,
            isOverdue = isOverdue,
        )
    }

    fun calculateBookingEstimate(
        selectedPackageIds: Set<String>,
        customNotes: String = "",
        catalog: List<ServicePackage> = defaultServicePackages,
    ): BookingEstimate {
        val selected = catalog.filter { it.id in selectedPackageIds }
        val totalCost = selected.sumOf { it.estimatedCost }
        val totalMinutes = selected.sumOf { it.estimatedMinutes }

        val parts = buildList {
            if (selected.isNotEmpty()) {
                add(selected.joinToString(", ") { it.name })
            }
            val cleaned = customNotes.trim()
            if (cleaned.isNotBlank()) {
                add(cleaned)
            }
        }

        return BookingEstimate(
            selectedCount = selected.size,
            totalEstimatedCost = totalCost,
            totalEstimatedMinutes = totalMinutes,
            summaryText = parts.joinToString(" • "),
        )
    }

    fun resolveQueueStatus(activeQueueCount: Int): QueueStatus = when {
        activeQueueCount <= 2 -> QueueStatus.SEPI
        activeQueueCount <= 5 -> QueueStatus.SEDANG
        else -> QueueStatus.RAMAI
    }
}
