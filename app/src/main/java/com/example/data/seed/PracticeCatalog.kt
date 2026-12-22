package com.example.data.seed

import com.example.data.model.CefrLevel
import com.example.data.model.DetectiveChallenge
import com.example.data.model.GrammarQuestion
import com.example.data.model.GrammarQuestionType
import com.example.data.model.GrammarTopicTemplate
import com.example.data.model.PhrasebookSeedItem
import com.example.data.model.SentenceOrderChallenge
import com.example.data.model.VocabularyPairItem
import kotlin.math.max
import kotlin.math.min

object PracticeCatalog {
    const val DAILY_GAME_XP_CAP = 45
    const val GAME_BASE_XP = 5
    const val GAME_PER_CHALLENGE_XP = 2

    fun calculateGameXp(correctCount: Int, dailyXpAlreadyEarned: Int): Int {
        val raw = GAME_BASE_XP + correctCount * GAME_PER_CHALLENGE_XP
        val remaining = max(0, DAILY_GAME_XP_CAP - dailyXpAlreadyEarned)
        return min(raw, remaining)
    }

    private val HIGH_LEVELS = setOf(CefrLevel.B2, CefrLevel.C1, CefrLevel.C2)

    fun detectiveChallenges(languageCode: String, level: CefrLevel): List<DetectiveChallenge> = when {
        languageCode.startsWith("es") -> listOf(
            DetectiveChallenge("es-d1", listOf("Ayer", "yo", "voy", "al", "mercado."), 2, listOf("fui", "voy", "iré"), 0, "Para acciones pasadas concluidas ('ayer'), use o pretérito indefinido 'fui'."),
            DetectiveChallenge("es-d2", listOf("Me", "gusta", "mucho", "las", "frutas."), 1, listOf("gustan", "gusta", "gustó"), 0, "Com sujeito plural ('las frutas'), o verbo 'gustar' vai para o plural 'gustan'."),
            DetectiveChallenge("es-d3", listOf("Tengo", "que", "ir", "en", "casa."), 3, listOf("a", "en", "por"), 0, "Com verbos de movimento ('ir'), usa-se a preposição 'a'."),
            DetectiveChallenge("es-d4", listOf("Ella", "es", "muy", "cansada", "hoy."), 1, listOf("está", "es", "tiene"), 0, "Estados temporários como cansaço usam o verbo 'estar'."),
            DetectiveChallenge("es-d5", listOf("Estudio", "español", "desde", "dos", "años."), 2, listOf("hace", "desde", "para"), 0, "Com duração ('dos años'), use 'desde hace' ou 'hace dos años que estudio'."),
        )
        languageCode.startsWith("pt") -> listOf(
            DetectiveChallenge("pt-d1", listOf("Eu", "fui", "no", "cinema", "ontem."), 2, listOf("ao", "no", "na"), 0, "Na norma culta, o verbo 'ir' pede 'a' ('ao cinema')."),
            DetectiveChallenge("pt-d2", listOf("Fazem", "dois", "anos", "que", "estudo."), 0, listOf("Faz", "Fazem", "Fizeram"), 0, "O verbo 'fazer' indicando tempo decorrido é impessoal: 'Faz dois anos'."),
            DetectiveChallenge("pt-d3", listOf("Me", "diz", "onde", "fica", "a estação."), 0, listOf("Diga-me", "Me diz", "Diz me"), 0, "Evite iniciar frases com pronome oblíquo; prefira 'Diga-me'."),
            DetectiveChallenge("pt-d4", listOf("Prefiro", "café", "do que", "chá."), 2, listOf("a", "do que", "que"), 0, "O verbo 'preferir' rege a preposição 'a': 'Prefiro café a chá'."),
            DetectiveChallenge("pt-d5", listOf("Houveram", "muitas", "dúvidas", "na", "aula."), 0, listOf("Houve", "Houveram", "Haviam"), 0, "'Haver' no sentido de existir é impessoal: 'Houve muitas dúvidas'."),
        )
        languageCode.startsWith("fr") -> listOf(
            DetectiveChallenge("fr-d1", listOf("Je", "suis", "allé", "à", "le parc."), 3, listOf("au", "à", "en"), 0, "Em francês, 'à + le' sempre se contrai para 'au'."),
            DetectiveChallenge("fr-d2", listOf("Elle", "a", "25", "ans", "est."), 4, listOf(".", "est", "a"), 0, "Idade usa apenas o verbo 'avoir': 'Elle a 25 ans.'"),
            DetectiveChallenge("fr-d3", listOf("J'ai", "besoin", "un", "café."), 2, listOf("d'un", "un", "le"), 0, "A expressão 'avoir besoin de' exige a preposição 'de' → 'd'un'."),
            DetectiveChallenge("fr-d4", listOf("Nous", "sommes", "très", "faim."), 1, listOf("avons", "sommes", "faisons"), 0, "Fome em francês se expressa com 'avoir': 'Nous avons très faim.'"),
            DetectiveChallenge("fr-d5", listOf("Il", "y", "a", "beaucoup", "des gens."), 4, listOf("de gens", "des gens", "du gens"), 0, "Após 'beaucoup', usa-se apenas 'de': 'beaucoup de gens'."),
        )
        level in HIGH_LEVELS -> listOf(
            DetectiveChallenge("en-d1b", listOf("Had", "I", "knew,", "I", "would have called."), 2, listOf("known", "knew", "know"), 0, "Inverted third conditional requires the past participle: 'Had I known'."),
            DetectiveChallenge("en-d2b", listOf("She", "insisted", "on", "to pay", "for dinner."), 3, listOf("paying", "to pay", "pay"), 0, "Prepositions like 'on' are always followed by a gerund (-ing)."),
            DetectiveChallenge("en-d3b", listOf("The", "news", "were", "surprisingly", "encouraging."), 2, listOf("was", "were", "are"), 0, "'News' is uncountable and takes a singular verb: 'was'."),
            DetectiveChallenge("en-d4b", listOf("Hardly", "we had", "arrived", "when", "it poured."), 1, listOf("had we", "we had", "did we"), 0, "After negative adverbs like 'Hardly', invert auxiliary and subject: 'had we'."),
            DetectiveChallenge("en-d5b", listOf("I", "look forward", "to", "meet", "you soon."), 3, listOf("meeting", "meet", "met"), 0, "Here 'to' is a preposition, so use the gerund: 'looking forward to meeting'."),
        )
        else -> listOf(
            DetectiveChallenge("en-d1", listOf("She", "don't", "like", "cold", "coffee."), 1, listOf("doesn't", "don't", "isn't"), 0, "Third person singular ('she') uses 'doesn't', not 'don't'."),
            DetectiveChallenge("en-d2", listOf("I", "am", "living", "here", "since two years."), 4, listOf("for two years.", "since two years.", "during two years."), 0, "Use 'for' with durations ('two years') and 'since' with starting points."),
            DetectiveChallenge("en-d3", listOf("We", "goed", "to", "the museum", "yesterday."), 1, listOf("went", "goed", "gone"), 0, "'Go' is irregular in the past simple: the form is 'went'."),
            DetectiveChallenge("en-d4", listOf("Can", "you", "give", "me", "an advice?"), 4, listOf("some advice?", "an advice?", "advices?"), 0, "'Advice' is uncountable in English — say 'some advice' or 'a piece of advice'."),
            DetectiveChallenge("en-d5", listOf("I", "would", "like", "order", "a tea."), 3, listOf("to order", "order", "ordering"), 0, "'Would like' is followed by 'to + infinitive': 'would like to order'."),
        )
    }

