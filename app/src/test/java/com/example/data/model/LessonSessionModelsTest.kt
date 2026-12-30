package com.example.data.model

import com.example.data.remote.ChispaApiClient
import com.example.data.remote.TutorRequestPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonSessionModelsTest {

    @Test
    fun lessonDurationScalesWithCefrLevelAndComplexity() {
        val a1 = computeLessonDurationSec(CefrLevel.A1, 12)
        val a2 = computeLessonDurationSec(CefrLevel.A2, 12)
        val b1 = computeLessonDurationSec(CefrLevel.B1, 12)
        val b2 = computeLessonDurationSec(CefrLevel.B2, 12)
        val c1 = computeLessonDurationSec(CefrLevel.C1, 12)
        val c2 = computeLessonDurationSec(CefrLevel.C2, 12)

        assertTrue(a1 < a2)
        assertTrue(a2 < b1)
        assertTrue(b1 < b2)
        assertTrue(b2 < c1)
        assertTrue(c1 < c2)
    }

    @Test
    fun countdownFormatsMinutesAndSecondsProperly() {
        assertEquals("08:00", formatLessonCountdown(480))
        assertEquals("01:05", formatLessonCountdown(65))
        assertEquals("00:00", formatLessonCountdown(0))
        assertEquals("00:00", formatLessonCountdown(-10))
    }

    @Test
    fun createLessonSessionKeepsUnmasteredPhrasesAndReservesAiBuffer() {
        val allA1 = CefrPhrasePlan.phrasesFor(CefrLevel.A1)
        val mastered = setOf(
            CefrPhrasePlan.normalizePhraseKey(allA1[0].english),
            CefrPhrasePlan.normalizePhraseKey(allA1[1].english),
        )
        val session = createLessonSession(CefrLevel.A1, mastered, lessonNumber = 2)
        assertEquals(2, session.lessonNumber)
        assertEquals(allA1.size - 2, session.remainingLevelPhrases.size)
        assertFalse(session.remainingLevelPhrases.contains(allA1[0].english))
        assertTrue(session.targetPhraseCount > session.remainingLevelPhrases.size)

        // Effective denominator grows if user finishes more AI-created phrases than initial target
        val overflowed = session.copy(completedPhrases = session.targetPhraseCount + 2)
        assertEquals(overflowed.completedPhrases, overflowed.effectiveTotalPhrases)
    }

    @Test
    fun directPraiseHeadlineIncludesNameAndGenderAgreement() {
        assertEquals("Parabéns, Ana!", buildDirectPraiseHeadline("Ana", UserGender.FEMININO, 0))
        assertEquals("Você está se saindo bem, Ana!", buildDirectPraiseHeadline("Ana", UserGender.FEMININO, 1))
        assertEquals("Parabéns, Ana — afiada!", buildDirectPraiseHeadline("Ana", UserGender.FEMININO, 2))
        assertEquals("Parabéns, Lucas — afiado!", buildDirectPraiseHeadline("Lucas", UserGender.MASCULINO, 2))
        assertEquals("Parabéns!", buildDirectPraiseHeadline("", UserGender.AUTO, 0))
    }

    @Test
    fun wrapUpScriptIncludesScoreTipsDoubtQuestionCasualDuoAndExactClosing() {
        val session = LessonSessionState(
            lessonNumber = 1,
            cefrLevel = CefrLevel.A1,
            correctCount = 5,
            errorCount = 2,
            missedWords = listOf("bathroom", "slowly"),
            remainingLevelPhrases = listOf("I work from home.", "See you tomorrow morning."),
        )

        val duoLines = buildLessonWrapUpScript(
            session = session,
            userName = "Mariana",
            userGender = UserGender.FEMININO,
            duoEnabled = true,
            primaryName = "Chispa",
            partnerName = "Brasa",
        )
        val joined = duoLines.joinToString("\n") { it.text }
        assertTrue(joined.contains("Mariana"))
        assertTrue(joined.contains("5 frases"))
        assertTrue(joined.contains("2 erros"))
        assertTrue(joined.contains("bathroom"))
        assertTrue(joined.contains("dúvida"))
        assertTrue(duoLines.any { it.isPartner && it.speakerName == "Brasa" })
        assertEquals(
            "E aí, vamos pra próxima aula? Aproveita e pega uma água ou vai no banheiro.",
            duoLines.last().text,
        )
    }

    @Test
    fun systemPromptIncludesDirectNamePraiseAndDuoNameRules() {
        val client = ChispaApiClient()
        val payload = TutorRequestPayload(
            userText = "I need water now",
            targetLanguageCode = "en-US",
            targetLanguageName = "English",
            nativeLanguageCode = "pt-BR",
            nativeLanguageName = "Portuguese",
            explanationLanguageCode = "pt-BR",
            explanationLanguageName = "Portuguese",
            cefrLevel = "A1",
            roastIntensity = RoastIntensity.SPICY,
            conversationMode = true,
            isNudge = false,
            recentHistory = emptyList(),
            activeSituation = null,
            grammarContext = null,
            memories = emptyList(),
            userName = "Carla",
            userGender = UserGender.FEMININO,
            userMatchedRepeat = true,
            justCompletedRepeatPhrase = "I need water now",
            nextPlannedPhrase = "I am ready today.",
            duoModeEnabled = true,
        )
        val prompt = client.buildSystemPrompt(payload)
        assertTrue(prompt.contains("Parabéns, Carla."))
        assertTrue(prompt.contains("Você está se saindo bem, Carla."))
        assertTrue(prompt.contains("DIRECT NAME RULE IN MODO DUO"))
    }
}
