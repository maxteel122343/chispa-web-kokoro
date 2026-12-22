package com.example.data.model

object KokoroHelpers {
    fun recommendedKokoroVoice(languageCode: String): String? =
        when (languageCode.lowercase()) {
            "en-gb" -> "bf_emma"
            "en-us" -> "af_heart"
            "es-es" -> "ef_dora"
            "fr-fr" -> "ff_siwis"
            "it-it" -> "if_sara"
            "pt-br", "pt-pt" -> "pf_dora"
            "ja-jp" -> "jf_alpha"
            "zh-cn" -> "zf_xiaobei"
            else -> null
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