    fun sentenceOrderChallenges(languageCode: String): List<SentenceOrderChallenge> = when {
        languageCode.startsWith("es") -> listOf(
            SentenceOrderChallenge("es-o1", "Eu gostaria de um café, por favor.", listOf("por favor.", "un café,", "Me gustaría"), "Me gustaría un café, por favor.", listOf("Me gustaría un café, por favor."), "Estrutura educada padrão para pedir em cafeterias."),
            SentenceOrderChallenge("es-o2", "Ontem fui ao parque com amigos.", listOf("con amigos.", "al parque", "Ayer", "fui"), "Ayer fui al parque con amigos.", listOf("Ayer fui al parque con amigos.", "Fui al parque con amigos ayer."), "Marcador temporal pode ir no início ou no fim."),
            SentenceOrderChallenge("es-o3", "Você pode repetir mais devagar?", listOf("más despacio?", "repetir", "¿Puedes"), "¿Puedes repetir más despacio?", listOf("¿Puedes repetir más despacio?"), "Ordem direta de pergunta com verbo modal."),
            SentenceOrderChallenge("es-o4", "Estou aprendendo espanhol todos os dias.", listOf("todos los días.", "español", "Estoy aprendiendo"), "Estoy aprendiendo español todos los días.", listOf("Estoy aprendiendo español todos los días."), "Perífrase 'estar + gerúndio' seguida do objeto."),
            SentenceOrderChallenge("es-o5", "A que horas sai o próximo trem?", listOf("el próximo tren?", "sale", "¿A qué hora"), "¿A qué hora sale el próximo tren?", listOf("¿A qué hora sale el próximo tren?"), "Pergunta clássica de transporte em espanhol."),
        )
        languageCode.startsWith("fr") -> listOf(
            SentenceOrderChallenge("fr-o1", "Eu gostaria de um café, por favor.", listOf("s'il vous plaît.", "un café,", "Je voudrais"), "Je voudrais un café, s'il vous plaît.", listOf("Je voudrais un café, s'il vous plaît."), "'Je voudrais' é a forma polida ideal."),
            SentenceOrderChallenge("fr-o2", "Onde fica a estação de trem?", listOf("la gare ?", "se trouve", "Où"), "Où se trouve la gare ?", listOf("Où se trouve la gare ?"), "Estrutura formal e muito útil em viagens."),
            SentenceOrderChallenge("fr-o3", "Você pode falar mais devagar?", listOf("plus lentement ?", "parler", "Pouvez-vous"), "Pouvez-vous parler plus lentement ?", listOf("Pouvez-vous parler plus lentement ?"), "Inversão sujeito-verbo na forma educada."),
            SentenceOrderChallenge("fr-o4", "Eu trabalho de casa às segundas.", listOf("le lundi.", "de la maison", "Je travaille"), "Je travaille de la maison le lundi.", listOf("Je travaille de la maison le lundi."), "'Le lundi' indica hábito semanal."),
            SentenceOrderChallenge("fr-o5", "Quanto custa este casaco?", listOf("ce manteau ?", "coûte", "Combien"), "Combien coûte ce manteau ?", listOf("Combien coûte ce manteau ?"), "Use 'combien coûte' antes do substantivo."),
        )
        else -> listOf(
            SentenceOrderChallenge("en-o1", "Eu gostaria de um café com leite, por favor.", listOf("please.", "with milk,", "I would like", "a coffee"), "I would like a coffee with milk, please.", listOf("I would like a coffee with milk, please."), "Polite café request pattern."),
            SentenceOrderChallenge("en-o2", "Você poderia falar um pouco mais devagar?", listOf("more slowly?", "a little", "speak", "Could you"), "Could you speak a little more slowly?", listOf("Could you speak a little more slowly?"), "Natural polite request using 'Could you + base verb'."),
            SentenceOrderChallenge("en-o3", "Ontem perdemos o último trem.", listOf("last train.", "the", "missed", "we", "Yesterday"), "Yesterday we missed the last train.", listOf("Yesterday we missed the last train.", "We missed the last train yesterday."), "Time adverbs can open or close the clause."),
            SentenceOrderChallenge("en-o4", "Estou ansioso para conhecer sua equipe.", listOf("your team.", "meeting", "to", "I am looking forward"), "I am looking forward to meeting your team.", listOf("I am looking forward to meeting your team."), "'Look forward to' always takes a gerund (-ing)."),
            SentenceOrderChallenge("en-o5", "Precisamos confirmar o horário até sexta.", listOf("by Friday.", "the time", "to confirm", "We need"), "We need to confirm the time by Friday.", listOf("We need to confirm the time by Friday."), "Clear workplace scheduling phrasing."),
        )
    }

