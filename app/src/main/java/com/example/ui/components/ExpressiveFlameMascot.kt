package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.FlameMood
import com.example.data.model.VoicePhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class FlamePalette(
    val outer: Color,
    val mid: Color,
    val core: Color,
    val glow: Color,
    val spark: Color,
    val bgTint: Color,
)

fun flamePaletteForMood(mood: FlameMood): FlamePalette = when (mood) {
    FlameMood.HAPPY -> FlamePalette(
        outer = Color(0xFF15803D),
        mid = Color(0xFF4ADE80),
        core = Color(0xFFECFFE8),
        glow = Color(0xFF22C55E),
        spark = Color(0xFFBBF7D0),
        bgTint = Color(0xFF0D2819),
    )
    FlameMood.ANGRY -> FlamePalette(
        outer = Color(0xFF991B1B),
        mid = Color(0xFFFF453A),
        core = Color(0xFFFFE6D5),
        glow = Color(0xFFFF2D20),
        spark = Color(0xFFFFD60A),
        bgTint = Color(0xFF2E0D10),
    )
    FlameMood.SAD -> FlamePalette(
        outer = Color(0xFF1E3A8A),
        mid = Color(0xFF60A5FA),
        core = Color(0xFFDBEAFE),
        glow = Color(0xFF3B82F6),
        spark = Color(0xFF93C5FD),
        bgTint = Color(0xFF0B1930),
    )
    FlameMood.DISGUST -> FlamePalette(
        outer = Color(0xFF3F6212),
        mid = Color(0xFFA3E635),
        core = Color(0xFFF0FDF4),
        glow = Color(0xFF84CC16),
        spark = Color(0xFFD9F99D),
        bgTint = Color(0xFF1A220C),
    )
    FlameMood.NEUTRAL -> FlamePalette(
        outer = Color(0xFFEA580C),
        mid = Color(0xFFFF8A2B),
        core = Color(0xFFFFF2CE),
        glow = Color(0xFFFF6A1A),
        spark = Color(0xFFFDE68A),
        bgTint = Color(0xFF24140A),
    )
}

private data class SparkSeed(
    val angleRad: Float,
    val speed: Float,
    val radiusDp: Float,
    val swirl: Float,
)

