package com.motologic.garage.ui.viewmodel

import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.WorkshopNameRefDto
import com.motologic.garage.data.model.WorkshopTransactionItemDto
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.InMemoryGarageRepository
import com.motologic.garage.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class GarageViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sampleUser = AuthUser(
        id = "user-rider-1",
        email = "rider@motologic.id",
        fullName = "Budi Santoso",
        phone = "081234567890",
    )

    @Test
    fun `loadForUser fetches vehicles before routing and allows switching active vehicle`() = runTest {
        val vm = GarageViewModel(InMemoryGarageRepository())
        assertFalse(vm.uiState.value.hasLoadedInitialVehicles)

        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val initial = vm.uiState.value
        assertTrue(initial.hasLoadedInitialVehicles)
        assertEquals(sampleUser.id, initial.loadedUserId)
        assertEquals(2, initial.vehicles.size)
        assertEquals("Honda Vario 160", initial.selectedVehicle?.fullName)
        assertEquals(VehicleBodyType.MATIC_COMPACT, initial.selectedVehicle?.bodyType)
        assertEquals(6, initial.componentReports.size)

        vm.selectVehicle("veh-nmax-155")
        advanceUntilIdle()

        val switched = vm.uiState.value
        assertEquals("Yamaha NMAX 155", switched.selectedVehicle?.fullName)
        assertEquals(VehicleBodyType.MATIC_MAXI, switched.selectedVehicle?.bodyType)
        assertEquals(9_200, switched.selectedVehicle?.odometerKm)
    }

    @Test
    fun `loadForUser network error sets initialLoadError without falsely marking empty vehicles loaded`() = runTest {
        val repo = InMemoryGarageRepository()
        repo.failNextLoadError = UnknownHostException("offline")
        val vm = GarageViewModel(repo)

        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.hasLoadedInitialVehicles)
        val loadError = requireNotNull(vm.uiState.value.initialLoadError)
        assertTrue(loadError.contains("koneksi internet", ignoreCase = true))

        // Retry sukses
        vm.loadForUser(sampleUser, forceReload = true)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.hasLoadedInitialVehicles)
        assertNull(vm.uiState.value.initialLoadError)
        assertEquals(2, vm.uiState.value.vehicles.size)
    }

    @Test
    fun `updateOdometer rejects lower value and recalculates component health when increased`() = runTest {
        val vm = GarageViewModel(InMemoryGarageRepository())
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        vm.selectVehicle("veh-nmax-155")
        advanceUntilIdle()

        vm.openUpdateKmDialog()
        vm.updateKmInput("9000")
        vm.submitUpdateKm()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.updateKmError)
        assertEquals(9_200, vm.uiState.value.selectedVehicle?.odometerKm)

        // Naikkan ke 9.850 km -> Oli Mesin sisa 150 km = 8% (KRITIS)
        vm.updateKmInput("9850")
        vm.submitUpdateKm()
        advanceUntilIdle()

        assertNull(vm.uiState.value.updateKmError)
        assertEquals(9_850, vm.uiState.value.selectedVehicle?.odometerKm)
        val oliReport = vm.uiState.value.componentReports.first { it.component.name == "Oli Mesin" }
        assertEquals(ComponentHealthStatus.KRITIS, oliReport.status)
        assertEquals(8, oliReport.healthPercent)
    }

    @Test
    fun `confirmResetComponentService resets component to 100 percent and appends service record`() = runTest {
        val vm = GarageViewModel(InMemoryGarageRepository())
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val initialHistoryCount = vm.uiState.value.serviceRecords.size
        val oliBefore = vm.uiState.value.componentReports.first { it.component.name == "Oli Mesin" }
        assertEquals(ComponentHealthStatus.KRITIS, oliBefore.status)

        vm.openComponentDetailSheet(oliBefore.component.id)
        vm.updateResetProviderInput("MotoLogic Workshop Pusat")
        vm.updateResetCostInput("70000")
        vm.updateResetNotesInput("Ganti oli SPX2")
        vm.confirmResetComponentService()
        advanceUntilIdle()

        val oliAfter = vm.uiState.value.componentReports.first { it.component.name == "Oli Mesin" }
        assertEquals(100, oliAfter.healthPercent)
        assertEquals(ComponentHealthStatus.AMAN, oliAfter.status)
        assertEquals(initialHistoryCount + 1, vm.uiState.value.serviceRecords.size)
        assertEquals(70_000L, vm.uiState.value.serviceRecords.first().cost)
        assertTrue(vm.uiState.value.serviceRecords.first().isWorkshop)
    }

    @Test
    fun `addVehicle creates new motorcycle with 6 default healthy components`() = runTest {
        val vm = GarageViewModel(InMemoryGarageRepository())
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        vm.openAddVehicleSheet()
        vm.updateAddBrand("Kawasaki")
        vm.updateAddModel("KLX 150")
        vm.updateAddPlate("AB 8888 TR")
        vm.updateAddBodyType(VehicleBodyType.TRAIL)
        vm.updateAddOdometer("3500")
        vm.submitAddVehicle()
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.vehicles.size)
        assertEquals("Kawasaki KLX 150", vm.uiState.value.selectedVehicle?.fullName)
        assertEquals(VehicleBodyType.TRAIL, vm.uiState.value.selectedVehicle?.bodyType)
        assertEquals(6, vm.uiState.value.componentReports.size)
        assertTrue(vm.uiState.value.componentReports.all { it.healthPercent == 100 })
    }

    @Test
    fun `syncWorkshopReceipts matches normalized plate number and prevents duplicates`() = runTest {
        val repo = InMemoryGarageRepository()
        repo.seedWorkshopTransactions(
            listOf(
                WorkshopTransactionSyncDto(
                    id = "tx-1001",
                    createdAt = "2026-12-20T09:30:00.000Z",
                    nopol = "ab2050gg", // tanpa spasi & lowercase -> harus cocok dengan "AB 2050 GG"
                    totalAmount = 145_000.0,
                    status = "completed",
                    workshop = WorkshopNameRefDto(name = "MotoLogic Workshop Pusat"),
                    items = listOf(
                        WorkshopTransactionItemDto(snapshotName = "Oli MPX2 0.8L", snapshotPrice = 65_000.0, quantity = 1),
                        WorkshopTransactionItemDto(snapshotName = "Jasa Servis CVT", snapshotPrice = 80_000.0, quantity = 1),
                    ),
                ),
                WorkshopTransactionSyncDto(
                    id = "tx-pending",
                    createdAt = "2026-12-21T10:00:00.000Z",
                    nopol = "AB 2050 GG",
                    totalAmount = 50_000.0,
                    status = "pending", // belum completed -> harus dilewati
                ),
                WorkshopTransactionSyncDto(
                    id = "tx-other-plate",
                    createdAt = "2026-12-21T11:00:00.000Z",
                    nopol = "B 9999 XYZ", // motor orang lain -> harus dilewati
                    totalAmount = 90_000.0,
                    status = "completed",
                ),
            )
        )

        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()
        val beforeCount = vm.uiState.value.serviceRecords.size

        // Sinkronisasi pertama -> 1 nota baru masuk
        vm.syncWorkshopReceipts()
        advanceUntilIdle()

        assertEquals(beforeCount + 1, vm.uiState.value.serviceRecords.size)
        val synced = vm.uiState.value.serviceRecords.first { it.externalTransactionId == "tx-1001" }
        assertEquals(ServiceRecordSource.WORKSHOP_SYNC, synced.source)
        assertEquals("MotoLogic Workshop Pusat", synced.providerName)
        assertEquals(145_000L, synced.cost)
        assertTrue(synced.serviceType.contains("Oli MPX2 0.8L"))
        assertTrue(requireNotNull(vm.uiState.value.feedbackMessage).contains("1 nota bengkel baru"))

        // Sinkronisasi kedua -> idempoten, tidak duplikat
        vm.syncWorkshopReceipts()
        advanceUntilIdle()

        assertEquals(beforeCount + 1, vm.uiState.value.serviceRecords.size)
        assertTrue(requireNotNull(vm.uiState.value.feedbackMessage).contains("sudah terbaru"))
    }

    @Test
    fun `submitBooking sends queued work order with user metadata and cancel removes it`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val workshop = vm.uiState.value.workshops.first()
        val queueBefore = workshop.activeQueueCount
        var callbackInvoked = false

        vm.openBookingSheet(workshop)
        vm.toggleServicePackage("pkg_oli")
        vm.toggleServicePackage("pkg_rem")
        vm.updateBookingCustomNotes("Cek suara rem depan")
        assertEquals(150_000L, vm.uiState.value.bookingEstimate.totalEstimatedCost)

        vm.submitBooking(onBookedSuccess = { callbackInvoked = true })
        advanceUntilIdle()

        assertTrue(callbackInvoked)
        assertNotNull(vm.uiState.value.activeBookingForSelectedVehicle)
        assertEquals(workshop.name, vm.uiState.value.activeBookingForSelectedVehicle?.workshopName)
        assertEquals(queueBefore + 1, vm.uiState.value.workshops.first { it.id == workshop.id }.activeQueueCount)

        // Verifikasi payload booking ke work_orders
        assertEquals(1, repo.submittedBookingPayloads.size)
        val payload = repo.submittedBookingPayloads.first()
        assertEquals("queued", payload.status)
        assertEquals(sampleUser.id, payload.userId)
        assertEquals("Budi Santoso", payload.customerName)
        assertEquals("081234567890", payload.customerPhone)
        assertEquals("AB 2050 GG", payload.plateNumber)
        assertTrue(payload.complaint.contains("Ganti Oli Mesin"))
        assertTrue(payload.complaint.contains("Cek suara rem depan"))

        // Batalkan booking
        vm.cancelActiveBooking()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)
    }

    @Test
    fun `onboarding starts empty for new user and creates 6 body-type specific components`() = runTest {
        val vm = GarageViewModel(InMemoryGarageRepository(seedInitialData = false))
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.hasLoadedInitialVehicles)
        assertTrue(vm.uiState.value.vehicles.isEmpty())

        vm.submitOnboardingVehicle(
            brand = "Yamaha",
            model = "R15",
            plateNumber = "ab4321xy",
            bodyType = VehicleBodyType.SPORT,
            odometerInput = "4500",
        )
        advanceUntilIdle()

        assertNull(vm.uiState.value.onboardingError)
        assertEquals(1, vm.uiState.value.vehicles.size)
        assertEquals("AB 4321 XY", vm.uiState.value.selectedVehicle?.plateNumber)
        assertEquals(6, vm.uiState.value.componentReports.size)
        assertTrue(vm.uiState.value.componentReports.any { it.component.name == "Rantai & Gir" })
    }
}
