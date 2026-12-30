package com.motologic.garage.domain

import com.motologic.garage.data.model.VehicleComponent

/**
 * Pencocokan murni item nota bengkel -> komponen kesehatan motor di MotoLogic Garage,
 * dilengkapi proteksi tanggal & odometer agar nota lama tidak menimpa data servis terbaru.
 */
object WorkshopComponentMatcher {

    private val oilKeywords = listOf(
        "ganti oli",
        "oli",
        "oil",
        "service kecil",
        "servis kecil",
        "servis ringan",
        "service ringan",
        "service rutin",
        "servis rutin",
        "servis berkala",
        "service berkala",
        "tune up",
        "tune-up",
        "tuneup",
        "pelumas",
    )

    private val brakeKeywords = listOf(
        "kampas rem",
        "rem",
        "brake",
        "disc pad",
        "brake pad",
        "minyak rem",
    )

    private val transmissionKeywords = listOf(
        "cvt",
        "v-belt",
        "vbelt",
        "v belt",
        "roller",
        "rantai",
        "gir",
        "gear set",
        "gearset",
        "pulley",
    )

    private val airFilterKeywords = listOf(
        "filter udara",
        "air filter",
        "saringan udara",
    )

    private val batteryKeywords = listOf(
        "aki",
        "accu",
        "battery",
        "baterai",
    )

    private val sparkPlugKeywords = listOf(
        "busi",
        "spark plug",
        "sparkplug",
    )

    private val tireKeywords = listOf(
        "ban",
        "tire",
        "tyre",
    )

    fun matchComponentsForServiceItems(
        itemNames: List<String>,
        existingComponents: List<VehicleComponent>,
    ): List<VehicleComponent> {
        if (itemNames.isEmpty() || existingComponents.isEmpty()) return emptyList()

        val normalizedItems = itemNames
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
        if (normalizedItems.isEmpty()) return emptyList()

        fun anyItemMatches(keywords: List<String>): Boolean =
            normalizedItems.any { item -> keywords.any { kw -> item.contains(kw) } }

        val matchOil = anyItemMatches(oilKeywords)
        val matchBrake = anyItemMatches(brakeKeywords)
        val matchTransmission = anyItemMatches(transmissionKeywords)
        val matchAirFilter = anyItemMatches(airFilterKeywords)
        val matchBattery = anyItemMatches(batteryKeywords)
        val matchSparkPlug = anyItemMatches(sparkPlugKeywords)
        val matchTire = anyItemMatches(tireKeywords)

        return existingComponents.filter { component ->
            val cat = component.category.trim().lowercase()
            val name = component.name.trim().lowercase()

            when {
                matchOil && (cat == "pelumas" || name.contains("oli") || name.contains("servis berkala")) -> true
                matchBrake && (cat == "pengereman" || name.contains("rem")) -> true
                matchTransmission && (cat == "transmisi" || name.contains("cvt") || name.contains("rantai") || name.contains("gir")) -> true
                matchAirFilter && (cat == "udara" || name.contains("filter")) -> true
                matchBattery && (cat == "kelistrikan" || name.contains("aki") || name.contains("baterai")) -> true
                matchSparkPlug && (cat == "pengapian" || name.contains("busi")) -> true
                matchTire && (cat == "ban" || name.contains("ban")) -> true
                else -> false
            }
        }.distinctBy { it.id }
    }

    /**
     * Hanya izinkan auto-reset jika tanggal servis pada nota lebih baru dari
     * tanggal servis terakhir komponen agar nota lama tidak menimpa data terbaru.
     */
    fun shouldResetComponentFromReceipt(
        component: VehicleComponent,
        receiptServiceDateMillis: Long,
    ): Boolean = receiptServiceDateMillis > component.lastServiceDateMillis

    /**
     * Gunakan odometer servis bila >= odometer servis terakhir komponen (tidak pernah mundur).
     */
    fun computeUpdatedLastServiceKm(
        component: VehicleComponent,
        recordedOdometerKm: Int,
    ): Int = maxOf(component.lastServiceKm, recordedOdometerKm.coerceAtLeast(0))
}

fun matchComponentsForServiceItems(
    itemNames: List<String>,
    existingComponents: List<VehicleComponent>,
): List<VehicleComponent> =
    WorkshopComponentMatcher.matchComponentsForServiceItems(itemNames, existingComponents)
