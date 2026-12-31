package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderWordAlignment
import com.example.data.reader.ChromocodeGlyph
import com.example.data.reader.ChromocodeLetterStyle
import com.example.data.reader.ReaderChromocodeEngine
import com.example.data.reader.ReaderWordEngine

/** Neutral medium gray background applied to words/letters without a Chromocode color. */
val CHROMOCODE_DEFAULT_UNCOLORED_BG = Color(0xFF5A5A5A)

data class ChromocodeDisplayToken(
    val sourceWord: String,
    val targetIndices: List<Int>,
    val glyphs: List<ChromocodeGlyph>,
    val overflow: List<ChromocodeGlyph>,
    val isInsertion: Boolean = false,
)

/**
 * Returns a high-contrast ink color (dark or near-white) for a Chromocode background cell
 * or legend tile based on the average relative luminance of its tones.
 */
fun chromocodeContrastTextColor(style: ChromocodeLetterStyle): Color {
    val upper = Color(style.upperTone.argb)
    val lower = Color(style.lowerTone.argb)
    val avgLuminance = (relativeLuminance(upper) + relativeLuminance(lower)) / 2f
    return if (avgLuminance > 0.30f) Color(0xFF0A0A0A) else Color(0xFFFAFAFA)
}

private fun relativeLuminance(color: Color): Float =
    0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

/**
 * Builds ordered Chromocode display tokens strictly from the original/source text
 * aligned with [translatedText]. Returns null when [alignment] is missing or invalid.
 */
fun buildChromocodeDisplayTokens(
    sourceText: String,
    translatedText: String,
    alignment: ReaderWordAlignment?,
    mode: ReaderChromocodeMode,
): List<ChromocodeDisplayToken>? {
    val sourceWords = ReaderWordEngine.splitIntoWords(sourceText)
    val targetWords = ReaderWordEngine.splitIntoWords(translatedText)
    if (!ReaderChromocodeEngine.isValidAlignment(alignment, sourceWords.size, targetWords.size)) {
        return null
    }
    val validAlignment = alignment ?: return null
    val insertions = validAlignment.insertions.groupBy { it.afterSourceWordIndex }
    val matches = Regex("\\S+").findAll(sourceText).toList()
    if (matches.size != sourceWords.size) return null

    val tokens = mutableListOf<ChromocodeDisplayToken>()
    insertions[-1].orEmpty().sortedBy { it.targetWordIndex }.forEach { insertion ->
        val targetWord = targetWords.getOrNull(insertion.targetWordIndex) ?: return@forEach
        val encoded = ReaderChromocodeEngine.encodeWord(
            sourceWord = "",
            targetWords = listOf(targetWord),
            mode = mode,
        )
        tokens.add(
            ChromocodeDisplayToken(
                sourceWord = "",
                targetIndices = listOf(insertion.targetWordIndex),
                glyphs = emptyList(),
                overflow = encoded.overflow,
                isInsertion = true,
            ),
        )
    }

    matches.forEachIndexed { sourceIndex, match ->
        val targetIndices = validAlignment.sourceWordToTargetWordIndices[sourceIndex]
            .filter { it in targetWords.indices }
            .distinct()
            .sorted()
        val encoded = if (targetIndices.isNotEmpty()) {
            ReaderChromocodeEngine.encodeWord(
                sourceWord = match.value,
                targetWords = targetIndices.map(targetWords::get),
                mode = mode,
            )
        } else {
            null
        }
        tokens.add(
            ChromocodeDisplayToken(
                sourceWord = match.value,
                targetIndices = targetIndices,
                glyphs = encoded?.glyphs ?: match.value.map { ChromocodeGlyph(it) },
                overflow = encoded?.overflow.orEmpty(),
                isInsertion = false,
            ),
        )
        insertions[sourceIndex].orEmpty().sortedBy { it.targetWordIndex }.forEach { insertion ->
            val targetWord = targetWords.getOrNull(insertion.targetWordIndex) ?: return@forEach
            val insertionEncoded = ReaderChromocodeEngine.encodeWord(
                sourceWord = "",
                targetWords = listOf(targetWord),
                mode = mode,
            )
            tokens.add(
                ChromocodeDisplayToken(
                    sourceWord = "",
                    targetIndices = listOf(insertion.targetWordIndex),
                    glyphs = emptyList(),
                    overflow = insertionEncoded.overflow,
                    isInsertion = true,
                ),
            )
        }
    }
    return tokens
}

fun buildChromocodeAnnotatedText(
    sourceText: String,
    translatedText: String,
    alignment: ReaderWordAlignment,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
    extraSpaceSp: Float = 0f,
    dotColor: Color = Color.Black,
    colorStyle: ReaderChromocodeColorStyle = ReaderChromocodeColorStyle.COLOR_LETTERS,
): AnnotatedString {
    val sourceWords = ReaderWordEngine.splitIntoWords(sourceText)
    val targetWords = ReaderWordEngine.splitIntoWords(translatedText)
    if (!ReaderChromocodeEngine.isValidAlignment(alignment, sourceWords.size, targetWords.size)) {
        return AnnotatedString(sourceText)
    }

    val insertions = alignment.insertions.groupBy { it.afterSourceWordIndex }
    val matches = Regex("\\S+").findAll(sourceText).toList()
    if (matches.size != sourceWords.size) return AnnotatedString(sourceText)

    return buildAnnotatedString {
        appendInsertions(
            insertions = insertions[-1].orEmpty(),
            targetWords = targetWords,
            mode = mode,
            fontSizeSp = fontSizeSp,
            orderColor = orderColor,
            dotColor = dotColor,
            colorStyle = colorStyle,
        )
        var lastEnd = 0
        matches.forEachIndexed { sourceIndex, match ->
            appendOriginalGap(sourceText.substring(lastEnd, match.range.first), extraSpaceSp)
            val targetIndices = alignment.sourceWordToTargetWordIndices[sourceIndex]
                .filter { it in targetWords.indices }
                .distinct()
                .sorted()
            appendEncodedWord(
                sourceWord = match.value,
                targetIndices = targetIndices,
                targetWords = targetWords,
                mode = mode,
                fontSizeSp = fontSizeSp,
                orderColor = orderColor,
                dotColor = dotColor,
                colorStyle = colorStyle,
            )
            appendInsertions(
                insertions = insertions[sourceIndex].orEmpty(),
                targetWords = targetWords,
                mode = mode,
                fontSizeSp = fontSizeSp,
                orderColor = orderColor,
                dotColor = dotColor,
                colorStyle = colorStyle,
            )
            lastEnd = match.range.last + 1
        }
        appendOriginalGap(sourceText.substring(lastEnd), extraSpaceSp)
    }
}

