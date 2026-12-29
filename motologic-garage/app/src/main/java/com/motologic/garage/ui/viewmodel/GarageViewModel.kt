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
import com.motologic.garage.data.model.BookingEstimate
import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.ServicePackage
import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.GarageRepository
import com.motologic.garage.data.repository.SupabaseGarageRepository
import com.motologic.garage.data.util.ErrorMessageMapper
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val selectedPackageIds: Set<String> = emptySet(),
    val bookingCustomNotes: String = "",
    val bookingError: String? = null,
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

    val attentionCount: Int
        get() = componentReports.count { it.status != ComponentHealthStatus.AMAN }

    val totalServiceCost: Long
        get() = serviceRecords.sumOf { it.cost }

    val activeBookingForSelectedVehicle: ActiveBooking?
        get() = selectedVehicle?.id?.let { activeBookings[it] }

    val servicePackages: List<ServicePackage>
        get() = ComponentHealthCalculator.defaultServicePackages

    val bookingEstimate: BookingEstimate
        get() = ComponentHealthCalculator.calculateBookingEstimate(
            selectedPackageIds = selectedPackageIds,
            customNotes = bookingCustomNotes,
        )
}

class GarageViewModel(
    private val repository: GarageRepository,
    private val preferencesStore: GaragePreferencesStore? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GarageUiState())
    val uiState: StateFlow<GarageUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var actionJob: Job? = null
    private var syncJob: Job? = null

    init {
        preferencesStore?.let { store ->
            viewModelScope.launch {
                store.preferencesFlow.collect { prefs ->
                    _uiState.update {
                        it.copy(
                            reminderEnabled = prefs.reminderEnabled,
                            reminderThresholdPercent = prefs.reminderThresholdPercent,
                            lastSyncedAtMillis = prefs.lastSyncedAtMillis,
                        )
                    }
                }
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

                val components = activeId?.let { repository.getComponents(it) }.orEmpty()
                val records = activeId?.let { repository.getServiceRecords(it) }.orEmpty()
                val workshopsResult = repository.getWorkshopPartners()
                val bookings = repository.getActiveBookings(user.id, vehicles)

                _uiState.update {
                    it.copy(
                        currentUser = user,
                        hasLoadedInitialVehicles = true,
                        loadedUserId = user.id,
                        isLoadingInitial = false,
                        initialLoadError = null,
                        vehicles = vehicles,
                        selectedVehicleId = activeId,
                        components = components,
                        serviceRecords = records,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = bookings,
                    )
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

                val components = activeId?.let { repository.getComponents(it) }.orEmpty()
                val records = activeId?.let { repository.getServiceRecords(it) }.orEmpty()
                val workshopsResult = repository.getWorkshopPartners()
                val bookings = repository.getActiveBookings(user.id, vehicles)

                _uiState.update {
                    it.copy(
                        hasLoadedInitialVehicles = true,
                        loadedUserId = user.id,
                        isRefreshing = false,
                        vehicles = vehicles,
                        selectedVehicleId = activeId,
                        components = components,
                        serviceRecords = records,
                        workshops = workshopsResult.workshops,
                        isWorkshopsFallback = workshopsResult.isFallback,
                        activeBookings = bookings,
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
                            fallback = "Gagal menyegarkan data garasi. Periksa koneksi internet Anda.",
                        ),
                    )
                }
            }
        }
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
                val components = repository.getComponents(vehicleId)
                val records = repository.getServiceRecords(vehicleId)
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        components = components,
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
                        activeBookings = bookings,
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

                val message = when {
                    result.newlySyncedCount > 0 ->
                        "${result.newlySyncedCount} nota bengkel baru untuk ${vehicle.plateNumber} berhasil disinkronkan!"
                    result.matchedTransactionCount > 0 ->
                        "Semua nota bengkel (${result.matchedTransactionCount}) untuk ${vehicle.plateNumber} sudah terbaru."
                    else ->
                        "Belum ditemukan nota transaksi selesai di bengkel mitra untuk plat ${vehicle.plateNumber}."
                }

                _uiState.update {
                    it.copy(
                        isSyncingReceipts = false,
                        serviceRecords = updatedRecords,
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

    // --- TAB 3: BOOKING BENGKEL MITRA ---

    fun openBookingSheet(workshop: WorkshopPartner) {
        _uiState.update {
            it.copy(
                bookingWorkshop = workshop,
                selectedPackageIds = emptySet(),
                bookingCustomNotes = "",
                bookingError = null,
            )
        }
    }

    fun closeBookingSheet() {
        if (_uiState.value.isSubmittingAction) return
        _uiState.update { it.copy(bookingWorkshop = null, bookingError = null) }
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

        if (estimate.summaryText.isBlank()) {
            _uiState.update { it.copy(bookingError = "Pilih minimal 1 paket servis atau tulis keluhan.") }
            return
        }

        _uiState.update { it.copy(isSubmittingAction = true, bookingError = null) }
        actionJob = viewModelScope.launch {
            try {
                val booking = repository.createBooking(
                    userId = user.id,
                    customerName = user.displayName,
                    customerPhone = user.phone,
                    vehicle = vehicle,
                    workshop = workshop,
                    serviceSummary = estimate.summaryText,
                    estimatedCost = estimate.totalEstimatedCost,
                )
                val workshopsResult = repository.getWorkshopPartners()

                _uiState.update { state ->
                    state.copy(
                        isSubmittingAction = false,
                        bookingWorkshop = null,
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
        actionJob?.cancel()
        syncJob?.cancel()
        loadJob = null
        actionJob = null
        syncJob = null
        repository.clearLocalCache()
        val currentPrefs = _uiState.value
        _uiState.value = GarageUiState(
            reminderEnabled = currentPrefs.reminderEnabled,
            reminderThresholdPercent = currentPrefs.reminderThresholdPercent,
            lastSyncedAtMillis = currentPrefs.lastSyncedAtMillis,
        )
    }

    companion object {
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
