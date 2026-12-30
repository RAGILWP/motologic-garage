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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import com.motologic.garage.data.model.ComponentHealthReport
import com.motologic.garage.data.model.ComponentHealthStatus
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.domain.MotorcycleBodyType
import com.motologic.garage.ui.theme.Dimens
import com.motologic.garage.ui.theme.GarageThemeDefaults
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BlueprintBgDark = Color(0xFF090E1A)
private val BlueprintBgMid = Color(0xFF0E182E)
private val BlueprintGlowCenter = Color(0xFF172D5C)
private val BlueprintGridMajor = Color(0x2838BDF8)
private val BlueprintGridMinor = Color(0x1238BDF8)
private val BlueprintFill = Color(0x401D4ED8)
private val BlueprintFillAccent = Color(0x2838BDF8)
private val BlueprintGlowStroke = Color(0x3638BDF8)
private val BlueprintWirePrimary = Color(0xFF60A5FA)
private val BlueprintWireBright = Color(0xFF38BDF8)
private val BlueprintWireMuted = Color(0xFF93C5FD)
private val BlueprintTextBright = Color(0xFFE2E8F0)
private val BlueprintTextMuted = Color(0xFF94A3B8)

data class PartHotspotCoordinate(
    val xPercent: Float,
    val yPercent: Float,
)

/**
 * Menghasilkan koordinat persentase `(xPercent, yPercent)` untuk titik hotspot
 * komponen yang disesuaikan secara akurat untuk masing-masing dari 5 bentuk motor.
 */
fun resolvePartCoordinate(
    bodyType: MotorcycleBodyType,
    component: VehicleComponent,
    fallbackIndex: Int = 0,
): PartHotspotCoordinate {
    val category = component.category.trim().lowercase()
    val name = component.name.trim().lowercase()

    val isRearBrake = name.contains("rem belakang") || name.contains("tromol")
    val isFrontBrake = !isRearBrake && (category == "pengereman" || name.contains("rem"))
    val isTire = category == "ban" || name.contains("ban")
    val isEngineOil = category == "pelumas" || name.contains("oli") || name.contains("mesin")
    val isTransmission = category == "transmisi" || name.contains("cvt") || name.contains("rantai") || name.contains("gir")
    val isAirFilter = category == "udara" || name.contains("filter")
    val isBattery = category == "kelistrikan" || name.contains("aki") || name.contains("baterai")
    val isSparkPlug = category == "pengapian" || name.contains("busi")

    return when (bodyType) {
        MotorcycleBodyType.SKUTIK -> when {
            isEngineOil -> PartHotspotCoordinate(0.45f, 0.72f)
            isTransmission -> PartHotspotCoordinate(0.31f, 0.72f)
            isFrontBrake -> PartHotspotCoordinate(0.77f, 0.72f)
            isRearBrake -> PartHotspotCoordinate(0.24f, 0.74f)
            isTire -> PartHotspotCoordinate(0.77f, 0.80f)
            isAirFilter -> PartHotspotCoordinate(0.28f, 0.56f)
            isBattery -> PartHotspotCoordinate(0.60f, 0.58f)
            isSparkPlug -> PartHotspotCoordinate(0.47f, 0.58f)
            else -> fallbackCoordinate(fallbackIndex)
        }

        MotorcycleBodyType.MAXI -> when {
            isEngineOil -> PartHotspotCoordinate(0.44f, 0.73f)
            isTransmission -> PartHotspotCoordinate(0.29f, 0.72f)
            isFrontBrake -> PartHotspotCoordinate(0.80f, 0.72f)
            isRearBrake -> PartHotspotCoordinate(0.21f, 0.74f)
            isTire -> PartHotspotCoordinate(0.80f, 0.80f)
            isAirFilter -> PartHotspotCoordinate(0.27f, 0.56f)
            isBattery -> PartHotspotCoordinate(0.56f, 0.62f)
            isSparkPlug -> PartHotspotCoordinate(0.46f, 0.56f)
            else -> fallbackCoordinate(fallbackIndex)
        }

        MotorcycleBodyType.BEBEK -> when {
            isEngineOil -> PartHotspotCoordinate(0.52f, 0.68f)
            isTransmission -> PartHotspotCoordinate(0.33f, 0.72f)
            isFrontBrake -> PartHotspotCoordinate(0.79f, 0.71f)
            isRearBrake -> PartHotspotCoordinate(0.23f, 0.72f)
            isTire -> PartHotspotCoordinate(0.79f, 0.80f)
            isAirFilter -> PartHotspotCoordinate(0.46f, 0.55f)
            isBattery -> PartHotspotCoordinate(0.38f, 0.49f)
            isSparkPlug -> PartHotspotCoordinate(0.58f, 0.62f)
            else -> fallbackCoordinate(fallbackIndex)
        }

        MotorcycleBodyType.SPORT -> when {
            isEngineOil -> PartHotspotCoordinate(0.51f, 0.67f)
            isTransmission -> PartHotspotCoordinate(0.34f, 0.71f)
            isFrontBrake -> PartHotspotCoordinate(0.79f, 0.70f)
            isRearBrake -> PartHotspotCoordinate(0.23f, 0.71f)
            isTire -> PartHotspotCoordinate(0.79f, 0.80f)
            isAirFilter -> PartHotspotCoordinate(0.53f, 0.44f)
            isBattery -> PartHotspotCoordinate(0.39f, 0.49f)
            isSparkPlug -> PartHotspotCoordinate(0.57f, 0.55f)
            else -> fallbackCoordinate(fallbackIndex)
        }

        MotorcycleBodyType.TRAIL -> when {
            isEngineOil -> PartHotspotCoordinate(0.50f, 0.61f)
            isTransmission -> PartHotspotCoordinate(0.33f, 0.67f)
            isFrontBrake -> PartHotspotCoordinate(0.81f, 0.69f)
            isRearBrake -> PartHotspotCoordinate(0.22f, 0.70f)
            isTire -> PartHotspotCoordinate(0.81f, 0.79f)
            isAirFilter -> PartHotspotCoordinate(0.38f, 0.45f)
            isBattery -> PartHotspotCoordinate(0.43f, 0.47f)
            isSparkPlug -> PartHotspotCoordinate(0.55f, 0.49f)
            else -> fallbackCoordinate(fallbackIndex)
        }
    }
}

