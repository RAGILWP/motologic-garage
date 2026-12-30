package com.motologic.garage.domain

import com.motologic.garage.data.model.BookingServiceRecommendation
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.RecommendationBadgeType
import com.motologic.garage.data.model.ServicePackage
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val recIdLocale: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val recKmFormatter: NumberFormat = NumberFormat.getIntegerInstance(recIdLocale)
private val recDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", recIdLocale)

private const val MECHANIC_KM_APPROACHING_THRESHOLD = 500
private const val MECHANIC_DAYS_APPROACHING_THRESHOLD = 7L

/**
 * Fungsi murni pembangun daftar rekomendasi layanan untuk Smart Booking
 * berdasarkan tipe bodi motor, kondisi kesehatan komponen (KM & bulan),
 * serta rekomendasi servis lanjutan dari mekanik bengkel.
 */
fun buildBookingRecommendations(
    vehicle: Vehicle,
    components: List<VehicleComponent>,
    workshopRecommendation: WorkshopServiceRecommendation?,
    nowMillis: Long = System.currentTimeMillis(),
    today: LocalDate = LocalDate.now(),
): List<BookingServiceRecommendation> =
    BookingRecommendationEngine.buildBookingRecommendations(
        vehicle = vehicle,
        components = components,
        workshopRecommendation = workshopRecommendation,
        nowMillis = nowMillis,
        today = today,
    )

object BookingRecommendationEngine {

    fun isMaticVehicle(vehicle: Vehicle): Boolean {
        val bodyType = detectMotorcycleBodyType(vehicle.brand, vehicle.model)
        return bodyType == MotorcycleBodyType.SKUTIK || bodyType == MotorcycleBodyType.MAXI
    }

    /**
     * Menyesuaikan katalog paket servis standar agar istilah transmisi sesuai tipe bodi motor:
     * - Skutik / Maxi -> "Servis CVT & Oli Gardan"
     * - Trail / Sport / Bebek -> "Cek Rantai & Gir" (tidak pernah menyebut CVT)
     */
    fun servicePackagesForVehicle(vehicle: Vehicle?): List<ServicePackage> {
        val isMatic = vehicle?.let(::isMaticVehicle) ?: true
        return ComponentHealthCalculator.defaultServicePackages.map { pkg ->
            if (pkg.id == "pkg_cvt") {
                if (isMatic) {
                    pkg.copy(
                        name = "Servis CVT & Oli Gardan",
                        description = "Pembersihan ruang CVT, cek roller/V-belt & ganti oli gardan",
                    )
                } else {
                    pkg.copy(
                        name = "Cek Rantai & Gir",
                        description = "Setel ketegangan, pelumasan rantai, dan cek keausan gir",
                    )
                }
            } else {
                pkg
            }
        }
    }

