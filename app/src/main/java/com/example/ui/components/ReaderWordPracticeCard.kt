package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ReaderBlockStats
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderUiState
import com.example.data.reader.ReaderWordEngine
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderWordPracticeCard(
    segment: ReaderSegment,
    state: ReaderUiState,
    preferences: ReaderPreferences,
    palette: ReaderPalette,
    fontFamily: FontFamily,
    onSelectWord: (Int) -> Unit,
    onPreviousWord: () -> Unit,
    onAdvanceWord: () -> Unit,
    onTogglePause: () -> Unit,
    onRepeatBlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = remember(segment.globalIndex, segment.text) {
        ReaderWordEngine.splitIntoWords(segment.text)
    }
    if (words.isEmpty()) return

    val blockKey = remember(state.fileName, segment.globalIndex, segment.text) {
        ReaderWordEngine.buildBlockKey(state.fileName, segment.globalIndex, segment.text)
    }
    val stats: ReaderBlockStats = state.blockStatsMap[blockKey]
        ?: ReaderBlockStats(blockKey = blockKey)
    val safeWordIdx = state.activeWordIndex.coerceIn(0, words.lastIndex)
    val limitMs = (preferences.clampedWordTimeLimitSec() * 1000f).toLong().coerceAtLeast(500L)
    val greenAccent = if (palette.isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val redAccent = if (palette.isDark) Color(0xFFF87171) else Color(0xFFB91C1C)

    Surface(
        color = palette.pageBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_word_practice_card"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header row: block timer, auto-advance score (separate from audio TTS follow), repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Default.Timer,
                    contentDescription = null,
                    tint = ChispaSpark,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (state.blockCompleted) {
                        "Bloco concluído · ${ReaderWordEngine.formatBlockSeconds(state.blockElapsedMs)}"
                    } else {
                        "Palavra ${safeWordIdx + 1}/${words.size} · ${ReaderWordEngine.formatBlockSeconds(state.blockElapsedMs)}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoFontFamily,
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (preferences.autoAdvanceEnabled) {
                    val scoreColor = when {
                        state.sessionScore > 0 -> greenAccent
                        state.sessionScore < 0 -> redAccent
                        else -> palette.muted
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = scoreColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("reader_session_score_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val sign = if (state.sessionScore > 0) "+" else ""
                            Text(
                                text = "Pts: $sign${state.sessionScore}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    color = scoreColor,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            val delta = state.lastScoreDelta
                            if (delta != null && delta != 0) {
                                Text(
                                    text = if (delta > 0) "+1" else "-1",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        color = if (delta > 0) greenAccent else redAccent,
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Progress bar for auto-advance word pacing (clearly distinct from audio TTS)
            AnimatedVisibility(visible = preferences.autoAdvanceEnabled && !state.blockCompleted) {
                val frac = (state.wordElapsedMs.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("reader_word_pacing_progress"),
                    color = if (state.isWordStudyPaused) palette.muted else greenAccent,
                    trackColor = palette.border,
                )
            }

            // Interactive word flow with discrete timer above the active word and recorded time above read words
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                words.forEachIndexed { idx, word ->
                    val isCurrent = idx == safeWordIdx && !state.blockCompleted
                    val recordedMs = state.wordDurationsMs[idx]
                    val timerLabel = when {
                        isCurrent -> ReaderWordEngine.formatWordSeconds(state.wordElapsedMs)
                        recordedMs != null -> ReaderWordEngine.formatWordSeconds(recordedMs)
                        else -> ""
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectWord(idx) }
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .testTag("reader_word_$idx"),
                    ) {
                        Text(
                            text = timerLabel.ifEmpty { " " },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 9.sp,
                                color = if (isCurrent) palette.activeBorder else palette.muted,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            ),
                            maxLines = 1,
                        )
                        Surface(
                            color = if (isCurrent) palette.activeBg else Color.Transparent,
                            shape = RoundedCornerShape(6.dp),
                            border = if (isCurrent) BorderStroke(1.5.dp, palette.activeBorder) else null,
                        ) {
                            Text(
                                text = word,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = fontFamily,
                                    fontSize = (preferences.clampedFontSizeSp() * 0.92f).sp,
                                    color = if (isCurrent) palette.ink else palette.ink.copy(alpha = 0.85f),
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                ),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // Stats summary (shown when completed or whenever prior record/repetitions exist)
            val showSummary = state.blockCompleted || stats.lastAttemptMs != null || stats.repetitions > 0
            if (showSummary) {
                HorizontalDivider(color = palette.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = ReaderWordEngine.formatBlockStatsSummary(stats),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            color = palette.muted,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reader_block_stats_summary"),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = onRepeatBlock,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_block_repeat_button"),
                    ) {
                        Icon(
                            Icons.Default.Replay,
                            contentDescription = "Repetir bloco",
                            tint = ChispaSpark,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Repetir", color = ChispaSpark, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Compact word controls (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPreviousWord,
                    enabled = safeWordIdx > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reader_word_prev_button"),
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Palavra anterior",
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
                OutlinedButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reader_word_pause_button"),
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Icon(
                        if (state.isWordStudyPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (state.isWordStudyPaused) "Retomar" else "Pausar",
                        color = palette.ink,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = onAdvanceWord,
                    enabled = !state.blockCompleted,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reader_word_next_button"),
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Text(
                        if (safeWordIdx >= words.lastIndex) "Concluir" else "Próxima",
                        color = palette.ink,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Avançar palavra",
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (!showSummary) {
                    TextButton(
                        onClick = onRepeatBlock,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_block_repeat_button"),
                    ) {
                        Icon(
                            Icons.Default.Replay,
                            contentDescription = "Repetir bloco",
                            tint = palette.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
