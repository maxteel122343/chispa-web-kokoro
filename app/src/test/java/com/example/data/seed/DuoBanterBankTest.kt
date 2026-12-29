package com.example.data.seed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuoBanterBankTest {

    @Test
    fun allCategoriesHaveExpressionsAndCleanCounterparts() {
        assertEquals(DuoBanterBank.SILENCIO.size, DuoBanterBank.SILENCIO_CLEAN.size)
        assertEquals(DuoBanterBank.DESCULPA_RECUSA.size, DuoBanterBank.DESCULPA_RECUSA_CLEAN.size)
        assertEquals(DuoBanterBank.ERRO_REPETIDO.size, DuoBanterBank.ERRO_REPETIDO_CLEAN.size)
        assertEquals(DuoBanterBank.ENROLACAO.size, DuoBanterBank.ENROLACAO_CLEAN.size)
        assertEquals(DuoBanterBank.CONVERSA_ENTRE_ELES.size, DuoBanterBank.CONVERSA_ENTRE_ELES_CLEAN.size)

        assertTrue(DuoBanterBank.SILENCIO.isNotEmpty())
        assertTrue(DuoBanterBank.DESCULPA_RECUSA.isNotEmpty())
        assertTrue(DuoBanterBank.ERRO_REPETIDO.isNotEmpty())
        assertTrue(DuoBanterBank.ENROLACAO.isNotEmpty())
        assertTrue(DuoBanterBank.CONVERSA_ENTRE_ELES.isNotEmpty())
    }

    @Test
    fun detectCategoriesIdentifiesSilenceExcuseErrorAndStalling() {
        val silence = DuoBanterBank.detectCategories(
            userText = "",
            isNudge = true,
            consecutiveMistakes = 0,
            repeatAttemptCount = 0,
        )
        assertTrue(DuoBanterBank.Category.SILENCIO in silence)
        assertTrue(DuoBanterBank.Category.CONVERSA_ENTRE_ELES in silence)

        val excuse = DuoBanterBank.detectCategories(
            userText = "Não quero, tô cansado, faço depois",
            isNudge = false,
            consecutiveMistakes = 0,
            repeatAttemptCount = 0,
        )
        assertTrue(DuoBanterBank.Category.DESCULPA_RECUSA in excuse)
        assertTrue(DuoBanterBank.Category.CONVERSA_ENTRE_ELES in excuse)

        val repeatedError = DuoBanterBank.detectCategories(
            userText = "I goes to the store yesterday",
            isNudge = false,
            consecutiveMistakes = 2,
            repeatAttemptCount = 1,
        )
        assertTrue(DuoBanterBank.Category.ERRO_REPETIDO in repeatedError)
        assertTrue(DuoBanterBank.Category.CONVERSA_ENTRE_ELES in repeatedError)

        val stalling = DuoBanterBank.detectCategories(
            userText = "hmm não sei",
            isNudge = false,
            consecutiveMistakes = 0,
            repeatAttemptCount = 0,
        )
        assertTrue(DuoBanterBank.Category.ENROLACAO in stalling)
    }

    @Test
    fun buildPromptReferenceRespectsProfanityFilter() {
        val raw = DuoBanterBank.buildPromptReference(
            userText = "não quero falar, to cansado",
            consecutiveMistakes = 2,
            blockProfanity = false,
            rotationSeed = 0,
        )
        assertTrue(raw.contains("BANCO DUO"))
        assertTrue(raw.contains("Desculpa / recusa"))
        assertTrue(raw.contains("Erro repetido"))
        assertTrue(raw.contains("Comentário entre os dois"))

        val clean = DuoBanterBank.buildPromptReference(
            userText = "não quero falar, to cansado",
            isNudge = true,
            consecutiveMistakes = 2,
            blockProfanity = true,
            rotationSeed = 0,
        )
        assertFalse(clean.lowercase().contains("caralho"))
        assertFalse(clean.lowercase().contains("porra"))
        assertFalse(clean.lowercase().contains("merda"))
    }

    @Test
    fun pickQuickBanterPairReturnsTwoDistinctLines() {
        val (a, b) = DuoBanterBank.pickQuickBanterPair(
            category = DuoBanterBank.Category.SILENCIO,
            blockProfanity = false,
            seed = 0,
        )
        assertTrue(a.isNotBlank())
        assertTrue(b.isNotBlank())
        assertNotEquals(a, b)

        val (cleanA, cleanB) = DuoBanterBank.pickQuickBanterPair(
            category = DuoBanterBank.Category.DESCULPA_RECUSA,
            blockProfanity = true,
            seed = 1,
        )
        assertFalse(cleanA.lowercase().contains("caralho"))
        assertFalse(cleanA.lowercase().contains("porra"))
        assertFalse(cleanB.lowercase().contains("merda"))
    }

    @Test
    fun pickSilenceBanterScriptReturnsFourAlternatingLines() {
        val raw = DuoBanterBank.pickSilenceBanterScript(blockProfanity = false, seed = 0)
        assertEquals(4, raw.size)
        assertEquals(false, raw[0].first)
        assertEquals(true, raw[1].first)
        assertEquals(false, raw[2].first)
        assertEquals(true, raw[3].first)
        assertTrue(raw.all { it.second.isNotBlank() })

        val clean = DuoBanterBank.pickSilenceBanterScript(blockProfanity = true, seed = 1)
        assertEquals(4, clean.size)
        assertTrue(clean.none { it.second.lowercase().contains("caralho") })
        assertTrue(clean.none { it.second.lowercase().contains("porra") })
        assertTrue(clean.none { it.second.lowercase().contains("merda") })
    }
}