@Composable
fun ExpressiveFlameMascot(
    phase: VoicePhase,
    mood: FlameMood,
    audioLevel: Float,
    flameEnergy: Float = 0.85f,
    fuelLevel: Float = 0.90f,
    glancingAtFuel: Boolean = false,
    sparkBurstToken: Int = 0,
    size: Dp = 300.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetPalette = remember(mood) { flamePaletteForMood(mood) }
    val outerColor by animateColorAsState(targetPalette.outer, tween(480), label = "flame_outer")
    val midColor by animateColorAsState(targetPalette.mid, tween(480), label = "flame_mid")
    val coreColor by animateColorAsState(targetPalette.core, tween(480), label = "flame_core")
    val glowColor by animateColorAsState(targetPalette.glow, tween(480), label = "flame_glow")
    val sparkColor by animateColorAsState(targetPalette.spark, tween(480), label = "flame_spark")

    val smoothFuel by animateFloatAsState(
        targetValue = fuelLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 480),
        label = "smooth_fuel",
    )
    // Combine emotional vitality with physical fuel level so dying fuel shrinks the fire
    val combinedEnergy = (flameEnergy * (0.48f + 0.52f * smoothFuel)).coerceIn(0.24f, 1.42f)
    val smoothEnergy by animateFloatAsState(
        targetValue = combinedEnergy,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 120f),
        label = "smooth_energy",
    )
    val fuelGlance by animateFloatAsState(
        targetValue = if (glancingAtFuel && phase == VoicePhase.IDLE) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "fuel_glance",
    )
    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 85),
        label = "smooth_audio",
    )

    // One-shot "lenha na fogueira" spark burst animation
    val burstProgress = remember { Animatable(1f) }
    LaunchedEffect(sparkBurstToken) {
        if (sparkBurstToken > 0) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(1f, animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing))
        }
    }
    val burstSeeds = remember {
        List(18) { i ->
            val spread = -PI * 0.92 + (PI * 0.84) * (i.toDouble() / 17.0)
            val jitter = ((i * 37) % 11 - 5) * 0.045
            SparkSeed(
                angleRad = (spread + jitter).toFloat(),
                speed = 0.62f + ((i * 29) % 10) * 0.055f,
                radiusDp = 2.0f + ((i * 13) % 5) * 0.75f,
                swirl = ((i % 2) * 2 - 1) * (0.04f + ((i * 17) % 5) * 0.015f),
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "flame_anim")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    phase == VoicePhase.SPEAKING -> 980
                    phase == VoicePhase.LISTENING -> 1300
                    mood == FlameMood.SAD -> 2900
                    else -> 2100
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flicker",
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.955f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    val blinkCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "blink",
    )
    val emberPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ember",
    )

    val isBlinking = blinkCycle > 0.94f
    val description = when (phase) {
        VoicePhase.IDLE -> "Tocar no fogo para começar a falar"
        VoicePhase.LISTENING -> "Ouvindo sua voz. Tocar no fogo para enviar"
        VoicePhase.THINKING -> "Chispa está pensando"
        VoicePhase.SPEAKING -> "Chispa está falando. Tocar no fogo para interromper"
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val floorY = h * 0.84f

            // Map vitality (0.28..1.42) to visual presence (0.58..1.16)
            val vitalityScale = (0.48f + smoothEnergy * 0.48f).coerceIn(0.56f, 1.18f)
            val brightness = (0.52f + smoothEnergy * 0.42f).coerceIn(0.46f, 1.0f)

            val energy = when (phase) {
                VoicePhase.SPEAKING -> (0.55f + smoothAudio * 0.45f) * brightness
                VoicePhase.LISTENING -> (0.35f + smoothAudio * 0.65f) * brightness
                VoicePhase.THINKING -> 0.25f * brightness
                VoicePhase.IDLE -> 0.12f * brightness
            }

            // Slight joyful bounce on HAPPY, subtle droop on SAD
            val hopY = if (mood == FlameMood.HAPPY && phase == VoicePhase.SPEAKING) {
                -abs(sin(flicker.toDouble())).toFloat() * h * 0.025f
            } else {
                0f
            }

            val scale = vitalityScale * (breathe + smoothAudio * 0.085f)
            val anxiousTremor = if (smoothFuel < 0.22f && phase == VoicePhase.IDLE) {
                sin((flicker * 7.5f).toDouble()).toFloat() * w * 0.008f
            } else {
                0f
            }
            val sway = sin(flicker.toDouble()).toFloat() * (0.038f + energy * 0.042f) * w * vitalityScale + anxiousTremor
            val secondaryWave = sin((flicker * 2.1f + 0.7f).toDouble()).toFloat() * w * 0.022f * vitalityScale
            val tipDrop = if (mood == FlameMood.SAD || smoothFuel < 0.24f) h * 0.07f * (1.1f - smoothEnergy * 0.3f) else 0f
            val tipBoost = if (mood == FlameMood.ANGRY) -h * 0.05f * smoothEnergy else 0f

            // Anchor bottom near the floor so shrinking feels like the flame dying down toward the coals
            val outerBottom = floorY - h * 0.04f + hopY
            val baseCy = outerBottom - h * 0.25f * scale

            // 1. Subtle ground light reflection pool on the dark stage floor
            val reflectW = w * (0.52f + smoothEnergy * 0.22f) * (1f + smoothAudio * 0.12f)
            val reflectH = h * (0.095f + smoothEnergy * 0.03f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = (0.34f * brightness).coerceAtMost(0.42f)),
                        outerColor.copy(alpha = 0.12f * brightness),
                        Color.Transparent,
                    ),
                    center = Offset(cx, floorY),
                    radius = reflectW / 2f,
                ),
                topLeft = Offset(cx - reflectW / 2f, floorY - reflectH / 2f),
                size = Size(reflectW, reflectH),
            )

            // 2. Subtle WebGL-style additive atmospheric bloom halo
            val haloRadius = (w * 0.44f) * vitalityScale * (1f + smoothAudio * 0.12f + (breathe - 1f) * 0.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.36f * brightness + energy * 0.14f),
                        outerColor.copy(alpha = 0.14f * brightness),
                        Color.Transparent,
                    ),
                    center = Offset(cx, baseCy),
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = Offset(cx, baseCy),
                blendMode = BlendMode.Screen,
            )

            // 3. Soft pulsing sound ring while listening / speaking
            if (phase == VoicePhase.LISTENING || phase == VoicePhase.SPEAKING) {
                val ringR = w * (0.33f * vitalityScale + smoothAudio * 0.08f)
                drawCircle(
                    color = midColor.copy(alpha = (0.20f + smoothAudio * 0.36f) * brightness),
                    radius = ringR,
                    center = Offset(cx, baseCy),
                    style = Stroke(width = (2.dp.toPx() + smoothAudio * 2.dp.toPx())),
                )
            }

            // 4. Rising ambient firewood embers (sparse when dying down, rich when booming!)
            drawAmbientEmbers(
                cx = cx,
                cy = baseCy,
                radius = w * 0.34f * vitalityScale,
                phase = emberPhase,
                color = sparkColor,
                vitality = smoothEnergy,
                mood = mood,
            )

            // 5. Layered organic flame tongues
            val outerHalfW = w * 0.275f * scale
            val outerTop = outerBottom - h * 0.64f * scale + tipDrop + tipBoost

            // Background side lick (left & right organic wisps)
            if (smoothEnergy > 0.55f) {
                val wispAlpha = ((smoothEnergy - 0.50f) * 0.65f).coerceIn(0f, 0.55f)
                val leftWisp = buildFlamePath(
                    cx = cx - outerHalfW * 0.52f,
                    bottomY = outerBottom - h * 0.05f,
                    topY = outerTop + h * 0.22f - smoothAudio * h * 0.04f,
                    halfWidth = outerHalfW * 0.42f,
                    sway = sway * 0.8f - w * 0.03f,
                    secondaryFlicker = -secondaryWave,
                    spiky = mood == FlameMood.ANGRY,
                    droopy = mood == FlameMood.SAD,
                )
                val rightWisp = buildFlamePath(
                    cx = cx + outerHalfW * 0.52f,
                    bottomY = outerBottom - h * 0.06f,
                    topY = outerTop + h * 0.26f - smoothAudio * h * 0.04f,
                    halfWidth = outerHalfW * 0.38f,
                    sway = sway * 0.65f + w * 0.03f,
                    secondaryFlicker = secondaryWave,
                    spiky = mood == FlameMood.ANGRY,
                    droopy = mood == FlameMood.SAD,
                )
                drawPath(leftWisp, color = outerColor.copy(alpha = wispAlpha), blendMode = BlendMode.Screen)
                drawPath(rightWisp, color = midColor.copy(alpha = wispAlpha * 0.85f), blendMode = BlendMode.Screen)
            }

            // Main outer flame silhouette
            val outerPath = buildFlamePath(
                cx = cx,
                bottomY = outerBottom,
                topY = outerTop,
                halfWidth = outerHalfW,
                sway = sway,
                secondaryFlicker = secondaryWave,
                spiky = mood == FlameMood.ANGRY,
                droopy = mood == FlameMood.SAD,
            )
            drawPath(
                path = outerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(midColor.copy(alpha = brightness), outerColor.copy(alpha = brightness.coerceAtLeast(0.6f))),
                    startY = outerTop,
                    endY = outerBottom,
                ),
            )

            // Mid glowing body
            val midPath = buildFlamePath(
                cx = cx,
                bottomY = outerBottom - h * 0.02f,
                topY = outerTop + h * 0.14f * scale,
                halfWidth = outerHalfW * 0.78f,
                sway = sway * 0.7f,
                secondaryFlicker = secondaryWave * 0.8f,
                spiky = mood == FlameMood.ANGRY,
                droopy = mood == FlameMood.SAD,
            )
            drawPath(
                path = midPath,
                brush = Brush.verticalGradient(
                    colors = listOf(coreColor.copy(alpha = 0.90f * brightness), midColor.copy(alpha = 0.95f * brightness)),
                    startY = outerTop + h * 0.12f * scale,
                    endY = outerBottom,
                ),
            )

            // Subsurface incandescent core behind face
            val coreCy = outerBottom - h * 0.21f * scale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.92f * brightness),
                        midColor.copy(alpha = 0.20f * brightness),
                        Color.Transparent,
                    ),
                    center = Offset(cx, coreCy),
                    radius = outerHalfW * 0.85f,
                ),
                radius = outerHalfW * 0.85f,
                center = Offset(cx, coreCy),
            )

            // 6. One-shot firewood spark burst ("faíscas de lenha") when flame grows!
            val bp = burstProgress.value
            if (bp < 0.99f) {
                val fade = (1f - bp) * (1f - bp * 0.35f)
                burstSeeds.forEach { seed ->
                    val dist = w * 0.44f * seed.speed * bp
                    val sx = cx + cos(seed.angleRad.toDouble()).toFloat() * dist + sin((bp * 8f).toDouble()).toFloat() * w * seed.swirl
                    val sy = coreCy + sin(seed.angleRad.toDouble()).toFloat() * dist - h * 0.08f * bp + h * 0.09f * bp * bp
                    drawCircle(
                        color = sparkColor.copy(alpha = fade),
                        radius = seed.radiusDp.dp.toPx() * (0.4f + 0.8f * (1f - bp)),
                        center = Offset(sx, sy),
                        blendMode = BlendMode.Screen,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = fade * 0.8f),
                        radius = (seed.radiusDp * 0.42f).dp.toPx() * (1f - bp * 0.5f),
                        center = Offset(sx, sy),
                    )
                }
            }

            // 7. Expressive face inside the flame
            drawFlameFace(
                cx = cx + anxiousTremor,
                faceCy = coreCy + h * 0.015f,
                faceW = outerHalfW * 1.15f,
                mood = mood,
                phase = phase,
                audio = smoothAudio,
                flameEnergy = smoothEnergy,
                fuelLevel = smoothFuel,
                fuelGlance = fuelGlance,
                blink = isBlinking,
                thinkLookX = if (phase == VoicePhase.THINKING) sin(flicker.toDouble()).toFloat() * 0.07f else 0f,
                glowColor = glowColor,
            )
        }
    }
}

