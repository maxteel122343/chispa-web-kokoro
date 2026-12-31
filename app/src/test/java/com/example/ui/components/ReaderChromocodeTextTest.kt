package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordInsertion
import com.example.data.reader.ChromocodeLetterStyle
import com.example.data.reader.ChromocodeTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderChromocodeTextTest {

    @Test
    fun `renders translation order and inserted word placeholders with source text`() {
        val text = buildChromocodeAnnotatedText(
            sourceText = "I went home yesterday",
            translatedText = "Ontem fui para casa.",
            alignment = ReaderWordAlignment(
                sourceWordToTargetWordIndices = listOf(emptyList(), listOf(1), listOf(3), listOf(0)),
                insertions = listOf(ReaderWordInsertion(targetWordIndex = 2, afterSourceWordIndex = 1)),
            ),
            mode = ReaderChromocodeMode.CODE_3,
            fontSizeSp = 17f,
            orderColor = Color.Black,
        ).text

        assertTrue(text.startsWith("I "))
        assertTrue(text.contains("2\u2009went"))
        assertTrue(text.contains("3\u2009□□□□"))
        assertTrue(text.contains("4\u2009home"))
        assertTrue(text.contains("1\u2009yesterday"))
    }

    @Test
    fun `encodes non-English source text preserving punctuation and omitted words`() {
        val tokens = buildChromocodeDisplayTokens(
            sourceText = "Eu amo, café!",
            translatedText = "I love coffee!",
            alignment = ReaderWordAlignment(
                sourceWordToTargetWordIndices = listOf(emptyList(), listOf(1), listOf(2)),
                insertions = listOf(ReaderWordInsertion(targetWordIndex = 0, afterSourceWordIndex = -1)),
            ),
            mode = ReaderChromocodeMode.CODE_3,
        )!!

        assertEquals(4, tokens.size)
        assertTrue(tokens[0].isInsertion)
        assertEquals("Eu", tokens[1].sourceWord)
        assertTrue(tokens[1].glyphs.all { it.style == null }) // omitted word keeps no color
        assertEquals("amo,", tokens[2].sourceWord)
        assertNull(tokens[2].glyphs.last().style) // punctuation stays uncolored
        assertEquals("café!", tokens[3].sourceWord)
        assertNull(tokens[3].glyphs.last().style)
    }

    @Test
    fun `returns null display tokens when alignment is missing or invalid`() {
        assertNull(
            buildChromocodeDisplayTokens(
                sourceText = "Olá mundo",
                translatedText = "Hello world",
                alignment = null,
                mode = ReaderChromocodeMode.CODE_3,
            ),
        )
        assertNull(
            buildChromocodeDisplayTokens(
                sourceText = "Olá mundo",
                translatedText = "Hello world",
                alignment = ReaderWordAlignment(
                    sourceWordToTargetWordIndices = listOf(listOf(0)),
                    insertions = emptyList(),
                ),
                mode = ReaderChromocodeMode.CODE_3,
            ),
        )
    }

    @Test
    fun `color letters and color background styles share text but differ in visual presentation`() {
        val alignment = ReaderWordAlignment(
            sourceWordToTargetWordIndices = listOf(listOf(0), listOf(1)),
            insertions = emptyList(),
        )
        val lettersAnnotated = buildChromocodeAnnotatedText(
            sourceText = "Bom dia",
            translatedText = "Good morning",
            alignment = alignment,
            mode = ReaderChromocodeMode.CODE_3,
            fontSizeSp = 17f,
            orderColor = Color.Red,
            colorStyle = ReaderChromocodeColorStyle.COLOR_LETTERS,
        )
        val bgAnnotated = buildChromocodeAnnotatedText(
            sourceText = "Bom dia",
            translatedText = "Good morning",
            alignment = alignment,
            mode = ReaderChromocodeMode.CODE_3,
            fontSizeSp = 17f,
            orderColor = Color.Red,
            colorStyle = ReaderChromocodeColorStyle.COLOR_BACKGROUND,
        )

        assertEquals(lettersAnnotated.text, bgAnnotated.text)
        assertTrue(lettersAnnotated.spanStyles.none { it.item.background != Color.Unspecified })
        assertTrue(bgAnnotated.spanStyles.any { it.item.background != Color.Unspecified })
    }

    @Test
    fun `chooses high contrast text color for light and dark Chromocode cell backgrounds`() {
        val lightStyle = ChromocodeLetterStyle(ChromocodeTone.YELLOW_LIGHT)
        val darkStyle = ChromocodeLetterStyle(ChromocodeTone.PURPLE)
        val lightInk = chromocodeContrastTextColor(lightStyle)
        val darkInk = chromocodeContrastTextColor(darkStyle)

        assertNotEquals(lightInk, darkInk)
        assertEquals(Color(0xFF0A0A0A), lightInk)
        assertEquals(Color(0xFFFAFAFA), darkInk)
    }

    @Test
    fun `default uncolored word background is neutral medium gray 5A5A5A`() {
        assertEquals(Color(0xFF5A5A5A), CHROMOCODE_DEFAULT_UNCOLORED_BG)
    }
}