fun buildChromocodeInsertionAnnotatedWord(
    targetWordIndex: Int,
    targetWord: String,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
    dotColor: Color = Color.Black,
    colorStyle: ReaderChromocodeColorStyle = ReaderChromocodeColorStyle.COLOR_LETTERS,
): AnnotatedString = buildAnnotatedString {
    appendOrderBadge(listOf(targetWordIndex), fontSizeSp, orderColor)
    ReaderChromocodeEngine.encodeWord(
        sourceWord = "",
        targetWords = listOf(targetWord),
        mode = mode,
    ).overflow.forEach { appendGlyph(it, dotColor, colorStyle) }
}

fun buildChromocodeAnnotatedWord(
    sourceWord: String,
    targetIndices: List<Int>,
    targetWords: List<String>,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
    dotColor: Color = Color.Black,
    colorStyle: ReaderChromocodeColorStyle = ReaderChromocodeColorStyle.COLOR_LETTERS,
): AnnotatedString = buildAnnotatedString {
    appendEncodedWord(
        sourceWord = sourceWord,
        targetIndices = targetIndices.filter { it in targetWords.indices }.distinct().sorted(),
        targetWords = targetWords,
        mode = mode,
        fontSizeSp = fontSizeSp,
        orderColor = orderColor,
        dotColor = dotColor,
        colorStyle = colorStyle,
    )
}