private fun buildFlamePath(
    cx: Float,
    bottomY: Float,
    topY: Float,
    halfWidth: Float,
    sway: Float,
    secondaryFlicker: Float,
    spiky: Boolean,
    droopy: Boolean,
): Path {
    val h = bottomY - topY
    val sideLick = if (spiky) halfWidth * 0.28f else halfWidth * 0.07f
    val tipX = cx + sway + (if (droopy) halfWidth * 0.28f else 0f)
    return Path().apply {
        moveTo(cx, bottomY)
        cubicTo(
            cx - halfWidth * 1.06f, bottomY - h * 0.04f,
            cx - halfWidth * 1.18f, bottomY - h * 0.40f,
            cx - halfWidth * 0.52f - sideLick, bottomY - h * 0.65f + secondaryFlicker,
        )
        cubicTo(
            cx - halfWidth * 0.22f, bottomY - h * 0.80f,
            tipX - halfWidth * 0.28f, topY + h * 0.11f,
            tipX, topY,
        )
        cubicTo(
            tipX + halfWidth * 0.22f, topY + h * 0.13f,
            cx + halfWidth * 0.36f + sideLick, bottomY - h * 0.72f - secondaryFlicker,
            cx + halfWidth * 0.62f, bottomY - h * 0.54f,
        )
        cubicTo(
            cx + halfWidth * 1.18f, bottomY - h * 0.32f,
            cx + halfWidth * 1.04f, bottomY - h * 0.04f,
            cx, bottomY,
        )
        close()
    }
}

