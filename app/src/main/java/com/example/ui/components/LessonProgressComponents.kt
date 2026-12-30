package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LessonPhase
import com.example.data.model.LessonRewardToast
import com.example.data.model.LessonSessionState
import com.example.data.model.formatLessonCountdown
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

/**
 * Compact dark-glass HUD displaying lesson phrase counter (e.g. 3/15),
 * CEFR-scaled countdown timer, and quick hit/miss totals.
 */
@Composable
fun LessonProgressHud(
    session: LessonSessionState,
    modifier: Modifier = Modifier,
) {
    val timerColor = when {
        session.remainingSec <= 15 -> Color(0xFFFB7185)
        session.remainingSec <= 60 -> Color(0xFFFBBF24)
        else -> Color(0xFFBAE6FD)
    }
    val progressAnim by animateFloatAsState(
        targetValue = session.progressFraction,
        animationSpec = tween(durationMillis = 420),
        label = "lesson_progress_anim",
    )

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier.testTag("lesson_progress_hud"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("lesson_phrase_counter"),
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = "Progresso de frases da aula",
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "${session.completedPhrases}/${session.effectiveTotalPhrases}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 1.dp, height = 12.dp)
                        .background(Color.White.copy(alpha = 0.22f)),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("lesson_countdown_timer"),
                ) {
                    Icon(
                        Icons.Default.Timer,
                        contentDescription = "Tempo restante da aula",
                        tint = timerColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = formatLessonCountdown(session.remainingSec),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = timerColor,
                        ),
                    )
                }

                if (session.correctCount > 0 || session.errorCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(width = 1.dp, height = 12.dp)
                            .background(Color.White.copy(alpha = 0.22f)),
                    )
                    Text(
                        text = "✓${session.correctCount} · ✗${session.errorCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progressAnim },
                color = Color(0xFFFACC15),
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .widthIn(min = 120.dp, max = 180.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
        }
    }
}

/**
 * Celebratory XP pop with clear "Parabéns" headline and animated rising "+XP" badge.
 */
@Composable
fun LessonXpRewardOverlay(
    toast: LessonRewardToast?,
    modifier: Modifier = Modifier,
) {
    val floatOffset = remember(toast?.token) { Animatable(24f) }
    val badgeAlpha = remember(toast?.token) { Animatable(0f) }

    LaunchedEffect(toast?.token) {
        if (toast != null) {
            floatOffset.snapTo(20f)
            badgeAlpha.snapTo(0f)
            badgeAlpha.animateTo(1f, tween(200))
            floatOffset.animateTo(-10f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }

    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(tween(220)) + scaleIn(
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            initialScale = 0.72f,
        ),
        exit = fadeOut(tween(280)) + scaleOut(targetScale = 0.90f),
        modifier = modifier,
    ) {
        toast?.let { reward ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .offset { IntOffset(0, floatOffset.value.roundToInt()) }
                    .alpha(badgeAlpha.value)
                    .testTag("lesson_xp_reward_toast"),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF713F12).copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, Color(0xFFFDE047)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Default.LocalFireDepartment,
                            contentDescription = "XP ganho",
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "+${reward.xpAmount} XP",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFEF08A),
                            ),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF052E16).copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, Color(0xFF4ADE80).copy(alpha = 0.85f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = reward.headline,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFDCFCE7),
                            ),
                            textAlign = TextAlign.Center,
                        )
                        if (reward.subtitle.isNotBlank()) {
                            Text(
                                text = reward.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF86EFAC),
                                ),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * End-of-lesson summary & casual wrap-up overlay with spoken feedback transcript,
 * hit/miss totals, practice suggestions, gentle waiting music control, and
 * "Iniciar próxima aula" CTA appearing once the tutors finish wrapping up.
 */
