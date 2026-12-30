package com.example.data.model

import java.util.Locale

enum class LessonPhase {
    ACTIVE,
    WRAPPING_UP,
    READY_FOR_NEXT,
}

data class LessonRewardToast(
    val token: Int,
    val xpAmount: Int,
    val headline: String,
    val subtitle: String = "",
)

data class LessonWrapUpLine(
    val speakerName: String,
    val text: String,
    val isPartner: Boolean = false,
)

data class LessonSessionState(
    val lessonNumber: Int = 1,
    val cefrLevel: CefrLevel = CefrLevel.A1,
    val targetPhraseCount: Int = 15,
    val completedPhrases: Int = 0,
    val correctCount: Int = 0,
    val errorCount: Int = 0,
    val xpEarnedInLesson: Int = 0,
    val personalizedPhraseKeys: Set<String> = emptySet(),
    val missedWords: List<String> = emptyList(),
    val remainingLevelPhrases: List<String> = emptyList(),
    val durationSec: Int = 480,
    val remainingSec: Int = 480,
    val phase: LessonPhase = LessonPhase.ACTIVE,
    val wrapUpLines: List<LessonWrapUpLine> = emptyList(),
    val wrapUpActiveSpeakerIndex: Int = -1,
    val wrapUpNextButtonVisible: Boolean = false,
    val isAmbientMusicPlaying: Boolean = false,
    val ambientMusicMuted: Boolean = false,
) {
    /** Ensures the displayed denominator always covers AI-created phrases too. */
    val effectiveTotalPhrases: Int
        get() = maxOf(targetPhraseCount, completedPhrases).coerceAtLeast(1)

    val progressFraction: Float
        get() = (completedPhrases.toFloat() / effectiveTotalPhrases.toFloat()).coerceIn(0f, 1f)
}

/**
 * Duration scales by CEFR level and phrase complexity, leaving realistic margin
 * for repetition errors, AI-created exercises, and dynamic tutor banter.
 */
fun computeLessonDurationSec(level: CefrLevel, targetPhraseCount: Int): Int {
    val secondsPerPhrase = when (level) {
        CefrLevel.A1 -> 30
        CefrLevel.A2 -> 36
        CefrLevel.B1 -> 44
        CefrLevel.B2 -> 52
        CefrLevel.C1 -> 60
        CefrLevel.C2 -> 68
    }
    val errorAndBanterMarginSec = when (level) {
        CefrLevel.A1 -> 120
        CefrLevel.A2 -> 150
        CefrLevel.B1 -> 180
        CefrLevel.B2 -> 210
        CefrLevel.C1 -> 240
        CefrLevel.C2 -> 240
    }
    val safeCount = targetPhraseCount.coerceIn(5, 25)
    return (safeCount * secondsPerPhrase + errorAndBanterMarginSec).coerceIn(300, 1500)
}