    fun vocabularyPairs(languageCode: String): List<VocabularyPairItem> = when {
        languageCode.startsWith("es") -> listOf(
            VocabularyPairItem("es-p1", "Dar la vuelta", "Dar uma volta", "Vamos a dar la vuelta por el barrio.", "Vamos dar uma volta pelo bairro."),
            VocabularyPairItem("es-p2", "Por si acaso", "Por precaução / vai que", "Lleva una chaqueta por si acaso.", "Leve uma jaqueta por precaução."),
            VocabularyPairItem("es-p3", "Aprovechar", "Aproveitar", "Quiero aprovechar el fin de semana.", "Quero aproveitar o fim de semana."),
            VocabularyPairItem("es-p4", "Sin embargo", "No entanto", "Estaba cansado; sin embargo, estudié.", "Eu estava cansado; no entanto, estudei."),
            VocabularyPairItem("es-p5", "Quedarse en blanco", "Dar um branco", "Durante la entrevista me quedé en blanco.", "Durante a entrevista me deu um branco."),
        )
        languageCode.startsWith("fr") -> listOf(
            VocabularyPairItem("fr-p1", "Au fait", "A propósito", "Au fait, tu viens demain ?", "A propósito, você vem amanhã?"),
            VocabularyPairItem("fr-p2", "Se débrouiller", "Se virar / dar conta", "Je me débrouille bien en français.", "Eu me viro bem em francês."),
            VocabularyPairItem("fr-p3", "En fait", "Na verdade", "En fait, j'adore le thé.", "Na verdade, eu adoro chá."),
            VocabularyPairItem("fr-p4", "À l'heure", "No horário", "Le train est arrivé à l'heure.", "O trem chegou no horário."),
            VocabularyPairItem("fr-p5", "Boulangerie", "Padaria", "Je vais à la boulangerie ce matin.", "Vou à padaria hoje de manhã."),
        )
        else -> listOf(
            VocabularyPairItem("en-p1", "Spot on", "Na mosca / exato", "Your pronunciation was spot on!", "Sua pronúncia foi na mosca!"),
            VocabularyPairItem("en-p2", "Long story short", "Resumindo", "Long story short, we got the job.", "Resumindo, conseguimos a vaga."),
            VocabularyPairItem("en-p3", "Have a go", "Tentar / arriscar", "Don't be shy — have a go!", "Não tenha vergonha — tente!"),
            VocabularyPairItem("en-p4", "Fair point", "Bom argumento", "Fair point, let's adjust the deadline.", "Bom argumento, vamos ajustar o prazo."),
            VocabularyPairItem("en-p5", "Straight away", "Imediatamente", "Let's fix that tense straight away.", "Vamos corrigir esse tempo verbal imediatamente."),
        )
    }