/**
 * Renders a full source paragraph in `COLOR_BACKGROUND` mode using per-letter colored cells
 * separated by dark/black borders & gaps so the paragraph background itself stays clean.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderChromocodeParagraphCells(
    sourceText: String,
    translatedText: String,
    alignment: ReaderWordAlignment,
    mode: ReaderChromocodeMode,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    wordGapDp: Float,
    palette: ReaderPalette,
    fontWeight: FontWeight = FontWeight.Normal,
    showOrderNumbers: Boolean = true,
    useDefaultBgForUncolored: Boolean = true,
    defaultUncoloredBgColor: Color = CHROMOCODE_DEFAULT_UNCOLORED_BG,
    highlightedWordIndex: Int? = null,
    highlightedSentenceRange: IntRange? = null,
    onWordClick: ((sourceWordIndex: Int, sourceWord: String, targetIndices: List<Int>) -> Unit)? = null,
    onWordDoubleClick: ((sourceWordIndex: Int, sourceWord: String, targetIndices: List<Int>) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = remember(sourceText, translatedText, alignment, mode) {
        buildChromocodeDisplayTokens(
            sourceText = sourceText,
            translatedText = translatedText,
            alignment = alignment,
            mode = mode,
        )
    } ?: return

    val sourceOrders = remember(tokens) {
        var nextOrder = 1
        tokens.map { token ->
            if (token.isInsertion) null else nextOrder++
        }
    }

    val latestOnWordClick by rememberUpdatedState(onWordClick)
    val latestOnWordDoubleClick by rememberUpdatedState(onWordDoubleClick)
    val hasClick = onWordClick != null
    val hasDoubleClick = onWordDoubleClick != null
    val separatorColor = if (palette.isDark) Color.Black else Color(0xFF141414)
    val baseStyle = remember(fontFamily, fontSizeSp, fontWeight) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.18f).sp,
            fontWeight = fontWeight,
        )
    }
    val outlineStyle = remember(baseStyle) {
        baseStyle.copy(
            color = Color.Black,
            fontWeight = FontWeight.Medium,
            drawStyle = Stroke(width = 2.6f, join = StrokeJoin.Round),
        )
    }
    val fillStyle = remember(baseStyle) {
        baseStyle.copy(
            color = Color.White,
            fontWeight = FontWeight.Medium,
        )
    }

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_chromocode_background_cells"),
        horizontalArrangement = Arrangement.spacedBy(wordGapDp.dp),
        verticalArrangement = Arrangement.spacedBy(if (showOrderNumbers) 4.dp else 6.dp),
    ) {
        tokens.forEachIndexed { idx, token ->
            val orderNum = sourceOrders[idx]
            val wordIndex = orderNum?.minus(1)
            val isWordHit = wordIndex != null && wordIndex == highlightedWordIndex
            val isSentenceHit = wordIndex != null &&
                highlightedSentenceRange != null &&
                wordIndex in highlightedSentenceRange
            ChromocodeCellsWordItem(
                token = token,
                orderNum = orderNum,
                isWordHit = isWordHit,
                isSentenceHit = isSentenceHit,
                baseStyle = baseStyle,
                fontFamily = fontFamily,
                fontSizeSp = fontSizeSp,
                textColor = palette.ink,
                orderColor = palette.activeBorder,
                separatorColor = separatorColor,
                fontWeight = fontWeight,
                showOrderNumbers = showOrderNumbers,
                useDefaultBgForUncolored = useDefaultBgForUncolored,
                defaultUncoloredBgColor = defaultUncoloredBgColor,
                hasClick = hasClick,
                hasDoubleClick = hasDoubleClick,
                onWordClickProvider = { latestOnWordClick },
                onWordDoubleClickProvider = { latestOnWordDoubleClick },
                outlineStyle = outlineStyle,
                fillStyle = fillStyle,
            )
        }
    }
}

@Composable
private fun ChromocodeCellsWordItem(
    token: ChromocodeDisplayToken,
    orderNum: Int?,
    isWordHit: Boolean,
    isSentenceHit: Boolean,
    baseStyle: TextStyle,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    textColor: Color,
    orderColor: Color,
    separatorColor: Color,
    fontWeight: FontWeight,
    showOrderNumbers: Boolean,
    useDefaultBgForUncolored: Boolean,
    defaultUncoloredBgColor: Color,
    hasClick: Boolean,
    hasDoubleClick: Boolean,
    onWordClickProvider: () -> ((Int, String, List<Int>) -> Unit)?,
    onWordDoubleClickProvider: () -> ((Int, String, List<Int>) -> Unit)?,
    outlineStyle: TextStyle,
    fillStyle: TextStyle,
) {
    val highlightMod = when {
        isWordHit -> Modifier
            .background(orderColor.copy(alpha = 0.24f), RoundedCornerShape(5.dp))
            .border(2.dp, orderColor, RoundedCornerShape(5.dp))
            .padding(1.dp)
        isSentenceHit -> Modifier
            .background(orderColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
            .border(1.dp, orderColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(1.dp)
        else -> Modifier
    }
    val canTap = !token.isInsertion && orderNum != null
    val tapHandler: (() -> Unit)? = if (hasClick && canTap) {
        remember(orderNum, token.sourceWord, token.targetIndices) {
            { onWordClickProvider()?.invoke(orderNum - 1, token.sourceWord, token.targetIndices) }
        }
    } else {
        null
    }
    val doubleTapHandler: (() -> Unit)? = if (hasDoubleClick && canTap) {
        remember(orderNum, token.sourceWord, token.targetIndices) {
            { onWordDoubleClickProvider()?.invoke(orderNum - 1, token.sourceWord, token.targetIndices) }
        }
    } else {
        null
    }
    ChromocodeColoredCellsWord(
        targetIndices = token.targetIndices,
        glyphs = token.glyphs,
        overflow = token.overflow,
        fontFamily = fontFamily,
        fontSizeSp = fontSizeSp,
        textColor = textColor,
        orderColor = orderColor,
        separatorColor = separatorColor,
        fontWeight = fontWeight,
        showOrderBadge = showOrderNumbers && orderNum != null,
        orderNumber = orderNum,
        useDefaultBgForUncolored = useDefaultBgForUncolored,
        defaultUncoloredBgColor = defaultUncoloredBgColor,
        onWordTap = tapHandler,
        onWordDoubleTap = doubleTapHandler,
        modifier = highlightMod,
        cachedBaseStyle = baseStyle,
        cachedOutlineStyle = outlineStyle,
        cachedFillStyle = fillStyle,
    )
}

/**
 * Renders a Chromocode paragraph in `COLOR_LETTERS` mode per word so superscript order numbers
 * sit directly above the first letter (not before the word) and individual word taps stay distinct
 * from scrolling gestures.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderChromocodeLettersParagraph(
    sourceText: String,
    translatedText: String,
    alignment: ReaderWordAlignment,
    mode: ReaderChromocodeMode,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    wordGapDp: Float,
    palette: ReaderPalette,
    fontWeight: FontWeight = FontWeight.Normal,
    showOrderNumbers: Boolean = true,
    highlightedWordIndex: Int? = null,
    highlightedSentenceRange: IntRange? = null,
    onWordClick: ((sourceWordIndex: Int, sourceWord: String, targetIndices: List<Int>) -> Unit)? = null,
    onWordDoubleClick: ((sourceWordIndex: Int, sourceWord: String, targetIndices: List<Int>) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = remember(sourceText, translatedText, alignment, mode) {
        buildChromocodeDisplayTokens(
            sourceText = sourceText,
            translatedText = translatedText,
            alignment = alignment,
            mode = mode,
        )
    } ?: return
    val dotColor = if (palette.isDark) Color.White else Color.Black
    val sourceOrders = remember(tokens) {
        var nextOrder = 1
        tokens.map { token ->
            if (token.isInsertion) null else nextOrder++
        }
    }

    val latestOnWordClick by rememberUpdatedState(onWordClick)
    val latestOnWordDoubleClick by rememberUpdatedState(onWordDoubleClick)
    val hasClick = onWordClick != null
    val hasDoubleClick = onWordDoubleClick != null
    val textStyle = remember(fontFamily, fontSizeSp, fontWeight, palette.ink) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.24f).sp,
            fontWeight = fontWeight,
            color = palette.ink,
        )
    }

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_chromocode_letters_flow"),
        horizontalArrangement = Arrangement.spacedBy(wordGapDp.dp),
        verticalArrangement = Arrangement.spacedBy(if (showOrderNumbers) 4.dp else 6.dp),
    ) {
        tokens.forEachIndexed { idx, token ->
            val orderNum = sourceOrders[idx]
            val wordIndex = orderNum?.minus(1)
            val isWordHit = wordIndex != null && wordIndex == highlightedWordIndex
            val isSentenceHit = wordIndex != null &&
                highlightedSentenceRange != null &&
                wordIndex in highlightedSentenceRange
            ChromocodeLettersWordItem(
                token = token,
                orderNum = orderNum,
                isWordHit = isWordHit,
                isSentenceHit = isSentenceHit,
                fontSizeSp = fontSizeSp,
                dotColor = dotColor,
                orderColor = palette.activeBorder,
                textStyle = textStyle,
                showOrderNumbers = showOrderNumbers,
                hasClick = hasClick,
                hasDoubleClick = hasDoubleClick,
                onWordClickProvider = { latestOnWordClick },
                onWordDoubleClickProvider = { latestOnWordDoubleClick },
            )
        }
    }
}

@Composable
private fun ChromocodeLettersWordItem(
    token: ChromocodeDisplayToken,
    orderNum: Int?,
    isWordHit: Boolean,
    isSentenceHit: Boolean,
    fontSizeSp: Float,
    dotColor: Color,
    orderColor: Color,
    textStyle: TextStyle,
    showOrderNumbers: Boolean,
    hasClick: Boolean,
    hasDoubleClick: Boolean,
    onWordClickProvider: () -> ((Int, String, List<Int>) -> Unit)?,
    onWordDoubleClickProvider: () -> ((Int, String, List<Int>) -> Unit)?,
) {
    val highlightMod = when {
        isWordHit -> Modifier
            .background(orderColor.copy(alpha = 0.24f), RoundedCornerShape(5.dp))
            .border(2.dp, orderColor, RoundedCornerShape(5.dp))
            .padding(horizontal = 2.dp)
        isSentenceHit -> Modifier
            .background(orderColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
            .border(1.dp, orderColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(horizontal = 1.dp)
        else -> Modifier
    }
    val annotatedWord = remember(token, dotColor) {
        buildAnnotatedString {
            token.glyphs.forEach { appendGlyph(it, dotColor, ReaderChromocodeColorStyle.COLOR_LETTERS) }
            token.overflow.forEach { appendGlyph(it, dotColor, ReaderChromocodeColorStyle.COLOR_LETTERS) }
        }
    }
    val hasTap = hasClick && !token.isInsertion && orderNum != null
    val hasDoubleTap = hasDoubleClick && !token.isInsertion && orderNum != null
    val tapModifier = if (hasTap || hasDoubleTap) {
        Modifier.pointerInput(hasTap, hasDoubleTap, token.sourceWord, orderNum, token.targetIndices) {
            detectTapGestures(
                onTap = if (hasTap && orderNum != null) {
                    { onWordClickProvider()?.invoke(orderNum - 1, token.sourceWord, token.targetIndices) }
                } else {
                    null
                },
                onDoubleTap = if (hasDoubleTap && orderNum != null) {
                    { onWordDoubleClickProvider()?.invoke(orderNum - 1, token.sourceWord, token.targetIndices) }
                } else {
                    null
                },
            )
        }
    } else {
        Modifier
    }
    val showSup = showOrderNumbers && orderNum != null
    val topReserveDp = if (showSup) (fontSizeSp * 0.44f).coerceIn(7f, 11f) else 0f
    Box(
        modifier = tapModifier
            .then(highlightMod)
            .padding(top = topReserveDp.dp),
    ) {
        Text(
            text = annotatedWord,
            style = textStyle,
        )
        if (showSup && orderNum != null) {
            ChromocodeSuperscriptNumber(
                text = orderNum.toString(),
                fontSizeSp = fontSizeSp,
                color = orderColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 0.5.dp, y = (-topReserveDp).dp),
            )
        }
    }
}

/**
 * Renders unaligned/untranslated source words with the neutral gray (#5A5A5A) default background
 * so every word has a background when Chromocode default background is ON.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderUnalignedGrayParagraph(
    sourceText: String,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    wordGapDp: Float,
    palette: ReaderPalette,
    fontWeight: FontWeight = FontWeight.Normal,
    showOrderNumbers: Boolean = true,
    useDefaultBgForUncolored: Boolean = true,
    defaultUncoloredBgColor: Color = CHROMOCODE_DEFAULT_UNCOLORED_BG,
    highlightedWordIndex: Int? = null,
    highlightedSentenceRange: IntRange? = null,
    onWordClick: ((sourceWordIndex: Int, sourceWord: String) -> Unit)? = null,
    onWordDoubleClick: ((sourceWordIndex: Int, sourceWord: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val words = remember(sourceText) { ReaderWordEngine.splitIntoWords(sourceText) }
    val latestOnWordClick by rememberUpdatedState(onWordClick)
    val latestOnWordDoubleClick by rememberUpdatedState(onWordDoubleClick)
    val hasClick = onWordClick != null
    val hasDoubleClick = onWordDoubleClick != null
    val separatorColor = if (palette.isDark) Color.Black else Color(0xFF141414)
    val baseStyle = remember(fontFamily, fontSizeSp, fontWeight) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.18f).sp,
            fontWeight = fontWeight,
        )
    }
    val outlineStyle = remember(baseStyle) {
        baseStyle.copy(
            color = Color.Black,
            fontWeight = FontWeight.Medium,
            drawStyle = Stroke(width = 2.6f, join = StrokeJoin.Round),
        )
    }
    val fillStyle = remember(baseStyle) {
        baseStyle.copy(
            color = Color.White,
            fontWeight = FontWeight.Medium,
        )
    }
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_chromocode_unaligned_cells"),
        horizontalArrangement = Arrangement.spacedBy(wordGapDp.dp),
        verticalArrangement = Arrangement.spacedBy(if (showOrderNumbers) 4.dp else 6.dp),
    ) {
        words.forEachIndexed { idx, word ->
            UnalignedGrayWordItem(
                idx = idx,
                word = word,
                isWordHit = idx == highlightedWordIndex,
                isSentenceHit = highlightedSentenceRange != null && idx in highlightedSentenceRange,
                baseStyle = baseStyle,
                outlineStyle = outlineStyle,
                fillStyle = fillStyle,
                fontFamily = fontFamily,
                fontSizeSp = fontSizeSp,
                textColor = palette.ink,
                orderColor = palette.activeBorder,
                separatorColor = separatorColor,
                fontWeight = fontWeight,
                showOrderNumbers = showOrderNumbers,
                useDefaultBgForUncolored = useDefaultBgForUncolored,
                defaultUncoloredBgColor = defaultUncoloredBgColor,
                hasClick = hasClick,
                hasDoubleClick = hasDoubleClick,
                onWordClickProvider = { latestOnWordClick },
                onWordDoubleClickProvider = { latestOnWordDoubleClick },
            )
        }
    }
}

@Composable
private fun UnalignedGrayWordItem(
    idx: Int,
    word: String,
    isWordHit: Boolean,
    isSentenceHit: Boolean,
    baseStyle: TextStyle,
    outlineStyle: TextStyle,
    fillStyle: TextStyle,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    textColor: Color,
    orderColor: Color,
    separatorColor: Color,
    fontWeight: FontWeight,
    showOrderNumbers: Boolean,
    useDefaultBgForUncolored: Boolean,
    defaultUncoloredBgColor: Color,
    hasClick: Boolean,
    hasDoubleClick: Boolean,
    onWordClickProvider: () -> ((Int, String) -> Unit)?,
    onWordDoubleClickProvider: () -> ((Int, String) -> Unit)?,
) {
    val glyphs = remember(word) { word.map { ChromocodeGlyph(it) } }
    val highlightMod = when {
        isWordHit -> Modifier
            .background(orderColor.copy(alpha = 0.24f), RoundedCornerShape(5.dp))
            .border(2.dp, orderColor, RoundedCornerShape(5.dp))
            .padding(1.dp)
        isSentenceHit -> Modifier
            .background(orderColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
            .border(1.dp, orderColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(1.dp)
        else -> Modifier
    }
    val tapHandler: (() -> Unit)? = if (hasClick) {
        remember(idx, word) { { onWordClickProvider()?.invoke(idx, word) } }
    } else {
        null
    }
    val doubleTapHandler: (() -> Unit)? = if (hasDoubleClick) {
        remember(idx, word) { { onWordDoubleClickProvider()?.invoke(idx, word) } }
    } else {
        null
    }
    ChromocodeColoredCellsWord(
        targetIndices = emptyList(),
        glyphs = glyphs,
        overflow = emptyList(),
        fontFamily = fontFamily,
        fontSizeSp = fontSizeSp,
        textColor = textColor,
        orderColor = orderColor,
        separatorColor = separatorColor,
        fontWeight = fontWeight,
        showOrderBadge = showOrderNumbers,
        orderNumber = idx + 1,
        useDefaultBgForUncolored = useDefaultBgForUncolored,
        defaultUncoloredBgColor = defaultUncoloredBgColor,
        onWordTap = tapHandler,
        onWordDoubleTap = doubleTapHandler,
        modifier = highlightMod,
        cachedBaseStyle = baseStyle,
        cachedOutlineStyle = outlineStyle,
        cachedFillStyle = fillStyle,
    )
}

/**
 * Renders a small superscript order number (like ²) positioned directly above the first letter
 * of a word, never in front of it.
 */
