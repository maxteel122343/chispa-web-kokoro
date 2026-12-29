package com.example.lousa.model

import com.example.data.local.TaskItemEntity
import kotlinx.serialization.Serializable

/**
 * Paleta curada de cores escolhíveis pelo usuário para categorias e subcategorias.
 */
val TASK_CATEGORY_COLOR_PALETTE: List<Long> = listOf(
    0xFFE85D3FL, // Laranja Chispa
    0xFF1F7A8CL, // Azul Petróleo
    0xFF2E7D32L, // Verde Folha
    0xFF1565C0L, // Azul Cobalto
    0xFF6A1B9AL, // Roxo Ameixa
    0xFFC2185BL, // Rosa Framboesa
    0xFFD97706L, // Âmbar Quente
    0xFF00838FL, // Ciano Profundo
    0xFF5D4037L, // Café
    0xFF455A64L, // Ardósia
    0xFFC62828L, // Vermelho Coral
    0xFF558B2FL, // Verde Oliva
)

@Serializable
data class TaskCategory(
    val id: String,
    val name: String,
    val colorArgb: Long = TASK_CATEGORY_COLOR_PALETTE.first(),
)

@Serializable
data class TaskSubcategory(
    val id: String,
    val categoryId: String,
    val name: String,
    val colorArgb: Long = TASK_CATEGORY_COLOR_PALETTE[1],
)

/**
 * Gatilhos suportados pela linkagem automática entre tarefas.
 */
@Serializable
enum class TaskLinkTrigger(
    val label: String,
    val shortLabel: String,
) {
    ON_COMPLETE("Ao finalizar a tarefa", "Ao finalizar"),
    ON_START("Ao iniciar a tarefa", "Ao iniciar"),
    ON_DEADLINE_END("Quando o prazo terminar", "Fim do prazo"),
    ON_DURATION_END("Quando a duração acabar", "Fim da duração"),
    AFTER_START_DELAY("Após X tempo de iniciar", "Após iniciar");

    companion object {
        fun fromRaw(raw: String?): TaskLinkTrigger =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ON_COMPLETE
    }
}

/**
 * Regra individual de linkagem: quando o gatilho ocorrer na tarefa origem,
 * dispara automaticamente a tarefa destino.
 */
@Serializable
data class TaskLinkRule(
    val id: String,
    val targetTaskId: String,
    val targetTaskTitle: String = "",
    val trigger: TaskLinkTrigger = TaskLinkTrigger.ON_COMPLETE,
    val delayMinutes: Int = 0, // usado quando trigger == AFTER_START_DELAY (ex.: 300 = 5 horas)
    val autoStart: Boolean = true, // inicia automaticamente a tarefa destino ao disparar
    val lastFiredAtMs: Long? = null,
)

data class SubtaskProgress(
    val completedCount: Int,
    val totalCount: Int,
) {
    val fraction: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

data class IncomingTaskLinkInfo(
    val sourceTaskId: String,
    val sourceTitle: String,
    val trigger: TaskLinkTrigger,
    val delayMinutes: Int,
)

fun formatLinkTriggerLabel(trigger: TaskLinkTrigger, delayMinutes: Int): String = when (trigger) {
    TaskLinkTrigger.AFTER_START_DELAY -> {
        val dur = formatDurationFriendly(delayMinutes.coerceAtLeast(1))
        "após $dur de iniciar"
    }
    else -> trigger.shortLabel.lowercase()
}

fun formatDurationFriendly(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    if (safe == 0) return ""
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}min"
        h > 0 -> "${h}h"
        else -> "${m}min"
    }
}

fun formatDeadlineShort(
    deadlineAtMs: Long?,
    deadlineDateIso: String,
    deadlineTimeText: String,
): String {
    if (deadlineAtMs != null) {
        return formatShortDateTime(deadlineAtMs)
    }
    val d = deadlineDateIso.trim()
    val t = deadlineTimeText.trim()
    return when {
        d.isNotEmpty() && t.isNotEmpty() -> "${formatIsoDateShortBr(d)} $t"
        d.isNotEmpty() -> formatIsoDateShortBr(d)
        t.isNotEmpty() -> t
        else -> ""
    }
}

fun computeSubtaskProgress(
    parentTaskId: String,
    tasks: List<TaskItemEntity>,
    metadataById: Map<String, FurnitureTaskState>,
): SubtaskProgress? {
    val children = tasks.filter { !it.isDeleted && metadataById[it.id]?.parentTaskId == parentTaskId }
    if (children.isEmpty()) return null
    return SubtaskProgress(
        completedCount = children.count { it.isCompleted },
        totalCount = children.size,
    )
}

fun computeIncomingLinks(
    targetTaskId: String,
    metadataById: Map<String, FurnitureTaskState>,
): List<IncomingTaskLinkInfo> {
    val result = mutableListOf<IncomingTaskLinkInfo>()
    for ((srcId, meta) in metadataById) {
        if (!meta.linkingEnabled || meta.links.isEmpty()) continue
        meta.links.filter { it.targetTaskId == targetTaskId }.forEach { rule ->
            result.add(
                IncomingTaskLinkInfo(
                    sourceTaskId = srcId,
                    sourceTitle = meta.title.ifBlank { "Tarefa" },
                    trigger = rule.trigger,
                    delayMinutes = rule.delayMinutes,
                ),
            )
        }
    }
    return result
}

fun resolveCategoryAndSubcategory(
    meta: FurnitureTaskState?,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
): Pair<TaskCategory?, TaskSubcategory?> {
    if (meta == null) return null to null
    val sub = meta.subcategoryId?.let { subId -> subcategories.firstOrNull { it.id == subId } }
    val cat = meta.categoryId?.let { catId -> categories.firstOrNull { it.id == catId } }
        ?: sub?.categoryId?.let { cid -> categories.firstOrNull { it.id == cid } }
    return cat to sub
}

fun resolveEffectiveCategoryColorArgb(
    meta: FurnitureTaskState?,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
): Long? {
    val (cat, sub) = resolveCategoryAndSubcategory(meta, categories, subcategories)
    return sub?.colorArgb ?: cat?.colorArgb
}

fun resolveCategoryDisplayLabel(
    meta: FurnitureTaskState?,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
): String {
    val (cat, sub) = resolveCategoryAndSubcategory(meta, categories, subcategories)
    return when {
        cat != null && sub != null -> "${cat.name} / ${sub.name}"
        sub != null -> sub.name
        cat != null -> cat.name
        else -> ""
    }
}
