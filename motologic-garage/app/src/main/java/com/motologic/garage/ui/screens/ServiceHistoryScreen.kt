package com.motologic.garage.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.motologic.garage.data.model.BaseServiceEntry
import com.motologic.garage.data.model.ManualServiceEntry
import com.motologic.garage.data.model.WorkshopSyncedServiceEntry
import com.motologic.garage.data.model.toServiceEntry
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import com.motologic.garage.ui.viewmodel.GarageUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val histLocale: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val histNumberFormat: NumberFormat = NumberFormat.getNumberInstance(histLocale)
private val histDateFormat: SimpleDateFormat = SimpleDateFormat("dd MMM yyyy", histLocale)

private fun formatRupiah(amount: Long): String = "Rp ${histNumberFormat.format(amount)}"
private fun formatHistKm(km: Int): String = "${histNumberFormat.format(km)} km"
private fun formatHistDate(millis: Long): String = histDateFormat.format(Date(millis))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceHistoryScreen(
    uiState: GarageUiState,
    onRefresh: () -> Unit,
    onSyncWorkshopReceipts: () -> Unit,
    onOpenAddHistory: () -> Unit,
    onCloseAddHistory: () -> Unit,
    onServiceTypeChange: (String) -> Unit,
    onProviderNameChange: (String) -> Unit,
    onIsWorkshopChange: (Boolean) -> Unit,
    onOdometerChange: (String) -> Unit,
    onCostChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmitAddHistory: () -> Unit,
    onRecordClick: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = GarageThemeDefaults.colors
    val activeVehicle = uiState.selectedVehicle
    val serviceEntries = uiState.serviceRecords.map { it.toServiceEntry() }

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
            item(key = "history_status_banners") {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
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

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !uiState.feedbackMessage.isNullOrBlank(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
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
                                    text = uiState.feedbackMessage.orEmpty(),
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
            }

            // Kartu Ringkasan Riwayat Servis Motor Aktif + Sinkronkan Nota Bengkel
            item(key = "history_summary") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusXl),
                    colors = CardDefaults.cardColors(containerColor = semanticColors.bannerContainer),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.md),
                        verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
                    ) {
                        Text(
                            text = activeVehicle?.let { "BUKU SERVIS • ${it.fullName} (${it.plateNumber})" }
                                ?: "BUKU SERVIS DIGITAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.onBannerMuted,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${serviceEntries.size} Riwayat",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = semanticColors.onBanner,
                                )
                                Text(
                                    text = "Total pengeluaran: ${formatRupiah(uiState.totalServiceCost)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semanticColors.bannerAccent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            Button(
                                onClick = onOpenAddHistory,
                                shape = RoundedCornerShape(Dimens.radiusMd),
                                contentPadding = PaddingValues(horizontal = Dimens.smMd, vertical = Dimens.sm),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(Dimens.iconSm),
                                )
                                Spacer(modifier = Modifier.width(Dimens.xs))
                                Text("Tambah", fontWeight = FontWeight.Bold)
                            }
                        }

                        FilledTonalButton(
                            onClick = onSyncWorkshopReceipts,
                            enabled = activeVehicle != null && !uiState.isSyncingReceipts,
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.minTouchTarget),
                        ) {
                            if (uiState.isSyncingReceipts) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Dimens.iconSm),
                                    strokeWidth = Dimens.borderThick,
                                )
                                Spacer(modifier = Modifier.width(Dimens.sm))
                                Text("Menyinkronkan Nota Bengkel...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(Dimens.iconSm),
                                )
                                Spacer(modifier = Modifier.width(Dimens.sm))
                                Text("Sinkronkan Nota Bengkel", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (serviceEntries.isEmpty()) {
                item(key = "empty_history") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.radiusLg),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(Dimens.iconLg),
                            )
                            Text(
                                text = "Belum ada riwayat servis",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Catat servis manual dengan tombol Tambah, reset part dari tab Kendaraan, atau klik Sinkronkan Nota Bengkel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = serviceEntries,
                    key = { it.id },
                ) { entry ->
                    ServiceEntryCard(
                        entry = entry,
                        onOpenDetail = { onRecordClick(entry.id) },
                    )
                }
            }
        }
    }

    if (uiState.isAddHistorySheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseAddHistory,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AddManualHistorySheetContent(
                uiState = uiState,
                onServiceTypeChange = onServiceTypeChange,
                onProviderNameChange = onProviderNameChange,
                onIsWorkshopChange = onIsWorkshopChange,
                onOdometerChange = onOdometerChange,
                onCostChange = onCostChange,
                onNotesChange = onNotesChange,
                onSubmit = onSubmitAddHistory,
                onClose = onCloseAddHistory,
            )
        }
    }
}

