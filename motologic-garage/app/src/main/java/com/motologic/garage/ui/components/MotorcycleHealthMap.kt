package com.motologic.garage.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import kotlin.math.roundToInt

data class PartHotspotCoordinate(
    val xFraction: Float,
    val yFraction: Float,
)

internal fun resolvePartCoordinate(
    component: VehicleComponent,
    fallbackIndex: Int = 0,
): PartHotspotCoordinate {
    val category = component.category.trim().lowercase()
    val name = component.name.trim().lowercase()

    return when {
        category == "pelumas" || name.contains("oli") -> PartHotspotCoordinate(0.47f, 0.72f)
        category == "pengereman" || name.contains("rem") -> PartHotspotCoordinate(0.79f, 0.68f)
        category == "transmisi" || name.contains("cvt") || name.contains("rantai") -> PartHotspotCoordinate(0.29f, 0.68f)
        category == "udara" || name.contains("filter") -> PartHotspotCoordinate(0.24f, 0.44f)
        category == "kelistrikan" || name.contains("aki") -> PartHotspotCoordinate(0.61f, 0.45f)
        category == "pengapian" || name.contains("busi") -> PartHotspotCoordinate(0.45f, 0.42f)
        else -> {
            val x = (0.22f + (fallbackIndex % 5) * 0.14f).coerceIn(0.18f, 0.82f)
            PartHotspotCoordinate(x, 0.50f)
        }
    }
}

@Composable
fun MotorcycleHealthMap(
    bodyType: VehicleBodyType,
    componentReports: List<ComponentHealthReport>,
    onHotspotClick: (ComponentHealthReport) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = GarageThemeDefaults.colors

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusXl),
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
            // Header Peta + Label Tipe Bodi Motor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Peta Kesehatan Motor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Ketuk titik part untuk detail & reset servis",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = bodyType.displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = Dimens.smMd, vertical = Dimens.xs),
                    )
                }
            }

            // Kanvas Placeholder Responsif 16:9 + Titik Hotspot Interaktif
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(Dimens.radiusLg),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    val widthPx = constraints.maxWidth.toFloat()
                    val heightPx = constraints.maxHeight.toFloat()

                    // Layer 1: Placeholder Visual Motor (terpisah agar mudah diganti drawable PNG atau 3D Viewer)
                    VehicleVisualPlaceholder(
                        bodyType = bodyType,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Layer 2: Hotspot Interaktif per Komponen
                    componentReports.forEachIndexed { index, report ->
                        val coord = resolvePartCoordinate(report.component, fallbackIndex = index)
                        val color = when (report.status) {
                            ComponentHealthStatus.AMAN -> semanticColors.success
                            ComponentHealthStatus.SEGERA -> semanticColors.warning
                            ComponentHealthStatus.KRITIS -> MaterialTheme.colorScheme.error
                        }
                        val pulseDuration = when (report.status) {
                            ComponentHealthStatus.KRITIS -> 700
                            ComponentHealthStatus.SEGERA -> 1100
                            ComponentHealthStatus.AMAN -> 1800
                        }

                        PartHotspotNode(
                            report = report,
                            color = color,
                            pulseDurationMillis = pulseDuration,
                            onClick = { onHotspotClick(report) },
                            modifier = Modifier.offset {
                                val halfTouch = Dimens.minTouchTarget.toPx() / 2f
                                val x = (coord.xFraction * widthPx - halfTouch).roundToInt()
                                val y = (coord.yFraction * heightPx - halfTouch).roundToInt()
                                IntOffset(x, y)
                            },
                        )
                    }
                }
            }

            // Legenda Indikator Warna
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = semanticColors.success, label = "Aman (>30%)")
                LegendDot(color = semanticColors.warning, label = "Segera (15–30%)")
                LegendDot(color = MaterialTheme.colorScheme.error, label = "Kritis (<15%)")
            }
        }
    }
}

/**
 * Placeholder visual motor yang terpisah dari logika hotspot.
 * Nantinya cukup mengganti isi fungsi ini dengan `Image(painterResource(...))`
 * atau komponen 3D Viewer sesuai [bodyType] tanpa mengubah peta hotspot.
 */
@Composable
fun VehicleVisualPlaceholder(
    bodyType: VehicleBodyType,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dashed = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

            // Garis grid halus ala blueprint
            for (step in 1..3) {
                val y = h * (step / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(w * 0.06f, y),
                    end = Offset(w * 0.94f, y),
                    strokeWidth = 1.2f,
                    pathEffect = dashed,
                )
            }

            // Garis lintasan bawah roda
            drawLine(
                color = guideColor,
                start = Offset(w * 0.12f, h * 0.84f),
                end = Offset(w * 0.88f, h * 0.84f),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round,
            )

            // Ring roda placeholder kiri & kanan agar orientasi part jelas
            drawCircle(
                color = guideColor,
                radius = h * 0.13f,
                center = Offset(w * 0.24f, h * 0.70f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f),
            )
            drawCircle(
                color = guideColor,
                radius = h * 0.13f,
                center = Offset(w * 0.76f, h * 0.70f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Icon(
                imageVector = Icons.Filled.TwoWheeler,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(Dimens.xl + Dimens.md),
            )
            Text(
                text = "Slot Visual • ${bodyType.displayLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun PartHotspotNode(
    report: ComponentHealthReport,
    color: Color,
    pulseDurationMillis: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "hotspot_${report.component.id}")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = pulseDurationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_${report.component.id}",
    )

    val borderColor = MaterialTheme.colorScheme.surface
    val a11yLabel = "${report.component.name}, kesehatan ${report.healthPercent} persen, status ${report.status.label}. Ketuk untuk detail."

    Box(
        modifier = modifier
            .size(Dimens.minTouchTarget)
            .semantics { contentDescription = a11yLabel }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val glowRadius = size.minDimension * 0.44f * pulse
            val coreRadius = size.minDimension * 0.13f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.65f * pulse),
                        color.copy(alpha = 0.22f * pulse),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = center,
            )
            drawCircle(
                color = borderColor,
                radius = coreRadius + 2.5f,
                center = center,
            )
            drawCircle(
                color = color,
                radius = coreRadius,
                center = center,
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.sm)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
