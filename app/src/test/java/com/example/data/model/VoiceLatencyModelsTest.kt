package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLatencyModelsTest {

    @Test
    fun sentenceSplitterEmitsCompleteSentencesAndIgnoresDecimalsAndEllipsis() {
        val emitted = mutableListOf<String>()
        val splitter = SentenceStreamSplitter(
            minFirstSentenceChars = 10,
            minSentenceChars = 16,
            onSentence = { emitted.add(it) },
        )

        splitter.append("Tudo certo! ")
        assertEquals(listOf("Tudo certo!"), emitted)

        splitter.append("O valor é 1.5 metros... ")
        assertEquals(1, emitted.size)

        splitter.append("E depois continuamos às 09:30 sem pressa.")
        splitter.finish()
        assertEquals(2, emitted.size)
        assertEquals("O valor é 1.5 metros... E depois continuamos às 09:30 sem pressa.", emitted[1])
    }

    @Test
    fun jsonReplyExtractorStreamsEscapesAndUnicodeWithoutLeakingActions() {
        val deltas = StringBuilder()
        val extractor = JsonReplyStreamExtractor { deltas.append(it) }

        extractor.feed("{\"rep")
        extractor.feed("ly\":\"Ol\\u00e1, ")
        extractor.feed("tudo \\\"bem\\\"?*\\nVamos lá!\",\"actions\":[{\"type\":\"start\"}]}")
        extractor.finish()

        assertEquals("Olá, tudo \"bem\"? Vamos lá!", deltas.toString())
        assertEquals(deltas.toString(), extractor.extractedReplySoFar())
    }

    @Test
    fun jsonReplyExtractorPassesPlainTextDirectly() {
        val deltas = StringBuilder()
        val extractor = JsonReplyStreamExtractor { deltas.append(it) }

        extractor.feed("Claro, *posso* ajudar agora.")
        extractor.finish()

        assertEquals("Claro, posso ajudar agora.", deltas.toString())
    }

    @Test
    fun voiceSilenceProfileFromNameDefaultsToBalanced() {
        assertEquals(VoiceSilenceProfile.FAST, VoiceSilenceProfile.fromName("fast"))
        assertEquals(VoiceSilenceProfile.PATIENT, VoiceSilenceProfile.fromName("PATIENT"))
        assertEquals(VoiceSilenceProfile.BALANCED, VoiceSilenceProfile.fromName(null))
        assertEquals(VoiceSilenceProfile.BALANCED, VoiceSilenceProfile.fromName("unknown"))
        assertEquals(1200L, VoiceSilenceProfile.BALANCED.silenceMs)
        assertFalse(VoiceSilenceProfile.BALANCED.patientMode)
        assertTrue(VoiceSilenceProfile.PATIENT.patientMode)
    }

    @Test
    fun compactBadgeIncludesSegmentCountOnlyWhenMultipleAndRetryFlagWhenSet() {
        val single = VoiceTurnMetrics(
            route = VoiceTurnRoute.LOCAL_FAST_PATH,
            sttFinalizeMs = 800L,
            totalLatencyMs = 950L,
            segmentCount = 1,
            jsonRetryTriggered = false,
        ).toCompactBadge()
        assertEquals("Local · STT 800ms · Tot 950ms", single)

        val multi = VoiceTurnMetrics(
            route = VoiceTurnRoute.AI_STREAM,
            sttFinalizeMs = 1200L,
            aiFirstTokenMs = 450L,
            kokoroFirstAudioMs = 600L,
            totalLatencyMs = 2250L,
            segmentCount = 3,
            jsonRetryTriggered = true,
        ).toCompactBadge()
        assertEquals("IA · STT 1.2s · TTFT 450ms · TTS 600ms · Tot 2.3s · 3fr · R!", multi)
    }

    @Test
    fun tutorReplyStreamExtractorStreamsTaggedSectionsAndSkipsMetadataAndNone() {
        var mood: String? = null
        var wrong = ""
        var suggested = ""
        val emitted = mutableListOf<Pair<TutorSpeechSection, String>>()

        val extractor = TutorReplyStreamExtractor(
            minFirstSentenceChars = 8,
            minSentenceChars = 12,
            onMetadata = { m, w, s ->
                mood = m
                wrong = w
                suggested = s
            },
            onSentence = { section, sentence ->
                emitted.add(section to sentence)
            },
        )

        extractor.feed("[HUMOR] angry\n[ERR")
        extractor.feed("ADO] \"I go yesterday\"\n[CERTO] \"I went yesterday\"\n[ROA")
        extractor.feed("ST] Porra! De novo esse erro? ")
        assertEquals("angry", mood)
        assertEquals("I go yesterday", wrong)
        assertEquals("I went yesterday", suggested)
        assertTrue(emitted.any { it.first == TutorSpeechSection.ROAST })

        extractor.feed("\n[CORREÇÃO] none\n[DESAFIO] Repete \"I went yesterday\" agora.")
        extractor.finish()

        assertTrue(extractor.hasEmittedSentence())
        assertEquals(
            listOf(
                TutorSpeechSection.ROAST to "Porra! De novo esse erro?",
                TutorSpeechSection.DESAFIO to "Repete \"I went yesterday\" agora.",
            ),
            emitted,
        )
    }

    @Test
    fun tutorReplyStreamExtractorHandlesPlainUntaggedText() {
        val emitted = mutableListOf<Pair<TutorSpeechSection, String>>()
        val extractor = TutorReplyStreamExtractor(
            minFirstSentenceChars = 8,
            minSentenceChars = 12,
            onSentence = { section, sentence -> emitted.add(section to sentence) },
        )

        extractor.feed("Bom ponto! ")
        extractor.feed("Agora tente dizer isso em inglês.")
        extractor.finish()

        assertEquals(
            listOf(
                TutorSpeechSection.CORRECAO to "Bom ponto!",
                TutorSpeechSection.CORRECAO to "Agora tente dizer isso em inglês.",
            ),
            emitted,
        )
    }

    @Test
    fun tutorReplyStreamExtractorSupportsRoastFirstAndDeliversSubsequentMetadata() {
        var latestMood: String? = null
        var latestWrong = ""
        var latestSuggested = ""
        val emitted = mutableListOf<Pair<TutorSpeechSection, String>>()

        val extractor = TutorReplyStreamExtractor(
            minFirstSentenceChars = 7,
            minSentenceChars = 16,
            onMetadata = { m, w, s ->
                latestMood = m
                latestWrong = w
                latestSuggested = s
            },
            onSentence = { section, sentence ->
                emitted.add(section to sentence)
            },
        )

        extractor.feed("[ROAST] De novo? Esse erro tá virando rotina! ")
        assertEquals(
            listOf(
                TutorSpeechSection.ROAST to "De novo?",
                TutorSpeechSection.ROAST to "Esse erro tá virando rotina!",
            ),
            emitted,
        )
        assertEquals(null, latestMood)

        extractor.feed("\n[HUMOR] disgust\n[ERRADO] \"He go home\"\n[CERTO] \"He went home\"\n")
        assertEquals("disgust", latestMood)
        assertEquals("He go home", latestWrong)
        assertEquals("He went home", latestSuggested)

        extractor.feed("[CORREÇÃO] Usa o passado \"He went home\".\n[DESAFIO] Repete \"He went home\" agora.")
        extractor.finish()

        assertEquals(4, emitted.size)
        assertEquals(TutorSpeechSection.CORRECAO, emitted[2].first)
        assertEquals(TutorSpeechSection.DESAFIO, emitted[3].first)
    }

    @Test
    fun sentenceSplitterUsesLowerFirstThresholdAndSoftBreaksLongClausesSafely() {
        val shortFirst = mutableListOf<String>()
        val shortSplitter = SentenceStreamSplitter { shortFirst.add(it) }
        shortSplitter.append("De novo! Agora vai.")
        assertEquals(listOf("De novo!"), shortFirst)

        val softEmitted = mutableListOf<String>()
        val softSplitter = SentenceStreamSplitter { softEmitted.add(it) }
        softSplitter.append("Você errou feio de novo nessa frase, e agora precisa ")
        assertEquals(listOf("Você errou feio de novo nessa frase,"), softEmitted)

        val dashEmitted = mutableListOf<String>()
        val dashSplitter = SentenceStreamSplitter { dashEmitted.add(it) }
        dashSplitter.append("Escuta bem o que eu falei — e não enrola mais agora")
        assertEquals(listOf("Escuta bem o que eu falei —"), dashEmitted)

        val quoteEmitted = mutableListOf<String>()
        val quoteSplitter = SentenceStreamSplitter { quoteEmitted.add(it) }
        quoteSplitter.append("Repita exatamente \"one, two, three, four\" sem ")
        assertTrue(quoteEmitted.isEmpty())
        quoteSplitter.finish()
        assertEquals(1, quoteEmitted.size)
    }

    @Test
    fun duoVoiceStreamExtractorSwitchesRapidlyAndPreservesMetadata() {
        val emitted = mutableListOf<Pair<TutorSpeechSection, String>>()
        var latestMood: String? = null
        var latestWrong = ""
        var latestSuggested = ""
        val extractor = TutorReplyStreamExtractor(
            minFirstSentenceChars = 7,
            minSentenceChars = 16,
            onMetadata = { m, w, s ->
                latestMood = m
                latestWrong = w
                latestSuggested = s
            },
            onSentence = { section, sentence ->
                emitted.add(section to sentence)
            },
        )

        extractor.feed("[VOZ_A] Não aguento mais. ")
        extractor.feed("Vem cá.\n[VOZ_B] O que foi, sua chata?\n")
        extractor.feed("[VOZ_A] Esse idiota não acerta nada.\n")
        extractor.feed("[VOZ_B] Fala \"how are you\", seu burro.\n")
        extractor.feed("[VOZ_A] Direito.\n")
        extractor.feed("[HUMOR] angry\n[ERRADO] \"how you\"\n[CERTO] \"how are you\"\n")
        extractor.finish()

        assertEquals(
            listOf(
                TutorSpeechSection.VOICE_A to "Não aguento mais.",
                TutorSpeechSection.VOICE_A to "Vem cá.",
                TutorSpeechSection.VOICE_B to "O que foi, sua chata?",
                TutorSpeechSection.VOICE_A to "Esse idiota não acerta nada.",
                TutorSpeechSection.VOICE_B to "Fala \"how are you\", seu burro.",
                TutorSpeechSection.VOICE_A to "Direito.",
            ),
            emitted,
        )
        assertTrue(emitted.none { it.second.contains("VOZ_A") || it.second.contains("VOZ_B") })
        assertEquals("angry", latestMood)
        assertEquals("how you", latestWrong)
        assertEquals("how are you", latestSuggested)
    }

    @Test
    fun resolveDefaultDuoPartnerVoicePicksDistinctVoice() {
        val catalog = listOf(
            KokoroVoice(id = "pm_santa", name = "pm_santa"),
            KokoroVoice(id = "pf_dora", name = "pf_dora"),
            KokoroVoice(id = "pm_alex", name = "pm_alex"),
        )
        assertEquals(
            "pf_dora",
            KokoroHelpers.resolveDefaultDuoPartnerVoice(
                availableVoices = catalog,
                explanationLanguageCode = "pt-BR",
                primaryTutorVoiceId = "pm_santa",
                savedPartnerVoiceId = "",
            ),
        )
        assertEquals(
            "pm_santa",
            KokoroHelpers.resolveDefaultDuoPartnerVoice(
                availableVoices = catalog,
                explanationLanguageCode = "pt-BR",
                primaryTutorVoiceId = "pf_dora",
                savedPartnerVoiceId = "",
            ),
        )
        assertEquals(
            "pm_alex",
            KokoroHelpers.resolveDefaultDuoPartnerVoice(
                availableVoices = catalog,
                explanationLanguageCode = "pt-BR",
                primaryTutorVoiceId = "pm_santa",
                savedPartnerVoiceId = "pm_alex",
            ),
        )
    }
}

