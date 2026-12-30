package com.example.lousa.model

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

const val DEFAULT_IDLE_BASE_DURATION_MS: Long = 30L * 60L * 1000L // 30 min default base when no completions yet

/**
 * Tamanhos predefinidos da borracha para limpar a malha preta opaca.
 * Quanto maior a borracha, maior a área revelada por passada do dedo.
 */
@Serializable
enum class EraserSizePreset(
    val shortLabel: String,
    val label: String,
    val radiusFraction: Float,
) {
    SMALL("P", "Pequena", 0.055f),
    MEDIUM("M", "Média", 0.095f),
    LARGE("G", "Grande", 0.145f),
    XLARGE("GG", "Extra grande", 0.195f);

    companion object {
        fun nearest(radius: Float): EraserSizePreset =
            entries.minByOrNull { abs(it.radiusFraction - radius) } ?: MEDIUM
    }
}

/**
 * Requisito / regra verificável de uma tarefa (com check interativo).
 */
@Serializable
data class TaskRequirement(
    val id: String,
    val text: String,
    val isChecked: Boolean = false,
    val type: RequirementType = RequirementType.INFRA,
    val awardedPoints: Boolean = false,
    val checkedBeforeStart: Boolean = false,
)

const val WORLD_BOARD_SCALE: Float = 2f // 2x width x 2x height = 4x visible area
const val AUTO_RECOVER_FADE_MS: Long = 10_000L // smooth 10s close-back window after delay expires

/**
 * Opções rápidas para o tempo até a lousa começar a fechar novamente após ser limpa.
 */
@Serializable
enum class AutoRecoverPreset(
    val shortLabel: String,
    val delayMs: Long,
) {
    SEC_15("15s", 15_000L),
    SEC_30("30s", 30_000L),
    MIN_1("1m", 60_000L),
    MIN_2("2m", 120_000L),
    MIN_5("5m", 300_000L),
    MIN_10("10m", 600_000L);
}

/**
 * Ponto normalizado (0..1 no espaço total 4x da lousa) apagado na malha preta.
 * erasedAtMs é usado apenas quando o auto-apagar está ativado nas configurações da lousa.
 */
@Serializable
data class MeshErasePoint(
    val x: Float,
    val y: Float,
    val radiusFraction: Float = EraserSizePreset.MEDIUM.radiusFraction,
    val erasedAtMs: Long = 0L,
)

/**
 * Tipo de agendamento da tarefa:
 * - RELATIVE: flexível, pode entrar em qualquer lousa.
 * - FIXED: vinculada ao dia exato (dueDateIso), respeitando o toggle do Modo Diário.
 */
@Serializable
enum class TaskScheduleType(val label: String, val shortLabel: String) {
    RELATIVE("Relativo", "REL."),
    FIXED("Fixo", "FIXA");

    companion object {
        fun fromRaw(raw: String?): TaskScheduleType = when (raw?.trim()?.lowercase()) {
            "fixed", "fixo", "fixa" -> FIXED
            else -> RELATIVE
        }
    }
}

/**
 * Configuração de alarme por tarefa (data/horário e/ou tempo ocioso),
 * permitindo combinar som, aviso por voz da IA e notificação no celular.
 */
@Serializable
data class TaskAlarmConfig(
    val dateTimeEnabled: Boolean = false,
    val scheduledAtMs: Long? = null,
    val scheduledTimeText: String = "", // "HH:mm"
    val idleEnabled: Boolean = false,
    val idleThresholdMinutes: Int = 60,
    val playSound: Boolean = true,
    val voiceAi: Boolean = true,
    val notifyPhone: Boolean = true,
    val soundRepeatMinutes: Int? = null, // null = usa padrão global; 0 = 1 única vez
    val notificationRepeatMinutes: Int? = null, // null = usa padrão global; 0 = 1 única vez
    val lastDateTimeFiredAtMs: Long? = null,
    val lastIdleFiredAtMs: Long? = null,
)

/**
 * Configuração global do Modo Diário.
 */
@Serializable
data class DailyModeSettings(
    val enabled: Boolean = false,
    val tasksPerDay: Int = 5,
    val allowFixedOnOtherDays: Boolean = false,
    val idleAlarmEnabled: Boolean = false,
    val idleAlarmMinutes: Int = 60,
    val idlePlaySound: Boolean = true,
    val idleVoiceAi: Boolean = true,
    val idleNotifyPhone: Boolean = true,
    val lastIdleAlarmFiredAtMs: Long? = null,
    val dailyBoardDateIso: String = "",
    val dailyTaskIds: List<String> = emptyList(),
)

