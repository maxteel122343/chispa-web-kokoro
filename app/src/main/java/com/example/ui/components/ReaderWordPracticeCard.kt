package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ReaderBlockStats
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderUiState
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordTimerState
import com.example.data.reader.ChromocodeGlyph
import com.example.data.reader.ReaderChromocodeEngine
import com.example.data.reader.ReaderWordEngine
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.flow.StateFlow

/**
 * Interactive word flow with per-word timing labels above the active and already-read words.
 * Embedded directly inside the active text block so text is never duplicated in two panels.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderInteractiveWordFlow(
    words: List<String>,
    safeWordIdx: Int,
    state: ReaderUiState,
    preferences: ReaderPreferences,
    palette: ReaderPalette,
    fontFamily: FontFamily,
    onSelectWord: (Int) -> Unit,
    modifier: Modifier = Modifier,
    chromocodeTranslation: String? = null,
    wordAlignment: ReaderWordAlignment? = null,
    chromocodeMode: ReaderChromocodeMode = ReaderChromocodeMode.CODE_3,
    ttsHighlightedWordIndex: Int? = null,
    ttsHighlightedSentenceRange: IntRange? = null,
    onWordTranslationClick: ((sourceWordIndex: Int, sourceWord: String, targetIndices: List<Int>) -> Unit)? = null,
    wordTimerStateFlow: StateFlow<ReaderWordTimerState>? = null,
) {
    if (words.isEmpty()) return
    val wordGapDp = remember(preferences.wordSpacingDp) {
        ReaderWordEngine.computeWordGapDp(preferences.wordSpacingDp)
    }
    val fontSizeSp = preferences.clampedFontSizeSp()
    val targetWords = remember(chromocodeTranslation) {
        chromocodeTranslation?.let { ReaderWordEngine.splitIntoWords(it) }.orEmpty()
    }
    val validAlignment = remember(
        preferences.chromocodeEnabled,
        chromocodeTranslation,
        wordAlignment,
        words.size,
        targetWords.size,
    ) {
        if (!preferences.chromocodeEnabled || chromocodeTranslation == null) {
            null
        } else {
            wordAlignment?.takeIf {
                ReaderChromocodeEngine.isValidAlignment(it, words.size, targetWords.size)
            }
        }
    }
    val chromocodeUnavailableNotice = when {
        !preferences.chromocodeEnabled -> null
        chromocodeTranslation == null -> "Cromocode disponível após traduzir esta parte."
        validAlignment == null -> "Cromocode indisponível neste trecho (sem alinhamento válido)."
        else -> null
    }
    val dotColor = if (palette.isDark) Color.White else Color.Black
    val useBackgroundCells = preferences.chromocodeColorStyle == ReaderChromocodeColorStyle.COLOR_BACKGROUND
    val separatorColor = if (palette.isDark) Color.Black else Color(0xFF141414)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(wordGapDp.dp),
            verticalArrangement = Arrangement.spacedBy(if (useBackgroundCells) 4.dp else 2.dp),
        ) {
            if (validAlignment != null) {
                validAlignment.insertions
                    .filter { it.afterSourceWordIndex == -1 }
                    .sortedBy { it.targetWordIndex }
                    .forEach { insertion ->
                        val targetWord = targetWords.getOrNull(insertion.targetWordIndex) ?: return@forEach
                        if (useBackgroundCells) {
                            val overflow = ReaderChromocodeEngine.encodeWord(
                                sourceWord = "",
                                targetWords = listOf(targetWord),
                                mode = chromocodeMode,
                            ).overflow
                            ChromocodeColoredCellsWord(
                                targetIndices = listOf(insertion.targetWordIndex),
                                glyphs = emptyList(),
                                overflow = overflow,
                                fontFamily = fontFamily,
                                fontSizeSp = fontSizeSp,
                                textColor = palette.ink,
                                orderColor = palette.activeBorder,
                                separatorColor = separatorColor,
                            )
                        } else {
                            Text(
                                text = buildChromocodeInsertionAnnotatedWord(
                                    targetWordIndex = insertion.targetWordIndex,
                                    targetWord = targetWord,
                                    mode = chromocodeMode,
                                    fontSizeSp = fontSizeSp,
                                    orderColor = palette.activeBorder,
                                    dotColor = dotColor,
                                    colorStyle = preferences.chromocodeColorStyle,
                                ),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = fontFamily,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.24f).sp,
                                    color = palette.ink,
                                ),
                            )
                        }
                    }
            }
            words.forEachIndexed { idx, word ->
                val isCurrent = idx == safeWordIdx && !state.blockCompleted
                val recordedMs = state.wordDurationsMs[idx]
                val timerLabel = when {
                    isCurrent -> ReaderWordEngine.formatWordSeconds(state.wordElapsedMs).replace(" s", "s")
                    recordedMs != null -> ReaderWordEngine.formatWordSeconds(recordedMs).replace(" s", "s")
                    else -> null
                }
                val targetIndices = validAlignment
                    ?.sourceWordToTargetWordIndices
                    ?.getOrNull(idx)
                    ?.filter { it in targetWords.indices }
                    ?.distinct()
                    ?.sorted()
                    .orEmpty()
                val latestOnSelectWord by rememberUpdatedState(onSelectWord)
                val latestOnWordTranslationClick by rememberUpdatedState(onWordTranslationClick)
                val latestTargetIndices by rememberUpdatedState(targetIndices)
                val doubleTapEnabled = preferences.showWordTranslationOnClick && onWordTranslationClick != null
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .pointerInput(idx, word, doubleTapEnabled) {
                            detectTapGestures(
                                onTap = { latestOnSelectWord(idx) },
                                onDoubleTap = if (doubleTapEnabled) {
                                    { latestOnWordTranslationClick?.invoke(idx, word, latestTargetIndices) }
                                } else {
                                    null
                                },
                            )
                        }
                        .testTag("reader_word_$idx"),
                ) {
                    if (isCurrent && wordTimerStateFlow != null) {
                        CurrentWordTimerLabel(
                            timerFlow = wordTimerStateFlow,
                            color = palette.activeBorder,
                        )
                    } else if (timerLabel != null) {
                        Text(
                            text = timerLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                color = if (isCurrent) palette.activeBorder else palette.muted,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    val isTtsWord = idx == ttsHighlightedWordIndex
                    val isTtsSentence = ttsHighlightedSentenceRange != null && idx in ttsHighlightedSentenceRange
                    Surface(
                        color = when {
                            isTtsWord -> palette.activeBorder.copy(alpha = 0.24f)
                            isCurrent -> palette.activeBg
                            isTtsSentence -> palette.activeBorder.copy(alpha = 0.16f)
                            else -> Color.Transparent
                        },
                        shape = RoundedCornerShape(5.dp),
                        border = when {
                            isTtsWord -> BorderStroke(2.dp, palette.activeBorder)
                            isCurrent -> BorderStroke(1.5.dp, palette.activeBorder)
                            isTtsSentence -> BorderStroke(1.dp, palette.activeBorder.copy(alpha = 0.55f))
                            else -> null
                        },
                    ) {
                        if (preferences.chromocodeEnabled && useBackgroundCells) {
                            val encoded = if (validAlignment != null && targetIndices.isNotEmpty()) {
                                ReaderChromocodeEngine.encodeWord(
                                    sourceWord = word,
                                    targetWords = targetIndices.map(targetWords::get),
                                    mode = chromocodeMode,
                                )
                            } else {
                                null
                            }
                            ChromocodeColoredCellsWord(
                                targetIndices = targetIndices,
                                glyphs = encoded?.glyphs ?: word.map { ChromocodeGlyph(it) },
                                overflow = encoded?.overflow.orEmpty(),
                                fontFamily = fontFamily,
                                fontSizeSp = fontSizeSp,
                                textColor = if (isCurrent) palette.ink else palette.ink.copy(alpha = 0.90f),
                                orderColor = palette.activeBorder,
                                separatorColor = separatorColor,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                showOrderBadge = preferences.chromocodeShowOrderNumbers,
                                orderNumber = idx + 1,
                                useDefaultBgForUncolored = preferences.chromocodeUseDefaultBgForUncolored,
                                defaultUncoloredBgColor = Color(
                                    com.example.data.model.parseChromocodeBgArgb(preferences.chromocodeDefaultBgHex),
                                ),
                                modifier = Modifier.padding(
                                    horizontal = if (isCurrent) 3.dp else 0.dp,
                                    vertical = 1.dp,
                                ),
                            )
                        } else if (validAlignment != null) {
                            val encoded = if (targetIndices.isNotEmpty()) {
                                ReaderChromocodeEngine.encodeWord(
                                    sourceWord = word,
                                    targetWords = targetIndices.map(targetWords::get),
                                    mode = chromocodeMode,
                                )
                            } else {
                                null
                            }
                            val wordText = if (encoded != null) {
                                val colored = buildChromocodeAnnotatedWord(
                                    sourceWord = word,
                                    targetIndices = targetIndices,
                                    targetWords = targetWords,
                                    mode = chromocodeMode,
                                    fontSizeSp = fontSizeSp,
                                    orderColor = palette.activeBorder,
                                    dotColor = dotColor,
                                    colorStyle = preferences.chromocodeColorStyle,
                                )
                                val sepIdx = colored.text.indexOf('\u2009')
                                if (sepIdx >= 0 && targetIndices.isNotEmpty()) {
                                    colored.subSequence(sepIdx + 1, colored.length)
                                } else {
                                    colored
                                }
                            } else {
                                buildAnnotatedString { append(word) }
                            }
                            val showSup = preferences.chromocodeEnabled && preferences.chromocodeShowOrderNumbers
                            val topReserveDp = if (showSup) (fontSizeSp * 0.44f).coerceIn(7f, 11f) else 0f
                            Box(
                                modifier = Modifier
                                    .padding(
                                        horizontal = if (isCurrent) 3.dp else 0.dp,
                                        vertical = 1.dp,
                                    )
                                    .padding(top = topReserveDp.dp),
                            ) {
                                Text(
                                    text = wordText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = fontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.24f).sp,
                                        color = if (isCurrent) palette.ink else palette.ink.copy(alpha = 0.90f),
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                )
                                if (showSup) {
                                    ChromocodeSuperscriptNumber(
                                        text = (idx + 1).toString(),
                                        fontSizeSp = fontSizeSp,
                                        color = palette.activeBorder,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .offset(x = 0.5.dp, y = (-topReserveDp).dp),
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = buildAnnotatedString { append(word) },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = fontFamily,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.24f).sp,
                                    color = if (isCurrent) palette.ink else palette.ink.copy(alpha = 0.90f),
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                ),
                                modifier = Modifier.padding(
                                    horizontal = if (isCurrent) 3.dp else 0.dp,
                                    vertical = 1.dp,
                                ),
                            )
                        }
                    }
                }
                if (validAlignment != null) {
                    validAlignment.insertions
                        .filter { it.afterSourceWordIndex == idx }
                        .sortedBy { it.targetWordIndex }
                        .forEach { insertion ->
                            val targetWord = targetWords.getOrNull(insertion.targetWordIndex) ?: return@forEach
                            if (useBackgroundCells) {
                                val overflow = ReaderChromocodeEngine.encodeWord(
                                    sourceWord = "",
                                    targetWords = listOf(targetWord),
                                    mode = chromocodeMode,
                                ).overflow
                                ChromocodeColoredCellsWord(
                                    targetIndices = listOf(insertion.targetWordIndex),
                                    glyphs = emptyList(),
                                    overflow = overflow,
                                    fontFamily = fontFamily,
                                    fontSizeSp = fontSizeSp,
                                    textColor = palette.ink,
                                    orderColor = palette.activeBorder,
                                    separatorColor = separatorColor,
                                )
                            } else {
                                Text(
                                    text = buildChromocodeInsertionAnnotatedWord(
                                        targetWordIndex = insertion.targetWordIndex,
                                        targetWord = targetWord,
                                        mode = chromocodeMode,
                                        fontSizeSp = fontSizeSp,
                                        orderColor = palette.activeBorder,
                                        dotColor = dotColor,
                                        colorStyle = preferences.chromocodeColorStyle,
                                    ),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = fontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.24f).sp,
                                        color = palette.ink,
                                    ),
                                )
                            }
                        }
                }
            }
        }
        if (chromocodeUnavailableNotice != null) {
            Text(
                text = chromocodeUnavailableNotice,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted,
                ),
                modifier = Modifier.testTag("reader_chromocode_unavailable_notice"),
            )
        }
    }
}

/**
 * Slim single-row playback/word-stepping bar (prev, pause/resume, next, repeat, timer & score).
 * Replaces the oversized standalone word card so reading text gets maximum vertical space.
 */
