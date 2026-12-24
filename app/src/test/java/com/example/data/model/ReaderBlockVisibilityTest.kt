package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderBlockVisibilityTest {

    @Test
    fun `ORIGINAL mode always shows strictly original text regardless of chromocode toggles`() {
        listOf(
            false to false,
            false to true,
            true to false,
            true to true,
        ).forEach { (chromoOn, origWithChromo) ->
            assertEquals(
                "display=ORIGINAL chromo=$chromoOn origWithChromo=$origWithChromo",
                ReaderBlockVisibility(showOriginal = true, showTranslated = false),
                resolveReaderBlockVisibility(
                    display = ReaderContentDisplay.ORIGINAL,
                    chromocodeEnabled = chromoOn,
                    showOriginalWhenChromocodeEnabled = origWithChromo,
                ),
            )
        }
    }

    @Test
    fun `TRANSLATED mode shows strictly translation when chromocode is off or connected toggle is off`() {
        assertEquals(
            ReaderBlockVisibility(showOriginal = false, showTranslated = true),
            resolveReaderBlockVisibility(
                display = ReaderContentDisplay.TRANSLATED,
                chromocodeEnabled = false,
                showOriginalWhenChromocodeEnabled = true,
            ),
        )
        assertEquals(
            ReaderBlockVisibility(showOriginal = false, showTranslated = true),
            resolveReaderBlockVisibility(
                display = ReaderContentDisplay.TRANSLATED,
                chromocodeEnabled = true,
                showOriginalWhenChromocodeEnabled = false,
            ),
        )
    }

    @Test
    fun `TRANSLATED mode with chromocode on and connected toggle on shows strictly coded original`() {
        assertEquals(
            ReaderBlockVisibility(showOriginal = true, showTranslated = false),
            resolveReaderBlockVisibility(
                display = ReaderContentDisplay.TRANSLATED,
                chromocodeEnabled = true,
                showOriginalWhenChromocodeEnabled = true,
            ),
        )
    }

    @Test
    fun `BOTH mode always shows original and translation together`() {
        assertEquals(
            ReaderBlockVisibility(showOriginal = true, showTranslated = true),
            resolveReaderBlockVisibility(
                display = ReaderContentDisplay.BOTH,
                chromocodeEnabled = false,
                showOriginalWhenChromocodeEnabled = true,
            ),
        )
        assertEquals(
            ReaderBlockVisibility(showOriginal = true, showTranslated = true),
            resolveReaderBlockVisibility(
                display = ReaderContentDisplay.BOTH,
                chromocodeEnabled = true,
                showOriginalWhenChromocodeEnabled = true,
            ),
        )
    }
}
