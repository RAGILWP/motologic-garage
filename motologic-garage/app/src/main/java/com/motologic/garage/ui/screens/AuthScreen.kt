package com.motologic.garage.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import com.motologic.garage.ui.viewmodel.AuthUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    uiState: AuthUiState.Unauthenticated,
    onLoginClick: (email: String, password: String) -> Unit,
    onRegisterClick: (fullName: String, phone: String, email: String, password: String) -> Unit,
    onTabSwitched: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Masuk, 1 = Daftar
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val isRegisterTab = selectedTabIndex == 1

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.lg),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusXl),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = Dimens.elevationMd),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.lg),
                    verticalArrangement = Arrangement.spacedBy(Dimens.md),
                ) {
                    // Header Brand
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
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
                                    .padding(Dimens.smMd)
                                    .size(Dimens.iconLg),
                            )
                        }
                        Spacer(modifier = Modifier.height(Dimens.sm))
                        Text(
                            text = "MotoLogic Garage",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (isRegisterTab) {
                                "Buat akun pemilik motor untuk memantau perawatan"
                            } else {
                                "Masuk ke garasi digital motor Anda"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    // 2 Tab: Masuk & Daftar
                    PrimaryTabRow(
                        selectedTabIndex = selectedTabIndex,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Tab(
                            selected = selectedTabIndex == 0,
                            onClick = {
                                if (!uiState.isSubmitting && selectedTabIndex != 0) {
                                    selectedTabIndex = 0
                                    onTabSwitched()
                                }
                            },
                            text = { Text("Masuk", fontWeight = FontWeight.Bold) },
                        )
                        Tab(
                            selected = selectedTabIndex == 1,
                            onClick = {
                                if (!uiState.isSubmitting && selectedTabIndex != 1) {
                                    selectedTabIndex = 1
                                    onTabSwitched()
                                }
                            },
                            text = { Text("Daftar", fontWeight = FontWeight.Bold) },
                        )
                    }

                    // Field khusus Tab Daftar: Nama Lengkap & No. WhatsApp/HP
                    if (isRegisterTab) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Nama Lengkap") },
                            placeholder = { Text("Contoh: Ragil Pratama") },
                            singleLine = true,
                            enabled = !uiState.isSubmitting,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("No. WhatsApp / HP") },
                            placeholder = { Text("0812xxxxxxxx") },
                            singleLine = true,
                            enabled = !uiState.isSubmitting,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next,
                            ),
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        placeholder = { Text("nama@email.com") },
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        placeholder = {
                            Text(if (isRegisterTab) "Minimal 6 karakter" else "Masukkan password")
                        },
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "Sembunyikan password"
                                    } else {
                                        "Tampilkan password"
                                    },
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!uiState.isSubmitting) {
                                    if (isRegisterTab) {
                                        onRegisterClick(fullName, phone, email, password)
                                    } else {
                                        onLoginClick(email, password)
                                    }
                                }
                            }
                        ),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Banner Info (misal verifikasi email)
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        Surface(
                            color = semanticColors.successContainer,
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.infoMessage,
                                color = semanticColors.onSuccessContainer,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(Dimens.smMd),
                            )
                        }
                    }

                    // Banner Error Ramah Pengguna
                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(Dimens.smMd),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isRegisterTab) {
                                onRegisterClick(fullName, phone, email, password)
                            } else {
                                onLoginClick(email, password)
                            }
                        },
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.minTouchTarget),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconMd),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = Dimens.strokeThin,
                            )
                            Spacer(modifier = Modifier.width(Dimens.sm))
                            Text(
                                text = if (isRegisterTab) "Mendaftarkan Akun..." else "Memverifikasi...",
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Text(
                                text = if (isRegisterTab) "Daftar Akun Baru" else "Masuk",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
