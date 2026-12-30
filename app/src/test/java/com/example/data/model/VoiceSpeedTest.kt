package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSpeedTest {

    @Test
    fun defaultVoiceSpeedIs13xAndOptionsMatchSpec() {
        assertEquals(1.3f, DEFAULT_VOICE_SPEED, 0.001f)
        assertEquals(listOf(0.5f, 1.0f, 1.3f, 1.5f, 2.0f), VOICE_SPEED_OPTIONS)
    }

    @Test
    fun userPreferencesDefaultsTo13xAndFollowsGlobalForDuoPartner() {
        val prefs = UserPreferences()
        assertEquals(1.3f, prefs.voiceSpeed, 0.001f)
        assertEquals(1.3f, prefs.effectiveVoiceSpeed(), 0.001f)
        assertEquals(0f, prefs.duoSecondaryVoiceSpeed, 0.001f)
        assertEquals(1.3f, prefs.resolveDuoPartnerVoiceSpeed(), 0.001f)
    }

    @Test
    fun duoPartnerFollowsGlobalWhenUnsetAndUsesCustomSpeedWhenConfigured() {
        val followingGlobal = UserPreferences(voiceSpeed = 1.5f, duoSecondaryVoiceSpeed = 0f)
        assertEquals(1.5f, followingGlobal.resolveDuoPartnerVoiceSpeed(), 0.001f)

        val customPartner = UserPreferences(voiceSpeed = 1.3f, duoSecondaryVoiceSpeed = 2.0f)
        assertEquals(1.3f, customPartner.effectiveVoiceSpeed(), 0.001f)
        assertEquals(2.0f, customPartner.resolveDuoPartnerVoiceSpeed(), 0.001f)
    }

    @Test
    fun sanitizeVoiceSpeedClampsOutOfRangeAndRejectsInvalidValues() {
        assertEquals(0.5f, sanitizeVoiceSpeed(0.1f), 0.001f)
        assertEquals(2.0f, sanitizeVoiceSpeed(3.5f), 0.001f)
        assertEquals(1.3f, sanitizeVoiceSpeed(0f), 0.001f)
        assertEquals(1.3f, sanitizeVoiceSpeed(-1f), 0.001f)
        assertEquals(1.3f, sanitizeVoiceSpeed(Float.NaN), 0.001f)
        assertEquals(1.3f, sanitizeVoiceSpeed(Float.POSITIVE_INFINITY), 0.001f)
    }

    @Test
    fun formatVoiceSpeedLabelUsesExpectedSuffix() {
        assertEquals("0.5x", formatVoiceSpeedLabel(0.5f))
        assertEquals("1.0x", formatVoiceSpeedLabel(1.0f))
        assertEquals("1.3x", formatVoiceSpeedLabel(1.3f))
        assertEquals("1.5x", formatVoiceSpeedLabel(1.5f))
        assertEquals("2.0x", formatVoiceSpeedLabel(2.0f))
    }
}
