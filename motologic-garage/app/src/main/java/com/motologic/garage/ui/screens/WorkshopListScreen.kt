package com.motologic.garage.ui.screens

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.motologic.garage.data.model.QueueStatus
import com.motologic.garage.data.model.ServicePackage
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import com.motologic.garage.ui.viewmodel.GarageUiState
import java.text.NumberFormat
import java.util.Locale

private val wsNumberFormat: NumberFormat =
    NumberFormat.getNumberInstance(Locale.Builder().setLanguage("id").setRegion("ID").build())

private fun formatBookingCost(amount: Long): String = "Rp ${wsNumberFormat.format(amount)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkshopListScreen(
    uiState: GarageUiState,
    onRefresh: () -> Unit,
    onOpenBooking: (WorkshopPartner) -> Unit,
    onCloseBooking: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onBookingNotesChange: (String) -> Unit,
    onSubmitBooking: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = GarageThemeDefaults.colors
    val activeVehicle = uiState.selectedVehicle

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
        ) {
            item(key = "workshop_error_banner") {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !uiState.actionErrorMessage.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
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
                                text = uiState.actionErrorMessage.orEmpty(),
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

            item(key = "workshop_header") {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                    Text(
                        text = "Bengkel Mitra MotoLogic",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = activeVehicle?.let {
                            "Booking antrean langsung ke bengkel untuk ${it.fullName} (${it.plateNumber})"
                        } ?: "Pilih bengkel mitra terdekat dan cek kepadatan antrean.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "workshop_fallback_banner") {
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isWorkshopsFallback,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        color = semanticColors.warningContainer,
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.smMd, vertical = Dimens.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Menampilkan data contoh karena bengkel live belum tersedia atau sedang offline.",
                                color = semanticColors.onWarningContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRefresh) {
                                Text("Muat Ulang", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            items(
                items = uiState.workshops,
                key = { it.id },
            ) { workshop ->
                WorkshopPartnerCard(
                    workshop = workshop,
                    onBookingClick = { onOpenBooking(workshop) },
                )
            }
        }
    }

    val targetWorkshop = uiState.bookingWorkshop
    if (targetWorkshop != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseBooking,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            WorkshopBookingSheetContent(
                workshop = targetWorkshop,
                vehicleLabel = activeVehicle?.let { "${it.fullName} • ${it.plateNumber}" } ?: "-",
                uiState = uiState,
                onTogglePackage = onTogglePackage,
                onNotesChange = onBookingNotesChange,
                onSubmit = onSubmitBooking,
                onClose = onCloseBooking,
            )
        }
    }
}

@Composable
private fun WorkshopPartnerCard(
    workshop: WorkshopPartner,
    onBookingClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val (queueBg, queueText) = when (workshop.queueStatus) {
        QueueStatus.SEPI -> semanticColors.successContainer to semanticColors.onSuccessContainer
        QueueStatus.SEDANG -> semanticColors.warningContainer to semanticColors.onWarningContainer
        QueueStatus.RAMAI -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    val locationText = workshop.distanceKm?.let { "${workshop.address} • $it km" } ?: workshop.address

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.elevationSm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(Dimens.iconMd),
                        )
                        Text(
                            text = workshop.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                        modifier = Modifier.padding(top = Dimens.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(Dimens.iconSm),
                        )
                        Text(
                            text = locationText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(Dimens.sm))

                Surface(
                    color = queueBg,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "${workshop.activeQueueCount} Antre • ${workshop.queueStatus.label}",
                        color = queueText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Dimens.smMd, vertical = Dimens.xs),
                    )
                }
            }

            Button(
                onClick = onBookingClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.minTouchTarget),
                shape = RoundedCornerShape(Dimens.radiusMd),
            ) {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Spacer(modifier = Modifier.width(Dimens.sm))
                Text("Booking Servis", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WorkshopBookingSheetContent(
    workshop: WorkshopPartner,
    vehicleLabel: String,
    uiState: GarageUiState,
    onTogglePackage: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val estimate = uiState.bookingEstimate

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
                    text = "Booking Servis",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "${workshop.name} • $vehicleLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onClose, enabled = !uiState.isSubmittingAction) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = "Tutup booking")
            }
        }

        Text(
            text = "Pilih Paket Servis",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )

        Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            uiState.servicePackages.forEach { pkg ->
                PackageOptionRow(
                    pkg = pkg,
                    checked = pkg.id in uiState.selectedPackageIds,
                    enabled = !uiState.isSubmittingAction,
                    onToggle = { onTogglePackage(pkg.id) },
                )
            }
        }

        OutlinedTextField(
            value = uiState.bookingCustomNotes,
            onValueChange = onNotesChange,
            enabled = !uiState.isSubmittingAction,
            label = { Text("Keluhan Tambahan (Opsional)") },
            placeholder = { Text("Contoh: Cek bunyi gredek saat tarikan awal") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusMd),
            colors = CardDefaults.cardColors(containerColor = semanticColors.bannerContainer),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "ESTIMASI TOTAL BIAYA",
                        style = MaterialTheme.typography.labelSmall,
                        color = semanticColors.onBannerMuted,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = formatBookingCost(estimate.totalEstimatedCost),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = semanticColors.onBanner,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${estimate.selectedCount} Paket",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semanticColors.bannerAccent,
                    )
                    if (estimate.totalEstimatedMinutes > 0) {
                        Text(
                            text = "± ${estimate.totalEstimatedMinutes} mnt",
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.onBannerMuted,
                        )
                    }
                }
            }
        }

        if (!uiState.bookingError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = uiState.bookingError,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(Dimens.smMd),
                )
            }
        }

        HorizontalDivider()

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
                Text("Mengirim Booking...", fontWeight = FontWeight.Bold)
            } else {
                Text("Konfirmasi Booking Servis", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PackageOptionRow(
    pkg: ServicePackage,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        shape = RoundedCornerShape(Dimens.radiusMd),
        border = BorderStroke(
            Dimens.borderThin,
            if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .clickable(enabled = enabled, onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.sm, vertical = Dimens.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Checkbox(checked = checked, enabled = enabled, onCheckedChange = { onToggle() })
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pkg.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = pkg.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(Dimens.sm))

            Text(
                text = formatBookingCost(pkg.estimatedCost),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
