package com.example.data.reader

import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordInsertion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderChromocodeEngineTest {

    @Test
    fun `uses four distinct consonant maps and mode three and four dots`() {
        assertEquals(
            ChromocodeLetterStyle(ChromocodeTone.BLUE, ChromocodeTone.RED),
            ReaderChromocodeEngine.styleForLetter('g', ReaderChromocodeMode.CODE_1),
        )
        assertEquals(
            ChromocodeLetterStyle(ChromocodeTone.RED, ChromocodeTone.BLUE),
            ReaderChromocodeEngine.styleForLetter('g', ReaderChromocodeMode.CODE_2),
        )
        assertTrue(ReaderChromocodeEngine.styleForLetter('g', ReaderChromocodeMode.CODE_3)?.dotted == true)
        assertTrue(ReaderChromocodeEngine.styleForLetter('g', ReaderChromocodeMode.CODE_4)?.dotted == true)
        assertFalse(
            ReaderChromocodeEngine.styleForLetter('g', ReaderChromocodeMode.CODE_3) ==
                ReaderChromocodeEngine.styleForLetter('g', ReaderChromocodeMode.CODE_4),
        )
    }

    @Test
    fun `normalizes accents and applies mode three and four aliases`() {
        assertEquals(
            ReaderChromocodeEngine.styleForLetter('a', ReaderChromocodeMode.CODE_3),
            ReaderChromocodeEngine.styleForLetter('á', ReaderChromocodeMode.CODE_3),
        )
        assertEquals(
            ReaderChromocodeEngine.styleForLetter('c', ReaderChromocodeMode.CODE_4),
            ReaderChromocodeEngine.styleForLetter('q', ReaderChromocodeMode.CODE_4),
        )
        assertEquals(
            ReaderChromocodeEngine.styleForLetter('s', ReaderChromocodeMode.CODE_3),
            ReaderChromocodeEngine.styleForLetter('z', ReaderChromocodeMode.CODE_3),
        )
        assertEquals(
            ReaderChromocodeEngine.styleForLetter('s', ReaderChromocodeMode.CODE_3),
            ReaderChromocodeEngine.styleForLetter('ß', ReaderChromocodeMode.CODE_3),
        )
        assertNull(ReaderChromocodeEngine.styleForLetter('w', ReaderChromocodeMode.CODE_4))
    }

    @Test
    fun `encodes translated letters and exposes extra target letters as empty boxes`() {
        val encoded = ReaderChromocodeEngine.encodeWord(
            sourceWord = "go",
            targetWords = listOf("casa"),
            mode = ReaderChromocodeMode.CODE_3,
        )

        assertEquals(listOf('c', 'a'), encoded.glyphs.map { it.encodedLetter })
        assertEquals(listOf('s', 'a'), encoded.overflow.map { it.encodedLetter })
        assertEquals(listOf('□', '□'), encoded.overflow.map { it.displayedCharacter })
    }

    @Test
    fun `encodes regardless of source and target language pair`() {
        // Portuguese source -> English target
        val ptToEn = ReaderChromocodeEngine.encodeWord(
            sourceWord = "coração,",
            targetWords = listOf("heart"),
            mode = ReaderChromocodeMode.CODE_3,
        )
        assertEquals("coração,".toList(), ptToEn.glyphs.map { it.displayedCharacter })
        assertEquals(listOf('h', 'e', 'a', 'r', 't'), ptToEn.glyphs.take(5).map { it.encodedLetter })
        assertNull(ptToEn.glyphs.last().style) // punctuation stays uncolored

        // German source -> French target
        val deToFr = ReaderChromocodeEngine.encodeWord(
            sourceWord = "Straße",
            targetWords = listOf("rue"),
            mode = ReaderChromocodeMode.CODE_3,
        )
        assertEquals("Straße".toList(), deToFr.glyphs.map { it.displayedCharacter })
        assertEquals(listOf('r', 'u', 'e'), deToFr.glyphs.take(3).map { it.encodedLetter })
        assertTrue(deToFr.overflow.isEmpty())

        // Non-Latin target letters stay readable without crashing
        val nonLatin = ReaderChromocodeEngine.encodeWord(
            sourceWord = "sol",
            targetWords = listOf("日"),
            mode = ReaderChromocodeMode.CODE_3,
        )
        assertEquals("sol".toList(), nonLatin.glyphs.map { it.displayedCharacter })
        assertTrue(nonLatin.glyphs.all { it.style == null })
    }

    @Test
    fun `validates alignment strictly without inventing missing links`() {
        assertFalse(ReaderChromocodeEngine.isValidAlignment(null, sourceWordCount = 3, targetWordCount = 3))

        // Wrong source word count
        assertFalse(
            ReaderChromocodeEngine.isValidAlignment(
                ReaderWordAlignment(
                    sourceWordToTargetWordIndices = listOf(listOf(0), listOf(1)),
                    insertions = emptyList(),
                ),
                sourceWordCount = 3,
                targetWordCount = 2,
            ),
        )

        // Out-of-bounds target index
        assertFalse(
            ReaderChromocodeEngine.isValidAlignment(
                ReaderWordAlignment(
                    sourceWordToTargetWordIndices = listOf(listOf(0), listOf(5)),
                    insertions = emptyList(),
                ),
                sourceWordCount = 2,
                targetWordCount = 2,
            ),
        )

        // Completely empty stub mapping when both texts have words
        assertFalse(
            ReaderChromocodeEngine.isValidAlignment(
                ReaderWordAlignment(
                    sourceWordToTargetWordIndices = listOf(emptyList(), emptyList()),
                    insertions = emptyList(),
                ),
                sourceWordCount = 2,
                targetWordCount = 2,
            ),
        )

        // Invalid insertion anchor
        assertFalse(
            ReaderChromocodeEngine.isValidAlignment(
                ReaderWordAlignment(
                    sourceWordToTargetWordIndices = listOf(listOf(0)),
                    insertions = listOf(ReaderWordInsertion(targetWordIndex = 1, afterSourceWordIndex = 2)),
                ),
                sourceWordCount = 1,
                targetWordCount = 2,
            ),
        )

        // Valid alignment with omitted word and insertion
        assertTrue(
            ReaderChromocodeEngine.isValidAlignment(
                ReaderWordAlignment(
                    sourceWordToTargetWordIndices = listOf(emptyList(), listOf(1)),
                    insertions = listOf(ReaderWordInsertion(targetWordIndex = 0, afterSourceWordIndex = -1)),
                ),
                sourceWordCount = 2,
                targetWordCount = 2,
            ),
        )
    }

    @Test
    fun `consonantLegendGrid uses 5 columns and preserves every consonant for all modes`() {
        ReaderChromocodeMode.entries.forEach { mode ->
            val grid = ReaderChromocodeEngine.consonantLegendGrid(mode)
            assertTrue("Expected non-empty grid for $mode", grid.isNotEmpty())
            assertTrue("Expected exactly 5 columns in every row for $mode", grid.all { it.size == 5 })

            val flatGridLetters = grid.flatten().filterNotNull().map { it.letter }.sorted()
            val expectedLetters = ReaderChromocodeEngine.legendEntries(mode).drop(5).map { it.letter }.sorted()
            assertEquals("Grid must contain exact consonants for $mode", expectedLetters, flatGridLetters)
        }

        // CODE_1: every column keeps identical upper tone (RED, BLUE, GREEN, YELLOW, PURPLE)
        val grid1 = ReaderChromocodeEngine.consonantLegendGrid(ReaderChromocodeMode.CODE_1)
        val expectedUpper1 = listOf(
            ChromocodeTone.RED,
            ChromocodeTone.BLUE,
            ChromocodeTone.GREEN,
            ChromocodeTone.YELLOW,
            ChromocodeTone.PURPLE,
        )
        for (col in 0 until 5) {
            val tonesInCol = grid1.mapNotNull { it[col]?.style?.upperTone }.toSet()
            assertEquals(setOf(expectedUpper1[col]), tonesInCol)
        }

        // CODE_4: first 3 rows align Red, Blue, Green, Yellow, Purple across columns 0..4
        val grid4 = ReaderChromocodeEngine.consonantLegendGrid(ReaderChromocodeMode.CODE_4)
        assertEquals(listOf('B', 'F', 'J', 'N', 'T'), grid4[0].map { it?.letter })
        assertEquals(listOf('C', 'G', 'L', 'P', 'V'), grid4[1].map { it?.letter })
        assertEquals(listOf('D', 'H', 'M', 'R', 'X'), grid4[2].map { it?.letter })
        assertEquals('S', grid4[3][4]?.letter)
    }
}
