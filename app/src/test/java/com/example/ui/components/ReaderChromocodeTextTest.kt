package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordInsertion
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
}
