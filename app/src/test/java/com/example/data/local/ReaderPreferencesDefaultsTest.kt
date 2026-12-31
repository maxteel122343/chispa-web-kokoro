package com.example.data.local

import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderContentDisplay
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderUiState
import com.example.data.model.formatReaderSpeechSpeed
import com.example.data.model.parseChromocodeBgArgb
import com.example.data.model.sanitizeChromocodeBgHex
import com.example.data.model.sanitizeReaderSpeechSpeed
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPreferencesDefaultsTest {

    @Test
    fun `new installation defaults to night theme, translation only, code 4, background color, and auto-translate enabled`() {
        val prefs = decodeReaderPreferences(null)
        assertEquals(ReaderBackgroundTheme.NIGHT, prefs.backgroundTheme)
        assertTrue(prefs.showOnlyTranslation)
        assertEquals(ReaderContentDisplay.TRANSLATED, prefs.contentDisplay)
        assertTrue(prefs.showOriginalWhenChromocodeEnabled)
        assertEquals(ReaderChromocodeMode.CODE_4, prefs.chromocodeMode)
        assertEquals(ReaderChromocodeColorStyle.COLOR_BACKGROUND, prefs.chromocodeColorStyle)
        assertTrue(prefs.autoTranslateFirstPartEnabled)
        assertTrue(prefs.chromocodeShowOrderNumbers)
        assertTrue(prefs.chromocodeUseDefaultBgForUncolored)
        assertEquals(ReaderPreferences.DEFAULT_UNCOLORED_BG_HEX, prefs.chromocodeDefaultBgHex)
        assertTrue(prefs.chromocodeLegendPinned)
        assertFalse(prefs.chromocodeLegendDocked)
        assertFalse(prefs.chromocodeLegendMinimized)
        assertFalse(prefs.showWordTranslationOnClick)
        assertFalse(prefs.showSentenceTranslationOnClick)
        assertEquals(1.0f, prefs.readerSpeechSpeed, 0.0001f)
        assertFalse(prefs.followByWordEnabled)
        assertFalse(prefs.followBySentenceEnabled)
        assertFalse(prefs.loopBlockAudioEnabled)
        assertNull(prefs.preferredTranslationLanguageCode)
        assertEquals(ReaderContentDisplay.TRANSLATED, ReaderUiState().contentDisplay)
    }

    @Test
    fun `legacy saved json without backgroundTheme or showOnlyTranslation preserves old defaults`() {
        val legacyJson = """{"fontSizeSp":19.0,"chromocodeEnabled":true}"""
        val decoded = decodeReaderPreferences(legacyJson)

        assertEquals(ReaderBackgroundTheme.PAPER, decoded.backgroundTheme)
        assertFalse(decoded.showOnlyTranslation)
        assertEquals(ReaderContentDisplay.BOTH, decoded.contentDisplay)
        assertTrue(decoded.showOriginalWhenChromocodeEnabled)
        assertTrue(decoded.chromocodeEnabled)
        assertTrue(decoded.loopBlockAudioEnabled)
        assertEquals(19.0f, decoded.fontSizeSp)
    }

    @Test
    fun `legacy saved json with explicit backgroundTheme preserves user selection`() {
        val legacyJson = """{"backgroundTheme":"SEPIA","fontSizeSp":16.0}"""
        val decoded = decodeReaderPreferences(legacyJson)

        assertEquals(ReaderBackgroundTheme.SEPIA, decoded.backgroundTheme)
        assertFalse(decoded.showOnlyTranslation)
        assertEquals(ReaderContentDisplay.BOTH, decoded.contentDisplay)
    }

    @Test
    fun `legacy saved json with showOnlyTranslation true derives TRANSLATED contentDisplay`() {
        val legacyJson = """{"showOnlyTranslation":true,"backgroundTheme":"NIGHT"}"""
        val decoded = decodeReaderPreferences(legacyJson)

        assertTrue(decoded.showOnlyTranslation)
        assertEquals(ReaderContentDisplay.TRANSLATED, decoded.contentDisplay)
        assertEquals(ReaderBackgroundTheme.NIGHT, decoded.backgroundTheme)
    }

    @Test
    fun `explicit encodeDefaults round trips custom chromocode mode, color style, auto-translate, and preferred language`() {
        val jsonEncode = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        val custom = ReaderPreferences(
            backgroundTheme = ReaderBackgroundTheme.NIGHT,
            showOnlyTranslation = false,
            contentDisplay = ReaderContentDisplay.ORIGINAL,
            chromocodeEnabled = true,
            showOriginalWhenChromocodeEnabled = false,
            chromocodeMode = ReaderChromocodeMode.CODE_3,
            chromocodeColorStyle = ReaderChromocodeColorStyle.COLOR_LETTERS,
            autoTranslateFirstPartEnabled = false,
            preferredTranslationLanguageCode = "es-ES",
        )
        val encoded = jsonEncode.encodeToString(custom)
        val decoded = decodeReaderPreferences(encoded)

        assertEquals(ReaderBackgroundTheme.NIGHT, decoded.backgroundTheme)
        assertFalse(decoded.showOnlyTranslation)
        assertEquals(ReaderContentDisplay.ORIGINAL, decoded.contentDisplay)
        assertTrue(decoded.chromocodeEnabled)
        assertFalse(decoded.showOriginalWhenChromocodeEnabled)
        assertEquals(ReaderChromocodeMode.CODE_3, decoded.chromocodeMode)
        assertEquals(ReaderChromocodeColorStyle.COLOR_LETTERS, decoded.chromocodeColorStyle)
        assertFalse(decoded.autoTranslateFirstPartEnabled)
        assertEquals("es-ES", decoded.preferredTranslationLanguageCode)
    }

    @Test
    fun `explicit loopBlockAudioEnabled false is preserved even when chromocodeEnabled is true`() {
        val jsonStr = """{"chromocodeEnabled":true,"loopBlockAudioEnabled":false}"""
        val decoded = decodeReaderPreferences(jsonStr)
        assertTrue(decoded.chromocodeEnabled)
        assertFalse(decoded.loopBlockAudioEnabled)
    }

    @Test
    fun `followByWordEnabled takes precedence over followBySentenceEnabled on decode`() {
        val jsonStr = """{"followByWordEnabled":true,"followBySentenceEnabled":true}"""
        val decoded = decodeReaderPreferences(jsonStr)
        assertTrue(decoded.followByWordEnabled)
        assertFalse(decoded.followBySentenceEnabled)
    }

    @Test
    fun `reader speech speed clamps to 0_2x to 2_0x and snaps to 0_05x step`() {
        assertEquals(0.20f, sanitizeReaderSpeechSpeed(0.05f), 0.0001f)
        assertEquals(2.00f, sanitizeReaderSpeechSpeed(3.5f), 0.0001f)
        assertEquals(0.70f, sanitizeReaderSpeechSpeed(0.71f), 0.0001f)
        assertEquals(0.85f, sanitizeReaderSpeechSpeed(0.84f), 0.0001f)
        assertEquals(1.35f, sanitizeReaderSpeechSpeed(1.36f), 0.0001f)
        assertEquals("0.70x", formatReaderSpeechSpeed(0.7f))
        assertEquals("1.35x", formatReaderSpeechSpeed(1.35f))
        assertEquals("0.20x", formatReaderSpeechSpeed(0.1f))
        assertEquals("2.00x", formatReaderSpeechSpeed(2.5f))
    }

    @Test
    fun `chromocode default background hex sanitizes and parses safely`() {
        assertEquals("#2E3A46", sanitizeChromocodeBgHex("2e3a46"))
        assertEquals("#1F4D3F", sanitizeChromocodeBgHex("  #1f4d3f  "))
        assertEquals("#5A5A5A", sanitizeChromocodeBgHex("invalid"))
        assertEquals("#5A5A5A", sanitizeChromocodeBgHex("#12345"))
        assertEquals(0xFF5A5A5AL, parseChromocodeBgArgb("#5A5A5A"))
        assertEquals(0xFF2E3A46L, parseChromocodeBgArgb("2e3a46"))
    }
}