private fun fallbackCoordinate(index: Int): PartHotspotCoordinate {
    val x = (0.24f + (index % 5) * 0.13f).coerceIn(0.20f, 0.80f)
    return PartHotspotCoordinate(x, 0.52f)
}

@Composable
fun MotorcycleHealthMap(
    bodyType: MotorcycleBodyType,
    componentReports: List<ComponentHealthReport>,
    onHotspotClick: (ComponentHealthReport) -> Unit,
    onBodyTypeSelected: ((MotorcycleBodyType) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semanticColors = GarageThemeDefaults.colors

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusXl),
        colors = CardDefaults.cardColors(containerColor = BlueprintBgDark),
        border = BorderStroke(Dimens.borderThin, BlueprintWireBright.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.elevationMd),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.smMd),
        ) {
            // Header Blueprint 2.5D
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Peta Kesehatan Motor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = BlueprintTextBright,
                    )
                    Text(
                        text = "Blueprint 2.5D • Ketuk titik part untuk detail & reset",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlueprintTextMuted,
                    )
                }

                Surface(
                    color = BlueprintWireBright.copy(alpha = 0.16f),
                    border = BorderStroke(Dimens.borderThin, BlueprintWireBright.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "${bodyType.displayLabel} • ${bodyType.blueprintCode}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BlueprintWireBright,
                        modifier = Modifier.padding(horizontal = Dimens.smMd, vertical = Dimens.xs),
                    )
                }
            }

            // Kanvas Blueprint 2.5D Responsif 16:9 + Titik Hotspot Interaktif
            Surface(
                color = BlueprintBgDark,
                shape = RoundedCornerShape(Dimens.radiusLg),
                border = BorderStroke(Dimens.borderThin, BlueprintWirePrimary.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    val widthPx = constraints.maxWidth.toFloat()
                    val heightPx = constraints.maxHeight.toFloat()

                    // Layer 1: Blueprint Grid 2.5D + Siluet Vektor Sesuai Kategori Bodi
                    MotorcycleBlueprintCanvas(
                        bodyType = bodyType,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Layer 2: Hotspot Denyut Interaktif per Komponen
                    componentReports.forEachIndexed { index, report ->
                        val coord = resolvePartCoordinate(
                            bodyType = bodyType,
                            component = report.component,
                            fallbackIndex = index,
                        )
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
                                val x = (coord.xPercent * widthPx - halfTouch).roundToInt()
                                val y = (coord.yPercent * heightPx - halfTouch).roundToInt()
                                IntOffset(x, y)
                            },
                        )
                    }
                }
            }

            // Pemilih Kategori Bodi Manual (Opsional / Compact untuk Demo Expo)
            if (onBodyTypeSelected != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MotorcycleBodyType.entries.forEach { option ->
                        val isSelected = option == bodyType
                        FilterChip(
                            selected = isSelected,
                            onClick = { onBodyTypeSelected(option) },
                            label = {
                                Text(
                                    text = option.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = BlueprintBgMid,
                                labelColor = BlueprintTextMuted,
                                selectedContainerColor = BlueprintWireBright.copy(alpha = 0.22f),
                                selectedLabelColor = BlueprintWireBright,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = BlueprintWirePrimary.copy(alpha = 0.22f),
                                selectedBorderColor = BlueprintWireBright.copy(alpha = 0.65f),
                            ),
                        )
                    }
                }
            }

            // Legenda Indikator Kesehatan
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

