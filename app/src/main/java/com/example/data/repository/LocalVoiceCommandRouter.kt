package com.example.data.repository

import com.example.data.local.TaskItemEntity
import java.text.Normalizer

/**
 * Roteador local extremamente conservador para comandos de voz inequívocos.
 * Em qualquer caso de ambiguidade, frase composta, negação ou dúvida,
 * retorna null para encaminhar com segurança para a IA.
 */
sealed class LocalVoiceCommand {
    data object StopVoice : LocalVoiceCommand()
    data object StopAlarm : LocalVoiceCommand()
    data object DisableHeavySwearMode : LocalVoiceCommand()
    data object CountPending : LocalVoiceCommand()
    data class StartTask(val task: TaskItemEntity) : LocalVoiceCommand()
    data class PauseTask(val task: TaskItemEntity) : LocalVoiceCommand()
    data class CompleteTask(val task: TaskItemEntity) : LocalVoiceCommand()
    data class UncompleteTask(val task: TaskItemEntity) : LocalVoiceCommand()
}

object LocalVoiceCommandRouter {

    private val AMBIGUOUS_CONJUNCTIONS = listOf(
        " depois ", " mas ", " porem ", " porque ", " quando ", " talvez ", " se ", " ou ", " tambem ",
        " cria ", " criar ", " nova ", " novo ", " edita ", " editar ", " agenda ", " agendar ",
        " pack ", " rotina ", " toda ", " todo ", " daqui ", " minutos ", " horas ",
    )

    private val NEGATIONS = listOf(" nao ", " nunca ", " sem ", " nem ")

    private val STOP_VOICE_EXACT = setOf(
        "encerrar voz", "parar voz", "desligar voz", "fechar voz",
        "parar conversa", "encerrar conversa", "pode parar de ouvir", "para de ouvir",
    )

    private val STOP_ALARM_EXACT = setOf(
        "parar alarme", "para alarme", "desligar alarme", "dispensar alarme",
        "silenciar alarme", "cancelar alarme", "parar notificacao", "para notificacao",
        "parar som", "dispensar notificacao",
    )

    private val COUNT_PENDING_EXACT = setOf(
        "quantas tarefas pendentes", "quantas tarefas pendentes eu tenho",
        "quantas pendentes", "quantas pendentes eu tenho",
        "quantas tarefas faltam", "quantas faltam",
    )

    private val DISABLE_HEAVY_SWEAR_EXACT = setOf(
        "desativar modo xingamento", "desativa modo xingamento",
        "desligar modo xingamento", "desliga modo xingamento",
        "parar modo xingamento", "para modo xingamento",
        "desativar xingamento", "desativa xingamento",
        "desligar xingamento", "desliga xingamento",
        "desativar modo pesado", "desativa modo pesado",
        "desligar modo pesado", "desliga modo pesado",
        "desativar modo xingamento super pesado", "desativa modo xingamento super pesado",
        "desligar modo xingamento super pesado", "desliga modo xingamento super pesado",
        "sair modo xingamento", "sair modo pesado",
    )

