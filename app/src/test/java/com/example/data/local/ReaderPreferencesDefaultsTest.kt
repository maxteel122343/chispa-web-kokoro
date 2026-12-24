package com.example.data.local

import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderContentDisplay
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderUiState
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
}
