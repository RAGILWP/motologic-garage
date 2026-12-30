package com.motologic.garage.data.repository

import android.util.Log
import com.motologic.garage.data.SupabaseClientProvider
import com.motologic.garage.data.local.GarageDao
import com.motologic.garage.data.local.GaragePreferencesStore
import com.motologic.garage.data.local.toDomain
import com.motologic.garage.data.local.toEntity
import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.model.BookingCartItemDto
import com.motologic.garage.data.model.CatalogCartItem
import com.motologic.garage.data.model.CatalogStockStatus
import com.motologic.garage.data.model.GarageComponentDto
import com.motologic.garage.data.model.GarageComponentInsertDto
import com.motologic.garage.data.model.GarageComponentResetUpdateDto
import com.motologic.garage.data.model.GarageServiceRecordBackfillDto
import com.motologic.garage.data.model.GarageServiceRecordDto
import com.motologic.garage.data.model.GarageServiceRecordInsertDto
import com.motologic.garage.data.model.GarageServiceRecordLegacyInsertDto
import com.motologic.garage.data.model.GarageVehicleDto
import com.motologic.garage.data.model.GarageVehicleInsertDto
import com.motologic.garage.data.model.GarageVehicleOdometerUpdateDto
import com.motologic.garage.data.model.PublicWorkshopRpcDto
import com.motologic.garage.data.model.RiderNextServiceRecommendationRpcDto
import com.motologic.garage.data.model.RiderServicedComponentUpdateRpcDto
import com.motologic.garage.data.model.RiderWorkOrderDetailDto
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkOrderBookingDto
import com.motologic.garage.data.model.WorkOrderBookingLegacyInsertDto
import com.motologic.garage.data.model.WorkOrderBookingVehicleSnapshotInsertDto
import com.motologic.garage.data.model.WorkOrderCancelUpdateDto
import com.motologic.garage.data.model.WorkshopCatalogItem
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.data.model.WorkshopPartnersLoadResult
import com.motologic.garage.data.model.WorkshopPublicCatalogRpcDto
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import com.motologic.garage.data.model.WorkshopServicedComponentUpdate
import com.motologic.garage.data.model.WorkshopSyncResult
import com.motologic.garage.data.model.WorkshopTableDto
import com.motologic.garage.data.model.WorkshopTransactionSyncDto
import com.motologic.garage.data.util.IsoTimestampParser
import com.motologic.garage.domain.ActiveBookingStatusPolicy
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter
import com.motologic.garage.domain.SparePartRecommendationEngine
import com.motologic.garage.domain.WorkshopComponentMatcher
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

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

    @Volatile
    private var lastKnownVehicles: List<Vehicle> = emptyList()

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
            lastKnownVehicles = domainVehicles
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
            if (cached.isNotEmpty()) {
                lastKnownVehicles = cached
                cached
            } else {
                throw e
            }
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
            val rows = try {
                client.from("garage_service_records")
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
                            "complaint",
                            "mechanic_notes",
                            "mechanic_name",
                        )
                    ) {
                        filter {
                            eq("vehicle_id", vehicleId)
                        }
                        order(column = "service_date", order = Order.DESCENDING)
                        limit(100)
                    }
                    .decodeList<GarageServiceRecordDto>()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Fallback aman jika kolom complaint/mechanic_notes/mechanic_name belum dimigrasi di Supabase
                client.from("garage_service_records")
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
            }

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
                        "id, workshop_id, nopol, complaint, status, transaction_id, " +
                            "scheduled_date, scheduled_time, created_at, workshops(name)"
                    )
                ) {
                    filter {
                        eq("created_by", userId)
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
                    .select(
                        columns = Columns.raw(
                            "id, workshop_id, nopol, complaint, status, transaction_id, created_at, workshops(name)"
                        )
                    ) {
                        filter {
                            eq("created_by", userId)
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                        limit(20)
                    }
                    .decodeList<WorkOrderBookingDto>()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                try {
                    client.from("work_orders")
                        .select(
                            columns = Columns.list(
                                "id",
                                "workshop_id",
                                "nopol",
                                "complaint",
                                "status",
                                "transaction_id",
                                "created_at",
                            )
                        ) {
                            filter {
                                eq("created_by", userId)
                            }
                            order(column = "created_at", order = Order.DESCENDING)
                            limit(20)
                        }
                        .decodeList<WorkOrderBookingDto>()
                } catch (ce2: CancellationException) {
                    throw ce2
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }

        val mapped = linkedMapOf<String, ActiveBooking>()
        for (row in rows) {
            if (!ActiveBookingStatusPolicy.isActive(row.status, row.transactionId)) continue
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
                    transactionId = row.transactionId,
                    scheduledDate = row.scheduledDate?.trim()?.take(10)?.takeIf { it.isNotBlank() },
                    scheduledTime = row.scheduledTime?.trim()?.takeIf { it.isNotBlank() },
                )
            }
        }
        return mapped.toMap()
    }

    override suspend fun getWorkshopServiceRecommendations(): List<WorkshopServiceRecommendation> {
        return try {
            val rows = client.postgrest
                .rpc("get_rider_next_service_recommendations")
                .decodeList<RiderNextServiceRecommendationRpcDto>()

            val vehiclesSnapshot = lastKnownVehicles
            rows.mapNotNull { dto ->
                val resolvedVehicleId = dto.vehicleId?.trim()?.takeIf { it.isNotBlank() }
                    ?: vehiclesSnapshot.firstOrNull {
                        PlateNumberFormatter.isSamePlate(it.plateNumber, dto.nopol)
                    }?.id
                    ?: return@mapNotNull null

                val recommendation = WorkshopServiceRecommendation(
                    vehicleId = resolvedVehicleId,
                    workOrderId = dto.workOrderId,
                    workshopId = dto.workshopId?.trim()?.takeIf { it.isNotBlank() },
                    workshopName = dto.workshopName?.trim()?.takeIf { it.isNotBlank() },
                    mechanicName = dto.mechanicName?.trim()?.takeIf { it.isNotBlank() },
                    nextServiceNote = dto.nextServiceNote?.trim()?.takeIf { it.isNotBlank() },
                    nextServiceKm = dto.nextServiceKm?.takeIf { it > 0 },
                    nextServiceDate = dto.nextServiceDate?.trim()?.take(10)?.takeIf { it.isNotBlank() },
                    nextServiceEstimatedPrice = dto.nextServiceEstimatedPrice?.takeIf { it >= 0L },
                    recordedOdometerKm = dto.recordedOdometerKm?.takeIf { it >= 0 },
                    updatedAt = dto.updatedAt?.trim()?.takeIf { it.isNotBlank() },
                )
                recommendation.takeIf { it.hasContent }
            }.toList()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Fallback aman bila RPC get_rider_next_service_recommendations belum dipasang di Supabase
            emptyList()
        }
    }

    override suspend fun getWorkshopServicedComponentUpdates(): List<WorkshopServicedComponentUpdate> {
        return try {
            client.postgrest
                .rpc("get_rider_serviced_component_updates")
                .decodeList<RiderServicedComponentUpdateRpcDto>()
                .mapNotNull { dto ->
                    val woId = dto.workOrderId?.trim().orEmpty()
                    val vehId = dto.vehicleId?.trim()?.takeIf { it.isNotBlank() }
                    val plate = dto.nopol?.trim().orEmpty()
                    if (woId.isBlank() && vehId == null && plate.isBlank()) return@mapNotNull null
                    WorkshopServicedComponentUpdate(
                        workOrderId = woId.ifBlank { "wo-${vehId ?: plate}" },
                        vehicleId = vehId,
                        transactionId = dto.transactionId?.trim()?.takeIf { it.isNotBlank() },
                        nopol = plate,
                        workshopName = dto.workshopName?.trim()?.takeIf { it.isNotBlank() },
                        mechanicName = dto.mechanicName?.trim()?.takeIf { it.isNotBlank() },
                        odometerKm = dto.odometerKm?.takeIf { it >= 0 },
                        servicedComponents = dto.servicedComponents
                            .orEmpty()
                            .map { it.trim() }
                            .filter { it.isNotBlank() },
                        bookingItems = dto.bookingItems.orEmpty(),
                        updatedAt = dto.updatedAt?.trim()?.takeIf { it.isNotBlank() },
                    )
                }
                .toList()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logSyncWarning("Gagal memuat get_rider_serviced_component_updates: ${e.message}", e)
            emptyList()
        }
    }

    override suspend fun getWorkshopPublicCatalog(workshopId: String): List<WorkshopCatalogItem> {
        if (workshopId.isBlank() || workshopId.startsWith("offline-")) return emptyList()
        return try {
            val params = buildJsonObject {
                put("p_workshop_id", workshopId)
            }
            client.postgrest
                .rpc(
                    function = "get_workshop_public_catalog",
                    parameters = params,
                )
                .decodeList<WorkshopPublicCatalogRpcDto>()
                .map { dto ->
                    val cleanedTypes = dto.compatibleVehicleTypes
                        .orEmpty()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .ifEmpty { listOf("Universal") }
                    WorkshopCatalogItem(
                        id = dto.id,
                        workshopId = dto.workshopId.ifBlank { workshopId },
                        name = dto.name.trim().ifBlank { "Item Bengkel" },
                        category = dto.category.trim().ifBlank { "Sparepart" },
                        sellingPrice = dto.sellingPrice.coerceAtLeast(0L),
                        stockQty = dto.stockQty.coerceAtLeast(0),
                        stockStatus = CatalogStockStatus.fromDbValue(dto.stockStatus, dto.stockQty),
                        compatibleVehicleTypes = cleanedTypes,
                        compatibleModels = dto.compatibleModels?.trim()?.takeIf { it.isNotBlank() },
                        description = dto.description?.trim()?.takeIf { it.isNotBlank() },
                    )
                }
                .toList()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Fallback aman bila RPC get_workshop_public_catalog belum dipasang di Supabase
            emptyList()
        }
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

    override suspend fun updateComponent(component: VehicleComponent): VehicleComponent {
        val sanitized = component.copy(
            name = component.name.trim().ifBlank { component.name },
            intervalKm = component.intervalKm.coerceAtLeast(1),
            intervalMonths = component.intervalMonths.coerceAtLeast(1),
            lastServiceKm = component.lastServiceKm.coerceAtLeast(0),
        )
        // 1. Perbarui Room lokal terlebih dahulu agar tetap tersimpan walau offline
        val localUpdated = garageDao?.let { dao ->
            runCatching {
                dao.updateComponent(sanitized.toEntity())
                true
            }.getOrDefault(false)
        } ?: false

        // 2. Sinkronkan ke Supabase dengan payload eksplisit & fallback aman bila offline / kolom belum tersedia
        val lastDateIso = IsoTimestampParser.formatIsoUtc(sanitized.lastServiceDateMillis)
        val fullPayload = buildJsonObject {
            put("name", sanitized.name)
            put("category", sanitized.category)
            put("interval_km", sanitized.intervalKm)
            put("last_service_km", sanitized.lastServiceKm)
            put("last_service_date", lastDateIso)
        }
        try {
            client.from("garage_components")
                .update(fullPayload) {
                    filter {
                        eq("id", sanitized.id)
                    }
                }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            val minimalPayload = buildJsonObject {
                put("name", sanitized.name)
                put("interval_km", sanitized.intervalKm)
                put("last_service_km", sanitized.lastServiceKm)
            }
            try {
                client.from("garage_components")
                    .update(minimalPayload) {
                        filter {
                            eq("id", sanitized.id)
                        }
                    }
            } catch (ce2: CancellationException) {
                throw ce2
            } catch (e2: Exception) {
                logSyncWarning("Gagal sinkronisasi updateComponent(${sanitized.id}) ke Supabase: ${e2.message}", e2)
            }
        }

        preferencesStore?.let { prefs ->
            runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
        }
        return sanitized
    }

    override suspend fun deleteComponent(componentId: String) {
        if (componentId.isBlank()) return
        garageDao?.let { dao ->
            runCatching { dao.deleteComponentById(componentId) }
        }
        try {
            client.from("garage_components")
                .delete {
                    filter {
                        eq("id", componentId)
                    }
                }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logSyncWarning("Gagal menghapus komponen $componentId di Supabase: ${e.message}", e)
        }
    }

    override suspend fun deleteVehicle(vehicleId: String, userId: String): Result<Unit> {
        if (vehicleId.isBlank() || userId.isBlank()) {
            return Result.failure(IllegalArgumentException("Data kendaraan tidak valid."))
        }
        return try {
            // Hapus komponen terkait terlebih dahulu (aman walaupun FK ON DELETE CASCADE sudah aktif)
            runCatching {
                client.from("garage_components")
                    .delete {
                        filter {
                            eq("vehicle_id", vehicleId)
                        }
                    }
            }
            // Hapus baris kendaraan dengan filter multi-tenant id + user_id
            client.from("garage_vehicles")
                .delete {
                    filter {
                        eq("id", vehicleId)
                        eq("user_id", userId)
                    }
                }

            // Bersihkan cache Room lokal (komponen, riwayat, & kendaraan)
            garageDao?.let { dao ->
                runCatching {
                    dao.deleteComponentsByVehicleId(vehicleId)
                    dao.clearServiceRecordsForVehicle(vehicleId)
                    dao.deleteVehicleById(vehicleId)
                }
            }
            lastKnownVehicles = lastKnownVehicles.filterNot { it.id == vehicleId }
            preferencesStore?.let { prefs ->
                runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logSyncWarning("Gagal menghapus kendaraan $vehicleId: ${e.message}", e)
            Result.failure(e)
        }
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

        // Ambil detail Work Order (keluhan, catatan mekanik, nama mekanik) via RPC aman (graceful fallback)
        val workOrderDetailsByTxId = fetchRiderWorkOrderDetails(matched.map { it.id })

        val existingRecords = getServiceRecords(vehicle.id)
        val existingByTxId = existingRecords
            .mapNotNull { rec -> rec.externalTransactionId?.let { txId -> txId to rec } }
            .toMap()

        // 1. Insert transaksi baru + auto-reset komponen yang cocok
        val newTransactions = matched.filter { it.id !in existingByTxId }
        val newPayloads = newTransactions.map { tx ->
            val detail = workOrderDetailsByTxId[tx.id]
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
                complaint = detail?.complaint?.trim()?.takeIf { it.isNotBlank() },
                mechanicNotes = detail?.mechanicNotes?.trim()?.takeIf { it.isNotBlank() },
                mechanicName = detail?.mechanicName?.trim()?.takeIf { it.isNotBlank() },
            )
        }

        if (newPayloads.isNotEmpty()) {
            try {
                client.from("garage_service_records").insert(newPayloads)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Fallback bila kolom complaint/mechanic_notes/mechanic_name belum dijalankan di server
                val legacyPayloads = newPayloads.map { p ->
                    GarageServiceRecordLegacyInsertDto(
                        vehicleId = p.vehicleId,
                        serviceDate = p.serviceDate,
                        odometerKm = p.odometerKm,
                        title = p.title,
                        workshopName = p.workshopName,
                        cost = p.cost,
                        notes = p.notes,
                        source = p.source,
                        externalTransactionId = p.externalTransactionId,
                    )
                }
                client.from("garage_service_records").insert(legacyPayloads)
            }
        }

        // 2. Backfill detail Work Order pada nota lama yang sudah tersinkron tapi kolom detailnya masih kosong
        var backfilledCount = 0
        for (tx in matched) {
            val existing = existingByTxId[tx.id] ?: continue
            val detail = workOrderDetailsByTxId[tx.id] ?: continue

            val nextComplaint = existing.complaint?.takeIf { it.isNotBlank() }
                ?: detail.complaint?.trim()?.takeIf { it.isNotBlank() }
            val nextMechanicNotes = existing.mechanicNotes?.takeIf { it.isNotBlank() }
                ?: detail.mechanicNotes?.trim()?.takeIf { it.isNotBlank() }
            val nextMechanicName = existing.mechanicName?.takeIf { it.isNotBlank() }
                ?: detail.mechanicName?.trim()?.takeIf { it.isNotBlank() }

            val needsUpdate = nextComplaint != existing.complaint ||
                nextMechanicNotes != existing.mechanicNotes ||
                nextMechanicName != existing.mechanicName

            if (needsUpdate) {
                val updated = try {
                    client.from("garage_service_records")
                        .update(
                            GarageServiceRecordBackfillDto(
                                complaint = nextComplaint,
                                mechanicNotes = nextMechanicNotes,
                                mechanicName = nextMechanicName,
                            )
                        ) {
                            filter {
                                eq("id", existing.id)
                            }
                        }
                    true
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    false
                }
                if (updated) {
                    backfilledCount++
                }
            }
        }

        // 3. Auto-reset kesehatan komponen pada garage_components untuk transaksi bengkel baru
        val resetComponentNames = linkedSetOf<String>()
        if (newTransactions.isNotEmpty()) {
            val componentStateById = runCatching { getComponents(vehicle.id) }
                .getOrDefault(emptyList())
                .associateBy { it.id }
                .toMutableMap()

            if (componentStateById.isNotEmpty()) {
                // Urutkan dari yang paling lama ke terbaru agar tanggal/km akhir akurat
                val sortedNewTx = newTransactions.sortedBy {
                    IsoTimestampParser.parseToMillis(it.createdAt, fallbackMillis = 0L)
                }
                for (tx in sortedNewTx) {
                    val itemNames = buildList {
                        addAll(tx.items.map { it.snapshotName })
                        if (isEmpty()) add(tx.resolvedTitle)
                    }
                    val matchedComponents = WorkshopComponentMatcher.matchComponentsForServiceItems(
                        itemNames = itemNames,
                        existingComponents = componentStateById.values.toList(),
                    )
                    if (matchedComponents.isEmpty()) continue

                    val txDateMillis = IsoTimestampParser.parseToMillis(tx.createdAt)
                    val txDateIso = tx.createdAt?.takeIf { it.isNotBlank() }
                        ?: IsoTimestampParser.formatIsoUtc(txDateMillis)

                    for (comp in matchedComponents) {
                        val latestComp = componentStateById[comp.id] ?: continue
                        if (!WorkshopComponentMatcher.shouldResetComponentFromReceipt(latestComp, txDateMillis)) {
                            continue
                        }
                        val nextKm = WorkshopComponentMatcher.computeUpdatedLastServiceKm(
                            component = latestComp,
                            recordedOdometerKm = vehicle.odometerKm,
                        )
                        val updatedRemotely = try {
                            client.from("garage_components")
                                .update(
                                    GarageComponentResetUpdateDto(
                                        lastServiceKm = nextKm,
                                        lastServiceDate = txDateIso,
                                    )
                                ) {
                                    filter {
                                        eq("id", latestComp.id)
                                    }
                                }
                            true
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            false
                        }

                        if (updatedRemotely) {
                            val updatedComp = latestComp.copy(
                                lastServiceKm = nextKm,
                                lastServiceDateMillis = txDateMillis,
                            )
                            componentStateById[latestComp.id] = updatedComp
                            garageDao?.let { dao ->
                                runCatching { dao.updateComponent(updatedComp.toEntity()) }
                            }
                            resetComponentNames.add(latestComp.name)
                        }
                    }
                }
            }
        }

        preferencesStore?.let { prefs ->
            runCatching { prefs.setLastSyncedAtMillis(System.currentTimeMillis()) }
        }

        return WorkshopSyncResult(
            newlySyncedCount = newPayloads.size,
            matchedTransactionCount = matched.size,
            backfilledCount = backfilledCount,
            resetComponentNames = resetComponentNames.toList(),
        )
    }

    private suspend fun fetchRiderWorkOrderDetails(
        transactionIds: List<String>,
    ): Map<String, RiderWorkOrderDetailDto> {
        if (transactionIds.isEmpty()) return emptyMap()
        return try {
            val params = buildJsonObject {
                putJsonArray("p_transaction_ids") {
                    transactionIds.distinct().forEach { add(it) }
                }
            }
            client.postgrest
                .rpc(
                    function = "get_rider_work_order_details",
                    parameters = params,
                )
                .decodeList<RiderWorkOrderDetailDto>()
                .associateBy { it.transactionId }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Graceful fallback jika RPC belum dipasang di Supabase
            emptyMap()
        }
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
        if (!workshop.isLivePartner) {
            throw IllegalStateException(
                "Daftar bengkel sedang dalam mode fallback/offline. Segarkan daftar bengkel saat terhubung internet untuk mengirim booking langsung."
            )
        }

        val normalizedCustomerName = customerName.trim().takeIf { it.isNotBlank() }
        val normalizedPhone = customerPhone?.trim()?.takeIf { it.isNotBlank() }
        val normalizedComplaint = serviceSummary.trim()
        val normalizedBrand = vehicleBrand?.trim()?.takeIf { it.isNotBlank() }
        val normalizedModel = vehicleModel?.trim()?.takeIf { it.isNotBlank() }
        val normalizedType = vehicleType?.trim()?.takeIf { it.isNotBlank() }
        val normalizedOdo = odometerKm?.coerceAtLeast(0)
        val normalizedScheduledDate = scheduledDate?.trim()?.take(10)?.takeIf { it.isNotBlank() }
        val normalizedScheduledTime = scheduledTime?.trim()?.takeIf { it.isNotBlank() }
        val mappedBookingItems = bookingItems
            .ifEmpty {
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
            .takeIf { it.isNotEmpty() }
        val resolvedEstimatedTotal = estimatedTotal?.takeIf { it >= 0L }
            ?: estimatedCost.takeIf { it > 0L }

        val insertPayloadJson = buildJsonObject {
            put("workshop_id", workshop.id)
            put("nopol", vehicle.plateNumber)
            if (normalizedCustomerName != null) put("customer_name", normalizedCustomerName) else put("customer_name", JsonNull)
            if (normalizedPhone != null) put("whatsapp", normalizedPhone) else put("whatsapp", JsonNull)
            put("complaint", normalizedComplaint)
            put("status", "queued")
            put("created_by", userId)
            if (normalizedBrand != null) put("vehicle_brand", normalizedBrand) else put("vehicle_brand", JsonNull)
            if (normalizedModel != null) put("vehicle_model", normalizedModel) else put("vehicle_model", JsonNull)
            if (normalizedType != null) put("vehicle_type", normalizedType) else put("vehicle_type", JsonNull)
            if (normalizedOdo != null) put("odometer_km", normalizedOdo) else put("odometer_km", JsonNull)
            if (normalizedScheduledDate != null) put("scheduled_date", normalizedScheduledDate) else put("scheduled_date", JsonNull)
            if (normalizedScheduledTime != null) put("scheduled_time", normalizedScheduledTime) else put("scheduled_time", JsonNull)
            if (mappedBookingItems != null) {
                putJsonArray("booking_items") {
                    mappedBookingItems.forEach { item ->
                        addJsonObject {
                            if (!item.id.isNullOrBlank()) put("id", item.id) else put("id", JsonNull)
                            put("name", item.safeName)
                            put("qty", item.safeQty)
                            put("price", item.safePrice)
                            put("checked", item.isChecked)
                            put("is_service", item.isServiceItem)
                        }
                    }
                }
            }
            if (resolvedEstimatedTotal != null) put("estimated_total", resolvedEstimatedTotal) else put("estimated_total", JsonNull)
        }

        val inserted = try {
            client.from("work_orders")
                .insert(insertPayloadJson) {
                    select()
                }
                .decodeSingle<WorkOrderBookingDto>()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (!isMissingBookingSnapshotColumnError(e)) throw e
            val legacyComplaintFallback = normalizedComplaint.ifBlank {
                mappedBookingItems.orEmpty().mapNotNull { it.safeName.takeIf { n -> n.isNotBlank() } }
                    .joinToString(", ")
                    .ifBlank { "Booking Servis Bengkel" }
            }
            try {
                val snapshotPayload = WorkOrderBookingVehicleSnapshotInsertDto(
                    workshopId = workshop.id,
                    nopol = vehicle.plateNumber,
                    customerName = normalizedCustomerName,
                    whatsapp = normalizedPhone,
                    complaint = legacyComplaintFallback,
                    status = "queued",
                    createdBy = userId,
                    vehicleBrand = normalizedBrand,
                    vehicleModel = normalizedModel,
                    vehicleType = normalizedType,
                    odometerKm = normalizedOdo,
                )
                client.from("work_orders")
                    .insert(snapshotPayload) {
                        select()
                    }
                    .decodeSingle<WorkOrderBookingDto>()
            } catch (ce2: CancellationException) {
                throw ce2
            } catch (e2: Exception) {
                if (!isMissingBookingSnapshotColumnError(e2)) throw e2
                val legacyPayload = WorkOrderBookingLegacyInsertDto(
                    workshopId = workshop.id,
                    nopol = vehicle.plateNumber,
                    customerName = normalizedCustomerName,
                    whatsapp = normalizedPhone,
                    complaint = legacyComplaintFallback,
                    status = "queued",
                    createdBy = userId,
                )
                client.from("work_orders")
                    .insert(legacyPayload) {
                        select()
                    }
                    .decodeSingle<WorkOrderBookingDto>()
            }
        }

        val displaySummary = normalizedComplaint.ifBlank {
            mappedBookingItems.orEmpty()
                .joinToString(", ") { item ->
                    if (item.safeQty > 1) "${item.safeName} (${item.safeQty}x)" else item.safeName
                }
                .ifBlank { "Booking Servis Bengkel" }
        }

        return ActiveBooking(
            id = inserted.id,
            vehicleId = vehicle.id,
            workshopName = workshop.name,
            serviceSummary = displaySummary,
            estimatedCost = resolvedEstimatedTotal ?: estimatedCost,
            status = inserted.status,
            transactionId = inserted.transactionId,
            scheduledDate = inserted.scheduledDate ?: normalizedScheduledDate,
            scheduledTime = inserted.scheduledTime ?: normalizedScheduledTime,
        )
    }

    private fun isMissingBookingSnapshotColumnError(error: Exception): Boolean {
        val message = error.message.orEmpty().lowercase()
        return message.contains("pgrst204") ||
            message.contains("42703") ||
            message.contains("schema cache") ||
            message.contains("column") ||
            message.contains("vehicle_brand") ||
            message.contains("vehicle_model") ||
            message.contains("vehicle_type") ||
            message.contains("odometer_km") ||
            message.contains("scheduled_date") ||
            message.contains("scheduled_time") ||
            message.contains("booking_items") ||
            message.contains("estimated_total")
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
        lastKnownVehicles = emptyList()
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
            complaint = complaint?.trim()?.takeIf { it.isNotBlank() },
            mechanicNotes = mechanicNotes?.trim()?.takeIf { it.isNotBlank() },
            mechanicName = mechanicName?.trim()?.takeIf { it.isNotBlank() },
        )
    }

    private fun logSyncWarning(message: String, throwable: Throwable? = null) {
        runCatching {
            if (throwable != null) {
                Log.w("GarageSync", message, throwable)
            } else {
                Log.w("GarageSync", message)
            }
        }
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