@Composable
fun ChromocodeSuperscriptNumber(
    text: String,
    fontSizeSp: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val supFontSp = (fontSizeSp * 0.44f).coerceIn(7f, 10.5f)
    val strokeStyle = remember(supFontSp) {
        TextStyle(
            fontSize = supFontSp.sp,
            lineHeight = supFontSp.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black.copy(alpha = 0.72f),
            drawStyle = Stroke(width = 2.0f, join = StrokeJoin.Round),
        )
    }
    val fillStyle = remember(supFontSp, color) {
        TextStyle(
            fontSize = supFontSp.sp,
            lineHeight = supFontSp.sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
    Box(modifier = modifier) {
        Text(
            text = text,
            style = strokeStyle,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = text,
            style = fillStyle,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Renders a single word or insertion token with flush rectangular colored letter tiles:
 * white glyphs with crisp dark outline, top black-dot marker (white halo) for dotted codes,
 * solid blank colored rectangles for overflow letters, optional neutral gray (#5A5A5A)
 * background for uncolored letters/words, and optional superscript order number placed
 * directly above the first letter (never in front of the word).
 */
@Composable
fun ChromocodeColoredCellsWord(
    targetIndices: List<Int>,
    glyphs: List<ChromocodeGlyph>,
    overflow: List<ChromocodeGlyph>,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    textColor: Color,
    orderColor: Color,
    @Suppress("UNUSED_PARAMETER") separatorColor: Color,
    fontWeight: FontWeight = FontWeight.Normal,
    showOrderBadge: Boolean = false,
    orderNumber: Int? = null,
    useDefaultBgForUncolored: Boolean = true,
    defaultUncoloredBgColor: Color = CHROMOCODE_DEFAULT_UNCOLORED_BG,
    onWordTap: (() -> Unit)? = null,
    onWordDoubleTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    cachedBaseStyle: TextStyle? = null,
    cachedOutlineStyle: TextStyle? = null,
    cachedFillStyle: TextStyle? = null,
) {
    val baseStyle = cachedBaseStyle ?: remember(fontFamily, fontSizeSp, fontWeight) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.18f).sp,
            fontWeight = fontWeight,
        )
    }
    val outlineStyle = cachedOutlineStyle ?: remember(baseStyle) {
        baseStyle.copy(
            color = Color.Black,
            fontWeight = FontWeight.Medium,
            drawStyle = Stroke(width = 2.6f, join = StrokeJoin.Round),
        )
    }
    val fillStyle = cachedFillStyle ?: remember(baseStyle) {
        baseStyle.copy(
            color = Color.White,
            fontWeight = FontWeight.Medium,
        )
    }
    val badgeText = when {
        !showOrderBadge -> null
        orderNumber != null -> orderNumber.toString()
        targetIndices.isNotEmpty() -> targetIndices.joinToString("·") { (it + 1).toString() }
        else -> null
    }
    val topReserveDp = if (badgeText != null) (fontSizeSp * 0.44f).coerceIn(7f, 11f) else 0f
    val latestOnWordTap by rememberUpdatedState(onWordTap)
    val latestOnWordDoubleTap by rememberUpdatedState(onWordDoubleTap)
    val hasTapHandler = onWordTap != null
    val hasDoubleTapHandler = onWordDoubleTap != null
    val tapModifier = if (hasTapHandler || hasDoubleTapHandler) {
        Modifier.pointerInput(hasTapHandler, hasDoubleTapHandler) {
            detectTapGestures(
                onTap = if (hasTapHandler) ({ latestOnWordTap?.invoke() }) else null,
                onDoubleTap = if (hasDoubleTapHandler) ({ latestOnWordDoubleTap?.invoke() }) else null,
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(tapModifier)
            .padding(top = topReserveDp.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            glyphs.forEach { glyph ->
                ChromocodeLetterCell(
                    glyph = glyph,
                    style = baseStyle,
                    outlineStyle = outlineStyle,
                    fillStyle = fillStyle,
                    plainTextColor = textColor,
                    isOverflow = false,
                    useDefaultBgForUncolored = useDefaultBgForUncolored,
                    defaultUncoloredBgColor = defaultUncoloredBgColor,
                )
            }
            overflow.forEach { glyph ->
                ChromocodeLetterCell(
                    glyph = glyph,
                    style = baseStyle,
                    outlineStyle = outlineStyle,
                    fillStyle = fillStyle,
                    plainTextColor = textColor,
                    isOverflow = true,
                    useDefaultBgForUncolored = useDefaultBgForUncolored,
                    defaultUncoloredBgColor = defaultUncoloredBgColor,
                )
            }
        }
        if (badgeText != null) {
            ChromocodeSuperscriptNumber(
                text = badgeText,
                fontSizeSp = fontSizeSp,
                color = orderColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 0.5.dp, y = (-topReserveDp).dp),
            )
        }
    }
}

@Composable
private fun ChromocodeLetterCell(
    glyph: ChromocodeGlyph,
    style: TextStyle,
    outlineStyle: TextStyle,
    fillStyle: TextStyle,
    plainTextColor: Color,
    isOverflow: Boolean,
    useDefaultBgForUncolored: Boolean = true,
    defaultUncoloredBgColor: Color = CHROMOCODE_DEFAULT_UNCOLORED_BG,
) {
    val codeStyle = glyph.style
    if (codeStyle == null) {
        if (!isOverflow) {
            val ch = glyph.displayedCharacter.toString()
            if (useDefaultBgForUncolored && glyph.displayedCharacter.isLetterOrDigit()) {
                Box(
                    modifier = Modifier
                        .background(defaultUncoloredBgColor)
                        .padding(horizontal = 0.4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = ch, style = outlineStyle, maxLines = 1, softWrap = false)
                    Text(text = ch, style = fillStyle, maxLines = 1, softWrap = false)
                }
            } else {
                Text(
                    text = ch,
                    style = style.copy(color = plainTextColor),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 0.2.dp),
                )
            }
        }
        return
    }
    val upperArgb = codeStyle.upperTone.argb
    val lowerArgb = codeStyle.lowerTone.argb
    val bgModifier = if (upperArgb == lowerArgb) {
        Modifier.background(Color(upperArgb))
    } else {
        remember(upperArgb, lowerArgb) {
            Modifier.background(Brush.verticalGradient(listOf(Color(upperArgb), Color(lowerArgb))))
        }
    }
    val dotDiameterDp = (style.fontSize.value * 0.22f).coerceIn(3.5f, 5.5f)
    val overflowWidthDp = (style.fontSize.value * 0.54f).coerceAtLeast(8f)

    Box(
        modifier = Modifier
            .then(bgModifier)
            .then(if (isOverflow) Modifier.width(overflowWidthDp.dp) else Modifier.padding(horizontal = 0.4.dp))
            .padding(vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isOverflow) {
            // Invisible single-line height anchor so blank overflow rectangles match letter tile height.
            Text(
                text = " ",
                style = style.copy(color = Color.Transparent),
                maxLines = 1,
                softWrap = false,
            )
        } else {
            val ch = glyph.displayedCharacter.toString()
            Text(text = ch, style = outlineStyle, maxLines = 1, softWrap = false)
            Text(text = ch, style = fillStyle, maxLines = 1, softWrap = false)
        }
        if (codeStyle.dotted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.75.dp)
                    .size(dotDiameterDp.dp)
                    .background(Color.Black, CircleShape)
                    .border(0.75.dp, Color.White, CircleShape),
            )
        }
    }
}

/**
 * Draws a crisp white letter with a thin black outline so glyphs remain highly legible
 * on both pastel (pink/yellow/light-blue) and dark Chromocode tiles.
 */
@Composable
private fun ChromocodeOutlinedGlyph(
    character: String,
    style: TextStyle,
) {
    val outlineStyle = remember(style) {
        style.copy(
            color = Color.Black,
            fontWeight = FontWeight.Medium,
            drawStyle = Stroke(width = 2.6f, join = StrokeJoin.Round),
        )
    }
    val fillStyle = remember(style) {
        style.copy(
            color = Color.White,
            fontWeight = FontWeight.Medium,
        )
    }
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = character,
            style = outlineStyle,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = character,
            style = fillStyle,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Compact single-line Chromocode renderer for the PDF title in the Reader toolbar.
 */
@Composable
fun ChromocodeTitleLine(
    sourceText: String,
    translatedText: String,
    alignment: ReaderWordAlignment,
    mode: ReaderChromocodeMode,
    colorStyle: ReaderChromocodeColorStyle,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    palette: ReaderPalette,
    useDefaultBgForUncolored: Boolean = true,
    defaultUncoloredBgColor: Color = CHROMOCODE_DEFAULT_UNCOLORED_BG,
    modifier: Modifier = Modifier,
) {
    if (colorStyle == ReaderChromocodeColorStyle.COLOR_BACKGROUND) {
        val tokens = remember(sourceText, translatedText, alignment, mode) {
            buildChromocodeDisplayTokens(
                sourceText = sourceText,
                translatedText = translatedText,
                alignment = alignment,
                mode = mode,
            )
        } ?: return
        Row(
            modifier = modifier.testTag("reader_title_chromocode_bg"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tokens.forEach { token ->
                ChromocodeColoredCellsWord(
                    targetIndices = token.targetIndices,
                    glyphs = token.glyphs,
                    overflow = token.overflow,
                    fontFamily = fontFamily,
                    fontSizeSp = fontSizeSp,
                    textColor = palette.ink,
                    orderColor = palette.activeBorder,
                    separatorColor = if (palette.isDark) Color.Black else Color(0xFF141414),
                    fontWeight = FontWeight.SemiBold,
                    useDefaultBgForUncolored = useDefaultBgForUncolored,
                    defaultUncoloredBgColor = defaultUncoloredBgColor,
                )
            }
        }
    } else {
        val dotColor = if (palette.isDark) Color.White else Color.Black
        val annotated = remember(sourceText, translatedText, alignment, mode, colorStyle, fontSizeSp, palette.activeBorder, palette.isDark) {
            buildChromocodeAnnotatedText(
                sourceText = sourceText,
                translatedText = translatedText,
                alignment = alignment,
                mode = mode,
                fontSizeSp = fontSizeSp,
                orderColor = palette.activeBorder,
                dotColor = dotColor,
                colorStyle = colorStyle,
            )
        }
        Text(
            text = annotated,
            style = TextStyle(
                fontFamily = fontFamily,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            ),
            maxLines = 1,
            modifier = modifier.testTag("reader_title_chromocode_letters"),
        )
    }
}

/**
 * Live visual preview inside Settings showing the selected Chromocode mode, color style,
 * superscript order numbers, and default neutral gray background for uncolored words.
 */
@Composable
fun ChromocodeStylePreview(
    mode: ReaderChromocodeMode,
    colorStyle: ReaderChromocodeColorStyle,
    fontFamily: FontFamily,
    palette: ReaderPalette,
    showOrderNumbers: Boolean = true,
    useDefaultBgForUncolored: Boolean = true,
    defaultUncoloredBgColor: Color = CHROMOCODE_DEFAULT_UNCOLORED_BG,
    modifier: Modifier = Modifier,
) {
    val sampleSource = "Samedi matin, à huit"
    val sampleTarget = "Sábado manhã, às oito"
    val sampleAlignment = remember {
        ReaderWordAlignment(
            sourceWordToTargetWordIndices = listOf(listOf(0), listOf(1), emptyList(), listOf(3)),
            insertions = emptyList(),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.pageBg, RoundedCornerShape(10.dp))
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (colorStyle == ReaderChromocodeColorStyle.COLOR_BACKGROUND) {
            ReaderChromocodeParagraphCells(
                sourceText = sampleSource,
                translatedText = sampleTarget,
                alignment = sampleAlignment,
                mode = mode,
                fontFamily = fontFamily,
                fontSizeSp = 17f,
                wordGapDp = 6f,
                palette = palette,
                showOrderNumbers = showOrderNumbers,
                useDefaultBgForUncolored = useDefaultBgForUncolored,
                defaultUncoloredBgColor = defaultUncoloredBgColor,
            )
        } else {
            ReaderChromocodeLettersParagraph(
                sourceText = sampleSource,
                translatedText = sampleTarget,
                alignment = sampleAlignment,
                mode = mode,
                fontFamily = fontFamily,
                fontSizeSp = 17f,
                wordGapDp = 6f,
                palette = palette,
                showOrderNumbers = showOrderNumbers,
            )
        }
    }
}

/**
 * Reusable "Chave das letras" legend card with 5-column aligned Vogais (A E I O U)
 * and Consoantes (5-column grid keeping colors consistent per column).
 */
@Composable
fun ChromocodeLegendCard(
    mode: ReaderChromocodeMode,
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
    showContainerChrome: Boolean = true,
    responsiveTiles: Boolean = false,
    legendScale: Float = 1f,
) {
    val entries = remember(mode) { ReaderChromocodeEngine.legendEntries(mode) }
    val vowels = remember(entries) { entries.take(5) }
    val consonantRows = remember(mode) { ReaderChromocodeEngine.consonantLegendGrid(mode) }
    val cardBg = if (palette.isDark) Color(0xFF0E0E10) else palette.pageBg
    val cardBorder = if (palette.isDark) Color(0xFF2E3036) else palette.border

    val containerModifier = if (showContainerChrome) {
        modifier
            .background(cardBg, RoundedCornerShape(14.dp))
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("chromocode_legend_card")
    } else {
        modifier.testTag("chromocode_legend_card")
    }

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(if (responsiveTiles) (6f * legendScale).coerceIn(4f, 10f).dp else 8.dp),
    ) {
        if (showContainerChrome) {
            Text(
                text = "Chave das letras",
                style = TextStyle(
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                ),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Vogais",
                style = TextStyle(
                    fontSize = (10f * legendScale).coerceIn(8.5f, 13f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.muted,
                ),
            )
            Row(
                modifier = if (responsiveTiles) Modifier.fillMaxWidth() else Modifier,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                vowels.forEach { entry ->
                    ChromocodeLegendTile(
                        letter = entry.letter,
                        style = entry.style,
                        fontScale = legendScale,
                        modifier = if (responsiveTiles) Modifier.weight(1f).aspectRatio(1f) else Modifier.size(26.dp),
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Consoantes",
                style = TextStyle(
                    fontSize = (10f * legendScale).coerceIn(8.5f, 13f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.muted,
                ),
            )
            consonantRows.forEach { rowItems ->
                Row(
                    modifier = if (responsiveTiles) Modifier.fillMaxWidth() else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rowItems.forEach { entry ->
                        if (entry != null) {
                            ChromocodeLegendTile(
                                letter = entry.letter,
                                style = entry.style,
                                fontScale = legendScale,
                                modifier = if (responsiveTiles) Modifier.weight(1f).aspectRatio(1f) else Modifier.size(26.dp),
                            )
                        } else {
                            Spacer(
                                modifier = if (responsiveTiles) Modifier.weight(1f).aspectRatio(1f) else Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        }
        val legendNote = when (mode) {
            ReaderChromocodeMode.CODE_3,
            ReaderChromocodeMode.CODE_4,
            -> "Cód. 3/4: ponto preto marca letras indicadas. Q=C; Z=S; W/Y sem cor."
            ReaderChromocodeMode.CODE_1,
            ReaderChromocodeMode.CODE_2,
            -> "Cód. 1/2: metade superior e inferior combinam duas cores para cada consoante."
        }
        Text(
            text = legendNote,
            style = TextStyle(
                fontSize = (9.5f * legendScale).coerceIn(8.5f, 12.5f).sp,
                lineHeight = (12.5f * legendScale).coerceIn(11f, 16f).sp,
                color = palette.muted,
            ),
        )
    }
}

/**
 * Ultra-compact horizontal "Chave das letras" strip for docked mode inside the reading page.
 * Renders vowels and consonants side-by-side at the reading text size (or smaller) so it occupies
 * minimal vertical space while preserving every exact Chromocode color and dot indicator.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChromocodeLegendInlineStrip(
    mode: ReaderChromocodeMode,
    palette: ReaderPalette,
    readingFontSizeSp: Float = 17f,
    modifier: Modifier = Modifier,
) {
    val entries = remember(mode) { ReaderChromocodeEngine.legendEntries(mode) }
    val vowels = remember(entries) { entries.take(5) }
    val consonants = remember(entries) { entries.drop(5) }
    val tileSizeDp = (readingFontSizeSp * 1.12f).coerceIn(16f, 22f).dp
    val glyphFontSp = (readingFontSizeSp * 0.72f).coerceIn(9.5f, 13f)
    val fontScale = (glyphFontSp / 13f).coerceIn(0.65f, 1.0f)
    val dividerColor = if (palette.isDark) Color(0xFF454A56) else palette.border

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chromocode_legend_inline_strip"),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        vowels.forEach { entry ->
            ChromocodeLegendTile(
                letter = entry.letter,
                style = entry.style,
                fontScale = fontScale,
                compact = true,
                modifier = Modifier.size(tileSizeDp),
            )
        }
        Spacer(
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .width(1.dp)
                .height((tileSizeDp.value * 0.75f).dp)
                .background(dividerColor),
        )
        consonants.forEach { entry ->
            ChromocodeLegendTile(
                letter = entry.letter,
                style = entry.style,
                fontScale = fontScale,
                compact = true,
                modifier = Modifier.size(tileSizeDp),
            )
        }
    }
}

@Composable
private fun ChromocodeLegendTile(
    letter: Char,
    style: ChromocodeLetterStyle,
    fontScale: Float = 1f,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val upper = Color(style.upperTone.argb)
    val lower = Color(style.lowerTone.argb)
    val bgModifier = if (upper == lower) {
        Modifier.background(upper)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(upper, lower)))
    }
    val fontSize = if (compact) {
        (13f * fontScale).coerceIn(9.5f, 13f).sp
    } else {
        (13f * fontScale).coerceIn(10f, 19f).sp
    }
    val lineHeight = if (compact) {
        (13.5f * fontScale).coerceIn(10f, 13.5f).sp
    } else {
        (14f * fontScale).coerceIn(11f, 20f).sp
    }
    val borderWidth = if (compact) 0.5.dp else 0.75.dp
    val dotSize = if (compact) {
        (3.2f * fontScale).coerceIn(2.6f, 3.6f).dp
    } else {
        (4f * fontScale).coerceIn(3.5f, 6.5f).dp
    }
    Box(
        modifier = modifier
            .then(bgModifier)
            .border(borderWidth, Color.Black.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center,
    ) {
        ChromocodeOutlinedGlyph(
            character = letter.toString(),
            style = TextStyle(
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.Bold,
            ),
        )
        if (style.dotted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (compact) 0.5.dp else 0.75.dp)
                    .size(dotSize)
                    .background(Color.Black, CircleShape)
                    .border(0.5.dp, Color.White, CircleShape),
            )
        }
    }
}

private fun AnnotatedString.Builder.appendEncodedWord(
    sourceWord: String,
    targetIndices: List<Int>,
    targetWords: List<String>,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
    dotColor: Color,
    colorStyle: ReaderChromocodeColorStyle,
) {
    if (targetIndices.isEmpty()) {
        append(sourceWord)
        return
    }

    appendOrderBadge(targetIndices, fontSizeSp, orderColor)
    val encoded = ReaderChromocodeEngine.encodeWord(
        sourceWord = sourceWord,
        targetWords = targetIndices.map(targetWords::get),
        mode = mode,
    )
    encoded.glyphs.forEach { appendGlyph(it, dotColor, colorStyle) }
    encoded.overflow.forEach { appendGlyph(it, dotColor, colorStyle) }
}

private fun AnnotatedString.Builder.appendInsertions(
    insertions: List<com.example.data.model.ReaderWordInsertion>,
    targetWords: List<String>,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
    dotColor: Color,
    colorStyle: ReaderChromocodeColorStyle,
) {
    insertions.sortedBy { it.targetWordIndex }.forEach { insertion ->
        val targetWord = targetWords.getOrNull(insertion.targetWordIndex) ?: return@forEach
        if (length > 0) append('\u2009')
        appendOrderBadge(listOf(insertion.targetWordIndex), fontSizeSp, orderColor)
        ReaderChromocodeEngine.encodeWord(
            sourceWord = "",
            targetWords = listOf(targetWord),
            mode = mode,
        ).overflow.forEach { appendGlyph(it, dotColor, colorStyle) }
    }
}

private fun AnnotatedString.Builder.appendOriginalGap(gap: String, extraSpaceSp: Float) {
    val start = length
    append(gap)
    if (extraSpaceSp <= 0f) return
    val spacingStyle = SpanStyle(letterSpacing = extraSpaceSp.sp)
    gap.forEachIndexed { index, character ->
        if (character == ' ') addStyle(spacingStyle, start + index, start + index + 1)
    }
}

private fun AnnotatedString.Builder.appendOrderBadge(
    targetIndices: List<Int>,
    fontSizeSp: Float,
    orderColor: Color,
) {
    if (targetIndices.isEmpty()) return
    pushStyle(
        SpanStyle(
            color = orderColor,
            fontSize = (fontSizeSp * 0.52f).sp,
            fontWeight = FontWeight.Bold,
            baselineShift = BaselineShift.Superscript,
        ),
    )
    append(targetIndices.joinToString("·") { (it + 1).toString() })
    pop()
    append('\u2009')
}

private fun AnnotatedString.Builder.appendGlyph(
    glyph: ChromocodeGlyph,
    @Suppress("UNUSED_PARAMETER") dotColor: Color = Color.Black,
    colorStyle: ReaderChromocodeColorStyle = ReaderChromocodeColorStyle.COLOR_LETTERS,
) {
    val style = glyph.style
    if (style == null) {
        append(glyph.displayedCharacter)
        return
    }

    val upper = Color(style.upperTone.argb)
    val lower = Color(style.lowerTone.argb)
    val decoration = if (style.dotted) TextDecoration.Underline else TextDecoration.None
    val spanStyle = when (colorStyle) {
        ReaderChromocodeColorStyle.COLOR_LETTERS -> {
            if (upper == lower) {
                SpanStyle(color = upper, textDecoration = decoration)
            } else {
                SpanStyle(brush = Brush.verticalGradient(listOf(upper, lower)), textDecoration = decoration)
            }
        }
        ReaderChromocodeColorStyle.COLOR_BACKGROUND -> {
            SpanStyle(
                color = chromocodeContrastTextColor(style),
                background = upper,
                textDecoration = decoration,
            )
        }
    }
    pushStyle(spanStyle)
    append(glyph.displayedCharacter)
    pop()
}
