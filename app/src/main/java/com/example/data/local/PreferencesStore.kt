package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AdminFilterConfig
import com.example.data.model.DEFAULT_MY_LANGUAGE_CODE
import com.example.data.model.DEFAULT_VOICE_SPEED
import com.example.data.model.FlameShopItemId
import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderBlockStats
import com.example.data.model.ReaderContentDisplay
import com.example.data.model.ReaderPreferences
import com.example.data.model.RoastIntensity
import com.example.data.model.SwearModeLevel
import com.example.data.model.TtsVoiceMode
import com.example.data.model.UserGender
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceSilenceProfile
import com.example.data.model.sanitizeVoiceSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

private val Context.chispaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chispa_preferences",
)

class PreferencesStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonEncode = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val NATIVE_LANGUAGE = stringPreferencesKey("native_language")
        val EXPLANATION_LANGUAGE = stringPreferencesKey("explanation_language")
        val ROAST_INTENSITY = stringPreferencesKey("roast_intensity")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_enabled")
        val CONVERSATION_MODE = booleanPreferencesKey("conversation_mode_enabled")
        val ALWAYS_OPEN_MIC = booleanPreferencesKey("always_open_mic_enabled")
        val MUTE_VOICE_CUE_SOUNDS = booleanPreferencesKey("mute_voice_cue_sounds")
        val VOICE_SILENCE_PROFILE = stringPreferencesKey("voice_silence_profile")
        val SHOW_VOICE_LATENCY_DEBUG = booleanPreferencesKey("show_voice_latency_debug")
        val HEAVY_SWEAR_MODE = booleanPreferencesKey("heavy_swear_mode_enabled")
        val HEAVY_SWEAR_LEVEL = stringPreferencesKey("heavy_swear_level")
        val TTS_VOICE_MODE = stringPreferencesKey("tts_voice_mode")
        val KOKORO_VOICE_IDS = stringPreferencesKey("kokoro_voice_ids_json")
        val TUTOR_KOKORO_VOICE_ID = stringPreferencesKey("tutor_kokoro_voice_id")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val DUO_MODE_ENABLED = booleanPreferencesKey("duo_mode_enabled")
        val DUO_SECONDARY_KOKORO_VOICE_ID = stringPreferencesKey("duo_secondary_kokoro_voice_id")
        val DUO_SECONDARY_VOICE_SPEED = floatPreferencesKey("duo_secondary_voice_speed")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ADMIN_FILTER_CONFIG = stringPreferencesKey("admin_filter_config_json")
        val READER_PREFERENCES = stringPreferencesKey("reader_preferences_json")
        val READER_BLOCK_STATS = stringPreferencesKey("reader_block_stats_json")
        val SUPABASE_ACCESS_TOKEN = stringPreferencesKey("supabase_access_token")
        val SUPABASE_USER_ID = stringPreferencesKey("supabase_user_id")
        val SUPABASE_USER_EMAIL = stringPreferencesKey("supabase_user_email")
        val USER_NAME = stringPreferencesKey("user_profile_name")
        val USER_AVATAR_PATH = stringPreferencesKey("user_profile_avatar_path")
        val USER_GENDER = stringPreferencesKey("user_profile_gender")
        val SPENDABLE_XP = intPreferencesKey("spendable_xp_balance")
        val OWNED_FLAME_ITEMS = stringSetPreferencesKey("owned_flame_items")
        val EQUIPPED_FLAME_ITEM = stringPreferencesKey("equipped_flame_item_id")
        val MASTERED_PHRASES = stringSetPreferencesKey("mastered_repeat_phrases")
        val UNLOCKED_CHARACTERS = stringSetPreferencesKey("unlocked_character_ids")
        val ACTIVE_CHARACTERS = stringPreferencesKey("active_character_ids_csv")

        fun globalPersonalityKey(userId: String?): Preferences.Key<String> {
            val scope = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "local"
            return stringPreferencesKey("global_tutor_personality_$scope")
        }
    }

    val readerPreferencesFlow: Flow<ReaderPreferences> = context.chispaDataStore.data.map { prefs ->
        decodeReaderPreferences(prefs[Keys.READER_PREFERENCES], json)
    }

    val readerBlockStatsFlow: Flow<Map<String, ReaderBlockStats>> = context.chispaDataStore.data.map { prefs ->
        val raw = prefs[Keys.READER_BLOCK_STATS]
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<Map<String, ReaderBlockStats>>(raw) }
                .getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
    }

    val preferencesFlow: Flow<UserPreferences> = context.chispaDataStore.data.map { prefs ->
        val rawMap = prefs[Keys.KOKORO_VOICE_IDS]
        val parsedVoices = if (!rawMap.isNullOrBlank()) {
            runCatching { json.decodeFromString<Map<String, String>>(rawMap) }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        val modeRaw = prefs[Keys.TTS_VOICE_MODE]
        val voiceMode = if (modeRaw == TtsVoiceMode.SYSTEM.name) {
            TtsVoiceMode.SYSTEM
        } else {
            TtsVoiceMode.KOKORO_FASTAPI
        }
        val activeUserId = prefs[Keys.SUPABASE_USER_ID]
        val rawPersonality = prefs[Keys.globalPersonalityKey(activeUserId)]
        val parsedPersonality = if (!rawPersonality.isNullOrBlank()) {
            runCatching { json.decodeFromString<GlobalTutorPersonality>(rawPersonality) }
                .getOrDefault(GlobalTutorPersonality())
        } else {
            GlobalTutorPersonality()
        }
        val rawAdminConfig = prefs[Keys.ADMIN_FILTER_CONFIG]
        val parsedAdminConfig = if (!rawAdminConfig.isNullOrBlank()) {
            runCatching { json.decodeFromString<AdminFilterConfig>(rawAdminConfig) }
                .getOrDefault(AdminFilterConfig())
        } else {
            AdminFilterConfig()
        }
        UserPreferences(
            nativeLanguage = prefs[Keys.NATIVE_LANGUAGE] ?: DEFAULT_MY_LANGUAGE_CODE,
            explanationLanguage = prefs[Keys.EXPLANATION_LANGUAGE].orEmpty(),
            roastIntensity = RoastIntensity.fromName(prefs[Keys.ROAST_INTENSITY] ?: "SPICY"),
            autoSpeakEnabled = prefs[Keys.AUTO_SPEAK] ?: true,
            conversationModeEnabled = prefs[Keys.CONVERSATION_MODE] ?: true,
            alwaysOpenMicEnabled = prefs[Keys.ALWAYS_OPEN_MIC] ?: false,
            muteVoiceCueSounds = prefs[Keys.MUTE_VOICE_CUE_SOUNDS] ?: true,
            voiceSilenceProfile = VoiceSilenceProfile.fromName(prefs[Keys.VOICE_SILENCE_PROFILE]),
            showVoiceLatencyDebug = prefs[Keys.SHOW_VOICE_LATENCY_DEBUG] ?: false,
            heavySwearModeEnabled = prefs[Keys.HEAVY_SWEAR_MODE] ?: false,
            heavySwearLevel = SwearModeLevel.fromName(prefs[Keys.HEAVY_SWEAR_LEVEL]),
            ttsVoiceMode = voiceMode,
            kokoroVoiceIds = parsedVoices,
            tutorKokoroVoiceId = prefs[Keys.TUTOR_KOKORO_VOICE_ID].orEmpty(),
            voiceSpeed = sanitizeVoiceSpeed(prefs[Keys.VOICE_SPEED] ?: DEFAULT_VOICE_SPEED),
            duoModeEnabled = prefs[Keys.DUO_MODE_ENABLED] ?: false,
            duoSecondaryKokoroVoiceId = prefs[Keys.DUO_SECONDARY_KOKORO_VOICE_ID].orEmpty(),
            duoSecondaryVoiceSpeed = (prefs[Keys.DUO_SECONDARY_VOICE_SPEED] ?: 0f).let { raw ->
                if (raw > 0f && raw.isFinite()) sanitizeVoiceSpeed(raw) else 0f
            },
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            globalPersonality = parsedPersonality,
            adminFilterConfig = parsedAdminConfig,
            userName = prefs[Keys.USER_NAME].orEmpty(),
            userAvatarPath = prefs[Keys.USER_AVATAR_PATH].orEmpty(),
            userGender = UserGender.fromName(prefs[Keys.USER_GENDER]),
            spendableXp = (prefs[Keys.SPENDABLE_XP] ?: 0).coerceAtLeast(0),
            ownedFlameItems = (prefs[Keys.OWNED_FLAME_ITEMS] ?: emptySet()) + FlameShopItemId.WOOD.storageKey,
            equippedFlameItemId = prefs[Keys.EQUIPPED_FLAME_ITEM]
                ?.takeIf { it.isNotBlank() }
                ?: FlameShopItemId.WOOD.storageKey,
            masteredPhrases = prefs[Keys.MASTERED_PHRASES] ?: emptySet(),
            unlockedCharacterIds = (prefs[Keys.UNLOCKED_CHARACTERS] ?: emptySet()) + com.example.data.model.CharacterRoster.STARTER_IDS,
            activeCharacterIds = com.example.data.model.CharacterRoster.resolveActiveSpecs(
                activeIds = prefs[Keys.ACTIVE_CHARACTERS]
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty(),
                unlockedIds = (prefs[Keys.UNLOCKED_CHARACTERS] ?: emptySet()) + com.example.data.model.CharacterRoster.STARTER_IDS,
            ).map { it.id },
        )

    }

    suspend fun current(): UserPreferences = preferencesFlow.first()

    suspend fun setNativeLanguage(code: String) {
        context.chispaDataStore.edit { it[Keys.NATIVE_LANGUAGE] = code }
    }

    suspend fun setExplanationLanguage(code: String) {
        context.chispaDataStore.edit { prefs ->
            val trimmed = code.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.EXPLANATION_LANGUAGE)
            } else {
                prefs[Keys.EXPLANATION_LANGUAGE] = trimmed
            }
        }
    }

    suspend fun setTutorKokoroVoiceId(voiceId: String) {
        context.chispaDataStore.edit { prefs ->
            val trimmed = voiceId.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.TUTOR_KOKORO_VOICE_ID)
            } else {
                prefs[Keys.TUTOR_KOKORO_VOICE_ID] = trimmed
            }
        }
    }

    suspend fun setDuoModeEnabled(enabled: Boolean) {
        context.chispaDataStore.edit { it[Keys.DUO_MODE_ENABLED] = enabled }
    }

    suspend fun setDuoSecondaryKokoroVoiceId(voiceId: String) {
        context.chispaDataStore.edit { prefs ->
            val trimmed = voiceId.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.DUO_SECONDARY_KOKORO_VOICE_ID)
            } else {
                prefs[Keys.DUO_SECONDARY_KOKORO_VOICE_ID] = trimmed
            }
        }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.VOICE_SPEED] = sanitizeVoiceSpeed(speed)
        }
    }

    suspend fun setDuoSecondaryVoiceSpeed(speed: Float) {
        context.chispaDataStore.edit { prefs ->
            if (speed <= 0f || !speed.isFinite()) {
                prefs.remove(Keys.DUO_SECONDARY_VOICE_SPEED)
            } else {
                prefs[Keys.DUO_SECONDARY_VOICE_SPEED] = sanitizeVoiceSpeed(speed)
            }
        }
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

    suspend fun setAlwaysOpenMic(enabled: Boolean) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.ALWAYS_OPEN_MIC] = enabled
            if (enabled) {
                prefs[Keys.CONVERSATION_MODE] = true
            }
        }
    }

    suspend fun setMuteVoiceCueSounds(muted: Boolean) {
        context.chispaDataStore.edit { it[Keys.MUTE_VOICE_CUE_SOUNDS] = muted }
    }

    suspend fun setVoiceSilenceProfile(profile: VoiceSilenceProfile) {
        context.chispaDataStore.edit { it[Keys.VOICE_SILENCE_PROFILE] = profile.name }
    }

    suspend fun setShowVoiceLatencyDebug(enabled: Boolean) {
        context.chispaDataStore.edit { it[Keys.SHOW_VOICE_LATENCY_DEBUG] = enabled }
    }

    suspend fun setHeavySwearMode(enabled: Boolean) {
        context.chispaDataStore.edit { it[Keys.HEAVY_SWEAR_MODE] = enabled }
    }

    suspend fun setHeavySwearLevel(level: SwearModeLevel) {
        context.chispaDataStore.edit { it[Keys.HEAVY_SWEAR_LEVEL] = level.name }
    }

    suspend fun setTtsVoiceMode(mode: TtsVoiceMode) {
        context.chispaDataStore.edit { it[Keys.TTS_VOICE_MODE] = mode.name }
    }

    suspend fun setKokoroVoiceId(languageCode: String, voiceId: String) {
        context.chispaDataStore.edit { prefs ->
            val currentMap = prefs[Keys.KOKORO_VOICE_IDS]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = currentMap.toMutableMap()
            if (voiceId.isBlank()) {
                updated.remove(languageCode)
            } else {
                updated[languageCode] = voiceId.trim()
            }
            prefs[Keys.KOKORO_VOICE_IDS] = json.encodeToString(updated)
        }
    }

    suspend fun updateGlobalPersonality(
        transform: (GlobalTutorPersonality) -> GlobalTutorPersonality,
    ) {
        context.chispaDataStore.edit { prefs ->
            val key = Keys.globalPersonalityKey(prefs[Keys.SUPABASE_USER_ID])
            val current = prefs[key]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<GlobalTutorPersonality>(it) }
                    .getOrDefault(GlobalTutorPersonality())
            } ?: GlobalTutorPersonality()
            val updated = transform(current).copy(
                updatedAt = System.currentTimeMillis(),
                schemaVersion = 2,
            )
            prefs[key] = json.encodeToString(updated)
        }
    }

    suspend fun updateAdminFilterConfig(
        transform: (AdminFilterConfig) -> AdminFilterConfig,
    ) {
        context.chispaDataStore.edit { prefs ->
            val current = prefs[Keys.ADMIN_FILTER_CONFIG]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<AdminFilterConfig>(it) }
                    .getOrDefault(AdminFilterConfig())
            } ?: AdminFilterConfig()
            prefs[Keys.ADMIN_FILTER_CONFIG] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateReaderPreferences(
        transform: (ReaderPreferences) -> ReaderPreferences,
    ) {
        context.chispaDataStore.edit { prefs ->
            val current = decodeReaderPreferences(prefs[Keys.READER_PREFERENCES], json)
            prefs[Keys.READER_PREFERENCES] = jsonEncode.encodeToString(transform(current))
        }
    }

    suspend fun updateReaderBlockStats(
        blockKey: String,
        transform: (ReaderBlockStats) -> ReaderBlockStats,
    ) {
        if (blockKey.isBlank()) return
        context.chispaDataStore.edit { prefs ->
            val currentMap = prefs[Keys.READER_BLOCK_STATS]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<Map<String, ReaderBlockStats>>(it) }
                    .getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = currentMap.toMutableMap()
            val existing = updated[blockKey] ?: ReaderBlockStats(blockKey = blockKey)
            updated[blockKey] = transform(existing)
            prefs[Keys.READER_BLOCK_STATS] = json.encodeToString(updated)
        }
    }

    suspend fun getGlobalPersonalityForUser(userId: String?): GlobalTutorPersonality {

        val prefs = context.chispaDataStore.data.first()
        val raw = prefs[Keys.globalPersonalityKey(userId)]
        return if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<GlobalTutorPersonality>(raw) }
                .getOrDefault(GlobalTutorPersonality())
        } else {
            GlobalTutorPersonality()
        }
    }

    suspend fun replaceGlobalPersonalityForUser(
        userId: String,
        personality: GlobalTutorPersonality,
    ) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.globalPersonalityKey(userId)] = json.encodeToString(personality)
        }
    }

    suspend fun completeOnboarding(nativeCode: String, intensity: RoastIntensity) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.NATIVE_LANGUAGE] = nativeCode
            prefs[Keys.ROAST_INTENSITY] = intensity.name
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun saveSupabaseSession(accessToken: String, userId: String, email: String?) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.SUPABASE_ACCESS_TOKEN] = accessToken
            prefs[Keys.SUPABASE_USER_ID] = userId
            prefs[Keys.SUPABASE_USER_EMAIL] = email.orEmpty()
        }
    }

    suspend fun clearSupabaseSession() {
        context.chispaDataStore.edit { prefs ->
            prefs.remove(Keys.SUPABASE_ACCESS_TOKEN)
            prefs.remove(Keys.SUPABASE_USER_ID)
            prefs.remove(Keys.SUPABASE_USER_EMAIL)
        }
    }

    suspend fun getSupabaseSession(): Triple<String, String, String>? {
        val prefs = context.chispaDataStore.data.first()
        val token = prefs[Keys.SUPABASE_ACCESS_TOKEN].orEmpty()
        val userId = prefs[Keys.SUPABASE_USER_ID].orEmpty()
        val email = prefs[Keys.SUPABASE_USER_EMAIL].orEmpty()
        return if (token.isNotBlank() && userId.isNotBlank()) Triple(token, userId, email) else null
    }

    suspend fun setUserProfileName(name: String) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim().take(48)
        }
    }

    suspend fun setUserGender(gender: UserGender) {
        context.chispaDataStore.edit { prefs ->
            prefs[Keys.USER_GENDER] = gender.name
        }
    }

    suspend fun setUserAvatarPath(path: String) {
        context.chispaDataStore.edit { prefs ->
            val trimmed = path.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.USER_AVATAR_PATH)
            } else {
                prefs[Keys.USER_AVATAR_PATH] = trimmed
            }
        }
    }

    suspend fun addSpendableXp(delta: Int): Int {
        var next = 0
        context.chispaDataStore.edit { prefs ->
            val current = (prefs[Keys.SPENDABLE_XP] ?: 0).coerceAtLeast(0)
            next = (current + delta).coerceAtLeast(0)
            prefs[Keys.SPENDABLE_XP] = next
        }
        return next
    }

    suspend fun purchaseFlameItem(itemId: String, cost: Int): Boolean {
        var purchased = false
        context.chispaDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_FLAME_ITEMS] ?: emptySet()) + FlameShopItemId.WOOD.storageKey
            if (itemId in owned) {
                prefs[Keys.EQUIPPED_FLAME_ITEM] = itemId
                purchased = true
                return@edit
            }
            val currentXp = (prefs[Keys.SPENDABLE_XP] ?: 0).coerceAtLeast(0)
            if (currentXp >= cost) {
                prefs[Keys.SPENDABLE_XP] = currentXp - cost
                prefs[Keys.OWNED_FLAME_ITEMS] = owned + itemId
                prefs[Keys.EQUIPPED_FLAME_ITEM] = itemId
                purchased = true
            }
        }
        return purchased
    }

    suspend fun equipFlameItem(itemId: String) {
        context.chispaDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_FLAME_ITEMS] ?: emptySet()) + FlameShopItemId.WOOD.storageKey
            if (itemId in owned) {
                prefs[Keys.EQUIPPED_FLAME_ITEM] = itemId
            }
        }
    }

    suspend fun markPhraseMastered(phraseKey: String) {
        val clean = phraseKey.trim()
        if (clean.isEmpty()) return
        context.chispaDataStore.edit { prefs ->
            val current = prefs[Keys.MASTERED_PHRASES] ?: emptySet()
            if (clean !in current) {
                prefs[Keys.MASTERED_PHRASES] = (current + clean).toList().takeLast(200).toSet()
            }
        }
    }

    suspend fun unlockCharacter(characterId: String, cost: Int): Boolean {
        val cleanId = characterId.trim().lowercase()
        var ok = false
        context.chispaDataStore.edit { prefs ->
            val unlocked = (prefs[Keys.UNLOCKED_CHARACTERS] ?: emptySet()) + com.example.data.model.CharacterRoster.STARTER_IDS
            if (cleanId in unlocked) {
                ok = true
                return@edit
            }
            val currentXp = (prefs[Keys.SPENDABLE_XP] ?: 0).coerceAtLeast(0)
            if (currentXp >= cost) {
                prefs[Keys.SPENDABLE_XP] = currentXp - cost
                val nextUnlocked = unlocked + cleanId
                prefs[Keys.UNLOCKED_CHARACTERS] = nextUnlocked
                val currentActive = prefs[Keys.ACTIVE_CHARACTERS]
                    ?.split(',')
                    ?.map { it.trim().lowercase() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                if (currentActive.size < com.example.data.model.MAX_ACTIVE_CHARACTERS) {
                    val nextActive = com.example.data.model.updateActiveCharacterSquad(currentActive, nextUnlocked, cleanId)
                    prefs[Keys.ACTIVE_CHARACTERS] = nextActive.joinToString(",")
                }
                ok = true
            }
        }
        return ok
    }

    suspend fun unlockCharacterTrio(characterIds: List<String>, bundleCost: Int): Boolean {
        val cleanIds = characterIds.map { it.trim().lowercase() }.distinct()
        var ok = false
        context.chispaDataStore.edit { prefs ->
            val unlocked = (prefs[Keys.UNLOCKED_CHARACTERS] ?: emptySet()) + com.example.data.model.CharacterRoster.STARTER_IDS
            if (cleanIds.all { it in unlocked }) {
                ok = true
                return@edit
            }
            val currentXp = (prefs[Keys.SPENDABLE_XP] ?: 0).coerceAtLeast(0)
            if (currentXp >= bundleCost) {
                prefs[Keys.SPENDABLE_XP] = currentXp - bundleCost
                val nextUnlocked = unlocked + cleanIds
                prefs[Keys.UNLOCKED_CHARACTERS] = nextUnlocked
                // Put the unlocked trio directly in spotlight if user wants all 3 active immediately
                prefs[Keys.ACTIVE_CHARACTERS] = cleanIds
                    .take(com.example.data.model.MAX_ACTIVE_CHARACTERS)
                    .joinToString(",")
                ok = true
            }
        }
        return ok
    }

    suspend fun toggleOrSwapActiveCharacter(targetId: String, replaceId: String? = null) {
        context.chispaDataStore.edit { prefs ->
            val unlocked = (prefs[Keys.UNLOCKED_CHARACTERS] ?: emptySet()) + com.example.data.model.CharacterRoster.STARTER_IDS
            val currentActive = prefs[Keys.ACTIVE_CHARACTERS]
                ?.split(',')
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
                .ifEmpty { listOf("chispa") }
            val nextActive = com.example.data.model.updateActiveCharacterSquad(
                currentActiveIds = currentActive,
                unlockedIds = unlocked,
                targetId = targetId,
                replaceId = replaceId,
            )
            prefs[Keys.ACTIVE_CHARACTERS] = nextActive.joinToString(",")
        }
    }
}

