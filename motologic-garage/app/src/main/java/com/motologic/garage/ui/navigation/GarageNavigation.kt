package com.motologic.garage.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.motologic.garage.ui.screens.AuthScreen
import com.motologic.garage.ui.screens.MainScaffold
import com.motologic.garage.ui.screens.VehicleOnboardingScreen
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.viewmodel.AuthUiState
import com.motologic.garage.ui.viewmodel.AuthViewModel
import com.motologic.garage.ui.viewmodel.GarageViewModel

/**
 * Definisi terpusat seluruh route Navigation Compose di MotoLogic Garage.
 */
object GarageRoutes {
    // Root NavHost routes
    const val AUTH_LOADING = "auth_loading"
    const val AUTH = "auth"
    const val GARAGE_LOADING = "garage_loading"
    const val GARAGE_ERROR = "garage_error"
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"

    // MainScaffold inner NavHost routes (3 tab utama + layar detail berargumen)
    const val TAB_VEHICLES = "vehicles"
    const val TAB_HISTORY = "history"
    const val TAB_WORKSHOPS = "workshops"

    const val ARG_RECORD_ID = "recordId"
    const val SERVICE_DETAIL_PATTERN = "service_detail/{$ARG_RECORD_ID}"

    fun serviceDetailRoute(recordId: String): String =
        "service_detail/${Uri.encode(recordId)}"
}

@Composable
fun GarageRootNavHost(
    authViewModel: AuthViewModel,
    garageViewModel: GarageViewModel,
) {
    val navController = rememberNavController()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val passwordUpdateState by authViewModel.passwordUpdateState.collectAsStateWithLifecycle()
    val garageState by garageViewModel.uiState.collectAsStateWithLifecycle()

    val authenticatedUser = (authState as? AuthUiState.Authenticated)?.user
    LaunchedEffect(authenticatedUser?.id) {
        if (authenticatedUser == null) {
            garageViewModel.resetForLogout()
        } else {
            garageViewModel.loadForUser(authenticatedUser)
        }
    }

    val targetRoute = when (val state = authState) {
        is AuthUiState.Loading -> GarageRoutes.AUTH_LOADING
        is AuthUiState.Unauthenticated -> GarageRoutes.AUTH
        is AuthUiState.Authenticated -> {
            val isReadyForUser = garageState.hasLoadedInitialVehicles &&
                garageState.loadedUserId == state.user.id
            when {
                !isReadyForUser && !garageState.initialLoadError.isNullOrBlank() && !garageState.isLoadingInitial ->
                    GarageRoutes.GARAGE_ERROR
                !isReadyForUser -> GarageRoutes.GARAGE_LOADING
                garageState.vehicles.isEmpty() -> GarageRoutes.ONBOARDING
                else -> GarageRoutes.MAIN
            }
        }
    }

    LaunchedEffect(targetRoute) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = GarageRoutes.AUTH_LOADING,
    ) {
        composable(GarageRoutes.AUTH_LOADING) {
            CenteredLoadingScreen(message = "Memeriksa sesi MotoLogic Garage...")
        }

        composable(GarageRoutes.AUTH) {
            val unauthState = (authState as? AuthUiState.Unauthenticated)
                ?: AuthUiState.Unauthenticated()
            AuthScreen(
                uiState = unauthState,
                onLoginClick = authViewModel::login,
                onRegisterClick = authViewModel::register,
                onTabSwitched = authViewModel::clearMessages,
            )
        }

        composable(GarageRoutes.GARAGE_LOADING) {
            CenteredLoadingScreen(message = "Memeriksa daftar kendaraan Anda...")
        }

        composable(GarageRoutes.GARAGE_ERROR) {
            val authed = authState as? AuthUiState.Authenticated
            GarageInitialErrorScreen(
                errorMessage = garageState.initialLoadError.orEmpty(),
                isLoggingOut = authed?.isLoggingOut ?: false,
                onRetryClick = {
                    authed?.let {
                        garageViewModel.loadForUser(user = it.user, forceReload = true)
                    }
                },
                onLogoutClick = {
                    garageViewModel.resetForLogout()
                    authViewModel.logout()
                },
            )
        }

        composable(GarageRoutes.ONBOARDING) {
            val authed = authState as? AuthUiState.Authenticated
            VehicleOnboardingScreen(
                userDisplayName = authed?.user?.displayName ?: "Pemilik Motor",
                isSubmitting = garageState.isSubmittingAction,
                isLoggingOut = authed?.isLoggingOut ?: false,
                errorMessage = garageState.onboardingError,
                onClearError = garageViewModel::clearOnboardingError,
                onSubmitVehicle = garageViewModel::submitOnboardingVehicle,
                onLogoutClick = {
                    garageViewModel.resetForLogout()
                    authViewModel.logout()
                },
            )
        }

        composable(GarageRoutes.MAIN) {
            val authed = authState as? AuthUiState.Authenticated
            MainScaffold(
                viewModel = garageViewModel,
                userDisplayName = authed?.user?.displayName ?: "Pemilik Motor",
                userEmail = authed?.user?.email.orEmpty(),
                userPhone = authed?.user?.phone,
                passwordUpdateState = passwordUpdateState,
                isLoggingOut = authed?.isLoggingOut ?: false,
                onUpdatePassword = authViewModel::updatePassword,
                onClearPasswordStatus = authViewModel::clearPasswordUpdateStatus,
                onLogoutClick = {
                    garageViewModel.resetForLogout()
                    authViewModel.logout()
                },
            )
        }
    }
}

@Composable
private fun CenteredLoadingScreen(message: String) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(Dimens.smMd))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GarageInitialErrorScreen(
    errorMessage: String,
    isLoggingOut: Boolean,
    onRetryClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(Dimens.lg),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(Dimens.iconXl),
                )
                Text(
                    text = "Gagal Memuat Data Garasi",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(Dimens.xs))
                Button(
                    onClick = onRetryClick,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Coba Lagi", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onLogoutClick,
                    enabled = !isLoggingOut,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Keluar Akun")
                }
            }
        }
    }
}
