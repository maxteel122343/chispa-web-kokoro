package com.example.lousa.model

import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.UUID

/**
 * Tipos de requisito verificável de uma tarefa.
 * Regra: cumprir ganha pontos; não cumprir NÃO perde pontos.
 */
@Serializable
enum class RequirementType(
    val label: String,
    val shortLabel: String,
    val bonusPoints: Int,
) {
    INFRA("Infra", "Infra", TaskPointsEngine.PTS_REQ_INFRA),
    ORGANIZATION("Organização", "Org.", TaskPointsEngine.PTS_REQ_ORG_BEFORE_EXEC),
    IMPROVEMENT("Melhoria", "Melh.", TaskPointsEngine.PTS_REQ_IMPROVEMENT);

    companion object {
        fun fromRaw(raw: String?): RequirementType = when (raw?.trim()?.uppercase()) {
            "ORGANIZATION", "ORGANIZACAO", "ORGANIZAÇÃO", "ORG" -> ORGANIZATION
            "IMPROVEMENT", "MELHORIA", "MELH" -> IMPROVEMENT
            else -> INFRA
        }
    }
}

/**
 * Nota de melhoria vinculada a uma tarefa. Uma tarefa pode ter várias melhorias;
 * sustentar na próxima repetição garante +8 pontos de bônus enquanto mantida.
 */
@Serializable
data class TaskImprovementNote(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val sustainedCount: Int = 0,
    val lastSustainedAtMs: Long? = null,
    val isActive: Boolean = true,
)

/**
 * Registro de evento de ganho ou perda de pontos.
 */