@Composable
fun MotorcycleBlueprintCanvas(
    bodyType: MotorcycleBodyType,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawBlueprintBackdrop()
        when (bodyType) {
            MotorcycleBodyType.SKUTIK -> drawSkutikBlueprint()
            MotorcycleBodyType.MAXI -> drawMaxiBlueprint()
            MotorcycleBodyType.BEBEK -> drawBebekBlueprint()
            MotorcycleBodyType.SPORT -> drawSportBlueprint()
            MotorcycleBodyType.TRAIL -> drawTrailBlueprint()
        }
    }
}

private fun DrawScope.drawBlueprintBackdrop() {
    val w = size.width
    val h = size.height

    // 1. Latar gradien biru-hitam + radial glow tengah
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(BlueprintBgMid, BlueprintBgDark),
        ),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                BlueprintGlowCenter.copy(alpha = 0.60f),
                Color.Transparent,
            ),
            center = Offset(w * 0.50f, h * 0.52f),
            radius = w * 0.48f,
        ),
        radius = w * 0.48f,
        center = Offset(w * 0.50f, h * 0.52f),
    )

    // 2. Grid CAD halus (vertikal & horizontal)
    val minorStepX = w / 16f
    val minorStepY = h / 9f
    for (i in 1 until 16) {
        val x = minorStepX * i
        drawLine(
            color = if (i % 4 == 0) BlueprintGridMajor else BlueprintGridMinor,
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = if (i % 4 == 0) 1.2f else 0.7f,
        )
    }
    for (j in 1 until 9) {
        val y = minorStepY * j
        drawLine(
            color = if (j % 3 == 0) BlueprintGridMajor else BlueprintGridMinor,
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = if (j % 3 == 0) 1.2f else 0.7f,
        )
    }

    // 3. Penanda sudut ala HUD/CAD (4 corner brackets)
    val m = h * 0.06f
    val tick = h * 0.07f
    val bracketColor = BlueprintWireBright.copy(alpha = 0.45f)
    // Kiri atas
    drawLine(bracketColor, Offset(m, m), Offset(m + tick, m), 2f)
    drawLine(bracketColor, Offset(m, m), Offset(m, m + tick), 2f)
    // Kanan atas
    drawLine(bracketColor, Offset(w - m, m), Offset(w - m - tick, m), 2f)
    drawLine(bracketColor, Offset(w - m, m), Offset(w - m, m + tick), 2f)
    // Kiri bawah
    drawLine(bracketColor, Offset(m, h - m), Offset(m + tick, h - m), 2f)
    drawLine(bracketColor, Offset(m, h - m), Offset(m, h - m - tick), 2f)
    // Kanan bawah
    drawLine(bracketColor, Offset(w - m, h - m), Offset(w - m - tick, h - m), 2f)
    drawLine(bracketColor, Offset(w - m, h - m), Offset(w - m, h - m - tick), 2f)

    // 4. Garis lantai 2.5D + perspektif bayangan tipis
    val groundY = h * 0.87f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(BlueprintWireBright.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(w * 0.50f, groundY),
            radius = w * 0.38f,
        ),
        topLeft = Offset(w * 0.14f, groundY - h * 0.035f),
        size = Size(w * 0.72f, h * 0.07f),
    )
    drawLine(
        color = BlueprintWireBright.copy(alpha = 0.35f),
        start = Offset(w * 0.09f, groundY),
        end = Offset(w * 0.91f, groundY),
        strokeWidth = 1.6f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
    )
}

