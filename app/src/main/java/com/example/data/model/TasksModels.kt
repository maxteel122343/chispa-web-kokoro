package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskPriority(val label: String) {
    LOW("Baixa"),
    MEDIUM("Média"),
    HIGH("Alta");

    companion object {
        fun fromName(raw: String?): TaskPriority =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

@Serializable
enum class OverlayPanelMode(val label: String) {
    VOICE("Voz"),
    CHAT("Chat"),
    BOARD("Lousa"),
    TASKS("Tarefas"),
}

@Serializable
data class LousaPoint(
    val x: Float,
    val y: Float,
)

@Serializable
data class LousaStroke(
    val colorArgb: Long,
    val strokeWidth: Float = 6f,
    val isEraser: Boolean = false,
    val points: List<LousaPoint> = emptyList(),
)

@Serializable
data class LousaStickyNote(
    val id: String,
    val text: String,
    val colorArgb: Long = 0xFFFFF3C4L,
    val xFraction: Float = 0.08f,
    val yFraction: Float = 0.10f,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class LousaBoardPayload(
    val strokes: List<LousaStroke> = emptyList(),
    val notes: List<LousaStickyNote> = emptyList(),
)

@Serializable
data class TaskChatMessage(
    val id: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val actionSummary: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

enum class TaskVoiceStatus {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}

@Serializable
data class TaskAssistantAction(
    val type: String, // create, complete, uncomplete, delete, update, start, stop, reset, inspect, list, add_note, daily_mode, set_daily_count, configure_alarm, configure_sermon, none
    val taskId: String? = null,
    val title: String? = null,
    val newTitle: String? = null,
    val notes: String? = null,
    val description: String? = null,
    val requirements: List<String>? = null,
    val mode: String? = null, // "simple" | "complete"
    val priority: String? = null,
    val dueDateIso: String? = null,
    val expiresAtDateIso: String? = null,
    val scheduleType: String? = null, // "fixed" | "relative"
    val noteText: String? = null,
    // Daily mode / Alarm / Sermon commands
    val enabled: Boolean? = null,
    val count: Int? = null,
    val allowFixedOnOtherDays: Boolean? = null,
    val alarmTime: String? = null, // "HH:mm"
    val alarmDate: String? = null, // "YYYY-MM-DD"
    val alarmInMinutes: Int? = null, // alarme relativo: daqui a N minutos
    val durationMinutes: Int? = null, // duração da tarefa em minutos
    val idleMinutes: Int? = null,
    val playSound: Boolean? = null,
    val voiceAi: Boolean? = null,
    val notifyPhone: Boolean? = null,
    val checkSchedule: Boolean? = null,
    val checkOnePending: Boolean? = null,
    val listTop5Pending: Boolean? = null,
    val giveSermon: Boolean? = null,
    // Calendar & Recurrence fields
    val startTime: String? = null, // "HH:mm"
    val recurrenceType: String? = null, // none|daily|weekdays|every_x_days|every_x_hours|monthly|yearly
    val recurrenceInterval: Int? = null,
    val recurrenceDays: List<Int>? = null, // ISO: 1=Seg .. 7=Dom
    val recurrencePhrase: String? = null,
    // Daily Packs fields
    val packName: String? = null,
    val packDurationDays: Int? = null,
    val packTaskTitles: List<String>? = null,
)

data class TaskAssistantResult(
    val reply: String,
    val actions: List<TaskAssistantAction>,
    val usedFallback: Boolean,
    val jsonRetryTriggered: Boolean = false,
)