@Composable
fun ReaderWordControlsBar(
    segment: ReaderSegment,
    state: ReaderUiState,
    preferences: ReaderPreferences,
    palette: ReaderPalette,
    onPreviousWord: () -> Unit,
    onAdvanceWord: () -> Unit,
    onTogglePause: () -> Unit,
    onRepeatBlock: () -> Unit,
    modifier: Modifier = Modifier,
    wordTimerStateFlow: StateFlow<ReaderWordTimerState>? = null,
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
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_word_practice_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onPreviousWord,
                    enabled = safeWordIdx > 0,
                    modifier = Modifier.testTag("reader_word_prev_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Palavra anterior",
                        tint = if (safeWordIdx > 0) palette.ink else palette.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }

                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("reader_word_pause_button"),
                ) {
                    Icon(
                        if (state.isWordStudyPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (state.isWordStudyPaused) "Retomar" else "Pausar",
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }

                OutlinedButton(
                    onClick = onAdvanceWord,
                    enabled = !state.blockCompleted,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(30.dp)
                        .testTag("reader_word_next_button"),
                ) {
                    Text(
                        if (safeWordIdx >= words.lastIndex) "Fim" else "Próx.",
                        color = if (state.blockCompleted) palette.muted else palette.ink,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Avançar palavra",
                        tint = if (state.blockCompleted) palette.muted else palette.ink,
                        modifier = Modifier.size(15.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (wordTimerStateFlow != null) {
                        BlockTimerSummaryText(
                            timerFlow = wordTimerStateFlow,
                            blockCompleted = state.blockCompleted,
                            safeWordIdx = safeWordIdx,
                            wordCount = words.size,
                            color = palette.ink,
                        )
                    } else {
                        val primary = if (state.blockCompleted) {
                            "Fim · ${ReaderWordEngine.formatBlockSeconds(state.blockElapsedMs)}"
                        } else {
                            "${safeWordIdx + 1}/${words.size} · ${ReaderWordEngine.formatBlockSeconds(state.blockElapsedMs)}"
                        }
                        Text(
                            text = primary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = palette.ink,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (stats.bestRecordMs != null || stats.repetitions > 0) {
                        Text(
                            text = ReaderWordEngine.formatBlockStatsSummary(stats),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 8.sp,
                                color = palette.muted,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("reader_block_stats_summary"),
                        )
                    }
                }

                if (preferences.autoAdvanceEnabled) {
                    val scoreColor = when {
                        state.sessionScore > 0 -> greenAccent
                        state.sessionScore < 0 -> redAccent
                        else -> palette.muted
                    }
                    val sign = if (state.sessionScore > 0) "+" else ""
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = scoreColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("reader_session_score_badge"),
                    ) {
                        Text(
                            text = "$sign${state.sessionScore}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = scoreColor,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onRepeatBlock,
                    modifier = Modifier.testTag("reader_block_repeat_button"),
                ) {
                    Icon(
                        Icons.Default.Replay,
                        contentDescription = "Repetir bloco",
                        tint = palette.muted,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            AnimatedVisibility(visible = preferences.autoAdvanceEnabled && !state.blockCompleted) {
                if (wordTimerStateFlow != null) {
                    WordPacingProgressBar(
                        timerFlow = wordTimerStateFlow,
                        limitMs = limitMs,
                        color = if (state.isWordStudyPaused) palette.muted else greenAccent,
                        trackColor = palette.border,
                    )
                } else {
                    val frac = (state.wordElapsedMs.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .testTag("reader_word_pacing_progress"),
                        color = if (state.isWordStudyPaused) palette.muted else greenAccent,
                        trackColor = palette.border,
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrentWordTimerLabel(
    timerFlow: StateFlow<ReaderWordTimerState>,
    color: Color,
) {
    val timer by timerFlow.collectAsStateWithLifecycle()
    Text(
        text = ReaderWordEngine.formatWordSeconds(timer.wordElapsedMs).replace(" s", "s"),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFontFamily,
            fontSize = 8.sp,
            lineHeight = 10.sp,
            color = color,
            fontWeight = FontWeight.Bold,
        ),
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun BlockTimerSummaryText(
    timerFlow: StateFlow<ReaderWordTimerState>,
    blockCompleted: Boolean,
    safeWordIdx: Int,
    wordCount: Int,
    color: Color,
) {
    val timer by timerFlow.collectAsStateWithLifecycle()
    val primary = if (blockCompleted) {
        "Fim · ${ReaderWordEngine.formatBlockSeconds(timer.blockElapsedMs)}"
    } else {
        "${safeWordIdx + 1}/$wordCount · ${ReaderWordEngine.formatBlockSeconds(timer.blockElapsedMs)}"
    }
    Text(
        text = primary,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            color = color,
            fontWeight = FontWeight.SemiBold,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun WordPacingProgressBar(
    timerFlow: StateFlow<ReaderWordTimerState>,
    limitMs: Long,
    color: Color,
    trackColor: Color,
) {
    val timer by timerFlow.collectAsStateWithLifecycle()
    val frac = (timer.wordElapsedMs.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
    LinearProgressIndicator(
        progress = { frac },
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .testTag("reader_word_pacing_progress"),
        color = color,
        trackColor = trackColor,
    )
}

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
    val safeWordIdx = state.activeWordIndex.coerceIn(0, words.lastIndex)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ReaderWordControlsBar(
            segment = segment,
            state = state,
            preferences = preferences,
            palette = palette,
            onPreviousWord = onPreviousWord,
            onAdvanceWord = onAdvanceWord,
            onTogglePause = onTogglePause,
            onRepeatBlock = onRepeatBlock,
        )
        ReaderInteractiveWordFlow(
            words = words,
            safeWordIdx = safeWordIdx,
            state = state,
            preferences = preferences,
            palette = palette,
            fontFamily = fontFamily,
            onSelectWord = onSelectWord,
        )
    }
}