@Composable
fun LessonWrapUpOverlay(
    session: LessonSessionState,
    onStartNextLesson: () -> Unit,
    onToggleAmbientMusicMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (session.phase == LessonPhase.ACTIVE) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B1120).copy(alpha = 0.86f),
                        Color(0xFF172554).copy(alpha = 0.92f),
                        Color(0xFF0F172A).copy(alpha = 0.95f),
                    ),
                ),
            )
            .padding(horizontal = 18.dp, vertical = 28.dp)
            .testTag("lesson_wrap_up_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.96f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fim da Aula ${session.lessonNumber} · ${session.cefrLevel.code}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            ),
                        )
                        Text(
                            text = if (session.phase == LessonPhase.WRAPPING_UP) {
                                "Os tutores estão encerrando a aula com você…"
                            } else {
                                "Pausa leve — música suave tocando"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFF93C5FD),
                            ),
                        )
                    }

                    if (session.phase == LessonPhase.READY_FOR_NEXT) {
                        IconButton(
                            onClick = onToggleAmbientMusicMute,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .testTag("lesson_music_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (session.ambientMusicMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = if (session.ambientMusicMuted) {
                                    "Ativar música de fundo"
                                } else {
                                    "Silenciar música de fundo"
                                },
                                tint = if (session.ambientMusicMuted) Color.White.copy(alpha = 0.55f) else Color(0xFFFDE047),
                            )
                        }
                    }
                }

                // Clear stat summary cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LessonStatPill(
                        label = "Acertos",
                        value = "${session.correctCount}",
                        accent = Color(0xFF4ADE80),
                        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                    LessonStatPill(
                        label = "Erros",
                        value = "${session.errorCount}",
                        accent = Color(0xFFFB7185),
                        icon = { Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                    LessonStatPill(
                        label = "XP Ganho",
                        value = "+${session.xpEarnedInLesson}",
                        accent = Color(0xFFFDE047),
                        icon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Carried-over level phrases badge
                if (session.remainingLevelPhrases.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E3A8A).copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${session.remainingLevelPhrases.size} frase(s) do nível ${session.cefrLevel.code} ficaram guardadas para a próxima aula.",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color(0xFFDBEAFE),
                                fontWeight = FontWeight.Medium,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Wrap-up transcript card
                if (session.wrapUpLines.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            session.wrapUpLines.forEachIndexed { idx, line ->
                                val isActive = idx == session.wrapUpActiveSpeakerIndex
                                val nameColor = if (line.isPartner) Color(0xFFFB923C) else Color(0xFF38BDF8)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isActive) nameColor.copy(alpha = 0.16f) else Color.Transparent,
                                    border = if (isActive) BorderStroke(1.dp, nameColor.copy(alpha = 0.45f)) else null,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text(
                                            text = line.speakerName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = nameColor,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                        Text(
                                            text = line.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = if (isActive) Color.White else Color.White.copy(alpha = 0.80f),
                                                lineHeight = 18.sp,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Specific pronunciation practice tips
                if (session.missedWords.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF4C0519).copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Sugestões para praticar pronúncia:",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color(0xFFFECDD3),
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            session.missedWords.take(4).forEach { word ->
                                Text(
                                    text = "• $word",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFFFFE4E6),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Appears AFTER wrap-up speech completes
                AnimatedVisibility(
                    visible = session.wrapUpNextButtonVisible,
                    enter = fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.92f),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (!session.ambientMusicMuted && session.isAmbientMusicPlaying) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Música de fundo leve tocando enquanto você descansa",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFFFEF08A).copy(alpha = 0.9f),
                                    ),
                                )
                            }
                        }

                        Text(
                            text = "E aí, vamos pra próxima aula? Aproveita e pega uma água ou vai no banheiro.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            textAlign = TextAlign.Center,
                        )

                        Button(
                            onClick = onStartNextLesson,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF97316),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("start_next_lesson_button"),
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Iniciar próxima aula",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonStatPill(
    label: String,
    value: String,
    accent: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                icon()
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                    ),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White.copy(alpha = 0.78f),
                ),
                maxLines = 1,
            )
        }
    }
}
