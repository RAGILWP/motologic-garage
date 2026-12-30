package com.motologic.garage.data.repository

import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.model.BookingCartItemDto
import com.motologic.garage.data.model.CatalogCartItem
import com.motologic.garage.data.model.CatalogStockStatus
import com.motologic.garage.data.model.RiderWorkOrderDetailDto
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopCatalogItem
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.data.model.WorkshopPartnersLoadResult
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import com.motologic.garage.data.model.WorkshopServicedComponentUpdate
import com.motologic.garage.data.model.WorkshopSyncResult
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.util.IsoTimestampParser
import com.motologic.garage.domain.ActiveBookingStatusPolicy
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter
import com.motologic.garage.domain.SparePartRecommendationEngine
import com.motologic.garage.domain.WorkshopComponentMatcher
import com.motologic.garage.domain.detectMotorcycleBodyType

interface GarageRepository {
    suspend fun getVehicles(userId: String): List<Vehicle>
    suspend fun getComponents(vehicleId: String): List<VehicleComponent>
    suspend fun getServiceRecords(vehicleId: String): List<ServiceRecord>
    suspend fun getWorkshopPartners(): WorkshopPartnersLoadResult
    suspend fun getActiveBookings(userId: String, vehicles: List<Vehicle>): Map<String, ActiveBooking>
    suspend fun getWorkshopServiceRecommendations(): List<WorkshopServiceRecommendation> = emptyList()
    suspend fun getWorkshopServicedComponentUpdates(): List<WorkshopServicedComponentUpdate> = emptyList()
    suspend fun getWorkshopPublicCatalog(workshopId: String): List<WorkshopCatalogItem> = emptyList()