    fun isDisableHeavySwearCommand(rawText: String): Boolean {
        val norm = normalize(rawText)
        if (norm.isBlank() || norm.length > 72) return false
        val padded = " $norm "
        if (NEGATIONS.any { it in padded }) return false
        if (AMBIGUOUS_CONJUNCTIONS.any { it in padded }) return false
        if (rawText.contains(',') || rawText.contains(';')) return false
        val stripped = stripFillers(norm)
            .replace(" o ", " ")
            .replace(" do ", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return stripped in DISABLE_HEAVY_SWEAR_EXACT
    }

    private val START_PREFIXES = listOf("iniciar ", "inicia ", "comecar ", "comeca ", "dar play em ", "dar play na ", "dar play no ", "play em ", "play na ", "play no ")
    private val PAUSE_PREFIXES = listOf("pausar ", "pausa ", "parar timer de ", "parar timer da ", "parar timer do ", "pausar timer de ", "pausar timer da ", "pausar timer do ")
    private val COMPLETE_PREFIXES = listOf("concluir ", "conclui ", "finalizar ", "finaliza ", "terminei ", "marcar como concluida ", "marcar como feita ")
    private val UNCOMPLETE_PREFIXES = listOf("desmarcar ", "reabrir ", "marcar como pendente ")

    private val FILLER_PREFIXES = listOf(
        "por favor ", "pfv ", "chispa ", "ei ", "agora ",
    )
    private val FILLER_SUFFIXES = listOf(
        " por favor", " pfv", " agora", " como concluida", " como concluido", " como feita", " como feito", " como pendente",
    )
    private val LEADING_ARTICLES = listOf("a tarefa ", "tarefa ", "a ", "o ", "as ", "os ", "da ", "do ", "de ")

    fun tryMatch(rawText: String, activeTasks: List<TaskItemEntity>): LocalVoiceCommand? {
        val norm = normalize(rawText)
        if (norm.isBlank() || norm.length > 72) return null

        val padded = " $norm "
        if (NEGATIONS.any { it in padded }) return null
        if (AMBIGUOUS_CONJUNCTIONS.any { it in padded }) return null
        if (rawText.contains(',') || rawText.contains(';')) return null

        val stripped = stripFillers(norm)

        if (stripped in STOP_VOICE_EXACT) return LocalVoiceCommand.StopVoice
        if (stripped in STOP_ALARM_EXACT) return LocalVoiceCommand.StopAlarm
        if (isDisableHeavySwearCommand(rawText)) return LocalVoiceCommand.DisableHeavySwearMode
        if (stripped in COUNT_PENDING_EXACT) return LocalVoiceCommand.CountPending

        matchTaskPrefix(stripped, START_PREFIXES, activeTasks) { !it.isDeleted }?.let {
            return LocalVoiceCommand.StartTask(it)
        }
        matchTaskPrefix(stripped, PAUSE_PREFIXES, activeTasks) { !it.isDeleted }?.let {
            return LocalVoiceCommand.PauseTask(it)
        }
        matchTaskPrefix(stripped, COMPLETE_PREFIXES, activeTasks) { !it.isDeleted && !it.isCompleted }?.let {
            return LocalVoiceCommand.CompleteTask(it)
        }
        matchTaskPrefix(stripped, UNCOMPLETE_PREFIXES, activeTasks) { !it.isDeleted && it.isCompleted }?.let {
            return LocalVoiceCommand.UncompleteTask(it)
        }

        return null
    }

    private fun matchTaskPrefix(
        text: String,
        prefixes: List<String>,
        tasks: List<TaskItemEntity>,
        predicate: (TaskItemEntity) -> Boolean,
    ): TaskItemEntity? {
        val prefix = prefixes.firstOrNull { text.startsWith(it) } ?: return null
        val targetRaw = text.removePrefix(prefix).trim()
        val target = stripLeadingArticles(targetRaw)
        if (target.length < 2) return null

        val candidates = tasks.filter(predicate)
        // Matching estrito: exige exatamente 1 tarefa com título normalizado idêntico
        val exact = candidates.filter { stripLeadingArticles(normalize(it.title)) == target }
        if (exact.size == 1) return exact.first()

        // Sem correspondência única -> devolve null para a IA resolver sem risco de errar
        return null
    }

    private fun stripFillers(text: String): String {
        var cur = text.trim()
        var changed = true
        while (changed) {
            changed = false
            for (p in FILLER_PREFIXES) {
                if (cur.startsWith(p)) {
                    cur = cur.removePrefix(p).trim()
                    changed = true
                }
            }
            for (s in FILLER_SUFFIXES) {
                if (cur.endsWith(s)) {
                    cur = cur.removeSuffix(s).trim()
                    changed = true
                }
            }
        }
        return cur
    }

    private fun stripLeadingArticles(text: String): String {
        var cur = text.trim()
        var changed = true
        while (changed) {
            changed = false
            for (a in LEADING_ARTICLES) {
                if (cur.startsWith(a) && cur.length > a.length + 1) {
                    cur = cur.removePrefix(a).trim()
                    changed = true
                }
            }
        }
        return cur
    }

    internal fun normalize(raw: String): String {
        val noAccent = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return noAccent
            .replace(Regex("[.!?…]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
