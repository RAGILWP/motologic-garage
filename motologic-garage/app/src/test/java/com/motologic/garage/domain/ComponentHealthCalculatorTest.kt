package com.motologic.garage.domain

import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.QueueStatus
import com.motologic.garage.data.model.VehicleComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentHealthCalculatorTest {

    private val dayMs = 86_400_000L
    private val now = 1_750_000_000_000L

    @Test
    fun `evaluate returns AMAN when health percent exceeds 30 percent`() {
        val oli = VehicleComponent(
            id = "c-1",
            vehicleId = "v-1",
            name = "Oli Mesin",
            category = "pelumas",
            lastServiceKm = 10_000,
            lastServiceDateMillis = now - 10 * dayMs, // ~83% month health
            intervalKm = 2_000,
            intervalMonths = 2,
        )

        val report = ComponentHealthCalculator.evaluate(
            component = oli,
            currentOdometerKm = 10_800, // sisa 1.200 km -> 60%
            nowMillis = now,
        )

        assertEquals(60, report.healthPercent)
        assertEquals(1_200, report.remainingKm)
        assertEquals(ComponentHealthStatus.AMAN, report.status)
        assertFalse(report.isOverdue)
    }

    @Test
    fun `evaluate returns SEGERA when health percent is between 15 and 30 percent`() {
        val rem = VehicleComponent(
            id = "c-2",
            vehicleId = "v-1",
            name = "Kampas Rem",
            category = "pengereman",
            lastServiceKm = 10_000,
            lastServiceDateMillis = now - 30 * dayMs,
            intervalKm = 10_000,
            intervalMonths = 6,
        )

        val report = ComponentHealthCalculator.evaluate(
            component = rem,
            currentOdometerKm = 17_800, // sisa 2.200 km -> 22%
            nowMillis = now,
        )

        assertEquals(22, report.healthPercent)
        assertEquals(ComponentHealthStatus.SEGERA, report.status)
        assertFalse(report.isOverdue)
    }

    @Test
    fun `evaluate returns KRITIS when health percent is below 15 percent or overdue`() {
        val oli = VehicleComponent(
            id = "c-3",
            vehicleId = "v-1",
            name = "Oli Mesin",
            category = "pelumas",
            lastServiceKm = 10_000,
            lastServiceDateMillis = now - 20 * dayMs,
            intervalKm = 2_000,
            intervalMonths = 2,
        )

        // Sisa 200 km = 10% (< 15%) -> KRITIS
        val lowReport = ComponentHealthCalculator.evaluate(oli, currentOdometerKm = 11_800, nowMillis = now)
        assertEquals(10, lowReport.healthPercent)
        assertEquals(ComponentHealthStatus.KRITIS, lowReport.status)
        assertFalse(lowReport.isOverdue)

        // Lewat 300 km -> 0%, overdue, KRITIS
        val overdueReport = ComponentHealthCalculator.evaluate(oli, currentOdometerKm = 12_300, nowMillis = now)
        assertEquals(0, overdueReport.healthPercent)
        assertEquals(-300, overdueReport.remainingKm)
        assertEquals(ComponentHealthStatus.KRITIS, overdueReport.status)
        assertTrue(overdueReport.isOverdue)
    }

    @Test
    fun `evaluate uses worst factor when month age is worse than KM`() {
        val aki = VehicleComponent(
            id = "c-4",
            vehicleId = "v-1",
            name = "Aki",
            category = "kelistrikan",
            lastServiceKm = 5_000,
            lastServiceDateMillis = now - 330 * dayMs, // 330/360 hari -> ~8% sisa
            intervalKm = 20_000,
            intervalMonths = 12,
        )

        val report = ComponentHealthCalculator.evaluate(
            component = aki,
            currentOdometerKm = 6_000, // KM masih 95%
            nowMillis = now,
        )

        assertEquals(8, report.healthPercent)
        assertEquals(ComponentHealthStatus.KRITIS, report.status)
    }

    @Test
    fun `calculateBookingEstimate and resolveQueueStatus work accurately`() {
        val estimate = ComponentHealthCalculator.calculateBookingEstimate(
            selectedPackageIds = setOf("pkg_oli", "pkg_cvt"),
            customNotes = "Cek lampu rem",
        )

        assertEquals(2, estimate.selectedCount)
        assertEquals(160_000L, estimate.totalEstimatedCost)
        assertEquals(65, estimate.totalEstimatedMinutes)
        assertTrue(estimate.summaryText.contains("Ganti Oli Mesin"))
        assertTrue(estimate.summaryText.contains("Cek lampu rem"))

        assertEquals(QueueStatus.SEPI, ComponentHealthCalculator.resolveQueueStatus(2))
        assertEquals(QueueStatus.SEDANG, ComponentHealthCalculator.resolveQueueStatus(4))
        assertEquals(QueueStatus.RAMAI, ComponentHealthCalculator.resolveQueueStatus(6))
    }
}
