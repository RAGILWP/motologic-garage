package com.motologic.garage.domain

import com.motologic.garage.data.model.RecommendationBadgeType
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BookingRecommendationEngineTest {

    private val fixedNowMillis = 1_798_588_800_000L // ~30 Des 2026
    private val fixedToday = LocalDate.of(2026, 12, 30)
    private val dayMs = 86_400_000L

    @Test
    fun `trail motorcycle Yamaha WR 155 recommends chain and oil without ever mentioning CVT`() {
        val wr155 = Vehicle(
            id = "veh-wr155",
            brand = "Yamaha",
            model = "WR 155",
            plateNumber = "KT 6299 SZ",
            bodyType = VehicleBodyType.TRAIL,
            odometerKm = 36_500,
        )
        val components = listOf(
            VehicleComponent(
                id = "c-oli",
                vehicleId = wr155.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 35_250, // terpakai 1.250 dari 1.500 -> sisa 250 km = 17% (SEGERA)
                lastServiceDateMillis = fixedNowMillis - 20 * dayMs,
                intervalKm = 1_500,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-trans",
                vehicleId = wr155.id,
                name = "CVT / Rantai", // bahkan bila nama lama masih memuat "CVT", untuk Trail wajib jadi Rantai & Gir
                category = "transmisi",
                lastServiceKm = 32_900, // terpakai 3.600 dari 4.000 -> sisa 400 km = 10% (KRITIS)
                lastServiceDateMillis = fixedNowMillis - 40 * dayMs,
                intervalKm = 4_000,
                intervalMonths = 6,
            ),
            VehicleComponent(
                id = "c-aki",
                vehicleId = wr155.id,
                name = "Aki",
                category = "kelistrikan",
                lastServiceKm = 34_000, // 88% (AMAN)
                lastServiceDateMillis = fixedNowMillis - 15 * dayMs,
                intervalKm = 20_000,
                intervalMonths = 12,
            ),
        )

        val recommendations = buildBookingRecommendations(
            vehicle = wr155,
            components = components,
            workshopRecommendation = null,
            nowMillis = fixedNowMillis,
            today = fixedToday,
        )

        assertEquals(2, recommendations.size)
        assertTrue(recommendations.all { it.isPreselected })
        assertTrue(recommendations.all { it.badgeType == RecommendationBadgeType.RECOMMENDED })

        // Urut dari kesehatan paling kritis: Rantai & Gir (10%) lalu Oli Mesin (17%)
        assertEquals("Cek Rantai & Gir", recommendations[0].title)
        assertTrue(recommendations[0].reason.contains("10%"))
        assertTrue(recommendations[0].reason.contains("36.500"))
        assertEquals("Ganti Oli Mesin", recommendations[1].title)

        // Tidak boleh ada satu pun rekomendasi atau katalog paket yang menyebut CVT untuk motor Trail
        assertTrue(recommendations.none { it.title.contains("CVT", ignoreCase = true) })
        val trailPackages = BookingRecommendationEngine.servicePackagesForVehicle(wr155)
        assertTrue(trailPackages.none { it.name.contains("CVT", ignoreCase = true) })
        assertTrue(trailPackages.any { it.name == "Cek Rantai & Gir" })
    }

    @Test
    fun `skutik Honda Vario 160 recommends CVT and oil when worn and returns empty when all prime`() {
        val vario = Vehicle(
            id = "veh-vario",
            brand = "Honda",
            model = "Vario 160",
            plateNumber = "AB 2050 GG",
            bodyType = VehicleBodyType.MATIC_COMPACT,
            odometerKm = 16_480,
        )
        val wornComponents = listOf(
            VehicleComponent(
                id = "c-oli",
                vehicleId = vario.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 14_640, // 8% (KRITIS)
                lastServiceDateMillis = fixedNowMillis - 40 * dayMs,
                intervalKm = 2_000,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-cvt",
                vehicleId = vario.id,
                name = "Servis CVT",
                category = "transmisi",
                lastServiceKm = 9_680, // sisa 1.200 dari 8.000 = 15% (SEGERA)
                lastServiceDateMillis = fixedNowMillis - 80 * dayMs,
                intervalKm = 8_000,
                intervalMonths = 6,
            ),
        )

        val recommendations = buildBookingRecommendations(
            vehicle = vario,
            components = wornComponents,
            workshopRecommendation = null,
            nowMillis = fixedNowMillis,
            today = fixedToday,
        )

        assertEquals(2, recommendations.size)
        assertEquals("Ganti Oli Mesin", recommendations[0].title)
        assertEquals("Servis CVT & Oli Gardan", recommendations[1].title)
        assertTrue(recommendations.all { it.isPreselected && it.badgeLabel == "Disarankan" })

        // Jika semua komponen masih prima -> daftar rekomendasi kosong
        val healthyComponents = wornComponents.map {
            it.copy(lastServiceKm = vario.odometerKm, lastServiceDateMillis = fixedNowMillis)
        }
        val emptyRecs = buildBookingRecommendations(
            vehicle = vario,
            components = healthyComponents,
            workshopRecommendation = null,
            nowMillis = fixedNowMillis,
            today = fixedToday,
        )
        assertTrue(emptyRecs.isEmpty())
    }

    @Test
    fun `mechanic recommendation approaching target km or date appears first and preselected`() {
        val wr155 = Vehicle(
            id = "veh-wr155",
            brand = "Yamaha",
            model = "WR 155",
            plateNumber = "KT 6299 SZ",
            bodyType = VehicleBodyType.TRAIL,
            odometerKm = 36_500,
        )
        val components = listOf(
            VehicleComponent(
                id = "c-oli",
                vehicleId = wr155.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 35_200, // kritis -> paket pkg_oli, harus ter-dedup dengan saran mekanik oli
                lastServiceDateMillis = fixedNowMillis - 40 * dayMs,
                intervalKm = 1_500,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-rem",
                vehicleId = wr155.id,
                name = "Kampas Rem",
                category = "pengereman",
                lastServiceKm = 27_500, // 10% (KRITIS) -> tetap muncul di posisi kedua
                lastServiceDateMillis = fixedNowMillis - 60 * dayMs,
                intervalKm = 10_000,
                intervalMonths = 6,
            ),
        )
        val mechanicRec = WorkshopServiceRecommendation(
            vehicleId = wr155.id,
            workOrderId = "wo-99",
            workshopId = "ws-wanda",
            workshopName = "Wanda Garage",
            mechanicName = "Pak Wanda",
            nextServiceNote = "Ganti Oli Mesin",
            nextServiceKm = 37_000, // sisa 500 km -> tepat masuk ambang <= 500 km
            nextServiceDate = "2027-01-06", // sisa 7 hari -> tepat masuk ambang <= 7 hari
        )

        val recs = buildBookingRecommendations(
            vehicle = wr155,
            components = components,
            workshopRecommendation = mechanicRec,
            nowMillis = fixedNowMillis,
            today = fixedToday,
        )

        assertEquals(2, recs.size)
        val top = recs.first()
        assertEquals(RecommendationBadgeType.MECHANIC, top.badgeType)
        assertEquals("Saran Mekanik", top.badgeLabel)
        assertTrue(top.isPreselected)
        assertEquals("Ganti Oli Mesin", top.title)
        assertTrue(top.reason.contains("Dari Wanda Garage: Ganti Oli Mesin"))
        assertTrue(top.reason.contains("target 37.000 km"))

        // Item kedua adalah Kampas Rem (bukan duplikat Oli Mesin)
        assertEquals("Ganti Kampas Rem", recs[1].title)
        assertEquals(RecommendationBadgeType.RECOMMENDED, recs[1].badgeType)
    }

    @Test
    fun `far future mechanic recommendation is not auto-preselected and countdown helpers format accurately`() {
        val farRec = WorkshopServiceRecommendation(
            vehicleId = "veh-1",
            workOrderId = "wo-far",
            workshopName = "Wanda Garage",
            nextServiceNote = "Tune Up",
            nextServiceKm = 40_000, // sisa 3.500 km (> 500)
            nextServiceDate = "2027-02-15", // sisa 47 hari (> 7)
        )

        assertFalse(
            BookingRecommendationEngine.isMechanicRecommendationDueOrApproaching(
                recommendation = farRec,
                currentOdometerKm = 36_500,
                today = fixedToday,
            )
        )
        assertEquals("Sisa 500 km lagi", BookingRecommendationEngine.formatKmCountdown(36_500, 37_000))
        assertEquals("Lewat 200 km", BookingRecommendationEngine.formatKmCountdown(37_200, 37_000))
        assertEquals(
            "Sisa 7 hari lagi (6 Jan 2027)",
            BookingRecommendationEngine.formatDateCountdown("2027-01-06", today = fixedToday),
        )
        assertEquals(
            "Lewat 2 hari (28 Des 2026)",
            BookingRecommendationEngine.formatDateCountdown("2026-12-28", today = fixedToday),
        )
    }
}
