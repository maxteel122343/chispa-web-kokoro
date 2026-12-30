package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterRosterModelsTest {

    @Test
    fun roster_hasEightDistinctCharactersAndStarters() {
        val all = CharacterRoster.ALL
        assertEquals(8, all.size)
        assertEquals(8, all.map { it.id }.toSet().size)
        assertEquals(8, all.map { it.name }.toSet().size)
        assertEquals(8, all.map { it.eyeStyle }.toSet().size)
        assertEquals(setOf("chispa", "brasa"), CharacterRoster.STARTER_IDS)
        assertTrue(all.filter { !it.isStarter }.all { it.xpCost > 0 })
    }

    @Test
    fun trioBundles_offerDiscountOverIndividualPrices() {
        assertEquals(2, CharacterRoster.TRIO_BUNDLES.size)
        CharacterRoster.TRIO_BUNDLES.forEach { bundle ->
            assertEquals(3, bundle.characterIds.size)
            assertTrue("Bundle ${bundle.id} should save XP", bundle.savingsXp > 0)
            assertEquals(bundle.regularXpCost - bundle.bundleXpCost, bundle.savingsXp)
            assertTrue(bundle.characterIds.all { CharacterRoster.byId(it) != null })
        }
    }

    @Test
    fun updateActiveCharacterSquad_respectsMinMaxUnlockAndSwap() {
        val starters = CharacterRoster.STARTER_IDS
        val unlocked = starters + setOf("luna", "kai")

        // Locked character cannot enter
        assertEquals(
            listOf("chispa"),
            updateActiveCharacterSquad(listOf("chispa"), starters, targetId = "luna"),
        )

        // Cannot remove last active character
        assertEquals(
            listOf("chispa"),
            updateActiveCharacterSquad(listOf("chispa"), unlocked, targetId = "chispa"),
        )

        // Add up to MAX_ACTIVE_CHARACTERS (3)
        val two = updateActiveCharacterSquad(listOf("chispa"), unlocked, targetId = "brasa")
        assertEquals(listOf("chispa", "brasa"), two)
        val three = updateActiveCharacterSquad(two, unlocked, targetId = "luna")
        assertEquals(listOf("chispa", "brasa", "luna"), three)

        // Swap specific character when already at 3
        val swapped = updateActiveCharacterSquad(three, unlocked, targetId = "kai", replaceId = "brasa")
        assertEquals(listOf("chispa", "kai", "luna"), swapped)

        // Remove when > 1 active
        val backToTwo = updateActiveCharacterSquad(swapped, unlocked, targetId = "chispa")
        assertEquals(listOf("kai", "luna"), backToTwo)
    }

    @Test
    fun parseNamedDialogueTurns_parsesCharacterNamesAndVoiceFallbacks() {
        val active = listOf(
            CharacterRoster.byId("chispa")!!,
            CharacterRoster.byId("luna")!!,
            CharacterRoster.byId("kai")!!,
        )
        val raw = """
            [Chispa] Esse lag tá impossível hoje.
            [luna] Você culpa o servidor toda partida.
            [KAI] Silêncio.
            [VOZ_B] Ah pronto, chegou o monge.
        """.trimIndent()

        val turns = parseNamedDialogueTurns(raw, active)
        assertEquals(4, turns.size)
        assertEquals("chispa", turns[0].characterId)
        assertEquals("luna", turns[1].characterId)
        assertEquals("kai", turns[2].characterId)
        assertEquals("luna", turns[3].characterId)
        assertEquals("Esse lag tá impossível hoje.", turns[0].text)
    }

    @Test
    fun resolveVoiceId_prefersExactAndAvoidsDuplicates() {
        val voices = listOf(
            KokoroVoice(id = "pf_dora", name = "Dora"),
            KokoroVoice(id = "pm_santa", name = "Santa"),
            KokoroVoice(id = "ef_dora", name = "Luna ES"),
            KokoroVoice(id = "em_alex", name = "Alex ES"),
        )
        val chispa = CharacterRoster.byId("chispa")!!
        val luna = CharacterRoster.byId("luna")!!

        val v1 = CharacterRoster.resolveVoiceId(chispa, voices, emptySet())
        assertEquals("pf_dora", v1)

        val v2 = CharacterRoster.resolveVoiceId(luna, voices, setOf(v1))
        assertEquals("ef_dora", v2)
        assertNotEquals(v1, v2)

        // If exact voice is already used, falls back to unused same-prefix voice
        val v3 = CharacterRoster.resolveVoiceId(luna, voices, setOf("pf_dora", "ef_dora"))
        assertEquals("em_alex", v3)
    }

    @Test
    fun silenceBanter_includesCastAbsentTutorsAndFallbackTurns() {
        val active = listOf(
            CharacterRoster.byId("chispa")!!,
            CharacterRoster.byId("brasa")!!,
            CharacterRoster.byId("luna")!!,
        )
        val prompt = SilenceBanterBank.buildSilenceBanterPrompt(
            activeCharacters = active,
            recentLines = listOf("piada anterior sobre café"),
            userName = "Ana",
            userGender = UserGender.FEMININO,
            rotationSeed = 2,
        )
        assertTrue(prompt.contains("[Chispa]"))
        assertTrue(prompt.contains("[Brasa]"))
        assertTrue(prompt.contains("[Luna]"))
        assertTrue(prompt.contains("TUTORES AUSENTES"))
        assertTrue(prompt.contains("Kai"))
        assertTrue(prompt.contains("piada anterior sobre café"))

        val fallback = SilenceBanterBank.pickFallbackScene(active, rotationSeed = 1)
        assertTrue(fallback.size >= 3)
        assertFalse(fallback.any { it.text.isBlank() })
        assertTrue(fallback.all { turn -> active.any { it.id == turn.characterId } })
    }
}