    fun grammarTopics(): List<GrammarTopicTemplate> = listOf(
        GrammarTopicTemplate(
            slug = "present-tense",
            title = "Present Tense",
            category = "Verbs",
            cefrLevel = CefrLevel.A1,
            summary = "Rotinas, fatos e concordância na terceira pessoa.",
            questions = listOf(
                GrammarQuestion("g-pt-1", GrammarQuestionType.MULTIPLE_CHOICE, "She ___ to work by train every day.", listOf("go", "goes", "going", "gone"), 1, explanation = "Terceira pessoa singular ('she') exige -es → 'goes'."),
                GrammarQuestion("g-pt-2", GrammarQuestionType.MULTIPLE_CHOICE, "Do they ___ near the park?", listOf("lives", "living", "live", "lived"), 2, explanation = "Após o auxiliar 'do', use sempre o verbo na forma base."),
                GrammarQuestion("g-pt-3", GrammarQuestionType.MULTIPLE_CHOICE, "Water ___ at 100 degrees Celsius.", listOf("boil", "boils", "is boiling", "boiled"), 1, explanation = "Fatos universais usam presente simples com -s."),
                GrammarQuestion("g-pt-4", GrammarQuestionType.FILL_BLANK, "He ___ (not/like) spicy food.", acceptedAnswers = listOf("doesn't like", "does not like"), explanation = "Negativa na terceira pessoa: doesn't + verbo base."),
                GrammarQuestion("g-pt-5", GrammarQuestionType.FILL_BLANK, "We usually ___ (start) at 9 a.m.", acceptedAnswers = listOf("start"), explanation = "Hábito com 'we' usa o verbo na forma base."),
            ),
        ),
        GrammarTopicTemplate(
            slug = "past-simple",
            title = "Past Simple",
            category = "Verbs",
            cefrLevel = CefrLevel.A2,
            summary = "Ações concluídas no passado, verbos regulares e irregulares.",
            questions = listOf(
                GrammarQuestion("g-ps-1", GrammarQuestionType.MULTIPLE_CHOICE, "Yesterday we ___ a great film.", listOf("see", "saw", "seen", "seeing"), 1, explanation = "'Saw' é o passado simples irregular de 'see'."),
                GrammarQuestion("g-ps-2", GrammarQuestionType.MULTIPLE_CHOICE, "___ you call the hotel last night?", listOf("Do", "Did", "Were", "Have"), 1, explanation = "Perguntas no passado simples usam 'Did'."),
                GrammarQuestion("g-ps-3", GrammarQuestionType.MULTIPLE_CHOICE, "She didn't ___ the message.", listOf("readed", "reading", "read", "reads"), 2, explanation = "Após 'didn't', o verbo sempre volta para a forma base."),
                GrammarQuestion("g-ps-4", GrammarQuestionType.FILL_BLANK, "I ___ (go) to Lisbon last summer.", acceptedAnswers = listOf("went"), explanation = "'Go' é irregular no passado: 'went'."),
                GrammarQuestion("g-ps-5", GrammarQuestionType.FILL_BLANK, "They ___ (finish) the project early.", acceptedAnswers = listOf("finished"), explanation = "Verbo regular: adicione -ed → 'finished'."),
            ),
        ),
        GrammarTopicTemplate(
            slug = "articles",
            title = "Articles (a, an, the)",
            category = "Foundations",
            cefrLevel = CefrLevel.A1,
            summary = "Quando usar artigo definido, indefinido ou nenhum artigo.",
            questions = listOf(
                GrammarQuestion("g-ar-1", GrammarQuestionType.MULTIPLE_CHOICE, "It takes ___ hour to get there.", listOf("a", "an", "the", "no article"), 1, explanation = "'Hour' começa com som de vogal (h mudo), então use 'an'."),
                GrammarQuestion("g-ar-2", GrammarQuestionType.MULTIPLE_CHOICE, "Could you close ___ window, please?", listOf("a", "an", "the", "some"), 2, explanation = "Ambos sabem qual janela está em questão → use 'the'."),
                GrammarQuestion("g-ar-3", GrammarQuestionType.MULTIPLE_CHOICE, "I need ___ advice about my resume.", listOf("a", "an", "the", "some"), 3, explanation = "'Advice' é incontável; não use 'a/an'."),
                GrammarQuestion("g-ar-4", GrammarQuestionType.FILL_BLANK, "She bought ___ umbrella before the storm.", acceptedAnswers = listOf("an"), explanation = "'Umbrella' começa com som de vogal → 'an'."),
                GrammarQuestion("g-ar-5", GrammarQuestionType.FILL_BLANK, "___ sun rises in the east.", acceptedAnswers = listOf("The", "the"), explanation = "Elementos únicos usam artigo definido 'the'."),
            ),
        ),
        GrammarTopicTemplate(
            slug = "prepositions-time",
            title = "Prepositions (for / since / in / on)",
            category = "Precision",
            cefrLevel = CefrLevel.B1,
            summary = "Durações, pontos no tempo e expressões naturais.",
            questions = listOf(
                GrammarQuestion("g-pr-1", GrammarQuestionType.MULTIPLE_CHOICE, "I've lived here ___ three years.", listOf("since", "for", "during", "from"), 1, explanation = "'For' acompanha duração (three years)."),
                GrammarQuestion("g-pr-2", GrammarQuestionType.MULTIPLE_CHOICE, "The meeting is ___ Monday morning.", listOf("in", "at", "on", "by"), 2, explanation = "Dias específicos da semana usam 'on'."),
                GrammarQuestion("g-pr-3", GrammarQuestionType.MULTIPLE_CHOICE, "Let's meet ___ 6:30 p.m.", listOf("on", "in", "at", "for"), 2, explanation = "Horários exatos usam 'at'."),
                GrammarQuestion("g-pr-4", GrammarQuestionType.FILL_BLANK, "We haven't met ___ January.", acceptedAnswers = listOf("since"), explanation = "Ponto inicial no tempo → 'since'."),
                GrammarQuestion("g-pr-5", GrammarQuestionType.FILL_BLANK, "My birthday is ___ April.", acceptedAnswers = listOf("in"), explanation = "Meses isolados usam 'in'."),
            ),
        ),
        GrammarTopicTemplate(
            slug = "conditionals",
            title = "Conditionals",
            category = "Fluency",
            cefrLevel = CefrLevel.B2,
            summary = "Situações reais, hipotéticas e arrependimentos.",
            questions = listOf(
                GrammarQuestion("g-co-1", GrammarQuestionType.MULTIPLE_CHOICE, "If I ___ more time, I would learn Japanese.", listOf("have", "had", "will have", "am having"), 1, explanation = "Second conditional: If + past simple, would + infinitivo."),
                GrammarQuestion("g-co-2", GrammarQuestionType.MULTIPLE_CHOICE, "If it rains tomorrow, we ___ inside.", listOf("stay", "will stay", "would stay", "stayed"), 1, explanation = "First conditional: possibilidade futura real."),
                GrammarQuestion("g-co-3", GrammarQuestionType.MULTIPLE_CHOICE, "She would have joined if she ___ invited.", listOf("was", "were", "had been", "would be"), 2, explanation = "Third conditional: past perfect na oração condicional."),
                GrammarQuestion("g-co-4", GrammarQuestionType.FILL_BLANK, "If you heat ice, it ___ (melt).", acceptedAnswers = listOf("melts"), explanation = "Zero conditional: fato científico usa presente simples."),
                GrammarQuestion("g-co-5", GrammarQuestionType.FILL_BLANK, "I'll call you when I ___ (arrive).", acceptedAnswers = listOf("arrive"), explanation = "Em cláusulas temporais de futuro, use presente simples."),
            ),
        ),
    )

