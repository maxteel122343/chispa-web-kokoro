package com.example.data.model

import com.example.data.remote.ChispaApiClient
import com.example.data.remote.TutorRequestPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAndXpModelsTest {

    @Test
    fun `resolveAdjectiveAgreement infers feminine for common female names and respects explicit choice`() {
        assertEquals(UserGender.FEMININO, resolveAdjectiveAgreement("Ana", UserGender.AUTO))
        assertEquals(UserGender.FEMININO, resolveAdjectiveAgreement("Beatriz Silva", UserGender.AUTO))
        assertEquals(UserGender.MASCULINO, resolveAdjectiveAgreement("Lucas", UserGender.AUTO))
        assertEquals(UserGender.MASCULINO, resolveAdjectiveAgreement("Pedro", UserGender.AUTO))
        assertEquals(UserGender.NEUTRO, resolveAdjectiveAgreement("", UserGender.AUTO))
        assertEquals(UserGender.FEMININO, resolveAdjectiveAgreement("Lucas", UserGender.FEMININO))
        assertEquals(UserGender.MASCULINO, resolveAdjectiveAgreement("Ana", UserGender.MASCULINO))
    }

    @Test
    fun `buildUserProfilePromptBlock uses user name and enforces feminine adjectives`() {
        val block = buildUserProfilePromptBlock("Camila", UserGender.AUTO)
        assertTrue(block.contains("Camila"))
        assertTrue(block.contains("FEMININO"))
        assertTrue(block.contains("NUNCA use adjetivos no masculino"))
    }

    @Test
    fun `burnDecayMultiplier decreases with better items and higher XP`() {
        val base = burnDecayMultiplier(xpBalance = 0, ownedItems = setOf("WOOD"), equippedItemId = "WOOD")
        val charcoal = burnDecayMultiplier(xpBalance = 0, ownedItems = setOf("WOOD", "CHARCOAL"), equippedItemId = "CHARCOAL")
        val superCoalRich = burnDecayMultiplier(
            xpBalance = 500,
            ownedItems = setOf("WOOD", "CHARCOAL", "RESIN_OIL", "SUPER_COAL"),
            equippedItemId = "SUPER_COAL",
        )
        assertEquals(1.0f, base, 0.001f)
        assertTrue(charcoal < base)
        assertTrue(superCoalRich < charcoal)
    }

    @Test
    fun `flameSizeBonusMultiplier increases with equipped shop item and XP`() {
        val base = flameSizeBonusMultiplier(xpBalance = 0, equippedItemId = "WOOD")
        val charcoal = flameSizeBonusMultiplier(xpBalance = 0, equippedItemId = "CHARCOAL")
        val volcanic = flameSizeBonusMultiplier(xpBalance = 400, equippedItemId = "SUPER_COAL")
        assertEquals(1.0f, base, 0.001f)
        assertTrue(charcoal > base)
        assertTrue(volcanic > charcoal)
    }

    @Test
    fun `unlockedSkyDrops returns only owned sky-drop fuels`() {
        assertTrue(FlameShopCatalog.unlockedSkyDrops(setOf("WOOD")).isEmpty())
        val drops = FlameShopCatalog.unlockedSkyDrops(setOf("WOOD", "CHARCOAL", "RESIN_OIL"))
        assertTrue(FuelDropKind.CHARCOAL in drops)
        assertTrue(FuelDropKind.RESIN_OIL in drops)
        assertFalse(FuelDropKind.SUPER_COAL in drops)
    }

    @Test
    fun `CefrPhrasePlan respects configured CEFR level and skips mastered phrases`() {
        val a1First = CefrPhrasePlan.nextPlannedPhrase(CefrLevel.A1, emptySet())
        assertEquals(CefrLevel.A1, a1First.level)
        val a1WordCount = a1First.english.split(Regex("\\s+")).size
        assertTrue("A1 phrase should stay short", a1WordCount <= CefrPhrasePlan.maxWordsForLevel(CefrLevel.A1))

        val afterMastered = CefrPhrasePlan.nextPlannedPhrase(CefrLevel.A1, setOf(a1First.english))
        assertEquals(CefrLevel.A1, afterMastered.level)
        assertTrue(afterMastered.english != a1First.english)
    }

    @Test
    fun `extractScaffoldingWord selects meaningful single word and rotates across attempts`() {
        val w0 = extractScaffoldingWord("I need water now.", attemptIndex = 0)
        val w1 = extractScaffoldingWord("I need water now.", attemptIndex = 1)
        assertTrue(w0.isNotBlank())
        assertTrue(w1.isNotBlank())
        assertFalse(w0.contains(" "))
        assertTrue(w0 != w1)
    }

    @Test
    fun `shouldAdvanceCefrLevel only advances after sustained win streak`() {
        assertNull(shouldAdvanceCefrLevel(consecutiveWins = 3, currentLevel = CefrLevel.A1))
        assertEquals(CefrLevel.A2, shouldAdvanceCefrLevel(consecutiveWins = CEFR_ADVANCE_STREAK_REQUIRED, currentLevel = CefrLevel.A1))
        assertNull(shouldAdvanceCefrLevel(consecutiveWins = 20, currentLevel = CefrLevel.C2))
    }

    @Test
    fun `buildSystemPrompt enforces strict CEFR lock, user profile, word scaffolding, and praise dynamic`() {
        val payload = TutorRequestPayload(
            userText = "i need wat...",
            targetLanguageCode = "en-US",
            targetLanguageName = "English",
            nativeLanguageCode = "pt-BR",
            nativeLanguageName = "Portuguese",
            cefrLevel = "A1",
            roastIntensity = RoastIntensity.SPICY,
            pendingRepeatPhrase = "I need water now.",
            repeatAttemptCount = 1,
            userName = "Mariana",
            userGender = UserGender.AUTO,
            consecutiveWins = 0,
        )
        val client = ChispaApiClient()
        val prompt = client.buildSystemPrompt(payload)
        assertNotNull(prompt)
        assertTrue(prompt.contains("Mariana"))
        assertTrue(prompt.contains("FEMININO"))
        assertTrue(prompt.contains("STRICT CEFR LOCK (A1)"))
        assertTrue(prompt.contains("Fala need."))

        val winPayload = payload.copy(
            pendingRepeatPhrase = "",
            repeatAttemptCount = 0,
            userMatchedRepeat = true,
            justCompletedRepeatPhrase = "I need water now.",
            consecutiveWins = 2,
        )
        val winPrompt = client.buildSystemPrompt(winPayload)
        assertTrue(winPrompt.contains("DINÂMICA DE ACERTO"))
    }
}
