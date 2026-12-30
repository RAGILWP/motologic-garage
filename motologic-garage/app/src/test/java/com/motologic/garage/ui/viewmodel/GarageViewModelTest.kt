package com.motologic.garage.ui.viewmodel

import com.motologic.garage.data.local.GaragePreferencesState
import com.motologic.garage.data.local.GaragePreferencesStore
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.RecommendationBadgeType
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopNameRefDto
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import com.motologic.garage.data.model.WorkshopServicedComponentUpdate
import com.motologic.garage.data.model.WorkshopTransactionItemDto
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.InMemoryGarageRepository
import com.motologic.garage.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
        // Honda Vario 160 memiliki 3 komponen kritis/segera (Oli 8%, Busi 18%, Rem 22%) yang otomatis tercentang tanpa harga
        assertEquals(3, vm.uiState.value.bookingRecommendations.size)
        assertEquals(3, vm.uiState.value.selectedRecommendationIds.size)
        assertTrue(vm.uiState.value.bookingRecommendations.all { it.estimatedCost == 0L })
        assertEquals(0L, vm.uiState.value.bookingEstimate.totalEstimatedCost)

        // Pengguna bebas melepas centang salah satu rekomendasi (mis. Busi) sehingga tersisa Oli + Rem
        val busiRecId = vm.uiState.value.bookingRecommendations.first { it.packageId == "pkg_busi" }.id
        vm.toggleBookingRecommendation(busiRecId)
        vm.updateBookingCustomNotes("Cek suara rem depan")
        assertEquals(0L, vm.uiState.value.bookingEstimate.totalEstimatedCost)

        vm.submitBooking(onBookedSuccess = { callbackInvoked = true })
        advanceUntilIdle()

        assertTrue(callbackInvoked)
        assertNotNull(vm.uiState.value.activeBookingForSelectedVehicle)
        assertEquals(workshop.name, vm.uiState.value.activeBookingForSelectedVehicle?.workshopName)
        assertEquals(queueBefore + 1, vm.uiState.value.workshops.first { it.id == workshop.id }.activeQueueCount)

        // Verifikasi payload booking ke work_orders: rekomendasi KM masuk tag di complaint, booking_items murni keranjang katalog
        assertEquals(1, repo.submittedBookingPayloads.size)
        val payload = repo.submittedBookingPayloads.first()
        assertEquals("queued", payload.status)
        assertEquals(sampleUser.id, payload.userId)
        assertEquals("Budi Santoso", payload.customerName)
        assertEquals("081234567890", payload.customerPhone)
        assertEquals("AB 2050 GG", payload.plateNumber)
        assertEquals("Honda", payload.vehicleBrand)
        assertEquals("Vario 160", payload.vehicleModel)
        assertEquals("Skutik", payload.vehicleType)
        assertEquals(16_480, payload.odometerKm)
        assertEquals(
            "[Rekomendasi Servis Mengikuti KM Motor (16.480 km): Ganti Oli Mesin, Ganti Kampas Rem]\nCek suara rem depan",
            payload.complaint,
        )
        assertFalse(payload.complaint.contains("Keranjang:"))
        assertTrue(payload.bookingItems.isEmpty())
        assertNull(payload.estimatedTotal)

        // Batalkan booking
        vm.cancelActiveBooking()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeBookingForSelectedVehicle)
    }

    @Test
    fun `submitBooking sends updated vehicle snapshot for switched active motorcycle`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        // Pindah ke Yamaha NMAX 155 (Maxi) dan perbarui odometer sebelum booking
        vm.selectVehicle("veh-nmax-155")
        advanceUntilIdle()

        vm.openUpdateKmDialog()
        vm.updateKmInput("9850")
        vm.submitUpdateKm()
        advanceUntilIdle()

        val workshop = vm.uiState.value.workshops.first()
        vm.openBookingSheet(workshop)
        vm.toggleServicePackage("pkg_cvt")
        vm.submitBooking()
        advanceUntilIdle()

        assertEquals(1, repo.submittedBookingPayloads.size)
        val payload = repo.submittedBookingPayloads.first()
        assertEquals("B 4192 KMR", payload.plateNumber)
        assertEquals("Yamaha", payload.vehicleBrand)
        assertEquals("NMAX 155", payload.vehicleModel)
        assertEquals("Maxi", payload.vehicleType)
        assertEquals(9_850, payload.odometerKm)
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

    @Test
    fun `silent resume refresh syncs updated odometer and mechanic recommendations without loading flicker`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        assertEquals(16_480, vm.uiState.value.selectedVehicle?.odometerKm)
        assertNull(vm.uiState.value.activeWorkshopRecommendation)

        // Simulasikan bengkel mengoreksi odometer ke 17.200 km via trigger DB dan menulis rekomendasi servis berikutnya
        repo.setRemoteVehicleOdometer("veh-vario-160", 17_200)
        val mechanicRec = WorkshopServiceRecommendation(
            vehicleId = "veh-vario-160",
            workOrderId = "wo-sync-1",
            workshopId = "ws-1",
            workshopName = "MotoLogic Workshop Pusat",
            mechanicName = "Pak Andi",
            nextServiceNote = "Ganti Oli Mesin",
            nextServiceKm = 17_500, // sisa 300 km -> otomatis tercentang teratas saat booking
            nextServiceDate = "2027-01-05",
            recordedOdometerKm = 17_200,
        )
        repo.setWorkshopRecommendations(listOf(mechanicRec))

        // User kembali ke aplikasi (ON_RESUME) -> refresh senyap tanpa menyalakan isRefreshing
        vm.refreshActiveBookingsSilently()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(17_200, vm.uiState.value.selectedVehicle?.odometerKm)
        val activeRec = requireNotNull(vm.uiState.value.activeWorkshopRecommendation)
        assertEquals("Ganti Oli Mesin", activeRec.nextServiceNote)
        assertEquals(17_500, activeRec.nextServiceKm)

        // Ketuk "Booking Servis" dari kartu rekomendasi -> langsung pre-select bengkel ws-1 & pre-check saran mekanik di atas
        vm.openBookingFromRecommendation(activeRec)
        assertEquals("ws-1", vm.uiState.value.bookingWorkshop?.id)
        val topRec = vm.uiState.value.bookingRecommendations.first()
        assertEquals(RecommendationBadgeType.MECHANIC, topRec.badgeType)
        assertTrue(topRec.id in vm.uiState.value.selectedRecommendationIds)
    }

    @Test
    fun `switching active vehicle updates sparePartRecommendations and catalog flow prefills booking`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        // 1. Motor aktif awal: Honda Vario 160 (Skutik) -> ada Oli Matic & Paket CVT
        assertEquals("Skutik", vm.uiState.value.activeVehicleBodyTypeLabel)
        assertTrue(vm.uiState.value.sparePartRecommendations.any { it.partName.contains("Oli Mesin Matic") })
        assertTrue(vm.uiState.value.sparePartRecommendations.any { it.partName.contains("Paket CVT") })

        // 2. Tambah & otomatis pindah ke Yamaha WR 155 (Trail) -> rekomendasi langsung berubah tanpa CVT
        vm.openAddVehicleSheet()
        vm.updateAddBrand("Yamaha")
        vm.updateAddModel("WR 155")
        vm.updateAddPlate("KT 6299 SZ")
        vm.updateAddBodyType(VehicleBodyType.TRAIL)
        vm.updateAddOdometer("36500")
        vm.submitAddVehicle()
        advanceUntilIdle()

        assertEquals("Trail", vm.uiState.value.activeVehicleBodyTypeLabel)
        assertTrue(vm.uiState.value.sparePartRecommendations.any { it.partName.contains("Oli Mesin Sport / Trail") })
        assertTrue(vm.uiState.value.sparePartRecommendations.none { it.partName.contains("CVT", ignoreCase = true) })

        // 3. Simpan preferensi kategori "Oli" dari Dashboard lalu buka Katalog bengkel ws-1
        vm.setPreferredCatalogCategory("Oli")
        val workshop = vm.uiState.value.workshops.first()
        vm.openWorkshopCatalog(workshop)
        advanceUntilIdle()

        assertEquals(workshop.id, vm.uiState.value.catalogWorkshop?.id)
        assertTrue(vm.uiState.value.catalogOnlyCompatible)
        assertEquals("Oli", vm.uiState.value.catalogSelectedCategory)
        // Hanya oli cocok Trail yang tampil (bukan Oli Matic/Gardan)
        assertEquals(1, vm.uiState.value.filteredCatalogItems.size)
        val trailOilItem = vm.uiState.value.filteredCatalogItems.first()
        assertTrue(trailOilItem.name.contains("Sport & Trail"))

        // Reset filter menampilkan seluruh katalog bengkel (9 item sampel)
        vm.resetCatalogFilters()
        assertFalse(vm.uiState.value.catalogOnlyCompatible)
        assertNull(vm.uiState.value.catalogSelectedCategory)
        assertEquals(9, vm.uiState.value.filteredCatalogItems.size)

        // 4. Ketuk "Booking" pada item katalog -> tutup katalog, buka sheet booking, & pre-fill catatan booking
        vm.openBookingFromCatalogItem(workshop, trailOilItem)
        assertNull(vm.uiState.value.catalogWorkshop)
        assertEquals(workshop.id, vm.uiState.value.bookingWorkshop?.id)
        assertTrue(vm.uiState.value.bookingCustomNotes.contains(trailOilItem.name))
    }

    @Test
    fun `catalog cart handles stock cap decrement workshop switch schedule booking and auto clear`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val ws1 = vm.uiState.value.workshops[0]
        val ws2 = vm.uiState.value.workshops[1]

        // 1. Buka katalog ws-1 dan tambahkan multi-item (Kampas Rem stok 2 + Busi stok 12 + Jasa)
        vm.openWorkshopCatalog(ws1)
        advanceUntilIdle()
        vm.resetCatalogFilters()

        val remItem = vm.uiState.value.catalogItems.first { it.id == "ws-1-rem" } // stockQty = 2, price = 55_000
        val busiItem = vm.uiState.value.catalogItems.first { it.id == "ws-1-busi" } // stockQty = 12, price = 35_000
        val jasaItem = vm.uiState.value.catalogItems.first { it.id == "ws-1-jasa" } // Jasa, stockQty = 0, price = 50_000
        val outOfStockItem = vm.uiState.value.catalogItems.first { it.id == "ws-1-filter" } // OUT_OF_STOCK

        // Item stok habis tidak bisa masuk keranjang
        vm.addToCatalogCart(ws1.id, outOfStockItem)
        assertEquals(0, vm.uiState.value.cartTotalQuantity)

        // Tambah rem + increment -> mentok di batas stockQty = 2
        vm.addToCatalogCart(ws1.id, remItem)
        vm.incrementCartItem(remItem.id)
        vm.incrementCartItem(remItem.id) // tidak boleh jadi 3
        assertEquals(2, vm.uiState.value.cartQuantityFor(remItem.id))

        // Tambah busi lalu decrement -> terhapus dari keranjang
        vm.addToCatalogCart(ws1.id, busiItem)
        assertEquals(3, vm.uiState.value.cartTotalQuantity)
        vm.decrementCartItem(busiItem.id)
        assertEquals(0, vm.uiState.value.cartQuantityFor(busiItem.id))

        // Tambah jasa + increment -> tidak dibatasi stockQty = 0
        vm.addToCatalogCart(ws1.id, jasaItem)
        vm.incrementCartItem(jasaItem.id)
        assertEquals(2, vm.uiState.value.cartQuantityFor(jasaItem.id))
        assertEquals(4, vm.uiState.value.cartCountForWorkshop(ws1.id))
        assertEquals(2 * 55_000L + 2 * 50_000L, vm.uiState.value.cartEstimatedTotal)

        // 2. Pindah buka katalog bengkel lain (ws-2) -> keranjang otomatis ter-reset
        vm.openWorkshopCatalog(ws2)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.cartItems.isEmpty())
        assertNull(vm.uiState.value.cartWorkshopId)

        // 3. Isi keranjang di ws-2 lalu lanjut booking dengan tanggal & jam servis
        val ws2Oil = vm.uiState.value.catalogItems.first { it.id == "ws-2-oli-matic" } // 65_000
        val ws2Busi = vm.uiState.value.catalogItems.first { it.id == "ws-2-busi" } // 35_000
        vm.addToCatalogCart(ws2.id, ws2Oil)
        vm.addToCatalogCart(ws2.id, ws2Busi)
        assertEquals(100_000L, vm.uiState.value.cartEstimatedTotal)

        vm.proceedCatalogCartToBooking(ws2, today = java.time.LocalDate.of(2026, 12, 30))
        assertNull(vm.uiState.value.catalogWorkshop)
        assertEquals(ws2.id, vm.uiState.value.bookingWorkshop?.id)
        assertEquals(2, vm.uiState.value.activeBookingCartItems.size)
        assertEquals("2026-12-30", vm.uiState.value.bookingScheduledDate)
        assertEquals("09:00", vm.uiState.value.bookingScheduledTime)

        // Lepas semua auto-rekomendasi agar estimasi murni dari 2 item keranjang (Rp 100.000)
        vm.uiState.value.selectedRecommendationIds.toList().forEach { recId ->
            vm.toggleBookingRecommendation(recId)
        }
        assertEquals(100_000L, vm.uiState.value.bookingEstimate.totalEstimatedCost)

        // Pilih tanggal besok & jam manual 10:30
        vm.updateBookingScheduledDate("2026-12-31")
        vm.toggleBookingManualTimeMode(true)
        vm.updateBookingScheduledTime("10:30")

        vm.submitBooking()
        advanceUntilIdle()

        // Verifikasi payload lengkap dikirim ke repository
        assertEquals(1, repo.submittedBookingPayloads.size)
        val payload = repo.submittedBookingPayloads.first()
        assertEquals("2026-12-31", payload.scheduledDate)
        assertEquals("10:30", payload.scheduledTime)
        assertEquals(2, payload.bookingItems.size)
        assertTrue(payload.bookingItems.all { it.isChecked })
        assertEquals(100_000L, payload.estimatedTotal)
        // Tahap 4: complaint terpisah bersih dari item keranjang (tidak ada prefix "Keranjang:")
        assertEquals("", payload.complaint)
        assertFalse(payload.complaint.contains("Keranjang:"))
        assertTrue(payload.bookingItems.any { it.safeName == ws2Oil.name })
        assertTrue(payload.bookingItems.any { it.safeName == ws2Busi.name })

        // Banner booking aktif menyimpan jadwal yang tampil rapi & keranjang otomatis kosong
        assertEquals("31 Des 2026 • 10:30 WIB", vm.uiState.value.activeBookingForSelectedVehicle?.displayScheduledSlot)
        assertTrue(vm.uiState.value.cartItems.isEmpty())
        assertNull(vm.uiState.value.cartWorkshopId)
    }

    @Test
    fun `workshop service recommendation preserves nextServiceEstimatedPrice on dashboard state`() = runTest {
        val repo = InMemoryGarageRepository()
        repo.setWorkshopRecommendations(
            listOf(
                WorkshopServiceRecommendation(
                    vehicleId = "veh-vario-160",
                    workOrderId = "wo-price-1",
                    workshopId = "ws-1",
                    workshopName = "Wanda Garage",
                    mechanicName = "Pak Wanda",
                    nextServiceNote = "Ganti Oli Mesin & Cek Rem",
                    nextServiceKm = 17_000,
                    nextServiceDate = "2027-01-06",
                    nextServiceEstimatedPrice = 85_000L,
                )
            )
        )
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val rec = requireNotNull(vm.uiState.value.activeWorkshopRecommendation)
        assertEquals(85_000L, rec.nextServiceEstimatedPrice)
        assertEquals("Wanda Garage", rec.workshopName)
        assertTrue(rec.hasContent)
    }

    @Test
    fun `workshop catalog exposes item descriptions and supports searching by description text`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val ws1 = vm.uiState.value.workshops.first()
        vm.openWorkshopCatalog(ws1)
        advanceUntilIdle()

        // Pastikan sample item katalog memiliki description panjang (> 110 karakter)
        val maticOil = vm.uiState.value.catalogItems.first { it.id == "ws-1-oli-matic" }
        val desc = requireNotNull(maticOil.displayDescription)
        assertTrue(desc.length > 110)
        assertTrue(desc.contains("berkopling kering"))

        // Pencarian di katalog menemukan item berdasarkan kata di dalam description
        vm.toggleCatalogOnlyCompatible(false)
        vm.updateCatalogSearchQuery("non-asbestos")
        assertEquals(listOf("ws-1-rem"), vm.uiState.value.filteredCatalogItems.map { it.id })

        vm.updateCatalogSearchQuery("throttle body")
        assertEquals(listOf("ws-1-jasa"), vm.uiState.value.filteredCatalogItems.map { it.id })
    }

    @Test
    fun `loadForUser auto-normalizes legacy WR 155 CVT component and allows editing component details`() = runTest {
        val repo = InMemoryGarageRepository(seedInitialData = false)
        val wrVehicle = Vehicle(
            id = "veh-wr-legacy",
            brand = "Yamaha",
            model = "WR 155",
            plateNumber = "KT 6299 SZ",
            bodyType = VehicleBodyType.TRAIL,
            odometerKm = 36_500,
        )
        val now = System.currentTimeMillis()
        repo.seedVehicleWithComponents(
            vehicle = wrVehicle,
            vehicleComponents = listOf(
                VehicleComponent(
                    id = "comp-wr-oli",
                    vehicleId = wrVehicle.id,
                    name = "Oli Mesin",
                    category = "pelumas",
                    lastServiceKm = 35_000,
                    lastServiceDateMillis = now - 5 * 86_400_000L,
                    intervalKm = 1_500,
                    intervalMonths = 2,
                ),
                VehicleComponent(
                    id = "comp-wr-cvt-legacy",
                    vehicleId = wrVehicle.id,
                    name = "Servis CVT",
                    category = "transmisi",
                    lastServiceKm = 34_000,
                    lastServiceDateMillis = now - 10 * 86_400_000L,
                    intervalKm = 4_000,
                    intervalMonths = 6,
                ),
                VehicleComponent(
                    id = "comp-wr-gardan-legacy",
                    vehicleId = wrVehicle.id,
                    name = "Oli Gardan",
                    category = "pelumas",
                    lastServiceKm = 34_000,
                    lastServiceDateMillis = now - 10 * 86_400_000L,
                    intervalKm = 6_000,
                    intervalMonths = 6,
                ),
            ),
        )

        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        // Normalisasi otomatis mengubah "Servis CVT" -> "Rantai & Gir" dan menghapus "Oli Gardan"
        val loadedComps = vm.uiState.value.components
        assertEquals(2, loadedComps.size)
        assertTrue(loadedComps.any { it.id == "comp-wr-cvt-legacy" && it.name == "Rantai & Gir" })
        assertFalse(loadedComps.any { it.name.contains("CVT", ignoreCase = true) })
        assertFalse(loadedComps.any { it.name.contains("Gardan", ignoreCase = true) })
        // Perubahan tersimpan idempoten ke repository
        assertEquals("Rantai & Gir", repo.getComponents(wrVehicle.id).first { it.id == "comp-wr-cvt-legacy" }.name)

        // Edit Komponen: validasi error lalu simpan nama baru, interval KM, & KM servis terakhir
        vm.openEditComponentDialog("comp-wr-oli")
        vm.updateEditComponentName("   ")
        vm.submitEditComponent()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.editComponentError)

        vm.updateEditComponentName("Oli Mesin Motul 5100")
        vm.updateEditComponentIntervalKm("2000")
        vm.updateEditComponentLastServiceKm("36500")
        vm.submitEditComponent()
        advanceUntilIdle()

        assertNull(vm.uiState.value.editingComponentId)
        val editedReport = vm.uiState.value.componentReports.first { it.component.id == "comp-wr-oli" }
        assertEquals("Oli Mesin Motul 5100", editedReport.component.name)
        assertEquals(2_000, editedReport.component.intervalKm)
        assertEquals(36_500, editedReport.component.lastServiceKm)
        assertEquals(100, editedReport.healthPercent)
    }

    @Test
    fun `silent resume auto-updates WR 155 components to 100 percent and updates navigation badges`() = runTest {
        val repo = InMemoryGarageRepository(seedInitialData = false)
        val fakePrefs = FakeGaragePreferencesStore()
        val wrVehicle = Vehicle(
            id = "veh-wr-sync",
            brand = "Yamaha",
            model = "WR 155",
            plateNumber = "KT 6299 SZ",
            bodyType = VehicleBodyType.TRAIL,
            odometerKm = 36_500,
        )
        val now = System.currentTimeMillis()
        repo.seedVehicleWithComponents(
            vehicle = wrVehicle,
            vehicleComponents = listOf(
                VehicleComponent(
                    id = "comp-wr-oli",
                    vehicleId = wrVehicle.id,
                    name = "Oli Mesin",
                    category = "pelumas",
                    lastServiceKm = 34_900, // 0% KRITIS
                    lastServiceDateMillis = now - 55 * 86_400_000L,
                    intervalKm = 1_500,
                    intervalMonths = 2,
                ),
                VehicleComponent(
                    id = "comp-wr-rantai",
                    vehicleId = wrVehicle.id,
                    name = "Rantai & Gir",
                    category = "transmisi",
                    lastServiceKm = 35_000, // 63% AMAN
                    lastServiceDateMillis = now - 10 * 86_400_000L,
                    intervalKm = 4_000,
                    intervalMonths = 6,
                ),
            ),
        )

        val vm = GarageViewModel(repo, preferencesStore = fakePrefs)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        // Awal: 1 komponen KRITIS (Oli Mesin) -> badge Tab Kendaraan = 1, badge Tab Riwayat = 0
        assertEquals(1, vm.uiState.value.vehicleTabBadgeCount)
        assertEquals(0, vm.uiState.value.historyTabBadgeCount)

        // Simulasikan bengkel menyelesaikan WO: Oli Mesin diservis pada KM 36.500 + ada saran mekanik mendekati target
        repo.setWorkshopServicedComponentUpdates(
            listOf(
                WorkshopServicedComponentUpdate(
                    workOrderId = "wo-wr-done-1",
                    nopol = "KT 6299 SZ",
                    workshopName = "MotoLogic Workshop Pusat",
                    odometerKm = 36_500,
                    servicedComponents = listOf("Oli Mesin"),
                    updatedAt = "2026-12-30T10:00:00Z",
                ),
            ),
        )
        repo.setWorkshopRecommendations(
            listOf(
                WorkshopServiceRecommendation(
                    vehicleId = wrVehicle.id,
                    workOrderId = "wo-wr-done-1",
                    workshopName = "MotoLogic Workshop Pusat",
                    nextServiceNote = "Cek Rantai & Gir",
                    nextServiceKm = 36_800, // sisa 300 km <= 500 km -> +1 pada badge Tab Kendaraan
                ),
            ),
        )

        // User kembali ke aplikasi (ON_RESUME) -> auto-sync komponen & badge tanpa klik tombol sinkronisasi
        vm.refreshActiveBookingsSilently()
        advanceUntilIdle()

        val oliAfter = vm.uiState.value.componentReports.first { it.component.id == "comp-wr-oli" }
        assertEquals(36_500, oliAfter.component.lastServiceKm)
        assertEquals(100, oliAfter.healthPercent)
        assertEquals(ComponentHealthStatus.AMAN, oliAfter.status)

        // Badge Tab Kendaraan: 0 komponen kritis + 1 saran mekanik mendekati = 1
        assertEquals(1, vm.uiState.value.vehicleTabBadgeCount)
        // Badge Tab Riwayat: 1 WO selesai baru belum dilihat
        assertEquals(1, vm.uiState.value.historyTabBadgeCount)

        // User membuka Tab Riwayat -> badge reset ke 0 & ID tersimpan persisten di DataStore
        vm.setHistoryTabActive(true)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.historyTabBadgeCount)
        assertTrue("wo:wo-wr-done-1" in fakePrefs.state.value.seenHistoryEventIds)

        // Kembali ke Tab Kendaraan -> badge Riwayat tetap 0 karena sudah dilihat
        vm.setHistoryTabActive(false)
        assertEquals(0, vm.uiState.value.historyTabBadgeCount)
    }

    @Test
    fun `refreshActiveBookingsSilently updates WR 155 Filter Udara and Rantai & Gir to 50800 km and 100 percent`() = runTest {
        val repo = InMemoryGarageRepository(seedInitialData = false)
        val wr155 = Vehicle(
            id = "veh-wr-50800",
            brand = "Yamaha",
            model = "WR 155",
            plateNumber = "KT 6299 SZ",
            bodyType = VehicleBodyType.TRAIL,
            odometerKm = 49_500, // lebih rendah dari 50.800 di bengkel
        )
        val now = System.currentTimeMillis()
        repo.seedVehicleWithComponents(
            vehicle = wr155,
            vehicleComponents = listOf(
                VehicleComponent(
                    id = "c-filter",
                    vehicleId = wr155.id,
                    name = "Filter Udara",
                    category = "udara",
                    lastServiceKm = 36_000, // overdue (0%)
                    lastServiceDateMillis = now - 200 * 86_400_000L,
                    intervalKm = 12_000,
                    intervalMonths = 12,
                ),
                VehicleComponent(
                    id = "c-rantai",
                    vehicleId = wr155.id,
                    name = "Rantai & Gir",
                    category = "transmisi",
                    lastServiceKm = 45_000, // overdue (0%)
                    lastServiceDateMillis = now - 150 * 86_400_000L,
                    intervalKm = 4_000,
                    intervalMonths = 6,
                ),
                VehicleComponent(
                    id = "c-aki",
                    vehicleId = wr155.id,
                    name = "Aki",
                    category = "kelistrikan",
                    lastServiceKm = 28_000, // overdue (0%)
                    lastServiceDateMillis = now - 300 * 86_400_000L,
                    intervalKm = 20_000,
                    intervalMonths = 12,
                ),
            ),
        )

        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.componentReports.first { it.component.id == "c-filter" }.healthPercent)
        assertEquals(0, vm.uiState.value.componentReports.first { it.component.id == "c-rantai" }.healthPercent)

        // Bengkel menyelesaikan 2 WO dengan odometer 50.800
        repo.setWorkshopServicedComponentUpdates(
            listOf(
                WorkshopServicedComponentUpdate(
                    workOrderId = "wo-1",
                    nopol = "KT 6299 SZ",
                    odometerKm = 50_800,
                    servicedComponents = listOf("Filter Udara", "Aki"),
                    updatedAt = "2026-12-30T10:00:00Z",
                ),
                WorkshopServicedComponentUpdate(
                    workOrderId = "wo-2",
                    nopol = "KT 6299 SZ",
                    odometerKm = 50_800,
                    servicedComponents = listOf("Rantai & Gir", "Aki"),
                    updatedAt = "2026-12-30T10:05:00Z",
                ),
            ),
        )

        vm.refreshActiveBookingsSilently()
        advanceUntilIdle()

        // Odometer lokal naik ke 50.800 & Filter Udara + Rantai & Gir + Aki langsung 100% Prima di uiState
        assertEquals(50_800, vm.uiState.value.selectedVehicle?.odometerKm)
        val filterAfter = vm.uiState.value.componentReports.first { it.component.id == "c-filter" }
        val rantaiAfter = vm.uiState.value.componentReports.first { it.component.id == "c-rantai" }
        val akiAfter = vm.uiState.value.componentReports.first { it.component.id == "c-aki" }
        assertEquals(50_800, filterAfter.component.lastServiceKm)
        assertEquals(100, filterAfter.healthPercent)
        assertEquals(50_800, rantaiAfter.component.lastServiceKm)
        assertEquals(100, rantaiAfter.healthPercent)
        assertEquals(50_800, akiAfter.component.lastServiceKm)
        assertEquals(100, akiAfter.healthPercent)
    }

    @Test
    fun `submitBooking puts KM recommendations into tagged complaint while keeping booking_items purely from catalog cart`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        val ws1 = vm.uiState.value.workshops.first()
        vm.openWorkshopCatalog(ws1)
        advanceUntilIdle()

        val oliCatalog = vm.uiState.value.catalogItems.first { it.id == "ws-1-oli-matic" } // 65.000
        vm.addToCatalogCart(ws1.id, oliCatalog)
        vm.proceedCatalogCartToBooking(ws1)

        // Biarkan rekomendasi KM tetap tercentang & tidak mengetik keluhan tambahan
        assertEquals(65_000L, vm.uiState.value.bookingEstimate.totalEstimatedCost)
        vm.submitBooking()
        advanceUntilIdle()

        assertEquals(1, repo.submittedBookingPayloads.size)
        val payload = repo.submittedBookingPayloads.first()
        assertTrue(payload.complaint.startsWith("[Rekomendasi Servis Mengikuti KM Motor (16.480 km):"))
        assertTrue(payload.complaint.contains("Ganti Oli Mesin"))
        assertFalse(payload.complaint.contains("Keranjang:"))
        assertFalse(payload.complaint.contains(oliCatalog.name))
        assertEquals(1, payload.bookingItems.size)
        assertEquals(oliCatalog.id, payload.bookingItems.first().id)
        assertEquals(65_000L, payload.estimatedTotal)
    }

    @Test
    fun `deleteVehicle removes active motorcycle switches to remaining and safely handles last vehicle`() = runTest {
        val repo = InMemoryGarageRepository()
        val vm = GarageViewModel(repo)
        vm.loadForUser(sampleUser)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.vehicles.size)
        assertEquals("veh-vario-160", vm.uiState.value.selectedVehicle?.id)

        // Hapus motor aktif (Vario 160) -> otomatis pindah ke NMAX 155
        vm.deleteVehicle("veh-vario-160")
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.vehicles.size)
        assertEquals("veh-nmax-155", vm.uiState.value.selectedVehicle?.id)
        assertEquals("Motor berhasil dihapus", vm.uiState.value.feedbackMessage)
        assertTrue(vm.uiState.value.components.all { it.vehicleId == "veh-nmax-155" })

        // Hapus motor terakhir (NMAX 155) -> state kosong bersih tanpa crash
        vm.deleteVehicle("veh-nmax-155")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.vehicles.isEmpty())
        assertNull(vm.uiState.value.selectedVehicle)
        assertTrue(vm.uiState.value.components.isEmpty())
        assertTrue(vm.uiState.value.serviceRecords.isEmpty())
        assertEquals("Motor berhasil dihapus", vm.uiState.value.feedbackMessage)
    }
}

private class FakeGaragePreferencesStore : GaragePreferencesStore {
    val state = MutableStateFlow(GaragePreferencesState())

    override val preferencesFlow: Flow<GaragePreferencesState> = state
    override val reminderEnabled: Flow<Boolean> = state.map { it.reminderEnabled }
    override val reminderThresholdPercent: Flow<Int> = state.map { it.reminderThresholdPercent }
    override val lastSyncedAtMillis: Flow<Long> = state.map { it.lastSyncedAtMillis }

    override suspend fun setReminderEnabled(enabled: Boolean) {
        state.value = state.value.copy(reminderEnabled = enabled)
    }

    override suspend fun setReminderThresholdPercent(thresholdPercent: Int) {
        state.value = state.value.copy(reminderThresholdPercent = thresholdPercent)
    }

    override suspend fun setLastSyncedAtMillis(timestampMillis: Long) {
        state.value = state.value.copy(lastSyncedAtMillis = timestampMillis)
    }

    override suspend fun markHistoryEventsSeen(eventIds: Set<String>) {
        state.value = state.value.copy(seenHistoryEventIds = state.value.seenHistoryEventIds + eventIds)
    }
}