fun formatLessonCountdown(totalSeconds: Int): String {
    val clamped = totalSeconds.coerceAtLeast(0)
    val mins = clamped / 60
    val secs = clamped % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun computeRemainingLevelPhrases(level: CefrLevel, masteredPhrases: Set<String>): List<String> {
    val normalizedMastered = masteredPhrases.map { CefrPhrasePlan.normalizePhraseKey(it) }.toSet()
    return CefrPhrasePlan.phrasesFor(level)
        .map { it.english }
        .filter { CefrPhrasePlan.normalizePhraseKey(it) !in normalizedMastered }
}

fun createLessonSession(
    level: CefrLevel,
    masteredPhrases: Set<String>,
    lessonNumber: Int = 1,
    carryOverPhrases: List<String> = emptyList(),
): LessonSessionState {
    val levelRemaining = if (carryOverPhrases.isNotEmpty()) {
        carryOverPhrases
    } else {
        computeRemainingLevelPhrases(level, masteredPhrases)
    }
    val bankSize = CefrPhrasePlan.phrasesFor(level).size.coerceAtLeast(6)
    // Reserve room for AI-created personalized phrases on top of remaining level phrases.
    val aiBuffer = 5
    val targetCount = when {
        levelRemaining.isEmpty() -> bankSize + aiBuffer
        else -> (levelRemaining.size + aiBuffer).coerceIn(8, 18)
    }
    val duration = computeLessonDurationSec(level, targetCount)
    return LessonSessionState(
        lessonNumber = lessonNumber.coerceAtLeast(1),
        cefrLevel = level,
        targetPhraseCount = targetCount,
        completedPhrases = 0,
        correctCount = 0,
        errorCount = 0,
        xpEarnedInLesson = 0,
        personalizedPhraseKeys = emptySet(),
        missedWords = emptyList(),
        remainingLevelPhrases = levelRemaining,
        durationSec = duration,
        remainingSec = duration,
        phase = LessonPhase.ACTIVE,
        wrapUpLines = emptyList(),
        wrapUpActiveSpeakerIndex = -1,
        wrapUpNextButtonVisible = false,
        isAmbientMusicPlaying = false,
        ambientMusicMuted = false,
    )
}

fun buildDirectPraiseHeadline(
    userName: String,
    userGender: UserGender,
    variantIndex: Int = 0,
): String {
    val cleanName = userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    val resolvedGender = resolveAdjectiveAgreement(cleanName, userGender)
    val sharpWord = when (resolvedGender) {
        UserGender.FEMININO -> "afiada"
        UserGender.MASCULINO -> "afiado"
        UserGender.NEUTRO, UserGender.AUTO -> "mandando bem"
    }
    return if (cleanName.isNotBlank()) {
        when (variantIndex.coerceAtLeast(0) % 3) {
            0 -> "Parabéns, $cleanName!"
            1 -> "Você está se saindo bem, $cleanName!"
            else -> "Parabéns, $cleanName — $sharpWord!"
        }
    } else {
        when (variantIndex.coerceAtLeast(0) % 2) {
            0 -> "Parabéns!"
            else -> "Você está se saindo bem!"
        }
    }
}

fun buildLessonWrapUpScript(
    session: LessonSessionState,
    userName: String,
    userGender: UserGender,
    duoEnabled: Boolean,
    primaryName: String = DUO_PRIMARY_NAME,
    partnerName: String = DUO_PARTNER_NAME,
): List<LessonWrapUpLine> {
    val cleanName = userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    val nameComma = if (cleanName.isNotBlank()) ", $cleanName" else ""
    val nameStart = if (cleanName.isNotBlank()) "$cleanName, " else ""
    val resolvedGender = resolveAdjectiveAgreement(cleanName, userGender)
    val proudAdj = when (resolvedGender) {
        UserGender.FEMININO -> "focada"
        UserGender.MASCULINO -> "focado"
        UserGender.NEUTRO, UserGender.AUTO -> "no foco"
    }

    val hits = session.correctCount
    val misses = session.errorCount
    val hitsLabel = if (hits == 1) "1 frase" else "$hits frases"
    val missLabel = if (misses == 1) "1 erro" else "$misses erros"

    val scoreLine = if (misses == 0 && hits > 0) {
        "Acabou o tempo da aula$nameComma. Você acertou $hitsLabel e não cometeu nenhum erro!"
    } else if (hits == 0) {
        "Acabou o tempo da aula$nameComma. Dessa vez você fechou com $hitsLabel certas e $missLabel, mas faz parte do começo."
    } else {
        "Acabou o tempo da aula$nameComma. Você acertou $hitsLabel e teve $missLabel."
    }

    val praiseLine = when {
        hits >= 6 -> "Parabéns$nameComma! Você se manteve $proudAdj e mandou muito bem no ritmo."
        hits >= 2 -> "Você está se saindo bem$nameComma. Deu pra ver evolução clara hoje."
        else -> "Valeu por tentar até o fim$nameComma. Constância é o que faz o ouvido travar menos."
    }

    val topMissed = session.missedWords.distinct().take(2)
    val practiceTipLine = if (topMissed.isNotEmpty()) {
        val joined = topMissed.joinToString(" e ") { "\"$it\"" }
        "Pra próxima prática, treina em voz alta $joined, caprichando na pronúncia e no ritmo das sílabas."
    } else {
        "Pra próxima prática, continua falando em voz alta sem pressa, prestando atenção na entonação e na ligação entre as palavras."
    }

    val remainingNote = if (session.remainingLevelPhrases.isNotEmpty()) {
        val count = session.remainingLevelPhrases.size
        val label = if (count == 1) "1 frase do nível ficou" else "$count frases do nível ficaram"
        "$label guardada${if (count == 1) "" else "s"} pra gente continuar na próxima aula."
    } else {
        ""
    }

    val lines = mutableListOf<LessonWrapUpLine>()
    lines.add(LessonWrapUpLine(primaryName, scoreLine, isPartner = false))
    lines.add(LessonWrapUpLine(primaryName, praiseLine, isPartner = false))
    lines.add(LessonWrapUpLine(primaryName, practiceTipLine, isPartner = false))
    if (remainingNote.isNotBlank()) {
        lines.add(LessonWrapUpLine(primaryName, remainingNote, isPartner = false))
    }

    if (duoEnabled) {
        lines.add(
            LessonWrapUpLine(
                partnerName,
                "Olha só$nameComma, até eu tenho que admitir que valeu o esforço hoje. Quer dizer, não vai se achar muito, mas foi bom!",
                isPartner = true,
            ),
        )
        lines.add(
            LessonWrapUpLine(
                primaryName,
                "Viu, ${nameStart.ifBlank { "" }}até ${partnerName} reconheceu. Ficou com alguma dúvida sobre alguma frase ou pronúncia?",
                isPartner = false,
            ),
        )
        lines.add(
            LessonWrapUpLine(
                partnerName,
                "Se tiver dúvida, pergunta mesmo. Agora eu tô aqui só relaxando e tomando fôlego enquanto espero.",
                isPartner = true,
            ),
        )
    } else {
        lines.add(
            LessonWrapUpLine(
                primaryName,
                "Ficou com alguma dúvida sobre alguma frase ou pronúncia? Pode me perguntar quando quiser — hoje foi um papo bom demais com você.",
                isPartner = false,
            ),
        )
    }

    lines.add(
        LessonWrapUpLine(
            primaryName,
            "E aí, vamos pra próxima aula? Aproveita e pega uma água ou vai no banheiro.",
            isPartner = false,
        ),
    )
    return lines
}