private fun DrawScope.drawAmbientEmbers(
    cx: Float,
    cy: Float,
    radius: Float,
    phase: Float,
    color: Color,
    vitality: Float,
    mood: FlameMood,
) {
    val allOffsets = listOf(
        Triple(-0.76f, 0.00f, 3.8f),
        Triple(0.72f, 0.20f, 3.2f),
        Triple(-0.46f, 0.42f, 2.8f),
        Triple(0.48f, 0.62f, 3.6f),
        Triple(0.14f, 0.35f, 2.4f),
        Triple(-0.22f, 0.78f, 2.6f),
        Triple(0.60f, 0.86f, 2.2f),
        Triple(-0.62f, 0.55f, 2.9f),
    )
    // Fewer sparks when discouraged/dying, full campfire sparkle when energized
    val activeCount = when {
        vitality < 0.48f || mood == FlameMood.SAD -> 2
        vitality < 0.78f -> 4
        vitality < 1.08f -> 6
        else -> allOffsets.size
    }
    val alphaScale = (vitality * 0.8f).coerceIn(0.22f, 0.95f)
    allOffsets.take(activeCount).forEach { (xNorm, startOffset, dotSize) ->
        val t = (phase + startOffset) % 1f
        val ex = cx + xNorm * radius + sin((t * 2f * PI + startOffset * 6f).toDouble()).toFloat() * 14f
        val ey = cy - radius * 0.08f - t * radius * 1.15f
        val alpha = sin((t * PI).toDouble()).toFloat().coerceIn(0f, 1f) * alphaScale
        val r = dotSize.dp.toPx() * (0.45f + 0.55f * (1f - t))
        drawCircle(color = color.copy(alpha = alpha), radius = r, center = Offset(ex, ey), blendMode = BlendMode.Screen)
        drawCircle(color = Color.White.copy(alpha = alpha * 0.7f), radius = r * 0.42f, center = Offset(ex, ey))
    }
}

