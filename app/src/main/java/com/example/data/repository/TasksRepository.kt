package com.example.data.repository

import com.example.data.local.BoardStateEntity
import com.example.data.local.ChispaDatabase
import com.example.data.local.PreferencesStore
import com.example.data.local.TaskItemEntity
import com.example.data.model.LousaBoardPayload
import com.example.data.model.LousaStickyNote
import com.example.data.model.LousaStroke
import com.example.data.model.TaskAssistantAction
import com.example.data.model.TaskChatMessage
import com.example.data.model.TaskPriority
import com.example.data.model.getNativeLanguageName
import com.example.data.remote.ChatHistoryTurn
import com.example.data.remote.ChispaApiClient
import com.example.data.remote.SupabaseRestClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class TasksRepository(
    db: ChispaDatabase,
    private val preferencesStore: PreferencesStore,
    private val apiClient: ChispaApiClient,
    private val supabaseClient: SupabaseRestClient,
) {
    private val taskDao = db.taskItemDao()
    private val boardDao = db.boardStateDao()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val tasksFlow: Flow<List<TaskItemEntity>> = taskDao.observeActive()

    val boardFlow: Flow<LousaBoardPayload> = boardDao.observeBoard(DEFAULT_BOARD_KEY).map { entity ->
        decodeBoardPayload(entity?.payloadJson)
    }

    private val _chatMessages = MutableStateFlow<List<TaskChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<TaskChatMessage>> = _chatMessages.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isAssistantBusy = MutableStateFlow(false)
    val isAssistantBusy: StateFlow<Boolean> = _isAssistantBusy.asStateFlow()

    private val stickyPalette = listOf(
        0xFFFFF3C4L, // warm yellow
        0xFFFFE0CCL, // chispa soft peach
        0xFFDCFCE7L, // soft mint
        0xFFDBEAFEL, // soft sky
    )

    suspend fun getActiveTasks(): List<TaskItemEntity> = taskDao.getActive()

    suspend fun createTask(
        title: String,
        notes: String = "",
        priority: TaskPriority = TaskPriority.MEDIUM,
        dueDateIso: String? = null,
    ): TaskItemEntity {
        val now = System.currentTimeMillis()
        val task = TaskItemEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            notes = notes.trim(),
            isCompleted = false,
            priority = priority.name,
            dueDateIso = dueDateIso?.trim()?.takeIf { it.isNotEmpty() },
            pendingSync = true,
            isDeleted = false,
            createdAtMs = now,
            updatedAtMs = now,
        )
        taskDao.upsert(task)
        triggerSilentPush()
        return task
    }

    suspend fun updateTask(
        taskId: String,
        title: String? = null,
        notes: String? = null,
        priority: TaskPriority? = null,
        dueDateIso: String? = null,
        isCompleted: Boolean? = null,
    ): TaskItemEntity? {
        val current = taskDao.getById(taskId) ?: return null
        val updated = current.copy(
            title = title?.trim()?.takeIf { it.isNotEmpty() } ?: current.title,
            notes = notes?.trim() ?: current.notes,
            priority = priority?.name ?: current.priority,
            dueDateIso = if (dueDateIso != null) dueDateIso.trim().takeIf { it.isNotEmpty() } else current.dueDateIso,
            isCompleted = isCompleted ?: current.isCompleted,
            pendingSync = true,
            updatedAtMs = System.currentTimeMillis(),
        )
        taskDao.upsert(updated)
        triggerSilentPush()
        return updated
    }

    suspend fun toggleTaskCompleted(task: TaskItemEntity) {
        updateTask(taskId = task.id, isCompleted = !task.isCompleted)
    }

    suspend fun deleteTask(taskId: String) {
        val current = taskDao.getById(taskId) ?: return
        val session = preferencesStore.getSupabaseSession()
        if (session != null && supabaseClient.isConfigured()) {
            val res = supabaseClient.deleteUserTaskRemote(session.first, session.second, taskId)
            if (res.isSuccess) {
                taskDao.hardDelete(taskId)
                return
            }
        }
        taskDao.upsert(
            current.copy(
                isDeleted = true,
                pendingSync = true,
                updatedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveBoardPayload(payload: LousaBoardPayload) {
        val entity = BoardStateEntity(
            boardKey = DEFAULT_BOARD_KEY,
            title = "Lousa Chispa",
            payloadJson = json.encodeToString(payload),
            pendingSync = true,
            updatedAtMs = System.currentTimeMillis(),
        )
        boardDao.upsert(entity)
        triggerSilentPush()
    }

    suspend fun addStroke(stroke: LousaStroke) {
        val current = decodeBoardPayload(boardDao.getBoard(DEFAULT_BOARD_KEY)?.payloadJson)
        saveBoardPayload(current.copy(strokes = current.strokes + stroke))
    }

    suspend fun undoLastStroke() {
        val current = decodeBoardPayload(boardDao.getBoard(DEFAULT_BOARD_KEY)?.payloadJson)
        if (current.strokes.isEmpty()) return
        saveBoardPayload(current.copy(strokes = current.strokes.dropLast(1)))
    }

    suspend fun clearStrokes() {
        val current = decodeBoardPayload(boardDao.getBoard(DEFAULT_BOARD_KEY)?.payloadJson)
        saveBoardPayload(current.copy(strokes = emptyList()))
    }

    suspend fun addStickyNote(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = decodeBoardPayload(boardDao.getBoard(DEFAULT_BOARD_KEY)?.payloadJson)
        val idx = current.notes.size
        val note = LousaStickyNote(
            id = UUID.randomUUID().toString(),
            text = clean,
            colorArgb = stickyPalette[idx % stickyPalette.size],
            xFraction = 0.06f + (idx % 3) * 0.06f,
            yFraction = 0.08f + (idx % 4) * 0.08f,
            updatedAtMs = System.currentTimeMillis(),
        )
        saveBoardPayload(current.copy(notes = current.notes + note))
    }

    suspend fun removeStickyNote(noteId: String) {
        val current = decodeBoardPayload(boardDao.getBoard(DEFAULT_BOARD_KEY)?.payloadJson)
        saveBoardPayload(current.copy(notes = current.notes.filterNot { it.id == noteId }))
    }

    suspend fun clearBoard() {
        saveBoardPayload(LousaBoardPayload())
    }

    fun clearChatHistory() {
        _chatMessages.value = emptyList()
    }

    suspend fun processAssistantInput(userText: String): String {
        val clean = userText.trim()
        if (clean.isEmpty()) return ""
        _isAssistantBusy.value = true
        try {
            val userMsg = TaskChatMessage(
                id = UUID.randomUUID().toString(),
                role = "user",
                content = clean,
            )
            _chatMessages.update { it + userMsg }

            val tasks = taskDao.getActive()
            val history = _chatMessages.value
                .dropLast(1)
                .takeLast(6)
                .map { ChatHistoryTurn(it.role, it.content) }
            val prefs = preferencesStore.current()
            val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())

            val result = apiClient.requestTaskBoardAssistant(
                userText = clean,
                currentTasks = tasks,
                history = history,
                responseLanguageName = langName,
            )

            val summaries = mutableListOf<String>()
            for (action in result.actions) {
                executeAction(action)?.let { summaries.add(it) }
            }

            val assistantMsg = TaskChatMessage(
                id = UUID.randomUUID().toString(),
                role = "assistant",
                content = result.reply,
                actionSummary = summaries.joinToString(" · "),
            )
            _chatMessages.update { it + assistantMsg }
            return result.reply
        } finally {
            _isAssistantBusy.value = false
        }
    }

    private suspend fun executeAction(action: TaskAssistantAction): String? {
        return when (action.type) {
            "create" -> {
                val title = action.title?.trim().orEmpty()
                if (title.isEmpty()) return null
                val created = createTask(
                    title = title,
                    notes = action.notes.orEmpty(),
                    priority = TaskPriority.fromName(action.priority),
                    dueDateIso = action.dueDateIso,
                )
                "Criada: ${created.title}"
            }
            "complete", "uncomplete" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null
                val done = action.type == "complete"
                updateTask(taskId = target.id, isCompleted = done)
                if (done) "Concluída: ${target.title}" else "Reaberta: ${target.title}"
            }
            "update" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null
                val updated = updateTask(
                    taskId = target.id,
                    title = action.newTitle,
                    notes = action.notes,
                    priority = action.priority?.let { TaskPriority.fromName(it) },
                    dueDateIso = action.dueDateIso,
                ) ?: return null
                "Editada: ${updated.title}"
            }
            "delete" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null
                deleteTask(target.id)
                "Excluída: ${target.title}"
            }
            "add_note" -> {
                val text = (action.noteText ?: action.title ?: action.notes).orEmpty().trim()
                if (text.isEmpty()) return null
                addStickyNote(text)
                "Nota na lousa"
            }
            else -> null
        }
    }

    private suspend fun resolveTask(id: String?, title: String?): TaskItemEntity? {
        if (!id.isNullOrBlank()) {
            taskDao.getById(id)?.takeIf { !it.isDeleted }?.let { return it }
        }
        val query = title?.trim().orEmpty()
        if (query.isEmpty()) return null
        val active = taskDao.getActive()
        return active.firstOrNull { it.title.equals(query, ignoreCase = true) }
            ?: active.firstOrNull { it.title.contains(query, ignoreCase = true) }
            ?: active.firstOrNull { query.contains(it.title, ignoreCase = true) }
    }

    private fun triggerSilentPush() {
        ioScope.launch {
            val session = preferencesStore.getSupabaseSession() ?: return@launch
            if (!supabaseClient.isConfigured()) return@launch
            runCatching {
                val pending = taskDao.getPendingSync()
                val toDelete = pending.filter { it.isDeleted }
                val toUpsert = pending.filter { !it.isDeleted }
                if (toUpsert.isNotEmpty()) {
                    supabaseClient.upsertUserTasks(session.first, session.second, toUpsert)
                        .onSuccess { taskDao.markSynced(toUpsert.map { it.id }) }
                }
                for (deleted in toDelete) {
                    supabaseClient.deleteUserTaskRemote(session.first, session.second, deleted.id)
                        .onSuccess { taskDao.hardDelete(deleted.id) }
                }
                val board = boardDao.getBoard(DEFAULT_BOARD_KEY)
                if (board != null && board.pendingSync) {
                    supabaseClient.upsertTaskBoard(session.first, session.second, board)
                        .onSuccess { boardDao.upsert(board.copy(pendingSync = false)) }
                }
            }
        }
    }

    suspend fun syncWithSupabase(): String {
        val session = preferencesStore.getSupabaseSession()
            ?: return "Entre na conta Supabase em Settings para sincronizar (salvo localmente por enquanto)."
        if (!supabaseClient.isConfigured()) {
            return "Supabase não configurado neste ambiente. Tarefas e lousa salvas localmente."
        }
        _isSyncing.value = true
        return try {
            val token = session.first
            val userId = session.second

            val pending = taskDao.getPendingSync()
            val toDelete = pending.filter { it.isDeleted }
            val toUpsert = pending.filter { !it.isDeleted }
            var pushed = 0
            if (toUpsert.isNotEmpty()) {
                val pushRes = supabaseClient.upsertUserTasks(token, userId, toUpsert)
                if (pushRes.isFailure) {
                    val msg = pushRes.exceptionOrNull()?.message ?: "Erro ao enviar tarefas."
                    _syncStatus.value = msg
                    return msg
                }
                pushed = pushRes.getOrDefault(0)
                taskDao.markSynced(toUpsert.map { it.id })
            }
            for (del in toDelete) {
                if (supabaseClient.deleteUserTaskRemote(token, userId, del.id).isSuccess) {
                    taskDao.hardDelete(del.id)
                }
            }

            val pulledRes = supabaseClient.fetchUserTasks(token, userId)
            var pulled = 0
            if (pulledRes.isSuccess) {
                val remoteTasks = pulledRes.getOrDefault(emptyList())
                val localMap = taskDao.getAllIncludingDeleted().associateBy { it.id }
                val merged = remoteTasks.filter { remote ->
                    val local = localMap[remote.id]
                    local == null || (!local.pendingSync && remote.updatedAtMs >= local.updatedAtMs)
                }
                if (merged.isNotEmpty()) {
                    taskDao.upsertAll(merged)
                    pulled = merged.size
                }
            }

            val localBoard = boardDao.getBoard(DEFAULT_BOARD_KEY)
            if (localBoard != null && localBoard.pendingSync) {
                supabaseClient.upsertTaskBoard(token, userId, localBoard)
                    .onSuccess { boardDao.upsert(localBoard.copy(pendingSync = false)) }
            }
            val remoteBoard = supabaseClient.fetchTaskBoard(token, userId, DEFAULT_BOARD_KEY).getOrNull()
            if (remoteBoard != null && (localBoard == null || remoteBoard.updatedAtMs > localBoard.updatedAtMs)) {
                boardDao.upsert(remoteBoard.copy(pendingSync = false))
            }

            val msg = "Sincronizado com Supabase: $pushed enviadas, $pulled recebidas."
            _syncStatus.value = msg
            msg
        } catch (e: Exception) {
            val msg = e.message ?: "Falha na sincronização com Supabase."
            _syncStatus.value = msg
            msg
        } finally {
            _isSyncing.value = false
        }
    }

    private fun decodeBoardPayload(raw: String?): LousaBoardPayload {
        if (raw.isNullOrBlank()) return LousaBoardPayload()
        return runCatching { json.decodeFromString<LousaBoardPayload>(raw) }
            .getOrDefault(LousaBoardPayload())
    }

    fun clearSyncStatus() {
        _syncStatus.value = null
    }

    companion object {
        const val DEFAULT_BOARD_KEY = "default"
    }
}
