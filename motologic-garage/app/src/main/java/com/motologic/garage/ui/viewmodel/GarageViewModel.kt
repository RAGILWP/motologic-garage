package com.motologic.garage.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.motologic.garage.data.local.GarageDatabase
import com.motologic.garage.data.local.GaragePreferences
import com.motologic.garage.data.local.GaragePreferencesState
import com.motologic.garage.data.local.GaragePreferencesStore
import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.model.BookingCartItemDto
import com.motologic.garage.data.model.BookingEstimate
import com.motologic.garage.data.model.BookingServiceRecommendation
import com.motologic.garage.data.model.CatalogCartItem
import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.ServicePackage
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.SparePartRecommendation
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopCatalogItem
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import com.motologic.garage.data.model.WorkshopServicedComponentUpdate
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.GarageRepository
import com.motologic.garage.data.repository.SupabaseGarageRepository
import com.motologic.garage.data.util.ErrorMessageMapper
import com.motologic.garage.domain.ActiveBookingStatusPolicy
import com.motologic.garage.domain.BookingRecommendationEngine
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter
import com.motologic.garage.domain.SparePartRecommendationEngine
import com.motologic.garage.domain.applyServicedComponentsWithDiff
import com.motologic.garage.domain.detectMotorcycleBodyType
import com.motologic.garage.domain.diffComponentsForBodyType
import com.motologic.garage.domain.filterWorkshopCatalog
import com.motologic.garage.domain.isServicedUpdateForVehicle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GarageUiState(
    val currentUser: AuthUser? = null,
    val hasLoadedInitialVehicles: Boolean = false,
    val loadedUserId: String? = null,
    val isLoadingInitial: Boolean = false,
    val initialLoadError: String? = null,
    val isRefreshing: Boolean = false,
    val isSyncingReceipts: Boolean = false,
    val isSubmittingAction: Boolean = false,
    val isWorkshopsFallback: Boolean = false,
    val vehicles: List<Vehicle> = emptyList(),
    val selectedVehicleId: String? = null,
    val components: List<VehicleComponent> = emptyList(),
    val serviceRecords: List<ServiceRecord> = emptyList(),
    val workshops: List<WorkshopPartner> = emptyList(),
    val activeBookings: Map<String, ActiveBooking> = emptyMap(),
    val workshopRecommendations: Map<String, WorkshopServiceRecommendation> = emptyMap(),
    val servicedComponentUpdates: List<WorkshopServicedComponentUpdate> = emptyList(),
    val seenHistoryEventIds: Set<String> = emptySet(),
    val isHistoryTabActive: Boolean = false,
    val feedbackMessage: String? = null,
    val actionErrorMessage: String? = null,
    val onboardingError: String? = null,
    // Preferensi Pengingat Servis (DataStore)
    val reminderEnabled: Boolean = GaragePreferencesState.DEFAULT_REMINDER_ENABLED,
    val reminderThresholdPercent: Int = GaragePreferencesState.DEFAULT_REMINDER_THRESHOLD_PERCENT,
    val lastSyncedAtMillis: Long = GaragePreferencesState.DEFAULT_LAST_SYNCED_AT_MILLIS,
    val isReminderSettingsDialogOpen: Boolean = false,
    // Sheet Tambah Motor
    val isAddVehicleSheetOpen: Boolean = false,
    val addBrand: String = "",
    val addModel: String = "",
    val addPlateNumber: String = "",
    val addBodyType: VehicleBodyType = VehicleBodyType.MATIC_COMPACT,
    val addOdometerInput: String = "",
    val addVehicleError: String? = null,
    // Dialog Update KM
    val isUpdateKmDialogOpen: Boolean = false,
    val updateKmInput: String = "",
    val updateKmError: String? = null,
    // Sheet Detail & Reset Komponen
    val selectedComponentIdForSheet: String? = null,
    val resetCostInput: String = "",
    val resetProviderInput: String = "",
    val resetNotesInput: String = "",
    // Dialog Edit Komponen
    val editingComponentId: String? = null,
    val editComponentName: String = "",
    val editComponentIntervalKm: String = "",
    val editComponentLastServiceKm: String = "",
    val editComponentError: String? = null,
    // Sheet Tambah Catatan Servis Manual (Tab Riwayat)
    val isAddHistorySheetOpen: Boolean = false,
    val manualServiceType: String = "",
    val manualProviderName: String = "",
    val manualIsWorkshop: Boolean = false,
    val manualOdometerInput: String = "",
    val manualCostInput: String = "",
    val manualNotesInput: String = "",
    val manualHistoryError: String? = null,
    // Sheet Booking Servis (Tab Bengkel)
    val bookingWorkshop: WorkshopPartner? = null,
    val bookingRecommendations: List<BookingServiceRecommendation> = emptyList(),
    val selectedRecommendationIds: Set<String> = emptySet(),
    val selectedPackageIds: Set<String> = emptySet(),
    val bookingCustomNotes: String = "",
    val bookingScheduledDate: String = LocalDate.now().toString(),
    val bookingScheduledTime: String = DEFAULT_BOOKING_TIME,
    val bookingManualTimeMode: Boolean = false,
    val bookingError: String? = null,
    // Sheet Katalog Barang & Jasa Bengkel & Keranjang per Bengkel (Tab Bengkel)
    val catalogWorkshop: WorkshopPartner? = null,
    val catalogItems: List<WorkshopCatalogItem> = emptyList(),
    val isLoadingCatalog: Boolean = false,
    val catalogError: String? = null,
    val catalogOnlyCompatible: Boolean = true,
    val catalogSelectedCategory: String? = null,
    val catalogSearchQuery: String = "",
    val preferredCatalogCategory: String? = null,
    val cartWorkshopId: String? = null,
    val cartItems: List<CatalogCartItem> = emptyList(),
) {
    val selectedVehicle: Vehicle?
        get() = vehicles.firstOrNull { it.id == selectedVehicleId } ?: vehicles.firstOrNull()

    val componentReports: List<ComponentHealthReport>
        get() {
            val vehicle = selectedVehicle ?: return emptyList()
            return components
                .map { ComponentHealthCalculator.evaluate(it, vehicle.odometerKm) }
                .sortedBy { it.healthPercent }
        }

    val selectedComponentReport: ComponentHealthReport?
        get() = selectedComponentIdForSheet?.let { id ->
            componentReports.firstOrNull { it.component.id == id }
        }

    val editingComponent: VehicleComponent?
        get() = editingComponentId?.let { id ->
            components.firstOrNull { it.id == id }
        }

    val attentionCount: Int
        get() = componentReports.count { it.status != ComponentHealthStatus.AMAN }

    /**
     * Badge angka Tab Kendaraan:
     * jumlah komponen KRITIS / SEGERA pada motor aktif + 1 jika ada saran mekanik mendekati/melewati target.
     */
    val vehicleTabBadgeCount: Int
        get() {
            val vehicle = selectedVehicle ?: return 0
            val componentWarnings = componentReports.count {
                it.status == ComponentHealthStatus.KRITIS || it.status == ComponentHealthStatus.SEGERA
            }
            val rec = activeWorkshopRecommendation
            val mechanicWarning = if (
                rec != null &&
                rec.hasContent &&
                BookingRecommendationEngine.isMechanicRecommendationDueOrApproaching(rec, vehicle.odometerKm)
            ) {
                1
            } else {
                0
            }
            return componentWarnings + mechanicWarning
        }

    val allHistoryNotificationEventIds: Set<String>
        get() = buildSet {
            servicedComponentUpdates.forEach { update ->
                val woId = update.workOrderId.trim()
                if (woId.isNotBlank()) add("wo:$woId")
            }
            serviceRecords.forEach { rec ->
                if (rec.source == ServiceRecordSource.WORKSHOP_SYNC) {
                    val key = rec.externalTransactionId?.trim()?.takeIf { it.isNotBlank() } ?: rec.id
                    if (key.isNotBlank()) add("rec:$key")
                }
            }
        }

    val unseenHistoryEventIds: Set<String>
        get() = allHistoryNotificationEventIds - seenHistoryEventIds

    val historyTabBadgeCount: Int
        get() = if (isHistoryTabActive) 0 else unseenHistoryEventIds.size

    val totalServiceCost: Long
        get() = serviceRecords.sumOf { it.cost }

    val activeBookingForSelectedVehicle: ActiveBooking?
        get() = selectedVehicle?.id
            ?.let { activeBookings[it] }
            ?.takeIf { ActiveBookingStatusPolicy.isActive(it.status, it.transactionId) }

    val activeWorkshopRecommendation: WorkshopServiceRecommendation?
        get() = selectedVehicle?.id?.let { workshopRecommendations[it] }

    val activeVehicleBodyTypeLabel: String
        get() = selectedVehicle?.let { detectMotorcycleBodyType(it.brand, it.model).label } ?: "Skutik"

    val sparePartRecommendations: List<SparePartRecommendation>
        get() {
            val vehicle = selectedVehicle ?: return emptyList()
            return SparePartRecommendationEngine.buildSparePartRecommendations(
                vehicle = vehicle,
                components = components,
            )
        }

    val catalogCategories: List<String>
        get() = SparePartRecommendationEngine.availableCatalogCategories(catalogItems)

    val filteredCatalogItems: List<WorkshopCatalogItem>
        get() = filterWorkshopCatalog(
            items = catalogItems,
            activeBodyTypeLabel = activeVehicleBodyTypeLabel,
            onlyCompatible = catalogOnlyCompatible,
            selectedCategory = catalogSelectedCategory,
            query = catalogSearchQuery,
            activeVehicleModel = selectedVehicle?.model,
        )

    val cartTotalQuantity: Int
        get() = cartItems.sumOf { it.safeQuantity }

    val cartEstimatedTotal: Long
        get() = cartItems.sumOf { it.subtotal }

    val activeBookingCartItems: List<CatalogCartItem>
        get() {
            val targetWorkshopId = bookingWorkshop?.id ?: return emptyList()
            return if (cartWorkshopId == targetWorkshopId) cartItems else emptyList()
        }

    fun cartQuantityFor(itemId: String): Int =
        cartItems.firstOrNull { it.item.id == itemId }?.safeQuantity ?: 0

    fun cartCountForWorkshop(workshopId: String): Int =
        if (cartWorkshopId == workshopId) cartTotalQuantity else 0

    val servicePackages: List<ServicePackage>
        get() = BookingRecommendationEngine.servicePackagesForVehicle(selectedVehicle)

    val additionalServicePackages: List<ServicePackage>
        get() {
            val recommendedPackageIds = bookingRecommendations.mapNotNull { it.packageId }.toSet()
            return servicePackages.filter { it.id !in recommendedPackageIds }
        }

    /**
     * Daftar `booking_items` untuk payload booking: HANYA berasal dari Keranjang Katalog Bengkel
     * agar harga & stok di POS Kasir bengkel 100% akurat.
     */
    fun buildStructuredBookingItems(): List<BookingCartItemDto> {
        val bookingCart = activeBookingCartItems
        val merged = mutableListOf<BookingCartItemDto>()
        val seenIds = mutableSetOf<String>()

        bookingCart.forEach { ci ->
            val idKey = ci.item.id.trim()
            val cleanedName = ci.item.name.trim()
            if (cleanedName.isBlank()) return@forEach
            if (idKey.isNotBlank() && !seenIds.add(idKey)) return@forEach
            val isService = SparePartRecommendationEngine
                .resolveDisplayCategory(ci.item)
                .equals("Jasa", ignoreCase = true)
            merged.add(
                BookingCartItemDto(
                    id = idKey.takeIf { it.isNotBlank() },
                    name = cleanedName,
                    qty = ci.safeQuantity,
                    price = ci.item.sellingPrice.coerceAtLeast(0L),
                    checked = true,
                    isService = isService,
                )
            )
        }
        return merged.toList()
    }

    /**
     * Menyusun field `complaint` untuk booking:
     * - Jika ada rekomendasi KM / layanan non-katalog yang tercentang, dibungkus dengan tag:
     *   `[Rekomendasi Servis Mengikuti KM Motor (50.800 km): Ganti Oli Mesin, Cek Rantai & Gir]`
     * - Jika user juga mengetik keluhan tambahan, digabung pada baris berikutnya (`\n`).
     * - TIDAK pernah menempelkan daftar barang keranjang katalog (`"Keranjang: ..."`).
     */
    fun buildBookingComplaintWithRecommendations(): String {
        val selectedRecs = bookingRecommendations.filter { it.id in selectedRecommendationIds }
        val coveredPackageIds = selectedRecs.mapNotNull { it.packageId }.toSet()
        val selectedPkgs = servicePackages.filter {
            it.id in selectedPackageIds && it.id !in coveredPackageIds
        }

        val recTitles = buildList {
            selectedRecs.forEach { rec ->
                val t = rec.title.trim()
                if (t.isNotBlank()) add(t)
            }
            selectedPkgs.forEach { pkg ->
                val t = pkg.name.trim()
                if (t.isNotBlank()) add(t)
            }
        }.distinctBy { it.lowercase() }

        val tagLine = if (recTitles.isNotEmpty()) {
            val kmSuffix = selectedVehicle?.let {
                " (${BookingRecommendationEngine.formatKmValue(it.odometerKm)})"
            }.orEmpty()
            "[Rekomendasi Servis Mengikuti KM Motor$kmSuffix: ${recTitles.joinToString(", ")}]"
        } else {
            null
        }

        val pureNotes = bookingCustomNotes.trim().takeIf { it.isNotBlank() }
        return listOfNotNull(tagLine, pureNotes).joinToString("\n")
    }

    val bookingEstimate: BookingEstimate
        get() {
            val selectedRecs = bookingRecommendations.filter { it.id in selectedRecommendationIds }
            val coveredPackageIds = selectedRecs.mapNotNull { it.packageId }.toSet()
            val selectedPkgs = servicePackages.filter {
                it.id in selectedPackageIds && it.id !in coveredPackageIds
            }
            val bookingCart = activeBookingCartItems
            // Estimasi total biaya murni dari item Keranjang Katalog Bengkel
            val totalCost = bookingCart.sumOf { it.subtotal }
            val totalMinutes = selectedRecs.sumOf { it.estimatedMinutes } +
                selectedPkgs.sumOf { it.estimatedMinutes } +
                if (bookingCart.isNotEmpty() && selectedRecs.isEmpty() && selectedPkgs.isEmpty()) 30 else 0

            val summaryParts = buildList {
                val complaintText = buildBookingComplaintWithRecommendations()
                if (complaintText.isNotBlank()) {
                    add(complaintText)
                }
                if (bookingCart.isNotEmpty()) {
                    val cartNames = bookingCart.joinToString(", ") { ci ->
                        if (ci.safeQuantity > 1) "${ci.item.name} (${ci.safeQuantity}x)" else ci.item.name
                    }
                    add(cartNames)
                }
            }

            return BookingEstimate(
                selectedCount = selectedRecs.size + selectedPkgs.size + bookingCart.sumOf { it.safeQuantity },
                totalEstimatedCost = totalCost,
                totalEstimatedMinutes = totalMinutes,
                summaryText = summaryParts.joinToString(" • "),
            )
        }

    companion object {
        const val DEFAULT_BOOKING_TIME = "09:00"
    }
}

