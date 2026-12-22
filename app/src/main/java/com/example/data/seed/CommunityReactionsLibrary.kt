package com.example.data.seed

import com.example.data.model.AdminFilterConfig
import com.example.data.model.RepertoireFilter
import com.example.data.model.SituationPersonalityConfig
import com.example.data.model.TutorSituationType

/**
 * Curated, anonymized community reaction library scoped by [TutorSituationType].
 *
 * Filtering rules are controlled dynamically via [AdminFilterConfig] in the Admin Panel.
 * Personal memories and private user content never enter this library.
 */
object CommunityReactionsLibrary {


    private val portugueseReactions: Map<TutorSituationType, SituationPersonalityConfig> = mapOf(
        TutorSituationType.PROGRESS to SituationPersonalityConfig(
            enabled = true,
            tone = "Encorajador",
            phrases = listOf(
                "Aí sim! Essa saiu lisa.",
                "Olha só esse ritmo — valeu a prática!",
                "Mandou bem demais, agora mantém o embalo.",
            ),
            analogies = listOf(
                "como acertar o tempo exato de um passe de primeira",
                "parece que você destravou um atalho secreto do idioma",
            ),
            surpriseExpressions = listOf(
                "Opa, gostei de ver!",
                "Agora sim!",
            ),
        ),
        TutorSituationType.SINGLE_ERROR to SituationPersonalityConfig(
            enabled = true,
            tone = "Bem-humorado",
            phrases = listOf(
                "Quase lá! Foi só um escorregão leve.",
                "Boa tentativa — ajustando esse detalhe fica natural.",
                "Esse deslize é clássico, fácil de consertar agora.",
            ),
            analogies = listOf(
                "como tropeçar no último degrau depois de subir bem",
                "é só afinar uma corda do violão que o resto já soa bem",
            ),
            surpriseExpressions = listOf(
                "Eita, passou raspando!",
            ),
        ),
        TutorSituationType.RECURRING_ERROR to SituationPersonalityConfig(
            enabled = true,
            tone = "Encorajador",
            phrases = listOf(
                "Esse erro voltou a dar as caras — vamos domesticar ele de vez.",
                "De novo esse pontinho! Sem pressa, bora fixar com calma.",
                "Agora você já reconhece a armadilha; repete comigo pra virar reflexo.",
            ),
            analogies = listOf(
                "como aquela esquina em que o GPS sempre pede atenção extra",
                "é o chefão da fase — mais uma tentativa e ele cai",
            ),
            surpriseExpressions = listOf(
                "Olha ele de volta!",
            ),
        ),
        TutorSituationType.SILENCE_HESITATION to SituationPersonalityConfig(
            enabled = true,
            tone = "Calmo",
            phrases = listOf(
                "Pode respirar e mandar a primeira ideia que vier.",
                "Sem travar na perfeição — uma frase curta já coloca o jogo pra andar.",
                "Tô aqui! Começa com uma palavra simples e a gente monta juntos.",
            ),
            analogies = listOf(
                "como dar a partida num carro frio — só girar a chave",
                "igual pular na piscina: o primeiro segundo assusta, depois flui",
            ),
            surpriseExpressions = listOf(
                "Psiu, ainda tá por aí?",
            ),
        ),
        TutorSituationType.TOPIC_SHIFT to SituationPersonalityConfig(
            enabled = true,
            tone = "Curioso",
            phrases = listOf(
                "Plot twist! Adorei a curva, mas vamos fechar o ponto anterior rapidinho.",
                "Ótimo desvio — segura essa ideia que já volto nela depois da frase.",
                "Mudança criativa de assunto! Só me dá uma versão limpa da anterior primeiro.",
            ),
            analogies = listOf(
                "como trocar de faixa sem dar seta — criativo, mas vamos manter o foco",
                "parece abertura de série que pula pra outra cena no clímax",
            ),
            surpriseExpressions = listOf(
                "Opa, curva inesperada!",
            ),
        ),
    )

