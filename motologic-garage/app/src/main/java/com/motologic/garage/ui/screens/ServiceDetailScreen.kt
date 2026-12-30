package com.motologic.garage.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.motologic.garage.data.model.BaseServiceEntry
import com.motologic.garage.data.model.ManualServiceEntry
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.WorkshopSyncedServiceEntry
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val detailLocale: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val detailNumberFormat: NumberFormat = NumberFormat.getNumberInstance(detailLocale)
private val detailDateFormat: SimpleDateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", detailLocale)

@Composable
fun ServiceDetailScreen(
    entry: BaseServiceEntry?,
    vehicle: Vehicle?,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = GarageThemeDefaults.colors
    val context = LocalContext.current

    if (entry == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(Dimens.lg),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dimens.iconXl),
            )
            Spacer(modifier = Modifier.height(Dimens.smMd))
            Text(
                text = "Detail Riwayat Tidak Ditemukan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(Dimens.xs))
            Text(
                text = "Data riwayat servis yang dipilih sudah tidak tersedia pada motor aktif.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(Dimens.md))
            Button(
                onClick = onBackClick,
                shape = RoundedCornerShape(Dimens.radiusMd),
            ) {
                Text("Kembali ke Riwayat", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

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

    val headerSubtitle = when (entry) {
        is WorkshopSyncedServiceEntry -> "${entry.providerLabel} • ${entry.receiptCode}"
        else -> entry.providerLabel
    }

    var copiedTxId by remember(entry.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        // Header Ringkasan (tanpa duplikasi judul)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusXl),
            colors = CardDefaults.cardColors(containerColor = semanticColors.bannerContainer),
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
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = entry.sourceBadgeLabel,
                            color = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = Dimens.smMd, vertical = Dimens.xs),
                        )
                    }
                    if (entry.isVerifiedWorkshopReceipt) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Nota Bengkel Terverifikasi",
                            tint = semanticColors.success,
                            modifier = Modifier.size(Dimens.iconSm),
                        )
                    }
                }

                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = semanticColors.onBanner,
                )

                Text(
                    text = headerSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = semanticColors.bannerAccent,
                    fontWeight = FontWeight.SemiBold,
                )

                Text(
                    text = "Rp ${detailNumberFormat.format(entry.cost)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = semanticColors.onBanner,
                )
            }
        }

        // Callout Menonjol: Catatan Mekanik (saran jadwal servis / temuan pemeriksaan)
        val mechanicNotesText = entry.mechanicNotes?.trim().orEmpty()
        if (mechanicNotesText.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusLg),
                colors = CardDefaults.cardColors(containerColor = semanticColors.infoContainer),
                border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.md),
                    verticalArrangement = Arrangement.spacedBy(Dimens.sm),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Engineering,
                            contentDescription = null,
                            tint = semanticColors.onInfoContainer,
                            modifier = Modifier.size(Dimens.iconMd),
                        )
                        Column {
                            Text(
                                text = "Catatan Mekanik",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = semanticColors.onInfoContainer,
                            )
                            val mechName = entry.mechanicName?.trim().orEmpty()
                            if (mechName.isNotBlank()) {
                                Text(
                                    text = "Oleh $mechName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.onInfoContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                    Text(
                        text = mechanicNotesText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = semanticColors.onInfoContainer,
                    )
                }
            }
        }

        // Detail Metadata Servis
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusLg),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.md),
                verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
            ) {
                Text(
                    text = "Rincian Servis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )

                vehicle?.let {
                    DetailInfoRow(label = "Kendaraan", value = "${it.fullName} (${it.plateNumber})")
                }
                DetailInfoRow(
                    label = "Tanggal",
                    value = detailDateFormat.format(Date(entry.serviceDate)),
                )
                DetailInfoRow(
                    label = "Lokasi / Penyedia",
                    value = entry.providerLabel,
                )
                entry.mechanicName?.trim()?.takeIf { it.isNotBlank() }?.let { mechName ->
                    DetailInfoRow(label = "Mekanik", value = mechName)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Odometer Tercatat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(Dimens.iconSm),
                        )
                        Text(
                            text = "${detailNumberFormat.format(entry.odometerKm)} km",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Keluhan Awal (bila berasal dari Work Order)
                val complaintText = entry.complaint?.trim().orEmpty()
                if (complaintText.isNotBlank()) {
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Build,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(Dimens.iconSm),
                            )
                            Text(
                                text = "Keluhan Awal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = complaintText,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                // Rincian Item Nota / Catatan Pribadi (terpisah dari Catatan Mekanik)
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                    Text(
                        text = if (entry.isVerifiedWorkshopReceipt) "Rincian Item Nota" else "Catatan Servis",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = entry.notes.ifBlank { "Tidak ada rincian tambahan." },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                // Info Transaksi Bengkel (UUID bertumpuk vertikal + monospace 1 baris + tombol Salin)
                if (entry is WorkshopSyncedServiceEntry && entry.externalTransactionId.isNotBlank()) {
                    HorizontalDivider()
                    DetailInfoRow(
                        label = "Kode Nota Bengkel",
                        value = entry.receiptCode,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
                    ) {
                        Text(
                            text = "ID Transaksi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = Dimens.smMd, end = Dimens.xs, top = Dimens.xxs, bottom = Dimens.xxs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = entry.externalTransactionId,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("ID Transaksi", entry.externalTransactionId)
                                        )
                                        copiedTxId = true
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (copiedTxId) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = if (copiedTxId) "ID transaksi disalin" else "Salin ID transaksi",
                                        tint = if (copiedTxId) semanticColors.success else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(Dimens.iconSm),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = Dimens.md),
        )
    }
}