@Composable
private fun ServiceEntryCard(
    entry: BaseServiceEntry,
    onOpenDetail: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    var expanded by rememberSaveable(entry.id) { mutableStateOf(false) }

    val (badgeBg, badgeText) = when (entry) {
        is WorkshopSyncedServiceEntry ->
            semanticColors.successContainer to semanticColors.onSuccessContainer
        is ManualServiceEntry -> if (entry.isWorkshopVisit) {
            semanticColors.warningContainer to semanticColors.onWarningContainer
        } else {
            semanticColors.infoContainer to semanticColors.onInfoContainer
        }
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(Dimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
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
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "${entry.sourceBadgeLabel} • ${entry.providerLabel}",
                        color = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Dimens.smMd, vertical = Dimens.xs),
                    )
                }

                Text(
                    text = formatHistDate(entry.serviceDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = entry.formatSummary(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Buka detail riwayat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Dimens.iconMd),
                )
            }

            if (entry.hasAdditionalDetails()) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = Dimens.xs, vertical = Dimens.xxs),
                ) {
                    Text(
                        text = if (expanded) "Sembunyikan ringkasan" else "Lihat ringkasan cepat",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(Dimens.sm),
                            verticalArrangement = Arrangement.spacedBy(Dimens.xs),
                        ) {
                            if (entry is WorkshopSyncedServiceEntry && entry.externalTransactionId.isNotBlank()) {
                                Text(
                                    text = "Referensi Nota: ${entry.receiptCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (entry.notes.isNotBlank()) {
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                    Text(
                        text = formatHistKm(entry.odometerKm),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = formatRupiah(entry.cost),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AddManualHistorySheetContent(
    uiState: GarageUiState,
    onServiceTypeChange: (String) -> Unit,
    onProviderNameChange: (String) -> Unit,
    onIsWorkshopChange: (Boolean) -> Unit,
    onOdometerChange: (String) -> Unit,
    onCostChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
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
                text = "Tambah Catatan Servis",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose, enabled = !uiState.isSubmittingAction) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = "Tutup")
            }
        }

        OutlinedTextField(
            value = uiState.manualServiceType,
            onValueChange = onServiceTypeChange,
            enabled = !uiState.isSubmittingAction,
            label = { Text("Jenis Servis / Tindakan *") },
            placeholder = { Text("Contoh: Ganti Oli & Filter Udara") },
            singleLine = true,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            FilterChip(
                selected = !uiState.manualIsWorkshop,
                enabled = !uiState.isSubmittingAction,
                onClick = { onIsWorkshopChange(false) },
                label = { Text("Servis Mandiri") },
            )
            FilterChip(
                selected = uiState.manualIsWorkshop,
                enabled = !uiState.isSubmittingAction,
                onClick = { onIsWorkshopChange(true) },
                label = { Text("Di Bengkel") },
            )
        }

        if (uiState.manualIsWorkshop) {
            OutlinedTextField(
                value = uiState.manualProviderName,
                onValueChange = onProviderNameChange,
                enabled = !uiState.isSubmittingAction,
                label = { Text("Nama Bengkel") },
                placeholder = { Text("Contoh: MotoLogic Workshop Pusat") },
                singleLine = true,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            OutlinedTextField(
                value = uiState.manualOdometerInput,
                onValueChange = onOdometerChange,
                enabled = !uiState.isSubmittingAction,
                label = { Text("Odometer (KM) *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = uiState.manualCostInput,
                onValueChange = onCostChange,
                enabled = !uiState.isSubmittingAction,
                label = { Text("Biaya (Rp)") },
                placeholder = { Text("75000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = uiState.manualNotesInput,
            onValueChange = onNotesChange,
            enabled = !uiState.isSubmittingAction,
            label = { Text("Catatan (Opsional)") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        if (!uiState.manualHistoryError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(Dimens.radiusMd),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = uiState.manualHistoryError,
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
                Text("Menyimpan...", fontWeight = FontWeight.Bold)
            } else {
                Text("Simpan Catatan", fontWeight = FontWeight.Bold)
            }
        }
    }
}
