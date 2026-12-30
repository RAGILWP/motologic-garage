package com.motologic.garage.domain

import com.motologic.garage.data.model.VehicleBodyType

/**
 * 5 kategori bodi motor populer Indonesia untuk visualisasi Blueprint 2.5D
 * dan pemetaan posisi titik hotspot komponen yang akurat.
 */
enum class MotorcycleBodyType(
    val displayLabel: String,
    val blueprintCode: String,
) {
    SKUTIK("Skutik", "SKT-01"),
    MAXI("Maxi", "MXI-02"),
    BEBEK("Bebek", "UBN-03"),
    SPORT("Sport", "SPT-04"),
    TRAIL("Trail", "TRL-05");

    val label: String
        get() = displayLabel
}

private val trailKeywords = listOf(
    "klx",
    "crf",
    "wr155",
    "wr 155",
    "d-tracker",
    "dtracker",
    "d tracker",
    "crosser",
    "trail",
)

private val maxiKeywords = listOf(
    "nmax",
    "n-max",
    "pcx",
    "adv",
    "aerox",
    "lexi",
    "xmax",
    "x-max",
    "stylo 160",
    "stylo160",
    "stylo",
)

private val sportKeywords = listOf(
    "vixion",
    "v-ixion",
    "cb150",
    "cb 150",
    "cbr",
    "r15",
    "r25",
    "ninja",
    "gsx",
    "mt-15",
    "mt15",
    "mt 15",
    "xsr",
    "satria",
)

private val bebekKeywords = listOf(
    "supra",
    "revo",
    "vega",
    "jupiter",
    "mx king",
    "mxking",
    "mx-king",
    "smash",
    "blade",
    "karisma",
)

private val skutikKeywords = listOf(
    "beat",
    "vario",
    "scoopy",
    "genio",
    "mio",
    "fazzio",
    "filano",
    "gear",
)

/**
 * Fungsi murni untuk mendeteksi kategori bodi motor berdasarkan merk & model populer Indonesia.
 */
fun detectMotorcycleBodyType(
    brand: String,
    model: String,
): MotorcycleBodyType {
    val combined = "$brand $model"
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .trim()

    if (combined.isBlank()) return MotorcycleBodyType.SKUTIK

    val compact = combined.replace(Regex("[^a-z0-9]"), "")

    fun matchesAny(keywords: List<String>): Boolean = keywords.any { keyword ->
        val normalizedKeyword = keyword.lowercase()
        val compactKeyword = normalizedKeyword.replace(Regex("[^a-z0-9]"), "")
        combined.contains(normalizedKeyword) || compact.contains(compactKeyword)
    }

    return when {
        matchesAny(trailKeywords) -> MotorcycleBodyType.TRAIL
        matchesAny(maxiKeywords) -> MotorcycleBodyType.MAXI
        matchesAny(sportKeywords) -> MotorcycleBodyType.SPORT
        matchesAny(bebekKeywords) -> MotorcycleBodyType.BEBEK
        matchesAny(skutikKeywords) -> MotorcycleBodyType.SKUTIK
        else -> MotorcycleBodyType.SKUTIK
    }
}

fun VehicleBodyType.toMotorcycleBodyType(): MotorcycleBodyType = when (this) {
    VehicleBodyType.MATIC_COMPACT -> MotorcycleBodyType.SKUTIK
    VehicleBodyType.MATIC_MAXI -> MotorcycleBodyType.MAXI
    VehicleBodyType.UNDERBONE -> MotorcycleBodyType.BEBEK
    VehicleBodyType.SPORT -> MotorcycleBodyType.SPORT
    VehicleBodyType.TRAIL -> MotorcycleBodyType.TRAIL
}
