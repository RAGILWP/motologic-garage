package com.motologic.garage.domain

import com.motologic.garage.data.model.CatalogStockStatus
import com.motologic.garage.data.model.SparePartPriority
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopCatalogItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparePartRecommendationEngineTest {

    private val fixedNow = 1_798_588_800_000L
    private val dayMs = 86_400_000L

    @Test
    fun `trail motorcycle Yamaha WR 155 shows MA2 oil busi chain and never CVT or gear oil`() {
        val wr155 = Vehicle(
            id = "veh-wr155",
            brand = "Yamaha",
            model = "WR 155",
            plateNumber = "KT 6299 SZ",
            bodyType = VehicleBodyType.TRAIL,
            odometerKm = 36_500,
        )

        val recs = buildSparePartRecommendations(
            vehicle = wr155,
            components = emptyList(),
            nowMillis = fixedNow,
        )

        assertTrue(recs.any { it.partName.contains("Oli Mesin Sport / Trail") && it.specHint.contains("JASO MA2") })
        assertTrue(recs.any { it.partName.contains("Rantai & Gir") })
        assertTrue(recs.any { it.partName.contains("Busi") })
        assertTrue(recs.any { it.partName.contains("Kampas Rem") })
        assertTrue(recs.any { it.partName.contains("Filter Udara") })

        // Tidak boleh ada part CVT, V-Belt, Roller, atau Oli Gardan untuk motor Trail
        assertTrue(
            recs.none { rec ->
                rec.partName.contains("CVT", ignoreCase = true) ||
                    rec.partName.contains("V-Belt", ignoreCase = true) ||
                    rec.partName.contains("Roller", ignoreCase = true) ||
                    rec.partName.contains("Gardan", ignoreCase = true) ||
                    rec.category.contains("CVT", ignoreCase = true) ||
                    rec.specHint.contains("CVT", ignoreCase = true)
            }
        )
    }

    @Test
    fun `skutik Honda Vario 160 shows matic oil gear oil and CVT package`() {
        val vario = Vehicle(
            id = "veh-vario",
            brand = "Honda",
            model = "Vario 160",
            plateNumber = "AB 2050 GG",
            bodyType = VehicleBodyType.MATIC_COMPACT,
            odometerKm = 16_480,
        )

        val recs = buildSparePartRecommendations(
            vehicle = vario,
            components = emptyList(),
            nowMillis = fixedNow,
        )

        assertTrue(recs.any { it.partName.contains("Oli Mesin Matic") && it.specHint.contains("JASO MB") })
        assertTrue(recs.any { it.partName.contains("Oli Gardan") })
        assertTrue(recs.any { it.partName.contains("Paket CVT") })
        assertTrue(recs.any { it.partName.contains("Kampas Rem") })
        assertTrue(recs.any { it.partName.contains("Busi") })
        assertTrue(recs.any { it.partName.contains("Filter Udara") })

        // Sport & Bebek juga tidak boleh mengandung CVT
        val cbr = Vehicle("v-cbr", "Honda", "CBR 150R", "B 1001 SP", VehicleBodyType.SPORT, 12_000)
        val supra = Vehicle("v-supra", "Honda", "Supra X 125", "AB 1002 BK", VehicleBodyType.UNDERBONE, 28_000)
        assertTrue(buildSparePartRecommendations(cbr, emptyList(), fixedNow).none { it.partName.contains("CVT", true) })
        assertTrue(buildSparePartRecommendations(supra, emptyList(), fixedNow).none { it.partName.contains("CVT", true) })
    }

    @Test
    fun `critical components automatically rise to top as Priority recommendations`() {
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
                lastServiceKm = 36_200, // 80% AMAN
                lastServiceDateMillis = fixedNow - 10 * dayMs,
                intervalKm = 1_500,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-rem",
                vehicleId = wr155.id,
                name = "Kampas Rem",
                category = "pengereman",
                lastServiceKm = 27_000, // sisa 500 dari 10.000 = 5% (KRITIS!)
                lastServiceDateMillis = fixedNow - 90 * dayMs,
                intervalKm = 10_000,
                intervalMonths = 6,
            ),
            VehicleComponent(
                id = "c-rantai",
                vehicleId = wr155.id,
                name = "Rantai & Gir",
                category = "transmisi",
                lastServiceKm = 33_300, // sisa 800 dari 4.000 = 20% (SEGERA)
                lastServiceDateMillis = fixedNow - 40 * dayMs,
                intervalKm = 4_000,
                intervalMonths = 6,
            ),
        )

        val recs = buildSparePartRecommendations(
            vehicle = wr155,
            components = components,
            nowMillis = fixedNow,
        )

        // Kampas Rem (5% KRITIS) harus paling atas, diikuti Rantai & Gir (20% SEGERA), lalu lainnya Rutin
        assertEquals("Kampas Rem Depan & Belakang", recs[0].partName)
        assertEquals(SparePartPriority.PRIORITY, recs[0].priority)
        assertEquals("Prioritas", recs[0].priorityLabel)
        assertTrue(recs[0].reason.contains("5%"))

        assertEquals("Rantai & Gir / Chain Lube", recs[1].partName)
        assertEquals(SparePartPriority.PRIORITY, recs[1].priority)

        assertEquals(SparePartPriority.ROUTINE, recs[2].priority)
        assertEquals("Rutin", recs[2].priorityLabel)
    }

    @Test
    fun `filterWorkshopCatalog filters accurately by Trail plus Universal vs Skutik category and search query`() {
        val items = listOf(
            WorkshopCatalogItem(
                id = "cat-oli-trail",
                workshopId = "ws-1",
                name = "Oli Motul 5100 10W-40",
                category = "Oli",
                sellingPrice = 115_000L,
                stockQty = 8,
                stockStatus = CatalogStockStatus.AVAILABLE,
                compatibleVehicleTypes = listOf("Trail", "Sport"),
                compatibleModels = "WR 155, CRF 150, KLX 150",
            ),
            WorkshopCatalogItem(
                id = "cat-oli-skutik",
                workshopId = "ws-1",
                name = "Oli MPX 2 Matic 0.8L",
                category = "Oli",
                sellingPrice = 62_000L,
                stockQty = 12,
                stockStatus = CatalogStockStatus.AVAILABLE,
                compatibleVehicleTypes = listOf("Skutik"),
                compatibleModels = "Vario, Beat, Scoopy",
            ),
            WorkshopCatalogItem(
                id = "cat-busi-univ",
                workshopId = "ws-1",
                name = "Busi NGK Standar",
                category = "Busi",
                sellingPrice = 30_000L,
                stockQty = 20,
                stockStatus = CatalogStockStatus.AVAILABLE,
                compatibleVehicleTypes = listOf("Universal"),
            ),
            WorkshopCatalogItem(
                id = "cat-cvt-skutik",
                workshopId = "ws-1",
                name = "V-Belt Vario 160",
                category = "Sparepart", // kategori generik dari DB harus otomatis terdeteksi sebagai CVT / Rantai
                sellingPrice = 155_000L,
                stockQty = 2,
                stockStatus = CatalogStockStatus.LOW,
                compatibleVehicleTypes = listOf("Skutik", "Maxi"),
                compatibleModels = "Vario 160, PCX 160",
            ),
        )

        // 1. Filter Trail (onlyCompatible = true) -> hanya Oli Trail + Busi Universal (tidak termasuk MPX2 & V-Belt)
        val trailCompatible = filterWorkshopCatalog(
            items = items,
            activeBodyTypeLabel = "Trail",
            onlyCompatible = true,
            selectedCategory = null,
            query = "",
        )
        assertEquals(listOf("cat-oli-trail", "cat-busi-univ"), trailCompatible.map { it.id })

        // 2. Filter Skutik (onlyCompatible = true) -> MPX2 + Busi Universal + V-Belt (tidak termasuk Oli Trail)
        val skutikCompatible = filterWorkshopCatalog(
            items = items,
            activeBodyTypeLabel = "Skutik",
            onlyCompatible = true,
            selectedCategory = null,
            query = "",
        )
        assertEquals(listOf("cat-oli-skutik", "cat-busi-univ", "cat-cvt-skutik"), skutikCompatible.map { it.id })

        // 3. Filter kategori "Oli" + Trail
        val trailOli = filterWorkshopCatalog(
            items = items,
            activeBodyTypeLabel = "Trail",
            onlyCompatible = true,
            selectedCategory = "Oli",
            query = "",
        )
        assertEquals(listOf("cat-oli-trail"), trailOli.map { it.id })

        // 4. Filter pencarian teks di seluruh barang (onlyCompatible = false)
        val searchVbelt = filterWorkshopCatalog(
            items = items,
            activeBodyTypeLabel = "Trail",
            onlyCompatible = false,
            selectedCategory = "CVT / Rantai",
            query = "vario",
        )
        assertEquals(listOf("cat-cvt-skutik"), searchVbelt.map { it.id })

        // 5. Pencarian teks juga mencocokkan kata kunci di dalam description
        val itemsWithDescriptions = items.mapIndexed { idx, item ->
            if (idx == 0) {
                item.copy(
                    description = "Oli synthetic ester SAE 10W-40 JASO MA2 melindungi kopling basah di jalur off-road berat.",
                )
            } else {
                item
            }
        }
        val searchByDescription = filterWorkshopCatalog(
            items = itemsWithDescriptions,
            activeBodyTypeLabel = "Trail",
            onlyCompatible = true,
            selectedCategory = null,
            query = "kopling basah",
        )
        assertEquals(listOf("cat-oli-trail"), searchByDescription.map { it.id })
        assertTrue(requireNotNull(searchByDescription.first().displayDescription).contains("JASO MA2"))
    }
}
