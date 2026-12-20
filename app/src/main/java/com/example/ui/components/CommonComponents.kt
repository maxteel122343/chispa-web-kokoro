package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RoastIntensity
import com.example.data.model.SupportedLanguages
import com.example.data.model.TargetLanguage
import com.example.data.model.VoicePhase
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberSoft
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft

/**
 * Animated Chispa mascot blended seamlessly into the warm sunlit cream background.
 */
@Composable
fun ChispaMascotAura(
    phase: VoicePhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "chispa_aura")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == VoicePhase.SPEAKING) 620 else 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val animatedLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "audio_level",
    )
    val ringColor = when (phase) {
        VoicePhase.LISTENING -> SparkOrange
        VoicePhase.THINKING -> SparkAmber
        VoicePhase.SPEAKING -> SparkOrangeDark
        VoicePhase.IDLE -> SparkOrange.copy(alpha = 0.45f)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = this.size.minDimension * 0.36f
            val boost = when (phase) {
                VoicePhase.LISTENING -> 1f + animatedLevel * 0.32f
                VoicePhase.SPEAKING -> pulse * 1.1f
                VoicePhase.THINKING -> pulse * 1.02f
                VoicePhase.IDLE -> 0.94f + (pulse - 0.92f) * 0.35f
            }
            val outerRadius = baseRadius * boost * 1.25f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = if (phase == VoicePhase.IDLE) 0.14f else 0.28f),
                        ringColor.copy(alpha = 0.0f),
                    ),
                    radius = outerRadius,
                ),
                radius = outerRadius,
            )
            if (phase != VoicePhase.IDLE) {
                drawCircle(
                    color = ringColor.copy(alpha = 0.18f),
                    radius = baseRadius * boost,
                )
            }
        }
        Image(
            painter = painterResource(id = R.drawable.img_chispa_mascot),
            contentDescription = "Chispa mascot tutor",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size * 0.78f)
                .clip(CircleShape),
        )
    }
}

/**
 * Visible notice reminding users that live Gemini AI requires Firebase
 * and current tutor outputs are sample offline responses.
 */
@Composable
fun AiPlaceholderNotice(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_placeholder_notice"),
        shape = RoundedCornerShape(14.dp),
        color = SparkAmberSoft.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, SparkAmber.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Offline sample notice",
                tint = SparkOrangeDark,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.ai_placeholder_notice),
                style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun RoastPillChip(
    intensity: RoastIntensity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("roast_intensity_chip"),
        shape = RoundedCornerShape(50),
        color = ChispaWhite,
        border = BorderStroke(1.dp, ChispaBorder),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(text = intensity.emoji, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = intensity.title,
                style = MaterialTheme.typography.labelLarge.copy(color = InkPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TutorStructuredCard(
    correction: String,
    roast: String,
    nextChallenge: String,
    isPlaceholder: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ChispaWhite,
        border = BorderStroke(1.dp, ChispaBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isPlaceholder) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SparkOrangeDark,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "SAMPLE RESPONSE",
                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                    )
                }
            }
            if (correction.isNotBlank()) {
                FeedbackRow(label = "CORRECTION", text = correction, accent = Color(0xFF15803D))
            }
            if (roast.isNotBlank()) {
                FeedbackRow(label = "ROAST", text = roast, accent = SparkOrange)
            }
            if (nextChallenge.isNotBlank()) {
                FeedbackRow(label = "NEXT CHALLENGE", text = nextChallenge, accent = Color(0xFF1D4ED8))
            }
        }
    }
}

@Composable
private fun FeedbackRow(
    label: String,
    text: String,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    title: String,
    selectedCode: String,
    onSelect: (TargetLanguage) -> Unit,
    onDismiss: () -> Unit,
    languages: List<TargetLanguage> = SupportedLanguages.ALL_TARGETS,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChispaCream,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close language picker",
                        tint = InkSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(languages, key = { it.code }) { lang ->
                    val isSelected = lang.code.equals(selectedCode, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("lang_option_${lang.code}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) SparkOrangeSoft else ChispaWhite,
                        border = BorderStroke(1.dp, if (isSelected) SparkOrange else ChispaBorder),
                        onClick = {
                            onSelect(lang)
                            onDismiss()
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = lang.flagEmoji, style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.name,
                                    style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                )
                                Text(
                                    text = "${lang.nameEn} · ${lang.code}",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = SparkOrangeDark,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
