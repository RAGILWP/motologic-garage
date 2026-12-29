package com.motologic.garage.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.motologic.garage.data.model.toServiceEntry
import com.motologic.garage.ui.navigation.GarageRoutes
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.viewmodel.GarageViewModel
import com.motologic.garage.worker.ServiceReminderScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val syncDateFormatter = SimpleDateFormat(
    "dd MMM yyyy, HH:mm",
    Locale.Builder().setLanguage("id").setRegion("ID").build(),
)

private enum class MainTab(
    val route: String,
    val label: String,
    val title: String,
    val icon: ImageVector,
) {
    VEHICLES(GarageRoutes.TAB_VEHICLES, "Kendaraan", "MotoLogic Garage", Icons.Filled.TwoWheeler),
    HISTORY(GarageRoutes.TAB_HISTORY, "Riwayat", "Buku Servis", Icons.AutoMirrored.Filled.MenuBook),
    WORKSHOPS(GarageRoutes.TAB_WORKSHOPS, "Bengkel", "Bengkel Mitra", Icons.Filled.Storefront),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    viewModel: GarageViewModel,
    userDisplayName: String = "Pemilik Motor",
    userEmail: String = "",
    isLoggingOut: Boolean = false,
    onLogoutClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: GarageRoutes.TAB_VEHICLES
    val activeTab = MainTab.entries.firstOrNull { it.route == currentRoute }
    val isDetailRoute = currentRoute.startsWith("service_detail/")

    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var reminderDialogStatus by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingNotificationAction by rememberSaveable { mutableStateOf<String?>(null) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.reminderEnabled) {
        ServiceReminderScheduler.syncPeriodicReminder(
            context = context,
            enabled = uiState.reminderEnabled,
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingNotificationAction
        pendingNotificationAction = null
        if (granted) {
            when (action) {
                "ENABLE" -> {
                    viewModel.updateReminderEnabled(true)
                    ServiceReminderScheduler.syncPeriodicReminder(context, enabled = true)
                    reminderDialogStatus = "Pengingat berkala (setiap 12 jam) aktif."
                }
                "TEST" -> {
                    ServiceReminderScheduler.triggerImmediateTest(context)
                    reminderDialogStatus = "Notifikasi uji coba dikirim melalui WorkManager."
                }
            }
        } else {
            reminderDialogStatus = "Izin notifikasi ditolak. Aktifkan izin notifikasi di Pengaturan perangkat agar pengingat dapat tampil."
        }
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun handleReminderToggle(targetEnabled: Boolean) {
        if (!targetEnabled) {
            viewModel.updateReminderEnabled(false)
            ServiceReminderScheduler.syncPeriodicReminder(context, enabled = false)
            reminderDialogStatus = "Pengingat berkala dinonaktifkan."
            return
        }
        if (hasNotificationPermission()) {
            viewModel.updateReminderEnabled(true)
            ServiceReminderScheduler.syncPeriodicReminder(context, enabled = true)
            reminderDialogStatus = "Pengingat berkala (setiap 12 jam) aktif."
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotificationAction = "ENABLE"
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun handleTestNotificationNow() {
        if (hasNotificationPermission()) {
            ServiceReminderScheduler.triggerImmediateTest(context)
            reminderDialogStatus = "Notifikasi uji coba dikirim melalui WorkManager."
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotificationAction = "TEST"
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (isDetailRoute) "Detail Riwayat Servis" else activeTab?.title ?: "MotoLogic Garage",
                                fontWeight = FontWeight.Black,
                            )
                            if (userEmail.isNotBlank() && !isDetailRoute) {
                                Text(
                                    text = "$userDisplayName • $userEmail",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        if (isDetailRoute) {
                            IconButton(onClick = { tabNavController.popBackStack() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Kembali",
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isDetailRoute) {
                            IconButton(onClick = viewModel::openReminderSettingsDialog) {
                                Icon(
                                    imageVector = if (uiState.reminderEnabled) {
                                        Icons.Filled.NotificationsActive
                                    } else {
                                        Icons.Filled.NotificationsOff
                                    },
                                    contentDescription = "Pengaturan pengingat servis",
                                    tint = if (uiState.reminderEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            IconButton(
                                onClick = { showLogoutDialog = true },
                                enabled = !isLoggingOut,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Keluar akun",
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
                if (uiState.isRefreshing || uiState.isSyncingReceipts || uiState.isSubmittingAction) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        bottomBar = {
            if (!isDetailRoute) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                tabNavController.navigate(tab.route) {
                                    popUpTo(tabNavController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = GarageRoutes.TAB_VEHICLES,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(GarageRoutes.TAB_VEHICLES) {
                VehicleDashboardScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refreshAllData,
                    onSelectVehicle = viewModel::selectVehicle,
                    onOpenAddVehicle = viewModel::openAddVehicleSheet,
                    onCloseAddVehicle = viewModel::closeAddVehicleSheet,
                    onAddBrandChange = viewModel::updateAddBrand,
                    onAddModelChange = viewModel::updateAddModel,
                    onAddPlateChange = viewModel::updateAddPlate,
                    onAddBodyTypeChange = viewModel::updateAddBodyType,
                    onAddOdometerChange = viewModel::updateAddOdometer,
                    onSubmitAddVehicle = viewModel::submitAddVehicle,
                    onOpenUpdateKm = viewModel::openUpdateKmDialog,
                    onCloseUpdateKm = viewModel::closeUpdateKmDialog,
                    onUpdateKmInputChange = viewModel::updateKmInput,
                    onSubmitUpdateKm = viewModel::submitUpdateKm,
                    onOpenComponentDetail = viewModel::openComponentDetailSheet,
                    onCloseComponentDetail = viewModel::closeComponentDetailSheet,
                    onResetCostChange = viewModel::updateResetCostInput,
                    onResetProviderChange = viewModel::updateResetProviderInput,
                    onResetNotesChange = viewModel::updateResetNotesInput,
                    onConfirmResetService = viewModel::confirmResetComponentService,
                    onCancelActiveBooking = viewModel::cancelActiveBooking,
                    onPhotoSavedFeedback = viewModel::showFeedbackMessage,
                    onPhotoErrorFeedback = viewModel::showActionError,
                    onDismissFeedback = viewModel::clearFeedback,
                    onDismissError = viewModel::clearActionError,
                )
            }

            composable(GarageRoutes.TAB_HISTORY) {
                ServiceHistoryScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refreshAllData,
                    onSyncWorkshopReceipts = viewModel::syncWorkshopReceipts,
                    onOpenAddHistory = viewModel::openAddHistorySheet,
                    onCloseAddHistory = viewModel::closeAddHistorySheet,
                    onServiceTypeChange = viewModel::updateManualServiceType,
                    onProviderNameChange = viewModel::updateManualProviderName,
                    onIsWorkshopChange = viewModel::updateManualIsWorkshop,
                    onOdometerChange = viewModel::updateManualOdometer,
                    onCostChange = viewModel::updateManualCost,
                    onNotesChange = viewModel::updateManualNotes,
                    onSubmitAddHistory = viewModel::submitManualServiceRecord,
                    onRecordClick = { recordId ->
                        tabNavController.navigate(GarageRoutes.serviceDetailRoute(recordId))
                    },
                    onDismissFeedback = viewModel::clearFeedback,
                    onDismissError = viewModel::clearActionError,
                )
            }

            composable(GarageRoutes.TAB_WORKSHOPS) {
                WorkshopListScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refreshAllData,
                    onOpenBooking = viewModel::openBookingSheet,
                    onCloseBooking = viewModel::closeBookingSheet,
                    onTogglePackage = viewModel::toggleServicePackage,
                    onBookingNotesChange = viewModel::updateBookingCustomNotes,
                    onSubmitBooking = {
                        viewModel.submitBooking(
                            onBookedSuccess = {
                                tabNavController.navigate(GarageRoutes.TAB_VEHICLES) {
                                    popUpTo(tabNavController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    },
                    onDismissError = viewModel::clearActionError,
                )
            }

            composable(
                route = GarageRoutes.SERVICE_DETAIL_PATTERN,
                arguments = listOf(
                    navArgument(GarageRoutes.ARG_RECORD_ID) { type = NavType.StringType },
                ),
            ) { entry ->
                val recordId = entry.arguments?.getString(GarageRoutes.ARG_RECORD_ID)
                val serviceEntry = uiState.serviceRecords
                    .firstOrNull { it.id == recordId }
                    ?.toServiceEntry()

                ServiceDetailScreen(
                    entry = serviceEntry,
                    vehicle = uiState.selectedVehicle,
                    onBackClick = { tabNavController.popBackStack() },
                )
            }
        }
    }

    if (uiState.isReminderSettingsDialogOpen) {
        val lastSyncText = if (uiState.lastSyncedAtMillis > 0L) {
            syncDateFormatter.format(Date(uiState.lastSyncedAtMillis))
        } else {
            "Belum pernah disinkronkan"
        }
        AlertDialog(
            onDismissRequest = {
                reminderDialogStatus = null
                viewModel.closeReminderSettingsDialog()
            },
            title = { Text("Pengingat Servis", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.smMd)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aktifkan Pengingat",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "WorkManager memeriksa kondisi komponen setiap 12 jam.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.reminderEnabled,
                            onCheckedChange = ::handleReminderToggle,
                        )
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                        Text(
                            text = "Ambang Batas Kesehatan (${uiState.reminderThresholdPercent}%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                        ) {
                            listOf(15, 20, 30, 40).forEach { threshold ->
                                FilterChip(
                                    selected = uiState.reminderThresholdPercent == threshold,
                                    enabled = uiState.reminderEnabled,
                                    onClick = { viewModel.updateReminderThresholdPercent(threshold) },
                                    label = { Text("$threshold%") },
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = ::handleTestNotificationNow,
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.iconSm),
                        )
                        Spacer(modifier = Modifier.width(Dimens.xs))
                        Text("Uji Notifikasi Sekarang", fontWeight = FontWeight.Bold)
                    }

                    val statusMsg = reminderDialogStatus
                    if (!statusMsg.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(Dimens.sm),
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Sinkronisasi terakhir: $lastSyncText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        reminderDialogStatus = null
                        viewModel.closeReminderSettingsDialog()
                    },
                ) {
                    Text("Tutup", fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Keluar dari MotoLogic Garage?", fontWeight = FontWeight.Bold) },
            text = { Text("Anda akan keluar dari akun $userEmail dan kembali ke halaman masuk.") },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogoutClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Keluar", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
