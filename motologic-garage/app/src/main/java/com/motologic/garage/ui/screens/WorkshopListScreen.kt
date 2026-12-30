package com.motologic.garage.ui.screens

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.motologic.garage.data.model.BOOKING_TIME_SLOTS
import com.motologic.garage.data.model.BookingServiceRecommendation
import com.motologic.garage.data.model.CatalogCartItem
import com.motologic.garage.data.model.CatalogStockStatus
import com.motologic.garage.data.model.QueueStatus
import com.motologic.garage.data.model.RecommendationBadgeType
import com.motologic.garage.data.model.ServicePackage
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.WorkshopCatalogItem
import com.motologic.garage.data.model.WorkshopPartner
import com.motologic.garage.domain.BookingRecommendationEngine
import com.motologic.garage.domain.SparePartRecommendationEngine
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import com.motologic.garage.ui.viewmodel.GarageUiState
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private val wsNumberFormat: NumberFormat =
    NumberFormat.getNumberInstance(Locale.Builder().setLanguage("id").setRegion("ID").build())

private fun formatBookingCost(amount: Long): String = "Rp ${wsNumberFormat.format(amount)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkshopListScreen(
    uiState: GarageUiState,
    onRefresh: () -> Unit,
    onOpenCatalog: (WorkshopPartner) -> Unit = {},
    onCloseCatalog: () -> Unit = {},
    onToggleCatalogOnlyCompatible: (Boolean) -> Unit = {},
    onSelectCatalogCategory: (String?) -> Unit = {},
    onCatalogSearchChange: (String) -> Unit = {},
    onResetCatalogFilters: () -> Unit = {},
    onAddToCatalogCart: (String, WorkshopCatalogItem) -> Unit = { _, _ -> },
    onIncrementCartItem: (String) -> Unit = {},
    onDecrementCartItem: (String) -> Unit = {},
    onRemoveCartItem: (String) -> Unit = {},
    onClearCatalogCart: () -> Unit = {},
    onProceedCartToBooking: (WorkshopPartner) -> Unit = {},
    onClearPreferredCategory: () -> Unit = {},
    onOpenBooking: (WorkshopPartner) -> Unit,
    onCloseBooking: () -> Unit,
    onToggleRecommendation: (String) -> Unit,
    onTogglePackage: (String) -> Unit,
    onBookingScheduledDateChange: (String) -> Unit = {},
    onBookingScheduledTimeChange: (String) -> Unit = {},
    onToggleBookingManualTimeMode: (Boolean) -> Unit = {},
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

            item(key = "preferred_category_banner") {
                val prefCat = uiState.preferredCatalogCategory
                androidx.compose.animation.AnimatedVisibility(
                    visible = !prefCat.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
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
                                text = "Mencari kategori \"$prefCat\" — ketuk Lihat Katalog di bengkel pilihan.",
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = Dimens.xs),
                            )
                            IconButton(onClick = onClearPreferredCategory) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Hapus filter kategori",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(Dimens.iconSm),
                                )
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
                    cartCount = uiState.cartCountForWorkshop(workshop.id),
                    onViewCatalogClick = { onOpenCatalog(workshop) },
                    onBookingClick = { onOpenBooking(workshop) },
                )
            }
        }
    }

    val catalogWorkshop = uiState.catalogWorkshop
    if (catalogWorkshop != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseCatalog,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            WorkshopCatalogSheetContent(
                workshop = catalogWorkshop,
                activeVehicle = activeVehicle,
                uiState = uiState,
                onToggleOnlyCompatible = onToggleCatalogOnlyCompatible,
                onSelectCategory = onSelectCatalogCategory,
                onSearchChange = onCatalogSearchChange,
                onResetFilters = onResetCatalogFilters,
                onAddToCart = { item -> onAddToCatalogCart(catalogWorkshop.id, item) },
                onIncrementCartItem = onIncrementCartItem,
                onDecrementCartItem = onDecrementCartItem,
                onRemoveCartItem = onRemoveCartItem,
                onClearCart = onClearCatalogCart,
                onProceedToBooking = { onProceedCartToBooking(catalogWorkshop) },
                onClose = onCloseCatalog,
            )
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
                activeVehicle = activeVehicle,
                uiState = uiState,
                onRemoveCartItem = onRemoveCartItem,
                onToggleRecommendation = onToggleRecommendation,
                onTogglePackage = onTogglePackage,
                onScheduledDateChange = onBookingScheduledDateChange,
                onScheduledTimeChange = onBookingScheduledTimeChange,
                onToggleManualTimeMode = onToggleBookingManualTimeMode,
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
    cartCount: Int,
    onViewCatalogClick: () -> Unit,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
            ) {
                FilledTonalButton(
                    onClick = onViewCatalogClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.minTouchTarget),
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    contentPadding = PaddingValues(horizontal = Dimens.sm, vertical = Dimens.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                    Spacer(modifier = Modifier.width(Dimens.xs))
                    Text(
                        text = if (cartCount > 0) "Katalog ($cartCount)" else "Lihat Katalog",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onBookingClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.minTouchTarget),
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    contentPadding = PaddingValues(horizontal = Dimens.sm, vertical = Dimens.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                    Spacer(modifier = Modifier.width(Dimens.xs))
                    Text(
                        text = "Booking Servis",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkshopCatalogSheetContent(
    workshop: WorkshopPartner,
    activeVehicle: Vehicle?,
    uiState: GarageUiState,
    onToggleOnlyCompatible: (Boolean) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onResetFilters: () -> Unit,
    onAddToCart: (WorkshopCatalogItem) -> Unit,
    onIncrementCartItem: (String) -> Unit,
    onDecrementCartItem: (String) -> Unit,
    onRemoveCartItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onProceedToBooking: () -> Unit,
    onClose: () -> Unit,
) {
    val bodyTypeLabel = uiState.activeVehicleBodyTypeLabel
    val vehicleCompatibleLabel = activeVehicle?.let {
        "Cocok untuk ${it.fullName} ($bodyTypeLabel)"
    } ?: "Cocok untuk Motor Aktif"
    val categories = uiState.catalogCategories
    val filteredItems = uiState.filteredCatalogItems
    val workshopCartItems = if (uiState.cartWorkshopId == workshop.id) uiState.cartItems else emptyList()
    var isCartExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
            .padding(horizontal = Dimens.sheetHorizontal)
            .padding(bottom = Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Katalog ${workshop.name}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Stok & harga jual resmi bengkel • ${filteredItems.size} item tampil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = "Tutup katalog")
            }
        }

        // Toggle Kecocokan Motor Aktif vs Semua Barang
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            FilterChip(
                selected = uiState.catalogOnlyCompatible,
                onClick = { onToggleOnlyCompatible(true) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.TwoWheeler,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.iconSm),
                    )
                },
                label = { Text(vehicleCompatibleLabel, fontWeight = FontWeight.SemiBold) },
            )
            FilterChip(
                selected = !uiState.catalogOnlyCompatible,
                onClick = { onToggleOnlyCompatible(false) },
                label = { Text("Semua Barang", fontWeight = FontWeight.SemiBold) },
            )
        }

        // Pencarian barang & jasa
        OutlinedTextField(
            value = uiState.catalogSearchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari oli, busi, kampas rem, rantai, jasa...") },
            leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = "Cari katalog") },
            trailingIcon = {
                if (uiState.catalogSearchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = "Bersihkan pencarian")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(Dimens.radiusMd),
            modifier = Modifier.fillMaxWidth(),
        )

        // Baris Chip Kategori
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            FilterChip(
                selected = uiState.catalogSelectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("Semua", fontWeight = FontWeight.SemiBold) },
            )
            categories.forEach { category ->
                FilterChip(
                    selected = uiState.catalogSelectedCategory.equals(category, ignoreCase = true),
                    onClick = { onSelectCategory(category) },
                    label = { Text(category, fontWeight = FontWeight.SemiBold) },
                )
            }
        }

        // Konten Daftar Katalog
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                uiState.isLoadingCatalog -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(Dimens.smMd))
                        Text(
                            text = "Memuat katalog barang & jasa bengkel...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                !uiState.catalogError.isNullOrBlank() -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = uiState.catalogError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(Dimens.md),
                        )
                    }
                }

                filteredItems.isEmpty() -> {
                    val hasAnyCatalog = uiState.catalogItems.isNotEmpty()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.radiusLg),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(Dimens.iconLg),
                            )
                            Text(
                                text = if (hasAnyCatalog) {
                                    "Tidak ada barang yang cocok dengan filter"
                                } else {
                                    "Katalog bengkel belum tersedia"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (hasAnyCatalog) {
                                    "Coba ubah kategori, kata kunci, atau tampilkan semua barang bengkel."
                                } else {
                                    "Bengkel ini belum mempublikasikan daftar barang & jasa."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasAnyCatalog) {
                                OutlinedButton(
                                    onClick = onResetFilters,
                                    shape = RoundedCornerShape(Dimens.radiusMd),
                                ) {
                                    Text("Tampilkan Semua Barang", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = Dimens.md),
                        verticalArrangement = Arrangement.spacedBy(Dimens.sm),
                    ) {
                        items(
                            items = filteredItems,
                            key = { it.id },
                        ) { item ->
                            CatalogItemRow(
                                item = item,
                                quantityInCart = if (uiState.cartWorkshopId == workshop.id) {
                                    uiState.cartQuantityFor(item.id)
                                } else {
                                    0
                                },
                                onAddToCart = { onAddToCart(item) },
                                onIncrement = { onIncrementCartItem(item.id) },
                                onDecrement = { onDecrementCartItem(item.id) },
                            )
                        }
                    }
                }
            }
        }

        // Sticky Bottom Bar Keranjang Katalog
        if (workshopCartItems.isNotEmpty()) {
            val cartQty = workshopCartItems.sumOf { it.safeQuantity }
            val cartTotal = workshopCartItems.sumOf { it.subtotal }
            val semanticColors = GarageThemeDefaults.colors

            Surface(
                color = semanticColors.bannerContainer,
                shape = RoundedCornerShape(Dimens.radiusLg),
                tonalElevation = Dimens.elevationMd,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.smMd),
                    verticalArrangement = Arrangement.spacedBy(Dimens.sm),
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isCartExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Isi Keranjang",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.onBanner,
                                )
                                TextButton(
                                    onClick = {
                                        isCartExpanded = false
                                        onClearCart()
                                    },
                                    contentPadding = PaddingValues(horizontal = Dimens.xs, vertical = Dimens.xxs),
                                ) {
                                    Text(
                                        text = "Hapus Semua",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            workshopCartItems.forEach { ci ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ci.item.name} (${ci.safeQuantity}x)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semanticColors.onBanner,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = formatBookingCost(ci.subtotal),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semanticColors.onBannerMuted,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveCartItem(ci.item.id) },
                                        modifier = Modifier.size(Dimens.iconLg),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Hapus ${ci.item.name}",
                                            tint = semanticColors.onBannerMuted,
                                            modifier = Modifier.size(Dimens.iconSm),
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = semanticColors.onBannerMuted.copy(alpha = 0.25f))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { isCartExpanded = !isCartExpanded },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingCart,
                                    contentDescription = null,
                                    tint = semanticColors.bannerAccent,
                                    modifier = Modifier.size(Dimens.iconSm),
                                )
                                Text(
                                    text = "$cartQty item • Est. ${formatBookingCost(cartTotal)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = semanticColors.onBanner,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
                            ) {
                                Text(
                                    text = if (isCartExpanded) "Tutup daftar" else "Lihat / Hapus item",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.onBannerMuted,
                                )
                                Icon(
                                    imageVector = if (isCartExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                                    contentDescription = null,
                                    tint = semanticColors.onBannerMuted,
                                    modifier = Modifier.size(Dimens.iconSm),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(Dimens.sm))

                        Button(
                            onClick = onProceedToBooking,
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            contentPadding = PaddingValues(horizontal = Dimens.md, vertical = Dimens.sm),
                        ) {
                            Text("Lanjut Booking", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogItemRow(
    item: WorkshopCatalogItem,
    quantityInCart: Int,
    onAddToCart: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val displayCategory = SparePartRecommendationEngine.resolveDisplayCategory(item)
    val isService = displayCategory.equals("Jasa", ignoreCase = true)
    val canIncrementMore = isService || item.stockQty <= 0 || quantityInCart < item.stockQty
    val (statusBg, statusText) = when (item.stockStatus) {
        CatalogStockStatus.AVAILABLE -> semanticColors.successContainer to semanticColors.onSuccessContainer
        CatalogStockStatus.LOW -> semanticColors.warningContainer to semanticColors.onWarningContainer
        CatalogStockStatus.OUT_OF_STOCK -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    val stockStatusLabel = when (item.stockStatus) {
        CatalogStockStatus.AVAILABLE ->
            if (displayCategory.equals("Jasa", ignoreCase = true) || item.stockQty <= 0) {
                item.stockStatus.label
            } else {
                "${item.stockStatus.label} (${item.stockQty})"
            }
        CatalogStockStatus.LOW -> "${item.stockStatus.label} (${item.stockQty})"
        CatalogStockStatus.OUT_OF_STOCK -> item.stockStatus.label
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.smMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.padding(top = Dimens.xxs),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(Dimens.radiusXs),
                        ) {
                            Text(
                                text = displayCategory,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = Dimens.xs, vertical = Dimens.xxs),
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(Dimens.radiusXs),
                        ) {
                            Text(
                                text = item.displayCompatibleTypes,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = Dimens.xs, vertical = Dimens.xxs),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(Dimens.sm))

                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = stockStatusLabel,
                        color = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xxs),
                    )
                }
            }

            item.displayCompatibleModels?.let { models ->
                Text(
                    text = "Model: $models",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            item.displayDescription?.let { desc ->
                var isDescriptionExpanded by remember(item.id) { mutableStateOf(false) }
                var hasVisualOverflow by remember(item.id) { mutableStateOf(false) }
                val showExpandToggle = isDescriptionExpanded || hasVisualOverflow || desc.length > 110

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.xxs)) {
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { result ->
                            if (!isDescriptionExpanded) {
                                hasVisualOverflow = result.hasVisualOverflow
                            }
                        },
                    )
                    if (showExpandToggle) {
                        Text(
                            text = if (isDescriptionExpanded) "Tutup" else "Lihat selengkapnya",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { isDescriptionExpanded = !isDescriptionExpanded }
                                .padding(vertical = Dimens.xxs),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.xxs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatBookingCost(item.sellingPrice),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                )

                when {
                    !item.isOrderable -> {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = Dimens.smMd, vertical = Dimens.xs),
                        ) {
                            Text(
                                text = "Habis",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    quantityInCart > 0 -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.primary),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                                modifier = Modifier.padding(horizontal = Dimens.xs, vertical = Dimens.xxs),
                            ) {
                                IconButton(
                                    onClick = onDecrement,
                                    modifier = Modifier.size(Dimens.iconLg),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Remove,
                                        contentDescription = "Kurangi ${item.name}",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(Dimens.iconSm),
                                    )
                                }
                                Text(
                                    text = quantityInCart.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                IconButton(
                                    onClick = onIncrement,
                                    enabled = canIncrementMore,
                                    modifier = Modifier.size(Dimens.iconLg),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Tambah ${item.name}",
                                        tint = if (canIncrementMore) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.38f)
                                        },
                                        modifier = Modifier.size(Dimens.iconSm),
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        FilledTonalButton(
                            onClick = onAddToCart,
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = Dimens.smMd, vertical = Dimens.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(Dimens.iconSm),
                            )
                            Spacer(modifier = Modifier.width(Dimens.xxs))
                            Text(
                                text = "Keranjang",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkshopBookingSheetContent(
    workshop: WorkshopPartner,
    activeVehicle: Vehicle?,
    uiState: GarageUiState,
    onRemoveCartItem: (String) -> Unit,
    onToggleRecommendation: (String) -> Unit,
    onTogglePackage: (String) -> Unit,
    onScheduledDateChange: (String) -> Unit,
    onScheduledTimeChange: (String) -> Unit,
    onToggleManualTimeMode: (Boolean) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val estimate = uiState.bookingEstimate
    val vehicleLabel = activeVehicle?.let { "${it.fullName} • ${it.plateNumber}" } ?: "-"
    val recommendationHeader = if (activeVehicle != null) {
        "Rekomendasi Servis Mengikuti KM Motor (${BookingRecommendationEngine.formatKmValue(activeVehicle.odometerKm)})"
    } else {
        "Rekomendasi Servis Mengikuti KM Motor"
    }
    val recommendations = uiState.bookingRecommendations
    val additionalPackages = uiState.additionalServicePackages
    val bookingCartItems = uiState.activeBookingCartItems
    val todayDate = remember { LocalDate.now() }
    val todayIso = todayDate.toString()
    val tomorrowIso = todayDate.plusDays(1).toString()
    var showBookingDatePicker by remember { mutableStateOf(false) }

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

        // Blok Barang & Jasa Pilihan dari Keranjang Katalog
        if (bookingCartItems.isNotEmpty()) {
            val cartQtyTotal = bookingCartItems.sumOf { it.safeQuantity }
            val cartSubtotal = bookingCartItems.sumOf { it.subtotal }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(Dimens.radiusMd),
                border = BorderStroke(Dimens.borderThin, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.smMd),
                    verticalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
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
                                imageVector = Icons.Filled.ShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(Dimens.iconSm),
                            )
                            Text(
                                text = "Barang & Jasa Pilihan ($cartQtyTotal item)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = formatBookingCost(cartSubtotal),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    bookingCartItems.forEach { ci ->
                        BookingCartItemRow(
                            cartItem = ci,
                            enabled = !uiState.isSubmittingAction,
                            onRemove = { onRemoveCartItem(ci.item.id) },
                        )
                    }
                }
            }
        }

        // Bagian Jadwal Servis (Tanggal + Jam)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Text(
                    text = "Jadwal Servis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Tanggal Servis: Hari Ini, Besok, Pilih Kalender
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                FilterChip(
                    selected = uiState.bookingScheduledDate == todayIso,
                    onClick = { onScheduledDateChange(todayIso) },
                    enabled = !uiState.isSubmittingAction,
                    label = { Text("Hari Ini", fontWeight = FontWeight.SemiBold) },
                )
                FilterChip(
                    selected = uiState.bookingScheduledDate == tomorrowIso,
                    onClick = { onScheduledDateChange(tomorrowIso) },
                    enabled = !uiState.isSubmittingAction,
                    label = { Text("Besok", fontWeight = FontWeight.SemiBold) },
                )
                AssistChip(
                    onClick = {
                        if (!uiState.isSubmittingAction) showBookingDatePicker = true
                    },
                    enabled = !uiState.isSubmittingAction,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.iconSm),
                        )
                    },
                    label = { Text("Pilih Kalender", fontWeight = FontWeight.Bold) },
                )
            }

            BookingRecommendationEngine.formatIndonesianDate(uiState.bookingScheduledDate)?.let { formattedDate ->
                Text(
                    text = "Tanggal terpilih: $formattedDate (${uiState.bookingScheduledDate})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Jam Servis: Slot jam + opsi manual
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                BOOKING_TIME_SLOTS.forEach { slot ->
                    FilterChip(
                        selected = !uiState.bookingManualTimeMode && uiState.bookingScheduledTime == slot,
                        onClick = {
                            onToggleManualTimeMode(false)
                            onScheduledTimeChange(slot)
                        },
                        enabled = !uiState.isSubmittingAction,
                        label = { Text(slot, fontWeight = FontWeight.SemiBold) },
                    )
                }
                FilterChip(
                    selected = uiState.bookingManualTimeMode,
                    onClick = { onToggleManualTimeMode(!uiState.bookingManualTimeMode) },
                    enabled = !uiState.isSubmittingAction,
                    label = { Text("Jam Lain", fontWeight = FontWeight.Bold) },
                )
            }

            if (uiState.bookingManualTimeMode) {
                OutlinedTextField(
                    value = uiState.bookingScheduledTime,
                    onValueChange = onScheduledTimeChange,
                    enabled = !uiState.isSubmittingAction,
                    label = { Text("Ketik Jam Servis (HH:mm)") },
                    placeholder = { Text("Contoh: 10:30 atau 14:15") },
                    suffix = { Text("WIB") },
                    singleLine = true,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Bagian Smart Booking Auto-Recommendation
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.iconSm),
                )
                Text(
                    text = recommendationHeader,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (recommendations.isEmpty()) {
                Surface(
                    color = semanticColors.successContainer,
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.smMd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = semanticColors.onSuccessContainer,
                            modifier = Modifier.size(Dimens.iconMd),
                        )
                        Text(
                            text = "Semua komponen masih prima — pilih servis rutin jika diperlukan.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.onSuccessContainer,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                    recommendations.forEach { rec ->
                        RecommendationOptionRow(
                            recommendation = rec,
                            checked = rec.id in uiState.selectedRecommendationIds,
                            enabled = !uiState.isSubmittingAction,
                            onToggle = { onToggleRecommendation(rec.id) },
                        )
                    }
                }
            }
        }

        if (additionalPackages.isNotEmpty()) {
            Text(
                text = if (recommendations.isEmpty()) "Pilih Paket Servis" else "Layanan Tambahan (Opsional)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                additionalPackages.forEach { pkg ->
                    PackageOptionRow(
                        pkg = pkg,
                        checked = pkg.id in uiState.selectedPackageIds,
                        enabled = !uiState.isSubmittingAction,
                        onToggle = { onTogglePackage(pkg.id) },
                    )
                }
            }
        }

        OutlinedTextField(
            value = uiState.bookingCustomNotes,
            onValueChange = onNotesChange,
            enabled = !uiState.isSubmittingAction,
            label = { Text("Keluhan Kendaraan (Opsional)") },
            placeholder = { Text("Tulis keluhan motor saja, mis. rem depan bunyi / tarikan berat") },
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bookingCartItems.isNotEmpty()) {
                            "ESTIMASI TOTAL KERANJANG"
                        } else {
                            "ESTIMASI BIAYA"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = semanticColors.onBannerMuted,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (estimate.totalEstimatedCost > 0L) {
                            formatBookingCost(estimate.totalEstimatedCost)
                        } else {
                            "Sesuai pengecekan bengkel"
                        },
                        style = if (estimate.totalEstimatedCost > 0L) {
                            MaterialTheme.typography.titleLarge
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.Black,
                        color = semanticColors.onBanner,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${estimate.selectedCount} Dipilih",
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

    if (showBookingDatePicker) {
        val todayUtcMillis = remember(todayDate) {
            todayDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val initialMillis = remember(uiState.bookingScheduledDate, todayUtcMillis) {
            runCatching {
                LocalDate.parse(uiState.bookingScheduledDate.take(10))
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrDefault(todayUtcMillis).coerceAtLeast(todayUtcMillis)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= todayUtcMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showBookingDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            val iso = Instant.ofEpochMilli(picked)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                            onScheduledDateChange(iso)
                        }
                        showBookingDatePicker = false
                    },
                ) {
                    Text("Pilih", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookingDatePicker = false }) {
                    Text("Batal")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun BookingCartItemRow(
    cartItem: CatalogCartItem,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${cartItem.item.name} (${cartItem.safeQuantity}x)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${formatBookingCost(cartItem.item.sellingPrice)} × ${cartItem.safeQuantity} = ${formatBookingCost(cartItem.subtotal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier.size(Dimens.iconLg),
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Hapus ${cartItem.item.name}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(Dimens.iconSm),
            )
        }
    }
}

@Composable
private fun RecommendationOptionRow(
    recommendation: BookingServiceRecommendation,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val semanticColors = GarageThemeDefaults.colors
    val isMechanic = recommendation.badgeType == RecommendationBadgeType.MECHANIC
    val badgeBg = if (isMechanic) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        semanticColors.warningContainer
    }
    val badgeText = if (isMechanic) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        semanticColors.onWarningContainer
    }

    Surface(
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = recommendation.badgeLabel,
                            color = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xxs),
                        )
                    }
                    Text(
                        text = recommendation.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = recommendation.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
        }
    }
}
