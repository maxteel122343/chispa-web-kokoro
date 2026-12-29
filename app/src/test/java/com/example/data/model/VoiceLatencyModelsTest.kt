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
}

