package com.motologic.garage.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.motologic.garage.data.local.VehiclePhotoStorage
import com.motologic.garage.data.model.ActiveBooking
import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.SparePartPriority
import com.motologic.garage.data.model.SparePartRecommendation
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.WorkshopServiceRecommendation
import com.motologic.garage.domain.BookingRecommendationEngine
import com.motologic.garage.domain.MotorcycleBodyType
import com.motologic.garage.domain.detectMotorcycleBodyType
import com.motologic.garage.ui.components.MotorcycleHealthMap
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import com.motologic.garage.ui.viewmodel.GarageUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val idLocale: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val kmFormat: NumberFormat = NumberFormat.getNumberInstance(idLocale)
private val dateFormat: SimpleDateFormat = SimpleDateFormat("dd MMM yyyy", idLocale)

private fun formatKm(km: Int): String = "${kmFormat.format(km)} km"
private fun formatDate(millis: Long): String = dateFormat.format(Date(millis))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleDashboardScreen(
    uiState: GarageUiState,
    onRefresh: () -> Unit,
    onSelectVehicle: (String) -> Unit,
    onOpenAddVehicle: () -> Unit,
    onCloseAddVehicle: () -> Unit,
    onAddBrandChange: (String) -> Unit,
    onAddModelChange: (String) -> Unit,
    onAddPlateChange: (String) -> Unit,
    onAddBodyTypeChange: (VehicleBodyType) -> Unit,
    onAddOdometerChange: (String) -> Unit,
    onSubmitAddVehicle: () -> Unit,
    onOpenUpdateKm: () -> Unit,
    onCloseUpdateKm: () -> Unit,
    onUpdateKmInputChange: (String) -> Unit,
    onSubmitUpdateKm: () -> Unit,
    onOpenComponentDetail: (String) -> Unit,
    onCloseComponentDetail: () -> Unit,
    onResetCostChange: (String) -> Unit,
    onResetProviderChange: (String) -> Unit,
    onResetNotesChange: (String) -> Unit,
    onConfirmResetService: () -> Unit,
    onOpenEditComponent: (String) -> Unit = {},
    onCloseEditComponent: () -> Unit = {},
    onEditComponentNameChange: (String) -> Unit = {},
    onEditComponentIntervalKmChange: (String) -> Unit = {},
    onEditComponentLastServiceKmChange: (String) -> Unit = {},
    onSubmitEditComponent: () -> Unit = {},
    onCancelActiveBooking: () -> Unit,
    onBookFromRecommendation: (WorkshopServiceRecommendation) -> Unit = {},
    onCheckSparePartInWorkshops: (String?) -> Unit = {},
    onPhotoSavedFeedback: (String) -> Unit,
    onPhotoErrorFeedback: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semanticColors = GarageThemeDefaults.colors
    val selectedVehicle = uiState.selectedVehicle
    val componentReports = uiState.componentReports
    val sparePartRecommendations = uiState.sparePartRecommendations
    val activeBooking = uiState.activeBookingForSelectedVehicle
    val activeRecommendation = uiState.activeWorkshopRecommendation

    // State lokal untuk alur kamera + preview foto motor aktif
    var photoVersion by remember { mutableIntStateOf(0) }
    var vehiclePhotoBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var pendingCaptureVehicleId by remember { mutableStateOf<String?>(null) }
    var pendingCaptureVehicleName by remember { mutableStateOf<String?>(null) }
    var manualBodyTypeOverride by rememberSaveable(selectedVehicle?.id) {
        mutableStateOf<MotorcycleBodyType?>(null)
    }

    LaunchedEffect(selectedVehicle?.id, photoVersion) {
        val vehicleId = selectedVehicle?.id
        vehiclePhotoBitmap = if (vehicleId == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                VehiclePhotoStorage.getSavedPhotoFileIfExists(context, vehicleId)
                    ?.let { file -> VehiclePhotoStorage.decodeSampledBitmap(file)?.asImageBitmap() }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { saved ->
        val captureFile = pendingCaptureFile
        val targetVehicleId = pendingCaptureVehicleId
        val targetVehicleName = pendingCaptureVehicleName ?: "motor"
        pendingCaptureFile = null
        pendingCaptureVehicleId = null
        pendingCaptureVehicleName = null

        if (saved && captureFile != null && targetVehicleId != null) {
            val committed = VehiclePhotoStorage.commitCapturedPhoto(context, targetVehicleId, captureFile)
            if (committed != null) {
                photoVersion++
                onPhotoSavedFeedback("Foto $targetVehicleName berhasil disimpan.")
            } else {
                onPhotoErrorFeedback("Gagal menyimpan foto kendaraan. Silakan coba lagi.")
            }
        } else {
            VehiclePhotoStorage.discardPendingCapture(captureFile)
        }
    }

    fun launchCameraForVehicle(vehicle: Vehicle) {
        val captureResult = runCatching {
            VehiclePhotoStorage.createPendingCaptureTarget(context, vehicle.id)
        }
        val target = captureResult.getOrNull()
        if (target == null) {
            onPhotoErrorFeedback("Tidak dapat menyiapkan kamera untuk mengambil foto motor.")
            return
        }
        pendingCaptureFile = target.first
        pendingCaptureVehicleId = vehicle.id
        pendingCaptureVehicleName = vehicle.fullName
        runCatching {
            takePictureLauncher.launch(target.second)
        }.onFailure {
            VehiclePhotoStorage.discardPendingCapture(target.first)
            pendingCaptureFile = null
            pendingCaptureVehicleId = null
            pendingCaptureVehicleName = null
            onPhotoErrorFeedback("Aplikasi kamera tidak tersedia di perangkat ini.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val vehicle = selectedVehicle
        if (granted && vehicle != null) {
            launchCameraForVehicle(vehicle)
        } else if (!granted) {
            onPhotoErrorFeedback("Izin kamera ditolak. Aktifkan izin kamera di Pengaturan untuk mengambil foto motor.")
        }
    }

    fun handleTakePhotoClick(vehicle: Vehicle) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraForVehicle(vehicle)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        // Notifikasi Error Jaringan / Sinkronisasi
        if (!uiState.actionErrorMessage.isNullOrBlank()) {
            item(key = "error_banner") {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = Dimens.smMd, end = Dimens.xs, top = Dimens.xs, bottom = Dimens.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = uiState.actionErrorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = Dimens.xs),
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tutup pesan error",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(Dimens.iconSm),
                            )
                        }
                    }
                }
            }
        }

        // Notifikasi Feedback
        if (!uiState.feedbackMessage.isNullOrBlank()) {
            item(key = "feedback_banner") {
                Surface(
                    color = semanticColors.successContainer,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = Dimens.smMd, end = Dimens.xs, top = Dimens.xs, bottom = Dimens.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = uiState.feedbackMessage,
                            color = semanticColors.onSuccessContainer,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = Dimens.xs),
                        )
                        IconButton(onClick = onDismissFeedback) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tutup notifikasi",
                                tint = semanticColors.onSuccessContainer,
                                modifier = Modifier.size(Dimens.iconSm),
                            )
                        }
                    }
                }
            }
        }

        // Header Pemilih Motor Aktif + Tombol Tambah Motor
        item(key = "vehicle_selector") {
            VehicleSelectorRow(
                vehicles = uiState.vehicles,
                selectedVehicleId = selectedVehicle?.id,
                onSelectVehicle = onSelectVehicle,
                onAddVehicleClick = onOpenAddVehicle,
            )
        }

        // Banner Booking Aktif (jika sudah booking dari Tab Bengkel)
        if (activeBooking != null) {
            item(key = "active_booking_${activeBooking.id}") {
                ActiveBookingBanner(
                    booking = activeBooking,
                    onCancelClick = onCancelActiveBooking,
                )
            }
        }

        // Kartu Pengingat Rekomendasi Servis dari Mekanik
        if (selectedVehicle != null && activeRecommendation != null && activeRecommendation.hasContent) {
            item(key = "mechanic_recommendation_${activeRecommendation.workOrderId}") {
                MechanicRecommendationCard(
                    vehicle = selectedVehicle,
                    recommendation = activeRecommendation,
                    onBookClick = { onBookFromRecommendation(activeRecommendation) },
                )
            }
        }

        // Kartu Odometer Saat Ini + Tombol Cepat Update KM & Foto Motor
        if (selectedVehicle != null) {
            item(key = "odometer_${selectedVehicle.id}") {
                OdometerCard(
                    vehicle = selectedVehicle,
                    attentionCount = uiState.attentionCount,
                    photoBitmap = vehiclePhotoBitmap,
                    onUpdateKmClick = onOpenUpdateKm,
                    onTakePhotoClick = { handleTakePhotoClick(selectedVehicle) },
                )
            }

            // Visual Peta Kesehatan Motor (Blueprint 2.5D — deteksi otomatis + pemilih manual)
            item(key = "health_map_${selectedVehicle.id}") {
                val activeBlueprintType = manualBodyTypeOverride
                    ?: detectMotorcycleBodyType(selectedVehicle.brand, selectedVehicle.model)
                MotorcycleHealthMap(
                    bodyType = activeBlueprintType,
                    componentReports = componentReports,
                    onHotspotClick = { report -> onOpenComponentDetail(report.component.id) },
                    onBodyTypeSelected = { chosen -> manualBodyTypeOverride = chosen },
                )
            }

            // Rekomendasi Spare Part Otomatis sesuai tipe motor & KM aktif
            if (sparePartRecommendations.isNotEmpty()) {
                item(key = "spare_part_recs_${selectedVehicle.id}") {
                    SparePartRecommendationSection(
                        vehicle = selectedVehicle,
                        bodyTypeLabel = uiState.activeVehicleBodyTypeLabel,
                        recommendations = sparePartRecommendations,
                        onCheckAllInWorkshops = { onCheckSparePartInWorkshops(null) },
                        onPartClick = { rec -> onCheckSparePartInWorkshops(rec.category) },
                    )
                }
            }
        }

        // Header Daftar Komponen
        item(key = "components_header") {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                Text(
                    text = "Komponen Perlu Perhatian",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Diurutkan dari kondisi paling kritis. Ketuk untuk catat servis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Daftar Kartu Komponen
        items(
            items = componentReports,
            key = { it.component.id },
        ) { report ->
            ComponentHealthCard(
                report = report,
                onClick = { onOpenComponentDetail(report.component.id) },
                onEditClick = { onOpenEditComponent(report.component.id) },
            )
        }
    }
    }

    // Bottom Sheet: Detail Part & Catat Sudah Servis (Reset 100%)
    val selectedReport = uiState.selectedComponentReport
    if (selectedReport != null && selectedVehicle != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseComponentDetail,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ComponentDetailResetSheet(
                vehicle = selectedVehicle,
                report = selectedReport,
                costInput = uiState.resetCostInput,
                providerInput = uiState.resetProviderInput,
                notesInput = uiState.resetNotesInput,
                isSubmitting = uiState.isSubmittingAction,
                onCostChange = onResetCostChange,
                onProviderChange = onResetProviderChange,
                onNotesChange = onResetNotesChange,
                onEditComponentClick = { onOpenEditComponent(selectedReport.component.id) },
                onConfirmReset = onConfirmResetService,
                onClose = onCloseComponentDetail,
            )
        }
    }

    // Dialog: Edit Komponen (Nama, Interval KM, KM Servis Terakhir)
    val editingComp = uiState.editingComponent
    if (editingComp != null) {
        EditComponentDialog(
            originalName = editingComp.name,
            nameInput = uiState.editComponentName,
            intervalKmInput = uiState.editComponentIntervalKm,
            lastServiceKmInput = uiState.editComponentLastServiceKm,
            errorMessage = uiState.editComponentError,
            isSubmitting = uiState.isSubmittingAction,
            onNameChange = onEditComponentNameChange,
            onIntervalKmChange = onEditComponentIntervalKmChange,
            onLastServiceKmChange = onEditComponentLastServiceKmChange,
            onConfirm = onSubmitEditComponent,
            onDismiss = onCloseEditComponent,
        )
    }

    // Bottom Sheet: Tambah Motor
    if (uiState.isAddVehicleSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseAddVehicle,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AddVehicleSheetContent(
                uiState = uiState,
                onBrandChange = onAddBrandChange,
                onModelChange = onAddModelChange,
                onPlateChange = onAddPlateChange,
                onBodyTypeChange = onAddBodyTypeChange,
                onOdometerChange = onAddOdometerChange,
                onSubmit = onSubmitAddVehicle,
                onClose = onCloseAddVehicle,
            )
        }
    }

    // Dialog: Update KM Cepat
    if (uiState.isUpdateKmDialogOpen && selectedVehicle != null) {
        UpdateKmDialog(
            vehicle = selectedVehicle,
            kmInput = uiState.updateKmInput,
            errorMessage = uiState.updateKmError,
            isSubmitting = uiState.isSubmittingAction,
            onInputChange = onUpdateKmInputChange,
            onConfirm = onSubmitUpdateKm,
            onDismiss = onCloseUpdateKm,
        )
    }
}