private fun DrawScope.drawBlueprintWheel(
    center: Offset,
    outerRadius: Float,
    knobby: Boolean = false,
    spokes: Int = 6,
) {
    // Soft glow ban
    drawCircle(
        color = BlueprintGlowStroke,
        radius = outerRadius + 3.5f,
        center = center,
        style = Stroke(width = 7f),
    )
    // Ban luar
    drawCircle(
        color = BlueprintBgDark.copy(alpha = 0.85f),
        radius = outerRadius,
        center = center,
    )
    drawCircle(
        color = BlueprintWirePrimary,
        radius = outerRadius,
        center = center,
        style = Stroke(width = 3.2f),
    )
    // Profil ban pacul (khusus Trail)
    if (knobby) {
        val lugs = 16
        for (i in 0 until lugs) {
            val angle = (2.0 * PI * i / lugs)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = BlueprintWireBright,
                start = Offset(center.x + cosA * outerRadius, center.y + sinA * outerRadius),
                end = Offset(center.x + cosA * (outerRadius + 4.5f), center.y + sinA * (outerRadius + 4.5f)),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
            )
        }
    }
    // Velg + cakram
    val rimRadius = outerRadius * 0.64f
    drawCircle(
        color = BlueprintFillAccent,
        radius = rimRadius,
        center = center,
    )
    drawCircle(
        color = BlueprintWireBright,
        radius = rimRadius,
        center = center,
        style = Stroke(width = 2.0f),
    )
    // Jari-jari / palang velg
    for (i in 0 until spokes) {
        val angle = (2.0 * PI * i / spokes)
        drawLine(
            color = BlueprintWireMuted.copy(alpha = 0.55f),
            start = Offset(center.x, center.y),
            end = Offset(
                center.x + cos(angle).toFloat() * rimRadius,
                center.y + sin(angle).toFloat() * rimRadius,
            ),
            strokeWidth = 1.3f,
        )
    }
    // Disc rotor & hub tengah
    drawCircle(
        color = BlueprintWireBright.copy(alpha = 0.65f),
        radius = outerRadius * 0.30f,
        center = center,
        style = Stroke(width = 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f), 0f)),
    )
    drawCircle(
        color = BlueprintWireBright,
        radius = outerRadius * 0.13f,
        center = center,
    )
}

