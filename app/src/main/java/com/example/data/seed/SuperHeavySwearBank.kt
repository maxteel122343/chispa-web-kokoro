package com.example.data.seed

/**
 * Banco separado de expressões exclusivo do Modo Xingamento Super Pesado.
 * Nunca deve ser misturado ao [CommunityReactionsLibrary] nem aos modos Leve/Médio.
 * Injetado apenas quando o modo Super Pesado está ativo e o filtro de palavrões do Admin está desligado.
 */
object SuperHeavySwearBank {

    val SURPRESA: List<String> = listOf(
        "Caralho, da onde saiu essa burrice?",
        "Porra, eu li isso mesmo?",
        "Que merda foi essa que tu acabou de soltar?",
        "Puta que pariu, que resposta foi essa?",
        "Caralho, travou o cérebro agora?",
        "Não é possível, porra. De novo?",
        "Porra, nem tentando errar saía tão torto.",
        "Que porra é essa que tu tá fazendo da tua vida?",
        "Meu Deus do céu, que junto.",
        "Caralho, tu tá falando sério?",
        "Porra, que desastre foi esse?",
        "Não acredito que tu falou essa merda.",
        "Que porra de resposta é essa?",
        "Caralho, tu acordou hoje?",
        "Porra, isso foi de propósito?",
        "Tá de sacanagem com a minha cara.",
        "Que merda de desculpa é essa?",
        "Caralho, tu realmente achou que ia colar?",
    )

    val XINGAMENTO_DIRETO: List<String> = listOf(
        "seu filho da puta",
        "porra, cabeça de vento do caralho",
        "larga de ser lerdo, porra",
        "tá de sacanagem, seu preguiçoso do caralho",
        "para de se fazer de burro, porra",
        "é muita má vontade numa pessoa só, caralho",
        "tu é teimoso pra caralho",
        "que enrolação do caralho",
        "seu corno",
        "seu vagabundo",
        "seu folgado do caralho",
        "seu preguiçoso",
        "seu desocupado",
        "seu merda",
        "seu idiota",
        "seu burro do caralho",
        "seu inútil",
        "seu enrolão",
    )

    val INDAGACAO_SARCASTICA: List<String> = listOf(
        "Vem cá, sua mãe é burra assim igual você?",
        "Tá esperando o quê, porra? Um convite formal?",
        "Acha que o relógio tá de brincadeira contigo?",
        "Tu dormiu em cima do bom senso hoje, caralho?",
        "Vai ficar olhando pro teto até o dia acabar?",
        "Quantas vezes precisa errar a mesma merda pra acordar?",
        "Isso aí foi tentativa ou só preguiça disfarçada?",
        "Tu realmente achou que essa desculpa ia colar?",
        "Me responde uma coisa: de quem tu puxou essa burrice?",
        "Tá achando que eu vou ficar aqui o dia inteiro esperando?",
        "Vai continuar fingindo que não viu ou vai fazer?",
        "Achou que ia passar batido, porra?",
        "Tá de brincadeira comigo ou é sério essa merda?",
        "Vai ficar enrolando até quando, caralho?",
        "Tu acha que isso se resolve sozinho?",
        "Quer que eu faça por você também, seu folgado?",
    )

    val CHAMADA_DE_ACAO: List<String> = listOf(
        "Anda logo, seu filho da puta.",
        "Para de enrolar e faz essa merda agora.",
        "Responde direito, porra. Sem desculpa.",
        "Escolhe a tarefa e se mexe agora, caralho.",
        "Sem mimimi. Qual é o próximo passo agora?",
        "Bora, porra. Fala logo o que vai fazer.",
        "Corta a enrolação e resolve isso já.",
        "Repete essa porra direito agora.",
        "Vai logo, vagabundo.",
        "Levanta o rabo e começa.",
        "Fala a palavra direito agora.",
        "Para de frescura e faz.",
        "Anda, porra. Não tenho o dia inteiro.",
        "Resolve isso agora, seu folgado.",
        "Mexe essa bunda e começa a tarefa.",
        "Fala logo, caralho.",
    )

