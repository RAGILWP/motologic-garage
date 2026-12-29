package com.motologic.garage.data.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Parser & formatter ISO-8601 UTC yang kompatibel sejak Android API 24 (minSdk = 24)
 * tanpa memerlukan core library desugaring.
 */
object IsoTimestampParser {

    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")
    private val fractionalRegex = Regex("\\.(\\d+)")
    private val colonOffsetRegex = Regex("([+-]\\d{2}):(\\d{2})$")

    fun formatIsoUtc(millis: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = utcZone
        }
        return formatter.format(Date(millis))
    }

    fun parseToMillis(raw: String?, fallbackMillis: Long = System.currentTimeMillis()): Long {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return fallbackMillis

        // Normalisasi pecahan detik PostgreSQL (mis. .123456 -> .123) dan zona waktu (+00:00 -> +0000)
        val normalizedFraction = fractionalRegex.replace(trimmed) { match ->
            val digits = match.groupValues[1]
            val millis = digits.take(3).padEnd(3, '0')
            ".$millis"
        }
        val normalized = when {
            normalizedFraction.endsWith("Z", ignoreCase = true) ->
                normalizedFraction.dropLast(1) + "+0000"
            colonOffsetRegex.containsMatchIn(normalizedFraction) ->
                colonOffsetRegex.replace(normalizedFraction, "$1$2")
            else -> normalizedFraction
        }

        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd",
        )

        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = utcZone
                }.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }

        return fallbackMillis
    }
}