class GarageViewModel(
    private val repository: GarageRepository,
    private val preferencesStore: GaragePreferencesStore? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GarageUiState())
    val uiState: StateFlow<GarageUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var bookingRefreshJob: Job? = null
    private var actionJob: Job? = null
    private var syncJob: Job? = null
    private var catalogJob: Job? = null

    init {
        preferencesStore?.let { store ->
            viewModelScope.launch {
                store.preferencesFlow.collect { prefs ->
                    _uiState.update {
                        it.copy(
                            reminderEnabled = prefs.reminderEnabled,
                            reminderThresholdPercent = prefs.reminderThresholdPercent,
                            lastSyncedAtMillis = prefs.lastSyncedAtMillis,
                            seenHistoryEventIds = it.seenHistoryEventIds + prefs.seenHistoryEventIds,
                        )
                    }
                }
            }
        }
    }

    fun setHistoryTabActive(active: Boolean) {
        _uiState.update { it.copy(isHistoryTabActive = active) }
        if (active) {
            markHistoryTabViewed()
        }
    }

    fun markHistoryTabViewed() {
        val currentEventIds = _uiState.value.allHistoryNotificationEventIds
        if (currentEventIds.isEmpty()) return
        val newIds = currentEventIds - _uiState.value.seenHistoryEventIds
        if (newIds.isEmpty()) return

        _uiState.update { state ->
            state.copy(seenHistoryEventIds = state.seenHistoryEventIds + currentEventIds)
        }
        preferencesStore?.let { store ->
            viewModelScope.launch {
                runCatching { store.markHistoryEventsSeen(currentEventIds) }
            }
        }
    }

    fun openReminderSettingsDialog() {
        _uiState.update { it.copy(isReminderSettingsDialogOpen = true) }
    }

    fun closeReminderSettingsDialog() {
        _uiState.update { it.copy(isReminderSettingsDialogOpen = false) }
    }

    fun updateReminderEnabled(enabled: Boolean) {
        _uiState.update { it.copy(reminderEnabled = enabled) }
        preferencesStore?.let { store ->
            viewModelScope.launch {
                runCatching { store.setReminderEnabled(enabled) }
            }
        }
    }

    fun updateReminderThresholdPercent(thresholdPercent: Int) {
        val clamped = thresholdPercent.coerceIn(5, 50)
        _uiState.update { it.copy(reminderThresholdPercent = clamped) }
        preferencesStore?.let { store ->
            viewModelScope.launch {
                runCatching { store.setReminderThresholdPercent(clamped) }
            }
        }
    }

    fun loadForUser(user: AuthUser, forceReload: Boolean = false) {
        val current = _uiState.value
        if (!forceReload && current.hasLoadedInitialVehicles && current.loadedUserId == user.id) {
            if (current.currentUser != user) {
                _uiState.update { it.copy(currentUser = user) }
            }
            return
        }

        loadJob?.cancel()
        _uiState.update {
            it.copy(
                currentUser = user,
                isLoadingInitial = true,
                initialLoadError = null,
                actionErrorMessage = null,
            )
        }

        loadJob = viewModelScope.launch {
            try {
                val vehicles = repository.getVehicles(user.id)
                val activeId = _uiState.value.selectedVehicleId
                    ?.takeIf { id -> vehicles.any { it.id == id } }
                    ?: vehicles.firstOrNull()?.id
                val activeVehicle = vehicles.firstOrNull { it.id == activeId }

                val rawComponents = activeId?.let { repository.getComponents(it) }.orEmpty()
                val records = activeId?.let { repository.getServiceRecords(it) }.orEmpty()
                val workshopsResult = repository.getWorkshopPartners()
                val bookings = repository.getActiveBookings(user.id, vehicles)
                val recommendations = loadWorkshopRecommendationsSafe()
                val servicedUpdates = loadWorkshopServicedComponentUpdatesSafe()
                val (syncedComponents, bumpedOdometer) = normalizeAndSyncComponentsForVehicle(
                    vehicle = activeVehicle,
                    rawComponents = rawComponents,
                    updates = servicedUpdates,
                )
                val syncedVehicles = applyOdometerBumpToVehicles(vehicles, activeId, bumpedOdometer)

                _uiState.update {
                    val nextState = it.copy(
                        currentUser = user,
                        hasLoadedInitialVehicles = true,
                        loadedUserId = user.id,
                        isLoadingInitial = false,
                        initialLoadError = null,
                        vehicles = syncedVehicles,
                        selectedVehicleId = activeId,
                        components = syncedComponents,
                        serviceRecords = records,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = bookings.filterValues { booking ->
                            ActiveBookingStatusPolicy.isActive(booking.status, booking.transactionId)
                        },
                        workshopRecommendations = recommendations,
                        servicedComponentUpdates = servicedUpdates,
                    )
                    if (nextState.isHistoryTabActive) {
                        nextState.copy(
                            seenHistoryEventIds = nextState.seenHistoryEventIds + nextState.allHistoryNotificationEventIds,
                        )
                    } else {
                        nextState
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        initialLoadError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal memuat data garasi dari Supabase. Silakan coba lagi.",
                        ),
                    )
                }
            }
        }
    }

    fun refreshAllData(preferredVehicleId: String? = null) {
        val user = _uiState.value.currentUser ?: return
        loadJob?.cancel()
        _uiState.update { it.copy(isRefreshing = true, actionErrorMessage = null) }

        loadJob = viewModelScope.launch {
            try {
                val vehicles = repository.getVehicles(user.id)
                val activeId = preferredVehicleId
                    ?.takeIf { id -> vehicles.any { it.id == id } }
                    ?: _uiState.value.selectedVehicleId?.takeIf { id -> vehicles.any { it.id == id } }
                    ?: vehicles.firstOrNull()?.id
                val activeVehicle = vehicles.firstOrNull { it.id == activeId }

                val rawComponents = activeId?.let { repository.getComponents(it) }.orEmpty()
                val records = activeId?.let { repository.getServiceRecords(it) }.orEmpty()
                val workshopsResult = repository.getWorkshopPartners()
                val bookings = repository.getActiveBookings(user.id, vehicles)
                val recommendations = loadWorkshopRecommendationsSafe()
                val servicedUpdates = loadWorkshopServicedComponentUpdatesSafe()
                val (syncedComponents, bumpedOdometer) = normalizeAndSyncComponentsForVehicle(
                    vehicle = activeVehicle,
                    rawComponents = rawComponents,
                    updates = servicedUpdates,
                )
                val syncedVehicles = applyOdometerBumpToVehicles(vehicles, activeId, bumpedOdometer)

                _uiState.update {
                    val nextState = it.copy(
                        hasLoadedInitialVehicles = true,
                        loadedUserId = user.id,
                        isRefreshing = false,
                        vehicles = syncedVehicles,
                        selectedVehicleId = activeId,
                        components = syncedComponents,
                        serviceRecords = records,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = bookings.filterValues { booking ->
                            ActiveBookingStatusPolicy.isActive(booking.status, booking.transactionId)
                        },
                        workshopRecommendations = recommendations,
                        servicedComponentUpdates = servicedUpdates,
                    )
                    if (nextState.isHistoryTabActive) {
                        nextState.copy(
                            seenHistoryEventIds = nextState.seenHistoryEventIds + nextState.allHistoryNotificationEventIds,
                        )
                    } else {
                        nextState
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        actionErrorMessage = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyegarkan data garasi. Periksa koneksi internet Anda.",
                        ),
                    )
                }
            }
        }
    }

    fun refreshActiveBookingsSilently() {
        val current = _uiState.value
        val user = current.currentUser ?: return
        val existingVehicles = current.vehicles
        if (existingVehicles.isEmpty()) return
        if (bookingRefreshJob?.isActive == true) return

        bookingRefreshJob = viewModelScope.launch {
            try {
                // Segarkan daftar kendaraan (termasuk odometerKm terbaru dari trigger bengkel),
                // booking aktif, rekomendasi mekanik, dan komponen yang sudah diservis secara senyap.
                val latestVehicles = runCatching { repository.getVehicles(user.id) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                val effectiveVehicles = latestVehicles ?: existingVehicles

                val latestBookings = runCatching {
                    repository.getActiveBookings(user.id, effectiveVehicles)
                        .filterValues { booking ->
                            ActiveBookingStatusPolicy.isActive(booking.status, booking.transactionId)
                        }
                }.getOrNull()

                val latestRecommendations = runCatching {
                    repository.getWorkshopServiceRecommendations().associateBy { it.vehicleId }
                }.getOrNull()

                val latestServicedUpdates = runCatching {
                    repository.getWorkshopServicedComponentUpdates()
                }.getOrNull()

                val nextSelectedId = _uiState.value.selectedVehicleId
                    ?.takeIf { id -> effectiveVehicles.any { it.id == id } }
                    ?: effectiveVehicles.firstOrNull()?.id
                val activeVehicle = effectiveVehicles.firstOrNull { it.id == nextSelectedId }

                val currentComponents = if (activeVehicle != null) {
                    runCatching { repository.getComponents(activeVehicle.id) }
                        .getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                        ?: _uiState.value.components
                } else {
                    _uiState.value.components
                }

                val effectiveUpdates = latestServicedUpdates ?: _uiState.value.servicedComponentUpdates
                val (syncedComponents, bumpedOdometer) = normalizeAndSyncComponentsForVehicle(
                    vehicle = activeVehicle,
                    rawComponents = currentComponents,
                    updates = effectiveUpdates,
                )

                _uiState.update { state ->
                    val baseVehicles = latestVehicles ?: state.vehicles
                    val resolvedSelectedId = state.selectedVehicleId
                        ?.takeIf { id -> baseVehicles.any { it.id == id } }
                        ?: baseVehicles.firstOrNull()?.id
                    val nextVehicles = applyOdometerBumpToVehicles(baseVehicles, resolvedSelectedId, bumpedOdometer)
                    val nextState = state.copy(
                        vehicles = nextVehicles,
                        selectedVehicleId = resolvedSelectedId,
                        components = syncedComponents,
                        activeBookings = latestBookings ?: state.activeBookings,
                        workshopRecommendations = latestRecommendations ?: state.workshopRecommendations,
                        servicedComponentUpdates = effectiveUpdates,
                    )
                    if (nextState.isHistoryTabActive) {
                        nextState.copy(
                            seenHistoryEventIds = nextState.seenHistoryEventIds + nextState.allHistoryNotificationEventIds,
                        )
                    } else {
                        nextState
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent foreground sync: jangan ganggu UI jika sementara offline
            }
        }
    }

    private suspend fun loadWorkshopRecommendationsSafe(): Map<String, WorkshopServiceRecommendation> =
        try {
            repository.getWorkshopServiceRecommendations().associateBy { it.vehicleId }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyMap()
        }

    private suspend fun loadWorkshopServicedComponentUpdatesSafe(): List<WorkshopServicedComponentUpdate> =
        try {
            repository.getWorkshopServicedComponentUpdates()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }

    private fun applyOdometerBumpToVehicles(
        vehicles: List<Vehicle>,
        targetVehicleId: String?,
        bumpedOdometerKm: Int?,
    ): List<Vehicle> {
        if (targetVehicleId == null || bumpedOdometerKm == null) return vehicles
        return vehicles.map { vehicle ->
            if (vehicle.id == targetVehicleId && bumpedOdometerKm > vehicle.odometerKm) {
                vehicle.copy(odometerKm = bumpedOdometerKm)
            } else {
                vehicle
            }
        }
    }

    private suspend fun normalizeAndSyncComponentsForVehicle(
        vehicle: Vehicle?,
        rawComponents: List<VehicleComponent>,
        updates: List<WorkshopServicedComponentUpdate>,
    ): Pair<List<VehicleComponent>, Int?> {
        if (vehicle == null || rawComponents.isEmpty()) return rawComponents to null

        // 1. Auto-koreksi nama komponen lama sesuai tipe motor (mis. WR 155: CVT -> Rantai & Gir)
        val normDiff = diffComponentsForBodyType(vehicle, rawComponents)
        if (normDiff.hasChanges) {
            normDiff.renamedComponents.forEach { renamed ->
                runCatching { repository.updateComponent(renamed) }
            }
            normDiff.removedComponentIds.forEach { removedId ->
                runCatching { repository.deleteComponent(removedId) }
            }
        }

        // 2. Auto-update komponen berdasarkan Work Order selesai milik kendaraan ini (via vehicleId / plat)
        val vehicleUpdates = updates.filter { update ->
            isServicedUpdateForVehicle(update, vehicle)
        }
        val syncDiff = applyServicedComponentsWithDiff(
            components = normDiff.normalized,
            updates = vehicleUpdates,
        )
        if (syncDiff.hasChanges) {
            syncDiff.changedComponents.forEach { updated ->
                runCatching { repository.updateComponent(updated) }
            }
        }

        val bumpedOdo = syncDiff.maxAppliedOdometerKm?.takeIf { it > vehicle.odometerKm }
        if (bumpedOdo != null) {
            runCatching { repository.updateOdometer(vehicle.id, bumpedOdo) }
        }

        return syncDiff.updatedComponents to bumpedOdo
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun showFeedbackMessage(message: String) {
        _uiState.update { it.copy(feedbackMessage = message, actionErrorMessage = null) }
    }

    fun clearActionError() {
        _uiState.update { it.copy(actionErrorMessage = null) }
    }

    fun showActionError(message: String) {
        _uiState.update { it.copy(actionErrorMessage = message) }
    }

    fun clearOnboardingError() {
        _uiState.update { it.copy(onboardingError = null) }
    }

    // --- PILIH MOTOR AKTIF ---

    fun selectVehicle(vehicleId: String) {
        if (_uiState.value.selectedVehicleId == vehicleId) return
        _uiState.update {
            it.copy(
                selectedVehicleId = vehicleId,
                selectedComponentIdForSheet = null,
                feedbackMessage = null,
                actionErrorMessage = null,
                isRefreshing = true,
            )
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val vehicle = _uiState.value.vehicles.firstOrNull { it.id == vehicleId }
                val rawComponents = repository.getComponents(vehicleId)
                val records = repository.getServiceRecords(vehicleId)
                val (syncedComponents, bumpedOdometer) = normalizeAndSyncComponentsForVehicle(
                    vehicle = vehicle,
                    rawComponents = rawComponents,
                    updates = _uiState.value.servicedComponentUpdates,
                )
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = false,
                        vehicles = applyOdometerBumpToVehicles(state.vehicles, vehicleId, bumpedOdometer),
                        components = syncedComponents,
                        serviceRecords = records,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        actionErrorMessage = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal memuat detail motor terpilih.",
                        ),
                    )
                }
            }
        }
    }

    // --- ONBOARDING MOTOR PERTAMA ---

    fun submitOnboardingVehicle(
        brand: String,
        model: String,
        plateNumber: String,
        bodyType: VehicleBodyType,
        odometerInput: String,
    ) {
        if (actionJob?.isActive == true) return
        val user = _uiState.value.currentUser
        if (user == null) {
            _uiState.update { it.copy(onboardingError = "Sesi pengguna tidak ditemukan. Silakan masuk ulang.") }
            return
        }

        val trimmedBrand = brand.trim()
        val trimmedModel = model.trim()
        val formattedPlate = PlateNumberFormatter.format(plateNumber)
        val parsedOdo = odometerInput.filter { it.isDigit() }.toIntOrNull()

        if (trimmedBrand.isBlank() || trimmedModel.isBlank()) {
            _uiState.update { it.copy(onboardingError = "Merk dan model motor wajib diisi.") }
            return
        }
        if (formattedPlate.isBlank()) {
            _uiState.update { it.copy(onboardingError = "Plat nomor wajib diisi (contoh: AB 1234 CD).") }
            return
        }
        if (parsedOdo == null || parsedOdo < 0) {
            _uiState.update { it.copy(onboardingError = "Odometer saat ini wajib berupa angka ≥ 0.") }
            return
        }

        _uiState.update { it.copy(isSubmittingAction = true, onboardingError = null) }
        actionJob = viewModelScope.launch {
            try {
                val created = repository.addVehicle(
                    userId = user.id,
                    brand = trimmedBrand,
                    model = trimmedModel,
                    plateNumber = formattedPlate,
                    bodyType = bodyType,
                    odometerKm = parsedOdo,
                )
                val vehicles = repository.getVehicles(user.id)
                val components = repository.getComponents(created.id)
                val records = repository.getServiceRecords(created.id)
                val workshopsResult = repository.getWorkshopPartners()
                val bookings = repository.getActiveBookings(user.id, vehicles)
                val recommendations = loadWorkshopRecommendationsSafe()

                _uiState.update {
                    it.copy(
                        hasLoadedInitialVehicles = true,
                        loadedUserId = user.id,
                        isSubmittingAction = false,
                        onboardingError = null,
                        vehicles = vehicles,
                        selectedVehicleId = created.id,
                        components = components,
                        serviceRecords = records,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = bookings.filterValues { booking ->
                            ActiveBookingStatusPolicy.isActive(booking.status, booking.transactionId)
                        },
                        workshopRecommendations = recommendations,
                        feedbackMessage = "Selamat datang! ${created.fullName} (${created.plateNumber}) tersimpan di garasi.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        onboardingError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyimpan motor pertama ke Supabase. Silakan coba lagi.",
                        ),
                    )
                }
            }
        }
    }

    // --- TAMBAH MOTOR ---

    fun openAddVehicleSheet() {
        _uiState.update {
            it.copy(
                isAddVehicleSheetOpen = true,
                addBrand = "",
                addModel = "",
                addPlateNumber = "",
                addBodyType = VehicleBodyType.MATIC_COMPACT,
                addOdometerInput = "",
                addVehicleError = null,
            )
        }
    }

    fun closeAddVehicleSheet() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update { it.copy(isAddVehicleSheetOpen = false, addVehicleError = null) }
    }

    fun updateAddBrand(value: String) {
        _uiState.update { it.copy(addBrand = value.take(30), addVehicleError = null) }
    }

    fun updateAddModel(value: String) {
        _uiState.update { it.copy(addModel = value.take(40), addVehicleError = null) }
    }

    fun updateAddPlate(value: String) {
        _uiState.update { it.copy(addPlateNumber = PlateNumberFormatter.format(value), addVehicleError = null) }
    }

    fun updateAddBodyType(type: VehicleBodyType) {
        _uiState.update { it.copy(addBodyType = type, addVehicleError = null) }
    }

    fun updateAddOdometer(value: String) {
        _uiState.update { it.copy(addOdometerInput = value.filter { ch -> ch.isDigit() }.take(7), addVehicleError = null) }
    }

    fun submitAddVehicle() {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val user = current.currentUser ?: return
        val brand = current.addBrand.trim()
        val model = current.addModel.trim()
        val plate = PlateNumberFormatter.format(current.addPlateNumber)
        val odo = current.addOdometerInput.toIntOrNull()

        if (brand.isBlank() || model.isBlank()) {
            _uiState.update { it.copy(addVehicleError = "Merk dan model motor wajib diisi.") }
            return
        }
        if (plate.isBlank()) {
            _uiState.update { it.copy(addVehicleError = "Nomor polisi wajib diisi.") }
            return
        }
        if (odo == null || odo < 0) {
            _uiState.update { it.copy(addVehicleError = "Odometer awal wajib berupa angka ≥ 0.") }
            return
        }

        _uiState.update { it.copy(isSubmittingAction = true, addVehicleError = null) }
        actionJob = viewModelScope.launch {
            try {
                val created = repository.addVehicle(
                    userId = user.id,
                    brand = brand,
                    model = model,
                    plateNumber = plate,
                    bodyType = current.addBodyType,
                    odometerKm = odo,
                )
                val vehicles = repository.getVehicles(user.id)
                val components = repository.getComponents(created.id)
                val records = repository.getServiceRecords(created.id)

                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        isAddVehicleSheetOpen = false,
                        addVehicleError = null,
                        vehicles = vehicles,
                        selectedVehicleId = created.id,
                        components = components,
                        serviceRecords = records,
                        feedbackMessage = "${created.fullName} (${created.plateNumber}) ditambahkan ke garasi.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        addVehicleError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menambahkan motor ke Supabase.",
                        ),
                    )
                }
            }
        }
    }

    // --- HAPUS MOTOR ---

    fun deleteVehicle(vehicleId: String) {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val user = current.currentUser ?: return
        val target = current.vehicles.firstOrNull { it.id == vehicleId } ?: return

        _uiState.update { it.copy(isSubmittingAction = true, actionErrorMessage = null) }
        actionJob = viewModelScope.launch {
            try {
                val result = repository.deleteVehicle(vehicleId = vehicleId, userId = user.id)
                if (result.isFailure) {
                    val err = result.exceptionOrNull()
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            actionErrorMessage = ErrorMessageMapper.map(
                                error = err ?: IllegalStateException("Gagal menghapus motor."),
                                fallback = "Gagal menghapus ${target.fullName}. Silakan coba lagi.",
                            ),
                        )
                    }
                    return@launch
                }

                val remainingVehicles = _uiState.value.vehicles.filterNot { it.id == vehicleId }
                val nextSelectedVehicle = if (_uiState.value.selectedVehicleId == vehicleId) {
                    remainingVehicles.firstOrNull()
                } else {
                    remainingVehicles.firstOrNull { it.id == _uiState.value.selectedVehicleId }
                        ?: remainingVehicles.firstOrNull()
                }

                val nextComponents: List<VehicleComponent>
                val nextRecords: List<ServiceRecord>
                var bumpedOdo: Int? = null
                if (nextSelectedVehicle != null) {
                    val rawComps = runCatching { repository.getComponents(nextSelectedVehicle.id) }
                        .getOrDefault(emptyList())
                    val (synced, odo) = normalizeAndSyncComponentsForVehicle(
                        vehicle = nextSelectedVehicle,
                        rawComponents = rawComps,
                        updates = _uiState.value.servicedComponentUpdates,
                    )
                    nextComponents = synced
                    bumpedOdo = odo
                    nextRecords = runCatching { repository.getServiceRecords(nextSelectedVehicle.id) }
                        .getOrDefault(emptyList())
                } else {
                    nextComponents = emptyList()
                    nextRecords = emptyList()
                }

                val finalVehicles = applyOdometerBumpToVehicles(
                    vehicles = remainingVehicles,
                    targetVehicleId = nextSelectedVehicle?.id,
                    bumpedOdometerKm = bumpedOdo,
                )

                _uiState.update { state ->
                    state.copy(
                        isSubmittingAction = false,
                        vehicles = finalVehicles,
                        selectedVehicleId = nextSelectedVehicle?.id,
                        components = nextComponents,
                        serviceRecords = nextRecords,
                        selectedComponentIdForSheet = null,
                        editingComponentId = null,
                        activeBookings = state.activeBookings - vehicleId,
                        workshopRecommendations = state.workshopRecommendations - vehicleId,
                        feedbackMessage = "Motor berhasil dihapus",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        actionErrorMessage = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menghapus motor. Silakan coba lagi.",
                        ),
                    )
                }
            }
        }
    }

    // --- UPDATE KM ODOMETER ---

    fun openUpdateKmDialog() {
        val vehicle = _uiState.value.selectedVehicle ?: return
        _uiState.update {
            it.copy(
                isUpdateKmDialogOpen = true,
                updateKmInput = vehicle.odometerKm.toString(),
                updateKmError = null,
            )
        }
    }

    fun closeUpdateKmDialog() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update { it.copy(isUpdateKmDialogOpen = false, updateKmError = null) }
    }

    fun updateKmInput(value: String) {
        _uiState.update { it.copy(updateKmInput = value.filter { ch -> ch.isDigit() }.take(7), updateKmError = null) }
    }

    fun submitUpdateKm() {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val user = current.currentUser ?: return
        val vehicle = current.selectedVehicle ?: return
        val newKm = current.updateKmInput.toIntOrNull()

        if (newKm == null || newKm < 0) {
            _uiState.update { it.copy(updateKmError = "Masukkan angka odometer yang valid.") }
            return
        }
        if (newKm < vehicle.odometerKm) {
            _uiState.update {
                it.copy(updateKmError = "KM baru tidak boleh lebih rendah dari KM saat ini (${vehicle.odometerKm} km).")
            }
            return
        }

        _uiState.update { it.copy(isSubmittingAction = true, updateKmError = null) }
        actionJob = viewModelScope.launch {
            try {
                repository.updateOdometer(vehicle.id, newKm)
                val vehicles = repository.getVehicles(user.id)
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        isUpdateKmDialogOpen = false,
                        updateKmError = null,
                        vehicles = vehicles,
                        feedbackMessage = "Odometer ${vehicle.fullName} diperbarui ke $newKm km.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        updateKmError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyimpan odometer baru.",
                        ),
                    )
                }
            }
        }
    }

    // --- DETAIL PART & RESET SERVIS 100% ---

    fun openComponentDetailSheet(componentId: String) {
        _uiState.update {
            it.copy(
                selectedComponentIdForSheet = componentId,
                resetCostInput = "",
                resetProviderInput = "",
                resetNotesInput = "",
                actionErrorMessage = null,
            )
        }
    }

    fun closeComponentDetailSheet() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update { it.copy(selectedComponentIdForSheet = null) }
    }

    // --- EDIT KOMPONEN (NAMA, INTERVAL KM, KM SERVIS TERAKHIR) ---

    fun openEditComponentDialog(componentId: String) {
        val target = _uiState.value.components.firstOrNull { it.id == componentId } ?: return
        _uiState.update {
            it.copy(
                selectedComponentIdForSheet = null,
                editingComponentId = target.id,
                editComponentName = target.name,
                editComponentIntervalKm = target.intervalKm.toString(),
                editComponentLastServiceKm = target.lastServiceKm.toString(),
                editComponentError = null,
            )
        }
    }

    fun closeEditComponentDialog() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update {
            it.copy(
                editingComponentId = null,
                editComponentError = null,
            )
        }
    }

    fun updateEditComponentName(value: String) {
        _uiState.update { it.copy(editComponentName = value.take(50), editComponentError = null) }
    }

    fun updateEditComponentIntervalKm(value: String) {
        _uiState.update {
            it.copy(
                editComponentIntervalKm = value.filter { ch -> ch.isDigit() }.take(7),
                editComponentError = null,
            )
        }
    }

    fun updateEditComponentLastServiceKm(value: String) {
        _uiState.update {
            it.copy(
                editComponentLastServiceKm = value.filter { ch -> ch.isDigit() }.take(7),
                editComponentError = null,
            )
        }
    }

    fun submitEditComponent() {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val existing = current.editingComponent ?: return

        val trimmedName = current.editComponentName.trim()
        val parsedIntervalKm = current.editComponentIntervalKm.toIntOrNull()
        val parsedLastServiceKm = current.editComponentLastServiceKm.toIntOrNull()

        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(editComponentError = "Nama komponen wajib diisi.") }
            return
        }
        if (parsedIntervalKm == null || parsedIntervalKm <= 0) {
            _uiState.update { it.copy(editComponentError = "Interval servis harus angka lebih dari 0 km.") }
            return
        }
        if (parsedLastServiceKm == null || parsedLastServiceKm < 0) {
            _uiState.update { it.copy(editComponentError = "KM servis terakhir wajib berupa angka ≥ 0.") }
            return
        }

        val updatedComponent = existing.copy(
            name = trimmedName,
            intervalKm = parsedIntervalKm,
            lastServiceKm = parsedLastServiceKm,
            lastServiceDateMillis = if (parsedLastServiceKm > existing.lastServiceKm) {
                System.currentTimeMillis()
            } else {
                existing.lastServiceDateMillis
            },
        )

        _uiState.update { it.copy(isSubmittingAction = true, editComponentError = null) }
        actionJob = viewModelScope.launch {
            try {
                val saved = repository.updateComponent(updatedComponent)
                _uiState.update { state ->
                    state.copy(
                        isSubmittingAction = false,
                        editingComponentId = null,
                        editComponentError = null,
                        components = state.components.map { comp ->
                            if (comp.id == saved.id) saved else comp
                        },
                        feedbackMessage = "Komponen \"${saved.name}\" berhasil diperbarui.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        editComponentError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyimpan perubahan komponen.",
                        ),
                    )
                }
            }
        }
    }

    fun updateResetCostInput(value: String) {
        _uiState.update { it.copy(resetCostInput = value.filter { ch -> ch.isDigit() }.take(10)) }
    }

    fun updateResetProviderInput(value: String) {
        _uiState.update { it.copy(resetProviderInput = value.take(60)) }
    }

    fun updateResetNotesInput(value: String) {
        _uiState.update { it.copy(resetNotesInput = value.take(200)) }
    }

    fun confirmResetComponentService() {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val vehicle = current.selectedVehicle ?: return
        val report = current.selectedComponentReport ?: return

        val cost = current.resetCostInput.toLongOrNull() ?: 0L
        val provider = current.resetProviderInput.trim()
        val isWorkshop = provider.isNotBlank()

        _uiState.update { it.copy(isSubmittingAction = true, actionErrorMessage = null) }
        actionJob = viewModelScope.launch {
            try {
                repository.markComponentServiced(
                    component = report.component,
                    currentOdometerKm = vehicle.odometerKm,
                    providerName = provider,
                    isWorkshop = isWorkshop,
                    cost = cost,
                    notes = current.resetNotesInput.trim(),
                )
                val components = repository.getComponents(vehicle.id)
                val records = repository.getServiceRecords(vehicle.id)

                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        selectedComponentIdForSheet = null,
                        components = components,
                        serviceRecords = records,
                        feedbackMessage = "${report.component.name} di-reset ke 100% & tercatat di Riwayat.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        actionErrorMessage = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyimpan reset servis komponen ke Supabase.",
                        ),
                    )
                }
            }
        }
    }

    // --- TAB 2: CATATAN SERVIS MANUAL & SINKRONISASI NOTA BENGKEL ---

    fun openAddHistorySheet() {
        val vehicle = _uiState.value.selectedVehicle ?: return
        _uiState.update {
            it.copy(
                isAddHistorySheetOpen = true,
                manualServiceType = "",
                manualProviderName = "",
                manualIsWorkshop = false,
                manualOdometerInput = vehicle.odometerKm.toString(),
                manualCostInput = "",
                manualNotesInput = "",
                manualHistoryError = null,
            )
        }
    }

    fun closeAddHistorySheet() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update { it.copy(isAddHistorySheetOpen = false, manualHistoryError = null) }
    }

    fun updateManualServiceType(value: String) {
        _uiState.update { it.copy(manualServiceType = value.take(80), manualHistoryError = null) }
    }

    fun updateManualProviderName(value: String) {
        _uiState.update { it.copy(manualProviderName = value.take(60), manualHistoryError = null) }
    }

    fun updateManualIsWorkshop(isWorkshop: Boolean) {
        _uiState.update { it.copy(manualIsWorkshop = isWorkshop) }
    }

    fun updateManualOdometer(value: String) {
        _uiState.update { it.copy(manualOdometerInput = value.filter { ch -> ch.isDigit() }.take(7), manualHistoryError = null) }
    }

    fun updateManualCost(value: String) {
        _uiState.update { it.copy(manualCostInput = value.filter { ch -> ch.isDigit() }.take(10), manualHistoryError = null) }
    }

    fun updateManualNotes(value: String) {
        _uiState.update { it.copy(manualNotesInput = value.take(200)) }
    }

    fun submitManualServiceRecord() {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val vehicle = current.selectedVehicle ?: return
        val type = current.manualServiceType.trim()
        val odo = current.manualOdometerInput.toIntOrNull()
        val cost = current.manualCostInput.toLongOrNull() ?: 0L

        if (type.isBlank()) {
            _uiState.update { it.copy(manualHistoryError = "Jenis servis wajib diisi.") }
            return
        }
        if (odo == null || odo < 0) {
            _uiState.update { it.copy(manualHistoryError = "Odometer wajib berupa angka ≥ 0.") }
            return
        }

        _uiState.update { it.copy(isSubmittingAction = true, manualHistoryError = null) }
        actionJob = viewModelScope.launch {
            try {
                repository.addManualServiceRecord(
                    vehicleId = vehicle.id,
                    odometerKm = odo,
                    serviceType = type,
                    providerName = current.manualProviderName,
                    isWorkshop = current.manualIsWorkshop,
                    cost = cost,
                    notes = current.manualNotesInput,
                )
                val records = repository.getServiceRecords(vehicle.id)
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        isAddHistorySheetOpen = false,
                        manualHistoryError = null,
                        serviceRecords = records,
                        feedbackMessage = "Catatan servis \"$type\" disimpan ke Buku Servis.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        manualHistoryError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyimpan catatan servis ke Supabase.",
                        ),
                    )
                }
            }
        }
    }

    fun syncWorkshopReceipts() {
        if (syncJob?.isActive == true) return
        val vehicle = _uiState.value.selectedVehicle ?: return

        _uiState.update {
            it.copy(
                isSyncingReceipts = true,
                actionErrorMessage = null,
                feedbackMessage = null,
            )
        }
        syncJob = viewModelScope.launch {
            try {
                val result = repository.syncWorkshopTransactions(vehicle)
                val updatedRecords = repository.getServiceRecords(vehicle.id)
                val updatedComponents = runCatching { repository.getComponents(vehicle.id) }.getOrNull()
                val currentState = _uiState.value
                val latestBookings = currentState.currentUser?.let { user ->
                    runCatching {
                        repository.getActiveBookings(user.id, currentState.vehicles)
                            .filterValues { booking ->
                                ActiveBookingStatusPolicy.isActive(booking.status, booking.transactionId)
                            }
                    }.getOrNull()
                }
                val latestRecommendations = runCatching {
                    repository.getWorkshopServiceRecommendations().associateBy { it.vehicleId }
                }.getOrNull()

                val resetSuffix = if (result.resetComponentNames.isNotEmpty()) {
                    " Komponen diperbarui: ${result.resetComponentNames.joinToString(", ")}."
                } else {
                    ""
                }

                val message = when {
                    result.newlySyncedCount > 0 ->
                        "${result.newlySyncedCount} nota bengkel baru untuk ${vehicle.plateNumber} berhasil disinkronkan!$resetSuffix"
                    result.backfilledCount > 0 ->
                        "Detail mekanik pada ${result.backfilledCount} nota bengkel untuk ${vehicle.plateNumber} berhasil dilengkapi!"
                    result.matchedTransactionCount > 0 ->
                        "Semua nota bengkel (${result.matchedTransactionCount}) untuk ${vehicle.plateNumber} sudah terbaru."
                    else ->
                        "Belum ditemukan nota transaksi selesai di bengkel mitra untuk plat ${vehicle.plateNumber}."
                }

                _uiState.update {
                    it.copy(
                        isSyncingReceipts = false,
                        components = updatedComponents ?: it.components,
                        serviceRecords = updatedRecords,
                        activeBookings = latestBookings ?: it.activeBookings,
                        workshopRecommendations = latestRecommendations ?: it.workshopRecommendations,
                        feedbackMessage = message,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSyncingReceipts = false,
                        actionErrorMessage = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal menyinkronkan nota dari bengkel mitra.",
                        ),
                    )
                }
            }
        }
    }

    // --- TAB 3: KATALOG BARANG & JASA BENGKEL ---

    fun setPreferredCatalogCategory(category: String?) {
        val cleaned = category?.trim()?.takeIf { it.isNotBlank() && !it.equals("Semua", ignoreCase = true) }
        _uiState.update { it.copy(preferredCatalogCategory = cleaned) }
    }

    fun clearPreferredCatalogCategory() {
        _uiState.update { it.copy(preferredCatalogCategory = null) }
    }

    fun openWorkshopCatalog(workshop: WorkshopPartner) {
        catalogJob?.cancel()
        val initialCategory = _uiState.value.preferredCatalogCategory
        _uiState.update { state ->
            // Keranjang bersifat per bengkel: otomatis reset jika berpindah ke bengkel berbeda
            val keepCart = state.cartWorkshopId == workshop.id
            state.copy(
                catalogWorkshop = workshop,
                catalogItems = emptyList(),
                isLoadingCatalog = true,
                catalogError = null,
                catalogOnlyCompatible = true,
                catalogSelectedCategory = initialCategory,
                catalogSearchQuery = "",
                cartWorkshopId = if (keepCart) state.cartWorkshopId else null,
                cartItems = if (keepCart) state.cartItems else emptyList(),
            )
        }
        catalogJob = viewModelScope.launch {
            try {
                val items = repository.getWorkshopPublicCatalog(workshop.id)
                if (_uiState.value.catalogWorkshop?.id != workshop.id) return@launch
                _uiState.update {
                    it.copy(
                        catalogItems = items,
                        isLoadingCatalog = false,
                        catalogError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value.catalogWorkshop?.id != workshop.id) return@launch
                _uiState.update {
                    it.copy(
                        isLoadingCatalog = false,
                        catalogError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal memuat katalog barang bengkel. Silakan coba lagi.",
                        ),
                    )
                }
            }
        }
    }

    fun closeWorkshopCatalog() {
        catalogJob?.cancel()
        catalogJob = null
        _uiState.update {
            it.copy(
                catalogWorkshop = null,
                isLoadingCatalog = false,
                catalogError = null,
            )
        }
    }

    fun toggleCatalogOnlyCompatible(onlyCompatible: Boolean) {
        _uiState.update { it.copy(catalogOnlyCompatible = onlyCompatible) }
    }

    fun selectCatalogCategory(category: String?) {
        val normalized = category?.trim()?.takeIf { it.isNotBlank() && !it.equals("Semua", ignoreCase = true) }
        _uiState.update { it.copy(catalogSelectedCategory = normalized) }
    }

    fun updateCatalogSearchQuery(query: String) {
        _uiState.update { it.copy(catalogSearchQuery = query.take(80)) }
    }

    fun resetCatalogFilters() {
        _uiState.update {
            it.copy(
                catalogOnlyCompatible = false,
                catalogSelectedCategory = null,
                catalogSearchQuery = "",
            )
        }
    }

    fun addToCatalogCart(workshopId: String, item: WorkshopCatalogItem) {
        if (!item.isOrderable) return
        _uiState.update { state ->
            val baseList = if (state.cartWorkshopId == workshopId) {
                state.cartItems.toMutableList()
            } else {
                mutableListOf()
            }
            val existingIdx = baseList.indexOfFirst { it.item.id == item.id }
            if (existingIdx >= 0) {
                val existing = baseList[existingIdx]
                val isService = isServiceCatalogItem(existing.item)
                val maxQty = if (isService || existing.item.stockQty <= 0) 99 else existing.item.stockQty
                if (existing.safeQuantity < maxQty) {
                    baseList[existingIdx] = existing.copy(
                        item = item,
                        quantity = existing.safeQuantity + 1,
                    )
                }
            } else {
                baseList.add(CatalogCartItem(item = item, quantity = 1))
            }
            state.copy(
                cartWorkshopId = workshopId,
                cartItems = baseList.toList(),
                bookingError = null,
            )
        }
    }

    fun incrementCartItem(itemId: String) {
        _uiState.update { state ->
            val idx = state.cartItems.indexOfFirst { it.item.id == itemId }
            if (idx < 0) return@update state
            val currentItem = state.cartItems[idx]
            val isService = isServiceCatalogItem(currentItem.item)
            val maxQty = if (isService || currentItem.item.stockQty <= 0) 99 else currentItem.item.stockQty
            if (currentItem.safeQuantity >= maxQty) return@update state

            val updated = state.cartItems.toMutableList()
            updated[idx] = currentItem.copy(quantity = currentItem.safeQuantity + 1)
            state.copy(cartItems = updated.toList(), bookingError = null)
        }
    }

    fun decrementCartItem(itemId: String) {
        _uiState.update { state ->
            val idx = state.cartItems.indexOfFirst { it.item.id == itemId }
            if (idx < 0) return@update state
            val currentItem = state.cartItems[idx]
            val updated = state.cartItems.toMutableList()
            if (currentItem.safeQuantity <= 1) {
                updated.removeAt(idx)
            } else {
                updated[idx] = currentItem.copy(quantity = currentItem.safeQuantity - 1)
            }
            state.copy(
                cartWorkshopId = if (updated.isEmpty()) null else state.cartWorkshopId,
                cartItems = updated.toList(),
                bookingError = null,
            )
        }
    }

    fun removeCartItem(itemId: String) {
        _uiState.update { state ->
            val updated = state.cartItems.filterNot { it.item.id == itemId }
            state.copy(
                cartWorkshopId = if (updated.isEmpty()) null else state.cartWorkshopId,
                cartItems = updated,
                bookingError = null,
            )
        }
    }

    fun clearCatalogCart() {
        _uiState.update {
            it.copy(
                cartWorkshopId = null,
                cartItems = emptyList(),
            )
        }
    }

    fun proceedCatalogCartToBooking(
        workshop: WorkshopPartner,
        today: LocalDate = LocalDate.now(),
    ) {
        closeWorkshopCatalog()
        openBookingSheet(workshop = workshop, today = today)
    }

    fun openBookingFromCatalogItem(workshop: WorkshopPartner, item: WorkshopCatalogItem) {
        addToCatalogCart(workshopId = workshop.id, item = item)
        closeWorkshopCatalog()
        openBookingSheet(workshop)
        val noteLine = "Minta item katalog: ${item.name}"
        _uiState.update { state ->
            val combinedNotes = if (state.bookingCustomNotes.isBlank()) {
                noteLine
            } else {
                "${state.bookingCustomNotes}; $noteLine"
            }.take(200)
            state.copy(bookingCustomNotes = combinedNotes, bookingError = null)
        }
    }

    private fun isServiceCatalogItem(item: WorkshopCatalogItem): Boolean =
        SparePartRecommendationEngine.resolveDisplayCategory(item).equals("Jasa", ignoreCase = true)

    // --- TAB 3: BOOKING BENGKEL MITRA ---

    fun openBookingSheet(
        workshop: WorkshopPartner,
        today: LocalDate = LocalDate.now(),
    ) {
        val current = _uiState.value
        val vehicle = current.selectedVehicle
        val recommendations = if (vehicle != null) {
            BookingRecommendationEngine.buildBookingRecommendations(
                vehicle = vehicle,
                components = current.components,
                workshopRecommendation = current.activeWorkshopRecommendation,
                today = today,
            )
        } else {
            emptyList()
        }
        val preselectedIds = recommendations
            .filter { it.isPreselected }
            .map { it.id }
            .toSet()

        _uiState.update {
            it.copy(
                bookingWorkshop = workshop,
                bookingRecommendations = recommendations,
                selectedRecommendationIds = preselectedIds,
                selectedPackageIds = emptySet(),
                bookingCustomNotes = "",
                bookingScheduledDate = today.toString(),
                bookingScheduledTime = GarageUiState.DEFAULT_BOOKING_TIME,
                bookingManualTimeMode = false,
                bookingError = null,
            )
        }
    }

    fun updateBookingScheduledDate(isoDate: String) {
        _uiState.update { it.copy(bookingScheduledDate = isoDate.trim().take(10), bookingError = null) }
    }

    fun updateBookingScheduledTime(value: String) {
        val cleaned = value.filter { it.isDigit() || it == ':' }.take(5)
        _uiState.update { it.copy(bookingScheduledTime = cleaned, bookingError = null) }
    }

    fun toggleBookingManualTimeMode(enabled: Boolean) {
        _uiState.update { it.copy(bookingManualTimeMode = enabled, bookingError = null) }
    }

    fun openBookingFromRecommendation(recommendation: WorkshopServiceRecommendation) {
        val workshops = _uiState.value.workshops
        val matched = recommendation.workshopId?.let { id ->
            workshops.firstOrNull { it.id == id }
        } ?: recommendation.workshopName?.let { name ->
            workshops.firstOrNull { it.name.equals(name, ignoreCase = true) }
        }
        if (matched != null) {
            openBookingSheet(matched)
        }
    }

    fun closeBookingSheet() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update {
            it.copy(
                bookingWorkshop = null,
                bookingRecommendations = emptyList(),
                selectedRecommendationIds = emptySet(),
                selectedPackageIds = emptySet(),
                bookingError = null,
            )
        }
    }

    fun toggleBookingRecommendation(recommendationId: String) {
        _uiState.update { state ->
            val updated = if (recommendationId in state.selectedRecommendationIds) {
                state.selectedRecommendationIds - recommendationId
            } else {
                state.selectedRecommendationIds + recommendationId
            }
            state.copy(selectedRecommendationIds = updated, bookingError = null)
        }
    }

    fun toggleServicePackage(packageId: String) {
        _uiState.update { state ->
            val updated = if (packageId in state.selectedPackageIds) {
                state.selectedPackageIds - packageId
            } else {
                state.selectedPackageIds + packageId
            }
            state.copy(selectedPackageIds = updated, bookingError = null)
        }
    }

    fun updateBookingCustomNotes(value: String) {
        _uiState.update { it.copy(bookingCustomNotes = value.take(200), bookingError = null) }
    }

    fun submitBooking(onBookedSuccess: () -> Unit = {}) {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val user = current.currentUser ?: return
        val vehicle = current.selectedVehicle ?: return
        val workshop = current.bookingWorkshop ?: return
        val estimate = current.bookingEstimate
        val complaintWithTag = current.buildBookingComplaintWithRecommendations()
        val catalogBookingItems = current.buildStructuredBookingItems()

        if (complaintWithTag.isBlank() && catalogBookingItems.isEmpty()) {
            _uiState.update { it.copy(bookingError = "Pilih minimal 1 paket/item servis atau tulis keluhan.") }
            return
        }

        val cleanedScheduledDate = current.bookingScheduledDate.trim().takeIf { it.isNotBlank() }
        if (cleanedScheduledDate != null && runCatching { LocalDate.parse(cleanedScheduledDate) }.isFailure) {
            _uiState.update { it.copy(bookingError = "Format tanggal jadwal servis tidak valid (YYYY-MM-DD).") }
            return
        }

        val cleanedScheduledTime = current.bookingScheduledTime.trim().takeIf { it.isNotBlank() }
        if (cleanedScheduledTime != null && !BOOKING_TIME_REGEX.matches(cleanedScheduledTime)) {
            _uiState.update { it.copy(bookingError = "Format jam servis tidak valid (contoh: 09:00 atau 14:30).") }
            return
        }

        val bookingCartItems = current.activeBookingCartItems
        val resolvedCatalogTotal = bookingCartItems.sumOf { it.subtotal }.takeIf { it > 0L }

        _uiState.update { it.copy(isSubmittingAction = true, bookingError = null) }
        actionJob = viewModelScope.launch {
            try {
                val bodyTypeLabel = detectMotorcycleBodyType(vehicle.brand, vehicle.model).label
                val booking = repository.createBooking(
                    userId = user.id,
                    customerName = user.displayName,
                    customerPhone = user.phone,
                    vehicle = vehicle,
                    workshop = workshop,
                    serviceSummary = complaintWithTag,
                    estimatedCost = resolvedCatalogTotal ?: 0L,
                    vehicleBrand = vehicle.brand.trim().takeIf { it.isNotBlank() },
                    vehicleModel = vehicle.model.trim().takeIf { it.isNotBlank() },
                    vehicleType = bodyTypeLabel,
                    odometerKm = vehicle.odometerKm.coerceAtLeast(0),
                    scheduledDate = cleanedScheduledDate,
                    scheduledTime = cleanedScheduledTime,
                    cartItems = bookingCartItems,
                    bookingItems = catalogBookingItems,
                    estimatedTotal = resolvedCatalogTotal,
                )
                val workshopsResult = repository.getWorkshopPartners()

                _uiState.update { state ->
                    val shouldClearCart = state.cartWorkshopId == workshop.id
                    state.copy(
                        isSubmittingAction = false,
                        bookingWorkshop = null,
                        bookingRecommendations = emptyList(),
                        selectedRecommendationIds = emptySet(),
                        selectedPackageIds = emptySet(),
                        cartWorkshopId = if (shouldClearCart) null else state.cartWorkshopId,
                        cartItems = if (shouldClearCart) emptyList() else state.cartItems,
                        bookingError = null,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = state.activeBookings + (vehicle.id to booking),
                        feedbackMessage = "Booking antrean di ${workshop.name} untuk ${vehicle.plateNumber} berhasil dikirim!",
                    )
                }
                onBookedSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        bookingError = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal mengirim booking antrean ke bengkel.",
                        ),
                    )
                }
            }
        }
    }

    fun cancelActiveBooking() {
        if (actionJob?.isActive == true) return
        val current = _uiState.value
        val user = current.currentUser ?: return
        val vehicle = current.selectedVehicle ?: return
        val booking = current.activeBookings[vehicle.id] ?: return

        _uiState.update { it.copy(isSubmittingAction = true, actionErrorMessage = null) }
        actionJob = viewModelScope.launch {
            try {
                repository.cancelBooking(bookingId = booking.id, userId = user.id)
                val workshopsResult = repository.getWorkshopPartners()
                _uiState.update { state ->
                    state.copy(
                        isSubmittingAction = false,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = state.activeBookings - vehicle.id,
                        feedbackMessage = "Booking servis di ${booking.workshopName} dibatalkan.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        actionErrorMessage = ErrorMessageMapper.map(
                            error = e,
                            fallback = "Gagal membatalkan booking servis.",
                        ),
                    )
                }
            }
        }
    }

    fun resetForLogout() {
        loadJob?.cancel()
        bookingRefreshJob?.cancel()
        actionJob?.cancel()
        syncJob?.cancel()
        catalogJob?.cancel()
        loadJob = null
        bookingRefreshJob = null
        actionJob = null
        syncJob = null
        catalogJob = null
        repository.clearLocalCache()
        val currentPrefs = _uiState.value
        _uiState.value = GarageUiState(
            reminderEnabled = currentPrefs.reminderEnabled,
            reminderThresholdPercent = currentPrefs.reminderThresholdPercent,
            lastSyncedAtMillis = currentPrefs.lastSyncedAtMillis,
            seenHistoryEventIds = currentPrefs.seenHistoryEventIds,
        )
    }

    companion object {
        private val BOOKING_TIME_REGEX = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$")

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GarageViewModel(SupabaseGarageRepository())
            }
        }

        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            val appContext = context.applicationContext
            initializer {
                val dao = GarageDatabase.getInstance(appContext).garageDao()
                val preferences = GaragePreferences(appContext)
                val repository = SupabaseGarageRepository(
                    garageDao = dao,
                    preferencesStore = preferences,
                )
                GarageViewModel(
                    repository = repository,
                    preferencesStore = preferences,
                )
            }
        }
    }
}