/**
 * Configuração do Modo Sermão (ligado ao alarme de tempo ocioso).
 */
@Serializable
data class SermonModeSettings(
    val enabled: Boolean = false,
    val checkSchedule: Boolean = true,
    val checkOnePending: Boolean = true,
    val listTop5Pending: Boolean = false,
    val giveSermon: Boolean = false, // toggle separado que explica importância e consequências
)

/**
 * Tom configurável do Modo Backtime enxuto.
 */
@Serializable
enum class BacktimeTone(val label: String, val hint: String) {
    DIRETO("Direto", "Cita o dado e a consequência de forma objetiva"),
    COBRANCA("Cobrança", "Firme; pode ser ríspido se o tempo parado for alto"),
    RECUPERACAO_MEMORIA("Recuperação", "Cita o dado claramente para lembrar o que saiu do eixo"),
    MANUTENCAO("Manutenção", "Se estiver indo bem, reforça não perder o pique"),
}

/**
 * Canal de aviso do Modo Backtime.
 */
@Serializable
enum class BacktimeAlertChannel(val label: String) {
    VOICE("Voz IA"),
    NOTIFICATION("Notificação"),
    BOTH("Ambos"),
}

/**
 * Único dado pré-selecionado enviado à IA em cada disparo Backtime (nunca mais que um).
 */
@Serializable
enum class BacktimeDatumType(val label: String) {
    IDLE_CRITICAL("Tempo parado da crítica"),
    PENDING_TODAY("Pendentes do dia"),
    OLDEST_TASK("Task mais antiga"),
}

/**
 * Configuração enxuta do Modo Backtime (persistida no JSON local da Lousa, sem SQL novo).
 */
@Serializable
data class BacktimeSettings(
    val enabled: Boolean = false,
    val intervalHours: Int = 2, // ex: 2h, 4h, 6h
    val tone: BacktimeTone = BacktimeTone.DIRETO,
    val alertChannel: BacktimeAlertChannel = BacktimeAlertChannel.BOTH,
    val lastFiredAtMs: Long? = null,
    val rotationIndex: Int = 0,
) {
    fun nextTriggerAtMs(nowMs: Long = System.currentTimeMillis()): Long? {
        if (!enabled) return null
        val intervalMs = intervalHours.coerceIn(1, 24) * 3_600_000L
        val base = lastFiredAtMs ?: nowMs
        return base + intervalMs
    }
}

/**
 * Canal de aviso para acompanhamentos do Modo Check durante a execução da tarefa.
 */
@Serializable
enum class CheckModeChannel(val label: String) {
    CHAT_VOICE_NOTIF_BG("Chat + Voz + Notif. 2º plano"),
    CHAT_VOICE("Chat + Voz"),
    CHAT_ONLY("Só Chat"),
    CHAT_AND_NOTIF("Chat + Notif."),
}

/**
 * Configurações globais do Alarme Inteligente e do Modo Check (persistidas no JSON local).
 */
@Serializable
data class SmartAlarmSettings(
    val soundRepeatMinutes: Int = 0, // 0 = toca 1 única vez
    val notificationRepeatMinutes: Int = 0, // 0 = envia 1 única vez
    val voiceCallIntervalSeconds: Int = 35, // padrão 35s entre tentativas/nudges
    val checkModeEnabled: Boolean = true, // ativado por padrão
    val checkDefaultSteps: Int = 5, // padrão 5 passos
    val checkModeChannel: CheckModeChannel = CheckModeChannel.CHAT_VOICE_NOTIF_BG,
    val checkAllowOverdueTodayWithoutStart: Boolean = false, // exceção: perguntar se agendada para hoje e atrasada
)

/**
 * Estado completo de um móvel-tarefa na Lousa (persistido em JSON no Room sem migração).
 */
