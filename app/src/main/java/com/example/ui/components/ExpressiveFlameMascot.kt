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
import com.example.data.model.CharacterEyeStyle
import com.example.data.model.FlameMood
import com.example.data.model.TutorCharacterSpec
import com.example.data.model.VoicePhase
import com.example.data.model.WaterThreatMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class FlameCharacterVariant {
    PRIMARY,
    PARTNER,
}

data class FlamePalette(
    val outer: Color,
    val mid: Color,
    val core: Color,
    val glow: Color,
    val spark: Color,
    val bgTint: Color,
)

fun flamePaletteForCharacter(spec: TutorCharacterSpec): FlamePalette = FlamePalette(
    outer = Color(spec.outerColorHex),
    mid = Color(spec.midColorHex),
    core = Color(spec.coreColorHex),
    glow = Color(spec.glowColorHex),
    spark = Color(spec.sparkColorHex),
    bgTint = Color(spec.bgTintHex),
)

fun flamePaletteForMood(
    mood: FlameMood,
    variant: FlameCharacterVariant = FlameCharacterVariant.PRIMARY,
): FlamePalette = if (variant == FlameCharacterVariant.PARTNER) {
    partnerFlamePaletteForMood(mood)
} else when (mood) {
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
    FlameMood.CURIOUS -> FlamePalette(
        outer = Color(0xFF0E7490),
        mid = Color(0xFF22D3EE),
        core = Color(0xFFECFEFF),
        glow = Color(0xFF06B6D4),
        spark = Color(0xFFA5F3FC),
        bgTint = Color(0xFF09222C),
    )
    FlameMood.CUTE -> FlamePalette(
        outer = Color(0xFFBE185D),
        mid = Color(0xFFFF7EB6),
        core = Color(0xFFFFF1F6),
        glow = Color(0xFFEC4899),
        spark = Color(0xFFFBCFE8),
        bgTint = Color(0xFF291020),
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

fun partnerFlamePaletteForMood(mood: FlameMood): FlamePalette = when (mood) {
    FlameMood.HAPPY -> FlamePalette(
        outer = Color(0xFF115E59),
        mid = Color(0xFF2DD4BF),
        core = Color(0xFFCCFBF1),
        glow = Color(0xFF14B8A6),
        spark = Color(0xFFE879F9),
        bgTint = Color(0xFF0A2426),
    )
    FlameMood.ANGRY -> FlamePalette(
        outer = Color(0xFF581C87),
        mid = Color(0xFFD946EF),
        core = Color(0xFFFFE8FA),
        glow = Color(0xFFC026D3),
        spark = Color(0xFFFDE047),
        bgTint = Color(0xFF240B2D),
    )
    FlameMood.SAD -> FlamePalette(
        outer = Color(0xFF1E1B4B),
        mid = Color(0xFF6366F1),
        core = Color(0xFFE0E7FF),
        glow = Color(0xFF4F46E5),
        spark = Color(0xFFA5B4FC),
        bgTint = Color(0xFF100E2A),
    )
    FlameMood.DISGUST -> FlamePalette(
        outer = Color(0xFF4A044E),
        mid = Color(0xFFA855F7),
        core = Color(0xFFFAF5FF),
        glow = Color(0xFF9333EA),
        spark = Color(0xFFBEF264),
        bgTint = Color(0xFF1E0A24),
    )
    FlameMood.CURIOUS -> FlamePalette(
        outer = Color(0xFF312E81),
        mid = Color(0xFF818CF8),
        core = Color(0xFFEEF2FF),
        glow = Color(0xFF6366F1),
        spark = Color(0xFFC4B5FD),
        bgTint = Color(0xFF141330),
    )
    FlameMood.CUTE -> FlamePalette(
        outer = Color(0xFF701A75),
        mid = Color(0xFFE879F9),
        core = Color(0xFFFDF4FF),
        glow = Color(0xFFD946EF),
        spark = Color(0xFFF5D0FE),
        bgTint = Color(0xFF280D2B),
    )
    FlameMood.NEUTRAL -> FlamePalette(
        outer = Color(0xFF3B0764),
        mid = Color(0xFF9333EA),
        core = Color(0xFFF3E8FF),
        glow = Color(0xFFA855F7),
        spark = Color(0xFFF0ABFC),
        bgTint = Color(0xFF1B0A2B),
    )
}

private data class SparkSeed(
    val angleRad: Float,
    val speed: Float,
    val radiusDp: Float,
    val swirl: Float,
)

private val EMBER_OFFSETS = listOf(
    Triple(-0.76f, 0.00f, 3.8f),
    Triple(0.72f, 0.20f, 3.2f),
    Triple(-0.46f, 0.42f, 2.8f),
    Triple(0.48f, 0.62f, 3.6f),
    Triple(0.14f, 0.35f, 2.4f),
    Triple(-0.22f, 0.78f, 2.6f),
    Triple(0.60f, 0.86f, 2.2f),
    Triple(-0.62f, 0.55f, 2.9f),
)

private class FlamePathScratch {
    val leftWisp = Path()
    val rightWisp = Path()
    val outer = Path()
    val mid = Path()
    val eye = Path()
    val brow = Path()
    val tear = Path()
    val mouth = Path()
}

@Composable
fun ExpressiveFlameMascot(
    phase: VoicePhase,
    mood: FlameMood,
    audioLevel: Float,
    flameEnergy: Float = 0.85f,
    fuelLevel: Float = 0.90f,
    glancingAtFuel: Boolean = false,
    sparkBurstToken: Int = 0,
    splashEffectToken: Int = 0,
    waterThreatMode: WaterThreatMode = WaterThreatMode.NONE,
    woodHoverActive: Boolean = false,
    dragTargetOffset: Offset? = null,
    size: Dp = 300.dp,
    variant: FlameCharacterVariant = FlameCharacterVariant.PRIMARY,
    isAngryHappy: Boolean = false,
    customPalette: FlamePalette? = null,
    customEyeStyle: CharacterEyeStyle? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveMood = when {
        waterThreatMode == WaterThreatMode.SCARED -> FlameMood.CUTE
        waterThreatMode == WaterThreatMode.DEFIANT -> FlameMood.ANGRY
        woodHoverActive -> FlameMood.HAPPY
        else -> mood
    }
    val targetPalette = remember(effectiveMood, variant, customPalette) {
        customPalette ?: flamePaletteForMood(effectiveMood, variant)
    }
    val outerColor by animateColorAsState(targetPalette.outer, tween(420), label = "flame_outer")
    val midColor by animateColorAsState(targetPalette.mid, tween(420), label = "flame_mid")
    val coreColor by animateColorAsState(targetPalette.core, tween(420), label = "flame_core")
    val glowColor by animateColorAsState(targetPalette.glow, tween(420), label = "flame_glow")
    val sparkColor by animateColorAsState(targetPalette.spark, tween(420), label = "flame_spark")

    val smoothFuel by animateFloatAsState(
        targetValue = fuelLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 480),
        label = "smooth_fuel",
    )
    // Combine emotional vitality with physical fuel level so dying fuel shrinks the fire
    val threatEnergyBoost = when (waterThreatMode) {
        WaterThreatMode.SCARED -> 0.88f
        WaterThreatMode.DEFIANT -> 1.12f
        WaterThreatMode.NONE -> if (woodHoverActive) 1.10f else 1.0f
    }
    val combinedEnergy = (flameEnergy * (0.48f + 0.52f * smoothFuel) * threatEnergyBoost).coerceIn(0.24f, 1.45f)
    val smoothEnergy by animateFloatAsState(
        targetValue = combinedEnergy,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 120f),
        label = "smooth_energy",
    )
    val fuelGlance by animateFloatAsState(
        targetValue = if (glancingAtFuel && phase == VoicePhase.IDLE && waterThreatMode == WaterThreatMode.NONE && !woodHoverActive) 1f else 0f,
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
    // One-shot water splash + white steam sizzle cloud
    val splashProgress = remember { Animatable(1f) }
    LaunchedEffect(splashEffectToken) {
        if (splashEffectToken > 0) {
            splashProgress.snapTo(0f)
            splashProgress.animateTo(1f, animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing))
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
    val pathScratch = remember { FlamePathScratch() }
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

            // Slight joyful bounce on HAPPY/CUTE, eager lean toward wood, flinch away from water!
            val hopY = when {
                (effectiveMood == FlameMood.HAPPY && phase == VoicePhase.SPEAKING) || woodHoverActive ->
                    -abs(sin(flicker.toDouble())).toFloat() * h * 0.028f
                effectiveMood == FlameMood.CUTE ->
                    -abs(sin((flicker * 1.4f).toDouble())).toFloat() * h * 0.016f
                else -> 0f
            }
            val leanX = when {
                waterThreatMode == WaterThreatMode.SCARED && dragTargetOffset != null ->
                    -dragTargetOffset.x * w * 0.055f
                woodHoverActive && dragTargetOffset != null ->
                    dragTargetOffset.x * w * 0.045f
                effectiveMood == FlameMood.CURIOUS -> w * 0.032f
                effectiveMood == FlameMood.DISGUST -> -w * 0.028f
                else -> 0f
            }
            val sp = splashProgress.value
            val splashShake = if (sp < 0.72f) {
                sin((sp * 38f).toDouble()).toFloat() * w * 0.032f * (1f - sp)
            } else {
                0f
            }

            val scale = vitalityScale * (breathe + smoothAudio * 0.085f) * (if (sp < 0.45f) 0.88f + 0.12f * (sp / 0.45f) else 1f)
            val anxiousTremor = when {
                waterThreatMode == WaterThreatMode.SCARED -> sin((flicker * 9.5f).toDouble()).toFloat() * w * 0.013f
                smoothFuel < 0.22f && phase == VoicePhase.IDLE -> sin((flicker * 7.5f).toDouble()).toFloat() * w * 0.008f
                else -> 0f
            }
            val sway = sin(flicker.toDouble()).toFloat() * (0.038f + energy * 0.042f) * w * vitalityScale + anxiousTremor + leanX
            val secondaryWave = sin((flicker * 2.1f + 0.7f).toDouble()).toFloat() * w * 0.022f * vitalityScale
            val tipDrop = if (effectiveMood == FlameMood.SAD || smoothFuel < 0.24f) h * 0.07f * (1.1f - smoothEnergy * 0.3f) else 0f
            val tipBoost = if (effectiveMood == FlameMood.ANGRY) -h * 0.05f * smoothEnergy else 0f

            // Anchor bottom near the floor so shrinking feels like the flame dying down toward the coals
            val outerBottom = floorY - h * 0.04f + hopY
            val baseCy = outerBottom - h * 0.25f * scale
            val bodyCx = cx + leanX * 0.55f + splashShake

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
                mood = effectiveMood,
            )

            // 5. Layered organic flame tongues
            val outerHalfW = w * 0.275f * scale
            val outerTop = outerBottom - h * 0.64f * scale + tipDrop + tipBoost

            // Background side lick (left & right organic wisps)
            if (smoothEnergy > 0.55f) {
                val wispAlpha = ((smoothEnergy - 0.50f) * 0.65f).coerceIn(0f, 0.55f)
                val leftWisp = buildFlamePath(
                    target = pathScratch.leftWisp,
                    cx = bodyCx - outerHalfW * 0.52f,
                    bottomY = outerBottom - h * 0.05f,
                    topY = outerTop + h * 0.22f - smoothAudio * h * 0.04f,
                    halfWidth = outerHalfW * 0.42f,
                    sway = sway * 0.8f - w * 0.03f,
                    secondaryFlicker = -secondaryWave,
                    spiky = effectiveMood == FlameMood.ANGRY,
                    droopy = effectiveMood == FlameMood.SAD,
                )
                val rightWisp = buildFlamePath(
                    target = pathScratch.rightWisp,
                    cx = bodyCx + outerHalfW * 0.52f,
                    bottomY = outerBottom - h * 0.06f,
                    topY = outerTop + h * 0.26f - smoothAudio * h * 0.04f,
                    halfWidth = outerHalfW * 0.38f,
                    sway = sway * 0.65f + w * 0.03f,
                    secondaryFlicker = secondaryWave,
                    spiky = effectiveMood == FlameMood.ANGRY,
                    droopy = effectiveMood == FlameMood.SAD,
                )
                drawPath(leftWisp, color = outerColor.copy(alpha = wispAlpha), blendMode = BlendMode.Screen)
                drawPath(rightWisp, color = midColor.copy(alpha = wispAlpha * 0.85f), blendMode = BlendMode.Screen)
            }

            // Main outer flame silhouette
            val outerPath = buildFlamePath(
                target = pathScratch.outer,
                cx = bodyCx,
                bottomY = outerBottom,
                topY = outerTop,
                halfWidth = outerHalfW,
                sway = sway,
                secondaryFlicker = secondaryWave,
                spiky = effectiveMood == FlameMood.ANGRY,
                droopy = effectiveMood == FlameMood.SAD,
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
                target = pathScratch.mid,
                cx = bodyCx,
                bottomY = outerBottom - h * 0.02f,
                topY = outerTop + h * 0.14f * scale,
                halfWidth = outerHalfW * 0.78f,
                sway = sway * 0.7f,
                secondaryFlicker = secondaryWave * 0.8f,
                spiky = effectiveMood == FlameMood.ANGRY,
                droopy = effectiveMood == FlameMood.SAD,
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

            // 6b. One-shot water splash droplets + white steam sizzle cloud when splashed!
            if (sp < 0.99f) {
                val steamFade = (1f - sp) * (1f - sp * 0.25f)
                // Expanding rising white steam puffs
                for (i in 0 until 6) {
                    val spreadX = ((i - 2.5f) / 2.5f) * w * 0.24f
                    val px = bodyCx + spreadX + sin((sp * 5f + i).toDouble()).toFloat() * 10f
                    val py = coreCy - h * 0.08f - sp * h * (0.28f + (i % 3) * 0.06f)
                    val puffR = w * (0.06f + 0.08f * sp + (i % 2) * 0.02f)
                    drawCircle(
                        color = Color(0xFFE2E8F0).copy(alpha = steamFade * 0.42f),
                        radius = puffR,
                        center = Offset(px, py),
                    )
                }
                // Splashing blue water droplets
                for (i in 0 until 10) {
                    val angle = -PI * 0.90 + (PI * 0.80) * (i / 9.0)
                    val d = w * 0.34f * sp * (0.65f + (i % 3) * 0.2f)
                    val wx = bodyCx + cos(angle).toFloat() * d
                    val wy = coreCy + sin(angle).toFloat() * d * 0.7f + h * 0.14f * sp * sp
                    drawCircle(
                        color = Color(0xFF60A5FA).copy(alpha = steamFade * 0.95f),
                        radius = (3.5f + (i % 3) * 1.4f).dp.toPx() * (1f - sp * 0.4f),
                        center = Offset(wx, wy),
                    )
                }
            }

            // 7. Expressive face inside the flame
            drawFlameFace(
                scratch = pathScratch,
                cx = bodyCx + anxiousTremor,
                faceCy = coreCy + h * 0.015f,
                faceW = outerHalfW * 1.15f,
                mood = effectiveMood,
                phase = phase,
                audio = smoothAudio,
                flameEnergy = smoothEnergy,
                fuelLevel = smoothFuel,
                fuelGlance = fuelGlance,
                blink = isBlinking,
                thinkLookX = if (phase == VoicePhase.THINKING) sin(flicker.toDouble()).toFloat() * 0.07f else 0f,
                glowColor = glowColor,
                dragTargetOffset = dragTargetOffset,
                waterThreatMode = waterThreatMode,
                woodHoverActive = woodHoverActive,
                emberPhase = emberPhase,
                variant = variant,
                isAngryHappy = isAngryHappy,
                customEyeStyle = customEyeStyle,
            )
        }
    }
}