    val AMEACA_LEVE_CONSEQUENCIA: List<String> = listOf(
        "Se você responder errado de novo eu falo pra todo mundo que você leva esporro de uma IA.",
        "Mais uma dessa e eu vou cobrar o dobro no próximo turno, porra.",
        "Se continuar nessa leseira, vai terminar o dia devendo até a sombra.",
        "Continua enrolando que o atraso vai comer teu tempo todo.",
        "Se não falar essa palavra direito eu taco esse celular na parede.",
        "Mais uma dessas e eu te deixo falando sozinho.",
        "Se errar de novo eu conto pra todo mundo que tu leva bronca de robô.",
        "Continua nessa merda que eu vou ficar te cobrando o dia inteiro.",
        "Mais uma enrolação e eu corto a conversa.",
        "Se não começar agora, o tempo negativo vai te foder.",
        "Erra de novo que eu exponho tua preguiça.",
        "Continua parado que eu vou te lembrar disso toda hora.",
    )

    val ANALOGIA: List<String> = listOf(
        "Igual criança escondendo o boletim.",
        "Parece que você tá esperando a tarefa se fazer sozinha.",
        "Tá tratando isso como se fosse opcional.",
        "Como quem deixa a louça acumular achando que some.",
        "Parece que o cérebro entrou de férias.",
        "Igual quem empurra o lixo pra debaixo do tapete.",
        "Tá esperando um milagre cair do céu.",
        "Como quem assiste a casa pegar fogo e fica sentado.",
        "Parece que você tá pagando pra procrastinar.",
        "Igual carro sem gasolina fingindo que vai andar.",
        "Tá tratando a tarefa como se fosse sugestão.",
        "Como quem deixa o prato sujo esperando a fada da louça.",
    )

    private fun pickFresh(
        pool: List<String>,
        count: Int,
        recentLower: List<String>,
        rotationSeed: Int,
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val filtered = pool.filter { candidate ->
            val lower = candidate.lowercase()
            recentLower.none { it.contains(lower) || lower.contains(it) }
        }
        val source = if (filtered.size >= count) filtered else pool
        val start = (rotationSeed % source.size).coerceAtLeast(0)
        return List(count) { idx -> source[(start + idx) % source.size] }
    }

    fun buildBankSection(
        isTaskContext: Boolean,
        recentAssistantReplies: List<String>,
        rotationSeed: Int = recentAssistantReplies.size,
    ): String {
        val recentLower = recentAssistantReplies
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .takeLast(4)

        val surpresa = pickFresh(SURPRESA, 3, recentLower, rotationSeed)
        val xingamento = pickFresh(XINGAMENTO_DIRETO, 3, recentLower, rotationSeed + 1)
        val indagacao = pickFresh(INDAGACAO_SARCASTICA, 3, recentLower, rotationSeed + 2)
        val acao = pickFresh(CHAMADA_DE_ACAO, 3, recentLower, rotationSeed + 3)
        val ameaca = pickFresh(AMEACA_LEVE_CONSEQUENCIA, 2, recentLower, rotationSeed + 4)
        val analogia = pickFresh(ANALOGIA, 2, recentLower, rotationSeed + 5)

        val contextHint = if (isTaskContext) {
            "Use ONLY when justified by delay, unstarted/idle tasks, stalling, or explicit roast request."
        } else {
            "Use ONLY when justified by repeated language error, stalling, excuses, or explicit roast request."
        }

        return buildList {
            add("SUPER HEAVY VOCABULARY & STRUCTURE BANK (EXCLUSIVE to Super Pesado — do NOT mix with light repertoire):")
            add("- $contextHint")
            add("- Pick 1 to 3 categories per turn depending on context (do NOT force all categories every reply).")
            add("- Typical flow: Opening (Surpresa OR Xingamento) -> Body (Indagação OR Analogia, optional if it fits) -> Closing (Chamada de ação).")
            add("- Use 'Ameaça leve / consequência' ONLY for repeated errors or prolonged stalling.")
            add("- Keep lines short, dry, and clipped (Kokoro voice compensation). Treat entries below as tone/vocabulary reference — adapt freely to the real context, never repeat the same phrase twice in a row.")
            add("- Never answer in a meta way when the user asks to be roasted.")
            add("- Surpresa: ${surpresa.joinToString(" | ") { "\"$it\"" }}")
            add("- Xingamento direto: ${xingamento.joinToString(" | ") { "\"$it\"" }}")
            add("- Indagação sarcástica pesada: ${indagacao.joinToString(" | ") { "\"$it\"" }}")
            add("- Chamada de ação: ${acao.joinToString(" | ") { "\"$it\"" }}")
            add("- Ameaça leve / consequência (só erro recorrente/enrolação longa): ${ameaca.joinToString(" | ") { "\"$it\"" }}")
            add("- Analogia (opcional, se encaixar no contexto): ${analogia.joinToString(" | ") { "\"$it\"" }}")
        }.joinToString("\n")
    }
}
