package com.motologic.garage.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.domain.ComponentHealthCalculator
import com.motologic.garage.domain.PlateNumberFormatter
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults

/**
 * Layar Onboarding Daftar Motor Pertama.
 * Muncul otomatis setelah user login/daftar apabila daftar kendaraan di Supabase masih kosong.
 */
@Composable
fun VehicleOnboardingScreen(
    userDisplayName: String,
    isSubmitting: Boolean,
    isLoggingOut: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSubmitVehicle: (
        brand: String,
        model: String,
        plateNumber: String,
        bodyType: VehicleBodyType,
        odometerInput: String,
    ) -> Unit,
    onLogoutClick: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    var selectedBodyType by rememberSaveable { mutableStateOf(VehicleBodyType.MATIC_COMPACT) }
    var brand by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var plateNumber by rememberSaveable { mutableStateOf("") }
    var odometerInput by rememberSaveable { mutableStateOf("") }

    val previewComponents = ComponentHealthCalculator.defaultComponentsFor(selectedBodyType)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.lg),
            verticalArrangement = Arrangement.spacedBy(Dimens.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TwoWheeler,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(Dimens.sm)
                                .size(Dimens.iconMd),
                        )
                    }
                    Text(
                        text = "MotoLogic Garage",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                IconButton(
                    onClick = onLogoutClick,
                    enabled = !isLoggingOut && !isSubmitting,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Keluar akun",
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                Text(
                    text = "Halo, $userDisplayName!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "Daftarkan motor pertama Anda untuk menyimpan profil & pemantauan komponen secara otomatis di cloud.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusXl),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = Dimens.elevationSm),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.md),
                    verticalArrangement = Arrangement.spacedBy(Dimens.md),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        Text(
                            text = "1. Pilih Tipe Bodi Motor *",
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
                                    selected = selectedBodyType == type,
                                    enabled = !isSubmitting,
                                    onClick = {
                                        selectedBodyType = type
                                        onClearError()
                                    },
                                    label = { Text(type.displayLabel, fontWeight = FontWeight.SemiBold) },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        Text(
                            text = "2. Merk & Model *",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
                        ) {
                            OutlinedTextField(
                                value = brand,
                                onValueChange = {
                                    brand = it.take(30)
                                    onClearError()
                                },
                                enabled = !isSubmitting,
                                label = { Text("Merk") },
                                placeholder = { Text("Honda") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                shape = RoundedCornerShape(Dimens.radiusMd),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = model,
                                onValueChange = {
                                    model = it.take(40)
                                    onClearError()
                                },
                                enabled = !isSubmitting,
                                label = { Text("Model") },
                                placeholder = { Text("Vario 160") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                shape = RoundedCornerShape(Dimens.radiusMd),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        Text(
                            text = "3. Plat Nomor *",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = plateNumber,
                            onValueChange = { raw ->
                                plateNumber = PlateNumberFormatter.format(raw)
                                onClearError()
                            },
                            enabled = !isSubmitting,
                            label = { Text("Nomor Polisi") },
                            placeholder = { Text("Contoh: AB 1234 CD") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next,
                            ),
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        Text(
                            text = "4. Odometer Saat Ini (KM) *",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = odometerInput,
                            onValueChange = { raw ->
                                odometerInput = raw.filter { it.isDigit() }.take(7)
                                onClearError()
                            },
                            enabled = !isSubmitting,
                            label = { Text("Kilometer Saat Ini") },
                            placeholder = { Text("Contoh: 12500") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Surface(
                        color = semanticColors.infoContainer,
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(Dimens.smMd),
                            verticalArrangement = Arrangement.spacedBy(Dimens.xs),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = semanticColors.onInfoContainer,
                                    modifier = Modifier.size(Dimens.iconSm),
                                )
                                Text(
                                    text = "6 Komponen Default (${selectedBodyType.displayLabel})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.onInfoContainer,
                                )
                            }
                            Text(
                                text = previewComponents.joinToString(" • ") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = semanticColors.onInfoContainer,
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(Dimens.smMd),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Dimens.xs))

                    Button(
                        onClick = {
                            onSubmitVehicle(
                                brand,
                                model,
                                plateNumber,
                                selectedBodyType,
                                odometerInput,
                            )
                        },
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
                            Text("Menyimpan ke Garasi...", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Simpan & Masuk ke Garasi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
