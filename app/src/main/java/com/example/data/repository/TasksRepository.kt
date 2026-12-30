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
import com.example.data.model.VoiceTurnMetrics
import com.example.data.model.VoiceTurnRoute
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
import com.example.lousa.data.DurationFollowUpStage
import com.example.lousa.data.SmartAlarmSession
import com.example.lousa.data.SmartAlarmStage
import com.example.lousa.data.TaskAlarmBanner
import com.example.lousa.data.TaskAlarmSermonEngine
import com.example.lousa.data.TaskDurationFollowUp
import com.example.lousa.data.buildDeterministicSteps
import com.example.lousa.data.buildGuidedFallbackMessage
import com.example.lousa.data.buildStepsFromLabels
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.CalendarScheduleEngine
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.RecurrenceType
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.SmartAlarmSettings
import com.example.lousa.model.TaskAlarmConfig
import com.example.lousa.model.TaskLinkRule
import com.example.lousa.model.TaskLinkTrigger
import com.example.lousa.model.TaskRecurrenceRule
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.WeekScheduleProposal
import com.example.lousa.model.formatClockTimeOrDate
import com.example.lousa.model.formatLinkTriggerLabel
import com.example.lousa.model.formatShortNegativeIdle
import com.example.lousa.model.normalizeTimeHHmm
import com.example.lousa.model.parseRecurrencePhrase
import com.example.lousa.model.parseScheduledEpochMs
import com.example.lousa.model.todayIsoDate
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    @Volatile
    private var lastFocusedTaskId: String? = null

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
                heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                heavySwearLevel = prefs.heavySwearLevel,
                blockProfanity = prefs.adminFilterConfig.blockProfanityTerms,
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
                heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                heavySwearLevel = prefs.heavySwearLevel,
                blockProfanity = prefs.adminFilterConfig.blockProfanityTerms,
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
                furnitureLousa.getMetadataForTask(taskId)?.let {
                    alarmEngine.scheduleDateTimeAlarm(it, furnitureLousa.state.value.smartAlarm)
                }
            },
            onBacktimeSettingsChanged = { next ->
                alarmEngine.scheduleBacktimeAlarm(next)
            },
            onTaskLinkEvent = { sourceTaskId, sourceTitle, trigger, nowMs ->
                ioScope.launch {
                    fireMatchingTaskLinks(
                        sourceTaskId = sourceTaskId,
                        sourceTitle = sourceTitle,
                        trigger = trigger,
                        nowMs = nowMs,
                    )
                }
            },
        )

    init {
        alarmEngine.registerSmartAlarmCallbacks(
            onChatMessage = { msg, summary ->
                _chatMessages.update {
                    it + TaskChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = msg,
                        actionSummary = summary,
                    )
                }
            },
            onAutoGenerateSteps = { session ->
                ioScope.launch {
                    val isTest = session.taskId == "test_smart_alarm"
                    val meta = furnitureLousa.getMetadataForTask(session.taskId)
                    if (!isTest && !alarmEngine.isTaskStartedOrPaused(meta)) {
                        return@launch
                    }
                    generateAndStartCheckPlan(
                        session,
                        stepCount = session.defaultCheckSteps,
                        emitVoice = session.voiceAi,
                        reasonPrefix = "Como você ficou em silêncio, já organizei automaticamente",
                    )
                }
            },
        )
        TaskAlarmSermonEngine.liveTaskAlarmHandler = { taskId ->
            ioScope.launch {
                val active = taskDao.getActive()
                val task = active.firstOrNull { it.id == taskId } ?: return@launch
                val snap = furnitureLousa.state.value
                val meta = furnitureLousa.getMetadataForTask(taskId)
                val scheduledAt = meta?.alarm?.scheduledAtMs
                val lastFired = meta?.alarm?.lastDateTimeFiredAtMs
                val alreadyFired = scheduledAt != null && lastFired != null && lastFired >= scheduledAt
                if (alreadyFired) return@launch
                val now = System.currentTimeMillis()
                if (!alarmEngine.tryClaimDateTimeAlarmFire(taskId, scheduledAt ?: now)) return@launch
                furnitureLousa.markTaskDateTimeAlarmFired(taskId, now)
                alarmEngine.startSmartAlarm(
                    task = task,
                    meta = meta,
                    allTasks = active,
                    smartSettings = snap.smartAlarm,
                    nowMs = now,
                )
            }
        }
        TaskAlarmSermonEngine.liveSmartAlarmDismissHandler = { taskId ->
            val currentSession = alarmEngine.smartAlarmSession.value
            if (taskId.isEmpty() || currentSession?.taskId == taskId) {
                alarmEngine.dismissSmartAlarm()
            } else {
                alarmEngine.stopNotificationOnly()
            }
        }
        TaskAlarmSermonEngine.liveBacktimeTriggerHandler = {
            ioScope.launch {
                val active = taskDao.getActive()
                val snap = furnitureLousa.state.value
                if (!snap.backtime.enabled) return@launch
                alarmEngine.triggerBacktimeNow(
                    tasks = active,
                    metadataById = furnitureLousa.allMetadataByTaskId(),
                    dailyMode = snap.dailyMode,
                    backtime = snap.backtime,
                    onMarkFired = { firedAt, nextIdx ->
                        furnitureLousa.markBacktimeFired(firedAt, nextIdx)
                    },
                )
            }
        }
        ioScope.launch {
            tasksFlow.collect { list ->
                furnitureLousa.syncTasks(list)
            }
        }
        ioScope.launch {
            // Pequeno atraso inicial para aguardar carregamento da lousa
            delay(3_000L)
            runCatching {
                alarmEngine.scheduleBacktimeAlarm(furnitureLousa.state.value.backtime)
            }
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
                        smartAlarm = snapshot.smartAlarm,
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
                    alarmEngine.evaluateDueDurationAlerts(
                        tasks = active,
                        metadataById = metaMap,
                        onMarkFired = { id, startedAt ->
                            furnitureLousa.markDurationAlertFired(id, startedAt)
                        },
                        onEmitAssistantMessage = { msg ->
                            _chatMessages.update {
                                it + TaskChatMessage(
                                    id = UUID.randomUUID().toString(),
                                    role = "assistant",
                                    content = msg,
                                    actionSummary = "Tempo da tarefa",
                                )
                            }
                        },
                    )
                    alarmEngine.evaluateActiveCheckSession(
                        channel = snapshot.smartAlarm.checkModeChannel,
                        tasks = active,
                        metadataById = metaMap,
                        smartAlarm = snapshot.smartAlarm,
                        onEmitChat = { msg, summary ->
                            _chatMessages.update {
                                it + TaskChatMessage(
                                    id = UUID.randomUUID().toString(),
                                    role = "assistant",
                                    content = msg,
                                    actionSummary = summary,
                                )
                            }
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
                    evaluateTimeBasedTaskLinks(
                        tasks = active,
                        metadataById = metaMap,
                        nowMs = System.currentTimeMillis(),
                    )
                    furnitureLousa.checkActiveDailyPackExpiration(System.currentTimeMillis())
                }
                delay(5_000L)
            }
        }
    }

    private suspend fun fireMatchingTaskLinks(
        sourceTaskId: String,
        sourceTitle: String,
        trigger: TaskLinkTrigger,
        nowMs: Long,
    ) {
        val meta = furnitureLousa.getMetadataForTask(sourceTaskId) ?: return
        if (!meta.linkingEnabled || meta.links.isEmpty()) return
        val activeById = taskDao.getActive().associateBy { it.id }
        val matching = meta.links.filter { rule ->
            rule.trigger == trigger &&
                rule.targetTaskId.isNotBlank() &&
                rule.targetTaskId != sourceTaskId &&
                (rule.lastFiredAtMs == null || (nowMs - rule.lastFiredAtMs) > 3_000L)
        }
        for (rule in matching) {
            val targetTask = activeById[rule.targetTaskId] ?: continue
            triggerSingleLinkRule(
                sourceTaskId = sourceTaskId,
                sourceTitle = sourceTitle.ifBlank { meta.title },
                targetTask = targetTask,
                rule = rule,
                nowMs = nowMs,
            )
        }
    }

    private suspend fun evaluateTimeBasedTaskLinks(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        nowMs: Long,
    ) {
        val activeById = tasks.filter { !it.isDeleted }.associateBy { it.id }
        for (sourceTask in tasks) {
            if (sourceTask.isDeleted) continue
            val meta = metadataById[sourceTask.id] ?: continue
            if (!meta.linkingEnabled || meta.links.isEmpty()) continue
            for (rule in meta.links) {
                if (rule.targetTaskId.isBlank() || rule.targetTaskId == sourceTask.id) continue
                val targetTask = activeById[rule.targetTaskId] ?: continue
                val shouldFire = when (rule.trigger) {
                    TaskLinkTrigger.ON_DEADLINE_END -> {
                        val dl = meta.deadlineAtMs
                        dl != null && !sourceTask.isCompleted && nowMs >= dl &&
                            (rule.lastFiredAtMs == null || rule.lastFiredAtMs < dl)
                    }
                    TaskLinkTrigger.ON_DURATION_END -> {
                        val started = meta.runningStartedAtMs
                        val durMs = meta.durationMinutes.toLong() * 60_000L
                        meta.isTimerRunning && meta.durationMinutes > 0 && started != null &&
                            meta.currentElapsedMs(nowMs) >= durMs &&
                            (rule.lastFiredAtMs == null || rule.lastFiredAtMs < started)
                    }
                    TaskLinkTrigger.AFTER_START_DELAY -> {
                        val lastStart = meta.lastStartedAtMs
                        val delayMs = rule.delayMinutes.coerceAtLeast(1).toLong() * 60_000L
                        lastStart != null && rule.delayMinutes > 0 &&
                            nowMs >= lastStart + delayMs &&
                            (rule.lastFiredAtMs == null || rule.lastFiredAtMs < lastStart)
                    }
                    else -> false
                }
                if (shouldFire) {
                    triggerSingleLinkRule(
                        sourceTaskId = sourceTask.id,
                        sourceTitle = sourceTask.title,
                        targetTask = targetTask,
                        rule = rule,
                        nowMs = nowMs,
                    )
                }
            }
        }
    }

    private suspend fun triggerSingleLinkRule(
        sourceTaskId: String,
        sourceTitle: String,
        targetTask: TaskItemEntity,
        rule: TaskLinkRule,
        nowMs: Long,
    ) {
        furnitureLousa.markLinkRuleFired(sourceTaskId, rule.id, nowMs)
        if (targetTask.isCompleted) {
            furnitureLousa.markNotCompleted(targetTask.id, nowMs)
        }
        furnitureLousa.setLastTriggeredBy(targetTask.id, sourceTitle)
        val triggerTxt = formatLinkTriggerLabel(rule.trigger, rule.delayMinutes)
        val actionTxt = if (rule.autoStart) "e iniciou" else "como pendente"
        val message = "Linkagem: \"$sourceTitle\" ($triggerTxt) disparou \"${targetTask.title}\" $actionTxt."
        _chatMessages.update {
            it + TaskChatMessage(
                id = UUID.randomUUID().toString(),
                role = "assistant",
                content = message,
                actionSummary = "Linkagem",
            )
        }
        if (rule.autoStart) {
            furnitureLousa.startTask(targetTask.id)
        }
        alarmEngine.emitSpeech("Linkagem disparada: $sourceTitle acionou a tarefa ${targetTask.title}.")
    }

    suspend fun createSubtask(
        parentTaskId: String,
        title: String,
        categoryId: String? = null,
        subcategoryId: String? = null,
    ): TaskItemEntity? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        val parentMeta = furnitureLousa.getMetadataForTask(parentTaskId)
        val resolvedCat = categoryId ?: parentMeta?.categoryId
        val resolvedSub = subcategoryId ?: parentMeta?.subcategoryId
        val created = createTask(title = clean, priority = TaskPriority.MEDIUM)
        furnitureLousa.applyRichTaskDetails(
            taskId = created.id,
            title = created.title,
            description = "",
            requirements = emptyList(),
            categoryId = resolvedCat,
            updateCategory = resolvedCat != null,
            subcategoryId = resolvedSub,
            updateSubcategory = resolvedSub != null,
            parentTaskId = parentTaskId,
            updateParentTask = true,
        )
        return created
    }

    fun triggerTestSmartAlarm(override: SmartAlarmSettings? = null) {
        ioScope.launch {
            val active = taskDao.getActive().filter { !it.isDeleted && !it.isCompleted }
            val snap = furnitureLousa.state.value
            val metaMap = furnitureLousa.allMetadataByTaskId()
            val focus = active.firstOrNull() ?: TaskItemEntity(
                id = "test_smart_alarm",
                title = "Tomar banho",
                notes = "Teste do alarme inteligente",
                isCompleted = false,
                priority = TaskPriority.HIGH.name,
                dueDateIso = null,
                pendingSync = false,
                isDeleted = false,
                createdAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis(),
            )
            alarmEngine.startSmartAlarm(
                task = focus,
                meta = metaMap[focus.id],
                allTasks = active,
                smartSettings = override ?: snap.smartAlarm,
            )
        }
    }

    fun completeCurrentCheckStep() {
        val channel = furnitureLousa.state.value.smartAlarm.checkModeChannel
        alarmEngine.completeCurrentCheckStep(channel = channel) { msg, summary ->
            _chatMessages.update {
                it + TaskChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = msg,
                    actionSummary = summary,
                )
            }
        }
    }

    fun dismissCheckSession() {
        alarmEngine.dismissCheckSession()
    }

    suspend fun submitSmartAlarmReply(text: String, emitVoice: Boolean = true): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val reply = handleSmartAlarmInput(clean, emitVoice = emitVoice)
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
                    actionSummary = "Alarme Inteligente",
                )
            }
        }
        return reply
    }

    private suspend fun generateAndStartCheckPlan(
        session: SmartAlarmSession,
        stepCount: Int,
        emitVoice: Boolean,
        reasonPrefix: String,
        appendToChat: Boolean = true,
    ): String {
        val count = stepCount.coerceIn(2, 10)
        val prefs = preferencesStore.current()
        val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())
        val aiLabels = kotlinx.coroutines.withTimeoutOrNull(7_000L) {
            apiClient.generateTaskStepsWithAi(
                taskTitle = session.taskTitle,
                taskDescription = session.taskDescription,
                totalMinutes = session.estimatedMinutes,
                stepCount = count,
                responseLanguageName = langName,
            )
        }.orEmpty()
        val steps = if (aiLabels.size >= 2) {
            buildStepsFromLabels(aiLabels, session.estimatedMinutes)
        } else {
            buildDeterministicSteps(session.taskTitle, session.estimatedMinutes, count)
        }
        alarmEngine.dismissSmartAlarm()
        if (session.checkModeEnabled) {
            alarmEngine.startCheckSession(
                taskId = session.taskId,
                taskTitle = session.taskTitle,
                steps = steps,
            )
        }
        val summary = steps.mapIndexed { i, s -> "${i + 1}. ${s.label}" }.joinToString(" | ")
        val msg = "$reasonPrefix \"${session.taskTitle}\" em ${steps.size} etapas (${session.estimatedMinutes} min no total): $summary. " +
            if (session.checkModeEnabled) "O Modo Check está ativo e vou te acompanhar no tempo de cada etapa!" else "Bom foco!"
        if (emitVoice) alarmEngine.emitSpeech(msg)
        if (appendToChat) {
            _chatMessages.update {
                it + TaskChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = msg,
                    actionSummary = "Plano ${steps.size} etapas",
                )
            }
        }
        return msg
    }

    private suspend fun handleSmartAlarmInput(clean: String, emitVoice: Boolean): String {
        val cur = alarmEngine.smartAlarmSession.value ?: return ""
        val lower = clean.lowercase().trim()

        // 1. Ganhou atenção! Cancela som/repetição de som e notificação imediatamente.
        alarmEngine.cancelAlertRepeatsOnly()

        // 2. Comandos de saída imediata
        val immediateExit = listOf("parar", "muda de assunto", "mudar de assunto", "encerrar", "chega", "cancela", "cancelar", "sair desse assunto", "para com isso").any { it in lower } ||
            lower in setOf("para", "sair", "stop")
        if (immediateExit) {
            alarmEngine.dismissSmartAlarm()
            val msg = "Certo, encerrei o alerta de \"${cur.taskTitle}\" e voltei ao normal. Como posso te ajudar agora?"
            if (emitVoice) alarmEngine.emitSpeech(msg)
            return msg
        }

        // 3. Confirmação de saída ("já entendi")
        if (cur.stage == SmartAlarmStage.CONFIRM_EXIT) {
            val confirmsExit = listOf("sim", "quero", "pode", "isso", "ok", "tá bom", "ta bom", "parar").any { it in lower }
            val deniesExit = listOf("não", "nao", "continua", "seguir", "fala mais").any { it in lower }
            return if (confirmsExit && !deniesExit) {
                alarmEngine.dismissSmartAlarm()
                val msg = "Perfeito, parei por aqui. Bom andamento com \"${cur.taskTitle}\"!"
                if (emitVoice) alarmEngine.emitSpeech(msg)
                msg
            } else {
                val updated = cur.copy(stage = SmartAlarmStage.GUIDED_CONVERSATION, lastUpdatedAtMs = System.currentTimeMillis())
                alarmEngine.updateSmartAlarmSession(updated)
                val msg = buildGuidedFallbackMessage(updated, updated.conversationTurn + 1)
                alarmEngine.scheduleSmartAlarmSilenceTimer(updated.id, updated.voiceIntervalSeconds)
                if (emitVoice) alarmEngine.emitSpeech(msg)
                msg
            }
        }

        // 4. Aguardando decisão de dividir em N passos (quando tarefa não tem requisitos)
        if (cur.stage == SmartAlarmStage.WAITING_STEPS_DECISION) {
            val denies = lower in setOf("não", "nao", "deixa", "sem passos") || "não quero" in lower || "nao quero" in lower
            if (denies) {
                alarmEngine.dismissSmartAlarm()
                val msg = "Tudo bem! A tarefa \"${cur.taskTitle}\" já está rodando sem divisão em etapas. Bom foco!"
                if (emitVoice) alarmEngine.emitSpeech(msg)
                return msg
            }
            val parsedCount = Regex("""\b([2-9]|10)\b""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: cur.defaultCheckSteps
            return generateAndStartCheckPlan(
                session = cur,
                stepCount = parsedCount,
                emitVoice = emitVoice,
                reasonPrefix = "Perfeito, organizei",
                appendToChat = false,
            )
        }

        // 5. Usuário disse "já entendi" -> pede confirmação para encerrar
        if (listOf("já entendi", "ja entendi", "entendi").any { it in lower }) {
            val updated = cur.copy(stage = SmartAlarmStage.CONFIRM_EXIT, lastUpdatedAtMs = System.currentTimeMillis())
            alarmEngine.updateSmartAlarmSession(updated)
            val msg = "Que bom! Você quer parar por aqui e voltar ao normal?"
            alarmEngine.scheduleSmartAlarmSilenceTimer(updated.id, updated.voiceIntervalSeconds)
            if (emitVoice) alarmEngine.emitSpeech(msg)
            return msg
        }

        // 6. Se já está na conversa guiada e usuário confirmou iniciar a tarefa
        if (cur.stage == SmartAlarmStage.GUIDED_CONVERSATION) {
            val lowerTrim = lower.trim()
            val explicitPhrases = listOf(
                "pode iniciar",
                "iniciar tarefa",
                "iniciar agora",
                "começar tarefa",
                "comecar tarefa",
                "começar agora",
                "comecar agora",
                "bora começar",
                "bora comecar",
                "vamos iniciar",
                "vamos começar",
                "vamos comecar",
                "pode começar",
                "pode comecar",
            )
            val aiJustAskedToStart = cur.lastSpokenMessage.lowercase().let { last ->
                "iniciar" in last || "começar" in last || "comecar" in last
            }
            val wantsStart = explicitPhrases.any { it in lower } ||
                lowerTrim in setOf("iniciar", "começar", "comecar") ||
                (aiJustAskedToStart && lowerTrim in setOf("sim", "s", "sim pode", "pode sim"))
            if (wantsStart) {
                if (cur.taskId != "test_smart_alarm") {
                    furnitureLousa.startTask(cur.taskId) {}
                }
                if (cur.requirements.isNotEmpty()) {
                    val steps = buildStepsFromLabels(cur.requirements, cur.estimatedMinutes)
                    alarmEngine.dismissSmartAlarm()
                    if (cur.checkModeEnabled && steps.isNotEmpty()) {
                        alarmEngine.startCheckSession(cur.taskId, cur.taskTitle, steps)
                    }
                    val reqList = cur.requirements.mapIndexed { i, r -> "${i + 1}. $r" }.joinToString(" | ")
                    val msg = "Iniciei \"${cur.taskTitle}\"! Vou usar seus requisitos como etapas: $reqList. " +
                        if (cur.checkModeEnabled) "Modo Check ativado para acompanhar cada etapa!" else "Bom foco!"
                    if (emitVoice) alarmEngine.emitSpeech(msg)
                    return msg
                } else {
                    val n = cur.defaultCheckSteps.coerceIn(2, 10)
                    val updated = cur.copy(
                        stage = SmartAlarmStage.WAITING_STEPS_DECISION,
                        lastUpdatedAtMs = System.currentTimeMillis(),
                    )
                    alarmEngine.updateSmartAlarmSession(updated)
                    val msg = "Iniciei \"${cur.taskTitle}\"! Ela não tem requisitos cadastrados. Quer que eu organize em $n passos (tempo estimado ${cur.estimatedMinutes} min)? Se preferir não responder agora, eu organizo automaticamente."
                    alarmEngine.scheduleSmartAlarmSilenceTimer(updated.id, updated.voiceIntervalSeconds)
                    if (emitVoice) alarmEngine.emitSpeech(msg)
                    return msg
                }
            }
        }

        // 7. Ganha atenção (CALLING_ATTENTION -> GUIDED_CONVERSATION) ou continua conversa guiada
        val nextTurn = if (cur.stage == SmartAlarmStage.CALLING_ATTENTION) 0 else cur.conversationTurn + 1
        val guidedSession = cur.copy(
            stage = SmartAlarmStage.GUIDED_CONVERSATION,
            conversationTurn = nextTurn,
            silentConversationNudges = 0,
            lastUpdatedAtMs = System.currentTimeMillis(),
        )
        alarmEngine.updateSmartAlarmSession(guidedSession)
        val prefs = preferencesStore.current()
        val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())
        val reply = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
            apiClient.requestSmartAlarmConversationReply(
                session = guidedSession,
                userText = clean,
                responseLanguageName = langName,
                heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                heavySwearLevel = prefs.heavySwearLevel,
                blockProfanity = prefs.adminFilterConfig.blockProfanityTerms,
            )
        }?.takeIf { it.isNotBlank() } ?: buildGuidedFallbackMessage(guidedSession, nextTurn)

        val updatedAfter = guidedSession.copy(
            lastSpokenMessage = reply,
            lastUpdatedAtMs = System.currentTimeMillis(),
        )
        alarmEngine.updateSmartAlarmSession(updatedAfter)
        alarmEngine.scheduleSmartAlarmSilenceTimer(updatedAfter.id, updatedAfter.voiceIntervalSeconds)
        if (emitVoice) alarmEngine.emitSpeech(reply)
        return reply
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
        val smart = furnitureLousa.state.value.smartAlarm
        furnitureLousa.getMetadataForTask(taskId)?.let { alarmEngine.scheduleDateTimeAlarm(it, smart) }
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

    fun toggleTaskAlarm(taskId: String, dateIso: String?) {
        furnitureLousa.toggleTaskAlarm(taskId, dateIso)
        rescheduleAlarmForTask(taskId)
    }

    private val _pendingWeekProposal = MutableStateFlow<WeekScheduleProposal?>(null)
    val pendingWeekProposal: StateFlow<WeekScheduleProposal?> = _pendingWeekProposal.asStateFlow()

    suspend fun proposeWeekSchedule(): WeekScheduleProposal {
        val active = taskDao.getActive()
        val metaMap = furnitureLousa.allMetadataByTaskId()
        val proposal = CalendarScheduleEngine.buildWeekScheduleProposal(
            tasks = active,
            metadataById = metaMap,
            startDateIso = todayIsoDate(),
            nowMs = System.currentTimeMillis(),
        )
        _pendingWeekProposal.value = if (proposal.slots.isNotEmpty()) proposal else null
        return proposal
    }

    suspend fun confirmPendingWeekSchedule(): String {
        val proposal = _pendingWeekProposal.value ?: return "Não há proposta de agendamento pendente."
        var applied = 0
        var skippedFixed = 0
        for (slot in proposal.slots) {
            val meta = furnitureLousa.getMetadataForTask(slot.taskId)
            if (meta?.scheduleType == TaskScheduleType.FIXED) {
                skippedFixed++
                continue
            }
            val task = taskDao.getById(slot.taskId) ?: continue
            if (task.isDeleted || task.isCompleted) continue
            updateTask(
                taskId = slot.taskId,
                dueDateIso = slot.dateIso,
            )
            furnitureLousa.applyRichTaskDetails(
                taskId = slot.taskId,
                title = task.title,
                description = null,
                requirements = null,
                expiresAtDateIso = slot.dateIso,
                updateExpiresAt = true,
                startTimeText = slot.startTimeText,
            )
            applied++
        }
        _pendingWeekProposal.value = null
        val msg = buildString {
            append("Pronto! Agendei $applied tarefa(s) no seu calendário")
            if (skippedFixed > 0) append(" (mantive $skippedFixed tarefa(s) fixa(s) sem alterar)")
            append(".")
        }
        _chatMessages.update {
            it + TaskChatMessage(
                id = UUID.randomUUID().toString(),
                role = "assistant",
                content = msg,
                actionSummary = "Calendário: $applied agendada(s)",
            )
        }
        return msg
    }

    fun dismissPendingWeekSchedule() {
        _pendingWeekProposal.value = null
    }

    private val _isAssistantBusy = MutableStateFlow(false)
    val isAssistantBusy: StateFlow<Boolean> = _isAssistantBusy.asStateFlow()

    private val _lastVoiceMetrics = MutableStateFlow<VoiceTurnMetrics?>(null)
    val lastVoiceMetrics: StateFlow<VoiceTurnMetrics?> = _lastVoiceMetrics.asStateFlow()

    fun updateLastVoiceMetrics(metrics: VoiceTurnMetrics) {
        _lastVoiceMetrics.value = metrics
    }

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
        if (_pendingWeekProposal.value != null) {
            val lower = clean.lowercase()
            val confirms = listOf("confirmar", "confirma", "pode agendar", "pode aplicar", "aplicar", "aceito", "manda ver").any { it in lower } ||
                lower in setOf("sim", "s", "ok", "pode", "beleza", "feito", "fechou")
            val cancels = listOf("cancelar", "cancela", "descartar", "não aplicar", "nao aplicar", "deixa pra lá", "deixa pra la").any { it in lower } ||
                lower in setOf("não", "nao", "n")
            if (confirms && !cancels) {
                _chatMessages.update { it + TaskChatMessage(UUID.randomUUID().toString(), "user", clean) }
                return confirmPendingWeekSchedule()
            }
            if (cancels) {
                dismissPendingWeekSchedule()
                val msg = "Certo, cancelei a proposta de agendamento semanal. Nenhuma tarefa foi alterada."
                _chatMessages.update {
                    it + TaskChatMessage(UUID.randomUUID().toString(), "user", clean) +
                        TaskChatMessage(UUID.randomUUID().toString(), "assistant", msg, actionSummary = "Proposta cancelada")
                }
                return msg
            }
        }
        if (alarmEngine.hasActiveSmartAlarm()) {
            _isAssistantBusy.value = true
            return try {
                submitSmartAlarmReply(clean, emitVoice = false)
            } finally {
                _isAssistantBusy.value = false
            }
        }
        if (alarmEngine.activeCheckSession.value != null) {
            val lower = clean.lowercase()
            if (listOf("encerrar check", "pausar check", "parar check", "cancelar check").any { it in lower }) {
                alarmEngine.dismissCheckSession()
                val msg = "Encerrei o acompanhamento do Modo Check."
                _chatMessages.update {
                    it + TaskChatMessage(UUID.randomUUID().toString(), "user", clean) +
                        TaskChatMessage(UUID.randomUUID().toString(), "assistant", msg, actionSummary = "Modo Check")
                }
                return msg
            }
            if (listOf("fiz", "feito", "próxima etapa", "proxima etapa", "etapa concluída", "etapa concluida", "terminei a etapa", "já fiz", "ja fiz").any { it in lower }) {
                val channel = furnitureLousa.state.value.smartAlarm.checkModeChannel
                val msg = alarmEngine.completeCurrentCheckStep(channel = channel) { _, _ -> }
                _chatMessages.update {
                    it + TaskChatMessage(UUID.randomUUID().toString(), "user", clean) +
                        TaskChatMessage(UUID.randomUUID().toString(), "assistant", msg, actionSummary = "Modo Check")
                }
                return msg
            }
        }
        if (alarmEngine.hasAwaitingBacktimeAnswer()) {
            _isAssistantBusy.value = true
            return try {
                submitBacktimeAnswer(clean)
            } finally {
                _isAssistantBusy.value = false
            }
        }
        if (alarmEngine.durationFollowUp.value != null) {
            _isAssistantBusy.value = true
            try {
                val handled = handleDurationFollowUpInput(clean)
                if (handled != null) {
                    _chatMessages.update {
                        it + TaskChatMessage(
                            id = UUID.randomUUID().toString(),
                            role = "user",
                            content = clean,
                        ) + TaskChatMessage(
                            id = UUID.randomUUID().toString(),
                            role = "assistant",
                            content = handled,
                            actionSummary = "Acompanhamento",
                        )
                    }
                    return handled
                }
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
            val taskMeta = furnitureLousa.allMetadataByTaskId()
            val focusedTaskContext = TaskContextResolver.buildFocusedTaskContext(lastFocusedTaskId, tasks, taskMeta)
            val result = apiClient.requestTaskBoardAssistant(
                userText = clean,
                currentTasks = tasks,
                history = history,
                responseLanguageName = langName,
                taskMetadata = taskMeta,
                dailyMode = lousaSnap.dailyMode,
                sermonMode = lousaSnap.sermonMode,
                backtime = lousaSnap.backtime,
                dailyPacks = lousaSnap.dailyPacks,
                activeDailyPackId = lousaSnap.activeDailyPackId,
                heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                heavySwearLevel = prefs.heavySwearLevel,
                blockProfanity = prefs.adminFilterConfig.blockProfanityTerms,
                focusedTaskContext = focusedTaskContext,
            )

            val summaries = mutableListOf<String>()
            val alarmConfirmations = mutableListOf<ScheduledAlarmConfirmation>()
            var finalReply = result.reply
            var createdAnyTask = false
            for (action in result.actions) {
                if (action.type == "create") createdAnyTask = true
                val (summary, overrideReply) = executeAction(action, alarmConfirmations)
                summary?.let { summaries.add(it) }
                if (!overrideReply.isNullOrBlank()) {
                    finalReply = overrideReply
                }
            }

            val confirmNowMs = System.currentTimeMillis()
            for (conf in alarmConfirmations) {
                val hhMm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(conf.scheduledAtMs))
                if (hhMm !in finalReply) {
                    val exactLabel = formatClockTimeOrDate(conf.scheduledAtMs, confirmNowMs)
                    val channels = buildList {
                        if (conf.alarm.playSound) add("som")
                        if (conf.alarm.voiceAi) add("voz da IA")
                        if (conf.alarm.notifyPhone) add("notificação")
                    }
                    val channelText = if (channels.isEmpty()) "apenas aviso" else channels.joinToString(", ")
                    val sentence = if (conf.relativeMinutes != null) {
                        "Configurei o alarme de \"${conf.taskTitle}\" para daqui a ${conf.relativeMinutes} minutos, às $exactLabel vai tocar ($channelText)."
                    } else {
                        "Configurei o alarme de \"${conf.taskTitle}\" para tocar às $exactLabel ($channelText)."
                    }
                    finalReply = "$finalReply $sentence".trim()
                }
            }

            if (createdAnyTask) {
                val lower = finalReply.lowercase()
                val alreadyAsksFollowUp = ("fazer" in lower && "agora" in lower) ||
                    ("registrar" in lower && "pendente" in lower)
                if (!alreadyAsksFollowUp) {
                    finalReply = "$finalReply Você quer fazer essa tarefa agora (posso iniciar ou definir um alarme para daqui a alguns minutos), apenas registrar ou ver quais tarefas estão mais pendentes?".trim()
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

    data class VoiceTurnResult(
        val reply: String,
        val route: VoiceTurnRoute,
        val aiFirstTokenMs: Long?,
        val jsonRetryTriggered: Boolean = false,
        val stopContinuousVoice: Boolean = false,
    )

    /**
     * Pipeline de voz de baixa latência:
     * 1. Interceptos ativos (proposta semanal, alarme inteligente, Modo Check, Backtime, duração).
     * 2. Roteador local conservador (apenas comandos inequívocos com tarefa única exata).
     * 3. Streaming SSE com contexto enxuto e emissão frase a frase via [onSentence].
     */
    suspend fun processVoiceTurnStreaming(
        userText: String,
        onFirstToken: () -> Unit = {},
        onSentence: (String) -> Unit = {},
    ): VoiceTurnResult {
        val clean = userText.trim()
        if (clean.isEmpty()) {
            return VoiceTurnResult("", VoiceTurnRoute.LOCAL_FAST_PATH, null)
        }

        // Interceptos prioritários já existentes (todos rápidos / locais quando aplicável)
        if (_pendingWeekProposal.value != null ||
            alarmEngine.hasActiveSmartAlarm() ||
            alarmEngine.activeCheckSession.value != null ||
            alarmEngine.hasAwaitingBacktimeAnswer() ||
            alarmEngine.durationFollowUp.value != null
        ) {
            val reply = processAssistantInput(clean)
            if (reply.isNotBlank()) onSentence(reply)
            return VoiceTurnResult(reply, VoiceTurnRoute.LOCAL_FAST_PATH, null)
        }

        val tasks = taskDao.getActive()
        val localCmd = LocalVoiceCommandRouter.tryMatch(clean, tasks)
        if (localCmd != null) {
            _isAssistantBusy.value = true
            return try {
                _chatMessages.update { it + TaskChatMessage(UUID.randomUUID().toString(), "user", clean) }
                val alarmConfirmations = mutableListOf<ScheduledAlarmConfirmation>()
                val (reply, summary, shouldStopVoice) = when (localCmd) {
                    LocalVoiceCommand.StopVoice -> Triple(
                        "Tudo bem, pausei a escuta de voz.",
                        "Voz encerrada",
                        true,
                    )
                    LocalVoiceCommand.StopAlarm -> {
                        alarmEngine.stopNotificationOnly()
                        alarmEngine.dismissSmartAlarm()
                        Triple("Alarme dispensado.", "Alarme parado", false)
                    }
                    LocalVoiceCommand.DisableHeavySwearMode -> {
                        preferencesStore.setHeavySwearMode(false)
                        Triple("Beleza, desativei o modo xingamento super pesado.", "Modo pesado desativado", false)
                    }
                    LocalVoiceCommand.CountPending -> {
                        val pendingCount = tasks.count { !it.isDeleted && !it.isCompleted }
                        val msg = when (pendingCount) {
                            0 -> "Você não tem nenhuma tarefa pendente agora."
                            1 -> "Você tem uma tarefa pendente agora."
                            else -> "Você tem $pendingCount tarefas pendentes agora."
                        }
                        Triple(msg, "Consulta local", false)
                    }
                    is LocalVoiceCommand.StartTask -> {
                        val (sum, _) = executeAction(
                            TaskAssistantAction(type = "start", taskId = localCmd.task.id, title = localCmd.task.title),
                            alarmConfirmations,
                        )
                        Triple("Iniciando ${localCmd.task.title}.", sum ?: "Iniciada", false)
                    }
                    is LocalVoiceCommand.PauseTask -> {
                        val (sum, _) = executeAction(
                            TaskAssistantAction(type = "stop", taskId = localCmd.task.id, title = localCmd.task.title),
                            alarmConfirmations,
                        )
                        Triple("Pausei ${localCmd.task.title}.", sum ?: "Pausada", false)
                    }
                    is LocalVoiceCommand.CompleteTask -> {
                        val (sum, _) = executeAction(
                            TaskAssistantAction(type = "complete", taskId = localCmd.task.id, title = localCmd.task.title),
                            alarmConfirmations,
                        )
                        Triple("Marquei ${localCmd.task.title} como concluída.", sum ?: "Concluída", false)
                    }
                    is LocalVoiceCommand.UncompleteTask -> {
                        val (sum, _) = executeAction(
                            TaskAssistantAction(type = "uncomplete", taskId = localCmd.task.id, title = localCmd.task.title),
                            alarmConfirmations,
                        )
                        Triple("Reabri ${localCmd.task.title} como pendente.", sum ?: "Reaberta", false)
                    }
                }
                _chatMessages.update {
                    it + TaskChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = reply,
                        actionSummary = summary,
                    )
                }
                onSentence(reply)
                VoiceTurnResult(
                    reply = reply,
                    route = VoiceTurnRoute.LOCAL_FAST_PATH,
                    aiFirstTokenMs = null,
                    stopContinuousVoice = shouldStopVoice,
                )
            } finally {
                _isAssistantBusy.value = false
            }
        }

        // Caminho de streaming SSE com contexto enxuto sob demanda
        _isAssistantBusy.value = true
        val startMs = System.currentTimeMillis()
        var firstTokenMs: Long? = null
        return try {
            val userMsg = TaskChatMessage(
                id = UUID.randomUUID().toString(),
                role = "user",
                content = clean,
            )
            _chatMessages.update { it + userMsg }

            val history = _chatMessages.value
                .dropLast(1)
                .takeLast(8)
                .map { ChatHistoryTurn(it.role, it.content) }
            val prefs = preferencesStore.current()
            val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())
            furnitureLousa.checkIdleAndMissedPenalties()
            val lousaSnap = furnitureLousa.state.value
            val taskMeta = furnitureLousa.allMetadataByTaskId()
            val pointsContext = com.example.lousa.model.TaskPointsEngine.buildPointsAiContext(lousaSnap)
            val focusedTaskContext = TaskContextResolver.buildFocusedTaskContext(lastFocusedTaskId, tasks, taskMeta)

            val (result, emittedAny) = apiClient.requestTaskBoardAssistantStreaming(
                userText = clean,
                currentTasks = tasks,
                history = history,
                responseLanguageName = langName,
                taskMetadata = taskMeta,
                dailyMode = lousaSnap.dailyMode,
                sermonMode = lousaSnap.sermonMode,
                backtime = lousaSnap.backtime,
                dailyPacks = lousaSnap.dailyPacks,
                activeDailyPackId = lousaSnap.activeDailyPackId,
                heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                heavySwearLevel = prefs.heavySwearLevel,
                blockProfanity = prefs.adminFilterConfig.blockProfanityTerms,
                pointsContext = pointsContext,
                focusedTaskContext = focusedTaskContext,
                onFirstToken = {
                    if (firstTokenMs == null) {
                        firstTokenMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
                        onFirstToken()
                    }
                },
                onSentence = onSentence,
            )

            val summaries = mutableListOf<String>()
            val alarmConfirmations = mutableListOf<ScheduledAlarmConfirmation>()
            var finalReply = result.reply
            var createdAnyTask = false
            for (action in result.actions) {
                if (action.type == "create") createdAnyTask = true
                val (summary, overrideReply) = executeAction(action, alarmConfirmations)
                summary?.let { summaries.add(it) }
                if (!overrideReply.isNullOrBlank()) {
                    finalReply = overrideReply
                }
            }

            val extraSentences = mutableListOf<String>()
            val confirmNowMs = System.currentTimeMillis()
            for (conf in alarmConfirmations) {
                val hhMm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(conf.scheduledAtMs))
                if (hhMm !in finalReply) {
                    val exactLabel = formatClockTimeOrDate(conf.scheduledAtMs, confirmNowMs)
                    val channels = buildList {
                        if (conf.alarm.playSound) add("som")
                        if (conf.alarm.voiceAi) add("voz da IA")
                        if (conf.alarm.notifyPhone) add("notificação")
                    }
                    val channelText = if (channels.isEmpty()) "apenas aviso" else channels.joinToString(", ")
                    val sentence = if (conf.relativeMinutes != null) {
                        "Configurei o alarme de \"${conf.taskTitle}\" para daqui a ${conf.relativeMinutes} minutos, às $exactLabel vai tocar ($channelText)."
                    } else {
                        "Configurei o alarme de \"${conf.taskTitle}\" para tocar às $exactLabel ($channelText)."
                    }
                    finalReply = "$finalReply $sentence".trim()
                    extraSentences.add(sentence)
                }
            }

            if (createdAnyTask) {
                val lower = finalReply.lowercase()
                val alreadyAsksFollowUp = ("fazer" in lower && "agora" in lower) ||
                    ("registrar" in lower && "pendente" in lower)
                if (!alreadyAsksFollowUp) {
                    val follow = "Você quer fazer essa tarefa agora (posso iniciar ou definir um alarme), apenas registrar ou ver quais tarefas estão mais pendentes?"
                    finalReply = "$finalReply $follow".trim()
                    extraSentences.add(follow)
                }
            }

            if (!emittedAny && finalReply.isNotBlank()) {
                onSentence(finalReply)
            } else {
                extraSentences.forEach { onSentence(it) }
            }

            _chatMessages.update {
                it + TaskChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = finalReply,
                    actionSummary = summaries.joinToString(" · "),
                )
            }

            VoiceTurnResult(
                reply = finalReply,
                route = VoiceTurnRoute.AI_STREAM,
                aiFirstTokenMs = firstTokenMs,
                jsonRetryTriggered = result.jsonRetryTriggered,
            )
        } finally {
            _isAssistantBusy.value = false
        }
    }

    private suspend fun handleDurationFollowUpInput(clean: String): String? {
        val session = alarmEngine.durationFollowUp.value ?: return null
        val lower = clean.lowercase()
        val minutesMatch = Regex("""(?:daqui(?:\s+a)?|em|depois\s+de)\s*(\d{1,3})\s*(?:min|minuto|minutos|m\b)""").find(lower)
        val wantsAlarmInMinutes = minutesMatch != null || ("alarme" in lower && Regex("""\b(\d{1,3})\s*(?:min|minuto|minutos|m\b)""").containsMatchIn(lower))
        val parsedMinutes = minutesMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Regex("""\b(\d{1,3})\s*(?:min|minuto|minutos|m\b)""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()

        suspend fun scheduleRelativeAlarmForTask(mins: Int): String {
            val safeMins = mins.coerceIn(1, 720)
            val triggerAt = System.currentTimeMillis() + safeMins * 60_000L
            val hhMm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(triggerAt))
            val existingMeta = furnitureLousa.getMetadataForTask(session.taskId)
            val nextAlarm = (existingMeta?.alarm ?: TaskAlarmConfig()).copy(
                dateTimeEnabled = true,
                scheduledAtMs = triggerAt,
                scheduledTimeText = hhMm,
                lastDateTimeFiredAtMs = null,
            )
            furnitureLousa.applyRichTaskDetails(
                taskId = session.taskId,
                title = session.taskTitle,
                description = null,
                requirements = null,
                alarm = nextAlarm,
            )
            rescheduleAlarmForTask(session.taskId)
            alarmEngine.clearDurationFollowUp()
            return "Pronto! Defini um alarme para $hhMm (daqui a $safeMins min) para perguntar se você finalizou \"${session.taskTitle}\"."
        }

        suspend fun recommendNextPending(excludeId: String): String {
            val now = System.currentTimeMillis()
            val metaMap = furnitureLousa.allMetadataByTaskId()
            val next = taskDao.getActive()
                .filter { !it.isDeleted && !it.isCompleted && it.id != excludeId }
                .sortedWith(
                    compareByDescending<TaskItemEntity> {
                        when (TaskPriority.fromName(it.priority)) {
                            TaskPriority.HIGH -> 3
                            TaskPriority.MEDIUM -> 2
                            TaskPriority.LOW -> 1
                        }
                    }.thenByDescending { metaMap[it.id]?.idleDurationMs(now) ?: (now - it.createdAtMs).coerceAtLeast(0L) },
                )
                .firstOrNull()
            return if (next != null) {
                val prio = TaskPriority.fromName(next.priority).label
                val idleMs = metaMap[next.id]?.idleDurationMs(now) ?: (now - next.createdAtMs).coerceAtLeast(0L)
                val idleTxt = formatShortNegativeIdle(idleMs)
                "Recomendo a próxima tarefa: \"${next.title}\" (prioridade $prio, parada $idleTxt). Quer que eu inicie ela agora ou defina um alarme para daqui a alguns minutos?"
            } else {
                "Você não tem outras tarefas pendentes no momento. Ótimo trabalho!"
            }
        }

        return when (session.stage) {
            DurationFollowUpStage.ASK_FINISHED -> {
                val isFinished = listOf("finalizei", "concluí", "conclui", "terminei", "feito", "pronto", "acabei", "já fiz", "ja fiz").any { it in lower } ||
                    lower.trim() in setOf("sim", "s", "yes", "ok", "pode marcar")
                val isNotFinished = listOf("não", "nao", "ainda", "falt", "quase", "continuar", "pausa", "pausar", "próxima", "proxima", "depois").any { it in lower } || wantsAlarmInMinutes
                when {
                    isFinished && !isNotFinished -> {
                        furnitureLousa.markCompleted(session.taskId)
                        rescheduleAlarmForTask(session.taskId)
                        alarmEngine.setDurationFollowUp(session.copy(stage = DurationFollowUpStage.ASK_AFTER_COMPLETE))
                        "Marquei \"${session.taskTitle}\" como concluída! Quer dar uma pausa ou continuar para a próxima tarefa?"
                    }
                    isNotFinished -> {
                        if (wantsAlarmInMinutes && parsedMinutes != null) {
                            return scheduleRelativeAlarmForTask(parsedMinutes)
                        }
                        if ("pausa" in lower || "pausar" in lower) {
                            furnitureLousa.stopTask(session.taskId)
                            alarmEngine.clearDurationFollowUp()
                            return "Pausei \"${session.taskTitle}\". Quando quiser retomar, é só avisar!"
                        }
                        if ("próxima" in lower || "proxima" in lower) {
                            furnitureLousa.stopTask(session.taskId)
                            alarmEngine.clearDurationFollowUp()
                            return recommendNextPending(session.taskId)
                        }
                        alarmEngine.setDurationFollowUp(session.copy(stage = DurationFollowUpStage.ASK_NOT_FINISHED_ACTION))
                        "Sem problema! Quer fazer uma pausa, ir para a próxima tarefa ou continuar essa? Se quiser, posso definir um alarme para perguntar de novo se finalizou."
                    }
                    else -> null
                }
            }
            DurationFollowUpStage.ASK_NOT_FINISHED_ACTION -> {
                when {
                    wantsAlarmInMinutes && parsedMinutes != null -> scheduleRelativeAlarmForTask(parsedMinutes)
                    "pausa" in lower || "pausar" in lower || "parar" in lower || "descansar" in lower -> {
                        furnitureLousa.stopTask(session.taskId)
                        alarmEngine.clearDurationFollowUp()
                        "Pausei \"${session.taskTitle}\". Aproveite a pausa e avise quando quiser retomar!"
                    }
                    "próxima" in lower || "proxima" in lower || "outra" in lower -> {
                        furnitureLousa.stopTask(session.taskId)
                        alarmEngine.clearDurationFollowUp()
                        recommendNextPending(session.taskId)
                    }
                    "continuar" in lower || "seguir" in lower || "manter" in lower || "vou terminar" in lower || lower.trim() in setOf("sim", "s") -> {
                        alarmEngine.clearDurationFollowUp()
                        "Combinado, continue em \"${session.taskTitle}\"! Se quiser um alarme para eu perguntar de novo, é só dizer em quantos minutos."
                    }
                    else -> null
                }
            }
            DurationFollowUpStage.ASK_AFTER_COMPLETE -> {
                when {
                    "pausa" in lower || "descansar" in lower || "parar" in lower || "agora não" in lower || "agora nao" in lower || lower.trim() in setOf("não", "nao", "depois") -> {
                        alarmEngine.clearDurationFollowUp()
                        "Boa! Faça uma pausa tranquila. Quando quiser continuar, é só me chamar."
                    }
                    listOf("sim", "próxima", "proxima", "continuar", "qual", "vamos", "bora", "pode").any { it in lower } -> {
                        alarmEngine.clearDurationFollowUp()
                        recommendNextPending(session.taskId)
                    }
                    else -> null
                }
            }
        }
    }

    private data class ScheduledAlarmConfirmation(
        val taskTitle: String,
        val scheduledAtMs: Long,
        val relativeMinutes: Int?,
        val alarm: TaskAlarmConfig,
    )

    private suspend fun executeAction(
        action: TaskAssistantAction,
        alarmConfirmations: MutableList<ScheduledAlarmConfirmation>,
    ): Pair<String?, String?> {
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
                val recurrenceRule = buildRecurrenceFromAction(action, fallbackDateIso = action.dueDateIso, fallbackTime = action.startTime)
                val normalizedStartTime = normalizeTimeHHmm(action.startTime ?: recurrenceRule?.timeOfDay ?: action.alarmTime)
                    .takeIf { it.isNotEmpty() }
                val alarmCfg = buildAlarmFromAction(action, base = TaskAlarmConfig(), fallbackDateIso = action.dueDateIso)
                if (desc.isNotEmpty() || !reqs.isNullOrEmpty() || schedType != null || expiresIso != null || alarmCfg != null || action.durationMinutes != null || normalizedStartTime != null || recurrenceRule != null) {
                    furnitureLousa.applyRichTaskDetails(
                        taskId = created.id,
                        title = created.title,
                        description = desc,
                        requirements = reqs ?: emptyList(),
                        expiresAtDateIso = expiresIso,
                        updateExpiresAt = expiresIso != null,
                        scheduleType = schedType,
                        alarm = alarmCfg,
                        durationMinutes = action.durationMinutes,
                        startTimeText = normalizedStartTime,
                        recurrence = recurrenceRule,
                    )
                    rescheduleAlarmForTask(created.id)
                    if (alarmCfg != null && alarmCfg.dateTimeEnabled && alarmCfg.scheduledAtMs != null) {
                        alarmConfirmations.add(
                            ScheduledAlarmConfirmation(
                                taskTitle = created.title,
                                scheduledAtMs = alarmCfg.scheduledAtMs,
                                relativeMinutes = action.alarmInMinutes?.takeIf { it > 0 }?.coerceIn(1, 720),
                                alarm = alarmCfg,
                            ),
                        )
                    }
                }
                val modeTag = if (action.mode == "complete") " (completo)" else ""
                val routineTag = recurrenceRule?.takeIf { it.isRoutine }?.let { " · ${it.shortLabel()}" }.orEmpty()
                lastFocusedTaskId = created.id
                "Criada$modeTag: ${created.title}$routineTag" to null
            }
            "complete", "uncomplete" -> {
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                lastFocusedTaskId = target.id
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
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                lastFocusedTaskId = target.id
                var guidanceReply: String? = null
                val latch = kotlinx.coroutines.CompletableDeferred<String>()
                furnitureLousa.startTask(target.id) { g ->
                    if (!latch.isCompleted) latch.complete(g)
                }
                guidanceReply = kotlinx.coroutines.withTimeoutOrNull(8_000L) { latch.await() }
                "Iniciada: ${target.title}" to guidanceReply
            }
            "stop" -> {
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                lastFocusedTaskId = target.id
                furnitureLousa.stopTask(target.id)
                "Pausada: ${target.title}" to null
            }
            "reset" -> {
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                lastFocusedTaskId = target.id
                furnitureLousa.resetTask(target.id)
                "Reiniciada: ${target.title}" to null
            }
            "inspect" -> {
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                lastFocusedTaskId = target.id
                "Consulta: ${target.title}" to null
            }
            "update" -> {
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                lastFocusedTaskId = target.id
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
                    ?.takeIf { it.any { r -> r.isNotBlank() } }
                    ?.let { incoming ->
                        TaskContextResolver.mergeRequirements(
                            existing = existingMeta?.requirements.orEmpty(),
                            incoming = incoming,
                        )
                    }
                val schedType = action.scheduleType?.let { TaskScheduleType.fromRaw(it) }
                val expiresIso = action.expiresAtDateIso?.trim()?.takeIf { it.isNotEmpty() }
                val recurrenceRule = buildRecurrenceFromAction(
                    action = action,
                    fallbackDateIso = action.dueDateIso ?: updated.dueDateIso,
                    fallbackTime = action.startTime ?: existingMeta?.startTimeText,
                )
                val normalizedStartTime = normalizeTimeHHmm(action.startTime ?: recurrenceRule?.timeOfDay)
                    .takeIf { it.isNotEmpty() }
                val alarmCfg = buildAlarmFromAction(
                    action = action,
                    base = existingMeta?.alarm ?: TaskAlarmConfig(),
                    fallbackDateIso = action.dueDateIso ?: updated.dueDateIso,
                )
                if (effectiveNotes != null || reqs != null || action.newTitle != null || schedType != null || expiresIso != null || alarmCfg != null || action.durationMinutes != null || normalizedStartTime != null || recurrenceRule != null) {
                    furnitureLousa.applyRichTaskDetails(
                        taskId = updated.id,
                        title = updated.title,
                        description = effectiveNotes,
                        requirements = reqs,
                        expiresAtDateIso = expiresIso,
                        updateExpiresAt = expiresIso != null,
                        scheduleType = schedType,
                        alarm = alarmCfg,
                        durationMinutes = action.durationMinutes,
                        startTimeText = normalizedStartTime,
                        recurrence = recurrenceRule,
                    )
                    rescheduleAlarmForTask(updated.id)
                    if (alarmCfg != null && alarmCfg.dateTimeEnabled && alarmCfg.scheduledAtMs != null) {
                        alarmConfirmations.add(
                            ScheduledAlarmConfirmation(
                                taskTitle = updated.title,
                                scheduledAtMs = alarmCfg.scheduledAtMs,
                                relativeMinutes = action.alarmInMinutes?.takeIf { it > 0 }?.coerceIn(1, 720),
                                alarm = alarmCfg,
                            ),
                        )
                    }
                }
                val routineTag = recurrenceRule?.takeIf { it.isRoutine }?.let { " · ${it.shortLabel()}" }.orEmpty()
                "Editada: ${updated.title}$routineTag" to null
            }
            "delete" -> {
                val target = resolveTaskOrFocused(action.taskId, action.title) ?: return null to null
                if (lastFocusedTaskId == target.id) lastFocusedTaskId = null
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
                    if (nextAlarm.dateTimeEnabled && nextAlarm.scheduledAtMs != null) {
                        alarmConfirmations.add(
                            ScheduledAlarmConfirmation(
                                taskTitle = target.title,
                                scheduledAtMs = nextAlarm.scheduledAtMs,
                                relativeMinutes = action.alarmInMinutes?.takeIf { it > 0 }?.coerceIn(1, 720),
                                alarm = nextAlarm,
                            ),
                        )
                    }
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
            "propose_week_schedule" -> {
                val proposal = proposeWeekSchedule()
                val label = if (proposal.slots.isEmpty()) "Agenda revisada" else "Proposta semanal (${proposal.slots.size})"
                label to proposal.summaryText
            }
            "create_pack" -> {
                val packName = (action.packName ?: action.title).orEmpty().trim()
                    .ifEmpty { "Pack ${furnitureLousa.state.value.dailyPacks.size + 1}" }
                val durationDays = (action.packDurationDays ?: 7).coerceIn(1, 365)
                val existingTasks = taskDao.getActive().toMutableList()
                val taskIds = mutableListOf<String>()
                for (rawTitle in action.packTaskTitles.orEmpty()) {
                    val cleanTitle = rawTitle.trim()
                    if (cleanTitle.isEmpty()) continue
                    val match = existingTasks.firstOrNull {
                        it.title.equals(cleanTitle, ignoreCase = true)
                    } ?: existingTasks.firstOrNull {
                        it.title.contains(cleanTitle, ignoreCase = true) ||
                            cleanTitle.contains(it.title, ignoreCase = true)
                    }
                    if (match != null) {
                        if (match.id !in taskIds) taskIds.add(match.id)
                    } else {
                        val created = createTask(
                            title = cleanTitle,
                            priority = TaskPriority.MEDIUM,
                        )
                        existingTasks.add(created)
                        taskIds.add(created.id)
                    }
                }
                val savedPack = furnitureLousa.createDailyPack(
                    name = packName,
                    taskIds = taskIds,
                    durationDays = durationDays,
                )
                "Pack salvo: ${savedPack.name} (${savedPack.taskIds.size}t · ${savedPack.durationDays}d)" to null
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

    private fun buildRecurrenceFromAction(
        action: TaskAssistantAction,
        fallbackDateIso: String?,
        fallbackTime: String?,
    ): TaskRecurrenceRule? {
        val phrase = action.recurrencePhrase?.trim().orEmpty()
        if (phrase.isNotEmpty()) {
            val parsed = parseRecurrencePhrase(phrase, fallbackDateIso)
            if (parsed != null) {
                val explicitTime = normalizeTimeHHmm(action.startTime)
                return if (explicitTime.isNotEmpty() && parsed.timeOfDay.isEmpty()) {
                    parsed.copy(timeOfDay = explicitTime)
                } else {
                    parsed
                }
            }
        }
        val rawType = action.recurrenceType?.trim().orEmpty()
        if (rawType.isEmpty()) return null
        val type = RecurrenceType.fromRaw(rawType)
        val anchor = fallbackDateIso?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) } ?: todayIsoDate()
        val time = normalizeTimeHHmm(action.startTime ?: fallbackTime)
        val days = action.recurrenceDays.orEmpty().filter { it in 1..7 }.distinct().sorted()
        return TaskRecurrenceRule(
            type = type,
            interval = (action.recurrenceInterval ?: 1).coerceIn(1, 365),
            daysOfWeek = days,
            timeOfDay = time,
            anchorDateIso = anchor,
            rawPhrase = phrase,
        )
    }

    private fun buildAlarmFromAction(
        action: TaskAssistantAction,
        base: TaskAlarmConfig,
        fallbackDateIso: String?,
        forceEnable: Boolean = false,
    ): TaskAlarmConfig? {
        val hasAny = action.alarmTime != null ||
            action.alarmDate != null ||
            action.alarmInMinutes != null ||
            action.idleMinutes != null ||
            action.playSound != null ||
            action.voiceAi != null ||
            action.notifyPhone != null ||
            (forceEnable && action.enabled != null)
        if (!hasAny) return null
        val relMinutes = action.alarmInMinutes?.takeIf { it > 0 }?.coerceIn(1, 720)
        val (timeText, parsedMs) = if (relMinutes != null) {
            val triggerAt = System.currentTimeMillis() + relMinutes * 60_000L
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(triggerAt)) to triggerAt
        } else {
            val txt = action.alarmTime?.trim()?.takeIf { it.isNotEmpty() } ?: base.scheduledTimeText
            val dateText = action.alarmDate?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackDateIso
            val ms = if (txt.isNotEmpty()) parseScheduledEpochMs(dateText, txt) else base.scheduledAtMs
            txt to ms
        }
        val enableDateTime = when {
            relMinutes != null || action.alarmTime != null || action.alarmDate != null -> action.enabled ?: true
            else -> base.dateTimeEnabled
        }
        val enableIdle = when {
            action.idleMinutes != null -> action.enabled ?: true
            forceEnable && relMinutes == null && action.alarmTime == null && action.alarmDate == null -> action.enabled ?: base.idleEnabled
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
            ?: TaskContextResolver.findMatchingTasks(query, active).singleOrNull()
    }

    private suspend fun resolveTaskOrFocused(id: String?, title: String?): TaskItemEntity? {
        resolveTask(id, title)?.let { return it }
        val active = taskDao.getActive()
        if (!title.isNullOrBlank()) {
            val matches = TaskContextResolver.findMatchingTasks(title, active)
            if (matches.size == 1) return matches.first()
            if (matches.size > 1) return null
        }
        return TaskContextResolver.resolveFocusedTask(
            lastFocusedTaskId = lastFocusedTaskId,
            tasks = active,
            taskMetadata = furnitureLousa.allMetadataByTaskId(),
        )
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
