package com.motologic.garage.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.domain.BookingRecommendationEngine
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import com.motologic.garage.ui.viewmodel.PasswordUpdateUiState

@Composable
fun ProfileSheetContent(
    userDisplayName: String,
    userEmail: String,
    userPhone: String?,
    vehicles: List<Vehicle>,
    selectedVehicleId: String?,
    passwordUpdateState: PasswordUpdateUiState,
    isSubmittingVehicleAction: Boolean,
    isLoggingOut: Boolean,
    onUpdatePassword: (newPassword: String, confirmPassword: String) -> Unit,
    onClearPasswordStatus: () -> Unit,
    onDeleteVehicle: (vehicleId: String) -> Unit,
    onRequestLogout: () -> Unit,
    onClose: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showNewPassword by rememberSaveable { mutableStateOf(false) }
    var showConfirmPassword by rememberSaveable { mutableStateOf(false) }
    var vehiclePendingDelete by remember { mutableStateOf<Vehicle?>(null) }

    // Kosongkan input kata sandi saat perubahan berhasil disimpan
    LaunchedEffect(passwordUpdateState.successMessage) {
        if (!passwordUpdateState.successMessage.isNullOrBlank()) {
            newPassword = ""
            confirmPassword = ""
        }
    }

    val initials = remember(userDisplayName, userEmail) {
        val source = userDisplayName.trim().ifBlank { userEmail.substringBefore("@") }
        source.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.take(1).uppercase() }
            .ifBlank { "MG" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.sheetHorizontal)
            .padding(bottom = Dimens.sheetBottom),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        // Header Sheet
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Profil Pribadi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = "Tutup profil")
            }
        }

        // 1. Kartu Info Akun Pengguna
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusLg),
            colors = CardDefaults.cardColors(containerColor = semanticColors.bannerContainer),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.smMd),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
                ) {
                    Text(
                        text = userDisplayName.ifBlank { "Pemilik Motor" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = semanticColors.onBanner,
                    )
                    if (userEmail.isNotBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = semanticColors.onBannerMuted,
                        )
                    }
                    if (!userPhone.isNullOrBlank()) {
                        Text(
                            text = userPhone,
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.bannerAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // 2. Bagian Ubah Kata Sandi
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                    Text(
                        text = "Ubah Kata Sandi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        if (passwordUpdateState.errorMessage != null || passwordUpdateState.successMessage != null) {
                            onClearPasswordStatus()
                        }
                    },
                    enabled = !passwordUpdateState.isUpdating,
                    label = { Text("Kata Sandi Baru") },
                    placeholder = { Text("Minimal 6 karakter") },
                    singleLine = true,
                    visualTransformation = if (showNewPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showNewPassword = !showNewPassword }) {
                            Icon(
                                imageVector = if (showNewPassword) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = if (showNewPassword) {
                                    "Sembunyikan kata sandi baru"
                                } else {
                                    "Tampilkan kata sandi baru"
                                },
                            )
                        }
                    },
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        if (passwordUpdateState.errorMessage != null || passwordUpdateState.successMessage != null) {
                            onClearPasswordStatus()
                        }
                    },
                    enabled = !passwordUpdateState.isUpdating,
                    label = { Text("Konfirmasi Kata Sandi Baru") },
                    placeholder = { Text("Ulangi kata sandi baru") },
                    singleLine = true,
                    visualTransformation = if (showConfirmPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                            Icon(
                                imageVector = if (showConfirmPassword) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = if (showConfirmPassword) {
                                    "Sembunyikan konfirmasi kata sandi"
                                } else {
                                    "Tampilkan konfirmasi kata sandi"
                                },
                            )
                        }
                    },
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!passwordUpdateState.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = passwordUpdateState.errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(Dimens.sm),
                        )
                    }
                }

                if (!passwordUpdateState.successMessage.isNullOrBlank()) {
                    Surface(
                        color = semanticColors.successContainer,
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = passwordUpdateState.successMessage,
                            color = semanticColors.onSuccessContainer,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(Dimens.sm),
                        )
                    }
                }

                Button(
                    onClick = { onUpdatePassword(newPassword, confirmPassword) },
                    enabled = !passwordUpdateState.isUpdating,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.minTouchTarget),
                ) {
                    if (passwordUpdateState.isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.iconSm),
                            strokeWidth = Dimens.borderThick,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(Dimens.sm))
                        Text("Memperbarui Kata Sandi...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Simpan Kata Sandi Baru", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Bagian Kelola & Hapus Motor Terdaftar
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                Icon(
                    imageVector = Icons.Filled.TwoWheeler,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Text(
                    text = "Motor Terdaftar (${vehicles.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (vehicles.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Belum ada motor terdaftar di garasi Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Dimens.md),
                    )
                }
            } else {
                vehicles.forEach { vehicle ->
                    val isSelected = vehicle.id == selectedVehicleId
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            Dimens.borderThin,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.smMd, vertical = Dimens.sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                                ) {
                                    Text(
                                        text = vehicle.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (isSelected) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(50),
                                        ) {
                                            Text(
                                                text = "Aktif",
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(
                                                    horizontal = Dimens.sm,
                                                    vertical = Dimens.xxs,
                                                ),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${vehicle.plateNumber} • ${vehicle.bodyType.displayLabel} • ${
                                        BookingRecommendationEngine.formatKmValue(vehicle.odometerKm)
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            IconButton(
                                onClick = { vehiclePendingDelete = vehicle },
                                enabled = !isSubmittingVehicleAction,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Hapus ${vehicle.fullName}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // 4. Tombol Keluar Akun
        OutlinedButton(
            onClick = onRequestLogout,
            enabled = !isLoggingOut,
            shape = RoundedCornerShape(Dimens.radiusMd),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
            ),
            border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.minTouchTarget),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSm),
            )
            Spacer(modifier = Modifier.width(Dimens.xs))
            Text(
                text = if (isLoggingOut) "Sedang Keluar..." else "Keluar dari Akun",
                fontWeight = FontWeight.Bold,
            )
        }
    }

    val pendingVehicle = vehiclePendingDelete
    if (pendingVehicle != null) {
        AlertDialog(
            onDismissRequest = { vehiclePendingDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    text = "Hapus Motor?",
                    fontWeight = FontWeight.Black,
                )
            },
            text = {
                Text(
                    text = "Hapus ${pendingVehicle.fullName} (${pendingVehicle.plateNumber})? " +
                        "Data komponen dan riwayat pemantauan motor ini akan ikut dihapus.",
                )
            },
            dismissButton = {
                TextButton(onClick = { vehiclePendingDelete = null }) {
                    Text("Batal")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = pendingVehicle.id
                        vehiclePendingDelete = null
                        onDeleteVehicle(targetId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Hapus", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