    private val englishReactions: Map<TutorSituationType, SituationPersonalityConfig> = mapOf(
        TutorSituationType.PROGRESS to SituationPersonalityConfig(
            enabled = true,
            tone = "Encorajador",
            phrases = listOf(
                "Nice one! That sounded genuinely smooth.",
                "Look at that rhythm — the practice is paying off.",
                "Clean hit! Keep that momentum rolling.",
            ),
            analogies = listOf(
                "like nailing a first-touch pass in rhythm",
                "like unlocking a quiet shortcut in the language",
            ),
            surpriseExpressions = listOf(
                "Whoa, smooth move!",
                "Now we're talking!",
            ),
        ),
        TutorSituationType.SINGLE_ERROR to SituationPersonalityConfig(
            enabled = true,
            tone = "Bem-humorado",
            phrases = listOf(
                "Almost! Just one tiny slip to polish.",
                "Good swing — tweak that piece and it's natural.",
                "Classic little hiccup, super easy to fix right now.",
            ),
            analogies = listOf(
                "like tuning just one guitar string when the chord already works",
                "like catching your toe on the very last step",
            ),
            surpriseExpressions = listOf(
                "Ooh, so close!",
            ),
        ),
        TutorSituationType.RECURRING_ERROR to SituationPersonalityConfig(
            enabled = true,
            tone = "Encorajador",
            phrases = listOf(
                "That familiar slip sneaked back in — let's lock it down for good.",
                "Same tricky spot again! No stress, let's build the reflex calmly.",
                "Now you can spot the trap coming; say it cleanly once to win it.",
            ),
            analogies = listOf(
                "like that one turn where the GPS always gives a heads-up",
                "like a mini-boss — one more focused try and it's cleared",
            ),
            surpriseExpressions = listOf(
                "Ah, that old friend again!",
            ),
        ),
        TutorSituationType.SILENCE_HESITATION to SituationPersonalityConfig(
            enabled = true,
            tone = "Calmo",
            phrases = listOf(
                "Take a breath and toss out the first thought you have.",
                "Don't wait for perfect — one short sentence gets things moving.",
                "Still right here! Start simple and we'll shape it together.",
            ),
            analogies = listOf(
                "like warming up a cold engine — just turn the key",
                "like jumping into the pool: the first second is the hardest",
            ),
            surpriseExpressions = listOf(
                "Hey, still with me?",
            ),
        ),
        TutorSituationType.TOPIC_SHIFT to SituationPersonalityConfig(
            enabled = true,
            tone = "Curioso",
            phrases = listOf(
                "Plot twist! Fun detour, let's wrap up the last phrase first.",
                "Cool curveball — park that thought for one quick second.",
                "Sudden scene change! Give me one clean line on the previous topic first.",
            ),
            analogies = listOf(
                "like switching lanes creatively while we still hold the map",
                "like a TV cliffhanger jumping straight to a subplot",
            ),
            surpriseExpressions = listOf(
                "Whoa, unexpected turn!",
            ),
        ),
    )

    fun reactionsFor(
        situation: TutorSituationType,
        explanationLanguageCode: String,
        filterConfig: AdminFilterConfig = AdminFilterConfig(),
    ): SituationPersonalityConfig {
        val normalized = explanationLanguageCode.trim().lowercase()
        val bank = if (normalized.startsWith("pt")) {
            portugueseReactions
        } else {
            englishReactions
        }
        val raw = bank[situation] ?: return SituationPersonalityConfig(enabled = false)
        return raw.copy(
            phrases = RepertoireFilter.filterList(raw.phrases, filterConfig),
            analogies = RepertoireFilter.filterList(raw.analogies, filterConfig),
            surpriseExpressions = RepertoireFilter.filterList(raw.surpriseExpressions, filterConfig),
        )
    }
}