    fun buildBookingRecommendations(
        vehicle: Vehicle,
        components: List<VehicleComponent>,
        workshopRecommendation: WorkshopServiceRecommendation?,
        nowMillis: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
    ): List<BookingServiceRecommendation> {
        val isMatic = isMaticVehicle(vehicle)
        val packagesById = servicePackagesForVehicle(vehicle).associateBy { it.id }
        val results = mutableListOf<BookingServiceRecommendation>()
        val coveredPackageIds = mutableSetOf<String>()

        // 1. Prioritas teratas: Rekomendasi Mekanik yang sudah mendekati/melewati target KM atau tanggal
        if (workshopRecommendation != null && workshopRecommendation.hasContent) {
            val isApproachingOrDue = isMechanicRecommendationDueOrApproaching(
                recommendation = workshopRecommendation,
                currentOdometerKm = vehicle.odometerKm,
                today = today,
            )
            if (isApproachingOrDue) {
                val matchedPkgId = inferPackageIdFromText(workshopRecommendation.nextServiceNote)
                val matchedPkg = matchedPkgId?.let { packagesById[it] }
                val rawTitle = workshopRecommendation.nextServiceNote?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Servis Lanjutan Sesuai Saran Mekanik"
                val safeTitle = sanitizeTitleForBodyType(rawTitle, isMatic)
                val sourceWorkshop = workshopRecommendation.workshopName?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Bengkel Mitra"
                val reasonParts = buildList {
                    add("Dari $sourceWorkshop: $safeTitle")
                    workshopRecommendation.nextServiceKm?.takeIf { it > 0 }?.let { targetKm ->
                        add("target ${formatKmValue(targetKm)}")
                    }
                    formatIndonesianDate(workshopRecommendation.nextServiceDate)?.let { targetDate ->
                        add("jadwal $targetDate")
                    }
                }

                results.add(
                    BookingServiceRecommendation(
                        id = "rec_mechanic_${workshopRecommendation.workOrderId.ifBlank { vehicle.id }}",
                        packageId = matchedPkgId,
                        title = safeTitle,
                        reason = reasonParts.joinToString(" • "),
                        badgeType = RecommendationBadgeType.MECHANIC,
                        isPreselected = true,
                        estimatedCost = 0L,
                        estimatedMinutes = matchedPkg?.estimatedMinutes ?: 30,
                    )
                )
                if (matchedPkgId != null) {
                    coveredPackageIds.add(matchedPkgId)
                }
            }
        }

        // 2. Evaluasi komponen motor aktif menggunakan ComponentHealthCalculator
        val evaluated = components
            .map { comp ->
                ComponentHealthCalculator.evaluate(
                    component = comp,
                    currentOdometerKm = vehicle.odometerKm,
                    nowMillis = nowMillis,
                )
            }
            .sortedBy { it.healthPercent }

        for (report in evaluated) {
            val needsAttention = report.status == ComponentHealthStatus.KRITIS ||
                report.status == ComponentHealthStatus.SEGERA ||
                report.isOverdue ||
                (vehicle.odometerKm - report.component.lastServiceKm) >= report.component.intervalKm

            if (!needsAttention) continue

            val mapped = mapComponentToService(
                component = report.component,
                isMatic = isMatic,
                packagesById = packagesById,
            )

            // Hindari duplikasi bila sudah tercakup oleh rekomendasi mekanik di urutan teratas
            if (mapped.packageId != null && mapped.packageId in coveredPackageIds) continue
            if (mapped.packageId != null) {
                coveredPackageIds.add(mapped.packageId)
            }

            val kmPart = "KM ${recKmFormatter.format(vehicle.odometerKm)}"
            val reason = if (report.isOverdue) {
                "Kesehatan ${report.healthPercent}% • $kmPart • Sudah lewat batas servis"
            } else {
                "Kesehatan ${report.healthPercent}% • $kmPart"
            }

            results.add(
                BookingServiceRecommendation(
                    id = "rec_comp_${report.component.id}",
                    packageId = mapped.packageId,
                    title = mapped.title,
                    reason = reason,
                    badgeType = RecommendationBadgeType.RECOMMENDED,
                    isPreselected = true,
                    estimatedCost = 0L,
                    estimatedMinutes = mapped.estimatedMinutes,
                )
            )
        }

        return results.toList()
    }

    fun isMechanicRecommendationDueOrApproaching(
        recommendation: WorkshopServiceRecommendation,
        currentOdometerKm: Int,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        val targetKm = recommendation.nextServiceKm?.takeIf { it > 0 }
        val kmApproaching = targetKm != null && (targetKm - currentOdometerKm) <= MECHANIC_KM_APPROACHING_THRESHOLD

        val daysRemaining = computeDaysUntil(recommendation.nextServiceDate, today)
        val dateApproaching = daysRemaining != null && daysRemaining <= MECHANIC_DAYS_APPROACHING_THRESHOLD

        return kmApproaching || dateApproaching
    }

    fun formatKmCountdown(currentOdometerKm: Int, targetKm: Int?): String? {
        val validTarget = targetKm?.takeIf { it > 0 } ?: return null
        val diff = validTarget - currentOdometerKm
        return when {
            diff > 0 -> "Sisa ${formatKmValue(diff)} lagi"
            diff == 0 -> "Tepat mencapai target ${formatKmValue(validTarget)}"
            else -> "Lewat ${formatKmValue(-diff)}"
        }
    }

