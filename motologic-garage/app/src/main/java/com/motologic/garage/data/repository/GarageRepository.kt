package com.motologic.garage.data.repository

import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.data.model.WorkshopPartnersLoadResult
import com.motologic.garage.data.model.WorkshopSyncResult
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.util.IsoTimestampParser
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter

interface GarageRepository {
    suspend fun getVehicles(userId: String): List<Vehicle>
    suspend fun getComponents(vehicleId: String): List<VehicleComponent>
    suspend fun getServiceRecords(vehicleId: String): List<ServiceRecord>
    suspend fun getWorkshopPartners(): WorkshopPartnersLoadResult
    suspend fun getActiveBookings(userId: String, vehicles: List<Vehicle>): Map<String, ActiveBooking>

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
    private val remoteWorkshopTransactions = mutableListOf<WorkshopTransactionSyncDto>()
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
    )

    init {
        if (!seedInitialData) {
            vehicles.clear()
            components.clear()
            serviceRecords.clear()
        }
    }

    fun seedWorkshopTransactions(items: List<WorkshopTransactionSyncDto>) {
        remoteWorkshopTransactions.clear()
        remoteWorkshopTransactions.addAll(items)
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
    ): Map<String, ActiveBooking> = activeBookingsByVehicle.toMap()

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
        val existingTxIds = serviceRecords
            .filter { it.vehicleId == vehicle.id }
            .mapNotNull { it.externalTransactionId }
            .toMutableSet()

        var added = 0
        matched.forEach { tx ->
            if (tx.id !in existingTxIds) {
                existingTxIds.add(tx.id)
                serviceRecords.add(
                    0,
                    ServiceRecord(
                        id = "rec-${idSeq++}",
                        vehicleId = vehicle.id,
                        dateMillis = IsoTimestampParser.parseToMillis(tx.createdAt),
                        odometerKm = vehicle.odometerKm,
                        serviceType = tx.resolvedTitle,
                        providerName = tx.resolvedWorkshopName,
                        isWorkshop = true,
                        cost = tx.totalAmount.toLong().coerceAtLeast(0L),
                        notes = tx.resolvedNotes,
                        source = ServiceRecordSource.WORKSHOP_SYNC,
                        externalTransactionId = tx.id,
                    )
                )
                added++
            }
        }
        return WorkshopSyncResult(
            newlySyncedCount = added,
            matchedTransactionCount = matched.size,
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
        submittedBookingPayloads.add(
            SubmittedBookingCapture(
                userId = userId,
                workshopId = workshop.id,
                plateNumber = vehicle.plateNumber,
                customerName = customerName,
                customerPhone = customerPhone,
                complaint = serviceSummary,
                status = "queued",
            )
        )
        val booking = ActiveBooking(
            id = "book-${idSeq++}",
            vehicleId = vehicle.id,
            workshopName = workshop.name,
            serviceSummary = serviceSummary,
            estimatedCost = estimatedCost,
            status = "queued",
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
    }
}
