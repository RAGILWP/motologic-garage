package com.motologic.garage.domain

import com.motologic.garage.data.model.BookingCartItemDto
import com.motologic.garage.data.model.RiderServicedComponentUpdateRpcDto
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopServicedComponentUpdate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentNormalizationAndSyncTest {

    private val baseMillis = 1_760_000_000_000L

    private val wr155 = Vehicle(
        id = "veh-wr155",
        brand = "Yamaha",
        model = "WR 155",
        plateNumber = "KT 6299 SZ",
        bodyType = VehicleBodyType.MATIC_COMPACT, // bahkan jika dulu salah pilih bodyType
        odometerKm = 36_500,
    )

    private val vario160 = Vehicle(
        id = "veh-vario",
        brand = "Honda",
        model = "Vario 160",
        plateNumber = "AB 2050 GG",
        bodyType = VehicleBodyType.MATIC_COMPACT,
        odometerKm = 16_480,
    )

    @Test
    fun `normalizeComponentsForBodyType converts CVT and removes Oli Gardan on WR 155 without touching Skutik`() {
        val legacyWrComponents = listOf(
            VehicleComponent(
                id = "c-oli",
                vehicleId = wr155.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 35_000,
                lastServiceDateMillis = baseMillis,
                intervalKm = 1_500,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-cvt",
                vehicleId = wr155.id,
                name = "CVT / V-Belt",
                category = "transmisi",
                lastServiceKm = 30_000,
                lastServiceDateMillis = baseMillis,
                intervalKm = 4_000,
                intervalMonths = 6,
            ),
            VehicleComponent(
                id = "c-gardan",
                vehicleId = wr155.id,
                name = "Oli Gardan",
                category = "pelumas",
                lastServiceKm = 32_000,
                lastServiceDateMillis = baseMillis,
                intervalKm = 6_000,
                intervalMonths = 6,
            ),
        )

        val wrNormalized = normalizeComponentsForBodyType(wr155, legacyWrComponents)
        assertEquals(2, wrNormalized.size)
        assertTrue(wrNormalized.any { it.id == "c-cvt" && it.name == "Rantai & Gir" })
        assertFalse(wrNormalized.any { it.name.contains("CVT", ignoreCase = true) })
        assertFalse(wrNormalized.any { it.name.contains("Gardan", ignoreCase = true) })

        // Jika "Rantai & Gir" sudah ada bersama "Servis CVT", tidak boleh duplikat
        val duplicateInput = legacyWrComponents + VehicleComponent(
            id = "c-rantai-existing",
            vehicleId = wr155.id,
            name = "Rantai & Gir",
            category = "transmisi",
            lastServiceKm = 34_000,
            lastServiceDateMillis = baseMillis,
            intervalKm = 4_000,
            intervalMonths = 6,
        )
        val deduped = normalizeComponentsForBodyType(wr155, duplicateInput)
        assertEquals(1, deduped.count { it.name == "Rantai & Gir" })
        assertEquals("c-rantai-existing", deduped.first { it.name == "Rantai & Gir" }.id)

        // Motor Skutik (Honda Vario 160) tetap mempertahankan CVT & Oli Gardan
        val varioComponents = legacyWrComponents.map { it.copy(vehicleId = vario160.id) }
        val varioNormalized = normalizeComponentsForBodyType(vario160, varioComponents)
        assertEquals(varioComponents, varioNormalized)
    }

    @Test
    fun `matchAndApplyServicedComponents updates matched WR 155 components and never decreases lastServiceKm`() {
        val components = listOf(
            VehicleComponent(
                id = "c-oli",
                vehicleId = wr155.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 35_000,
                lastServiceDateMillis = baseMillis - 60 * 86_400_000L,
                intervalKm = 1_500,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-rantai",
                vehicleId = wr155.id,
                name = "Rantai & Gir",
                category = "transmisi",
                lastServiceKm = 33_000,
                lastServiceDateMillis = baseMillis - 90 * 86_400_000L,
                intervalKm = 4_000,
                intervalMonths = 6,
            ),
            VehicleComponent(
                id = "c-busi",
                vehicleId = wr155.id,
                name = "Busi",
                category = "pengapian",
                lastServiceKm = 36_800, // sudah lebih baru dari WO di bawah
                lastServiceDateMillis = baseMillis,
                intervalKm = 8_000,
                intervalMonths = 6,
            ),
        )

        val updates = listOf(
            // Update 1: memakai servicedComponents resmi dari mekanik
            WorkshopServicedComponentUpdate(
                workOrderId = "wo-done-1",
                nopol = "KT 6299 SZ",
                odometerKm = 36_500,
                servicedComponents = listOf("Oli Mesin", "Busi"),
                updatedAt = "2026-12-30T08:00:00Z",
            ),
            // Update 2: servicedComponents kosong -> fallback ke bookingItems yang checked == true
            WorkshopServicedComponentUpdate(
                workOrderId = "wo-done-2",
                nopol = "KT 6299 SZ",
                odometerKm = 36_600,
                servicedComponents = emptyList(),
                bookingItems = listOf(
                    BookingCartItemDto(
                        id = "item-rantai",
                        name = "Rantai & Gir Set 428",
                        qty = 1,
                        price = 215_000L,
                        checked = true,
                        isService = false,
                    ),
                    BookingCartItemDto(
                        id = "item-rem",
                        name = "Kampas Rem Depan",
                        qty = 1,
                        price = 65_000L,
                        checked = false, // unchecked -> tidak ikut reset
                        isService = false,
                    ),
                ),
                updatedAt = "2026-12-30T09:00:00Z",
            ),
        )

        val applied = matchAndApplyServicedComponents(
            components = components,
            updates = updates,
            nowMillis = baseMillis + 86_400_000L,
        )

        val updatedOli = applied.first { it.id == "c-oli" }
        val updatedRantai = applied.first { it.id == "c-rantai" }
        val unchangedBusi = applied.first { it.id == "c-busi" }

        assertEquals(36_500, updatedOli.lastServiceKm)
        assertEquals(36_600, updatedRantai.lastServiceKm)
        // Busi tidak boleh turun dari 36.800 ke 36.500
        assertEquals(36_800, unchangedBusi.lastServiceKm)

        // Kesehatan Oli Mesin pada 36.500 km kini 100% Prima
        val oliReport = ComponentHealthCalculator.evaluate(
            component = updatedOli,
            currentOdometerKm = 36_500,
            nowMillis = updatedOli.lastServiceDateMillis,
        )
        assertEquals(100, oliReport.healthPercent)
    }

    @Test
    fun `production RPC JSON with null serviced_components null booking_items and missing flags deserializes safely`() {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
        val rawRpcJson = """
            [
              {
                "work_order_id": "wo-wr-50800-a",
                "vehicle_id": "VEH-WR155",
                "nopol": "KT 6299 SZ",
                "workshop_name": "Wanda Garage",
                "mechanic_name": "Pak Wanda",
                "odometer_km": 50800,
                "serviced_components": ["Filter Udara", "Aki"],
                "booking_items": [],
                "updated_at": "2026-12-30T10:15:00Z"
              },
              {
                "work_order_id": "wo-wr-50800-b",
                "nopol": "KT 6299 SZ",
                "odometer_km": 50800,
                "serviced_components": ["Rantai & Gir", "Aki"],
                "booking_items": [
                  { "id": "inv-1", "name": "Kampas Rem Depan", "qty": 1, "price": 65000 }
                ],
                "updated_at": "2026-12-30T10:20:00Z"
              },
              {
                "work_order_id": "wo-legacy-null",
                "nopol": "KT 6299 SZ",
                "workshop_name": null,
                "mechanic_name": null,
                "odometer_km": null,
                "serviced_components": null,
                "booking_items": null,
                "updated_at": null
              },
              {
                "work_order_id": "wo-partial-null-item",
                "nopol": "KT 6299 SZ",
                "odometer_km": 50800,
                "serviced_components": null,
                "booking_items": [
                  { "id": null, "name": "Oli Mesin", "qty": null, "price": null, "checked": null, "is_service": null }
                ],
                "updated_at": "2026-12-30T10:25:00Z"
              }
            ]
        """.trimIndent()

        val dtos = json.decodeFromString<List<RiderServicedComponentUpdateRpcDto>>(rawRpcJson)
        assertEquals(4, dtos.size)
        assertEquals(listOf("Filter Udara", "Aki"), dtos[0].servicedComponents)
        assertEquals("Pak Wanda", dtos[0].mechanicName)
        assertNull(dtos[2].servicedComponents)
        assertNull(dtos[2].bookingItems)
        assertTrue(dtos[1].bookingItems.orEmpty().first().isChecked)
        assertTrue(dtos[3].bookingItems.orEmpty().first().isChecked)

        // Konversi ke model domain & verifikasi pencocokan vehicleId case-insensitive + merge servicedComponents & bookingItems
        val updates = dtos.map { dto ->
            WorkshopServicedComponentUpdate(
                workOrderId = dto.workOrderId.orEmpty(),
                vehicleId = dto.vehicleId,
                nopol = dto.nopol.orEmpty(),
                workshopName = dto.workshopName,
                mechanicName = dto.mechanicName,
                odometerKm = dto.odometerKm,
                servicedComponents = dto.servicedComponents.orEmpty(),
                bookingItems = dto.bookingItems.orEmpty(),
                updatedAt = dto.updatedAt,
            )
        }
        assertTrue(isServicedUpdateForVehicle(updates[0], wr155))

        val wrComponents = listOf(
            VehicleComponent("c-filter", wr155.id, "Filter Udara", "udara", 35_000, baseMillis - 90 * 86_400_000L, 12_000, 12),
            VehicleComponent("c-rantai", wr155.id, "Rantai & Gir", "transmisi", 36_000, baseMillis - 60 * 86_400_000L, 4_000, 6),
            VehicleComponent("c-aki", wr155.id, "Aki", "kelistrikan", 30_000, baseMillis - 120 * 86_400_000L, 20_000, 12),
            VehicleComponent("c-rem", wr155.id, "Kampas Rem", "pengereman", 36_000, baseMillis - 60 * 86_400_000L, 10_000, 6),
            VehicleComponent("c-oli", wr155.id, "Oli Mesin", "pelumas", 48_000, baseMillis - 60 * 86_400_000L, 1_500, 2),
        )

        val diff = applyServicedComponentsWithDiff(wrComponents, updates, nowMillis = baseMillis + 86_400_000L)
        assertEquals(50_800, diff.maxAppliedOdometerKm)
        assertEquals(50_800, diff.updatedComponents.first { it.id == "c-filter" }.lastServiceKm)
        assertEquals(50_800, diff.updatedComponents.first { it.id == "c-rantai" }.lastServiceKm)
        assertEquals(50_800, diff.updatedComponents.first { it.id == "c-aki" }.lastServiceKm)
        assertEquals(50_800, diff.updatedComponents.first { it.id == "c-rem" }.lastServiceKm)
        assertEquals(50_800, diff.updatedComponents.first { it.id == "c-oli" }.lastServiceKm)
    }
}
