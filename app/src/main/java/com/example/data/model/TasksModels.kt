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
    val type: String, // create, complete, uncomplete, delete, update, list, add_note, none
    val taskId: String? = null,
    val title: String? = null,
    val newTitle: String? = null,
    val notes: String? = null,
    val priority: String? = null,
    val dueDateIso: String? = null,
    val noteText: String? = null,
)

data class TaskAssistantResult(
    val reply: String,
    val actions: List<TaskAssistantAction>,
    val usedFallback: Boolean,
)