@Composable
private fun VehicleSelectorRow(
    vehicles: List<Vehicle>,
    selectedVehicleId: String?,
    onSelectVehicle: (String) -> Unit,
    onAddVehicleClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        vehicles.forEach { vehicle ->
            FilterChip(
                selected = vehicle.id == selectedVehicleId,
                onClick = { onSelectVehicle(vehicle.id) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.TwoWheeler,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                },
                label = {
                    Text(
                        text = "${vehicle.fullName} (${vehicle.plateNumber})",
                        fontWeight = FontWeight.SemiBold,
                    )
                },
            )
        }

        AssistChip(
            onClick = onAddVehicleClick,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSm),
                )
            },
            label = { Text("Tambah Motor", fontWeight = FontWeight.Bold) },
        )
    }
}

@Composable
private fun ActiveBookingBanner(
    booking: ActiveBooking,
    onCancelClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = semanticColors.warningContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Booking Servis Aktif • ${booking.workshopName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = semanticColors.onWarningContainer,
                )
                booking.displayScheduledSlot?.let { slot ->
                    Text(
                        text = "Jadwal: $slot",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semanticColors.onWarningContainer,
                    )
                }
                Text(
                    text = booking.serviceSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = semanticColors.onWarningContainer,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.sm))
            TextButton(onClick = onCancelClick) {
                Text(
                    text = "Batal",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun MechanicRecommendationCard(
    vehicle: Vehicle,
    recommendation: WorkshopServiceRecommendation,
    onBookClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val isApproaching = BookingRecommendationEngine.isMechanicRecommendationDueOrApproaching(
        recommendation = recommendation,
        currentOdometerKm = vehicle.odometerKm,
    )
    val kmCountdown = BookingRecommendationEngine.formatKmCountdown(
        currentOdometerKm = vehicle.odometerKm,
        targetKm = recommendation.nextServiceKm,
    )
    val dateCountdown = BookingRecommendationEngine.formatDateCountdown(
        targetIsoDate = recommendation.nextServiceDate,
    )
    val sourceLine = listOfNotNull(
        recommendation.workshopName?.takeIf { it.isNotBlank() } ?: "Bengkel Mitra MotoLogic",
        recommendation.mechanicName?.takeIf { it.isNotBlank() }?.let { "Mekanik: $it" },
    ).joinToString(" • ")

    val cardContainer = if (isApproaching) {
        semanticColors.warningContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val cardOnContainer = if (isApproaching) {
        semanticColors.onWarningContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        border = BorderStroke(
            Dimens.borderThin,
            if (isApproaching) semanticColors.warning.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                Icon(
                    imageVector = Icons.Filled.EventRepeat,
                    contentDescription = null,
                    tint = cardOnContainer,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Text(
                    text = "REKOMENDASI SERVIS DARI MEKANIK",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = cardOnContainer,
                )
            }

            Text(
                text = recommendation.nextServiceNote?.takeIf { it.isNotBlank() }
                    ?: "Jadwal servis lanjutan dari bengkel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cardOnContainer,
            )

            Text(
                text = sourceLine,
                style = MaterialTheme.typography.bodySmall,
                color = cardOnContainer.copy(alpha = 0.85f),
            )

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                if (kmCountdown != null) {
                    val targetLabel = recommendation.nextServiceKm?.let { " (target ${formatKm(it)})" }.orEmpty()
                    Text(
                        text = "• $kmCountdown$targetLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cardOnContainer,
                    )
                }
                if (dateCountdown != null) {
                    Text(
                        text = "• $dateCountdown",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cardOnContainer,
                    )
                }
                val estPrice = recommendation.nextServiceEstimatedPrice
                if (estPrice != null && estPrice > 0L) {
                    Text(
                        text = "• Estimasi biaya dari bengkel: Rp ${kmFormat.format(estPrice)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cardOnContainer,
                    )
                }
            }

            Button(
                onClick = onBookClick,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Spacer(modifier = Modifier.width(Dimens.xs))
                Text("Booking Servis", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SparePartRecommendationSection(
    vehicle: Vehicle,
    bodyTypeLabel: String,
    recommendations: List<SparePartRecommendation>,
    onCheckAllInWorkshops: () -> Unit,
    onPartClick: (SparePartRecommendation) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Rekomendasi Spare Part untuk ${vehicle.fullName} ($bodyTypeLabel)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Otomatis disesuaikan dengan tipe motor & odometer ${formatKm(vehicle.odometerKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(Dimens.xs))

            TextButton(onClick = onCheckAllInWorkshops) {
                Icon(
                    imageVector = Icons.Filled.Storefront,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Spacer(modifier = Modifier.width(Dimens.xs))
                Text("Cek di Bengkel", fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.smMd),
            contentPadding = PaddingValues(end = Dimens.xs),
        ) {
            items(
                items = recommendations,
                key = { it.id },
            ) { rec ->
                SparePartRecommendationCard(
                    recommendation = rec,
                    onClick = { onPartClick(rec) },
                )
            }
        }
    }
}

@Composable
private fun SparePartRecommendationCard(
    recommendation: SparePartRecommendation,
    onClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val isPriority = recommendation.priority == SparePartPriority.PRIORITY
    val priorityBg = if (isPriority) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        semanticColors.successContainer
    }
    val priorityText = if (isPriority) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        semanticColors.onSuccessContainer
    }

    Card(
        modifier = Modifier
            .width(244.dp)
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            Dimens.borderThin,
            if (isPriority) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.elevationSm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.smMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(Dimens.radiusXs),
                ) {
                    Text(
                        text = recommendation.category,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xxs),
                    )
                }

                Surface(
                    color = priorityBg,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = recommendation.priorityLabel,
                        color = priorityText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xxs),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                Text(
                    text = recommendation.partName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = recommendation.specHint,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = recommendation.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
            ) {
                Text(
                    text = "Cek stok di bengkel",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.iconSm),
                )
            }
        }
    }
}

@Composable
private fun OdometerCard(
    vehicle: Vehicle,
    attentionCount: Int,
    photoBitmap: ImageBitmap?,
    onUpdateKmClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusXl),
        colors = CardDefaults.cardColors(containerColor = semanticColors.bannerContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.elevationMd),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.smMd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Thumbnail Foto Motor (jika sudah diambil) atau placeholder kamera
                Surface(
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    color = semanticColors.onBanner.copy(alpha = 0.12f),
                    border = BorderStroke(Dimens.borderThin, semanticColors.onBannerMuted.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .clickable(onClick = onTakePhotoClick),
                ) {
                    if (photoBitmap != null) {
                        Image(
                            bitmap = photoBitmap,
                            contentDescription = "Foto ${vehicle.fullName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = "Ambil foto motor",
                                tint = semanticColors.onBannerMuted,
                                modifier = Modifier.size(Dimens.iconMd),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${vehicle.plateNumber} • ${vehicle.bodyType.displayLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = semanticColors.bannerAccent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = vehicle.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = semanticColors.onBanner,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "ODOMETER SAAT INI",
                        style = MaterialTheme.typography.labelSmall,
                        color = semanticColors.onBannerMuted,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = formatKm(vehicle.odometerKm),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = semanticColors.onBanner,
                    )
                }

                Text(
                    text = if (attentionCount > 0) "$attentionCount part perlu perhatian" else "Semua part aman",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (attentionCount > 0) semanticColors.warning else semanticColors.success,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
            ) {
                Button(
                    onClick = onUpdateKmClick,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    contentPadding = PaddingValues(horizontal = Dimens.smMd, vertical = Dimens.sm),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.minTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                    Spacer(modifier = Modifier.width(Dimens.xs))
                    Text("Update KM", fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = onTakePhotoClick,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    contentPadding = PaddingValues(horizontal = Dimens.smMd, vertical = Dimens.sm),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.minTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                    Spacer(modifier = Modifier.width(Dimens.xs))
                    Text(
                        text = if (photoBitmap != null) "Ganti Foto" else "Foto Motor",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ComponentHealthCard(
    report: ComponentHealthReport,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val (badgeBg, badgeText, progressColor) = when (report.status) {
        ComponentHealthStatus.AMAN -> Triple(
            semanticColors.successContainer,
            semanticColors.onSuccessContainer,
            semanticColors.success,
        )
        ComponentHealthStatus.SEGERA -> Triple(
            semanticColors.warningContainer,
            semanticColors.onWarningContainer,
            semanticColors.warning,
        )
        ComponentHealthStatus.KRITIS -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error,
        )
    }

    val remainingKmText = if (report.remainingKm >= 0) {
        "Sisa ${formatKm(report.remainingKm)}"
    } else {
        "Lewat ${formatKm(-report.remainingKm)}"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            Dimens.borderThin,
            if (report.status == ComponentHealthStatus.KRITIS) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.component.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$remainingKmText • Interval ${formatKm(report.component.intervalKm)} / ${report.component.intervalMonths} bln",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.sm))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "${report.healthPercent}% • ${report.status.label}",
                            color = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = Dimens.smMd, vertical = Dimens.xs),
                        )
                    }
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(Dimens.iconLg),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit komponen ${report.component.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(Dimens.iconSm),
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Dimens.iconMd),
                    )
                }
            }

            val animatedProgress by animateFloatAsState(
                targetValue = (report.healthPercent / 100f).coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = 550),
                label = "health_progress_${report.component.id}",
            )

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.sm)
                    .clip(RoundedCornerShape(Dimens.radiusXs)),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun ComponentDetailResetSheet(
    vehicle: Vehicle,
    report: ComponentHealthReport,
    costInput: String,
    providerInput: String,
    notesInput: String,
    isSubmitting: Boolean,
    onCostChange: (String) -> Unit,
    onProviderChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onEditComponentClick: () -> Unit,
    onConfirmReset: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.sheetHorizontal)
            .padding(bottom = Dimens.sheetBottom),
        verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.component.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "${vehicle.fullName} • Kesehatan ${report.healthPercent}% (${report.status.label})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEditComponentClick, enabled = !isSubmitting) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit nama atau interval komponen",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(imageVector = Icons.Filled.Close, contentDescription = "Tutup detail part")
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(Dimens.smMd),
                verticalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                Text(
                    text = "Servis terakhir: ${formatKm(report.component.lastServiceKm)} (${formatDate(report.component.lastServiceDateMillis)})",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Interval rekomendasi: ${formatKm(report.component.intervalKm)} atau ${report.component.intervalMonths} bulan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Reset akan mengatur ulang komponen ke 100% pada ${formatKm(vehicle.odometerKm)} dan mencatatnya ke tab Riwayat.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        OutlinedTextField(
            value = providerInput,
            onValueChange = onProviderChange,
            label = { Text("Nama Bengkel (Kosongkan jika Mandiri)") },
            placeholder = { Text("Contoh: MotoLogic Workshop Pusat") },
            singleLine = true,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = costInput,
            onValueChange = onCostChange,
            label = { Text("Biaya Servis (Rp, Opsional)") },
            placeholder = { Text("Contoh: 65000") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = notesInput,
            onValueChange = onNotesChange,
            label = { Text("Catatan (Opsional)") },
            placeholder = { Text("Contoh: Pakai oli SPX2 0.8L") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        HorizontalDivider()

        Button(
            onClick = onConfirmReset,
            enabled = !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.minTouchTarget),
            shape = RoundedCornerShape(Dimens.radiusMd),
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconSm),
                    strokeWidth = Dimens.borderThick,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(Dimens.sm))
                Text("Menyimpan...", fontWeight = FontWeight.Bold)
            } else {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Spacer(modifier = Modifier.width(Dimens.sm))
                Text("Catat Sudah Servis (Reset 100%)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddVehicleSheetContent(
    uiState: GarageUiState,
    onBrandChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onPlateChange: (String) -> Unit,
    onBodyTypeChange: (VehicleBodyType) -> Unit,
    onOdometerChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.sheetHorizontal)
            .padding(bottom = Dimens.sheetBottom),
        verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tambah Motor Baru",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = "Tutup")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            OutlinedTextField(
                value = uiState.addBrand,
                onValueChange = onBrandChange,
                label = { Text("Merk *") },
                placeholder = { Text("Honda") },
                singleLine = true,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = uiState.addModel,
                onValueChange = onModelChange,
                label = { Text("Model *") },
                placeholder = { Text("PCX 160") },
                singleLine = true,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            OutlinedTextField(
                value = uiState.addPlateNumber,
                onValueChange = onPlateChange,
                label = { Text("Plat Nomor *") },
                placeholder = { Text("AB 1234 XY") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = uiState.addOdometerInput,
                onValueChange = onOdometerChange,
                label = { Text("Odometer (KM) *") },
                placeholder = { Text("5000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "Tipe Bodi Motor",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            VehicleBodyType.entries.forEach { type ->
                FilterChip(
                    selected = uiState.addBodyType == type,
                    onClick = { onBodyTypeChange(type) },
                    label = { Text(type.displayLabel) },
                )
            }
        }

        if (!uiState.addVehicleError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = uiState.addVehicleError,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(Dimens.smMd),
                )
            }
        }

        Button(
            onClick = onSubmit,
            enabled = !uiState.isSubmittingAction,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.minTouchTarget),
            shape = RoundedCornerShape(Dimens.radiusMd),
        ) {
            if (uiState.isSubmittingAction) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconSm),
                    strokeWidth = Dimens.borderThick,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(Dimens.sm))
                Text("Menyimpan Motor...", fontWeight = FontWeight.Bold)
            } else {
                Text("Simpan Motor", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun UpdateKmDialog(
    vehicle: Vehicle,
    kmInput: String,
    errorMessage: String?,
    isSubmitting: Boolean,
    onInputChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Update Odometer", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                Text(
                    text = "${vehicle.fullName} • Saat ini: ${formatKm(vehicle.odometerKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = kmInput,
                    onValueChange = onInputChange,
                    enabled = !isSubmitting,
                    label = { Text("Odometer Baru (KM)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !errorMessage.isNullOrBlank(),
                    supportingText = errorMessage?.let { { Text(it) } },
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Batal") }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = !isSubmitting) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan", fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun EditComponentDialog(
    originalName: String,
    nameInput: String,
    intervalKmInput: String,
    lastServiceKmInput: String,
    errorMessage: String?,
    isSubmitting: Boolean,
    onNameChange: (String) -> Unit,
    onIntervalKmChange: (String) -> Unit,
    onLastServiceKmChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Edit Komponen",
                fontWeight = FontWeight.Black,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                Text(
                    text = "Sesuaikan nama, interval servis, atau KM servis terakhir untuk \"$originalName\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = onNameChange,
                    enabled = !isSubmitting,
                    label = { Text("Nama Komponen *") },
                    placeholder = { Text("Contoh: Rantai & Gir / Oli Mesin") },
                    singleLine = true,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = intervalKmInput,
                    onValueChange = onIntervalKmChange,
                    enabled = !isSubmitting,
                    label = { Text("Interval Servis (km) *") },
                    placeholder = { Text("Contoh: 2000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = lastServiceKmInput,
                    onValueChange = onLastServiceKmChange,
                    enabled = !isSubmitting,
                    label = { Text("KM Servis Terakhir *") },
                    placeholder = { Text("Contoh: 35000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Batal")
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = !isSubmitting) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan", fontWeight = FontWeight.Bold)
            }
        },
    )
}
