package com.example.lousa.data

import com.example.lousa.model.formatLousaDuration

enum class SmartAlarmStage {
    CALLING_ATTENTION,      // 1ª chamada + até 3 tentativas extras
    GUIDED_CONVERSATION,    // Ganhou atenção; conversa guiada sobre a tarefa
    CONFIRM_EXIT,           // Usuário disse "já entendi"; pergunta se quer parar
    WAITING_STEPS_DECISION, // Tarefa iniciada sem requisitos; pergunta se divide em N passos
}

/**
 * Sessão ativa do Alarme Inteligente para uma tarefa.
 */
data class SmartAlarmSession(
    val id: Long = System.currentTimeMillis(),
    val taskId: String,
    val taskTitle: String,
    val taskDescription: String = "",
    val requirements: List<String> = emptyList(),
    val estimatedMinutes: Int = 20,
    val nextPendingTitle: String? = null,
    val stage: SmartAlarmStage = SmartAlarmStage.CALLING_ATTENTION,
    val voiceAttempt: Int = 0, // 0 = aviso normal, 1..3 = tentativas para chamar atenção
    val silentConversationNudges: Int = 0,
    val conversationTurn: Int = 0,
    val playSound: Boolean = true,
    val voiceAi: Boolean = true,
    val notifyPhone: Boolean = true,
    val soundRepeatMinutes: Int = 0,
    val notificationRepeatMinutes: Int = 0,
    val voiceIntervalSeconds: Int = 35,
    val defaultCheckSteps: Int = 5,
    val checkModeEnabled: Boolean = true,
    val lastSpokenMessage: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastUpdatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Etapa individual do Modo Check durante a execução de uma tarefa.
 */
data class CheckStep(
    val index: Int, // 0-based
    val label: String,
    val durationMs: Long,
    val dueAtMs: Long,
    val isDone: Boolean = false,
)

/**
 * Sessão ativa do Modo Check para acompanhar uma tarefa etapa por etapa.
 */
data class ActiveCheckSession(
    val taskId: String,
    val taskTitle: String,
    val steps: List<CheckStep>,
    val currentStepIndex: Int = 0,
    val totalDurationMs: Long,
    val awaitingAnswerForIndex: Int? = null,
    val lastCheckMessage: String = "",
    val startedAtMs: Long = System.currentTimeMillis(),
) {
    val currentStep: CheckStep?
        get() = steps.getOrNull(currentStepIndex)

    val completedCount: Int
        get() = steps.count { it.isDone }
}

fun buildAttentionCallMessage(
    taskTitle: String,
    attempt: Int,
    nextPendingTitle: String?,
): String {
    val clean = taskTitle.trim().ifEmpty { "sua tarefa" }
    return when (attempt) {
        0 -> "Ei, chegou a hora da tarefa \"$clean\". Você está aí?"
        1 -> "Ei, você está aí? Tá na hora de \"$clean\"."
        2 -> "Preste atenção: você precisa fazer \"$clean\", senão vai atrasar e acumular!"
        else -> {
            val nextPart = if (!nextPendingTitle.isNullOrBlank()) " Depois ainda tem \"$nextPendingTitle\"." else ""
            "Psiu, alô, alguém em casa? Última chamada para \"$clean\" agora!$nextPart"
        }
    }
}

fun buildGuidedFallbackMessage(
    session: SmartAlarmSession,
    turn: Int,
): String {
    val title = session.taskTitle
    val approx = "${session.estimatedMinutes.coerceAtLeast(1)} minutos"
    val nextPart = session.nextPendingTitle?.takeIf { it.isNotBlank() }?.let {
        "Depois de \"$title\", ainda tem \"$it\" pendente."
    } ?: ""
    val reqPart = session.requirements.takeIf { it.isNotEmpty() }?.let { reqs ->
        "Os requisitos são: ${reqs.take(4).joinToString(", ")}."
    } ?: ""

    return when (turn % 4) {
        0 -> "Ótimo, te ouvi! Você sabe que precisa fazer \"$title\" agora? Se adiar, só acumula e atrapalha seu ritmo; se fizer logo, resolve em uns $approx e fica mais leve. Posso iniciar essa tarefa agora?"
        1 -> listOf(
            "Olha o benefício: concluir \"$title\" te deixa livre e mais organizado.",
            "E a consequência de adiar é empurrar o problema para depois.",
            reqPart,
            "Quer que eu inicie agora?",
        ).filter { it.isNotBlank() }.joinToString(" ")
        2 -> listOf(
            "Você leva aproximadamente $approx para resolver \"$title\".",
            nextPart,
            "Vamos começar agora?",
        ).filter { it.isNotBlank() }.joinToString(" ")
        else -> "Ainda estou aqui com você sobre \"$title\". Se já entendeu tudo, pode me dizer \"já entendi\" ou \"parar\". Ou diz \"sim\" que eu já inicio e acompanho cada passo!"
    }
}

fun buildDeterministicSteps(
    taskTitle: String,
    totalMinutes: Int,
    stepCount: Int,
    startAtMs: Long = System.currentTimeMillis(),
): List<CheckStep> {
    val count = stepCount.coerceIn(2, 10)
    val safeMinutes = totalMinutes.coerceAtLeast(count)
    val totalMs = safeMinutes * 60_000L
    val baseDurationMs = (totalMs / count).coerceAtLeast(30_000L)
    var cursor = startAtMs
    return (0 until count).map { idx ->
        val label = when {
            idx == 0 -> "Preparar e iniciar \"$taskTitle\""
            idx == count - 1 -> "Finalizar e revisar \"$taskTitle\""
            else -> "Etapa ${idx + 1} de \"$taskTitle\""
        }
        val stepDur = if (idx == count - 1) {
            (startAtMs + totalMs - cursor).coerceAtLeast(30_000L)
        } else {
            baseDurationMs
        }
        cursor += stepDur
        CheckStep(
            index = idx,
            label = label,
            durationMs = stepDur,
            dueAtMs = cursor,
            isDone = false,
        )
    }
}

fun buildStepsFromLabels(
    labels: List<String>,
    totalMinutes: Int,
    startAtMs: Long = System.currentTimeMillis(),
): List<CheckStep> {
    val clean = labels.map { it.trim() }.filter { it.isNotEmpty() }
    if (clean.isEmpty()) return emptyList()
    val count = clean.size
    val safeMinutes = totalMinutes.coerceAtLeast(count)
    val totalMs = safeMinutes * 60_000L
    val baseDurationMs = (totalMs / count).coerceAtLeast(30_000L)
    var cursor = startAtMs
    return clean.mapIndexed { idx, text ->
        val stepDur = if (idx == count - 1) {
            (startAtMs + totalMs - cursor).coerceAtLeast(30_000L)
        } else {
            baseDurationMs
        }
        cursor += stepDur
        CheckStep(
            index = idx,
            label = text,
            durationMs = stepDur,
            dueAtMs = cursor,
            isDone = false,
        )
    }
}

fun buildCheckInMessage(
    taskTitle: String,
    stepIndex: Int,
    totalSteps: Int,
    stepLabel: String,
    isFollowUpAfterSilence: Boolean,
): String {
    val num = stepIndex + 1
    return if (!isFollowUpAfterSilence) {
        "Modo Check · \"$taskTitle\": o tempo da etapa $num/$totalSteps (\"$stepLabel\") chegou! Você já concluiu essa etapa? Como está indo o plano?"
    } else {
        "Ei, não tive seu retorno na etapa anterior. Já estamos no tempo da etapa $num/$totalSteps de \"$taskTitle\": \"$stepLabel\". Precisa de ajuda para destravar ou já avançou?"
    }
}

fun formatRepeatShort(minutes: Int): String = when {
    minutes <= 0 -> "1x"
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes}m"
}

fun formatStepTimeLeft(dueAtMs: Long, nowMs: Long): String {
    val rem = dueAtMs - nowMs
    return if (rem <= 0L) "no tempo" else formatLousaDuration(rem)
}
