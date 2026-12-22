package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ALL_TARGET_LANGUAGES
import com.example.data.model.VoicePhase
import com.example.data.model.getTargetLanguage
import com.example.ui.theme.ChispaAmber
import com.example.ui.theme.ChispaAmberSoft
import com.example.ui.theme.ChispaAmberText
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaBorderStrong
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaCreamDeep
import com.example.ui.theme.ChispaInfo
import com.example.ui.theme.ChispaInfoSoft
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSuccessSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun ChispaCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ChispaSurface,
    borderColor: Color = ChispaBorder,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

@Composable
fun LanguageFlagButton(
    languageCode: String,
    cefrLevel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = remember(languageCode) { getTargetLanguage(languageCode) }
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("language_switcher_button"),
        shape = RoundedCornerShape(12.dp),
        color = ChispaSurface,
        border = BorderStroke(1.dp, ChispaBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = lang.flagEmoji, fontSize = 18.sp)
            Column {
                Text(
                    text = lang.code,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = ChispaInk,
                    ),
                )
                Text(
                    text = cefrLevel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        color = ChispaSparkDark,
                        fontSize = 10.sp,
                    ),
                )
            }
        }
    }
}

@Composable
fun LanguagePickerDialog(
    activeCode: String,
    userLanguages: List<UserLanguageEntity>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) ALL_TARGET_LANGUAGES
        else ALL_TARGET_LANGUAGES.filter {
            it.name.lowercase().contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.code.lowercase().contains(q)
        }
    }
    val progressByCode = remember(userLanguages) { userLanguages.associateBy { it.code } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ChispaCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 32.dp)
                .heightIn(max = 580.dp),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Choose Target Language",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close language picker")
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search 20 languages…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("language_search_input"),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.code }) { lang ->
                        val isCurrent = lang.code == activeCode
                        val saved = progressByCode[lang.code]
                        Surface(
                            onClick = {
                                onSelect(lang.code)
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) ChispaSparkSoft else ChispaCream,
                            border = BorderStroke(1.dp, if (isCurrent) ChispaSpark else ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = lang.flagEmoji, fontSize = 24.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = "${lang.nameEn} · ${lang.code}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                    )
                                }
                                if (saved != null) {
                                    Text(
                                        text = "${saved.cefrLevel} · ${saved.xpTotal} XP",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = if (isCurrent) ChispaSparkDark else ChispaInkSecondary,
                                        ),
                                    )
                                }
                                if (isCurrent) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Active language",
                                        tint = ChispaSpark,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SampleNoticeBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ChispaAmberSoft,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ChispaAmber.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Default.WarningAmber,
                contentDescription = null,
                tint = ChispaAmberText,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(color = ChispaAmberText),
            )
        }
    }
}

@Composable
fun ChispaMascotAura(
    phase: VoicePhase,
    audioLevel: Float,
    size: Dp = 200.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mascot_aura")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == VoicePhase.IDLE) 2400 else 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val spin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )

    val ringColor = when (phase) {
        VoicePhase.LISTENING -> ChispaSpark
        VoicePhase.THINKING -> ChispaInfo
        VoicePhase.SPEAKING -> ChispaAmber
        VoicePhase.IDLE -> ChispaSpark.copy(alpha = 0.45f)
    }
    val levelBoost = (audioLevel.coerceIn(0f, 1f) * 0.16f)
    val clickMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(clickMod),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = this.size.minDimension / 2f
            val outerR = baseRadius * (0.86f * pulse + levelBoost).coerceAtMost(0.99f)
            val innerR = baseRadius * (0.72f * pulse + levelBoost * 0.6f).coerceAtMost(0.88f)

            drawCircle(
                color = ringColor.copy(alpha = if (phase == VoicePhase.IDLE) 0.10f else 0.18f),
                radius = outerR,
                center = center,
            )
            drawCircle(
                color = ringColor.copy(alpha = if (phase == VoicePhase.IDLE) 0.18f else 0.28f),
                radius = innerR,
                center = center,
            )
            if (phase == VoicePhase.THINKING || phase == VoicePhase.SPEAKING) {
                drawArc(
                    color = ringColor,
                    startAngle = spin,
                    sweepAngle = 110f,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx()),
                )
            } else {
                drawCircle(
                    color = ringColor.copy(alpha = if (phase == VoicePhase.LISTENING) 0.85f else 0.35f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = if (phase == VoicePhase.LISTENING) 3.dp.toPx() else 1.5.dp.toPx()),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(size * 0.68f)
                .clip(CircleShape)
                .background(ChispaCreamDeep.copy(alpha = 0.7f))
                .border(2.dp, ringColor.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_chispa_mascot),
                contentDescription = "Chispa mascot",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
fun StructuredReplyCards(
    correction: String,
    roast: String,
    nextChallenge: String,
    isPlaceholder: Boolean,
    onReplay: (() -> Unit)? = null,
    onSaveFlashcard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isPlaceholder) {
            SampleNoticeBanner("Sample coaching mode — configure QWEN_API_KEY in AI Studio Secrets for live tutoring.")
        }
        if (correction.isNotBlank()) {
            FeedbackSectionCard(
                tag = "CORREÇÃO",
                body = correction,
                accentColor = ChispaSuccess,
                bgColor = ChispaSuccessSoft,
                icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ChispaSuccess, modifier = Modifier.size(16.dp)) },
            )
        }
        if (roast.isNotBlank()) {
            FeedbackSectionCard(
                tag = "ROAST",
                body = roast,
                accentColor = ChispaSparkDark,
                bgColor = ChispaSparkSoft,
                icon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(16.dp)) },
            )
        }
        if (nextChallenge.isNotBlank()) {
            FeedbackSectionCard(
                tag = "DESAFIO",
                body = nextChallenge,
                accentColor = ChispaInfo,
                bgColor = ChispaInfoSoft,
                icon = { Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = ChispaInfo, modifier = Modifier.size(16.dp)) },
            )
        }
        if (onReplay != null || onSaveFlashcard != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onReplay != null) {
                    TextButton(
                        onClick = onReplay,
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = ChispaInkSecondary),
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ouvir", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (onSaveFlashcard != null) {
                    TextButton(
                        onClick = onSaveFlashcard,
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = ChispaSparkDark),
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salvar card", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackSectionCard(
    tag: String,
    body: String,
    accentColor: Color,
    bgColor: Color,
    icon: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        letterSpacing = 0.8.sp,
                    ),
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(color = ChispaInk),
            )
        }
    }
}

@Composable
fun InlineErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onErrorContainer),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
