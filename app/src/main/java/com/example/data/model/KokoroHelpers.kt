package com.example.data.model

object KokoroHelpers {
    const val DEFAULT_TUTOR_KOKORO_VOICE_ID = "pm_santa"

    fun recommendedKokoroVoice(languageCode: String): String? =
        when (languageCode.lowercase()) {
            "en-gb" -> "bf_emma"
            "en-us", "en" -> "af_heart"
            "es-es", "es" -> "ef_dora"
            "fr-fr", "fr" -> "ff_siwis"
            "it-it", "it" -> "if_sara"
            "pt-br", "pt-pt", "pt" -> "pf_dora"
            "ja-jp", "ja" -> "jf_alpha"
            "zh-cn", "zh-hans" -> "zf_xiaobei"
            else -> null
        }

    /**
     * Resolves the tutor voice used for explanations and reactions (separate from the target
     * pronunciation language voice). Prefers `pm_santa` (Brazilian Portuguese) when the user
     * has not explicitly picked another tutor voice.
     */
    fun resolveDefaultTutorVoice(
        availableVoices: List<KokoroVoice>,
        explanationLanguageCode: String,
        savedTutorVoiceId: String,
    ): String? {
        val explicit = savedTutorVoiceId.trim()
        if (explicit.isNotEmpty()) {
            val catalogMatch = availableVoices.firstOrNull { it.id.equals(explicit, ignoreCase = true) }
            return catalogMatch?.id ?: explicit
        }
        val pmSanta = availableVoices.firstOrNull {
            it.id.equals(DEFAULT_TUTOR_KOKORO_VOICE_ID, ignoreCase = true)
        }
        if (pmSanta != null) {
            return pmSanta.id
        }
        val langKey = languageKeyForLocale(explanationLanguageCode)
        if (langKey == "pt" && availableVoices.isEmpty()) {
            return DEFAULT_TUTOR_KOKORO_VOICE_ID
        }
        return recommendedKokoroVoice(explanationLanguageCode)
    }

    /**
     * Resolves a secondary Kokoro voice for Modo Duo (Voz B) that differs from [primaryTutorVoiceId].
     */
    fun resolveDefaultDuoPartnerVoice(
        availableVoices: List<KokoroVoice>,
        explanationLanguageCode: String,
        primaryTutorVoiceId: String?,
        savedPartnerVoiceId: String,
    ): String? {
        val explicit = savedPartnerVoiceId.trim()
        if (explicit.isNotEmpty()) {
            val catalogMatch = availableVoices.firstOrNull { it.id.equals(explicit, ignoreCase = true) }
            return catalogMatch?.id ?: explicit
        }
        val primary = primaryTutorVoiceId?.trim().orEmpty()
        val langKey = languageKeyForLocale(explanationLanguageCode)

        // Prefer a contrasting voice in the same explanation language (e.g. pf_dora vs pm_santa)
        val sameLangCandidates = availableVoices.filter {
            kokoroLanguageKey(it.id) == langKey && !it.id.equals(primary, ignoreCase = true)
        }
        if (sameLangCandidates.isNotEmpty()) {
            val primaryGender = primary.lowercase().getOrNull(1)
            val oppositeGender = sameLangCandidates.firstOrNull {
                val g = it.id.lowercase().getOrNull(1)
                g != null && g != primaryGender
            }
            return (oppositeGender ?: sameLangCandidates.first()).id
        }

        val fallbackId = when {
            langKey == "pt" && !primary.equals("pf_dora", ignoreCase = true) -> "pf_dora"
            langKey == "pt" -> "pm_alex"
            else -> availableVoices.firstOrNull { !it.id.equals(primary, ignoreCase = true) }?.id
                ?: recommendedKokoroVoice(explanationLanguageCode)
                    ?.takeUnless { it.equals(primary, ignoreCase = true) }
                ?: "pf_dora".takeUnless { it.equals(primary, ignoreCase = true) }
                ?: "pm_santa"
        }
        return fallbackId
    }

    data class KokoroVoiceGroup(
        val key: String,
        val flagEmoji: String,
        val label: String,
        val voices: List<KokoroVoice>,
    )

    private val GROUP_ORDER = listOf("pt", "en-us", "en-gb", "es", "fr", "it", "ja", "zh", "hi", "other")

    fun kokoroLanguageKey(voiceId: String): String =
        when (voiceId.trim().take(2).lowercase()) {
            "pf", "pm" -> "pt"
            "af", "am" -> "en-us"
            "bf", "bm" -> "en-gb"
            "ef", "em" -> "es"
            "ff" -> "fr"
            "if", "im" -> "it"
            "jf", "jm" -> "ja"
            "zf", "zm" -> "zh"
            "hf", "hm" -> "hi"
            else -> "other"
        }

    fun languageKeyForLocale(languageCode: String): String {
        val clean = languageCode.trim().lowercase()
        return when {
            clean.startsWith("pt") -> "pt"
            clean == "en-gb" -> "en-gb"
            clean.startsWith("en") -> "en-us"
            clean.startsWith("es") -> "es"
            clean.startsWith("fr") -> "fr"
            clean.startsWith("it") -> "it"
            clean.startsWith("ja") -> "ja"
            clean.startsWith("zh") -> "zh"
            clean.startsWith("hi") -> "hi"
            else -> "other"
        }
    }

