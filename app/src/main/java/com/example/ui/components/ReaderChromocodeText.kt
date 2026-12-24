package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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

    val showOrderFlags = remember(tokens) {
        var lastMaxTarget = -1
        tokens.map { token ->
            val indices = token.targetIndices
            val isNaturalOrder = !token.isInsertion &&
                indices.size == 1 &&
                indices.first() > lastMaxTarget &&
                (lastMaxTarget == -1 || indices.first() == lastMaxTarget + 1)
            if (indices.isNotEmpty()) {
                lastMaxTarget = maxOf(lastMaxTarget, indices.max())
            }
            !isNaturalOrder && indices.isNotEmpty()
        }
    }

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_chromocode_background_cells"),
        horizontalArrangement = Arrangement.spacedBy(wordGapDp.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tokens.forEachIndexed { idx, token ->
            ChromocodeColoredCellsWord(
                targetIndices = token.targetIndices,
                glyphs = token.glyphs,
                overflow = token.overflow,
                fontFamily = fontFamily,
                fontSizeSp = fontSizeSp,
                textColor = palette.ink,
                orderColor = palette.activeBorder,
                separatorColor = if (palette.isDark) Color.Black else Color(0xFF141414),
                fontWeight = fontWeight,
                showOrderBadge = showOrderFlags[idx],
            )
        }
    }
}

/**
 * Renders a single word or insertion token with flush rectangular colored letter tiles
 * matching the reference screenshot: white glyphs with crisp dark outline, top black-dot
 * marker (white halo) for dotted codes, solid blank colored rectangles for overflow letters,
 * and plain uncolored text for punctuation, unencoded letters, and omitted words.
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
    modifier: Modifier = Modifier,
) {
    val baseStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.18f).sp,
        fontWeight = fontWeight,
    )
    Row(
        modifier = modifier.height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showOrderBadge && targetIndices.isNotEmpty()) {
            Text(
                text = targetIndices.joinToString("·") { (it + 1).toString() },
                style = baseStyle.copy(
                    color = orderColor,
                    fontSize = (fontSizeSp * 0.46f).sp,
                    lineHeight = (fontSizeSp * 0.56f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier
                    .padding(end = 1.dp)
                    .offset(y = (-fontSizeSp * 0.24f).dp),
            )
        }
        glyphs.forEach { glyph ->
            ChromocodeLetterCell(
                glyph = glyph,
                style = baseStyle,
                plainTextColor = textColor,
                isOverflow = false,
            )
        }
        overflow.forEach { glyph ->
            ChromocodeLetterCell(
                glyph = glyph,
                style = baseStyle,
                plainTextColor = textColor,
                isOverflow = true,
            )
        }
    }
}

@Composable
private fun ChromocodeLetterCell(
    glyph: ChromocodeGlyph,
    style: TextStyle,
    plainTextColor: Color,
    isOverflow: Boolean,
) {
    val codeStyle = glyph.style
    if (codeStyle == null) {
        if (!isOverflow) {
            Text(
                text = glyph.displayedCharacter.toString(),
                style = style.copy(color = plainTextColor),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 0.2.dp),
            )
        }
        return
    }
    val upper = Color(codeStyle.upperTone.argb)
    val lower = Color(codeStyle.lowerTone.argb)
    val bgModifier = if (upper == lower) {
        Modifier.background(upper)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(upper, lower)))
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
            ChromocodeOutlinedGlyph(
                character = glyph.displayedCharacter.toString(),
                style = style,
            )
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
    val outlineStyle = style.copy(
        color = Color.Black,
        fontWeight = FontWeight.Medium,
        drawStyle = Stroke(width = 2.6f, join = StrokeJoin.Round),
    )
    val fillStyle = style.copy(
        color = Color.White,
        fontWeight = FontWeight.Medium,
    )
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
 * Live visual preview inside Settings showing the selected Chromocode mode and color style.
 */
@Composable
fun ChromocodeStylePreview(
    mode: ReaderChromocodeMode,
    colorStyle: ReaderChromocodeColorStyle,
    fontFamily: FontFamily,
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
) {
    val sampleSource = "Samedi matin, à huit"
    val sampleTarget = "Sábado manhã, às oito"
    val sampleAlignment = remember {
        ReaderWordAlignment(
            sourceWordToTargetWordIndices = listOf(listOf(0), listOf(1), listOf(2), listOf(3)),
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
            )
        } else {
            val dotColor = if (palette.isDark) Color.White else Color.Black
            val annotated = remember(mode, colorStyle, palette.activeBorder, palette.isDark) {
                buildChromocodeAnnotatedText(
                    sourceText = sampleSource,
                    translatedText = sampleTarget,
                    alignment = sampleAlignment,
                    mode = mode,
                    fontSizeSp = 17f,
                    orderColor = palette.activeBorder,
                    dotColor = dotColor,
                    colorStyle = colorStyle,
                )
            }
            Text(
                text = annotated,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = 17.sp,
                    color = palette.ink,
                ),
            )
        }
    }
}

/**
 * Reusable "Chave das letras" legend card matching the user's reference design:
 * Vogais (A E I O U), Consoantes (4-column grid), outlined white letters, and
 * top black dot with thin white ring for dotted codes.
 */
@Composable
fun ChromocodeLegendCard(
    mode: ReaderChromocodeMode,
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
) {
    val entries = remember(mode) { ReaderChromocodeEngine.legendEntries(mode) }
    val vowels = remember(entries) { entries.take(5) }
    val consonants = remember(entries) { entries.drop(5) }
    val cardBg = if (palette.isDark) Color(0xFF0E0E10) else palette.pageBg
    val cardBorder = if (palette.isDark) Color(0xFF2E3036) else palette.border

    Column(
        modifier = modifier
            .background(cardBg, RoundedCornerShape(14.dp))
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("chromocode_legend_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Chave das letras",
            style = TextStyle(
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
            ),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Vogais",
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.muted,
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                vowels.forEach { entry ->
                    ChromocodeLegendTile(letter = entry.letter, style = entry.style)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Consoantes",
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.muted,
                ),
            )
            consonants.chunked(4).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    rowItems.forEach { entry ->
                        ChromocodeLegendTile(letter = entry.letter, style = entry.style)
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
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = palette.muted,
            ),
        )
    }
}

@Composable
private fun ChromocodeLegendTile(
    letter: Char,
    style: ChromocodeLetterStyle,
) {
    val upper = Color(style.upperTone.argb)
    val lower = Color(style.lowerTone.argb)
    val bgModifier = if (upper == lower) {
        Modifier.background(upper)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(upper, lower)))
    }
    Box(
        modifier = Modifier
            .size(width = 22.dp, height = 22.dp)
            .then(bgModifier)
            .border(0.75.dp, Color.Black.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center,
    ) {
        ChromocodeOutlinedGlyph(
            character = letter.toString(),
            style = TextStyle(
                fontSize = 12.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        if (style.dotted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.75.dp)
                    .size(4.dp)
                    .background(Color.Black, CircleShape)
                    .border(0.6.dp, Color.White, CircleShape),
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