private fun DrawScope.drawFlameFace(
    cx: Float,
    faceCy: Float,
    faceW: Float,
    mood: FlameMood,
    phase: VoicePhase,
    audio: Float,
    flameEnergy: Float,
    fuelLevel: Float,
    fuelGlance: Float,
    blink: Boolean,
    thinkLookX: Float,
    glowColor: Color,
) {
    val ink = Color(0xFF1A1210)
    val eyeOffsetX = faceW * 0.29f
    val eyeY = faceCy - faceW * 0.11f
    val eyeW = faceW * 0.205f
    val showAnxiousFuelLook = fuelGlance > 0.35f && phase == VoicePhase.IDLE
    val eyeH = when {
        blink && (mood != FlameMood.HAPPY || showAnxiousFuelLook) -> faceW * 0.04f
        showAnxiousFuelLook -> faceW * 0.22f
        mood == FlameMood.SAD -> faceW * 0.21f
        phase == VoicePhase.LISTENING -> faceW * 0.28f
        else -> faceW * 0.245f
    }
    val lookX = thinkLookX * faceW
    val lookY = when {
        fuelGlance > 0.05f -> faceW * 0.15f * fuelGlance
        phase == VoicePhase.THINKING -> -faceW * 0.04f
        mood == FlameMood.SAD -> faceW * 0.04f
        else -> 0f
    }

    // Rosy warm cheeks on HAPPY (hidden when anxiously glancing at dying fuel)
    if (mood == FlameMood.HAPPY && !showAnxiousFuelLook) {
        val cheekColor = Color(0xFFFF8BA7).copy(alpha = 0.52f)
        drawOval(
            color = cheekColor,
            topLeft = Offset(cx - eyeOffsetX - eyeW * 0.85f, eyeY + faceW * 0.14f),
            size = Size(eyeW * 0.98f, eyeW * 0.52f),
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(cx + eyeOffsetX - eyeW * 0.12f, eyeY + faceW * 0.14f),
            size = Size(eyeW * 0.98f, eyeW * 0.52f),
        )
    }

    when {
        mood == FlameMood.HAPPY && !showAnxiousFuelLook -> {
            val arcStroke = Stroke(width = (faceW * 0.075f).coerceAtLeast(3.5f), cap = StrokeCap.Round)
            listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { ex ->
                val arcPath = Path().apply {
                    moveTo(ex - eyeW * 0.58f, eyeY + eyeW * 0.16f)
                    quadraticTo(ex, eyeY - eyeW * 0.50f, ex + eyeW * 0.58f, eyeY + eyeW * 0.16f)
                }
                drawPath(arcPath, color = ink, style = arcStroke)
            }
        }

        mood == FlameMood.DISGUST && !showAnxiousFuelLook -> {
            val strokeW = (faceW * 0.07f).coerceAtLeast(3.5f)
            val leftEx = cx - eyeOffsetX
            val squint = Path().apply {
                moveTo(leftEx - eyeW * 0.55f, eyeY - eyeW * 0.25f)
                lineTo(leftEx + eyeW * 0.42f, eyeY + eyeW * 0.02f)
                lineTo(leftEx - eyeW * 0.55f, eyeY + eyeW * 0.28f)
            }
            drawPath(squint, color = ink, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))

            val rightEx = cx + eyeOffsetX
            drawOval(
                color = ink,
                topLeft = Offset(rightEx - eyeW * 0.48f, eyeY - eyeW * 0.20f),
                size = Size(eyeW * 0.96f, eyeW * 0.52f),
            )
            drawCircle(
                color = Color.White,
                radius = eyeW * 0.14f,
                center = Offset(rightEx + eyeW * 0.12f, eyeY - eyeW * 0.04f),
            )
            drawLine(
                color = ink,
                start = Offset(leftEx - eyeW * 0.65f, eyeY - eyeW * 0.48f),
                end = Offset(leftEx + eyeW * 0.55f, eyeY - eyeW * 0.22f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = ink,
                start = Offset(rightEx - eyeW * 0.50f, eyeY - eyeW * 0.58f),
                end = Offset(rightEx + eyeW * 0.65f, eyeY - eyeW * 0.36f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }

        else -> {
            listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { ex ->
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(ex - eyeW / 2f + lookX, eyeY - eyeH / 2f + lookY),
                    size = Size(eyeW, eyeH),
                    cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f),
                )
                if (!blink) {
                    drawCircle(
                        color = Color.White,
                        radius = eyeW * if (mood == FlameMood.ANGRY && flameEnergy > 1.05f) 0.25f else 0.21f,
                        center = Offset(ex - eyeW * 0.14f + lookX, eyeY - eyeH * 0.18f + lookY),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.72f),
                        radius = eyeW * 0.10f,
                        center = Offset(ex + eyeW * 0.18f + lookX, eyeY + eyeH * 0.18f + lookY),
                    )
                }
            }

            val browStroke = (faceW * 0.072f).coerceAtLeast(3.5f)
            when {
                showAnxiousFuelLook -> {
                    // Worried, pleading eyebrows tilted upward in the center while peeking at the fuel bar
                    drawLine(
                        color = ink,
                        start = Offset(cx - eyeOffsetX - eyeW * 0.60f, eyeY - eyeH * 0.42f + lookY * 0.35f),
                        end = Offset(cx - eyeOffsetX + eyeW * 0.56f, eyeY - eyeH * 0.88f + lookY * 0.35f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(cx + eyeOffsetX - eyeW * 0.56f, eyeY - eyeH * 0.88f + lookY * 0.35f),
                        end = Offset(cx + eyeOffsetX + eyeW * 0.60f, eyeY - eyeH * 0.42f + lookY * 0.35f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    // Anxious little sweat drop when fuel is running dangerously low
                    if (fuelLevel < 0.34f) {
                        val dropX = cx + eyeOffsetX + eyeW * 0.72f
                        val dropY = eyeY - eyeH * 0.25f
                        val drop = Path().apply {
                            moveTo(dropX, dropY - faceW * 0.09f)
                            quadraticTo(dropX + faceW * 0.06f, dropY + faceW * 0.04f, dropX, dropY + faceW * 0.07f)
                            quadraticTo(dropX - faceW * 0.06f, dropY + faceW * 0.04f, dropX, dropY - faceW * 0.09f)
                            close()
                        }
                        drawPath(drop, color = Color(0xFF93C5FD).copy(alpha = fuelGlance.coerceIn(0.4f, 0.95f)))
                    }
                }
                mood == FlameMood.ANGRY -> {
                    // Fierce yet cheeky confident V-brows
                    drawLine(
                        color = ink,
                        start = Offset(cx - eyeOffsetX - eyeW * 0.64f, eyeY - eyeH * 0.80f),
                        end = Offset(cx - eyeOffsetX + eyeW * 0.62f, eyeY - eyeH * 0.34f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(cx + eyeOffsetX - eyeW * 0.62f, eyeY - eyeH * 0.34f),
                        end = Offset(cx + eyeOffsetX + eyeW * 0.64f, eyeY - eyeH * 0.80f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                }
                mood == FlameMood.SAD -> {
                    drawLine(
                        color = ink,
                        start = Offset(cx - eyeOffsetX - eyeW * 0.62f, eyeY - eyeH * 0.38f),
                        end = Offset(cx - eyeOffsetX + eyeW * 0.56f, eyeY - eyeH * 0.86f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(cx + eyeOffsetX - eyeW * 0.56f, eyeY - eyeH * 0.86f),
                        end = Offset(cx + eyeOffsetX + eyeW * 0.62f, eyeY - eyeH * 0.38f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    val tearX = cx - eyeOffsetX - eyeW * 0.24f
                    val tearY = eyeY + eyeH * 0.72f
                    val tear = Path().apply {
                        moveTo(tearX, tearY - faceW * 0.08f)
                        quadraticTo(tearX + faceW * 0.055f, tearY + faceW * 0.04f, tearX, tearY + faceW * 0.065f)
                        quadraticTo(tearX - faceW * 0.055f, tearY + faceW * 0.04f, tearX, tearY - faceW * 0.08f)
                        close()
                    }
                    drawPath(tear, color = Color(0xFFBAE6FD))
                }
                else -> Unit
            }
        }
    }

    // Mouth per mood & speaking state
    val mouthY = faceCy + faceW * 0.24f
    val mouthW = faceW * 0.36f
    val mouthStroke = Stroke(width = (faceW * 0.064f).coerceAtLeast(3.2f), cap = StrokeCap.Round)
    val speakOpen = if (phase == VoicePhase.SPEAKING) (0.35f + abs(audio) * 0.65f) else 0f

    when {
        showAnxiousFuelLook -> {
            // Worried small anxious "o" mouth while peeking down at dying fuel
            val wobble = Path().apply {
                moveTo(cx - mouthW * 0.36f, mouthY + faceW * 0.04f)
                quadraticTo(cx - mouthW * 0.16f, mouthY - faceW * 0.05f, cx, mouthY + faceW * 0.03f)
                quadraticTo(cx + mouthW * 0.16f, mouthY + faceW * 0.10f, cx + mouthW * 0.36f, mouthY + faceW * 0.02f)
            }
            drawPath(wobble, color = ink, style = mouthStroke)
        }
        phase == VoicePhase.SPEAKING && speakOpen > 0.25f && mood != FlameMood.DISGUST -> {
            val openH = faceW * (0.10f + speakOpen * 0.16f)
            drawRoundRect(
                color = ink,
                topLeft = Offset(cx - mouthW * 0.42f, mouthY - openH * 0.35f),
                size = Size(mouthW * 0.84f, openH),
                cornerRadius = CornerRadius(openH * 0.5f, openH * 0.5f),
            )
            drawOval(
                color = if (mood == FlameMood.ANGRY) Color(0xFFFF9B85) else glowColor.copy(alpha = 0.85f),
                topLeft = Offset(cx - mouthW * 0.24f, mouthY + openH * 0.18f),
                size = Size(mouthW * 0.48f, openH * 0.32f),
            )
        }
        mood == FlameMood.HAPPY -> {
            val grin = Path().apply {
                moveTo(cx - mouthW * 0.62f, mouthY - faceW * 0.03f)
                quadraticTo(cx, mouthY + faceW * 0.30f, cx + mouthW * 0.62f, mouthY - faceW * 0.03f)
                close()
            }
            drawPath(grin, color = ink)
            drawOval(
                color = Color(0xFFFF8BA7),
                topLeft = Offset(cx - mouthW * 0.25f, mouthY + faceW * 0.05f),
                size = Size(mouthW * 0.50f, faceW * 0.10f),
            )
        }
        mood == FlameMood.ANGRY -> {
            // Cheeky, confident smirk-laugh when fierce/high-energy (like playfully roasting the learner!)
            if (flameEnergy >= 0.92f) {
                val smirk = Path().apply {
                    moveTo(cx - mouthW * 0.48f, mouthY + faceW * 0.06f)
                    quadraticTo(cx + mouthW * 0.08f, mouthY + faceW * 0.14f, cx + mouthW * 0.54f, mouthY - faceW * 0.10f)
                }
                drawPath(smirk, color = ink, style = mouthStroke)
            } else {
                val scowl = Path().apply {
                    moveTo(cx - mouthW * 0.48f, mouthY + faceW * 0.08f)
                    quadraticTo(cx, mouthY - faceW * 0.14f, cx + mouthW * 0.48f, mouthY + faceW * 0.08f)
                }
                drawPath(scowl, color = ink, style = mouthStroke)
            }
        }
        mood == FlameMood.SAD -> {
            val frown = Path().apply {
                moveTo(cx - mouthW * 0.44f, mouthY + faceW * 0.11f)
                quadraticTo(cx, mouthY - faceW * 0.12f, cx + mouthW * 0.44f, mouthY + faceW * 0.11f)
            }
            drawPath(frown, color = ink, style = mouthStroke)
        }
        mood == FlameMood.DISGUST -> {
            val grimace = Path().apply {
                moveTo(cx - mouthW * 0.56f, mouthY + faceW * 0.04f)
                quadraticTo(cx - mouthW * 0.28f, mouthY - faceW * 0.12f, cx, mouthY + faceW * 0.02f)
                quadraticTo(cx + mouthW * 0.28f, mouthY + faceW * 0.16f, cx + mouthW * 0.56f, mouthY - faceW * 0.04f)
            }
            drawPath(grimace, color = ink, style = mouthStroke)
        }
        phase == VoicePhase.THINKING -> {
            drawCircle(
                color = ink,
                radius = faceW * 0.065f,
                center = Offset(cx + faceW * 0.05f, mouthY),
            )
        }
        else -> {
            val smile = Path().apply {
                moveTo(cx - mouthW * 0.42f, mouthY - faceW * 0.02f)
                quadraticTo(cx, mouthY + faceW * 0.15f, cx + mouthW * 0.42f, mouthY - faceW * 0.02f)
            }
            drawPath(smile, color = ink, style = mouthStroke)
        }
    }
}