    fun kokoroLanguageFlag(groupKey: String): String =
        when (groupKey.lowercase()) {
            "pt" -> "\uD83C\uDDE7\uD83C\uDDF7" // 🇧🇷
            "en-us" -> "\uD83C\uDDFA\uD83C\uDDF8" // 🇺🇸
            "en-gb" -> "\uD83C\uDDEC\uD83C\uDDE7" // 🇬🇧
            "es" -> "\uD83C\uDDEA\uD83C\uDDF8" // 🇪🇸
            "fr" -> "\uD83C\uDDEB\uD83C\uDDF7" // 🇫🇷
            "it" -> "\uD83C\uDDEE\uD83C\uDDF9" // 🇮🇹
            "ja" -> "\uD83C\uDDEF\uD83C\uDDF5" // 🇯🇵
            "zh" -> "\uD83C\uDDE8\uD83C\uDDF3" // 🇨🇳
            "hi" -> "\uD83C\uDDEE\uD83C\uDDF3" // 🇮🇳
            else -> "\uD83C\uDF10" // 🌐
        }

    fun kokoroLanguageGroupLabel(groupKey: String): String =
        when (groupKey.lowercase()) {
            "pt" -> "Português (Brasil)"
            "en-us" -> "English (US)"
            "en-gb" -> "English (UK)"
            "es" -> "Español"
            "fr" -> "Français"
            "it" -> "Italiano"
            "ja" -> "日本語 (Japanese)"
            "zh" -> "中文 (Chinese)"
            "hi" -> "हिन्दी (Hindi)"
            else -> "Outras vozes"
        }

    fun kokoroVoiceFlag(voiceId: String): String =
        kokoroLanguageFlag(kokoroLanguageKey(voiceId))

    fun kokoroVoiceGenderLabel(voiceId: String): String {
        val clean = voiceId.trim().lowercase()
        return when (clean.getOrNull(1)) {
            'f' -> "Feminina"
            'm' -> "Masculina"
            else -> ""
        }
    }

    fun cleanVoiceTitle(voice: KokoroVoice): String {
        val raw = voice.name.trim().ifEmpty { voice.id.trim() }
        val stripped = raw.replace(Regex("^[a-z]{2}_", RegexOption.IGNORE_CASE), "")
        return stripped
            .split('_', '-', ' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            .ifEmpty { voice.id }
    }

    fun groupVoicesByLanguage(voices: List<KokoroVoice>): List<KokoroVoiceGroup> {
        val grouped = voices
            .distinctBy { it.id.lowercase() }
            .groupBy { kokoroLanguageKey(it.id) }
        val sortedKeys = grouped.keys.sortedBy { key ->
            val idx = GROUP_ORDER.indexOf(key)
            if (idx >= 0) idx else GROUP_ORDER.size
        }
        return sortedKeys.mapNotNull { key ->
            val list = grouped[key].orEmpty()
                .sortedWith(compareBy({ cleanVoiceTitle(it).lowercase() }, { it.id.lowercase() }))
            if (list.isEmpty()) null
            else KokoroVoiceGroup(
                key = key,
                flagEmoji = kokoroLanguageFlag(key),
                label = kokoroLanguageGroupLabel(key),
                voices = list,
            )
        }
    }

    fun expectedVoicePrefixes(languageCode: String): Set<String> =
        when (languageCode.trim().lowercase()) {
            "en-gb" -> setOf("bf", "bm")
            "en-us", "en" -> setOf("af", "am")
            "es-es", "es" -> setOf("ef", "em")
            "fr-fr", "fr" -> setOf("ff")
            "it-it", "it" -> setOf("if", "im")
            "pt-br", "pt-pt", "pt" -> setOf("pf", "pm")
            "ja-jp", "ja" -> setOf("jf", "jm")
            "zh-cn", "zh-hans", "zh" -> setOf("zf", "zm")
            else -> emptySet()
        }

    fun isVoiceMatchingLanguage(voiceId: String?, languageCode: String): Boolean {
        val cleanVoice = voiceId?.trim().orEmpty()
        if (cleanVoice.length < 2) return false
        val prefixes = expectedVoicePrefixes(languageCode)
        if (prefixes.isEmpty()) return false
        return cleanVoice.take(2).lowercase() in prefixes
    }

    /**
     * Resolves a Kokoro voice strictly matching [languageCode].
     * Never returns a voice from another language/accent: if [savedVoiceId] belongs to a
     * different language, it is ignored; if Kokoro has no voice for [languageCode], returns null.
     */
    fun resolveStrictLanguageVoice(
        languageCode: String,
        savedVoiceId: String?,
        availableVoices: List<KokoroVoice> = emptyList(),
    ): String? {
        val prefixes = expectedVoicePrefixes(languageCode)
        if (prefixes.isEmpty()) return null

        val saved = savedVoiceId?.trim().orEmpty()
        if (isVoiceMatchingLanguage(saved, languageCode)) {
            val catalogMatch = availableVoices.firstOrNull { it.id.equals(saved, ignoreCase = true) }
            if (availableVoices.isEmpty() || catalogMatch != null) {
                return catalogMatch?.id ?: saved
            }
        }

        val recommended = recommendedKokoroVoice(languageCode)
        if (recommended != null) {
            if (availableVoices.isEmpty()) return recommended
            val catalogRecommended = availableVoices.firstOrNull {
                it.id.equals(recommended, ignoreCase = true)
            }
            if (catalogRecommended != null) return catalogRecommended.id
        }

        return availableVoices.firstOrNull { isVoiceMatchingLanguage(it.id, languageCode) }?.id
    }

    fun kokoroLanguageName(voiceId: String): String =
        kokoroLanguageGroupLabel(kokoroLanguageKey(voiceId))

    fun formatKokoroVoiceDisplay(voice: KokoroVoice): String {
        val key = kokoroLanguageKey(voice.id)
        return "${kokoroLanguageFlag(key)} ${kokoroLanguageGroupLabel(key)} · ${cleanVoiceTitle(voice)} (${voice.id})"
    }
}

