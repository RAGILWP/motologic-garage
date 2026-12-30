package com.motologic.garage.domain

import com.motologic.garage.data.local.toDomain
import com.motologic.garage.data.local.toEntity
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.RiderWorkOrderDetailDto
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopNameRefDto
import com.motologic.garage.data.model.WorkshopSyncedServiceEntry
import com.motologic.garage.data.model.WorkshopTransactionItemDto
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.model.toServiceEntry
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.InMemoryGarageRepository
import com.motologic.garage.ui.viewmodel.GarageViewModel
import com.motologic.garage.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkshopSyncAndMatcherTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val rider = AuthUser(
        id = "user-rider-1",
        email = "rider@motologic.id",
        fullName = "Budi Santoso",
        phone = "081234567890",
    )

    private val sampleComponents = listOf(
        VehicleComponent("c-oli", "veh-1", "Oli Mesin", "pelumas", 10_000, 1_760_000_000_000L, 2_000, 2),
        VehicleComponent("c-rem", "veh-1", "Kampas Rem", "pengereman", 8_000, 1_760_000_000_000L, 10_000, 6),
        VehicleComponent("c-cvt", "veh-1", "Servis CVT", "transmisi", 9_000, 1_760_000_000_000L, 8_000, 6),
        VehicleComponent("c-aki", "veh-1", "Aki", "kelistrikan", 5_000, 1_760_000_000_000L, 20_000, 12),
        VehicleComponent("c-ban", "veh-1", "Ban Depan & Belakang", "ban", 5_000, 1_760_000_000_000L, 15_000, 12),
    )

    @Test
    fun `matchComponentsForServiceItems maps generic and specific workshop items accurately`() {
        val fromSmallService = matchComponentsForServiceItems(
            itemNames = listOf("Service kecil"),
            existingComponents = sampleComponents,
        )
        assertEquals(listOf("Oli Mesin"), fromSmallService.map { it.name })

        val fromMultiItems = matchComponentsForServiceItems(
            itemNames = listOf("Ganti Oli Mesin MPX2", "Kampas Rem Depan", "Servis CVT & Roller", "Aki GS", "Ban Tubeless"),
            existingComponents = sampleComponents,
        )
        assertEquals(
            setOf("Oli Mesin", "Kampas Rem", "Servis CVT", "Aki", "Ban Depan & Belakang"),
            fromMultiItems.map { it.name }.toSet(),
        )
    }

    @Test
    fun `shouldResetComponentFromReceipt protects newer component service dates from older receipts`() {
        val newerComp = sampleComponents.first().copy(
            lastServiceKm = 16_000,
            lastServiceDateMillis = 1_767_000_000_000L,
        )

        // Nota lebih lama -> tidak boleh menimpa
        assertFalse(
            WorkshopComponentMatcher.shouldResetComponentFromReceipt(
                component = newerComp,
                receiptServiceDateMillis = 1_766_000_000_000L,
            )
        )
        // Nota lebih baru -> boleh reset
        assertTrue(
            WorkshopComponentMatcher.shouldResetComponentFromReceipt(
                component = newerComp,
                receiptServiceDateMillis = 1_767_500_000_000L,
            )
        )
        // Odometer tidak boleh mundur
        assertEquals(16_000, WorkshopComponentMatcher.computeUpdatedLastServiceKm(newerComp, 15_000))
        assertEquals(17_200, WorkshopComponentMatcher.computeUpdatedLastServiceKm(newerComp, 17_200))
    }

    @Test
    fun `ServiceRecordEntity and ServiceEntry preserve complaint mechanicNotes and mechanicName`() {
        val record = ServiceRecord(
            id = "rec-wo-1",
            vehicleId = "veh-1",
            dateMillis = 1_766_800_000_000L,
            odometerKm = 16_480,
            serviceType = "Service kecil",
            providerName = "MotoLogic Workshop Pusat",
            isWorkshop = true,
            cost = 85_000L,
            notes = "Service kecil (1x)",
            source = ServiceRecordSource.WORKSHOP_SYNC,
            externalTransactionId = "6cc234c5-1111-2222-3333-444455556666",
            complaint = "Tarikan agak berat di pagi hari",
            mechanicNotes = "Ganti oli berikutnya di 18.500 km, cek kampas rem depan",
            mechanicName = "Andi Mekanik",
        )

        val roundTripped = record.toEntity().toDomain()
        assertEquals(record, roundTripped)

        val entry = roundTripped.toServiceEntry() as WorkshopSyncedServiceEntry
        assertEquals("#6CC234C5", entry.receiptCode)
        assertEquals("Tarikan agak berat di pagi hari", entry.complaint)
        assertEquals("Ganti oli berikutnya di 18.500 km, cek kampas rem depan", entry.mechanicNotes)
        assertEquals("Andi Mekanik", entry.mechanicName)
    }

    @Test
    fun `syncWorkshopReceipts auto-resets matched component and backfills mechanic details on existing receipt`() = runTest {
        val nowMillis = 1_767_000_000_000L
        val repo = InMemoryGarageRepository(nowMillis = nowMillis)

        // Transaksi 1: baru disinkronkan pertama kali TANPA detail WO (simulasi sebelum migrasi RPC)
        val txId = "6cc234c5-1234-5678-90ab-cdef12345678"
        repo.seedWorkshopTransactions(
            listOf(
                WorkshopTransactionSyncDto(
                    id = txId,
                    createdAt = "2027-01-10T10:00:00.000Z", // lebih baru dari lastServiceDate komponen
                    nopol = "AB 2050 GG",
                    totalAmount = 75_000.0,
                    status = "completed",
                    workshop = WorkshopNameRefDto("MotoLogic Workshop Pusat"),
                    items = listOf(
                        WorkshopTransactionItemDto(snapshotName = "Service kecil", snapshotPrice = 75_000.0, quantity = 1),
                    ),
                ),
            )
        )

        val vm = GarageViewModel(repo)
        vm.loadForUser(rider)
        advanceUntilIdle()

        // Sebelum sync, Oli Mesin pada Honda Vario 160 berada di status KRITIS (8%)
        val oliBefore = vm.uiState.value.componentReports.first { it.component.name == "Oli Mesin" }
        assertEquals(ComponentHealthStatus.KRITIS, oliBefore.status)

        // Sync 1 -> nota baru masuk & Oli Mesin otomatis di-reset ke 100% (AMAN)
        vm.syncWorkshopReceipts()
        advanceUntilIdle()

        val oliAfter = vm.uiState.value.componentReports.first { it.component.name == "Oli Mesin" }
        assertEquals(ComponentHealthStatus.AMAN, oliAfter.status)
        assertEquals(100, oliAfter.healthPercent)

        val syncedBeforeBackfill = vm.uiState.value.serviceRecords.first { it.externalTransactionId == txId }
        assertNull(syncedBeforeBackfill.mechanicNotes)
        assertNull(syncedBeforeBackfill.mechanicName)

        // Sekarang RPC detail Work Order tersedia di server -> Sync 2 melakukan BACKFILL tanpa duplikasi
        val countAfterFirstSync = vm.uiState.value.serviceRecords.size
        repo.seedWorkOrderDetails(
            listOf(
                RiderWorkOrderDetailDto(
                    transactionId = txId,
                    complaint = "Mesin agak kasar & jadwal servis rutin",
                    mechanicNotes = "Oli diganti, disarankan cek CVT 2.000 km lagi",
                    mechanicName = "Pak Joko",
                )
            )
        )

        vm.syncWorkshopReceipts()
        advanceUntilIdle()

        assertEquals(countAfterFirstSync, vm.uiState.value.serviceRecords.size)
        val backfilled = vm.uiState.value.serviceRecords.first { it.externalTransactionId == txId }
        assertEquals("Mesin agak kasar & jadwal servis rutin", backfilled.complaint)
        assertEquals("Oli diganti, disarankan cek CVT 2.000 km lagi", backfilled.mechanicNotes)
        assertEquals("Pak Joko", backfilled.mechanicName)
        assertTrue(requireNotNull(vm.uiState.value.feedbackMessage).contains("Detail mekanik"))
    }
}
