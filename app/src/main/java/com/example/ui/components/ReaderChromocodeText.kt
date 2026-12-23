package com.example.ui.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.sp
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderWordAlignment
import com.example.data.reader.ChromocodeGlyph
import com.example.data.reader.ReaderChromocodeEngine
import com.example.data.reader.ReaderWordEngine

fun buildChromocodeAnnotatedText(
    sourceText: String,
    translatedText: String,
    alignment: ReaderWordAlignment,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
    extraSpaceSp: Float = 0f,
): AnnotatedString {
    val sourceWords = ReaderWordEngine.splitIntoWords(sourceText)
    val targetWords = ReaderWordEngine.splitIntoWords(translatedText)
    if (alignment.sourceWordToTargetWordIndices.size != sourceWords.size) {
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
            )
            appendInsertions(
                insertions = insertions[sourceIndex].orEmpty(),
                targetWords = targetWords,
                mode = mode,
                fontSizeSp = fontSizeSp,
                orderColor = orderColor,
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
): AnnotatedString = buildAnnotatedString {
    appendOrderBadge(listOf(targetWordIndex), fontSizeSp, orderColor)
    ReaderChromocodeEngine.encodeWord(
        sourceWord = "",
        targetWords = listOf(targetWord),
        mode = mode,
    ).overflow.forEach { appendGlyph(it) }
}

fun buildChromocodeAnnotatedWord(
    sourceWord: String,
    targetIndices: List<Int>,
    targetWords: List<String>,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
): AnnotatedString = buildAnnotatedString {
    appendEncodedWord(
        sourceWord = sourceWord,
        targetIndices = targetIndices.filter { it in targetWords.indices }.distinct().sorted(),
        targetWords = targetWords,
        mode = mode,
        fontSizeSp = fontSizeSp,
        orderColor = orderColor,
    )
}

private fun AnnotatedString.Builder.appendEncodedWord(
    sourceWord: String,
    targetIndices: List<Int>,
    targetWords: List<String>,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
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
    encoded.glyphs.forEach { appendGlyph(it) }
    encoded.overflow.forEach { appendGlyph(it) }
}

private fun AnnotatedString.Builder.appendInsertions(
    insertions: List<com.example.data.model.ReaderWordInsertion>,
    targetWords: List<String>,
    mode: ReaderChromocodeMode,
    fontSizeSp: Float,
    orderColor: Color,
) {
    insertions.sortedBy { it.targetWordIndex }.forEach { insertion ->
        val targetWord = targetWords.getOrNull(insertion.targetWordIndex) ?: return@forEach
        if (length > 0) append('\u2009')
        appendOrderBadge(listOf(insertion.targetWordIndex), fontSizeSp, orderColor)
        ReaderChromocodeEngine.encodeWord(
            sourceWord = "",
            targetWords = listOf(targetWord),
            mode = mode,
        ).overflow.forEach { appendGlyph(it) }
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

private fun AnnotatedString.Builder.appendGlyph(glyph: ChromocodeGlyph) {
    val style = glyph.style
    if (style == null) {
        append(glyph.displayedCharacter)
        return
    }

    val upper = Color(style.upperTone.argb)
    val lower = Color(style.lowerTone.argb)
    val spanStyle = if (upper == lower) {
        SpanStyle(color = upper)
    } else {
        SpanStyle(brush = Brush.verticalGradient(listOf(upper, lower)))
    }
    pushStyle(spanStyle)
    append(glyph.displayedCharacter)
    pop()
    if (style.dotted) {
        pushStyle(SpanStyle(color = Color.Black, fontSize = 5.sp, baselineShift = BaselineShift.Superscript))
        append('\u0307')
        pop()
    }
}
