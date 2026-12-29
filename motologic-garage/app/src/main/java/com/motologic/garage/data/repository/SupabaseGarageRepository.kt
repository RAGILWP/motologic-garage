package com.motologic.garage.data.repository

import com.motologic.garage.data.SupabaseClientProvider
import com.motologic.garage.data.local.GarageDao
import com.motologic.garage.data.local.GaragePreferencesStore
import com.motologic.garage.data.local.toDomain
import com.motologic.garage.data.local.toEntity
import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.model.GarageComponentDto
import com.motologic.garage.data.model.GarageComponentInsertDto
import com.motologic.garage.data.model.GarageComponentResetUpdateDto
import com.motologic.garage.data.model.GarageServiceRecordDto
import com.motologic.garage.data.model.GarageServiceRecordInsertDto
import com.motologic.garage.data.model.GarageVehicleDto
import com.motologic.garage.data.model.GarageVehicleInsertDto
import com.motologic.garage.data.model.GarageVehicleOdometerUpdateDto
import com.motologic.garage.data.model.PublicWorkshopRpcDto
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkOrderBookingDto
import com.motologic.garage.data.model.WorkOrderBookingInsertDto
import com.motologic.garage.data.model.WorkOrderCancelUpdateDto
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.data.model.WorkshopPartnersLoadResult
import com.motologic.garage.data.model.WorkshopSyncResult
import com.motologic.garage.data.model.WorkshopTableDto
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.util.IsoTimestampParser
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Implementasi live Supabase untuk MotoLogic Garage dengan dukungan cache offline-first Room
 * dan pencatatan waktu sinkronisasi terakhir via DataStore.
 * - Tabel Garage: `garage_vehicles`, `garage_components`, `garage_service_records`
 * - Integrasi Workshop: `workshops`, `work_orders`, `transactions` + `transaction_items`
 */
