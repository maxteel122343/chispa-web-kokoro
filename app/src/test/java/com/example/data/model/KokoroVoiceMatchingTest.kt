package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KokoroVoiceMatchingTest {

    @Test
    fun `matches native voice prefixes for supported Kokoro languages`() {
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("bf_emma", "en-GB"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("bm_george", "en-gb"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("af_heart", "en-US"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("am_michael", "en-US"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("ef_dora", "es-ES"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("ff_siwis", "fr-FR"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("if_sara", "it-IT"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("pf_dora", "pt-BR"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("pm_santa", "pt-BR"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("jf_alpha", "ja-JP"))
        assertTrue(KokoroHelpers.isVoiceMatchingLanguage("zf_xiaobei", "zh-CN"))
    }

    @Test
    fun `rejects wrong-language voice prefixes to avoid accented playback`() {
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("pm_santa", "en-US"))
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("pm_santa", "en-GB"))
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("af_heart", "pt-BR"))
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("bf_emma", "en-US"))
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("ef_dora", "fr-FR"))
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("af_heart", "de-DE"))
        assertFalse(KokoroHelpers.isVoiceMatchingLanguage("", "en-US"))
    }

    @Test
    fun `resolveStrictLanguageVoice ignores mismatched saved voice and picks native voice`() {
        val catalog = listOf(
            KokoroVoice("pm_santa", "Santa"),
            KokoroVoice("af_bella", "Bella"),
            KokoroVoice("bf_emma", "Emma"),
            KokoroVoice("ef_dora", "Dora"),
        )
        // Saved Portuguese voice for English US must be ignored; picks matching US catalog voice.
        assertEquals(
            "af_bella",
            KokoroHelpers.resolveStrictLanguageVoice("en-US", savedVoiceId = "pm_santa", availableVoices = catalog),
        )
        // Saved matching voice is preserved.
        assertEquals(
            "bf_emma",
            KokoroHelpers.resolveStrictLanguageVoice("en-GB", savedVoiceId = "bf_emma", availableVoices = catalog),
        )
        // Unsupported Kokoro language returns null instead of falling back to another accent.
        assertNull(
            KokoroHelpers.resolveStrictLanguageVoice("de-DE", savedVoiceId = "af_bella", availableVoices = catalog),
        )
        assertNull(
            KokoroHelpers.resolveStrictLanguageVoice("ko-KR", savedVoiceId = null, availableVoices = catalog),
        )
        assertNull(
            KokoroHelpers.resolveStrictLanguageVoice("ru-RU", savedVoiceId = "pm_santa", availableVoices = emptyList()),
        )
    }

    @Test
    fun `resolveStrictLanguageVoice uses recommended voice when catalog is empty`() {
        assertEquals(
            "bf_emma",
            KokoroHelpers.resolveStrictLanguageVoice("en-GB", savedVoiceId = "pm_santa", availableVoices = emptyList()),
        )
        assertEquals(
            "pf_dora",
            KokoroHelpers.resolveStrictLanguageVoice("pt-BR", savedVoiceId = "af_heart", availableVoices = emptyList()),
        )
    }

    @Test
    fun `groupVoicesByLanguage groups pt-BR options under Brazil flag and keeps languages separate`() {
        val mixed = listOf(
            KokoroVoice("af_heart", "af_heart"),
            KokoroVoice("pm_santa", "pm_santa"),
            KokoroVoice("bf_emma", "Emma"),
            KokoroVoice("pf_dora", "Dora"),
            KokoroVoice("pm_alex", "pm_alex"),
            KokoroVoice("ef_dora", "ef_dora"),
        )
        val groups = KokoroHelpers.groupVoicesByLanguage(mixed)
        assertEquals(listOf("pt", "en-us", "en-gb", "es"), groups.map { it.key })

        val ptGroup = groups.first { it.key == "pt" }
        assertEquals("\uD83C\uDDE7\uD83C\uDDF7", ptGroup.flagEmoji)
        assertEquals("Português (Brasil)", ptGroup.label)
        assertEquals(listOf("pm_alex", "pf_dora", "pm_santa"), ptGroup.voices.map { it.id })
        assertEquals("Masculina", KokoroHelpers.kokoroVoiceGenderLabel("pm_santa"))
        assertEquals("Feminina", KokoroHelpers.kokoroVoiceGenderLabel("pf_dora"))
        assertEquals("Santa", KokoroHelpers.cleanVoiceTitle(KokoroVoice("pm_santa", "pm_santa")))
        assertEquals("Alex", KokoroHelpers.cleanVoiceTitle(KokoroVoice("pm_alex", "pm_alex")))
        assertTrue(KokoroHelpers.formatKokoroVoiceDisplay(KokoroVoice("pm_santa", "pm_santa")).contains("\uD83C\uDDE7\uD83C\uDDF7"))
    }

    @Test
    fun `resolveDefaultTutorVoice prefers pm_santa when blank even before catalog loads`() {
        assertEquals(
            "pm_santa",
            KokoroHelpers.resolveDefaultTutorVoice(
                availableVoices = emptyList(),
                explanationLanguageCode = "pt-BR",
                savedTutorVoiceId = "",
            ),
        )
        assertEquals(
            "pm_alex",
            KokoroHelpers.resolveDefaultTutorVoice(
                availableVoices = emptyList(),
                explanationLanguageCode = "pt-BR",
                savedTutorVoiceId = "pm_alex",
            ),
        )
        assertEquals(
            "pm_santa",
            KokoroHelpers.resolveDefaultTutorVoice(
                availableVoices = listOf(KokoroVoice("pf_dora", "Dora"), KokoroVoice("pm_santa", "Santa")),
                explanationLanguageCode = "pt-BR",
                savedTutorVoiceId = "pm_santa",
            ),
        )
    }
}