    fun formatDateCountdown(targetIsoDate: String?, today: LocalDate = LocalDate.now()): String? {
        val formattedDate = formatIndonesianDate(targetIsoDate) ?: return null
        val days = computeDaysUntil(targetIsoDate, today) ?: return formattedDate
        return when {
            days > 0L -> "Sisa $days hari lagi ($formattedDate)"
            days == 0L -> "Jadwal servis hari ini ($formattedDate)"
            else -> "Lewat ${-days} hari ($formattedDate)"
        }
    }

    fun formatIndonesianDate(isoDate: String?): String? {
        val trimmed = isoDate?.trim()?.takeIf { it.isNotBlank() && it != "-" } ?: return null
        return runCatching {
            LocalDate.parse(trimmed.take(10)).format(recDateFormatter)
        }.getOrNull()
    }

    fun formatKmValue(km: Int): String = "${recKmFormatter.format(km.coerceAtLeast(0))} km"

    private fun computeDaysUntil(isoDate: String?, today: LocalDate): Long? {
        val trimmed = isoDate?.trim()?.takeIf { it.isNotBlank() && it != "-" } ?: return null
        return runCatching {
            ChronoUnit.DAYS.between(today, LocalDate.parse(trimmed.take(10)))
        }.getOrNull()
    }

    private data class MappedComponentService(
        val packageId: String?,
        val title: String,
        val estimatedCost: Long,
        val estimatedMinutes: Int,
    )

    private fun mapComponentToService(
        component: VehicleComponent,
        isMatic: Boolean,
        packagesById: Map<String, ServicePackage>,
    ): MappedComponentService {
        val loweredName = component.name.lowercase()
        val loweredCategory = component.category.lowercase()

        val packageId = when {
            loweredCategory.contains("pelumas") || loweredName.contains("oli") -> "pkg_oli"
            loweredCategory.contains("pengereman") || loweredName.contains("rem") -> "pkg_rem"
            loweredCategory.contains("transmisi") ||
                loweredName.contains("cvt") ||
                loweredName.contains("rantai") ||
                loweredName.contains("gir") -> "pkg_cvt"
            loweredCategory.contains("udara") || loweredName.contains("filter") -> "pkg_filter"
            loweredCategory.contains("kelistrikan") || loweredName.contains("aki") || loweredName.contains("accu") -> "pkg_aki"
            loweredCategory.contains("pengapian") || loweredName.contains("busi") -> "pkg_busi"
            else -> null
        }

        val pkg = packageId?.let { packagesById[it] }
        if (pkg != null) {
            return MappedComponentService(
                packageId = pkg.id,
                title = pkg.name,
                estimatedCost = pkg.estimatedCost,
                estimatedMinutes = pkg.estimatedMinutes,
            )
        }

        val safeTitle = sanitizeTitleForBodyType("Servis ${component.name}", isMatic)
        return MappedComponentService(
            packageId = null,
            title = safeTitle,
            estimatedCost = 0L,
            estimatedMinutes = 30,
        )
    }

    private fun inferPackageIdFromText(rawText: String?): String? {
        val text = rawText?.lowercase()?.trim().orEmpty()
        if (text.isBlank()) return null
        return when {
            text.contains("oli") || text.contains("oil") -> "pkg_oli"
            text.contains("rem") || text.contains("brake") -> "pkg_rem"
            text.contains("cvt") || text.contains("rantai") || text.contains("gir") || text.contains("v-belt") -> "pkg_cvt"
            text.contains("filter") -> "pkg_filter"
            text.contains("aki") || text.contains("accu") -> "pkg_aki"
            text.contains("busi") || text.contains("tune up") || text.contains("tune-up") -> "pkg_busi"
            else -> null
        }
    }

    private fun sanitizeTitleForBodyType(title: String, isMatic: Boolean): String {
        if (isMatic) return title
        // Untuk motor non-matic (Trail/Sport/Bebek), hindari istilah CVT
        if (title.contains("cvt", ignoreCase = true)) {
            return "Cek Rantai & Gir"
        }
        return title
    }
}
