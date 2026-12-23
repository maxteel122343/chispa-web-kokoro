package com.example.data.reader

import com.example.data.model.ReaderChromocodeMode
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
}