private fun DrawScope.drawGlowingPath(
    path: Path,
    filled: Boolean = true,
    strokeColor: Color = BlueprintWireBright,
    strokeWidth: Float = 2.6f,
) {
    if (filled) {
        drawPath(path = path, color = BlueprintFill)
    }
    drawPath(
        path = path,
        color = BlueprintGlowStroke,
        style = Stroke(width = strokeWidth + 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/**
 * 1. SKUTIK — Dek rata, bodi ringkas, roda kecil (Beat, Vario, Scoopy, Mio, Fazzio).
 */
private fun DrawScope.drawSkutikBlueprint() {
    val w = size.width
    val h = size.height
    val wheelR = h * 0.138f
    val rearWheel = Offset(w * 0.25f, h * 0.73f)
    val frontWheel = Offset(w * 0.76f, h * 0.73f)

    // Bodi belakang + jok + dek rata + tameng depan
    val body = Path().apply {
        moveTo(w * 0.17f, h * 0.48f) // buntut belakang
        lineTo(w * 0.24f, h * 0.43f) // ujung jok belakang
        lineTo(w * 0.46f, h * 0.45f) // jok pengendara
        lineTo(w * 0.48f, h * 0.69f) // turun ke dek rata
        lineTo(w * 0.60f, h * 0.69f) // dek kaki rata
        lineTo(w * 0.66f, h * 0.36f) // legshield dalam
        lineTo(w * 0.62f, h * 0.26f) // stang/batok
        lineTo(w * 0.69f, h * 0.25f) // batok lampu atas
        lineTo(w * 0.74f, h * 0.41f) // tameng depan
        lineTo(w * 0.71f, h * 0.60f) // bawah tameng
        lineTo(w * 0.62f, h * 0.73f) // undercowl depan
        lineTo(w * 0.41f, h * 0.73f) // bawah mesin
        lineTo(w * 0.29f, h * 0.61f) // ruang roda belakang
        lineTo(w * 0.19f, h * 0.56f)
        close()
    }
    drawGlowingPath(body)

    // Box CVT & knalpot ringkas
    val cvt = Path().apply {
        moveTo(w * 0.25f, h * 0.73f)
        lineTo(w * 0.45f, h * 0.71f)
        lineTo(w * 0.45f, h * 0.77f)
        lineTo(w * 0.26f, h * 0.78f)
        close()
    }
    drawGlowingPath(cvt, filled = true, strokeColor = BlueprintWirePrimary, strokeWidth = 2.0f)

    // Garis jok & suspensi depan
    drawLine(BlueprintWireBright, Offset(w * 0.67f, h * 0.37f), frontWheel, strokeWidth = 3.0f, cap = StrokeCap.Round)
    drawLine(BlueprintWireMuted, Offset(w * 0.23f, h * 0.43f), Offset(w * 0.47f, h * 0.45f), strokeWidth = 2.2f)
    // Spakbor depan rendah
    val fender = Path().apply {
        moveTo(w * 0.69f, h * 0.60f)
        quadraticTo(w * 0.77f, h * 0.55f, w * 0.84f, h * 0.62f)
    }
    drawGlowingPath(fender, filled = false, strokeWidth = 2.2f)

    drawBlueprintWheel(rearWheel, wheelR, spokes = 5)
    drawBlueprintWheel(frontWheel, wheelR, spokes = 5)
}

/**
 * 2. MAXI — Bodi panjang, windshield depan, jok bertingkat, dek kaki lebar (NMAX, PCX, ADV, Aerox, XMAX).
 */
private fun DrawScope.drawMaxiBlueprint() {
    val w = size.width
    val h = size.height
    val wheelR = h * 0.145f
    val rearWheel = Offset(w * 0.22f, h * 0.73f)
    val frontWheel = Offset(w * 0.80f, h * 0.73f)

    // Windshield tinggi transparan
    val windshield = Path().apply {
        moveTo(w * 0.66f, h * 0.30f)
        lineTo(w * 0.74f, h * 0.16f)
        lineTo(w * 0.78f, h * 0.34f)
        close()
    }
    drawGlowingPath(windshield, filled = true, strokeColor = BlueprintWireBright, strokeWidth = 2.2f)

    // Bodi Maxi panjang + jok bertingkat + center tunnel lebar
    val body = Path().apply {
        moveTo(w * 0.13f, h * 0.46f) // buntut belakang besar
        lineTo(w * 0.26f, h * 0.40f) // jok pembonceng tinggi
        lineTo(w * 0.37f, h * 0.47f) // step jok bertingkat
        lineTo(w * 0.50f, h * 0.49f) // jok pengendara rendah
        lineTo(w * 0.56f, h * 0.57f) // center tunnel tengah
        lineTo(w * 0.65f, h * 0.42f) // konsol depan
        lineTo(w * 0.63f, h * 0.30f) // stang lebar
        lineTo(w * 0.71f, h * 0.29f) // fairing atas
        lineTo(w * 0.82f, h * 0.43f) // moncong depan aerodinamis
        lineTo(w * 0.74f, h * 0.61f) // dek kaki selonjor lebar
        lineTo(w * 0.65f, h * 0.75f) // dek bawah panjang
        lineTo(w * 0.39f, h * 0.75f) // kolong mesin
        lineTo(w * 0.28f, h * 0.61f)
        lineTo(w * 0.15f, h * 0.55f)
        close()
    }
    drawGlowingPath(body)

    // Suspensi belakang ganda & CVT panjang
    drawLine(BlueprintWirePrimary, Offset(w * 0.27f, h * 0.53f), Offset(w * 0.23f, h * 0.71f), strokeWidth = 2.8f)
    drawLine(BlueprintWireBright, Offset(w * 0.71f, h * 0.39f), frontWheel, strokeWidth = 3.4f, cap = StrokeCap.Round)
    val exhaust = Path().apply {
        moveTo(w * 0.45f, h * 0.74f)
        lineTo(w * 0.21f, h * 0.67f)
        lineTo(w * 0.19f, h * 0.73f)
        lineTo(w * 0.44f, h * 0.77f)
        close()
    }
    drawGlowingPath(exhaust, filled = true, strokeColor = BlueprintWirePrimary, strokeWidth = 1.9f)

    drawBlueprintWheel(rearWheel, wheelR, spokes = 6)
    drawBlueprintWheel(frontWheel, wheelR, spokes = 6)
}

/**
 * 3. BEBEK — Rangka underbone melengkung di tengah, roda ramping besar, mesin tidur (Supra, Revo, Jupiter, MX King).
 */
private fun DrawScope.drawBebekBlueprint() {
    val w = size.width
    val h = size.height
    val wheelR = h * 0.156f
    val rearWheel = Offset(w * 0.23f, h * 0.72f)
    val frontWheel = Offset(w * 0.79f, h * 0.72f)

    // Bodi underbone melengkung di tengah
    val body = Path().apply {
        moveTo(w * 0.15f, h * 0.45f) // buntut ramping
        lineTo(w * 0.44f, h * 0.45f) // jok panjang ramping
        lineTo(w * 0.50f, h * 0.55f) // lengkungan rangka underbone
        lineTo(w * 0.59f, h * 0.52f) // naik menuju komstir
        lineTo(w * 0.65f, h * 0.31f) // leher depan
        lineTo(w * 0.62f, h * 0.25f) // stang
        lineTo(w * 0.70f, h * 0.25f) // batok lampu
        lineTo(w * 0.75f, h * 0.44f) // sayap tebeng ramping
        lineTo(w * 0.65f, h * 0.60f) // sayap bawah
        lineTo(w * 0.56f, h * 0.61f) // di atas mesin tidur
        lineTo(w * 0.44f, h * 0.63f) // rangka tengah bawah
        lineTo(w * 0.29f, h * 0.56f)
        close()
    }
    drawGlowingPath(body)

    // Mesin tidur (horizontal engine block)
    val horizontalEngine = Path().apply {
        moveTo(w * 0.45f, h * 0.62f)
        lineTo(w * 0.62f, h * 0.60f)
        lineTo(w * 0.63f, h * 0.70f)
        lineTo(w * 0.45f, h * 0.72f)
        close()
    }
    drawGlowingPath(horizontalEngine, filled = true, strokeColor = BlueprintWireBright, strokeWidth = 2.2f)

    // Swingarm, rantai & shock belakang
    drawLine(BlueprintWirePrimary, rearWheel, Offset(w * 0.46f, h * 0.69f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    drawLine(BlueprintWireMuted, Offset(w * 0.27f, h * 0.49f), Offset(w * 0.23f, h * 0.70f), strokeWidth = 2.4f)
    // Fork depan ramping
    drawLine(BlueprintWireBright, Offset(w * 0.69f, h * 0.34f), frontWheel, strokeWidth = 3.0f, cap = StrokeCap.Round)
    // Spakbor depan ramping
    val frontFender = Path().apply {
        moveTo(w * 0.70f, h * 0.57f)
        quadraticTo(w * 0.79f, h * 0.52f, w * 0.87f, h * 0.59f)
    }
    drawGlowingPath(frontFender, filled = false, strokeWidth = 2.1f)

    drawBlueprintWheel(rearWheel, wheelR, spokes = 8)
    drawBlueprintWheel(frontWheel, wheelR, spokes = 8)
}

/**
 * 4. SPORT — Tangki bahan bakar tinggi di depan, stang merunduk, buntut lancip (CBR, R15, Ninja, Vixion, CB150, GSX).
 */
private fun DrawScope.drawSportBlueprint() {
    val w = size.width
    val h = size.height
    val wheelR = h * 0.155f
    val rearWheel = Offset(w * 0.23f, h * 0.72f)
    val frontWheel = Offset(w * 0.79f, h * 0.72f)

    // Buntut lancip menanjak + tangki tinggi + fairing depan merunduk
    val silhouette = Path().apply {
        moveTo(w * 0.14f, h * 0.34f) // ujung buntut lancip
        lineTo(w * 0.30f, h * 0.41f) // jok pembonceng naik
        lineTo(w * 0.42f, h * 0.47f) // jok pengendara
        quadraticTo(w * 0.52f, h * 0.26f, w * 0.64f, h * 0.34f) // tangki bahan bakar tinggi
        lineTo(w * 0.69f, h * 0.27f) // windshield sport merunduk
        lineTo(w * 0.79f, h * 0.38f) // moncong fairing tajam
        lineTo(w * 0.72f, h * 0.58f) // side fairing bawah
        lineTo(w * 0.60f, h * 0.74f) // undercowl sport
        lineTo(w * 0.44f, h * 0.74f) // bawah mesin
        lineTo(w * 0.41f, h * 0.58f) // rangka tengah
        lineTo(w * 0.26f, h * 0.47f) // subframe belakang
        close()
    }
    drawGlowingPath(silhouette)

    // Blok mesin tegak & rangka deltabox/trellis
    val engine = Path().apply {
        moveTo(w * 0.44f, h * 0.54f)
        lineTo(w * 0.60f, h * 0.52f)
        lineTo(w * 0.59f, h * 0.72f)
        lineTo(w * 0.45f, h * 0.72f)
        close()
    }
    drawGlowingPath(engine, filled = true, strokeColor = BlueprintWirePrimary, strokeWidth = 2.0f)

    // Stang clip-on merunduk & USD fork depan
    drawLine(BlueprintWireBright, Offset(w * 0.65f, h * 0.34f), Offset(w * 0.61f, h * 0.38f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    drawLine(BlueprintWireBright, Offset(w * 0.68f, h * 0.35f), frontWheel, strokeWidth = 3.6f, cap = StrokeCap.Round)

    // Swingarm sporty & knalpot menanjak
    drawLine(BlueprintWirePrimary, rearWheel, Offset(w * 0.44f, h * 0.66f), strokeWidth = 4.0f, cap = StrokeCap.Round)
    val sportExhaust = Path().apply {
        moveTo(w * 0.46f, h * 0.74f)
        lineTo(w * 0.24f, h * 0.58f)
        lineTo(w * 0.26f, h * 0.53f)
        lineTo(w * 0.47f, h * 0.70f)
        close()
    }
    drawGlowingPath(sportExhaust, filled = true, strokeColor = BlueprintWireBright, strokeWidth = 1.8f)

    drawBlueprintWheel(rearWheel, wheelR, spokes = 6)
    drawBlueprintWheel(frontWheel, wheelR, spokes = 6)
}

/**
 * 5. TRAIL — Spakbor depan tinggi (high fender), suspensi panjang, ground clearance tinggi,
 *    ban pacul besar, jok rata memanjang (KLX, CRF, WR155, D-Tracker).
 */
private fun DrawScope.drawTrailBlueprint() {
    val w = size.width
    val h = size.height
    val rearR = h * 0.160f
    val frontR = h * 0.172f // roda depan trail lebih besar (21 inch vs 18 inch)
    val rearWheel = Offset(w * 0.22f, h * 0.70f)
    val frontWheel = Offset(w * 0.81f, h * 0.69f)

    // Spakbor belakang tinggi + jok rata memanjang + tangki ramping + spakbor depan TINGGI (high fender)
    val upperBody = Path().apply {
        moveTo(w * 0.11f, h * 0.36f) // spakbor belakang tinggi
        lineTo(w * 0.26f, h * 0.37f) // pangkal jok rata
        lineTo(w * 0.57f, h * 0.36f) // jok rata memanjang hingga tangki
        lineTo(w * 0.64f, h * 0.30f) // shroud & tangki ramping
        lineTo(w * 0.69f, h * 0.24f) // batok number plate / headlamp
        lineTo(w * 0.71f, h * 0.36f) // pangkal spakbor depan tinggi
        lineTo(w * 0.88f, h * 0.39f) // ujung spakbor depan TINGGI (high fender)
        lineTo(w * 0.73f, h * 0.43f) // bawah spakbor depan
        lineTo(w * 0.63f, h * 0.50f) // shroud samping
        lineTo(w * 0.50f, h * 0.48f) // bawah jok tengah
        lineTo(w * 0.29f, h * 0.46f) // side panel belakang
        close()
    }
    drawGlowingPath(upperBody)

    // Stang motocross tinggi + riser
    drawLine(BlueprintWireBright, Offset(w * 0.64f, h * 0.30f), Offset(w * 0.61f, h * 0.19f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    drawLine(BlueprintWireBright, Offset(w * 0.58f, h * 0.19f), Offset(w * 0.64f, h * 0.19f), strokeWidth = 3.0f, cap = StrokeCap.Round)

    // Suspensi depan travel panjang (long-travel fork)
    drawLine(BlueprintWireBright, Offset(w * 0.67f, h * 0.27f), frontWheel, strokeWidth = 3.8f, cap = StrokeCap.Round)
    drawLine(BlueprintWirePrimary, Offset(w * 0.695f, h * 0.29f), Offset(frontWheel.x + 4f, frontWheel.y - 4f), strokeWidth = 2.0f)

    // Mesin tegak dengan ground clearance TINGGI (jauh dari garis lantai)
    val highEngine = Path().apply {
        moveTo(w * 0.44f, h * 0.48f)
        lineTo(w * 0.58f, h * 0.48f)
        lineTo(w * 0.56f, h * 0.64f) // ground clearance tinggi
        lineTo(w * 0.44f, h * 0.64f)
        close()
    }
    drawGlowingPath(highEngine, filled = true, strokeColor = BlueprintWireBright, strokeWidth = 2.2f)

    // Swingarm panjang + monoshock miring + knalpot tinggi
    drawLine(BlueprintWirePrimary, rearWheel, Offset(w * 0.44f, h * 0.61f), strokeWidth = 3.6f, cap = StrokeCap.Round)
    drawLine(BlueprintWireBright, Offset(w * 0.41f, h * 0.45f), Offset(w * 0.34f, h * 0.63f), strokeWidth = 2.8f)
    drawLine(BlueprintWireMuted, Offset(w * 0.53f, h * 0.53f), Offset(w * 0.21f, h * 0.41f), strokeWidth = 2.6f, cap = StrokeCap.Round)

    // Ban pacul (knobby) depan & belakang
    drawBlueprintWheel(rearWheel, rearR, knobby = true, spokes = 10)
    drawBlueprintWheel(frontWheel, frontR, knobby = true, spokes = 10)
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
            val glowRadius = size.minDimension * 0.46f * pulse
            val coreRadius = size.minDimension * 0.14f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.75f * pulse),
                        color.copy(alpha = 0.26f * pulse),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = center,
            )
            drawCircle(
                color = BlueprintBgDark,
                radius = coreRadius + 3f,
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
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.sm)
                .background(color = color, shape = CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BlueprintTextMuted,
        )
    }
}