@Serializable
data class TaskPointEvent(
    val id: String = UUID.randomUUID().toString(),
    val taskId: String = "",
    val taskTitle: String = "",
    val delta: Int,
    val reason: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Registro de ocorrência negativa para avaliação de bloqueio automático na vitrine.
 */
@Serializable
data class TaskNegativeRecord(
    val id: String = UUID.randomUUID().toString(),
    val reason: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Configuração de vitrine, bloqueio automático por negativos e preço de desbloqueio.
 */
@Serializable
data class TaskLockConfig(
    val isShowcaseItem: Boolean = false,
    val isLocked: Boolean = false,
    val unlockCostPoints: Int = 0,
    val autoUnlockPrice: Int = 25,
    val negativeThreshold: Int = 3,
    val windowDays: Int = 7,
    val lockedReason: String = "",
    val lockedAtMs: Long? = null,
)

/**
 * Resumo global do saldo e histórico recente de pontos.
 */
@Serializable
data class TaskPointsSummary(
    val balance: Int = 0,
    val totalEarned: Int = 0,
    val totalLost: Int = 0,
    val recentEvents: List<TaskPointEvent> = emptyList(),
)

data class PointAward(
    val delta: Int,
    val reason: String,
    val countsAsNegative: Boolean = false,
)

data class TaskNearLockInfo(
    val currentNegatives: Int,
    val threshold: Int,
    val windowDays: Int,
    val remainingToLock: Int,
) {
    val isNearLock: Boolean get() = remainingToLock in 1..1
}

/**
 * Motor puro de regras de pontuação, requisitos, aba "Em curso", vitrine e bloqueio por negativos.
 */
object TaskPointsEngine {
    // Ganhos
    const val PTS_ON_TIME = 10
    const val PTS_EARLY = 15
    const val PTS_START_OF_DAY = 8
    const val PTS_WITHIN_DEADLINE = 5
    const val PTS_NEW_RECORD = 12
    const val PTS_ACCEPTABLE_AVG = 6
    const val PTS_REPEATED_TASK = 4
    const val PTS_SUSTAINED_IMPROVEMENT = 8
    const val PTS_REQ_INFRA = 3
    const val PTS_REQ_ORG_BEFORE_EXEC = 2
    const val PTS_REQ_IMPROVEMENT = 5

    // Perdas
    const val PTS_SLOWER_THAN_AVG = -4
    const val PTS_POSTPONED = -8
    const val PTS_MISSED_SCHEDULED = -10
    const val PTS_MISSED_SPECIFIC_DAY = -6
    const val PTS_IDLE_TOO_LONG = -5

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val EARLY_WINDOW_MS = 10L * 60L * 1000L // >10min antes = antecedência
    private const val ON_TIME_TOLERANCE_MS = 15L * 60L * 1000L // ±15min = horário marcado
    private const val START_OF_DAY_HOUR = 10 // antes das 10h = começo do dia
    private const val ACCEPTABLE_AVG_RATIO = 1.15
    private const val IDLE_PENALTY_THRESHOLD_MS = 24L * 60L * 60L * 1000L

    /**
     * Regra da aba "Em curso":
     * tarefa aparece em "Em curso" se estiver rodando, se foi iniciada e pausada,
     * ou se algum requisito (especialmente infra) já estiver marcado antes de iniciar.
     */
    fun isInProgressTab(item: FurnitureTaskState?): Boolean {
        if (item == null || item.isCompleted) return false
        return item.isTimerRunning ||
            item.accumulatedElapsedMs > 0L ||
            item.requirements.any { it.isChecked }
    }

    /**
     * Retorna os pontos ao marcar um requisito. Desmarcar nunca penaliza.
     */
    fun awardForCheckingRequirement(
        req: TaskRequirement,
        checkedBeforeStart: Boolean,
    ): PointAward? {
        if (req.awardedPoints) return null
        return when (req.type) {
            RequirementType.INFRA -> PointAward(
                delta = PTS_REQ_INFRA,
                reason = "Requisito de infra: ${req.text}",
            )
            RequirementType.ORGANIZATION -> if (checkedBeforeStart) {
                PointAward(
                    delta = PTS_REQ_ORG_BEFORE_EXEC,
                    reason = "Organização antes de executar: ${req.text}",
                )
            } else {
                null
            }
            RequirementType.IMPROVEMENT -> PointAward(
                delta = PTS_REQ_IMPROVEMENT,
                reason = "Requisito de melhoria: ${req.text}",
            )
        }
    }

    /**
     * Calcula os pontos ao concluir uma tarefa.
     * Se a tarefa não tem duração definida (durationMinutes <= 0), ignora pontos ligados a tempo.
     */
    fun evaluateCompletionPoints(
        item: FurnitureTaskState,
        elapsedMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): List<PointAward> {
        val awards = mutableListOf<PointAward>()

        // Horário marcado / antecedência
        val scheduledMs = resolveTodayScheduledMs(item, nowMs)
        if (scheduledMs != null) {
            val diff = scheduledMs - nowMs // positivo = adiantado
            when {
                diff > EARLY_WINDOW_MS -> awards.add(PointAward(PTS_EARLY, "Fez com antecedência"))
                diff >= -ON_TIME_TOLERANCE_MS -> awards.add(PointAward(PTS_ON_TIME, "Fez no horário marcado"))
                else -> awards.add(PointAward(PTS_MISSED_SCHEDULED, "Passou do horário marcado", countsAsNegative = true))
            }
        }

        // Começo do dia
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        if (cal.get(Calendar.HOUR_OF_DAY) < START_OF_DAY_HOUR) {
            awards.add(PointAward(PTS_START_OF_DAY, "Fez no começo do dia"))
        }

        // Dentro do prazo (deadline)
        val deadlineMs = item.deadlineAtMs ?: item.deadlineDateIso.takeIf { it.isNotBlank() }?.let { d ->
            parseScheduledEpochMs(d, item.deadlineTimeText.ifBlank { "23:59" })
        }
        if (deadlineMs != null && nowMs <= deadlineMs) {
            awards.add(PointAward(PTS_WITHIN_DEADLINE, "Fez dentro do prazo"))
        }

        // Pontos ligados a tempo — IGNORADOS se a tarefa não tem duração definida
        val hasDefinedDuration = item.durationMinutes > 0
        if (hasDefinedDuration && elapsedMs > 0L) {
            val previousBest = item.bestDurationMs
            val previousAvg = item.averageDurationMs
            when {
                previousBest != null && elapsedMs < previousBest ->
                    awards.add(PointAward(PTS_NEW_RECORD, "Bateu recorde de tempo!"))
                previousAvg != null && previousAvg > 0L && elapsedMs.toDouble() <= previousAvg.toDouble() * ACCEPTABLE_AVG_RATIO ->
                    awards.add(PointAward(PTS_ACCEPTABLE_AVG, "Tempo médio aceitável"))
                previousAvg != null && previousAvg > 0L && elapsedMs.toDouble() > previousAvg.toDouble() * ACCEPTABLE_AVG_RATIO ->
                    awards.add(PointAward(PTS_SLOWER_THAN_AVG, "Levou mais tempo que o médio", countsAsNegative = true))
            }
        }

        // Repetição da mesma tarefa (+4) e sustentabilidade de melhorias (+8 por melhoria ativa)
        if (item.completionCount >= 1) {
            awards.add(PointAward(PTS_REPEATED_TASK, "Repetiu a mesma tarefa"))
            val activeImprovements = item.improvementNotes.filter { it.isActive && it.text.isNotBlank() }
            activeImprovements.forEach { note ->
                awards.add(
                    PointAward(
                        delta = PTS_SUSTAINED_IMPROVEMENT,
                        reason = "Sustentou melhoria: ${note.text.take(48)}",
                    ),
                )
            }
        }

        return awards
    }

    fun evaluatePostponePenalty(taskTitle: String): PointAward =
        PointAward(
            delta = PTS_POSTPONED,
            reason = "Adiou a tarefa: $taskTitle",
            countsAsNegative = true,
        )

    fun evaluateIdleAndMissedPenalties(
        item: FurnitureTaskState,
        nowMs: Long = System.currentTimeMillis(),
    ): List<PointAward> {
        if (item.isCompleted || item.isTimerRunning || item.lockConfig.isLocked) return emptyList()
        val awards = mutableListOf<PointAward>()
        val today = todayIsoDate(nowMs)

        // Parada por muito tempo (>= 24h desde a última parada ou penalidade)
        val idleRef = item.lastIdlePenaltyAtMs ?: item.lastStoppedAtMs
        if (nowMs - idleRef >= IDLE_PENALTY_THRESHOLD_MS) {
            awards.add(PointAward(PTS_IDLE_TOO_LONG, "Tarefa parada por muito tempo", countsAsNegative = true))
        }

        // Passou do horário marcado ou não fez tarefa de dia específico (1x por dia)
        if (item.lastMissedPenaltyDateIso != today) {
            val scheduledMs = resolveTodayScheduledMs(item, nowMs)
            val pastSpecificDay = item.scheduleType == TaskScheduleType.FIXED &&
                !item.deadlineDateIso.isBlank() &&
                item.deadlineDateIso < today
            val pastScheduledTime = scheduledMs != null && nowMs > scheduledMs + ON_TIME_TOLERANCE_MS
            when {
                pastSpecificDay -> awards.add(
                    PointAward(PTS_MISSED_SPECIFIC_DAY, "Não fez tarefa de dia específico", countsAsNegative = true),
                )
                pastScheduledTime -> awards.add(
                    PointAward(PTS_MISSED_SCHEDULED, "Não fez / passou do horário", countsAsNegative = true),
                )
            }
        }
        return awards
    }

    fun activeNegativeCount(item: FurnitureTaskState, nowMs: Long = System.currentTimeMillis()): Int {
        val windowMs = item.lockConfig.windowDays.coerceIn(1, 90) * DAY_MS
        val cutoff = nowMs - windowMs
        return item.negativeRecords.count { it.createdAtMs >= cutoff }
    }

    fun nearLockInfo(item: FurnitureTaskState, nowMs: Long = System.currentTimeMillis()): TaskNearLockInfo? {
        if (item.lockConfig.isLocked || item.isCompleted) return null
        val threshold = item.lockConfig.negativeThreshold.coerceAtLeast(1)
        val current = activeNegativeCount(item, nowMs)
        val remaining = (threshold - current).coerceAtLeast(0)
        return TaskNearLockInfo(
            currentNegatives = current,
            threshold = threshold,
            windowDays = item.lockConfig.windowDays.coerceIn(1, 90),
            remainingToLock = remaining,
        )
    }

    fun applyAutoLockIfNeeded(
        item: FurnitureTaskState,
        nowMs: Long = System.currentTimeMillis(),
    ): FurnitureTaskState {
        if (item.lockConfig.isLocked) return item
        val threshold = item.lockConfig.negativeThreshold.coerceAtLeast(1)
        val count = activeNegativeCount(item, nowMs)
        if (count < threshold) return item
        val cost = item.lockConfig.autoUnlockPrice.coerceAtLeast(5)
        return item.copy(
            isTimerRunning = false,
            runningStartedAtMs = null,
            lockConfig = item.lockConfig.copy(
                isShowcaseItem = true,
                isLocked = true,
                unlockCostPoints = if (item.lockConfig.unlockCostPoints > 0) item.lockConfig.unlockCostPoints else cost,
                lockedReason = "Bloqueada após $count negativos em ${item.lockConfig.windowDays} dias.",
                lockedAtMs = nowMs,
            ),
        )
    }

    fun missingPointsToUnlock(balance: Int, unlockCost: Int): Int =
        (unlockCost - balance).coerceAtLeast(0)

    fun formatUnlockHint(balance: Int, unlockCost: Int): String {
        val missing = missingPointsToUnlock(balance, unlockCost)
        return if (missing > 0) {
            "Faltam $missing pontos para desbloquear."
        } else {
            "Você já tem pontos suficientes ($balance/$unlockCost) para desbloquear!"
        }
    }

    /**
     * Resumo enxuto de pontos, tarefas bloqueadas e riscos de bloqueio para injetar no prompt da IA.
     */
    fun buildPointsAiContext(
        snapshot: MultiBoardLousaSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val summary = snapshot.points
        val allMeta = snapshot.taskMetadataCache.values.filter { !it.isCompleted }
        val locked = allMeta.filter { it.lockConfig.isLocked }.take(4)
        val nearLock = allMeta.mapNotNull { m ->
            val info = nearLockInfo(m, nowMs) ?: return@mapNotNull null
            if (info.isNearLock) m to info else null
        }.take(4)
        val recent = summary.recentEvents.takeLast(3)

        return buildList {
            add("PONTUAÇÃO E VITRINE:")
            add("- Saldo acumulado: ${summary.balance} pontos (ganhos=${summary.totalEarned}, perdidos=${summary.totalLost}).")
            if (recent.isNotEmpty()) {
                add(
                    "- Eventos recentes: " + recent.joinToString(" | ") { e ->
                        val sign = if (e.delta >= 0) "+${e.delta}" else "${e.delta}"
                        "$sign (${e.reason})"
                    },
                )
            }
            if (locked.isNotEmpty()) {
                add(
                    "- Bloqueadas na vitrine: " + locked.joinToString(" | ") { m ->
                        val cost = m.lockConfig.unlockCostPoints
                        val missing = missingPointsToUnlock(summary.balance, cost)
                        if (missing > 0) {
                            "\"${m.title}\" (custo=${cost}pts, Faltam $missing pontos para desbloquear)"
                        } else {
                            "\"${m.title}\" (custo=${cost}pts, já pode desbloquear!)"
                        }
                    },
                )
            }
            if (nearLock.isNotEmpty()) {
                add(
                    "- Perto de bloquear por negativos: " + nearLock.joinToString(" | ") { (m, info) ->
                        "\"${m.title}\" (${info.currentNegatives}/${info.threshold} em ${info.windowDays}d — falta ${info.remainingToLock} negativo)"
                    },
                )
            }
            add("- Fale sobre os pontos ganhos/perdidos e o saldo acumulado quando relevante. Quando perder pontos, pode xingar conforme o modo xingamento ativo. Para bloqueadas, diga \"Faltam X pontos para desbloquear\" ou \"Ganhe mais X pontos para desbloquear essa tarefa\".")
        }.joinToString("\n")
    }

    private fun resolveTodayScheduledMs(item: FurnitureTaskState, nowMs: Long): Long? {
        val t = item.effectiveStartTimeText()
        if (t.isBlank()) return null
        return parseScheduledEpochMs(todayIsoDate(nowMs), t)
    }
}
