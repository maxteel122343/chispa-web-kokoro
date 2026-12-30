package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.FuelDropKind
import kotlin.math.sin

data class FallingFuelInstance(
    val id: Long,
    val kind: FuelDropKind,
    val xFraction: Float,
    val yFraction: Float,
    val driftPhase: Float,
    val speedPerSec: Float,
    val rotationDeg: Float,
    val isDragging: Boolean = false,
)

@Composable
fun FirewoodPropArt(
    size: Dp = 54.dp,
    highlightGlow: Boolean = false,
    tiltDeg: Float = 0f,
    equippedItemId: String = "WOOD",
    modifier: Modifier = Modifier,
) {
    val isCharcoal = equippedItemId == "CHARCOAL"
    val isSuperCoal = equippedItemId == "SUPER_COAL"
    val isPepper = equippedItemId == "PEPPER_EMBER"
    val isResin = equippedItemId == "RESIN_OIL"
    val bgBase = when {
        isSuperCoal -> Color(0xFFEF4444)
        isCharcoal -> Color(0xFF475569)
        isPepper -> Color(0xFFDC2626)
        isResin -> Color(0xFFF59E0B)
        else -> Color(0xFFFB923C)
    }
    val borderBase = when {
        isSuperCoal -> Color(0xFFFCA5A5)
        isCharcoal -> Color(0xFF94A3B8)
        isPepper -> Color(0xFFFDBA74)
        isResin -> Color(0xFFFDE68A)
        else -> Color(0xFFFDBA74)
    }
    val desc = when {
        isSuperCoal -> "Arrastar carvão vulcânico para alimentar o fogo"
        isCharcoal -> "Arrastar carvão para alimentar o fogo"
        isPepper -> "Arrastar pimenta em brasa para alimentar o fogo"
        isResin -> "Arrastar óleo de resina para alimentar o fogo"
        else -> "Arrastar lenha para alimentar o fogo"
    }
    val bgAlpha = if (highlightGlow) 0.24f else 0.12f
    val borderAlpha = if (highlightGlow) 0.62f else 0.26f
    Box(
        modifier = modifier
            .size(size)
            .background(
                color = bgBase.copy(alpha = bgAlpha),
                shape = RoundedCornerShape(16.dp),
            )
            .border(
                width = 1.dp,
                color = borderBase.copy(alpha = borderAlpha),
                shape = RoundedCornerShape(16.dp),
            )
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            rotate(degrees = tiltDeg, pivot = Offset(w / 2f, h / 2f)) {
                when {
                    isCharcoal || isSuperCoal -> {
                        val rockColor = if (isSuperCoal) Color(0xFF1F1721) else Color(0xFF1E293B)
                        val rockMid = if (isSuperCoal) Color(0xFF3F1D26) else Color(0xFF334155)
                        val crackColor = if (isSuperCoal) Color(0xFFFF6B35) else Color(0xFFFB923C)
                        val glowColor = if (isSuperCoal) Color(0xFFFDE047) else Color(0xFFFDBA74)
                        // Main chunk
                        val chunk = Path().apply {
                            moveTo(w * 0.24f, h * 0.68f)
                            lineTo(w * 0.20f, h * 0.44f)
                            lineTo(w * 0.42f, h * 0.24f)
                            lineTo(w * 0.72f, h * 0.30f)
                            lineTo(w * 0.80f, h * 0.56f)
                            lineTo(w * 0.60f, h * 0.76f)
                            close()
                        }
                        drawPath(
                            path = chunk,
                            brush = Brush.linearGradient(
                                colors = listOf(rockMid, rockColor),
                                start = Offset(w * 0.2f, h * 0.2f),
                                end = Offset(w * 0.8f, h * 0.8f),
                            ),
                        )
                        // Facet highlight
                        drawLine(
                            color = Color.White.copy(alpha = 0.16f),
                            start = Offset(w * 0.28f, h * 0.42f),
                            end = Offset(w * 0.48f, h * 0.28f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        // Glowing ember cracks
                        drawLine(
                            color = crackColor,
                            start = Offset(w * 0.34f, h * 0.58f),
                            end = Offset(w * 0.56f, h * 0.48f),
                            strokeWidth = (if (isSuperCoal) 2.4f else 1.8f).dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = glowColor,
                            start = Offset(w * 0.56f, h * 0.48f),
                            end = Offset(w * 0.66f, h * 0.62f),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        if (isSuperCoal || highlightGlow) {
                            drawCircle(
                                color = glowColor,
                                radius = (if (isSuperCoal) 3.4f else 2.6f).dp.toPx(),
                                center = Offset(w * 0.46f, h * 0.22f),
                            )
                        }
                    }
                    isPepper -> {
                        val pod = Path().apply {
                            moveTo(w * 0.34f, h * 0.32f)
                            quadraticTo(w * 0.68f, h * 0.28f, w * 0.72f, h * 0.58f)
                            quadraticTo(w * 0.56f, h * 0.82f, w * 0.30f, h * 0.74f)
                            quadraticTo(w * 0.22f, h * 0.50f, w * 0.34f, h * 0.32f)
                            close()
                        }
                        drawPath(
                            path = pod,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFEF4444), Color(0xFF991B1B)),
                                startY = h * 0.28f,
                                endY = h * 0.80f,
                            ),
                        )
                        drawLine(
                            color = Color(0xFF22C55E),
                            start = Offset(w * 0.36f, h * 0.32f),
                            end = Offset(w * 0.26f, h * 0.18f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = Color(0xFFFDE047),
                            radius = 2.6.dp.toPx(),
                            center = Offset(w * 0.58f, h * 0.42f),
                        )
                    }
                    isResin -> {
                        val drop = Path().apply {
                            moveTo(w * 0.50f, h * 0.20f)
                            quadraticTo(w * 0.78f, h * 0.52f, w * 0.68f, h * 0.72f)
                            quadraticTo(w * 0.50f, h * 0.84f, w * 0.32f, h * 0.72f)
                            quadraticTo(w * 0.22f, h * 0.52f, w * 0.50f, h * 0.20f)
                            close()
                        }
                        drawPath(
                            path = drop,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFFDE047), Color(0xFFD97706)),
                                startY = h * 0.20f,
                                endY = h * 0.82f,
                            ),
                        )
                        drawOval(
                            color = Color.White.copy(alpha = 0.45f),
                            topLeft = Offset(w * 0.38f, h * 0.46f),
                            size = Size(w * 0.10f, h * 0.16f),
                        )
                    }
                    else -> {
                        // Back log
                        rotate(degrees = -16f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                            drawRoundRect(
                                color = Color(0xFF78350F),
                                topLeft = Offset(w * 0.16f, h * 0.38f),
                                size = Size(w * 0.68f, h * 0.21f),
                                cornerRadius = CornerRadius(h * 0.08f, h * 0.08f),
                            )
                            drawLine(
                                color = Color(0xFFB45309).copy(alpha = 0.7f),
                                start = Offset(w * 0.28f, h * 0.45f),
                                end = Offset(w * 0.72f, h * 0.45f),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                        // Front crossed log
                        rotate(degrees = 18f, pivot = Offset(w * 0.5f, h * 0.56f)) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFFB45309), Color(0xFF7C2D12)),
                                    startY = h * 0.44f,
                                    endY = h * 0.66f,
                                ),
                                topLeft = Offset(w * 0.16f, h * 0.44f),
                                size = Size(w * 0.68f, h * 0.22f),
                                cornerRadius = CornerRadius(h * 0.08f, h * 0.08f),
                            )
                            drawOval(
                                color = Color(0xFFFED7AA),
                                topLeft = Offset(w * 0.74f, h * 0.45f),
                                size = Size(w * 0.12f, h * 0.20f),
                            )
                            drawOval(
                                color = Color(0xFF92400E).copy(alpha = 0.65f),
                                topLeft = Offset(w * 0.77f, h * 0.49f),
                                size = Size(w * 0.06f, h * 0.12f),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                        if (highlightGlow) {
                            drawCircle(
                                color = Color(0xFFFDE68A),
                                radius = 3.dp.toPx(),
                                center = Offset(w * 0.50f, h * 0.26f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WaterCupPropArt(
    size: Dp = 54.dp,
    tiltDeg: Float = 0f,
    isPouring: Boolean = false,
    sloshPhase: Float = 0f,
    highlightThreat: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgAlpha = if (highlightThreat || isPouring) 0.24f else 0.11f
    val borderAlpha = if (highlightThreat || isPouring) 0.65f else 0.22f
    Box(
        modifier = modifier
            .size(size)
            .background(
                color = Color(0xFF38BDF8).copy(alpha = bgAlpha),
                shape = RoundedCornerShape(16.dp),
            )
            .border(
                width = 1.dp,
                color = Color(0xFF7DD3FC).copy(alpha = borderAlpha),
                shape = RoundedCornerShape(16.dp),
            )
            .semantics { contentDescription = "Arrastar copo de água para ameaçar ou molhar o fogo" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            rotate(degrees = tiltDeg, pivot = Offset(w / 2f, h / 2f)) {
                // Translucent glass silhouette
                val cupPath = Path().apply {
                    moveTo(w * 0.27f, h * 0.24f)
                    lineTo(w * 0.73f, h * 0.24f)
                    lineTo(w * 0.66f, h * 0.78f)
                    lineTo(w * 0.34f, h * 0.78f)
                    close()
                }
                val sloshY = sin(sloshPhase.toDouble()).toFloat() * h * 0.03f
                // Water fill inside glass
                val waterPath = Path().apply {
                    moveTo(w * 0.30f, h * 0.42f + sloshY)
                    quadraticTo(w * 0.50f, h * 0.38f - sloshY, w * 0.70f, h * 0.42f + sloshY)
                    lineTo(w * 0.65f, h * 0.76f)
                    lineTo(w * 0.35f, h * 0.76f)
                    close()
                }
                drawPath(
                    path = waterPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF38BDF8), Color(0xFF0284C7)),
                        startY = h * 0.38f,
                        endY = h * 0.76f,
                    ),
                )
                // Glass rim & outline
                drawPath(
                    path = cupPath,
                    color = Color(0xFFE0F2FE).copy(alpha = 0.85f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                )
                // Glass shine stripe
                drawLine(
                    color = Color.White.copy(alpha = 0.55f),
                    start = Offset(w * 0.35f, h * 0.31f),
                    end = Offset(w * 0.39f, h * 0.70f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // Falling pouring droplets when tilted near the flame!
            if (isPouring) {
                val dropColor = Color(0xFF60A5FA)
                drawCircle(color = dropColor, radius = 3.2.dp.toPx(), center = Offset(w * 0.24f, h * 0.78f))
                drawCircle(color = dropColor.copy(alpha = 0.8f), radius = 2.5.dp.toPx(), center = Offset(w * 0.19f, h * 0.90f))
                drawCircle(color = Color(0xFFBAE6FD), radius = 2.0.dp.toPx(), center = Offset(w * 0.29f, h * 0.88f))
            }
        }
    }
}

@Composable
fun FallingFuelArt(
    kind: FuelDropKind,
    rotationDeg: Float = 0f,
    isDragging: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val boxSize = when (kind) {
        FuelDropKind.PAPER -> 48.dp
        FuelDropKind.TWIG -> 50.dp
        FuelDropKind.LOG -> 52.dp
        FuelDropKind.CHARCOAL -> 52.dp
        FuelDropKind.RESIN_OIL -> 50.dp
        FuelDropKind.SUPER_COAL -> 56.dp
    }
    Box(
        modifier = modifier
            .size(boxSize)
            .semantics { contentDescription = "Arrastar ${kind.label} caindo para o fogo" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val glowAlpha = if (isDragging) 0.45f else 0.18f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        when (kind) {
                            FuelDropKind.PAPER -> Color(0xFFFDE68A).copy(alpha = glowAlpha)
                            FuelDropKind.TWIG -> Color(0xFFFDBA74).copy(alpha = glowAlpha)
                            FuelDropKind.LOG -> Color(0xFFFB923C).copy(alpha = glowAlpha + 0.08f)
                            FuelDropKind.CHARCOAL -> Color(0xFFFB923C).copy(alpha = glowAlpha + 0.10f)
                            FuelDropKind.RESIN_OIL -> Color(0xFFFDE047).copy(alpha = glowAlpha + 0.10f)
                            FuelDropKind.SUPER_COAL -> Color(0xFFEF4444).copy(alpha = glowAlpha + 0.14f)
                        },
                        Color.Transparent,
                    ),
                ),
                radius = w * 0.56f,
            )
            rotate(degrees = rotationDeg, pivot = Offset(w / 2f, h / 2f)) {
                when (kind) {
                    FuelDropKind.PAPER -> {
                        val sheet = Path().apply {
                            moveTo(w * 0.22f, h * 0.18f)
                            lineTo(w * 0.68f, h * 0.22f)
                            lineTo(w * 0.80f, h * 0.36f)
                            lineTo(w * 0.74f, h * 0.82f)
                            lineTo(w * 0.24f, h * 0.78f)
                            close()
                        }
                        drawPath(sheet, color = Color(0xFFF1F5F9))
                        drawPath(sheet, color = Color(0xFF94A3B8), style = Stroke(width = 1.2.dp.toPx()))
                        drawLine(Color(0xFFCBD5E1), Offset(w * 0.32f, h * 0.40f), Offset(w * 0.64f, h * 0.42f), 1.4.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(Color(0xFFCBD5E1), Offset(w * 0.31f, h * 0.54f), Offset(w * 0.58f, h * 0.56f), 1.4.dp.toPx(), cap = StrokeCap.Round)
                    }
                    FuelDropKind.TWIG -> {
                        drawLine(
                            color = Color(0xFF92400E),
                            start = Offset(w * 0.16f, h * 0.74f),
                            end = Offset(w * 0.82f, h * 0.28f),
                            strokeWidth = 5.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color(0xFFB45309),
                            start = Offset(w * 0.52f, h * 0.49f),
                            end = Offset(w * 0.42f, h * 0.24f),
                            strokeWidth = 3.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawOval(
                            color = Color(0xFF4ADE80).copy(alpha = 0.85f),
                            topLeft = Offset(w * 0.32f, h * 0.16f),
                            size = Size(w * 0.18f, h * 0.12f),
                        )
                    }
                    FuelDropKind.LOG -> {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFB45309), Color(0xFF78350F)),
                                startY = h * 0.34f,
                                endY = h * 0.68f,
                            ),
                            topLeft = Offset(w * 0.14f, h * 0.34f),
                            size = Size(w * 0.72f, h * 0.34f),
                            cornerRadius = CornerRadius(h * 0.12f, h * 0.12f),
                        )
                        drawOval(
                            color = Color(0xFFFED7AA),
                            topLeft = Offset(w * 0.74f, h * 0.35f),
                            size = Size(w * 0.14f, h * 0.32f),
                        )
                        drawOval(
                            color = Color(0xFF92400E).copy(alpha = 0.6f),
                            topLeft = Offset(w * 0.77f, h * 0.42f),
                            size = Size(w * 0.08f, h * 0.18f),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                    FuelDropKind.CHARCOAL, FuelDropKind.SUPER_COAL -> {
                        val isSuper = kind == FuelDropKind.SUPER_COAL
                        val chunk = Path().apply {
                            moveTo(w * 0.22f, h * 0.70f)
                            lineTo(w * 0.18f, h * 0.42f)
                            lineTo(w * 0.44f, h * 0.22f)
                            lineTo(w * 0.76f, h * 0.30f)
                            lineTo(w * 0.82f, h * 0.58f)
                            lineTo(w * 0.58f, h * 0.78f)
                            close()
                        }
                        drawPath(
                            path = chunk,
                            color = if (isSuper) Color(0xFF2B1118) else Color(0xFF1E293B),
                        )
                        drawLine(
                            color = if (isSuper) Color(0xFFFDE047) else Color(0xFFFB923C),
                            start = Offset(w * 0.34f, h * 0.58f),
                            end = Offset(w * 0.62f, h * 0.44f),
                            strokeWidth = (if (isSuper) 2.5f else 1.8f).dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    FuelDropKind.RESIN_OIL -> {
                        val drop = Path().apply {
                            moveTo(w * 0.50f, h * 0.18f)
                            quadraticTo(w * 0.78f, h * 0.52f, w * 0.68f, h * 0.74f)
                            quadraticTo(w * 0.50f, h * 0.84f, w * 0.32f, h * 0.74f)
                            quadraticTo(w * 0.22f, h * 0.52f, w * 0.50f, h * 0.18f)
                            close()
                        }
                        drawPath(
                            path = drop,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFFDE047), Color(0xFFD97706)),
                                startY = h * 0.18f,
                                endY = h * 0.82f,
                            ),
                        )
                    }
                }
            }
        }
    }
}