private fun buildFlamePath(
    target: Path,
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
    return target.apply {
        reset()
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
    // Fewer sparks when discouraged/dying, full campfire sparkle when energized
    val activeCount = when {
        vitality < 0.48f || mood == FlameMood.SAD -> 2
        vitality < 0.78f -> 4
        vitality < 1.08f -> 6
        else -> EMBER_OFFSETS.size
    }
    val alphaScale = (vitality * 0.8f).coerceIn(0.22f, 0.95f)
    for (i in 0 until activeCount) {
        val (xNorm, startOffset, dotSize) = EMBER_OFFSETS[i]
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
    scratch: FlamePathScratch,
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
    dragTargetOffset: Offset? = null,
    waterThreatMode: WaterThreatMode = WaterThreatMode.NONE,
    woodHoverActive: Boolean = false,
    emberPhase: Float = 0f,
    variant: FlameCharacterVariant = FlameCharacterVariant.PRIMARY,
    isAngryHappy: Boolean = false,
    customEyeStyle: CharacterEyeStyle? = null,
) {
    val ink = if (variant == FlameCharacterVariant.PARTNER) Color(0xFF14091E) else Color(0xFF1A1210)
    val eyeOffsetX = faceW * 0.29f
    val eyeY = faceCy - faceW * 0.11f
    val eyeW = faceW * when {
        mood == FlameMood.CUTE -> 0.245f
        mood == FlameMood.CURIOUS -> 0.22f
        else -> 0.205f
    }
    val showAnxiousFuelLook = fuelGlance > 0.35f && phase == VoicePhase.IDLE && waterThreatMode == WaterThreatMode.NONE && !woodHoverActive
    val eyeH = when {
        blink && (mood !in listOf(FlameMood.HAPPY, FlameMood.CUTE) || showAnxiousFuelLook) -> faceW * 0.04f
        showAnxiousFuelLook -> faceW * 0.22f
        mood == FlameMood.CUTE -> faceW * 0.29f
        mood == FlameMood.CURIOUS -> faceW * 0.255f
        mood == FlameMood.SAD -> faceW * 0.21f
        phase == VoicePhase.LISTENING -> faceW * 0.28f
        else -> faceW * 0.245f
    }
    val lookX = when {
        dragTargetOffset != null -> (dragTargetOffset.x.coerceIn(-1f, 1f)) * faceW * 0.16f
        mood == FlameMood.CURIOUS -> faceW * 0.06f + thinkLookX * faceW * 0.5f
        else -> thinkLookX * faceW
    }
    val lookY = when {
        dragTargetOffset != null -> (dragTargetOffset.y.coerceIn(-1f, 1f)) * faceW * 0.11f
        fuelGlance > 0.05f -> faceW * 0.15f * fuelGlance
        phase == VoicePhase.THINKING -> -faceW * 0.04f
        mood == FlameMood.SAD -> faceW * 0.04f
        mood == FlameMood.CURIOUS -> -faceW * 0.04f
        else -> 0f
    }

    // Rosy warm cheeks on HAPPY and CUTE
    if ((mood == FlameMood.HAPPY || mood == FlameMood.CUTE) && !showAnxiousFuelLook) {
        val cheekColor = Color(0xFFFF8BA7).copy(alpha = if (mood == FlameMood.CUTE) 0.68f else 0.52f)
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
        mood == FlameMood.HAPPY && !woodHoverActive && !showAnxiousFuelLook -> {
            val arcStroke = Stroke(width = (faceW * 0.075f).coerceAtLeast(3.5f), cap = StrokeCap.Round)
            for (side in 0..1) {
                val ex = if (side == 0) cx - eyeOffsetX else cx + eyeOffsetX
                val arcPath = scratch.eye.apply {
                    reset()
                    moveTo(ex - eyeW * 0.58f, eyeY + eyeW * 0.16f)
                    quadraticTo(ex, eyeY - eyeW * 0.50f, ex + eyeW * 0.58f, eyeY + eyeW * 0.16f)
                }
                drawPath(arcPath, color = ink, style = arcStroke)
            }
        }

        mood == FlameMood.DISGUST && !showAnxiousFuelLook -> {
            val strokeW = (faceW * 0.07f).coerceAtLeast(3.5f)
            val leftEx = cx - eyeOffsetX
            val squint = scratch.eye.apply {
                reset()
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
                start = Offset(leftEx + lookX - eyeW * 0.56f, eyeY + lookY - eyeW * 0.52f),
                end = Offset(leftEx + lookX + eyeW * 0.52f, eyeY + lookY - eyeW * 0.28f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = ink,
                start = Offset(rightEx + lookX - eyeW * 0.52f, eyeY + lookY - eyeW * 0.54f),
                end = Offset(rightEx + lookX + eyeW * 0.56f, eyeY + lookY - eyeW * 0.34f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }

        else -> {
            val effectiveEyeStyle = customEyeStyle
                ?: if (variant == FlameCharacterVariant.PARTNER) CharacterEyeStyle.SHARP_SLANT else CharacterEyeStyle.ROUND_SPARK
            for (side in 0..1) {
                val ex = if (side == 0) cx - eyeOffsetX else cx + eyeOffsetX
                val dir = if (side == 0) -1f else 1f
                val centerX = ex + lookX
                val centerY = eyeY + lookY
                when (effectiveEyeStyle) {
                    CharacterEyeStyle.SHARP_SLANT, CharacterEyeStyle.ANGULAR_FIERCE -> {
                        val pEyeH = if (blink) faceW * 0.035f else eyeH * (if (effectiveEyeStyle == CharacterEyeStyle.ANGULAR_FIERCE) 0.80f else 0.72f)
                        val pEyeW = eyeW * 1.16f
                        val innerX = centerX - dir * pEyeW * 0.48f
                        val outerX = centerX + dir * pEyeW * 0.56f
                        val outerLift = if (blink) 0f else -pEyeH * 0.30f
                        val innerDrop = if (blink) 0f else pEyeH * 0.16f
                        val almond = scratch.eye.apply {
                            reset()
                            moveTo(innerX, centerY + innerDrop)
                            quadraticTo(centerX, centerY - pEyeH * 0.68f, outerX, centerY + outerLift)
                            quadraticTo(centerX + dir * pEyeW * 0.06f, centerY + pEyeH * 0.58f, innerX, centerY + innerDrop)
                            close()
                        }
                        drawPath(almond, color = ink)
                        if (!blink) {
                            val glintR = eyeW * 0.16f
                            val gx = centerX - dir * eyeW * 0.06f
                            val gy = centerY - pEyeH * 0.08f
                            val diamond = Path().apply {
                                moveTo(gx, gy - glintR * 1.25f)
                                lineTo(gx + glintR * 0.78f, gy)
                                lineTo(gx, gy + glintR * 1.25f)
                                lineTo(gx - glintR * 0.78f, gy)
                                close()
                            }
                            drawPath(diamond, color = Color(0xFFFAF5FF))
                            drawCircle(
                                color = glowColor.copy(alpha = 0.90f),
                                radius = eyeW * 0.09f,
                                center = Offset(centerX + dir * eyeW * 0.18f, centerY + pEyeH * 0.08f),
                            )
                        }
                    }
                    CharacterEyeStyle.HALF_LID, CharacterEyeStyle.DROWSY_CYNIC -> {
                        val lidH = if (blink) faceW * 0.03f else eyeH * (if (effectiveEyeStyle == CharacterEyeStyle.HALF_LID) 0.54f else 0.62f)
                        val lidW = eyeW * 1.12f
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(centerX - lidW / 2f, centerY - lidH * 0.35f),
                            size = Size(lidW, lidH),
                            cornerRadius = CornerRadius(lidH * 0.45f, lidH * 0.45f),
                        )
                        if (!blink) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.85f),
                                radius = eyeW * 0.16f,
                                center = Offset(centerX - dir * eyeW * 0.12f, centerY + lidH * 0.05f),
                            )
                            // Heavy flat top eyelid giving dry / cynical vibe
                            drawLine(
                                color = ink,
                                start = Offset(centerX - lidW * 0.58f, centerY - lidH * 0.32f),
                                end = Offset(centerX + lidW * 0.58f, centerY - lidH * 0.32f),
                                strokeWidth = (faceW * 0.055f).coerceAtLeast(3f),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    CharacterEyeStyle.CRISP_ANALYTIC -> {
                        val boxW = eyeW * 1.04f
                        val boxH = if (blink) faceW * 0.035f else eyeH * 0.78f
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(centerX - boxW / 2f, centerY - boxH / 2f),
                            size = Size(boxW, boxH),
                            cornerRadius = CornerRadius(boxW * 0.22f, boxW * 0.22f),
                        )
                        if (!blink) {
                            drawCircle(
                                color = Color(0xFFE0F2FE),
                                radius = eyeW * 0.18f,
                                center = Offset(centerX, centerY),
                            )
                            // Crisp analytic ring
                            drawCircle(
                                color = glowColor,
                                radius = eyeW * 0.32f,
                                center = Offset(centerX, centerY),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }
                    CharacterEyeStyle.NARROW_SMIRK -> {
                        val nW = eyeW * 1.15f
                        val nH = if (blink) faceW * 0.03f else eyeH * 0.66f
                        val smirkPath = scratch.eye.apply {
                            reset()
                            moveTo(centerX - nW / 2f, centerY + nH * 0.10f)
                            lineTo(centerX + nW / 2f, centerY - nH * 0.25f)
                            lineTo(centerX + nW * 0.42f, centerY + nH * 0.45f)
                            lineTo(centerX - nW * 0.44f, centerY + nH * 0.45f)
                            close()
                        }
                        drawPath(smirkPath, color = ink)
                        if (!blink) {
                            drawCircle(
                                color = Color(0xFFFFEDD5),
                                radius = eyeW * 0.16f,
                                center = Offset(centerX + dir * eyeW * 0.08f, centerY + nH * 0.12f),
                            )
                        }
                    }
                    CharacterEyeStyle.WIDE_ENERGY -> {
                        val r = if (blink) eyeW * 0.18f else eyeW * 0.62f
                        drawCircle(color = ink, radius = r, center = Offset(centerX, centerY))
                        if (!blink) {
                            drawCircle(color = Color.White, radius = eyeW * 0.24f, center = Offset(centerX - eyeW * 0.16f, centerY - eyeW * 0.16f))
                            drawCircle(color = Color(0xFFFBCFE8), radius = eyeW * 0.14f, center = Offset(centerX + eyeW * 0.20f, centerY + eyeW * 0.14f))
                            drawCircle(color = Color.White, radius = eyeW * 0.09f, center = Offset(centerX + eyeW * 0.16f, centerY - eyeW * 0.22f))
                        }
                    }
                    CharacterEyeStyle.ROUND_SPARK -> {
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(ex - eyeW / 2f + lookX, eyeY - eyeH / 2f + lookY),
                            size = Size(eyeW, eyeH),
                            cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f),
                        )
                        if (!blink) {
                            val isSparkly = mood == FlameMood.CUTE || woodHoverActive
                            drawCircle(
                                color = Color.White,
                                radius = eyeW * when {
                                    isSparkly -> 0.30f
                                    mood == FlameMood.ANGRY && flameEnergy > 1.05f -> 0.25f
                                    else -> 0.21f
                                },
                                center = Offset(ex - eyeW * 0.14f + lookX, eyeY - eyeH * 0.18f + lookY),
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = if (isSparkly) 0.92f else 0.72f),
                                radius = eyeW * if (isSparkly) 0.15f else 0.10f,
                                center = Offset(ex + eyeW * 0.18f + lookX, eyeY + eyeH * 0.18f + lookY),
                            )
                            if (isSparkly) {
                                drawCircle(
                                    color = Color.White,
                                    radius = eyeW * 0.07f,
                                    center = Offset(ex + eyeW * 0.18f + lookX, eyeY - eyeH * 0.22f + lookY),
                                )
                            }
                        }
                    }
                }
            }

            val browStroke = (faceW * if (variant == FlameCharacterVariant.PARTNER) 0.082f else 0.070f).coerceAtLeast(3.5f)
            // Anchor every eyebrow directly to the rendered eye center (with lookX/lookY and partner height)
            val refEyeH = if (variant == FlameCharacterVariant.PARTNER) {
                (if (blink) faceW * 0.035f else eyeH * 0.72f)
            } else {
                eyeH
            }
            val leftBx = cx - eyeOffsetX + lookX
            val rightBx = cx + eyeOffsetX + lookX
            val browBaseY = eyeY + lookY - refEyeH * 0.5f
            val browGap = (faceW * if (variant == FlameCharacterVariant.PARTNER) 0.085f else 0.065f)
            val browHalfW = eyeW * if (variant == FlameCharacterVariant.PARTNER) 0.58f else 0.56f
            val browLift = refEyeH * 0.34f
            when {
                showAnxiousFuelLook || waterThreatMode == WaterThreatMode.SCARED -> {
                    // Worried, pleading eyebrows tilted upward in the center, centered over eyes
                    drawLine(
                        color = ink,
                        start = Offset(leftBx - browHalfW, browBaseY - browGap * 0.3f),
                        end = Offset(leftBx + browHalfW * 0.92f, browBaseY - browGap - browLift * 1.15f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(rightBx - browHalfW * 0.92f, browBaseY - browGap - browLift * 1.15f),
                        end = Offset(rightBx + browHalfW, browBaseY - browGap * 0.3f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    // Anxious sweat drop when fuel is low OR threatened by water!
                    if (fuelLevel < 0.34f || waterThreatMode == WaterThreatMode.SCARED) {
                        val dropX = rightBx + eyeW * 0.72f
                        val dropY = eyeY + lookY - refEyeH * 0.15f
                        val drop = scratch.tear.apply {
                            reset()
                            moveTo(dropX, dropY - faceW * 0.09f)
                            quadraticTo(dropX + faceW * 0.06f, dropY + faceW * 0.04f, dropX, dropY + faceW * 0.07f)
                            quadraticTo(dropX - faceW * 0.06f, dropY + faceW * 0.04f, dropX, dropY - faceW * 0.09f)
                            close()
                        }
                        drawPath(drop, color = Color(0xFF93C5FD).copy(alpha = 0.92f))
                    }
                }
                mood == FlameMood.CURIOUS -> {
                    // Asymmetrical inquisitive brows: left flat, right playfully raised high!
                    drawLine(
                        color = ink,
                        start = Offset(leftBx - browHalfW, browBaseY - browGap),
                        end = Offset(leftBx + browHalfW * 0.9f, browBaseY - browGap + browLift * 0.12f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    val raisedArc = scratch.brow.apply {
                        reset()
                        moveTo(rightBx - browHalfW * 0.9f, browBaseY - browGap - browLift * 0.35f)
                        quadraticTo(rightBx, browBaseY - browGap - browLift * 1.55f, rightBx + browHalfW, browBaseY - browGap - browLift * 0.25f)
                    }
                    drawPath(raisedArc, color = ink, style = Stroke(width = browStroke, cap = StrokeCap.Round))
                }
                mood == FlameMood.ANGRY -> {
                    // Fierce symmetric V-brows directly above each eye (softer angle when playfully happy!)
                    val outerLift = if (isAngryHappy) browLift * 0.85f else browLift * 1.15f
                    val innerDrop = if (isAngryHappy) browGap * 0.45f else browGap * 0.10f
                    drawLine(
                        color = ink,
                        start = Offset(leftBx - browHalfW, browBaseY - browGap - outerLift),
                        end = Offset(leftBx + browHalfW, browBaseY - innerDrop),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(rightBx - browHalfW, browBaseY - innerDrop),
                        end = Offset(rightBx + browHalfW, browBaseY - browGap - outerLift),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    // Anime-style pulsing anger vein mark on top-right temple only when NOT happily teasing
                    if (!isAngryHappy && (flameEnergy > 0.98f || waterThreatMode == WaterThreatMode.DEFIANT)) {
                        val vx = cx + faceW * 0.56f
                        val vy = eyeY - faceW * 0.34f
                        val vr = faceW * 0.085f
                        val vStroke = Stroke(width = (faceW * 0.045f).coerceAtLeast(2.5f), cap = StrokeCap.Round)
                        val veinColor = Color(0xFFFFE4E6)
                        drawArc(veinColor, startAngle = 0f, sweepAngle = 90f, useCenter = false, topLeft = Offset(vx - vr * 1.5f, vy - vr * 1.5f), size = Size(vr * 1.4f, vr * 1.4f), style = vStroke)
                        drawArc(veinColor, startAngle = 90f, sweepAngle = 90f, useCenter = false, topLeft = Offset(vx + vr * 0.1f, vy - vr * 1.5f), size = Size(vr * 1.4f, vr * 1.4f), style = vStroke)
                        drawArc(veinColor, startAngle = 180f, sweepAngle = 90f, useCenter = false, topLeft = Offset(vx + vr * 0.1f, vy + vr * 0.1f), size = Size(vr * 1.4f, vr * 1.4f), style = vStroke)
                        drawArc(veinColor, startAngle = 270f, sweepAngle = 90f, useCenter = false, topLeft = Offset(vx - vr * 1.5f, vy + vr * 0.1f), size = Size(vr * 1.4f, vr * 1.4f), style = vStroke)
                    }
                }
                mood == FlameMood.SAD -> {
                    drawLine(
                        color = ink,
                        start = Offset(leftBx - browHalfW, browBaseY - browGap * 0.3f),
                        end = Offset(leftBx + browHalfW * 0.92f, browBaseY - browGap - browLift * 1.15f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(rightBx - browHalfW * 0.92f, browBaseY - browGap - browLift * 1.15f),
                        end = Offset(rightBx + browHalfW, browBaseY - browGap * 0.3f),
                        strokeWidth = browStroke,
                        cap = StrokeCap.Round,
                    )
                    // Animated gliding teardrop!
                    val tearSlide = (emberPhase * 1.2f) % 1f
                    val tearX = leftBx - eyeW * 0.24f
                    val tearY = eyeY + lookY + refEyeH * 0.62f + tearSlide * faceW * 0.20f
                    val tearAlpha = (1f - tearSlide * 0.85f).coerceIn(0.15f, 0.95f)
                    val tear = scratch.tear.apply {
                        reset()
                        moveTo(tearX, tearY - faceW * 0.08f)
                        quadraticTo(tearX + faceW * 0.055f, tearY + faceW * 0.04f, tearX, tearY + faceW * 0.065f)
                        quadraticTo(tearX - faceW * 0.055f, tearY + faceW * 0.04f, tearX, tearY - faceW * 0.08f)
                        close()
                    }
                    drawPath(tear, color = Color(0xFFBAE6FD).copy(alpha = tearAlpha))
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
            val wobble = scratch.mouth.apply {
                reset()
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
            val grin = scratch.mouth.apply {
                reset()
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
            // Allow happy grin on ANGRY personality (user got it right / light teasing),
            // cheeky smirk when confident, or flat fierce determination (never droopy sad frown!)
            when {
                isAngryHappy -> {
                    val grin = scratch.mouth.apply {
                        reset()
                        moveTo(cx - mouthW * 0.58f, mouthY - faceW * 0.02f)
                        quadraticTo(cx, mouthY + faceW * 0.28f, cx + mouthW * 0.58f, mouthY - faceW * 0.02f)
                        close()
                    }
                    drawPath(grin, color = ink)
                    drawOval(
                        color = Color(0xFFFF9B85),
                        topLeft = Offset(cx - mouthW * 0.22f, mouthY + faceW * 0.05f),
                        size = Size(mouthW * 0.44f, faceW * 0.09f),
                    )
                }
                flameEnergy >= 0.86f -> {
                    val smirk = scratch.mouth.apply {
                        reset()
                        moveTo(cx - mouthW * 0.48f, mouthY + faceW * 0.05f)
                        quadraticTo(cx + mouthW * 0.08f, mouthY + faceW * 0.14f, cx + mouthW * 0.54f, mouthY - faceW * 0.10f)
                    }
                    drawPath(smirk, color = ink, style = mouthStroke)
                }
                else -> {
                    // Determined fierce tight line/slight grit instead of looking sad
                    val grit = scratch.mouth.apply {
                        reset()
                        moveTo(cx - mouthW * 0.44f, mouthY + faceW * 0.04f)
                        quadraticTo(cx, mouthY - faceW * 0.02f, cx + mouthW * 0.44f, mouthY + faceW * 0.02f)
                    }
                    drawPath(grit, color = ink, style = mouthStroke)
                }
            }
        }
        mood == FlameMood.SAD -> {
            val frown = scratch.mouth.apply {
                reset()
                moveTo(cx - mouthW * 0.44f, mouthY + faceW * 0.11f)
                quadraticTo(cx, mouthY - faceW * 0.12f, cx + mouthW * 0.44f, mouthY + faceW * 0.11f)
            }
            drawPath(frown, color = ink, style = mouthStroke)
        }
        mood == FlameMood.CUTE -> {
            // Adorable tiny cat-smile (ω) or pleading little mouth under water threat
            if (waterThreatMode == WaterThreatMode.SCARED) {
                val plead = scratch.mouth.apply {
                    reset()
                    moveTo(cx - mouthW * 0.32f, mouthY + faceW * 0.07f)
                    quadraticTo(cx, mouthY - faceW * 0.07f, cx + mouthW * 0.32f, mouthY + faceW * 0.07f)
                }
                drawPath(plead, color = ink, style = mouthStroke)
            } else {
                val catSmile = scratch.mouth.apply {
                    reset()
                    moveTo(cx - mouthW * 0.42f, mouthY - faceW * 0.01f)
                    quadraticTo(cx - mouthW * 0.20f, mouthY + faceW * 0.16f, cx, mouthY + faceW * 0.02f)
                    quadraticTo(cx + mouthW * 0.20f, mouthY + faceW * 0.16f, cx + mouthW * 0.42f, mouthY - faceW * 0.01f)
                }
                drawPath(catSmile, color = ink, style = mouthStroke)
            }
        }
        mood == FlameMood.CURIOUS -> {
            // Small intrigued tilted "o" mouth
            drawOval(
                color = ink,
                topLeft = Offset(cx + faceW * 0.02f - faceW * 0.07f, mouthY - faceW * 0.04f),
                size = Size(faceW * 0.15f, faceW * 0.17f),
                style = mouthStroke,
            )
        }
        mood == FlameMood.DISGUST -> {
            val grimace = scratch.mouth.apply {
                reset()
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
            val smile = scratch.mouth.apply {
                reset()
                moveTo(cx - mouthW * 0.42f, mouthY - faceW * 0.02f)
                quadraticTo(cx, mouthY + faceW * 0.15f, cx + mouthW * 0.42f, mouthY - faceW * 0.02f)
            }
            drawPath(smile, color = ink, style = mouthStroke)
        }
    }
}
