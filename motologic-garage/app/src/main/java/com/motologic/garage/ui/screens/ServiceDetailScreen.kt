package com.motologic.garage.ui.screens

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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

    if (entry == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(Dimens.lg),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.ReceiptLong,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        // Header Ringkasan Polimorfik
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
                    text = entry.formatSummary(),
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

                if (entry is WorkshopSyncedServiceEntry && entry.externalTransactionId.isNotBlank()) {
                    HorizontalDivider()
                    DetailInfoRow(
                        label = "Kode Nota Bengkel",
                        value = entry.receiptCode,
                    )
                    DetailInfoRow(
                        label = "ID Transaksi",
                        value = entry.externalTransactionId,
                    )
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                    Text(
                        text = "Catatan & Rincian Item",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = entry.notes.ifBlank { "Tidak ada catatan tambahan." },
                        style = MaterialTheme.typography.bodyMedium,
                    )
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
