package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chispaDataStore by preferencesDataStore(name = "chispa_prefs")
private const val KOKORO_VOICE_ID_PREFIX = "kokoro_voice_id_"

data class UserPreferences(
    val nativeLanguage: String = "en",
    val roastIntensity: RoastIntensity = RoastIntensity.SPICY,
    val autoSpeakEnabled: Boolean = true,
    val conversationModeEnabled: Boolean = false,
    val responseMode: ResponseMode = ResponseMode.DYNAMIC,
    val ttsVoiceMode: TtsVoiceMode = TtsVoiceMode.KOKORO_FASTAPI,
    val kokoroVoiceIds: Map<String, String> = emptyMap(),
    val onboardingCompleted: Boolean = false,
)

enum class TtsVoiceMode {
    KOKORO_FASTAPI,
    SYSTEM,
    ;

    companion object {
        fun fromName(name: String): TtsVoiceMode = when (name) {
            "KOKORO" -> KOKORO_FASTAPI
            else -> entries.firstOrNull { it.name == name } ?: KOKORO_FASTAPI
        }
    }
}

class PreferencesStore(private val context: Context) {
    private object Keys {
        val NATIVE_LANGUAGE = stringPreferencesKey("native_language")
        val ROAST_INTENSITY = stringPreferencesKey("roast_intensity")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val CONVERSATION_MODE = booleanPreferencesKey("conversation_mode")
        val RESPONSE_MODE = stringPreferencesKey("response_mode")
        val TTS_VOICE_MODE = stringPreferencesKey("tts_voice_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val preferences: Flow<UserPreferences> = context.chispaDataStore.data.map { prefs ->
        UserPreferences(
            nativeLanguage = prefs[Keys.NATIVE_LANGUAGE] ?: "en",
            roastIntensity = RoastIntensity.fromName(prefs[Keys.ROAST_INTENSITY] ?: RoastIntensity.SPICY.name),
            autoSpeakEnabled = prefs[Keys.AUTO_SPEAK] ?: true,
            conversationModeEnabled = prefs[Keys.CONVERSATION_MODE] ?: false,
            responseMode = ResponseMode.fromName(prefs[Keys.RESPONSE_MODE] ?: ResponseMode.DYNAMIC.name),
            ttsVoiceMode = TtsVoiceMode.fromName(
                prefs[Keys.TTS_VOICE_MODE] ?: TtsVoiceMode.KOKORO_FASTAPI.name,
            ),
            kokoroVoiceIds = prefs.asMap().mapNotNull { (key, value) ->
                if (key.name.startsWith(KOKORO_VOICE_ID_PREFIX) && value is String) {
                    key.name.removePrefix(KOKORO_VOICE_ID_PREFIX) to value
                } else {
                    null
                }
            }.toMap(),
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
        )
    }

    suspend fun setNativeLanguage(code: String) {
        context.chispaDataStore.edit { it[Keys.NATIVE_LANGUAGE] = code }
    }

    suspend fun setRoastIntensity(intensity: RoastIntensity) {
        context.chispaDataStore.edit { it[Keys.ROAST_INTENSITY] = intensity.name }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.chispaDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setConversationMode(enabled: Boolean) {
        context.chispaDataStore.edit { it[Keys.CONVERSATION_MODE] = enabled }
    }

    suspend fun setResponseMode(mode: ResponseMode) {
        context.chispaDataStore.edit { it[Keys.RESPONSE_MODE] = mode.name }
    }

    suspend fun setTtsVoiceMode(mode: TtsVoiceMode) {
        context.chispaDataStore.edit { it[Keys.TTS_VOICE_MODE] = mode.name }
    }

    suspend fun setKokoroVoiceId(languageCode: String, voiceId: String) {
        val key = stringPreferencesKey("$KOKORO_VOICE_ID_PREFIX$languageCode")
        context.chispaDataStore.edit {
            if (voiceId.isBlank()) {
                it.remove(key)
            } else {
                it[key] = voiceId
            }
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.chispaDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }
}