/**
 * Decodes saved [ReaderPreferences] JSON without overwriting legacy users' choices.
 * Older builds saved JSON with `encodeDefaults = false`, so missing `backgroundTheme`
 * or `showOnlyTranslation` keys in an existing record represent the previous defaults
 * (`PAPER` and `false`). Truly new installs have a null/blank record and receive the new
 * defaults (`NIGHT`, `showOnlyTranslation = true`, `CODE_4`, `COLOR_BACKGROUND`, and
 * `autoTranslateFirstPartEnabled = true`).
 */
internal fun decodeReaderPreferences(
    raw: String?,
    json: Json = Json { ignoreUnknownKeys = true },
): ReaderPreferences {
    if (raw.isNullOrBlank()) return ReaderPreferences()
    return runCatching {
        val obj = json.parseToJsonElement(raw).jsonObject
        val decoded = json.decodeFromString<ReaderPreferences>(raw)
        val hasBackgroundTheme = obj.containsKey("backgroundTheme")
        val hasShowOnlyTranslation = obj.containsKey("showOnlyTranslation")
        val hasContentDisplay = obj.containsKey("contentDisplay")
        val hasLoopBlockAudio = obj.containsKey("loopBlockAudioEnabled")
        val resolvedShowOnlyTranslation = if (hasShowOnlyTranslation) decoded.showOnlyTranslation else false
        val resolvedContentDisplay = if (hasContentDisplay) {
            decoded.contentDisplay
        } else if (resolvedShowOnlyTranslation) {
            ReaderContentDisplay.TRANSLATED
        } else {
            ReaderContentDisplay.BOTH
        }
        val resolvedLoopBlockAudio = if (hasLoopBlockAudio) {
            decoded.loopBlockAudioEnabled
        } else {
            decoded.chromocodeEnabled
        }
        val resolvedFollowByWord = decoded.followByWordEnabled
        val resolvedFollowBySentence = if (resolvedFollowByWord) false else decoded.followBySentenceEnabled
        decoded.copy(
            backgroundTheme = if (hasBackgroundTheme) decoded.backgroundTheme else ReaderBackgroundTheme.PAPER,
            showOnlyTranslation = resolvedShowOnlyTranslation,
            contentDisplay = resolvedContentDisplay,
            loopBlockAudioEnabled = resolvedLoopBlockAudio,
            readerSpeechSpeed = com.example.data.model.sanitizeReaderSpeechSpeed(decoded.readerSpeechSpeed),
            followByWordEnabled = resolvedFollowByWord,
            followBySentenceEnabled = resolvedFollowBySentence,
        )
    }.getOrDefault(ReaderPreferences())
}