class SupabaseGarageRepository(
    private val garageDao: GarageDao? = null,
    private val preferencesStore: GaragePreferencesStore? = null,
) : GarageRepository {

    private val cacheCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client
        get() = SupabaseClientProvider.client

    override suspend fun getVehicles(userId: String): List<Vehicle> {
        return try {
            val rows = client.from("garage_vehicles")
                .select(
                    columns = Columns.list(
                        "id",
                        "user_id",
                        "brand",
                        "model",
                        "plate_number",
                        "body_type",
                        "odometer_km",
                        "created_at",
                    )
                ) {
                    filter {
                        eq("user_id", userId)
                    }
                    order(column = "created_at", order = Order.ASCENDING)
                }
                .decodeList<GarageVehicleDto>()

            val domainVehicles = rows.map { it.toDomain() }.toList()
            val nowMillis = System.currentTimeMillis()
            garageDao?.let { dao ->
                runCatching {
                    dao.syncVehiclesForUser(
                        userId = userId,
                        vehicles = domainVehicles.mapIndexed { idx, vehicle ->
                            vehicle.toEntity(userId = userId, updatedAtMillis = nowMillis + idx)
                        },
                    )
                }
            }
            preferencesStore?.let { prefs ->
                runCatching { prefs.setLastSyncedAtMillis(nowMillis) }
            }
            domainVehicles
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = garageDao?.let { dao ->
                runCatching { dao.getVehiclesOnce(userId).map { it.toDomain() }.toList() }.getOrNull()
            }.orEmpty()
            if (cached.isNotEmpty()) cached else throw e
        }
    }

    override suspend fun getComponents(vehicleId: String): List<VehicleComponent> {
        return try {
            val rows = client.from("garage_components")
                .select(
                    columns = Columns.list(
                        "id",
                        "vehicle_id",
                        "name",
                        "category",
                        "last_service_km",
                        "interval_km",
                        "interval_months",
                        "last_service_date",
                    )
                ) {
                    filter {
                        eq("vehicle_id", vehicleId)
                    }
                }
                .decodeList<GarageComponentDto>()

            val domainComponents = rows.map { it.toDomain() }.toList()
            garageDao?.let { dao ->
                runCatching {
                    dao.replaceComponentsForVehicle(
                        vehicleId = vehicleId,
                        components = domainComponents.map { it.toEntity() },
                    )
                }
            }
            domainComponents
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = garageDao?.let { dao ->
                runCatching { dao.getComponentsOnce(vehicleId).map { it.toDomain() }.toList() }.getOrNull()
            }.orEmpty()
            if (cached.isNotEmpty()) cached else throw e
        }
    }

    override suspend fun getServiceRecords(vehicleId: String): List<ServiceRecord> {
        return try {
            val rows = client.from("garage_service_records")
                .select(
                    columns = Columns.list(
                        "id",
                        "vehicle_id",
                        "service_date",
                        "odometer_km",
                        "title",
                        "workshop_name",
                        "cost",
                        "notes",
                        "source",
                        "external_transaction_id",
                    )
                ) {
                    filter {
                        eq("vehicle_id", vehicleId)
                    }
                    order(column = "service_date", order = Order.DESCENDING)
                    limit(100)
                }
                .decodeList<GarageServiceRecordDto>()

            val domainRecords = rows.map { it.toDomain() }.toList()
            garageDao?.let { dao ->
                runCatching {
                    dao.replaceServiceRecordsForVehicle(
                        vehicleId = vehicleId,
                        records = domainRecords.map { it.toEntity() },
                    )
                }
            }
            domainRecords
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = garageDao?.let { dao ->
                runCatching { dao.getServiceRecordsOnce(vehicleId).map { it.toDomain() }.toList() }.getOrNull()
            }
            if (cached != null && (cached.isNotEmpty() || garageDao?.getVehicleById(vehicleId) != null)) {
                cached
            } else {
                throw e
            }
        }
    }

    override suspend fun getWorkshopPartners(): WorkshopPartnersLoadResult {
        val fromRpc = try {
            client.postgrest
                .rpc("get_public_workshops")
                .decodeList<PublicWorkshopRpcDto>()
                .map { dto ->
                    val queueCount = dto.activeQueueCount.toInt().coerceAtLeast(0)
                    WorkshopPartner(
                        id = dto.id,
                        name = dto.name?.trim()?.takeIf { it.isNotBlank() } ?: "Bengkel Mitra MotoLogic",
                        address = dto.address?.trim()?.takeIf { it.isNotBlank() }
                            ?: "Alamat bengkel belum dilengkapi",
                        distanceKm = null,
                        activeQueueCount = queueCount,
                        queueStatus = ComponentHealthCalculator.resolveQueueStatus(queueCount),
                        isLivePartner = true,
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (!fromRpc.isNullOrEmpty()) {
            return WorkshopPartnersLoadResult(workshops = fromRpc.toList(), isFallback = false)
        }

        val fromTable = try {
            client.from("workshops")
                .select(columns = Columns.list("id", "name", "address")) {
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<WorkshopTableDto>()
                .map { dto ->
                    WorkshopPartner(
                        id = dto.id,
                        name = dto.name?.trim()?.takeIf { it.isNotBlank() } ?: "Bengkel Mitra MotoLogic",
                        address = dto.address?.trim()?.takeIf { it.isNotBlank() }
                            ?: "Alamat bengkel belum dilengkapi",
                        distanceKm = null,
                        activeQueueCount = 0,
                        queueStatus = ComponentHealthCalculator.resolveQueueStatus(0),
                        isLivePartner = true,
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (!fromTable.isNullOrEmpty()) {
            return WorkshopPartnersLoadResult(workshops = fromTable.toList(), isFallback = false)
        }

        return WorkshopPartnersLoadResult(
            workshops = fallbackOfflineWorkshops(),
            isFallback = true,
        )
    }

    override suspend fun getActiveBookings(
        userId: String,
        vehicles: List<Vehicle>,
    ): Map<String, ActiveBooking> {
        if (vehicles.isEmpty()) return emptyMap()

        val rows = try {
            client.from("work_orders")
                .select(
                    columns = Columns.raw(
                        "id, workshop_id, nopol, complaint, status, created_at, workshops(name)"
                    )
                ) {
                    filter {
                        eq("created_by", userId)
                        isIn("status", listOf("queued", "in_progress"))
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                    limit(20)
                }
                .decodeList<WorkOrderBookingDto>()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            try {
                client.from("work_orders")
                    .select(columns = Columns.list("id", "workshop_id", "nopol", "complaint", "status", "created_at")) {
                        filter {
                            eq("created_by", userId)
                            isIn("status", listOf("queued", "in_progress"))
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                        limit(20)
                    }
                    .decodeList<WorkOrderBookingDto>()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                emptyList()
            }
        }

        val mapped = linkedMapOf<String, ActiveBooking>()
        for (row in rows) {
            val matchedVehicle = vehicles.firstOrNull { PlateNumberFormatter.isSamePlate(it.plateNumber, row.nopol) }
                ?: continue
            if (matchedVehicle.id !in mapped) {
                mapped[matchedVehicle.id] = ActiveBooking(
                    id = row.id,
                    vehicleId = matchedVehicle.id,
                    workshopName = row.workshop?.name?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Bengkel Mitra MotoLogic",
                    serviceSummary = row.complaint.ifBlank { "Booking Servis Bengkel" },
                    estimatedCost = 0L,
                    status = row.status,
                )
            }
        }
        return mapped.toMap()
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
        val formattedPlate = PlateNumberFormatter.format(plateNumber)
            .ifBlank { plateNumber.trim().uppercase() }

        val insertPayload = GarageVehicleInsertDto(
            userId = userId,
            brand = brand.trim(),
            model = model.trim(),
            plateNumber = formattedPlate,
            bodyType = bodyType.name,
            odometerKm = odometerKm.coerceAtLeast(0),
        )

        val createdVehicle = client.from("garage_vehicles")
            .insert(insertPayload) {
                select()
            }
            .decodeSingle<GarageVehicleDto>()

        val nowIso = IsoTimestampParser.formatIsoUtc(nowMillis)
        val defaultComponents = ComponentHealthCalculator.defaultComponentsFor(bodyType).map { spec ->
            GarageComponentInsertDto(
                vehicleId = createdVehicle.id,
                name = spec.name,
                category = spec.category,
                lastServiceKm = odometerKm.coerceAtLeast(0),
                intervalKm = spec.intervalKm,
                intervalMonths = spec.intervalMonths,
                lastServiceDate = nowIso,
            )
        }

        client.from("garage_components").insert(defaultComponents)
        val domainVehicle = createdVehicle.toDomain()
        garageDao?.let { dao ->
            runCatching { dao.upsertVehicles(listOf(domainVehicle.toEntity(userId, nowMillis))) }
        }
        preferencesStore?.let { prefs ->
            runCatching { prefs.setLastSyncedAtMillis(nowMillis) }
        }
        return domainVehicle
    }

    override suspend fun updateOdometer(vehicleId: String, newOdometerKm: Int): Vehicle? {
        val updated = client.from("garage_vehicles")
            .update(GarageVehicleOdometerUpdateDto(odometerKm = newOdometerKm.coerceAtLeast(0))) {
                filter {
                    eq("id", vehicleId)
                }
                select()
            }
            .decodeList<GarageVehicleDto>()
            .firstOrNull()

        val domainUpdated = updated?.toDomain()
        if (domainUpdated != null) {
            garageDao?.let { dao ->
                runCatching {
                    val existing = dao.getVehicleById(vehicleId)
                    if (existing != null) {
                        dao.updateVehicle(
                            existing.copy(
                                odometerKm = domainUpdated.odometerKm,
                                updatedAtMillis = System.currentTimeMillis(),
                            )
                        )
                    }
                }
            }
            preferencesStore?.let { prefs ->
                runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
            }
        }
        return domainUpdated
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
        val nowIso = IsoTimestampParser.formatIsoUtc(nowMillis)

        client.from("garage_components")
            .update(
                GarageComponentResetUpdateDto(
                    lastServiceKm = currentOdometerKm.coerceAtLeast(0),
                    lastServiceDate = nowIso,
                )
            ) {
                filter {
                    eq("id", component.id)
                }
            }

        val resolvedProvider = providerName.trim().ifBlank {
            if (isWorkshop) "Bengkel Mitra" else "Catat Mandiri"
        }
        val insertRecord = GarageServiceRecordInsertDto(
            vehicleId = component.vehicleId,
            serviceDate = nowIso,
            odometerKm = currentOdometerKm.coerceAtLeast(0),
            title = "Servis ${component.name}",
            workshopName = resolvedProvider,
            cost = cost.coerceAtLeast(0L),
            notes = notes.trim(),
            source = ServiceRecordSource.MANUAL.dbValue,
            externalTransactionId = null,
        )

        val createdRecord = client.from("garage_service_records")
            .insert(insertRecord) {
                select()
            }
            .decodeSingle<GarageServiceRecordDto>()

        val domainRecord = createdRecord.toDomain()
        garageDao?.let { dao ->
            runCatching {
                dao.updateComponent(
                    component.copy(
                        lastServiceKm = currentOdometerKm.coerceAtLeast(0),
                        lastServiceDateMillis = nowMillis,
                    ).toEntity()
                )
                dao.insertServiceRecord(domainRecord.toEntity())
            }
        }
        preferencesStore?.let { prefs ->
            runCatching { prefs.setLastSyncedAtMillis(nowMillis) }
        }
        return domainRecord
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
        val resolvedProvider = providerName.trim().ifBlank {
            if (isWorkshop) "Bengkel Umum" else "Catat Mandiri"
        }

        val payload = GarageServiceRecordInsertDto(
            vehicleId = vehicleId,
            serviceDate = IsoTimestampParser.formatIsoUtc(dateMillis),
            odometerKm = odometerKm.coerceAtLeast(0),
            title = serviceType.trim(),
            workshopName = resolvedProvider,
            cost = cost.coerceAtLeast(0L),
            notes = notes.trim(),
            source = ServiceRecordSource.MANUAL.dbValue,
            externalTransactionId = null,
        )

        val created = client.from("garage_service_records")
            .insert(payload) {
                select()
            }
            .decodeSingle<GarageServiceRecordDto>()

        val domainRecord = created.toDomain()
        garageDao?.let { dao ->
            runCatching { dao.insertServiceRecord(domainRecord.toEntity()) }
        }
        preferencesStore?.let { prefs ->
            runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
        }
        return domainRecord
    }

    override suspend fun syncWorkshopTransactions(vehicle: Vehicle): WorkshopSyncResult {
        val candidateTransactions = try {
            client.from("transactions")
                .select(
                    columns = Columns.raw(
                        "id, created_at, nopol, total_amount, status, workshop_id, " +
                            "workshops(name), " +
                            "transaction_items(snapshot_name, snapshot_price, quantity)"
                    )
                ) {
                    filter {
                        eq("status", "completed")
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                    limit(100)
                }
                .decodeList<WorkshopTransactionSyncDto>()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            client.from("transactions")
                .select(
                    columns = Columns.raw(
                        "id, created_at, nopol, total_amount, status, workshop_id, " +
                            "transaction_items(snapshot_name, snapshot_price, quantity)"
                    )
                ) {
                    filter {
                        eq("status", "completed")
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                    limit(100)
                }
                .decodeList<WorkshopTransactionSyncDto>()
        }

        val matched = candidateTransactions.filter { tx ->
            PlateNumberFormatter.isSamePlate(tx.nopol, vehicle.plateNumber)
        }
        if (matched.isEmpty()) {
            preferencesStore?.let { prefs ->
                runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
            }
            return WorkshopSyncResult(newlySyncedCount = 0, matchedTransactionCount = 0)
        }

        val existingRecords = getServiceRecords(vehicle.id)
        val existingTxIds = existingRecords.mapNotNull { it.externalTransactionId }.toSet()

        val newPayloads = matched
            .filter { it.id !in existingTxIds }
            .map { tx ->
                val dateIso = tx.createdAt?.takeIf { it.isNotBlank() }
                    ?: IsoTimestampParser.formatIsoUtc(System.currentTimeMillis())
                GarageServiceRecordInsertDto(
                    vehicleId = vehicle.id,
                    serviceDate = dateIso,
                    odometerKm = vehicle.odometerKm,
                    title = tx.resolvedTitle,
                    workshopName = tx.resolvedWorkshopName,
                    cost = tx.totalAmount.toLong().coerceAtLeast(0L),
                    notes = tx.resolvedNotes,
                    source = ServiceRecordSource.WORKSHOP_SYNC.dbValue,
                    externalTransactionId = tx.id,
                )
            }

        if (newPayloads.isNotEmpty()) {
            client.from("garage_service_records").insert(newPayloads)
        }
        preferencesStore?.let { prefs ->
            runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
        }

        return WorkshopSyncResult(
            newlySyncedCount = newPayloads.size,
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
        if (!workshop.isLivePartner) {
            throw IllegalStateException(
                "Daftar bengkel sedang dalam mode fallback/offline. Segarkan daftar bengkel saat terhubung internet untuk mengirim booking langsung."
            )
        }

        val insertPayload = WorkOrderBookingInsertDto(
            workshopId = workshop.id,
            nopol = vehicle.plateNumber,
            customerName = customerName.trim().takeIf { it.isNotBlank() },
            whatsapp = customerPhone?.trim()?.takeIf { it.isNotBlank() },
            complaint = serviceSummary.trim(),
            status = "queued",
            createdBy = userId,
        )

        val inserted = client.from("work_orders")
            .insert(insertPayload) {
                select()
            }
            .decodeSingle<WorkOrderBookingDto>()

        return ActiveBooking(
            id = inserted.id,
            vehicleId = vehicle.id,
            workshopName = workshop.name,
            serviceSummary = serviceSummary,
            estimatedCost = estimatedCost,
            status = inserted.status,
        )
    }

    override suspend fun cancelBooking(bookingId: String, userId: String) {
        client.from("work_orders")
            .update(WorkOrderCancelUpdateDto(status = "cancelled")) {
                filter {
                    eq("id", bookingId)
                    eq("created_by", userId)
                }
            }
    }

    override fun clearLocalCache() {
        garageDao?.let { dao ->
            cacheCleanupScope.launch {
                runCatching { dao.clearAllCachedVehicles() }
            }
        }
    }

    private fun GarageVehicleDto.toDomain(): Vehicle = Vehicle(
        id = id,
        brand = brand,
        model = model,
        plateNumber = plateNumber,
        bodyType = VehicleBodyType.fromDbValue(bodyType),
        odometerKm = odometerKm.coerceAtLeast(0),
    )

    private fun GarageComponentDto.toDomain(): VehicleComponent = VehicleComponent(
        id = id,
        vehicleId = vehicleId,
        name = name,
        category = category,
        lastServiceKm = lastServiceKm.coerceAtLeast(0),
        lastServiceDateMillis = IsoTimestampParser.parseToMillis(lastServiceDate),
        intervalKm = intervalKm.coerceAtLeast(1),
        intervalMonths = intervalMonths.coerceAtLeast(1),
    )

    private fun GarageServiceRecordDto.toDomain(): ServiceRecord {
        val parsedSource = ServiceRecordSource.fromDbValue(source)
        val isWorkshopProvider = parsedSource == ServiceRecordSource.WORKSHOP_SYNC ||
            !workshopName.equals("Catat Mandiri", ignoreCase = true)
        return ServiceRecord(
            id = id,
            vehicleId = vehicleId,
            dateMillis = IsoTimestampParser.parseToMillis(serviceDate),
            odometerKm = odometerKm.coerceAtLeast(0),
            serviceType = title,
            providerName = workshopName.ifBlank { "Catat Mandiri" },
            isWorkshop = isWorkshopProvider,
            cost = cost.coerceAtLeast(0L),
            notes = notes,
            source = parsedSource,
            externalTransactionId = externalTransactionId,
        )
    }

    private fun fallbackOfflineWorkshops(): List<WorkshopPartner> = listOf(
        WorkshopPartner(
            id = "offline-ws-1",
            name = "MotoLogic Workshop Pusat (Contoh)",
            address = "Hubungkan internet & jalankan skema Supabase untuk memuat bengkel aktif",
            distanceKm = null,
            activeQueueCount = 0,
            queueStatus = ComponentHealthCalculator.resolveQueueStatus(0),
            isLivePartner = false,
        ),
    )
}