@Serializable
data class FurnitureTaskState(
    val taskId: String,
    val title: String,
    val description: String = "",
    val requirements: List<TaskRequirement> = emptyList(),
    val furnitureType: FurnitureType = FurnitureType.TABLE,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val revealRatio: Float = 0f,
    val isRevealed: Boolean = false,
    val isCompleted: Boolean = false,
    val timerOnClick: Boolean = false,
    val doubleClickCompletes: Boolean = false,
    val isTimerRunning: Boolean = false,
    val runningStartedAtMs: Long? = null,
    val accumulatedElapsedMs: Long = 0L,
    val lastStoppedAtMs: Long = System.currentTimeMillis(),
    val completionCount: Int = 0,
    val completionDatesMs: List<Long> = emptyList(),
    val executionDurationsMs: List<Long> = emptyList(),
    val bestDurationMs: Long? = null,
    val expiresAtDateIso: String? = null, // data de duração / expiração
    val durationMinutes: Int = 0, // duração estimada/definida para execução (0 = sem duração)
    val durationAlertFiredForStartMs: Long? = null, // evita repetir pergunta no mesmo ciclo de execução
    val scheduleType: TaskScheduleType = TaskScheduleType.RELATIVE,
    val startTimeText: String = "", // horário agendado no calendário ("HH:mm")
    val recurrence: TaskRecurrenceRule = TaskRecurrenceRule(), // regra de recorrência/rotina
    val alarm: TaskAlarmConfig = TaskAlarmConfig(),
    // Categorias, prazo (deadline), linkagem e subtarefas
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val deadlineAtMs: Long? = null,
    val deadlineDateIso: String = "",
    val deadlineTimeText: String = "",
    val linkingEnabled: Boolean = false,
    val links: List<TaskLinkRule> = emptyList(),
    val parentTaskId: String? = null,
    val isPinned: Boolean = false,
    val lastStartedAtMs: Long? = null,
    val lastTriggeredByTitle: String? = null,
    val aiGuidanceText: String? = null,
    val aiGuidanceLoading: Boolean = false,
    // Pontuação, melhorias sustentáveis, vitrine e bloqueio por negativos
    val improvementNotes: List<TaskImprovementNote> = emptyList(),
    val lockConfig: TaskLockConfig = TaskLockConfig(),
    val negativeRecords: List<TaskNegativeRecord> = emptyList(),
    val lastPointsDelta: Int = 0,
    val lastPointsSummary: String = "",
    val lastIdlePenaltyAtMs: Long? = null,
    val lastMissedPenaltyDateIso: String? = null,
) {
    val isRoutineTask: Boolean
        get() = recurrence.isRoutine

    fun effectiveStartTimeText(): String =
        startTimeText.trim().ifBlank {
            recurrence.timeOfDay.trim().ifBlank { alarm.scheduledTimeText.trim() }
        }
    val averageDurationMs: Long?
        get() = executionDurationsMs.takeIf { it.isNotEmpty() }?.let { list ->
            list.sum() / list.size
        }

    val hasRealAverageBase: Boolean
        get() = averageDurationMs != null && (averageDurationMs ?: 0L) > 0L

    val idleBaseDurationMs: Long
        get() = averageDurationMs?.takeIf { it > 0L } ?: DEFAULT_IDLE_BASE_DURATION_MS

    fun currentElapsedMs(nowMs: Long): Long {
        val activeRun = if (isTimerRunning && runningStartedAtMs != null) {
            (nowMs - runningStartedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return accumulatedElapsedMs + activeRun
    }

    fun idleDurationMs(nowMs: Long): Long {
        if (isTimerRunning || isCompleted) return 0L
        return (nowMs - lastStoppedAtMs).coerceAtLeast(0L)
    }

    /**
     * Valor negativo proporcional ao tempo médio de execução enquanto a tarefa está parada.
     * Ex.: 4h parada com média de 30m -> 8.0 (mostrado como -8,0x).
     */
    fun negativeProportionalRatio(nowMs: Long): Double {
        val idle = idleDurationMs(nowMs)
        if (idle <= 0L) return 0.0
        return idle.toDouble() / idleBaseDurationMs.coerceAtLeast(1L).toDouble()
    }
}

/**
 * Configurações globais da Lousa.
 * Por padrão, autoRecoverEnabled = false (a área limpa NÃO se apaga sozinha).
 */
@Serializable
data class LousaBoardSettings(
    val eraserRadiusFraction: Float = EraserSizePreset.MEDIUM.radiusFraction,
    val autoRecoverEnabled: Boolean = false,
    val autoRecoverDelayMs: Long = 60_000L, // padrão 1 min quando o usuário ativar
    val defaultTasksPerBoard: Int = 5, // quantidade padrão de tarefas inseridas em cada nova lousa (0..10)
    val boardBackgroundColorArgb: Long = 0xFFFFFFFFL, // cor da lousa (branca por padrão)
    val meshColorArgb: Long = 0xFF04060AL, // cor da malha que cobre a lousa (preta por padrão)
)

/**
 * Uma lousa individual dentro da navegação multi-lousas.
 */
@Serializable
data class LousaBoardPage(
    val boardId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val isDailyBoard: Boolean = false,
    val dailyDateIso: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long? = null,
    val erasePoints: List<MeshErasePoint> = emptyList(),
    val clearedRatio: Float = 0f,
    val items: List<FurnitureTaskState> = emptyList(),
    val activeGuidanceTaskId: String? = null,
    // Posição da câmera no espaço 4x (top-left do viewport em 0f..0.5f; centro = 0.25f, 0.25f)
    val panX: Float = 0.25f,
    val panY: Float = 0.25f,
)

/**
 * Snapshot legado v1 (mantido para migração transparente sem perda de dados).
 */
@Serializable
data class FurnitureLousaSnapshot(
    val eraserRadiusFraction: Float = EraserSizePreset.MEDIUM.radiusFraction,
    val erasePoints: List<MeshErasePoint> = emptyList(),
    val clearedRatio: Float = 0f,
    val items: List<FurnitureTaskState> = emptyList(),
    val activeGuidanceTaskId: String? = null,
)

/**
 * Snapshot v2 com múltiplas lousas, configurações, Modo Diário e Modo Sermão.
 */
@Serializable
data class MultiBoardLousaSnapshot(
    val settings: LousaBoardSettings = LousaBoardSettings(),
    val dailyMode: DailyModeSettings = DailyModeSettings(),
    val sermonMode: SermonModeSettings = SermonModeSettings(),
    val backtime: BacktimeSettings = BacktimeSettings(),
    val smartAlarm: SmartAlarmSettings = SmartAlarmSettings(),
    val categories: List<TaskCategory> = emptyList(),
    val subcategories: List<TaskSubcategory> = emptyList(),
    val pinnedFilterTab: String? = null,
    val taskOrderByTab: Map<String, List<String>> = emptyMap(),
    val dailyPacks: List<DailyPack> = emptyList(),
    val activeDailyPackId: String? = null,
    val boards: List<LousaBoardPage> = emptyList(),
    val currentBoardIndex: Int = 0,
    // Saldo e histórico de pontos do sistema de gamificação
    val points: TaskPointsSummary = TaskPointsSummary(),
    // Cache de histórico/configurações por taskId para preservar dados ao gerar novas lousas
    val taskMetadataCache: Map<String, FurnitureTaskState> = emptyMap(),
) {
    val activeBoard: LousaBoardPage?
        get() = boards.getOrNull(currentBoardIndex.coerceIn(0, (boards.size - 1).coerceAtLeast(0)))

    val activeDailyPack: DailyPack?
        get() = activeDailyPackId?.let { id -> dailyPacks.firstOrNull { it.id == id } }
}

/**
 * Área espacial destacada quando um grupo de móveis forma uma combinação coerente.
 * Apenas visual — nunca bloqueia nem substitui o botão V de conclusão.
 */
data class CoherentZone(
    val id: String,
    val label: String,
    val memberTaskIds: List<String>,
    val centerX: Float,
    val centerY: Float,
    val radiusX: Float,
    val radiusY: Float,
)

/**
 * Resultado da avaliação visual de coerência dos móveis revelados.
 */
data class FurnitureCoherenceResult(
    val coherentTaskIds: Set<String>,
    val hintsByTaskId: Map<String, String>,
    val links: List<CoherenceLink>,
    val zones: List<CoherentZone>,
)

fun formatLousaDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> String.format(Locale.US, "%dh %02dm", hours, minutes)
        else -> String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatLousaDate(ms: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    return formatter.format(Date(ms))
}

fun formatNegativeIdleBadge(idleMs: Long, ratio: Double): String {
    val dur = formatLousaDuration(idleMs)
    val ratioStr = String.format(Locale.US, "%.1f", ratio).replace('.', ',')
    return "-$dur (-${ratioStr}×)"
}

fun formatShortNegativeIdle(idleMs: Long): String {
    if (idleMs < 60_000L) return "-${idleMs / 1000L}s"
    return "-${formatLousaDuration(idleMs)}"
}

fun todayIsoDate(nowMs: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

fun formatShortDateTime(ms: Long): String =
    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(ms))

fun formatClockTimeOrDate(targetMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val pattern = if (todayIsoDate(targetMs) == todayIsoDate(nowMs)) "HH:mm" else "dd/MM HH:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(targetMs))
}

fun parseScheduledEpochMs(dateIso: String?, timeText: String?): Long? {
    val cleanTime = timeText?.trim().orEmpty()
    if (!cleanTime.matches(Regex("""^\d{1,2}:\d{2}$"""))) return null
    val parts = cleanTime.split(":")
    val hour = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val minute = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    val cleanDate = dateIso?.trim()?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }
        ?: todayIsoDate()
    return runCatching {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        formatter.isLenient = false
        formatter.parse(String.format(Locale.US, "%s %02d:%02d", cleanDate, hour, minute))?.time
    }.getOrNull()
}
