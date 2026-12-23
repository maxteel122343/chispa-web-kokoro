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
     * pronunciation language voice). Prefers `pm_santa` (Brazilian Portuguese) when present in
     * the loaded Kokoro catalog and the user has not explicitly picked another tutor voice.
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
        return recommendedKokoroVoice(explanationLanguageCode)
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
        when (voiceId.take(2).lowercase()) {
            "af", "am" -> "English (US)"
            "bf", "bm" -> "English (UK)"
            "ef", "em" -> "Spanish"
            "ff" -> "French"
            "hf", "hm" -> "Hindi"
            "if", "im" -> "Italian"
            "jf", "jm" -> "Japanese"
            "pf", "pm" -> "Portuguese (Brazil)"
            "zf", "zm" -> "Chinese"
            else -> "Kokoro"
        }

    fun formatKokoroVoiceDisplay(voice: KokoroVoice): String =
        "${kokoroLanguageName(voice.id)} · ${voice.name} (${voice.id})"
}

