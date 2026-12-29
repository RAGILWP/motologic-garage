package com.motologic.garage.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceEntryHierarchyTest {

    @Test
    fun `ServiceRecord maps to ManualServiceEntry and overrides formatSummary`() {
        val record = ServiceRecord(
            id = "rec-manual-1",
            vehicleId = "veh-1",
            dateMillis = 1_766_700_000_000L,
            odometerKm = 12_500,
            serviceType = "Ganti Oli Mandiri",
            providerName = "Catat Mandiri",
            isWorkshop = false,
            cost = 65_000L,
            notes = "Pakai oli 10W-30",
            source = ServiceRecordSource.MANUAL,
        )

        val entry: BaseServiceEntry = record.toServiceEntry()
        assertTrue(entry is ManualServiceEntry)
        assertFalse(entry.isVerifiedWorkshopReceipt)
        assertEquals("Catatan Manual", entry.sourceBadgeLabel)
        assertEquals("[Catatan Manual] Ganti Oli Mandiri • Catat Mandiri", entry.formatSummary())
        assertTrue(entry.hasAdditionalDetails())
    }

    @Test
    fun `ServiceRecord maps to WorkshopSyncedServiceEntry with receipt code and verified flag`() {
        val record = ServiceRecord(
            id = "rec-sync-1",
            vehicleId = "veh-1",
            dateMillis = 1_766_800_000_000L,
            odometerKm = 14_000,
            serviceType = "Servis CVT Lengkap",
            providerName = "MotoLogic Workshop Pusat",
            isWorkshop = true,
            cost = 150_000L,
            notes = "",
            source = ServiceRecordSource.WORKSHOP_SYNC,
            externalTransactionId = "ab12cd34-5678-90ef-1234-567890abcdef",
        )

        val entry: BaseServiceEntry = record.toServiceEntry()
        assertTrue(entry is WorkshopSyncedServiceEntry)
        val synced = entry as WorkshopSyncedServiceEntry
        assertTrue(synced.isVerifiedWorkshopReceipt)
        assertEquals("Nota Bengkel", synced.sourceBadgeLabel)
        assertEquals("#AB12CD34", synced.receiptCode)
        assertEquals("[Nota Bengkel #AB12CD34] Servis CVT Lengkap • MotoLogic Workshop Pusat", synced.formatSummary())
        assertTrue(synced.hasAdditionalDetails())
    }
}
