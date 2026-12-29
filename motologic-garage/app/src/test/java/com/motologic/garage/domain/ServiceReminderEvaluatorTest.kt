package com.motologic.garage.domain

import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceReminderEvaluatorTest {

    private val fixedNowMillis = 1_766_900_000_000L
    private val dayMs = 86_400_000L

    private val vario = Vehicle(
        id = "veh-1",
        brand = "Honda",
        model = "Vario 160",
        plateNumber = "AB 2050 GG",
        bodyType = VehicleBodyType.MATIC_COMPACT,
        odometerKm = 16_480,
    )

    @Test
    fun `detects components at or below threshold sorted by lowest health first`() {
        val components = listOf(
            // Oli Mesin: sisa 160 km dari 2.000 km -> 8% (masuk ambang 30%)
            VehicleComponent(
                id = "c-oli",
                vehicleId = vario.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 14_640,
                lastServiceDateMillis = fixedNowMillis - 20 * dayMs,
                intervalKm = 2_000,
                intervalMonths = 2,
            ),
            // Kampas Rem: sisa 2.500 km dari 10.000 km -> 25% (masuk ambang 30%)
            VehicleComponent(
                id = "c-rem",
                vehicleId = vario.id,
                name = "Kampas Rem",
                category = "pengereman",
                lastServiceKm = 8_980,
                lastServiceDateMillis = fixedNowMillis - 40 * dayMs,
                intervalKm = 10_000,
                intervalMonths = 6,
            ),
            // Aki: sisa 16.000 km dari 20.000 km -> 80% (aman, tidak masuk)
            VehicleComponent(
                id = "c-aki",
                vehicleId = vario.id,
                name = "Aki",
                category = "kelistrikan",
                lastServiceKm = 12_480,
                lastServiceDateMillis = fixedNowMillis - 30 * dayMs,
                intervalKm = 20_000,
                intervalMonths = 12,
            ),
        )

        val summary = ServiceReminderEvaluator.evaluate(
            vehicles = listOf(vario),
            components = components,
            thresholdPercent = 30,
            nowMillis = fixedNowMillis,
        )

        assertTrue(summary.hasDueComponents)
        assertEquals(2, summary.dueItems.size)
        assertEquals("Oli Mesin", summary.dueItems[0].componentName)
        assertEquals(8, summary.dueItems[0].healthPercent)
        assertEquals("Kampas Rem", summary.dueItems[1].componentName)
        assertEquals(25, summary.dueItems[1].healthPercent)
        assertTrue(summary.notificationTitle.contains("2 Komponen"))
        assertTrue(summary.notificationBody.contains("AB 2050 GG"))
    }

    @Test
    fun `returns no due components when all parts are healthy above threshold`() {
        val healthyComponents = listOf(
            VehicleComponent(
                id = "c-oli-ok",
                vehicleId = vario.id,
                name = "Oli Mesin",
                category = "pelumas",
                lastServiceKm = 16_000, // sisa 1.520 km = 76%
                lastServiceDateMillis = fixedNowMillis - 5 * dayMs,
                intervalKm = 2_000,
                intervalMonths = 2,
            ),
            VehicleComponent(
                id = "c-cvt-ok",
                vehicleId = vario.id,
                name = "Servis CVT",
                category = "transmisi",
                lastServiceKm = 15_000, // sisa 6.520 km = 82%
                lastServiceDateMillis = fixedNowMillis - 10 * dayMs,
                intervalKm = 8_000,
                intervalMonths = 6,
            ),
        )

        val summary = ServiceReminderEvaluator.evaluate(
            vehicles = listOf(vario),
            components = healthyComponents,
            thresholdPercent = 30,
            nowMillis = fixedNowMillis,
        )

        assertFalse(summary.hasDueComponents)
        assertTrue(summary.dueItems.isEmpty())
        assertTrue(summary.notificationBody.contains("30%"))
    }

    @Test
    fun `handles empty vehicle and component lists gracefully`() {
        val emptySummary = ServiceReminderEvaluator.evaluate(
            vehicles = emptyList(),
            components = emptyList(),
            thresholdPercent = 30,
            nowMillis = fixedNowMillis,
        )
        assertFalse(emptySummary.hasDueComponents)
        assertTrue(emptySummary.dueItems.isEmpty())

        val noComponentsSummary = ServiceReminderEvaluator.evaluate(
            vehicles = listOf(vario),
            components = emptyList(),
            thresholdPercent = 20,
            nowMillis = fixedNowMillis,
        )
        assertFalse(noComponentsSummary.hasDueComponents)
        assertEquals(20, noComponentsSummary.thresholdPercent)
    }

    @Test
    fun `uses single component title when exactly one component is due`() {
        val singleDue = listOf(
            VehicleComponent(
                id = "c-busi",
                vehicleId = vario.id,
                name = "Busi",
                category = "pengapian",
                lastServiceKm = 8_000, // terlewat 480 km -> 0%
                lastServiceDateMillis = fixedNowMillis - 100 * dayMs,
                intervalKm = 8_000,
                intervalMonths = 6,
            ),
        )

        val summary = ServiceReminderEvaluator.evaluate(
            vehicles = listOf(vario),
            components = singleDue,
            thresholdPercent = 15,
            nowMillis = fixedNowMillis,
        )

        assertTrue(summary.hasDueComponents)
        assertEquals(1, summary.dueItems.size)
        assertEquals("Waktunya Servis Busi", summary.notificationTitle)
        assertTrue(summary.notificationBody.contains("terlewat 480 km"))
    }
}
