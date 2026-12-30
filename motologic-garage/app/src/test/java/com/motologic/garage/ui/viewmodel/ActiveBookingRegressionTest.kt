package com.motologic.garage.ui.viewmodel

import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.InMemoryGarageRepository
import com.motologic.garage.domain.ActiveBookingStatusPolicy
import com.motologic.garage.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveBookingRegressionTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val rider = AuthUser(
        id = "user-rider-1",
        email = "rider@motologic.id",
        fullName = "Budi Santoso",
        phone = "081234567890",
    )

    @Test
    fun `ActiveBookingStatusPolicy allows only active unpaid statuses case-insensitively`() {
        // Status berjalan tanpa transaction_id -> aktif
        assertTrue(ActiveBookingStatusPolicy.isActive("pending", null))
        assertTrue(ActiveBookingStatusPolicy.isActive("queued", null))
        assertTrue(ActiveBookingStatusPolicy.isActive("CONFIRMED", null))
        assertTrue(ActiveBookingStatusPolicy.isActive("In_Progress", null))

        // Status selesai / batal -> tidak aktif
        assertFalse(ActiveBookingStatusPolicy.isActive("done", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("DONE", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("completed", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("Completed", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("finished", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("cancelled", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("canceled", null))
        assertFalse(ActiveBookingStatusPolicy.isActive("rejected", null))

        // Jika sudah memiliki transaction_id (sudah dibayar di Kasir) -> selalu tidak aktif
        assertFalse(ActiveBookingStatusPolicy.isActive("queued", "tx-12345"))
        assertFalse(ActiveBookingStatusPolicy.isActive("in_progress", "tx-99999"))
    }

    @Test
    fun `done completed or paid bookings never appear as activeBookingForSelectedVehicle`() = runTest {
        val repo = InMemoryGarageRepository()
        repo.setRemoteBookings(
            mapOf(
                "veh-vario-160" to ActiveBooking(
                    id = "wo-done",
                    vehicleId = "veh-vario-160",
                    workshopName = "MotoLogic Workshop Pusat",
                    serviceSummary = "Ganti Oli Mesin",
                    estimatedCost = 65_000L,
                    status = "done",
                ),
                "veh-nmax-155" to ActiveBooking(
                    id = "wo-completed",
                    vehicleId = "veh-nmax-155",
                    workshopName = "MotoLogic Workshop Pusat",
                    serviceSummary = "Servis CVT",
                    estimatedCost = 95_000L,
                    status = "completed",
                ),
            )
        )

        val vm = GarageViewModel(repo)
        vm.loadForUser(rider)
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)

        vm.selectVehicle("veh-nmax-155")
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)

        // Kasus status masih in_progress tapi transaction_id sudah terisi
        repo.setRemoteBookings(
            mapOf(
                "veh-nmax-155" to ActiveBooking(
                    id = "wo-paid",
                    vehicleId = "veh-nmax-155",
                    workshopName = "MotoLogic Workshop Pusat",
                    serviceSummary = "Servis CVT",
                    estimatedCost = 95_000L,
                    status = "in_progress",
                    transactionId = "tx-paid-01",
                )
            )
        )
        vm.refreshAllData()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)
    }

    @Test
    fun `refreshAllData and silent resume refresh clear stale activeBooking when server returns empty`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(rider)
        advanceUntilIdle()

        // 1. User membuat booking -> banner aktif tampil
        val workshop = vm.uiState.value.workshops.first()
        vm.openBookingSheet(workshop)
        vm.toggleServicePackage("pkg_oli")
        vm.submitBooking()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.activeBookingForSelectedVehicle)

        // 2. Di sisi Bengkel (motologic-android), WO ditandai selesai ("done") -> server tidak lagi punya booking aktif
        repo.clearRemoteBookings()

        // 3. Saat user kembali ke aplikasi (ON_RESUME silent refresh), banner otomatis hilang (null)
        vm.refreshActiveBookingsSilently()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)

        // 4. Ulangi skenario yang sama dengan full pull-to-refresh (refreshAllData)
        vm.openBookingSheet(workshop)
        vm.toggleServicePackage("pkg_rem")
        vm.submitBooking()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.activeBookingForSelectedVehicle)

        repo.clearRemoteBookings()
        vm.refreshAllData()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)
    }

    @Test
    fun `syncWorkshopReceipts also clears stale activeBooking once work order is finished`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(rider)
        advanceUntilIdle()

        val workshop = vm.uiState.value.workshops.first()
        vm.openBookingSheet(workshop)
        vm.toggleServicePackage("pkg_oli")
        vm.submitBooking()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.activeBookingForSelectedVehicle)

        // Bengkel menyelesaikan WO lalu user mengetuk "Sinkronkan Nota Bengkel"
        repo.clearRemoteBookings()
        vm.syncWorkshopReceipts()
        advanceUntilIdle()

        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)
    }
}
