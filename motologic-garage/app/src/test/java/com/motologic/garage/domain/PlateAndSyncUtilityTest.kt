package com.motologic.garage.domain

import com.motologic.garage.data.util.ErrorMessageMapper
import com.motologic.garage.data.util.IsoTimestampParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateAndSyncUtilityTest {

    @Test
    fun `plate number compactKey and isSamePlate ignore spaces, hyphens, and letter case`() {
        assertEquals("AB2050GG", PlateNumberFormatter.compactKey("ab 2050 gg"))
        assertEquals("B4192KMR", PlateNumberFormatter.compactKey("B-4192  kmr"))

        assertTrue(PlateNumberFormatter.isSamePlate("AB 2050 GG", "ab2050gg"))
        assertTrue(PlateNumberFormatter.isSamePlate("B  4192 KMR", "b-4192-kmr"))
        assertFalse(PlateNumberFormatter.isSamePlate("AB 2050 GG", "AB 2051 GG"))
        assertFalse(PlateNumberFormatter.isSamePlate("", "   "))
    }

    @Test
    fun `iso timestamp parser formats and parses PostgreSQL microseconds and offsets safely`() {
        val fixedMillis = 1_766_700_000_000L
        val iso = IsoTimestampParser.formatIsoUtc(fixedMillis)
        assertTrue(iso.endsWith("Z"))
        assertEquals(fixedMillis, IsoTimestampParser.parseToMillis(iso, fallbackMillis = 0L))

        val microParsed = IsoTimestampParser.parseToMillis(
            raw = "2026-12-20T09:30:00.123456+00:00",
            fallbackMillis = -1L,
        )
        assertTrue(microParsed > 0L)

        val dateOnlyParsed = IsoTimestampParser.parseToMillis(
            raw = "2026-12-20",
            fallbackMillis = -1L,
        )
        assertTrue(dateOnlyParsed > 0L)
    }

    @Test
    fun `error message mapper translates RLS and missing table errors into friendly Indonesian messages`() {
        val rlsMsg = ErrorMessageMapper.map(
            error = IllegalStateException("new row violates row-level security policy for table garage_vehicles"),
            fallback = "Gagal.",
        )
        assertTrue(rlsMsg.contains("keamanan server", ignoreCase = true))

        val missingTableMsg = ErrorMessageMapper.map(
            error = IllegalStateException("relation \"public.garage_vehicles\" does not exist"),
            fallback = "Gagal.",
        )
        assertTrue(missingTableMsg.contains("supabase_garage_schema.sql"))
    }
}
