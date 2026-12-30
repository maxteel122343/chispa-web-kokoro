package com.example.data.repository

import com.example.data.local.TaskItemEntity
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.TaskRequirement
import java.text.Normalizer
import java.util.UUID

/**
 * Apoia resolução de contexto curto/vago em comandos de tarefas (chat e voz).
 */
object TaskContextResolver {

    val PRECISION_AND_CONTEXT_RULES: String = listOf(
        "PRECISÃO E CONTEXTO:",
        "- Use o histórico recente, o FOCO ATUAL DA CONVERSA e a lista de tarefas para entender pedidos incompletos ou curtos.",
        "- Se o usuário disser algo vago ('inicia', 'completa', 'aquela', 'a de banho', 'adiciona requisito'), resolva com o contexto antes de perguntar.",
        "- Só pergunte o que realmente falta e não dá para inferir. Nunca peça para o usuário repetir tudo.",
        "- Se estiver conversando sobre uma tarefa específica (veja FOCO ATUAL e histórico recente), assuma que pedidos curtos se referem a ela, a menos que fique claro que é outra.",
        "- Ao criar tarefa, use o que o usuário já disse e preencha o resto com padrão razoável (ou pergunte só 1 coisa essencial).",
        "- Prefira agir com o que tem e confirmar depois, em vez de pedir todos os detalhes de uma vez.",
        "- Se houver mais de uma tarefa possível, pergunte qual listando as opções curtas (ex.: 'Você diz X ou Y?'), em vez de pedir para repetir o pedido.",
    ).joinToString("\n")

    private fun normalize(text: String): String {
        val nfd = Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
        return nfd.replace(Regex("""\p{Mn}+"""), "")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Resolve a tarefa atualmente em foco:
     * 1) última tarefa referenciada/manipulada na conversa (se ainda existir e não estiver excluída),
     * 2) tarefa com cronômetro rodando agora.
     */
    fun resolveFocusedTask(
        lastFocusedTaskId: String?,
        tasks: List<TaskItemEntity>,
        taskMetadata: Map<String, FurnitureTaskState>,
    ): TaskItemEntity? {
        val active = tasks.filter { !it.isDeleted }
        if (!lastFocusedTaskId.isNullOrBlank()) {
            active.firstOrNull { it.id == lastFocusedTaskId }?.let { return it }
        }
        return active.firstOrNull { taskMetadata[it.id]?.isTimerRunning == true }
    }

    /**
     * Linha compacta injetada no prompt para resolver pronomes e pedidos curtos.
     */
    fun buildFocusedTaskContext(
        lastFocusedTaskId: String?,
        tasks: List<TaskItemEntity>,
        taskMetadata: Map<String, FurnitureTaskState>,
    ): String {
        val focused = resolveFocusedTask(lastFocusedTaskId, tasks, taskMetadata) ?: return ""
        val meta = taskMetadata[focused.id]
        val status = if (focused.isCompleted) "CONCLUIDA" else "PENDENTE"
        val run = if (meta?.isTimerRunning == true) " [RODANDO]" else ""
        val reqCount = meta?.requirements?.size ?: 0
        return "FOCO ATUAL DA CONVERSA: id=${focused.id} | titulo=\"${focused.title}\" | $status$run | reqs=$reqCount (assuma que pedidos curtos/vagos se referem a esta tarefa, salvo indicação em contrário)."
    }

    /**
     * Mescla requisitos novos aos existentes sem apagar os que já estavam salvos
     * (evita perda ao dizer apenas "adiciona requisito X").
     */
    fun mergeRequirements(
        existing: List<TaskRequirement>,
        incoming: List<String>,
    ): List<TaskRequirement> {
        val cleanIncoming = incoming.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIncoming.isEmpty()) return existing
        val result = existing.toMutableList()
        val seenNorms = existing.map { normalize(it.text) }.toMutableSet()
        for (raw in cleanIncoming) {
            val norm = normalize(raw)
            if (norm.isNotEmpty() && seenNorms.add(norm)) {
                result.add(TaskRequirement(id = UUID.randomUUID().toString(), text = raw))
            }
        }
        return result
    }

    /**
     * Encontra tarefas candidatas para uma referência curta (ex.: "a de banho", "aquela").
     * Se houver 1 exata/única, retorna lista de tamanho 1; se houver várias, retorna até 4 opções curtas.
     */
    fun findMatchingTasks(
        rawQuery: String,
        tasks: List<TaskItemEntity>,
    ): List<TaskItemEntity> {
        val stopWords = setOf("a", "o", "as", "os", "de", "do", "da", "dos", "das", "no", "na", "tarefa", "aquela", "aquele", "essa", "esse", "isso", "uma", "um")
        val tokens = normalize(rawQuery)
            .split(" ")
            .filter { it.length >= 2 && it !in stopWords }
        if (tokens.isEmpty()) return emptyList()

        val active = tasks.filter { !it.isDeleted }
        val normalizedQuery = tokens.joinToString(" ")
        val exact = active.filter { normalize(it.title) == normalizedQuery }
        if (exact.size == 1) return exact

        val scored = active.mapNotNull { task ->
            val normTitle = normalize(task.title)
            val hits = tokens.count { tok -> tok in normTitle }
            when {
                hits == tokens.size -> task to (100 + hits)
                hits > 0 -> task to hits
                else -> null
            }
        }.sortedWith(
            compareByDescending<Pair<TaskItemEntity, Int>> { it.second }
                .thenBy { it.first.isCompleted },
        )
        return scored.map { it.first }.take(4)
    }
}
