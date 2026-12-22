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