    fun starterPhrasebook(languageCode: String): List<PhrasebookSeedItem> = when {
        languageCode.startsWith("es") -> listOf(
            PhrasebookSeedItem("¿Me podrías echar una mano?", "Você poderia me dar uma mão?", "Everyday", "Educado e muito natural", "A2"),
            PhrasebookSeedItem("A ver cómo sale.", "Vamos ver como sai.", "Social", "Ótima expressão de transição", "B1"),
            PhrasebookSeedItem("No pasa nada.", "Não tem problema / tudo bem.", "Everyday", "Desarma qualquer situação", "A1"),
            PhrasebookSeedItem("Me quedo con este.", "Vou ficar com este.", "Shopping", "Perfeito em lojas", "A2"),
        )
        languageCode.startsWith("fr") -> listOf(
            PhrasebookSeedItem("Je vous en prie.", "De nada / por favor.", "Everyday", "Resposta elegante a 'merci'", "A1"),
            PhrasebookSeedItem("Ça marche !", "Fechado! / Combinado!", "Social", "Muito usado no dia a dia", "A2"),
            PhrasebookSeedItem("On verra bien.", "A gente vê depois.", "Everyday", "Expressão natural e leve", "B1"),
            PhrasebookSeedItem("L'addition, s'il vous plaît.", "A conta, por favor.", "Travel", "Essencial em restaurantes", "A1"),
        )
        else -> listOf(
            PhrasebookSeedItem("I'd love to, thanks!", "Adoraria, obrigado!", "Social", "Warm acceptance", "A1"),
            PhrasebookSeedItem("Could you clarify what you mean by…?", "Pode esclarecer o que você quer dizer com…?", "Work", "Great for meetings", "B1"),
            PhrasebookSeedItem("Let me think about that for a second.", "Deixa eu pensar nisso um segundo.", "Everyday", "Buys thinking time naturally", "A2"),
            PhrasebookSeedItem("Could I get that to go, please?", "Pode ser para viagem, por favor?", "Travel", "Natural café phrase", "A1"),
            PhrasebookSeedItem("That makes total sense.", "Faz todo sentido.", "Work", "Crisp confirmation phrase", "B1"),
        )
    }
}
