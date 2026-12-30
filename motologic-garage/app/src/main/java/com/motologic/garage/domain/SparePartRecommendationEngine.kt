package com.motologic.garage.domain

import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.SparePartPriority
import com.motologic.garage.data.model.SparePartRecommendation
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopCatalogItem

/**
 * Fungsi murni pembangun daftar rekomendasi spare part spesifik sesuai tipe motor aktif
 * (Trail, Sport, Skutik, Maxi, Bebek) dan kondisi komponen berdasarkan KM saat ini.
 */
fun buildSparePartRecommendations(
    vehicle: Vehicle,
    components: List<VehicleComponent>,
    nowMillis: Long = System.currentTimeMillis(),
): List<SparePartRecommendation> =
    SparePartRecommendationEngine.buildSparePartRecommendations(
        vehicle = vehicle,
        components = components,
        nowMillis = nowMillis,
    )

/**
 * Fungsi murni penyaring katalog barang & jasa bengkel berdasarkan kecocokan tipe motor aktif,
 * kategori, dan kata kunci pencarian.
 */
fun filterWorkshopCatalog(
    items: List<WorkshopCatalogItem>,
    activeBodyTypeLabel: String,
    onlyCompatible: Boolean,
    selectedCategory: String?,
    query: String,
    activeVehicleModel: String? = null,
): List<WorkshopCatalogItem> =
    SparePartRecommendationEngine.filterWorkshopCatalog(
        items = items,
        activeBodyTypeLabel = activeBodyTypeLabel,
        onlyCompatible = onlyCompatible,
        selectedCategory = selectedCategory,
        query = query,
        activeVehicleModel = activeVehicleModel,
    )

object SparePartRecommendationEngine {

    private enum class ComponentMatchKind {
        OIL,
        TRANSMISSION,
        BRAKE,
        SPARK_PLUG,
        FILTER,
    }

    private data class PartTemplate(
        val key: String,
        val partName: String,
        val category: String,
        val specHint: String,
        val matchKind: ComponentMatchKind,
    )