    suspend fun addVehicle(
        userId: String,
        brand: String,
        model: String,
        plateNumber: String,
        bodyType: VehicleBodyType,
        odometerKm: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Vehicle

    suspend fun updateOdometer(vehicleId: String, newOdometerKm: Int): Vehicle?

    suspend fun deleteVehicle(vehicleId: String, userId: String): Result<Unit> = Result.success(Unit)

    suspend fun updateComponent(component: VehicleComponent): VehicleComponent = component

    suspend fun deleteComponent(componentId: String) = Unit

    suspend fun markComponentServiced(
        component: VehicleComponent,
        currentOdometerKm: Int,
        providerName: String,
        isWorkshop: Boolean,
        cost: Long,
        notes: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): ServiceRecord

    suspend fun addManualServiceRecord(
        vehicleId: String,
        odometerKm: Int,
        serviceType: String,
        providerName: String,
        isWorkshop: Boolean,
        cost: Long,
        notes: String,
        dateMillis: Long = System.currentTimeMillis(),
    ): ServiceRecord

    suspend fun syncWorkshopTransactions(
        vehicle: Vehicle,
    ): WorkshopSyncResult

    suspend fun createBooking(
        userId: String,
        customerName: String,
        customerPhone: String?,
        vehicle: Vehicle,
        workshop: WorkshopPartner,
        serviceSummary: String,
        estimatedCost: Long,
        vehicleBrand: String? = vehicle.brand.trim().takeIf { it.isNotBlank() },
        vehicleModel: String? = vehicle.model.trim().takeIf { it.isNotBlank() },
        vehicleType: String? = detectMotorcycleBodyType(vehicle.brand, vehicle.model).label,
        odometerKm: Int? = vehicle.odometerKm.coerceAtLeast(0),
        scheduledDate: String? = null,
        scheduledTime: String? = null,
        cartItems: List<CatalogCartItem> = emptyList(),
        bookingItems: List<BookingCartItemDto> = emptyList(),
        estimatedTotal: Long? = estimatedCost.takeIf { it > 0L },
    ): ActiveBooking

    suspend fun cancelBooking(
        bookingId: String,
        userId: String,
    )

    fun clearLocalCache() = Unit
}

/**
 * Implementasi in-memory lokal (digunakan untuk Unit Test & preview tanpa menyentuh Supabase asli).
 * - [seedInitialData] = true  : langsung memuat 2 motor Indonesia (Honda Vario 160 & Yamaha NMAX 155)
 * - [seedInitialData] = false : mulai kosong agar user baru diarahkan ke VehicleOnboardingScreen
 */
class InMemoryGarageRepository(
    nowMillis: Long = System.currentTimeMillis(),
    seedInitialData: Boolean = true,
) : GarageRepository {

    private val dayMs = 86_400_000L
    private var idSeq = 100

    private val vehicles = mutableListOf(
        Vehicle(
            id = "veh-vario-160",
            brand = "Honda",
            model = "Vario 160",
            plateNumber = "AB 2050 GG",
            bodyType = VehicleBodyType.MATIC_COMPACT,
            odometerKm = 16_480,
        ),
        Vehicle(
            id = "veh-nmax-155",
            brand = "Yamaha",
            model = "NMAX 155",
            plateNumber = "B 4192 KMR",
            bodyType = VehicleBodyType.MATIC_MAXI,
            odometerKm = 9_200,
        ),
    )

    private val components = mutableListOf(
        // --- Honda Vario 160 (odometer 16.480 km) ---
        VehicleComponent(
            id = "comp-v1-oli",
            vehicleId = "veh-vario-160",
            name = "Oli Mesin",
            category = "pelumas",
            lastServiceKm = 14_640, // sisa 160 km -> 8% (KRITIS)
            lastServiceDateMillis = nowMillis - 42 * dayMs,
            intervalKm = 2_000,
            intervalMonths = 2,
        ),
        VehicleComponent(
            id = "comp-v1-rem",
            vehicleId = "veh-vario-160",
            name = "Kampas Rem",
            category = "pengereman",
            lastServiceKm = 8_680, // sisa 2.200 km -> 22% (SEGERA)
            lastServiceDateMillis = nowMillis - 110 * dayMs,
            intervalKm = 10_000,
            intervalMonths = 6,
        ),
        VehicleComponent(
            id = "comp-v1-cvt",
            vehicleId = "veh-vario-160",
            name = "CVT / Rantai",
            category = "transmisi",
            lastServiceKm = 13_280, // sisa 4.800 km -> 60% (AMAN)
            lastServiceDateMillis = nowMillis - 60 * dayMs,
            intervalKm = 8_000,
            intervalMonths = 6,
        ),
        VehicleComponent(
            id = "comp-v1-filter",
            vehicleId = "veh-vario-160",
            name = "Filter Udara",
            category = "udara",
            lastServiceKm = 12_880, // sisa 8.400 km -> 70% (AMAN)
            lastServiceDateMillis = nowMillis - 90 * dayMs,
            intervalKm = 12_000,
            intervalMonths = 12,
        ),
        VehicleComponent(
            id = "comp-v1-aki",
            vehicleId = "veh-vario-160",
            name = "Aki",
            category = "kelistrikan",
            lastServiceKm = 12_880, // sisa 16.400 km -> 82% (AMAN)
            lastServiceDateMillis = nowMillis - 75 * dayMs,
            intervalKm = 20_000,
            intervalMonths = 12,
        ),
        VehicleComponent(
            id = "comp-v1-busi",
            vehicleId = "veh-vario-160",
            name = "Busi",
            category = "pengapian",
            lastServiceKm = 9_920, // sisa 1.440 km -> 18% (SEGERA)
            lastServiceDateMillis = nowMillis - 125 * dayMs,
            intervalKm = 8_000,
            intervalMonths = 6,
        ),

        // --- Yamaha NMAX 155 (odometer 9.200 km) ---
        VehicleComponent(
            id = "comp-v2-oli",
            vehicleId = "veh-nmax-155",
            name = "Oli Mesin",
            category = "pelumas",
            lastServiceKm = 8_000, // sisa 800 km -> 40% (AMAN)
            lastServiceDateMillis = nowMillis - 20 * dayMs,
            intervalKm = 2_000,
            intervalMonths = 2,
        ),
        VehicleComponent(
            id = "comp-v2-rem",
            vehicleId = "veh-nmax-155",
            name = "Kampas Rem",
            category = "pengereman",
            lastServiceKm = 4_200, // sisa 5.000 km -> 50% (AMAN)
            lastServiceDateMillis = nowMillis - 70 * dayMs,
            intervalKm = 10_000,
            intervalMonths = 6,
        ),
        VehicleComponent(
            id = "comp-v2-cvt",
            vehicleId = "veh-nmax-155",
            name = "CVT / Rantai",
            category = "transmisi",
            lastServiceKm = 2_960, // sisa 1.760 km -> 22% (SEGERA)
            lastServiceDateMillis = nowMillis - 120 * dayMs,
            intervalKm = 8_000,
            intervalMonths = 6,
        ),
        VehicleComponent(
            id = "comp-v2-filter",
            vehicleId = "veh-nmax-155",
            name = "Filter Udara",
            category = "udara",
            lastServiceKm = 6_200, // sisa 9.000 km -> 75% (AMAN)
            lastServiceDateMillis = nowMillis - 50 * dayMs,
            intervalKm = 12_000,
            intervalMonths = 12,
        ),
        VehicleComponent(
            id = "comp-v2-aki",
            vehicleId = "veh-nmax-155",
            name = "Aki",
            category = "kelistrikan",
            lastServiceKm = 6_200, // sisa 17.000 km -> 85% (AMAN)
            lastServiceDateMillis = nowMillis - 50 * dayMs,
            intervalKm = 20_000,
            intervalMonths = 12,
        ),
        VehicleComponent(
            id = "comp-v2-busi",
            vehicleId = "veh-nmax-155",
            name = "Busi",
            category = "pengapian",
            lastServiceKm = 6_000, // sisa 4.800 km -> 60% (AMAN)
            lastServiceDateMillis = nowMillis - 45 * dayMs,
            intervalKm = 8_000,
            intervalMonths = 6,
        ),
    )

    private val serviceRecords = mutableListOf(
        ServiceRecord(
            id = "rec-1",
            vehicleId = "veh-vario-160",
            dateMillis = nowMillis - 42 * dayMs,
            odometerKm = 14_640,
            serviceType = "Ganti Oli Mesin (SPX2 0.8L)",
            providerName = "MotoLogic Workshop Pusat",
            isWorkshop = true,
            cost = 72_000L,
            notes = "Ganti oli rutin + cek tekanan ban",
        ),
        ServiceRecord(
            id = "rec-2",
            vehicleId = "veh-vario-160",
            dateMillis = nowMillis - 60 * dayMs,
            odometerKm = 13_280,
            serviceType = "Servis CVT & Bersih Pulley",
            providerName = "Bengkel Mitra Jaya Motor",
            isWorkshop = true,
            cost = 95_000L,
            notes = "Grease ulang pulley belakang, roller masih bagus",
        ),
        ServiceRecord(
            id = "rec-3",
            vehicleId = "veh-nmax-155",
            dateMillis = nowMillis - 20 * dayMs,
            odometerKm = 8_000,
            serviceType = "Ganti Oli Mesin (Yamalube Super Matic)",
            providerName = "Catat Mandiri",
            isWorkshop = false,
            cost = 65_000L,
            notes = "Ganti sendiri di rumah",
        ),
    )

    private val workshops = mutableListOf(
        WorkshopPartner(
            id = "ws-1",
            name = "MotoLogic Workshop Pusat",
            address = "Jl. Kaliurang KM 7, Sleman, Yogyakarta",
            distanceKm = 1.4,
            activeQueueCount = 2,
            queueStatus = ComponentHealthCalculator.resolveQueueStatus(2),
            isLivePartner = true,
        ),
        WorkshopPartner(
            id = "ws-2",
            name = "Bengkel Mitra Jaya Motor",
            address = "Jl. Magelang No. 88, Yogyakarta",
            distanceKm = 3.2,
            activeQueueCount = 4,
            queueStatus = ComponentHealthCalculator.resolveQueueStatus(4),
            isLivePartner = true,
        ),
        WorkshopPartner(
            id = "ws-3",
            name = "Karya Mandiri Speedshop",
            address = "Jl. Gejayan / Affandi No. 45, Sleman",
            distanceKm = 4.8,
            activeQueueCount = 7,
            queueStatus = ComponentHealthCalculator.resolveQueueStatus(7),
            isLivePartner = true,
        ),
    )

    private val activeBookingsByVehicle = mutableMapOf<String, ActiveBooking>()
    private val workshopRecommendations = mutableListOf<WorkshopServiceRecommendation>()
    private val servicedComponentUpdates = mutableListOf<WorkshopServicedComponentUpdate>()
    private val catalogByWorkshop = mutableMapOf<String, List<WorkshopCatalogItem>>()
    private val remoteWorkshopTransactions = mutableListOf<WorkshopTransactionSyncDto>()
    private val remoteWorkOrderDetailsByTxId = mutableMapOf<String, RiderWorkOrderDetailDto>()
    val submittedBookingPayloads = mutableListOf<SubmittedBookingCapture>()

    var failNextLoadError: Throwable? = null
    var failNextActionError: Throwable? = null
    var simulateFallbackWorkshops: Boolean = false

    data class SubmittedBookingCapture(
        val userId: String,
        val workshopId: String,
        val plateNumber: String,
        val customerName: String,
        val customerPhone: String?,
        val complaint: String,
        val status: String,
        val vehicleBrand: String? = null,
        val vehicleModel: String? = null,
        val vehicleType: String? = null,
        val odometerKm: Int? = null,
        val scheduledDate: String? = null,
        val scheduledTime: String? = null,
        val bookingItems: List<BookingCartItemDto> = emptyList(),
        val estimatedTotal: Long? = null,
    )

    init {
        catalogByWorkshop["ws-1"] = sampleCatalogFor("ws-1")
        catalogByWorkshop["ws-2"] = sampleCatalogFor("ws-2")
        catalogByWorkshop["ws-3"] = sampleCatalogFor("ws-3")
        if (!seedInitialData) {
            vehicles.clear()
            components.clear()
            serviceRecords.clear()
        }
    }

    private fun sampleCatalogFor(workshopId: String): List<WorkshopCatalogItem> = listOf(
        WorkshopCatalogItem(
            id = "$workshopId-oli-matic",
            workshopId = workshopId,
            name = "Oli Mesin Matic SPX 2 0.8L (JASO MB)",
            category = "Oli",
            sellingPrice = 65_000L,
            stockQty = 14,
            stockStatus = CatalogStockStatus.AVAILABLE,
            compatibleVehicleTypes = listOf("Skutik", "Maxi"),
            compatibleModels = "Vario 160, Beat, Scoopy, NMAX, PCX",
            description = "Pelumas full synthetic SAE 10W-30 berstandar API SL & JASO MB khusus skutik berkopling kering. Menjaga tarikan tetap enteng di kemacetan harian, menekan penguapan oli, dan direkomendasikan diganti setiap 2.000 km.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-oli-gardan",
            workshopId = workshopId,
            name = "Oli Gardan Matic 120ml",
            category = "Oli",
            sellingPrice = 22_000L,
            stockQty = 10,
            stockStatus = CatalogStockStatus.AVAILABLE,
            compatibleVehicleTypes = listOf("Skutik", "Maxi"),
            compatibleModels = "Vario, Beat, NMAX, Aerox",
            description = "Oli transmisi roda gigi akhir matic untuk meredam gesekan & suara dengung gardan.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-oli-sport",
            workshopId = workshopId,
            name = "Oli Mesin Sport & Trail 1L (JASO MA2)",
            category = "Oli",
            sellingPrice = 95_000L,
            stockQty = 8,
            stockStatus = CatalogStockStatus.AVAILABLE,
            compatibleVehicleTypes = listOf("Sport", "Trail"),
            compatibleModels = "WR 155, CRF 150, KLX 150, CBR 150, R15",
            description = "Oli synthetic ester SAE 10W-40 standar JASO MA2 & API SN untuk mesin berputaran tinggi. Melindungi kopling basah anti selip saat melibas tanjakan off-road maupun touring jarak jauh, serta menjaga suhu mesin tetap stabil.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-busi",
            workshopId = workshopId,
            name = "Busi NGK Standar / Iridium",
            category = "Busi",
            sellingPrice = 35_000L,
            stockQty = 12,
            stockStatus = CatalogStockStatus.AVAILABLE,
            compatibleVehicleTypes = listOf("Universal"),
            compatibleModels = null,
            description = "Pembakaran lebih fokus, starter pagi lebih mudah, dan konsumsi bahan bakar lebih efisien.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-rem",
            workshopId = workshopId,
            name = "Kampas Rem Cakram Depan",
            category = "Kampas Rem",
            sellingPrice = 55_000L,
            stockQty = 2,
            stockStatus = CatalogStockStatus.LOW,
            compatibleVehicleTypes = listOf("Universal"),
            compatibleModels = null,
            description = "Material non-asbestos pakem di kondisi hujan maupun kering serta ramah terhadap piringan cakram.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-cvt",
            workshopId = workshopId,
            name = "Paket V-Belt & Roller CVT",
            category = "CVT / Rantai",
            sellingPrice = 185_000L,
            stockQty = 5,
            stockStatus = CatalogStockStatus.AVAILABLE,
            compatibleVehicleTypes = listOf("Skutik", "Maxi"),
            compatibleModels = "Vario 160, PCX 160, NMAX 155",
            description = "Paket lengkap sabuk penggerak V-Belt OEM + 1 set roller + grease pulley CVT untuk menghilangkan gejala gredek dan mengembalikan akselerasi awal.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-rantai",
            workshopId = workshopId,
            name = "Rantai & Gir Set Heavy Duty 428",
            category = "CVT / Rantai",
            sellingPrice = 215_000L,
            stockQty = 3,
            stockStatus = CatalogStockStatus.LOW,
            compatibleVehicleTypes = listOf("Trail", "Sport", "Bebek"),
            compatibleModels = "WR 155, KLX 150, CRF 150, Supra",
            description = "Gir baja karbon dengan rantai tebal tipe 428HSBT tahan mulur untuk penggunaan harian berat maupun jalur tanah.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-filter",
            workshopId = workshopId,
            name = "Filter Udara Saringan Elemen",
            category = "Filter",
            sellingPrice = 48_000L,
            stockQty = 0,
            stockStatus = CatalogStockStatus.OUT_OF_STOCK,
            compatibleVehicleTypes = listOf("Skutik"),
            compatibleModels = "Vario 160, Stylo 160",
            description = "Saringan udara tipe viscous paper untuk menyaring debu halus menuju ruang bakar.",
        ),
        WorkshopCatalogItem(
            id = "$workshopId-jasa",
            workshopId = workshopId,
            name = "Jasa Servis Ringan & Tune Up",
            category = "Jasa",
            sellingPrice = 50_000L,
            stockQty = 0,
            stockStatus = CatalogStockStatus.AVAILABLE,
            compatibleVehicleTypes = listOf("Universal"),
            compatibleModels = null,
            description = "Meliputi pembersihan throttle body/karburator, cek busi, cek tekanan ban, setel rem, cek aki & kelistrikan, serta pelumasan rantai/pengecekan CVT.",
        ),
    )

    fun setWorkshopCatalog(workshopId: String, items: List<WorkshopCatalogItem>) {
        catalogByWorkshop[workshopId] = items.toList()
    }

    fun seedWorkshopTransactions(items: List<WorkshopTransactionSyncDto>) {
        remoteWorkshopTransactions.clear()
        remoteWorkshopTransactions.addAll(items)
    }

    fun seedWorkOrderDetails(details: List<RiderWorkOrderDetailDto>) {
        remoteWorkOrderDetailsByTxId.clear()
        details.forEach { remoteWorkOrderDetailsByTxId[it.transactionId] = it }
    }

    fun setRemoteBookings(bookings: Map<String, ActiveBooking>) {
        activeBookingsByVehicle.clear()
        activeBookingsByVehicle.putAll(bookings)
    }

    fun clearRemoteBookings() {
        activeBookingsByVehicle.clear()
    }

    fun setWorkshopRecommendations(items: List<WorkshopServiceRecommendation>) {
        workshopRecommendations.clear()
        workshopRecommendations.addAll(items)
    }

    fun clearWorkshopRecommendations() {
        workshopRecommendations.clear()
    }

    fun setWorkshopServicedComponentUpdates(items: List<WorkshopServicedComponentUpdate>) {
        servicedComponentUpdates.clear()
        servicedComponentUpdates.addAll(items)
    }

    fun clearWorkshopServicedComponentUpdates() {
        servicedComponentUpdates.clear()
    }

    fun seedVehicleWithComponents(vehicle: Vehicle, vehicleComponents: List<VehicleComponent>) {
        vehicles.removeAll { it.id == vehicle.id }
        vehicles.add(vehicle)
        components.removeAll { it.vehicleId == vehicle.id }
        components.addAll(vehicleComponents)
    }

    fun setRemoteVehicleOdometer(vehicleId: String, newOdometerKm: Int) {
        val idx = vehicles.indexOfFirst { it.id == vehicleId }
        if (idx >= 0) {
            vehicles[idx] = vehicles[idx].copy(odometerKm = newOdometerKm.coerceAtLeast(0))
        }
    }

    override suspend fun getVehicles(userId: String): List<Vehicle> {
        failNextLoadError?.let { err ->
            failNextLoadError = null
            throw err
        }
        return vehicles.toList()
    }

    override suspend fun getComponents(vehicleId: String): List<VehicleComponent> =
        components.filter { it.vehicleId == vehicleId }.toList()

    override suspend fun getServiceRecords(vehicleId: String): List<ServiceRecord> =
        serviceRecords
            .filter { it.vehicleId == vehicleId }
            .sortedByDescending { it.dateMillis }
            .toList()

    override suspend fun getWorkshopPartners(): WorkshopPartnersLoadResult =
        WorkshopPartnersLoadResult(
            workshops = workshops.toList(),
            isFallback = simulateFallbackWorkshops,
        )

    override suspend fun getActiveBookings(
        userId: String,
        vehicles: List<Vehicle>,
    ): Map<String, ActiveBooking> = activeBookingsByVehicle
        .filterValues { booking ->
            ActiveBookingStatusPolicy.isActive(booking.status, booking.transactionId)
        }
        .toMap()

    override suspend fun getWorkshopServiceRecommendations(): List<WorkshopServiceRecommendation> =
        workshopRecommendations.filter { it.hasContent }.toList()

    override suspend fun getWorkshopServicedComponentUpdates(): List<WorkshopServicedComponentUpdate> =
        servicedComponentUpdates.toList()

    override suspend fun getWorkshopPublicCatalog(workshopId: String): List<WorkshopCatalogItem> {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        return catalogByWorkshop[workshopId]?.toList() ?: sampleCatalogFor(workshopId)
    }

    override suspend fun addVehicle(
        userId: String,
        brand: String,
        model: String,
        plateNumber: String,
        bodyType: VehicleBodyType,
        odometerKm: Int,
        nowMillis: Long,
    ): Vehicle {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val newId = "veh-${idSeq++}"
        val formattedPlate = PlateNumberFormatter.format(plateNumber)
        val vehicle = Vehicle(
            id = newId,
            brand = brand.trim(),
            model = model.trim(),
            plateNumber = formattedPlate.ifBlank { plateNumber.trim().uppercase() },
            bodyType = bodyType,
            odometerKm = odometerKm,
        )
        vehicles.add(vehicle)

        ComponentHealthCalculator.defaultComponentsFor(bodyType).forEach { spec ->
            components.add(
                VehicleComponent(
                    id = "comp-${idSeq++}",
                    vehicleId = newId,
                    name = spec.name,
                    category = spec.category,
                    lastServiceKm = odometerKm,
                    lastServiceDateMillis = nowMillis,
                    intervalKm = spec.intervalKm,
                    intervalMonths = spec.intervalMonths,
                )
            )
        }
        return vehicle
    }

    override suspend fun updateOdometer(vehicleId: String, newOdometerKm: Int): Vehicle? {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val idx = vehicles.indexOfFirst { it.id == vehicleId }
        if (idx < 0) return null
        val updated = vehicles[idx].copy(odometerKm = newOdometerKm)
        vehicles[idx] = updated
        return updated
    }

    override suspend fun updateComponent(component: VehicleComponent): VehicleComponent {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val idx = components.indexOfFirst { it.id == component.id }
        if (idx >= 0) {
            components[idx] = component
        }
        return component
    }

    override suspend fun deleteComponent(componentId: String) {
        components.removeAll { it.id == componentId }
    }

    override suspend fun deleteVehicle(vehicleId: String, userId: String): Result<Unit> {
        failNextActionError?.let { err ->
            failNextActionError = null
            return Result.failure(err)
        }
        val removed = vehicles.removeAll { it.id == vehicleId }
        if (!removed) {
            return Result.failure(IllegalArgumentException("Kendaraan tidak ditemukan."))
        }
        components.removeAll { it.vehicleId == vehicleId }
        serviceRecords.removeAll { it.vehicleId == vehicleId }
        activeBookingsByVehicle.remove(vehicleId)
        workshopRecommendations.removeAll { it.vehicleId == vehicleId }
        return Result.success(Unit)
    }

    override suspend fun markComponentServiced(
        component: VehicleComponent,
        currentOdometerKm: Int,
        providerName: String,
        isWorkshop: Boolean,
        cost: Long,
        notes: String,
        nowMillis: Long,
    ): ServiceRecord {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val idx = components.indexOfFirst { it.id == component.id }
        if (idx >= 0) {
            components[idx] = components[idx].copy(
                lastServiceKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
            )
        }

        val record = ServiceRecord(
            id = "rec-${idSeq++}",
            vehicleId = component.vehicleId,
            dateMillis = nowMillis,
            odometerKm = currentOdometerKm,
            serviceType = "Servis ${component.name}",
            providerName = providerName.ifBlank { if (isWorkshop) "Bengkel Mitra" else "Catat Mandiri" },
            isWorkshop = isWorkshop,
            cost = cost.coerceAtLeast(0L),
            notes = notes.trim(),
            source = ServiceRecordSource.MANUAL,
        )
        serviceRecords.add(0, record)
        return record
    }

    override suspend fun addManualServiceRecord(
        vehicleId: String,
        odometerKm: Int,
        serviceType: String,
        providerName: String,
        isWorkshop: Boolean,
        cost: Long,
        notes: String,
        dateMillis: Long,
    ): ServiceRecord {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val record = ServiceRecord(
            id = "rec-${idSeq++}",
            vehicleId = vehicleId,
            dateMillis = dateMillis,
            odometerKm = odometerKm,
            serviceType = serviceType.trim(),
            providerName = providerName.trim().ifBlank { if (isWorkshop) "Bengkel Umum" else "Catat Mandiri" },
            isWorkshop = isWorkshop,
            cost = cost.coerceAtLeast(0L),
            notes = notes.trim(),
            source = ServiceRecordSource.MANUAL,
        )
        serviceRecords.add(0, record)
        return record
    }

    override suspend fun syncWorkshopTransactions(vehicle: Vehicle): WorkshopSyncResult {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val matched = remoteWorkshopTransactions.filter { tx ->
            tx.status.equals("completed", ignoreCase = true) &&
                PlateNumberFormatter.isSamePlate(tx.nopol, vehicle.plateNumber)
        }
        val existingIndexByTxId = serviceRecords
            .mapIndexedNotNull { idx, rec ->
                if (rec.vehicleId == vehicle.id && rec.externalTransactionId != null) {
                    rec.externalTransactionId to idx
                } else {
                    null
                }
            }
            .toMap()
            .toMutableMap()

        var added = 0
        var backfilled = 0
        val resetNames = linkedSetOf<String>()

        matched.forEach { tx ->
            val detail = remoteWorkOrderDetailsByTxId[tx.id]
            val existingIdx = existingIndexByTxId[tx.id]
            if (existingIdx == null) {
                val txMillis = IsoTimestampParser.parseToMillis(tx.createdAt)
                serviceRecords.add(
                    0,
                    ServiceRecord(
                        id = "rec-${idSeq++}",
                        vehicleId = vehicle.id,
                        dateMillis = txMillis,
                        odometerKm = vehicle.odometerKm,
                        serviceType = tx.resolvedTitle,
                        providerName = tx.resolvedWorkshopName,
                        isWorkshop = true,
                        cost = tx.totalAmount.toLong().coerceAtLeast(0L),
                        notes = tx.resolvedNotes,
                        source = ServiceRecordSource.WORKSHOP_SYNC,
                        externalTransactionId = tx.id,
                        complaint = detail?.complaint?.trim()?.takeIf { it.isNotBlank() },
                        mechanicNotes = detail?.mechanicNotes?.trim()?.takeIf { it.isNotBlank() },
                        mechanicName = detail?.mechanicName?.trim()?.takeIf { it.isNotBlank() },
                    )
                )
                // Shift tracked indices after head insertion
                existingIndexByTxId.replaceAll { _, oldIdx -> oldIdx + 1 }
                existingIndexByTxId[tx.id] = 0
                added++

                val itemNames = buildList {
                    addAll(tx.items.map { it.snapshotName })
                    if (isEmpty()) add(tx.resolvedTitle)
                }
                val vehicleComponents = components.filter { it.vehicleId == vehicle.id }
                val matchedComps = WorkshopComponentMatcher.matchComponentsForServiceItems(
                    itemNames = itemNames,
                    existingComponents = vehicleComponents,
                )
                for (comp in matchedComps) {
                    val idx = components.indexOfFirst { it.id == comp.id }
                    if (idx < 0) continue
                    val currentComp = components[idx]
                    if (!WorkshopComponentMatcher.shouldResetComponentFromReceipt(currentComp, txMillis)) {
                        continue
                    }
                    components[idx] = currentComp.copy(
                        lastServiceKm = WorkshopComponentMatcher.computeUpdatedLastServiceKm(
                            component = currentComp,
                            recordedOdometerKm = vehicle.odometerKm,
                        ),
                        lastServiceDateMillis = txMillis,
                    )
                    resetNames.add(currentComp.name)
                }
            } else if (detail != null) {
                val existing = serviceRecords[existingIdx]
                val nextComplaint = existing.complaint?.takeIf { it.isNotBlank() }
                    ?: detail.complaint?.trim()?.takeIf { it.isNotBlank() }
                val nextMechanicNotes = existing.mechanicNotes?.takeIf { it.isNotBlank() }
                    ?: detail.mechanicNotes?.trim()?.takeIf { it.isNotBlank() }
                val nextMechanicName = existing.mechanicName?.takeIf { it.isNotBlank() }
                    ?: detail.mechanicName?.trim()?.takeIf { it.isNotBlank() }

                if (
                    nextComplaint != existing.complaint ||
                    nextMechanicNotes != existing.mechanicNotes ||
                    nextMechanicName != existing.mechanicName
                ) {
                    serviceRecords[existingIdx] = existing.copy(
                        complaint = nextComplaint,
                        mechanicNotes = nextMechanicNotes,
                        mechanicName = nextMechanicName,
                    )
                    backfilled++
                }
            }
        }
        return WorkshopSyncResult(
            newlySyncedCount = added,
            matchedTransactionCount = matched.size,
            backfilledCount = backfilled,
            resetComponentNames = resetNames.toList(),
        )
    }

    override suspend fun createBooking(
        userId: String,
        customerName: String,
        customerPhone: String?,
        vehicle: Vehicle,
        workshop: WorkshopPartner,
        serviceSummary: String,
        estimatedCost: Long,
        vehicleBrand: String?,
        vehicleModel: String?,
        vehicleType: String?,
        odometerKm: Int?,
        scheduledDate: String?,
        scheduledTime: String?,
        cartItems: List<CatalogCartItem>,
        bookingItems: List<BookingCartItemDto>,
        estimatedTotal: Long?,
    ): ActiveBooking {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val wsIdx = workshops.indexOfFirst { it.id == workshop.id }
        if (wsIdx >= 0) {
            val nextQueue = workshops[wsIdx].activeQueueCount + 1
            workshops[wsIdx] = workshops[wsIdx].copy(
                activeQueueCount = nextQueue,
                queueStatus = ComponentHealthCalculator.resolveQueueStatus(nextQueue),
            )
        }
        val mappedItems = bookingItems.ifEmpty {
            cartItems.map { ci ->
                BookingCartItemDto(
                    id = ci.item.id,
                    name = ci.item.name,
                    qty = ci.safeQuantity,
                    price = ci.item.sellingPrice.coerceAtLeast(0L),
                    checked = true,
                    isService = SparePartRecommendationEngine.resolveDisplayCategory(ci.item)
                        .equals("Jasa", ignoreCase = true),
                )
            }
        }
        val displaySummary = serviceSummary.trim().ifBlank {
            if (mappedItems.isNotEmpty()) {
                mappedItems.joinToString(", ") { item ->
                    if (item.safeQty > 1) "${item.safeName} (${item.safeQty}x)" else item.safeName
                }
            } else {
                "Booking Servis Bengkel"
            }
        }
        submittedBookingPayloads.add(
            SubmittedBookingCapture(
                userId = userId,
                workshopId = workshop.id,
                plateNumber = vehicle.plateNumber,
                customerName = customerName,
                customerPhone = customerPhone,
                complaint = serviceSummary.trim(),
                status = "queued",
                vehicleBrand = vehicleBrand?.trim()?.takeIf { it.isNotBlank() },
                vehicleModel = vehicleModel?.trim()?.takeIf { it.isNotBlank() },
                vehicleType = vehicleType?.trim()?.takeIf { it.isNotBlank() },
                odometerKm = odometerKm?.coerceAtLeast(0),
                scheduledDate = scheduledDate?.trim()?.takeIf { it.isNotBlank() },
                scheduledTime = scheduledTime?.trim()?.takeIf { it.isNotBlank() },
                bookingItems = mappedItems,
                estimatedTotal = estimatedTotal?.takeIf { it >= 0L },
            )
        )
        val booking = ActiveBooking(
            id = "book-${idSeq++}",
            vehicleId = vehicle.id,
            workshopName = workshop.name,
            serviceSummary = displaySummary,
            estimatedCost = estimatedTotal ?: estimatedCost,
            status = "queued",
            scheduledDate = scheduledDate?.trim()?.takeIf { it.isNotBlank() },
            scheduledTime = scheduledTime?.trim()?.takeIf { it.isNotBlank() },
        )
        activeBookingsByVehicle[vehicle.id] = booking
        return booking
    }

    override suspend fun cancelBooking(bookingId: String, userId: String) {
        failNextActionError?.let { err ->
            failNextActionError = null
            throw err
        }
        val key = activeBookingsByVehicle.entries.firstOrNull { it.value.id == bookingId }?.key
        if (key != null) {
            activeBookingsByVehicle.remove(key)
        }
    }

    override fun clearLocalCache() {
        vehicles.clear()
        components.clear()
        serviceRecords.clear()
        activeBookingsByVehicle.clear()
        workshopRecommendations.clear()
        servicedComponentUpdates.clear()
    }
}
