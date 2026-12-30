package com.example.data.remote

import com.example.data.model.RoastIntensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatWordMatchingTest {

    @Test
    fun singleWordAttempt_matchesWordInsideTargetPhrase() {
        assertEquals("thank", ChispaApiClient.findMatchedTargetWord("thank", "thank you"))
        assertTrue(ChispaApiClient.isSingleWordPartOfTarget("thank", "thank you"))
        assertEquals("thank", ChispaApiClient.findMatchedTargetWord("thanks", "thank you"))
        assertEquals("water", ChispaApiClient.findMatchedTargetWord("Water.", "I need water now."))
        assertNull(ChispaApiClient.findMatchedTargetWord("hello", "thank you"))
        assertFalse(ChispaApiClient.isSingleWordPartOfTarget("hello", "thank you"))
    }

    @Test
    fun repeatAttemptMatched_handlesSingleWordAndFullPhrase() {
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("thank", "thank"))
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("thanks", "thank"))
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("thank you", "thank you"))
        assertFalse(ChispaApiClient.isRepeatAttemptMatched("thank", "thank you"))
        assertTrue(ChispaApiClient.isSingleWordPartOfTarget("thank", "thank you"))
    }

    @Test
    fun extractTargetTokensForStt_returnsNormalizedTokens() {
        val tokens = ChispaApiClient.extractTargetTokensForStt("Thank you, please!")
        assertTrue("thank" in tokens)
        assertTrue("you" in tokens)
        assertTrue("please" in tokens)
    }

    @Test
    fun repeatPrompts_areShortAndDirect() {
        val api = ChispaApiClient()
        val scaffoldPrompt = api.buildSystemPrompt(
            TutorRequestPayload(
                userText = "um",
                targetLanguageCode = "en-US",
                targetLanguageName = "English",
                nativeLanguageCode = "pt-BR",
                nativeLanguageName = "Portuguese",
                explanationLanguageCode = "pt-BR",
                explanationLanguageName = "Portuguese",
                cefrLevel = "A1",
                roastIntensity = RoastIntensity.SPICY,
                pendingRepeatPhrase = "thank you",
                repeatAttemptCount = 1,
            ),
        )
        assertTrue(scaffoldPrompt.contains("Fala thank."))
        assertTrue(scaffoldPrompt.contains("ULTRA-OBJECTIVE"))

        val wordConfirmedPrompt = api.buildSystemPrompt(
            TutorRequestPayload(
                userText = "thank",
                targetLanguageCode = "en-US",
                targetLanguageName = "English",
                nativeLanguageCode = "pt-BR",
                nativeLanguageName = "Portuguese",
                explanationLanguageCode = "pt-BR",
                explanationLanguageName = "Portuguese",
                cefrLevel = "A1",
                roastIntensity = RoastIntensity.SPICY,
                pendingRepeatPhrase = "thank you",
                repeatAttemptCount = 1,
                userMatchedTargetWord = true,
                matchedTargetWord = "thank",
            ),
        )
        assertTrue(wordConfirmedPrompt.contains("Do NOT treat this as silence"))
        assertTrue(wordConfirmedPrompt.contains("Repete: thank you."))
    }

    @Test
    fun repeatSuccessPrompt_advancesImmediatelyWithoutRepeatingMasteredPhrase() {
        val api = ChispaApiClient()
        val successPrompt = api.buildSystemPrompt(
            TutorRequestPayload(
                userText = "I need water now.",
                targetLanguageCode = "en-US",
                targetLanguageName = "English",
                nativeLanguageCode = "pt-BR",
                nativeLanguageName = "Portuguese",
                explanationLanguageCode = "pt-BR",
                explanationLanguageName = "Portuguese",
                cefrLevel = "A1",
                roastIntensity = RoastIntensity.SPICY,
                pendingRepeatPhrase = "",
                userMatchedRepeat = true,
                justCompletedRepeatPhrase = "I need water now.",
                nextPlannedPhrase = "I am ready today.",
            ),
        )
        assertTrue(successPrompt.contains("Do NOT ask them to repeat \"I need water now.\" again"))
        assertTrue(successPrompt.contains("Advance IMMEDIATELY"))
        assertTrue(successPrompt.contains("I am ready today."))
        assertTrue(successPrompt.contains("ALTERNATION RULE"))
    }

    @Test
    fun punctuationAccentsContractionsAndMinorTypos_countAsCorrect() {
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("im ready today", "I'm ready, today!"))
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("i am ready today", "I'm ready, today."))
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("cafe e bom", "Café é bom!"))
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("dont go now", "Don't go, now."))
        assertTrue(ChispaApiClient.isRepeatAttemptMatched("see you tomorow morning", "See you tomorrow morning."))
        assertFalse(ChispaApiClient.isRepeatAttemptMatched("I need wine now", "I need beer now"))
    }

    @Test
    fun spokenDiffAndMissingWords_pinpointExactMistake() {
        val diff = ChispaApiClient.computeSpokenDiffTokens("I need wine now", "I need water now")
        assertEquals(4, diff.size)
        assertFalse(diff[0].isWrong)
        assertFalse(diff[1].isWrong)
        assertTrue(diff[2].isWrong)
        assertEquals("wine", diff[2].text)
        assertFalse(diff[3].isWrong)

        val missing = ChispaApiClient.computeMissingWords("I need wine now", "I need water now.")
        assertEquals(listOf("water"), missing)
    }

    @Test
    fun systemPrompt_includesSttToleranceAndClearErrorPinpointRules() {
        val prompt = ChispaApiClient().buildSystemPrompt(
            TutorRequestPayload(
                userText = "i need water",
                targetLanguageCode = "en-US",
                targetLanguageName = "English",
                nativeLanguageCode = "pt-BR",
                nativeLanguageName = "Portuguese",
                explanationLanguageCode = "pt-BR",
                explanationLanguageName = "Portuguese",
                cefrLevel = "A1",
                roastIntensity = RoastIntensity.SPICY,
            ),
        )
        assertTrue(prompt.contains("STT TOLERANCE RULE"))
        assertTrue(prompt.contains("CLEAR ERROR PINPOINT RULE"))
    }
}