    fun buildSparePartRecommendations(
        vehicle: Vehicle,
        components: List<VehicleComponent>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<SparePartRecommendation> {
        val bodyType = detectMotorcycleBodyType(vehicle.brand, vehicle.model)
        val reports = components.map { comp ->
            ComponentHealthCalculator.evaluate(
                component = comp,
                currentOdometerKm = vehicle.odometerKm,
                nowMillis = nowMillis,
            )
        }
        val kmLabel = BookingRecommendationEngine.formatKmValue(vehicle.odometerKm)

        val templates = templatesForBodyType(bodyType)
        val built = templates.mapIndexed { index, tpl ->
            val matchedReport = findMatchingReport(reports, tpl.matchKind)
            val isPriority = matchedReport != null && (
                matchedReport.status == ComponentHealthStatus.KRITIS ||
                    matchedReport.status == ComponentHealthStatus.SEGERA ||
                    matchedReport.isOverdue
                )

            val priority = if (isPriority) SparePartPriority.PRIORITY else SparePartPriority.ROUTINE
            val reason = when {
                matchedReport != null && matchedReport.isOverdue ->
                    "Lewat batas servis (${matchedReport.healthPercent}%) di $kmLabel — segera ganti"
                matchedReport != null && isPriority ->
                    "Kesehatan ${matchedReport.healthPercent}% di $kmLabel — disarankan segera ganti"
                matchedReport != null ->
                    "Kondisi ${matchedReport.healthPercent}% • pantau berkala di $kmLabel"
                else ->
                    "Perawatan rutin ${bodyType.displayLabel} pada $kmLabel"
            }

            IndexedPartRec(
                orderIndex = index,
                rec = SparePartRecommendation(
                    id = "part_${bodyType.name.lowercase()}_${tpl.key}",
                    partName = tpl.partName,
                    category = tpl.category,
                    specHint = tpl.specHint,
                    priority = priority,
                    reason = reason,
                    healthPercent = matchedReport?.healthPercent,
                ),
            )
        }

        // Urutkan part berstatus Prioritas (kesehatan paling rendah) di posisi paling atas
        return built
            .sortedWith(
                compareBy<IndexedPartRec> { if (it.rec.priority == SparePartPriority.PRIORITY) 0 else 1 }
                    .thenBy { it.rec.healthPercent ?: Int.MAX_VALUE }
                    .thenBy { it.orderIndex }
            )
            .map { it.rec }
            .toList()
    }

    fun filterWorkshopCatalog(
        items: List<WorkshopCatalogItem>,
        activeBodyTypeLabel: String,
        onlyCompatible: Boolean,
        selectedCategory: String?,
        query: String,
        activeVehicleModel: String? = null,
    ): List<WorkshopCatalogItem> {
        val targetType = activeBodyTypeLabel.trim()
        val targetModel = activeVehicleModel?.trim().orEmpty()
        val targetCategory = selectedCategory?.trim()?.takeIf {
            it.isNotBlank() && !it.equals("Semua", ignoreCase = true)
        }
        val normalizedQuery = query.trim().lowercase()

        return items.filter { item ->
            val matchesCompatibility = if (!onlyCompatible) {
                true
            } else {
                isItemCompatible(
                    item = item,
                    activeBodyTypeLabel = targetType,
                    activeVehicleModel = targetModel,
                )
            }

            val resolvedCategory = resolveDisplayCategory(item)
            val matchesCategory = if (targetCategory == null) {
                true
            } else {
                matchesCategoryFilter(
                    rawCategory = item.category,
                    resolvedCategory = resolvedCategory,
                    selectedCategory = targetCategory,
                )
            }

            val matchesQuery = normalizedQuery.isBlank() ||
                item.name.lowercase().contains(normalizedQuery) ||
                item.category.lowercase().contains(normalizedQuery) ||
                resolvedCategory.lowercase().contains(normalizedQuery) ||
                item.normalizedCompatibleTypes.any { it.lowercase().contains(normalizedQuery) } ||
                (item.displayCompatibleModels?.lowercase()?.contains(normalizedQuery) == true) ||
                (item.displayDescription?.lowercase()?.contains(normalizedQuery) == true)

            matchesCompatibility && matchesCategory && matchesQuery
        }.toList()
    }

    fun availableCatalogCategories(items: List<WorkshopCatalogItem>): List<String> {
        val preferredOrder = listOf(
            "Oli",
            "Busi",
            "Kampas Rem",
            "Filter",
            "CVT / Rantai",
            "Sparepart",
            "Jasa",
        )
        val present = items
            .map { resolveDisplayCategory(it) }
            .filter { it.isNotBlank() }
            .distinct()

        val ordered = preferredOrder.filter { pref ->
            present.any { it.equals(pref, ignoreCase = true) }
        }
        val extras = present.filter { cat ->
            preferredOrder.none { it.equals(cat, ignoreCase = true) }
        }.sorted()

        return ordered + extras
    }

    /**
     * Memetakan kategori generik ("Sparepart") dari RPC ke kategori spesifik yang mudah difilter
     * pengguna (Oli, Busi, Kampas Rem, Filter, CVT / Rantai, Jasa), sambil tetap menghormati
     * kategori spesifik yang sudah ditetapkan langsung.
     */
    fun resolveDisplayCategory(item: WorkshopCatalogItem): String {
        val raw = item.category.trim()
        if (raw.equals("Jasa", ignoreCase = true)) return "Jasa"
        if (raw.isNotBlank() && !raw.equals("Sparepart", ignoreCase = true)) {
            return when {
                raw.equals("CVT", ignoreCase = true) || raw.equals("Rantai & Gir", ignoreCase = true) ->
                    "CVT / Rantai"
                else -> raw
            }
        }
        val nameLower = item.name.lowercase()
        return when {
            nameLower.contains("oli") || nameLower.contains("oil") || nameLower.contains("gardan") -> "Oli"
            nameLower.contains("busi") || nameLower.contains("spark") -> "Busi"
            nameLower.contains("rem") || nameLower.contains("kampas") || nameLower.contains("brake") -> "Kampas Rem"
            nameLower.contains("filter") || nameLower.contains("saringan") -> "Filter"
            nameLower.contains("cvt") ||
                nameLower.contains("v-belt") ||
                nameLower.contains("vbelt") ||
                nameLower.contains("roller") ||
                nameLower.contains("rantai") ||
                nameLower.contains("gir") ||
                nameLower.contains("gear set") -> "CVT / Rantai"
            nameLower.contains("jasa") || nameLower.contains("servis") || nameLower.contains("tune up") -> "Jasa"
            else -> "Sparepart"
        }
    }

    private fun isItemCompatible(
        item: WorkshopCatalogItem,
        activeBodyTypeLabel: String,
        activeVehicleModel: String,
    ): Boolean {
        val types = item.normalizedCompatibleTypes
        if (types.any { it.equals("Universal", ignoreCase = true) }) return true
        if (activeBodyTypeLabel.isNotBlank() && types.any { it.equals(activeBodyTypeLabel, ignoreCase = true) }) {
            return true
        }
        val models = item.displayCompatibleModels?.lowercase().orEmpty()
        if (activeVehicleModel.isNotBlank() && models.isNotBlank()) {
            val normalizedModel = activeVehicleModel.lowercase()
            if (models.contains(normalizedModel)) return true
            val compactModels = models.replace(Regex("[^a-z0-9]"), "")
            val compactModel = normalizedModel.replace(Regex("[^a-z0-9]"), "")
            if (compactModel.length >= 3 && compactModels.contains(compactModel)) return true
        }
        return false
    }

    private fun matchesCategoryFilter(
        rawCategory: String,
        resolvedCategory: String,
        selectedCategory: String,
    ): Boolean {
        if (rawCategory.equals(selectedCategory, ignoreCase = true)) return true
        if (resolvedCategory.equals(selectedCategory, ignoreCase = true)) return true
        val selLower = selectedCategory.lowercase()
        val isTransmissionSelection = selLower == "cvt" ||
            selLower == "rantai & gir" ||
            selLower == "cvt / rantai"
        if (isTransmissionSelection && resolvedCategory.equals("CVT / Rantai", ignoreCase = true)) {
            return true
        }
        return false
    }

    private fun findMatchingReport(
        reports: List<ComponentHealthReport>,
        kind: ComponentMatchKind,
    ): ComponentHealthReport? {
        return reports.firstOrNull { report ->
            val name = report.component.name.lowercase()
            val cat = report.component.category.lowercase()
            when (kind) {
                ComponentMatchKind.OIL -> cat.contains("pelumas") || name.contains("oli")
                ComponentMatchKind.TRANSMISSION -> cat.contains("transmisi") ||
                    name.contains("cvt") ||
                    name.contains("rantai") ||
                    name.contains("gir")
                ComponentMatchKind.BRAKE -> cat.contains("pengereman") || name.contains("rem")
                ComponentMatchKind.SPARK_PLUG -> cat.contains("pengapian") || name.contains("busi")
                ComponentMatchKind.FILTER -> cat.contains("udara") || name.contains("filter")
            }
        }
    }

    private fun templatesForBodyType(bodyType: MotorcycleBodyType): List<PartTemplate> = when (bodyType) {
        MotorcycleBodyType.TRAIL -> listOf(
            PartTemplate(
                key = "oli_trail",
                partName = "Oli Mesin Sport / Trail (JASO MA2)",
                category = "Oli",
                specHint = "JASO MA2 • 10W-40 • Trail",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "rantai_trail",
                partName = "Rantai & Gir / Chain Lube",
                category = "Rantai & Gir",
                specHint = "Heavy Duty 428 • Trail",
                matchKind = ComponentMatchKind.TRANSMISSION,
            ),
            PartTemplate(
                key = "rem_trail",
                partName = "Kampas Rem Depan & Belakang",
                category = "Kampas Rem",
                specHint = "Cakram Off-Road • Trail",
                matchKind = ComponentMatchKind.BRAKE,
            ),
            PartTemplate(
                key = "busi_trail",
                partName = "Busi Standar / Iridium",
                category = "Busi",
                specHint = "Pengapian Mesin • Trail",
                matchKind = ComponentMatchKind.SPARK_PLUG,
            ),
            PartTemplate(
                key = "filter_trail",
                partName = "Filter Udara",
                category = "Filter",
                specHint = "Saringan Debu • Trail",
                matchKind = ComponentMatchKind.FILTER,
            ),
        )

        MotorcycleBodyType.SPORT -> listOf(
            PartTemplate(
                key = "oli_sport",
                partName = "Oli Mesin Sport (JASO MA2)",
                category = "Oli",
                specHint = "JASO MA2 • Full Synthetic • Sport",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "rantai_sport",
                partName = "Rantai & Gir",
                category = "Rantai & Gir",
                specHint = "O-Ring / Heavy Duty • Sport",
                matchKind = ComponentMatchKind.TRANSMISSION,
            ),
            PartTemplate(
                key = "rem_sport",
                partName = "Kampas Rem Cakram",
                category = "Kampas Rem",
                specHint = "Depan & Belakang • Sport",
                matchKind = ComponentMatchKind.BRAKE,
            ),
            PartTemplate(
                key = "busi_sport",
                partName = "Busi Iridium / Standar",
                category = "Busi",
                specHint = "Pengapian Performa • Sport",
                matchKind = ComponentMatchKind.SPARK_PLUG,
            ),
            PartTemplate(
                key = "filter_sport",
                partName = "Filter Udara & Filter Oli",
                category = "Filter",
                specHint = "Sirkulasi Udara & Pelumas • Sport",
                matchKind = ComponentMatchKind.FILTER,
            ),
        )

        MotorcycleBodyType.SKUTIK -> listOf(
            PartTemplate(
                key = "oli_skutik",
                partName = "Oli Mesin Matic (JASO MB)",
                category = "Oli",
                specHint = "JASO MB • 10W-30 • Skutik",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "oli_gardan_skutik",
                partName = "Oli Gardan Matic",
                category = "Oli",
                specHint = "Gear Oil 120ml • Skutik",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "cvt_skutik",
                partName = "Paket CVT (V-Belt & Roller)",
                category = "CVT / Rantai",
                specHint = "V-Belt, Roller & Grease • Skutik",
                matchKind = ComponentMatchKind.TRANSMISSION,
            ),
            PartTemplate(
                key = "rem_skutik",
                partName = "Kampas Rem Depan & Belakang",
                category = "Kampas Rem",
                specHint = "Cakram & Tromol • Skutik",
                matchKind = ComponentMatchKind.BRAKE,
            ),
            PartTemplate(
                key = "busi_skutik",
                partName = "Busi Matic",
                category = "Busi",
                specHint = "Pengapian Injeksi • Skutik",
                matchKind = ComponentMatchKind.SPARK_PLUG,
            ),
            PartTemplate(
                key = "filter_skutik",
                partName = "Filter Udara",
                category = "Filter",
                specHint = "Elemen Kertas • Skutik",
                matchKind = ComponentMatchKind.FILTER,
            ),
        )

        MotorcycleBodyType.MAXI -> listOf(
            PartTemplate(
                key = "oli_maxi",
                partName = "Oli Mesin Matic / Maxi (JASO MB)",
                category = "Oli",
                specHint = "JASO MB • 10W-40 • Maxi",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "oli_gardan_maxi",
                partName = "Oli Gardan Maxi",
                category = "Oli",
                specHint = "Gear Oil 150ml • Maxi",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "cvt_maxi",
                partName = "V-Belt & Roller CVT",
                category = "CVT / Rantai",
                specHint = "Drive Belt & Roller • Maxi",
                matchKind = ComponentMatchKind.TRANSMISSION,
            ),
            PartTemplate(
                key = "rem_maxi",
                partName = "Kampas Rem Cakram",
                category = "Kampas Rem",
                specHint = "Dual Disc Brake • Maxi",
                matchKind = ComponentMatchKind.BRAKE,
            ),
            PartTemplate(
                key = "busi_maxi",
                partName = "Busi Maxi",
                category = "Busi",
                specHint = "Pengapian Injeksi • Maxi",
                matchKind = ComponentMatchKind.SPARK_PLUG,
            ),
            PartTemplate(
                key = "filter_maxi",
                partName = "Filter Udara",
                category = "Filter",
                specHint = "Elemen Filter Maxi • Maxi",
                matchKind = ComponentMatchKind.FILTER,
            ),
        )

        MotorcycleBodyType.BEBEK -> listOf(
            PartTemplate(
                key = "oli_bebek",
                partName = "Oli Mesin Bebek (JASO MA)",
                category = "Oli",
                specHint = "JASO MA • 10W-30/40 • Bebek",
                matchKind = ComponentMatchKind.OIL,
            ),
            PartTemplate(
                key = "rantai_bebek",
                partName = "Rantai & Gir",
                category = "Rantai & Gir",
                specHint = "Gear Set 428 • Bebek",
                matchKind = ComponentMatchKind.TRANSMISSION,
            ),
            PartTemplate(
                key = "rem_bebek",
                partName = "Kampas Rem",
                category = "Kampas Rem",
                specHint = "Depan & Belakang • Bebek",
                matchKind = ComponentMatchKind.BRAKE,
            ),
            PartTemplate(
                key = "busi_bebek",
                partName = "Busi Bebek",
                category = "Busi",
                specHint = "Pengapian Standar • Bebek",
                matchKind = ComponentMatchKind.SPARK_PLUG,
            ),
            PartTemplate(
                key = "filter_bebek",
                partName = "Filter Udara",
                category = "Filter",
                specHint = "Saringan Udara • Bebek",
                matchKind = ComponentMatchKind.FILTER,
            ),
        )
    }

    private data class IndexedPartRec(
        val orderIndex: Int,
        val rec: SparePartRecommendation,
    )
}
