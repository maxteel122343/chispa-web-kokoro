package com.example.data.repository

import android.content.Context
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
import com.example.lousa.data.TaskAlarmBanner
import com.example.lousa.data.TaskAlarmSermonEngine
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.TaskAlarmConfig
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.parseScheduledEpochMs
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class TasksRepository(
    context: Context,
    db: ChispaDatabase,
    private val preferencesStore: PreferencesStore,
    private val apiClient: ChispaApiClient,
    private val supabaseClient: SupabaseRestClient,
) {
    private val appContext = context.applicationContext
    private val taskDao = db.taskItemDao()
    private val boardDao = db.boardStateDao()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val tasksFlow: Flow<List<TaskItemEntity>> = taskDao.observeActive()

    val alarmEngine: TaskAlarmSermonEngine = TaskAlarmSermonEngine(
        context = appContext,
        generateSermonText = { focusTitle, focusDesc, idleMins, agendaSummary ->
            val prefs = preferencesStore.current()
            val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())
            apiClient.requestTaskSermonMessage(
                taskTitle = focusTitle,
                taskDescription = focusDesc,
                idleMinutes = idleMins,
                agendaSummary = agendaSummary,
                responseLanguageName = langName,
            )
        },
        generateBacktimeReply = { singleFact, tone, shortTaskTitle, userActivity ->
            val prefs = preferencesStore.current()
            val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())
            apiClient.requestTaskBacktimeReply(
                singleFact = singleFact,
                tone = tone,
                shortTaskTitle = shortTaskTitle,
                userActivity = userActivity,
                responseLanguageName = langName,
            )
        },
    )

    val furnitureLousa: com.example.lousa.data.FurnitureLousaStore =
        com.example.lousa.data.FurnitureLousaStore(
            boardDao = boardDao,
            preferencesStore = preferencesStore,
            apiClient = apiClient,
            onSyncTaskCompletion = { taskId, completed ->
                updateTask(taskId = taskId, isCompleted = completed)
                furnitureLousa.getMetadataForTask(taskId)?.let { alarmEngine.scheduleDateTimeAlarm(it) }
            },
        )

    init {
        ioScope.launch {
            tasksFlow.collect { list ->
                furnitureLousa.syncTasks(list)
            }
        }
        ioScope.launch {
            // Pequeno atraso inicial para aguardar carregamento da lousa
            delay(3_000L)
            while (true) {
                runCatching {
                    val active = taskDao.getActive()
                    val snapshot = furnitureLousa.state.value
                    val metaMap = furnitureLousa.allMetadataByTaskId()
                    alarmEngine.evaluateDueAlarms(
                        tasks = active,
                        metadataById = metaMap,
                        dailyMode = snapshot.dailyMode,
                        sermonMode = snapshot.sermonMode,
                        onMarkTaskDateTimeFired = { id, ts ->
                            furnitureLousa.markTaskDateTimeAlarmFired(id, ts)
                        },
                        onMarkTaskIdleFired = { id, ts ->
                            furnitureLousa.markTaskIdleAlarmFired(id, ts)
                        },
                        onMarkDailyIdleFired = { ts ->
                            furnitureLousa.markDailyIdleAlarmFired(ts)
                        },
                    )
                    alarmEngine.evaluateBacktime(
                        tasks = active,
                        metadataById = metaMap,
                        dailyMode = snapshot.dailyMode,
                        backtime = snapshot.backtime,
                        onMarkFired = { firedAt, nextIdx ->
                            furnitureLousa.markBacktimeFired(firedAt, nextIdx)
                        },
                    )
                }
                delay(15_000L)
            }
        }
    }

    fun triggerTestBacktime(override: BacktimeSettings? = null) {
        ioScope.launch {
            val active = taskDao.getActive()
            val snap = furnitureLousa.state.value
            val metaMap = furnitureLousa.allMetadataByTaskId()
            val cfg = override ?: snap.backtime
            alarmEngine.triggerBacktimeNow(
                tasks = active,
                metadataById = metaMap,
                dailyMode = snap.dailyMode,
                backtime = cfg,
                onMarkFired = { firedAt, nextIdx ->
                    furnitureLousa.markBacktimeFired(firedAt, nextIdx)
                },
            )
        }
    }

    suspend fun submitBacktimeAnswer(text: String, emitVoice: Boolean = false): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val reply = alarmEngine.submitBacktimeAnswer(clean, emitVoice = emitVoice)
        if (reply.isNotEmpty()) {
            _chatMessages.update {
                it + TaskChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "user",
                    content = clean,
                ) + TaskChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = reply,
                    actionSummary = "Backtime",
                )
            }
        }
        return reply
    }

    fun rescheduleAlarmForTask(taskId: String) {
        furnitureLousa.getMetadataForTask(taskId)?.let { alarmEngine.scheduleDateTimeAlarm(it) }
    }

    fun triggerTestAlarmOrSermon(
        dailyOverride: DailyModeSettings? = null,
        sermonOverride: SermonModeSettings? = null,
    ) {
        ioScope.launch {
            val active = taskDao.getActive()
            val snap = furnitureLousa.state.value
            val metaMap = furnitureLousa.allMetadataByTaskId()
            alarmEngine.triggerTestAlarmOrSermon(
                tasks = active,
                metadataById = metaMap,
                dailyMode = dailyOverride ?: snap.dailyMode,
                sermonMode = sermonOverride ?: snap.sermonMode,
            )
        }
    }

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
        // Cancela alarme pendente ao excluir tarefa
        furnitureLousa.getMetadataForTask(taskId)?.let { meta ->
            alarmEngine.scheduleDateTimeAlarm(meta.copy(isCompleted = true))
        }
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
        if (alarmEngine.hasAwaitingBacktimeAnswer()) {
            _isAssistantBusy.value = true
            return try {
                submitBacktimeAnswer(clean)
            } finally {
                _isAssistantBusy.value = false
            }
        }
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
                .takeLast(14)
                .map { ChatHistoryTurn(it.role, it.content) }
            val prefs = preferencesStore.current()
            val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())

            val lousaSnap = furnitureLousa.state.value
            val result = apiClient.requestTaskBoardAssistant(
                userText = clean,
                currentTasks = tasks,
                history = history,
                responseLanguageName = langName,
                taskMetadata = furnitureLousa.allMetadataByTaskId(),
                dailyMode = lousaSnap.dailyMode,
                sermonMode = lousaSnap.sermonMode,
            )

            val summaries = mutableListOf<String>()
            var finalReply = result.reply
            for (action in result.actions) {
                val (summary, overrideReply) = executeAction(action)
                summary?.let { summaries.add(it) }
                if (!overrideReply.isNullOrBlank()) {
                    finalReply = overrideReply
                }
            }

            val assistantMsg = TaskChatMessage(
                id = UUID.randomUUID().toString(),
                role = "assistant",
                content = finalReply,
                actionSummary = summaries.joinToString(" · "),
            )
            _chatMessages.update { it + assistantMsg }
            return finalReply
        } finally {
            _isAssistantBusy.value = false
        }
    }

    private suspend fun executeAction(action: TaskAssistantAction): Pair<String?, String?> {
        return when (action.type) {
            "create" -> {
                val title = action.title?.trim().orEmpty()
                if (title.isEmpty()) return null to null
                val desc = action.description?.trim().orEmpty().ifEmpty { action.notes.orEmpty() }
                val created = createTask(
                    title = title,
                    notes = desc,
                    priority = TaskPriority.fromName(action.priority),
                    dueDateIso = action.dueDateIso,
                )
                val reqs = action.requirements
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.map { text -> com.example.lousa.model.TaskRequirement(id = UUID.randomUUID().toString(), text = text) }
                val schedType = action.scheduleType?.let { TaskScheduleType.fromRaw(it) }
                val expiresIso = action.expiresAtDateIso?.trim()?.takeIf { it.isNotEmpty() } ?: action.dueDateIso
                val alarmCfg = buildAlarmFromAction(action, base = TaskAlarmConfig(), fallbackDateIso = action.dueDateIso)
                if (desc.isNotEmpty() || !reqs.isNullOrEmpty() || schedType != null || expiresIso != null || alarmCfg != null) {
                    furnitureLousa.applyRichTaskDetails(
                        taskId = created.id,
                        title = created.title,
                        description = desc,
                        requirements = reqs ?: emptyList(),
                        expiresAtDateIso = expiresIso,
                        updateExpiresAt = expiresIso != null,
                        scheduleType = schedType,
                        alarm = alarmCfg,
                    )
                    rescheduleAlarmForTask(created.id)
                }
                val modeTag = if (action.mode == "complete") " (completo)" else ""
                "Criada$modeTag: ${created.title}" to null
            }
            "complete", "uncomplete" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                val done = action.type == "complete"
                if (done) {
                    furnitureLousa.markCompleted(target.id)
                } else {
                    furnitureLousa.markNotCompleted(target.id)
                }
                rescheduleAlarmForTask(target.id)
                (if (done) "Concluída: ${target.title}" else "Reaberta: ${target.title}") to null
            }
            "start" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                var guidanceReply: String? = null
                val latch = kotlinx.coroutines.CompletableDeferred<String>()
                furnitureLousa.startTask(target.id) { g ->
                    if (!latch.isCompleted) latch.complete(g)
                }
                guidanceReply = kotlinx.coroutines.withTimeoutOrNull(8_000L) { latch.await() }
                "Iniciada: ${target.title}" to guidanceReply
            }
            "stop" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                furnitureLousa.stopTask(target.id)
                "Pausada: ${target.title}" to null
            }
            "reset" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                furnitureLousa.resetTask(target.id)
                "Reiniciada: ${target.title}" to null
            }
            "inspect" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                "Consulta: ${target.title}" to null
            }
            "update" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                val effectiveNotes = action.description ?: action.notes
                val updated = updateTask(
                    taskId = target.id,
                    title = action.newTitle,
                    notes = effectiveNotes,
                    priority = action.priority?.let { TaskPriority.fromName(it) },
                    dueDateIso = action.dueDateIso,
                ) ?: return null to null
                val existingMeta = furnitureLousa.getMetadataForTask(updated.id)
                val reqs = action.requirements
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.map { text -> com.example.lousa.model.TaskRequirement(id = UUID.randomUUID().toString(), text = text) }
                val schedType = action.scheduleType?.let { TaskScheduleType.fromRaw(it) }
                val expiresIso = action.expiresAtDateIso?.trim()?.takeIf { it.isNotEmpty() }
                val alarmCfg = buildAlarmFromAction(
                    action = action,
                    base = existingMeta?.alarm ?: TaskAlarmConfig(),
                    fallbackDateIso = action.dueDateIso ?: updated.dueDateIso,
                )
                if (effectiveNotes != null || reqs != null || action.newTitle != null || schedType != null || expiresIso != null || alarmCfg != null) {
                    furnitureLousa.applyRichTaskDetails(
                        taskId = updated.id,
                        title = updated.title,
                        description = effectiveNotes,
                        requirements = reqs,
                        expiresAtDateIso = expiresIso,
                        updateExpiresAt = expiresIso != null,
                        scheduleType = schedType,
                        alarm = alarmCfg,
                    )
                    rescheduleAlarmForTask(updated.id)
                }
                "Editada: ${updated.title}" to null
            }
            "delete" -> {
                val target = resolveTask(action.taskId, action.title) ?: return null to null
                deleteTask(target.id)
                "Excluída: ${target.title}" to null
            }
            "daily_mode" -> {
                val cur = furnitureLousa.state.value.dailyMode
                val next = cur.copy(
                    enabled = action.enabled ?: cur.enabled,
                    tasksPerDay = action.count?.coerceIn(1, 20) ?: cur.tasksPerDay,
                    allowFixedOnOtherDays = action.allowFixedOnOtherDays ?: cur.allowFixedOnOtherDays,
                    idleAlarmEnabled = action.idleMinutes?.let { true } ?: cur.idleAlarmEnabled,
                    idleAlarmMinutes = action.idleMinutes?.coerceIn(1, 720) ?: cur.idleAlarmMinutes,
                    idlePlaySound = action.playSound ?: cur.idlePlaySound,
                    idleVoiceAi = action.voiceAi ?: cur.idleVoiceAi,
                    idleNotifyPhone = action.notifyPhone ?: cur.idleNotifyPhone,
                )
                furnitureLousa.updateDailyMode(next)
                val status = if (next.enabled) "ativado (${next.tasksPerDay}/dia)" else "desativado"
                "Modo Diário $status" to null
            }
            "set_daily_count" -> {
                val count = action.count?.coerceIn(1, 20) ?: return null to null
                val cur = furnitureLousa.state.value.dailyMode
                furnitureLousa.updateDailyMode(cur.copy(tasksPerDay = count))
                "Tasks/dia: $count" to null
            }
            "configure_alarm" -> {
                val target = if (!action.taskId.isNullOrBlank() || !action.title.isNullOrBlank()) {
                    resolveTask(action.taskId, action.title)
                } else {
                    null
                }
                if (target != null) {
                    val existingMeta = furnitureLousa.getMetadataForTask(target.id)
                    val baseAlarm = existingMeta?.alarm ?: TaskAlarmConfig()
                    val nextAlarm = buildAlarmFromAction(
                        action = action,
                        base = baseAlarm,
                        fallbackDateIso = action.alarmDate ?: action.dueDateIso ?: target.dueDateIso,
                        forceEnable = true,
                    ) ?: baseAlarm
                    furnitureLousa.applyRichTaskDetails(
                        taskId = target.id,
                        title = target.title,
                        description = null,
                        requirements = null,
                        alarm = nextAlarm,
                    )
                    rescheduleAlarmForTask(target.id)
                    "Alarme configurado: ${target.title}" to null
                } else {
                    val cur = furnitureLousa.state.value.dailyMode
                    val nextDaily = cur.copy(
                        idleAlarmEnabled = action.enabled ?: true,
                        idleAlarmMinutes = action.idleMinutes?.coerceIn(1, 720) ?: cur.idleAlarmMinutes,
                        idlePlaySound = action.playSound ?: cur.idlePlaySound,
                        idleVoiceAi = action.voiceAi ?: cur.idleVoiceAi,
                        idleNotifyPhone = action.notifyPhone ?: cur.idleNotifyPhone,
                    )
                    furnitureLousa.updateDailyMode(nextDaily)
                    "Alarme ocioso (Diário): ${if (nextDaily.idleAlarmEnabled) "${nextDaily.idleAlarmMinutes}m" else "OFF"}" to null
                }
            }
            "configure_sermon" -> {
                val cur = furnitureLousa.state.value.sermonMode
                val next = cur.copy(
                    enabled = action.enabled ?: cur.enabled,
                    checkSchedule = action.checkSchedule ?: cur.checkSchedule,
                    checkOnePending = action.checkOnePending ?: cur.checkOnePending,
                    listTop5Pending = action.listTop5Pending ?: cur.listTop5Pending,
                    giveSermon = action.giveSermon ?: cur.giveSermon,
                )
                furnitureLousa.updateSermonMode(next)
                val tag = if (next.enabled) {
                    if (next.giveSermon) "ON + Dar sermão" else "ON"
                } else {
                    "OFF"
                }
                "Modo Sermão: $tag" to null
            }
            "add_note" -> {
                val text = (action.noteText ?: action.title ?: action.notes).orEmpty().trim()
                if (text.isEmpty()) return null to null
                addStickyNote(text)
                "Nota na lousa" to null
            }
            else -> null to null
        }
    }

    private fun buildAlarmFromAction(
        action: TaskAssistantAction,
        base: TaskAlarmConfig,
        fallbackDateIso: String?,
        forceEnable: Boolean = false,
    ): TaskAlarmConfig? {
        val hasAny = action.alarmTime != null ||
            action.alarmDate != null ||
            action.idleMinutes != null ||
            action.playSound != null ||
            action.voiceAi != null ||
            action.notifyPhone != null ||
            (forceEnable && action.enabled != null)
        if (!hasAny) return null
        val timeText = action.alarmTime?.trim()?.takeIf { it.isNotEmpty() } ?: base.scheduledTimeText
        val dateText = action.alarmDate?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackDateIso
        val parsedMs = if (timeText.isNotEmpty()) parseScheduledEpochMs(dateText, timeText) else base.scheduledAtMs
        val enableDateTime = when {
            action.alarmTime != null || action.alarmDate != null -> action.enabled ?: true
            else -> base.dateTimeEnabled
        }
        val enableIdle = when {
            action.idleMinutes != null -> action.enabled ?: true
            forceEnable && action.alarmTime == null && action.alarmDate == null -> action.enabled ?: base.idleEnabled
            else -> base.idleEnabled
        }
        return base.copy(
            dateTimeEnabled = enableDateTime,
            scheduledTimeText = timeText,
            scheduledAtMs = parsedMs,
            idleEnabled = enableIdle,
            idleThresholdMinutes = action.idleMinutes?.coerceIn(1, 720) ?: base.idleThresholdMinutes,
            playSound = action.playSound ?: base.playSound,
            voiceAi = action.voiceAi ?: base.voiceAi,
            notifyPhone = action.notifyPhone ?: base.notifyPhone,
            lastDateTimeFiredAtMs = if (parsedMs != base.scheduledAtMs) null else base.lastDateTimeFiredAtMs,
        )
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
