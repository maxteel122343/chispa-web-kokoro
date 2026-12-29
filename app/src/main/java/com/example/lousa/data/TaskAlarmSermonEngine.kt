package com.example.lousa.data

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.local.TaskItemEntity
import com.example.data.model.TaskPriority
import com.example.lousa.model.BacktimeAlertChannel
import com.example.lousa.model.BacktimeDatumType
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.BacktimeTone
import com.example.lousa.model.CheckModeChannel
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.SmartAlarmSettings
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatShortNegativeIdle
import com.example.lousa.model.todayIsoDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TaskAlarmBanner(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val isSermon: Boolean = false,
)

/**
 * Sessão enxuta do Modo Backtime: guarda ESTRITAMENTE 1 dado pré-selecionado
 * e (apenas se houver tarefa curta <= 10 min) o título dela.
 */
data class BacktimePendingSession(
    val id: Long = System.currentTimeMillis(),
    val datumType: BacktimeDatumType,
    val singleFact: String,
    val tone: BacktimeTone,
    val alertChannel: BacktimeAlertChannel,
    val shortTaskTitle: String? = null,
    val question: String = "O que você está fazendo agora?",
    val userAnswer: String? = null,
    val replyText: String? = null,
    val isReplying: Boolean = false,
)

enum class DurationFollowUpStage {
    ASK_FINISHED,
    ASK_NOT_FINISHED_ACTION,
    ASK_AFTER_COMPLETE,
}

data class TaskDurationFollowUp(
    val taskId: String,
    val taskTitle: String,
    val durationMinutes: Int,
    val stage: DurationFollowUpStage,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Motor leve de alarmes (data/horário + tempo ocioso + Modo Diário + Modo Sermão + Backtime).
 * - Usa AlarmManager.setAndAllowWhileIdle (sem permissões restritas de exact alarm).
 * - Combina livremente: som de alarme, aviso por voz da IA e notificação no celular.
 */
class TaskAlarmSermonEngine(
    private val context: Context,
    private val generateSermonText: suspend (
        focusTitle: String,
        focusDescription: String,
        idleMinutes: Long,
        agendaSummary: String,
    ) -> String,
    private val generateBacktimeReply: suspend (
        singleFact: String,
        tone: BacktimeTone,
        shortTaskTitle: String?,
        userActivity: String,
    ) -> String = { fact, _, _, _ -> fact },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _activeBanner = MutableStateFlow<TaskAlarmBanner?>(null)
    val activeBanner: StateFlow<TaskAlarmBanner?> = _activeBanner.asStateFlow()

    private val _backtimeSession = MutableStateFlow<BacktimePendingSession?>(null)
    val backtimeSession: StateFlow<BacktimePendingSession?> = _backtimeSession.asStateFlow()

    private val _durationFollowUp = MutableStateFlow<TaskDurationFollowUp?>(null)
    val durationFollowUp: StateFlow<TaskDurationFollowUp?> = _durationFollowUp.asStateFlow()

    private val _smartAlarmSession = MutableStateFlow<SmartAlarmSession?>(null)
    val smartAlarmSession: StateFlow<SmartAlarmSession?> = _smartAlarmSession.asStateFlow()

    private val _activeCheckSession = MutableStateFlow<ActiveCheckSession?>(null)
    val activeCheckSession: StateFlow<ActiveCheckSession?> = _activeCheckSession.asStateFlow()

    private val _speechEvents = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val speechEvents: SharedFlow<String> = _speechEvents.asSharedFlow()

    private val _stopSpeechEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val stopSpeechEvents: SharedFlow<Unit> = _stopSpeechEvents.asSharedFlow()

    private val firedDateTimeKeys: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    @Volatile
    private var speechPlaybackActive: Boolean = false
    @Volatile
    private var speechPlaybackStartedAtMs: Long = 0L

    private var soundRepeatJob: Job? = null
    private var notifRepeatJob: Job? = null
    private var voiceLoopJob: Job? = null
    private var activeRingtone: Ringtone? = null
    private var onAutoGenerateStepsCallback: ((SmartAlarmSession) -> Unit)? = null
    private var onSmartAlarmChatMessageCallback: ((String, String) -> Unit)? = null

    enum class SpeakerOwner { NONE, OVERLAY, MAIN_SCREEN }

    private val _stopOtherSpeakerEvents = MutableSharedFlow<SpeakerOwner>(extraBufferCapacity = 8)
    val stopOtherSpeakerEvents: SharedFlow<SpeakerOwner> = _stopOtherSpeakerEvents.asSharedFlow()

    @Volatile
    private var currentSpeakerOwner: SpeakerOwner = SpeakerOwner.NONE

    private val overdueCheckAskedKeys: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /**
     * Garante que apenas uma instância da IA fale por vez.
     * Quando o overlay está aberto, ele sempre tem prioridade para falas automáticas.
     */
    fun claimSpeaker(owner: SpeakerOwner) {
        currentSpeakerOwner = owner
        _stopOtherSpeakerEvents.tryEmit(owner)
    }

    fun releaseSpeaker(owner: SpeakerOwner) {
        if (currentSpeakerOwner == owner) {
            currentSpeakerOwner = SpeakerOwner.NONE
        }
    }

    fun isTaskStartedOrPaused(meta: FurnitureTaskState?): Boolean {
        if (meta == null) return false
        return meta.isTimerRunning || meta.accumulatedElapsedMs > 0L || meta.runningStartedAtMs != null
    }

    fun markSpeechPlaybackStarted() {
        speechPlaybackActive = true
        speechPlaybackStartedAtMs = System.currentTimeMillis()
    }

    fun markSpeechPlaybackFinished() {
        speechPlaybackActive = false
    }

    private fun isSpeechActivelyPlayingNow(): Boolean {
        if (!speechPlaybackActive) return false
        return (System.currentTimeMillis() - speechPlaybackStartedAtMs) < 25_000L
    }

    fun tryClaimDateTimeAlarmFire(taskId: String, scheduledAtMs: Long): Boolean {
        return firedDateTimeKeys.add("${taskId}@$scheduledAtMs")
    }

    fun clearDateTimeAlarmFireKey(taskId: String, scheduledAtMs: Long?) {
        if (scheduledAtMs == null) return
        firedDateTimeKeys.remove("${taskId}@$scheduledAtMs")
    }

    init {
        ensureChannel(context)
        ensureHighPriorityAlarmChannel(context)
    }

    fun registerSmartAlarmCallbacks(
        onChatMessage: (message: String, summary: String) -> Unit,
        onAutoGenerateSteps: (SmartAlarmSession) -> Unit,
    ) {
        onSmartAlarmChatMessageCallback = onChatMessage
        onAutoGenerateStepsCallback = onAutoGenerateSteps
    }

    fun dismissBanner() {
        _activeBanner.value = null
        stopActiveRingtone()
        cancelAlertRepeatsOnly()
    }

    fun dismissBacktimeSession() {
        _backtimeSession.value = null
    }

    fun setDurationFollowUp(followUp: TaskDurationFollowUp?) {
        _durationFollowUp.value = followUp
    }

    fun clearDurationFollowUp() {
        _durationFollowUp.value = null
    }

    fun hasAwaitingBacktimeAnswer(): Boolean {
        val s = _backtimeSession.value ?: return false
        return s.replyText == null && !s.isReplying
    }

    fun hasActiveSmartAlarm(): Boolean = _smartAlarmSession.value != null

    /**
     * Interrompe imediatamente som, repetição de som, repetição de notificação e chamadas pendentes
     * (chamado assim que o usuário responde ou ganha atenção).
     */
    fun cancelAlertRepeatsOnly() {
        soundRepeatJob?.cancel()
        soundRepeatJob = null
        notifRepeatJob?.cancel()
        notifRepeatJob = null
        if (_smartAlarmSession.value?.stage == SmartAlarmStage.CALLING_ATTENTION) {
            voiceLoopJob?.cancel()
            voiceLoopJob = null
        }
        stopActiveRingtone()
        stopStaticRingtone()
        _smartAlarmSession.value?.let { s ->
            cancelTaskAlarmNotificationAndPending(context, s.taskId)
        }
    }

    /**
     * Para manualmente a notificação exibida e interrompe imediatamente som, repetições, voz em looping e fala ativa.
     */
    fun stopNotificationOnly() {
        notifRepeatJob?.cancel()
        notifRepeatJob = null
        soundRepeatJob?.cancel()
        soundRepeatJob = null
        voiceLoopJob?.cancel()
        voiceLoopJob = null
        stopActiveRingtone()
        stopStaticRingtone()
        speechPlaybackActive = false
        _stopSpeechEvents.tryEmit(Unit)
        val session = _smartAlarmSession.value
        if (session != null) {
            cancelTaskAlarmNotificationAndPending(context, session.taskId)
        }
        runCatching { NotificationManagerCompat.from(context).cancel(DAILY_IDLE_NOTIFICATION_ID) }
        runCatching { NotificationManagerCompat.from(context).cancel(TEST_NOTIFICATION_ID) }
        runCatching { NotificationManagerCompat.from(context).cancel(BACKTIME_NOTIFICATION_ID) }
        _durationFollowUp.value?.let { df ->
            runCatching { NotificationManagerCompat.from(context).cancel((df.taskId + "_duration").hashCode()) }
        }
        _smartAlarmSession.value = null
        _activeBanner.value = null
    }

    /**
     * Encerra completamente o Alarme Inteligente (som, repetição, notificação, voz em looping e fala ativa).
     */
    fun dismissSmartAlarm(stopCurrentSpeech: Boolean = true) {
        val current = _smartAlarmSession.value
        soundRepeatJob?.cancel()
        soundRepeatJob = null
        notifRepeatJob?.cancel()
        notifRepeatJob = null
        voiceLoopJob?.cancel()
        voiceLoopJob = null
        stopActiveRingtone()
        stopStaticRingtone()
        if (stopCurrentSpeech) {
            speechPlaybackActive = false
            _stopSpeechEvents.tryEmit(Unit)
        }
        if (current != null) {
            cancelTaskAlarmNotificationAndPending(context, current.taskId)
        }
        _smartAlarmSession.value = null
        _activeBanner.value = null
    }

    fun updateSmartAlarmSession(session: SmartAlarmSession?) {
        _smartAlarmSession.value = session
    }

    /**
     * Inicia o Alarme Inteligente:
     * - Som toca 1x (ou repete no intervalo configurado).
     * - Notificação dispara 1x em canal de alta prioridade visível na tela bloqueada (ou repete).
     * - Voz da IA chama normalmente + até 3 tentativas extras (padrão 35s) e para sozinha se sem resposta.
     */
    fun startSmartAlarm(
        task: TaskItemEntity,
        meta: FurnitureTaskState?,
        allTasks: List<TaskItemEntity>,
        smartSettings: SmartAlarmSettings,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        dismissSmartAlarm()
        val alarm = meta?.alarm
        val playSound = alarm?.playSound ?: true
        val voiceAi = alarm?.voiceAi ?: true
        val notifyPhone = alarm?.notifyPhone ?: true
        val soundRepeat = (alarm?.soundRepeatMinutes ?: smartSettings.soundRepeatMinutes).coerceIn(0, 120)
        val notifRepeat = 0 // notificação sempre exibe 1 única vez e para
        val voiceIntervalSec = smartSettings.voiceCallIntervalSeconds.coerceIn(10, 180)
        val desc = meta?.description?.takeIf { it.isNotBlank() } ?: task.notes
        val reqs = meta?.requirements?.map { it.text }.orEmpty()
        val estMin = when {
            (meta?.durationMinutes ?: 0) > 0 -> meta!!.durationMinutes
            (meta?.averageDurationMs ?: 0L) > 0L -> ((meta!!.averageDurationMs!!) / 60_000L).toInt().coerceIn(5, 240)
            else -> 20
        }
        val nextPending = allTasks
            .filter { !it.isDeleted && !it.isCompleted && it.id != task.id }
            .sortedByDescending { priorityRank(it.priority) }
            .firstOrNull()
            ?.title

        val initialMsg = buildAttentionCallMessage(task.title, attempt = 0, nextPendingTitle = nextPending)
        val session = SmartAlarmSession(
            id = nowMs,
            taskId = task.id,
            taskTitle = task.title,
            taskDescription = desc,
            requirements = reqs,
            estimatedMinutes = estMin,
            nextPendingTitle = nextPending,
            stage = SmartAlarmStage.CALLING_ATTENTION,
            voiceAttempt = 0,
            playSound = playSound,
            voiceAi = voiceAi,
            notifyPhone = notifyPhone,
            soundRepeatMinutes = soundRepeat,
            notificationRepeatMinutes = notifRepeat,
            voiceIntervalSeconds = voiceIntervalSec,
            defaultCheckSteps = smartSettings.checkDefaultSteps.coerceIn(2, 10),
            checkModeEnabled = smartSettings.checkModeEnabled,
            lastSpokenMessage = initialMsg,
            createdAtMs = nowMs,
            lastUpdatedAtMs = nowMs,
        )
        _smartAlarmSession.value = session
        _activeBanner.value = TaskAlarmBanner(
            id = nowMs,
            title = "Alarme Inteligente: ${task.title}",
            message = initialMsg,
            isSermon = false,
        )
        onSmartAlarmChatMessageCallback?.invoke(initialMsg, "Alarme inteligente")

        // 1. Som (1x por padrão, ou repete no intervalo configurado até responder/dispensar)
        if (playSound) {
            soundRepeatJob = scope.launch {
                playAlarmSoundBriefly(context)
                if (soundRepeat > 0) {
                    val periodMs = soundRepeat * 60_000L
                    while (isActive && _smartAlarmSession.value?.id == session.id &&
                        _smartAlarmSession.value?.stage == SmartAlarmStage.CALLING_ATTENTION
                    ) {
                        delay(periodMs)
                        if (_smartAlarmSession.value?.id == session.id &&
                            _smartAlarmSession.value?.stage == SmartAlarmStage.CALLING_ATTENTION
                        ) {
                            playAlarmSoundBriefly(context)
                        }
                    }
                }
            }
        }

        // 2. Notificação de alta prioridade: sempre exibe 1 única vez e para (com botão manual "Parar notificação")
        if (notifyPhone) {
            postHighPriorityAlarmNotification(
                ctx = context,
                taskId = task.taskIdSafe(task.id),
                title = "Alarme: ${task.title}",
                message = initialMsg,
                suppressChannelSound = playSound,
            )
        }

        // 3. Voz da IA: aviso normal (0) + até 3 tentativas extras para chamar atenção, parando sozinha
        if (voiceAi) {
            _speechEvents.tryEmit(initialMsg)
            voiceLoopJob = scope.launch {
                val intervalMs = voiceIntervalSec * 1_000L
                for (attempt in 1..3) {
                    delay(intervalMs)
                    // Aguarda a fala anterior terminar para nunca cortar a frase no meio
                    var waitMs = 0L
                    while (isSpeechActivelyPlayingNow() && waitMs < 25_000L) {
                        val curWait = _smartAlarmSession.value ?: return@launch
                        if (curWait.id != session.id || curWait.stage != SmartAlarmStage.CALLING_ATTENTION) return@launch
                        delay(400L)
                        waitMs += 400L
                    }
                    val cur = _smartAlarmSession.value ?: return@launch
                    if (cur.id != session.id || cur.stage != SmartAlarmStage.CALLING_ATTENTION) return@launch
                    val nudge = buildAttentionCallMessage(cur.taskTitle, attempt = attempt, nextPendingTitle = cur.nextPendingTitle)
                    val updated = cur.copy(
                        voiceAttempt = attempt,
                        lastSpokenMessage = nudge,
                        lastUpdatedAtMs = System.currentTimeMillis(),
                    )
                    _smartAlarmSession.value = updated
                    _activeBanner.value = TaskAlarmBanner(
                        id = updated.lastUpdatedAtMs,
                        title = "Alarme (${attempt}/3): ${updated.taskTitle}",
                        message = nudge,
                        isSermon = attempt >= 2,
                    )
                    onSmartAlarmChatMessageCallback?.invoke(nudge, "Chamada ${attempt}/3")
                    if (updated.voiceAi) _speechEvents.tryEmit(nudge)
                }
                // Aguarda mais 1 intervalo após a 3ª tentativa e para sozinha se ainda não houve resposta
                delay(intervalMs)
                val endCheck = _smartAlarmSession.value
                if (endCheck != null && endCheck.id == session.id && endCheck.stage == SmartAlarmStage.CALLING_ATTENTION) {
                    dismissSmartAlarm(stopCurrentSpeech = false)
                    onSmartAlarmChatMessageCallback?.invoke(
                        "Parei as chamadas de voz para \"${endCheck.taskTitle}\" após 3 tentativas sem resposta. Quando puder, me avisa!",
                        "Alarme encerrado",
                    )
                }
            }
        }
    }

    /**
     * Agenda nudges silenciosos durante a conversa guiada ou geração automática dos N passos.
     */
    fun scheduleSmartAlarmSilenceTimer(sessionId: Long, voiceIntervalSeconds: Int) {
        voiceLoopJob?.cancel()
        voiceLoopJob = scope.launch {
            val intervalMs = voiceIntervalSeconds.coerceIn(10, 180) * 1_000L
            delay(intervalMs)
            val cur = _smartAlarmSession.value ?: return@launch
            if (cur.id != sessionId) return@launch
            when (cur.stage) {
                SmartAlarmStage.WAITING_STEPS_DECISION -> {
                    onAutoGenerateStepsCallback?.invoke(cur)
                }
                SmartAlarmStage.GUIDED_CONVERSATION, SmartAlarmStage.CONFIRM_EXIT -> {
                    if (cur.silentConversationNudges >= 4) return@launch
                    val nextTurn = cur.conversationTurn + 1
                    val nextNudge = buildGuidedFallbackMessage(cur, nextTurn)
                    val updated = cur.copy(
                        stage = SmartAlarmStage.GUIDED_CONVERSATION,
                        conversationTurn = nextTurn,
                        silentConversationNudges = cur.silentConversationNudges + 1,
                        lastSpokenMessage = nextNudge,
                        lastUpdatedAtMs = System.currentTimeMillis(),
                    )
                    _smartAlarmSession.value = updated
                    _activeBanner.value = TaskAlarmBanner(
                        id = updated.lastUpdatedAtMs,
                        title = "Conversa: ${updated.taskTitle}",
                        message = nextNudge,
                        isSermon = false,
                    )
                    onSmartAlarmChatMessageCallback?.invoke(nextNudge, "Acompanhamento")
                    if (updated.voiceAi) _speechEvents.tryEmit(nextNudge)
                    scheduleSmartAlarmSilenceTimer(updated.id, updated.voiceIntervalSeconds)
                }
                SmartAlarmStage.CALLING_ATTENTION -> Unit
            }
        }
    }

    fun emitSpeech(text: String) {
        if (text.isNotBlank()) _speechEvents.tryEmit(text)
    }

    // ------------------------------------------------------------------
    // Modo Check (acompanhamento por etapas durante execução)
    // ------------------------------------------------------------------

    fun startCheckSession(
        taskId: String,
        taskTitle: String,
        steps: List<CheckStep>,
    ) {
        if (steps.isEmpty()) return
        val totalMs = steps.sumOf { it.durationMs }
        _activeCheckSession.value = ActiveCheckSession(
            taskId = taskId,
            taskTitle = taskTitle,
            steps = steps,
            currentStepIndex = 0,
            totalDurationMs = totalMs,
            awaitingAnswerForIndex = null,
            lastCheckMessage = "Plano iniciado com ${steps.size} etapas para \"$taskTitle\".",
            startedAtMs = System.currentTimeMillis(),
        )
    }

    fun dismissCheckSession() {
        _activeCheckSession.value = null
    }

    fun completeCurrentCheckStep(
        channel: CheckModeChannel,
        onEmitChat: (String, String) -> Unit,
    ): String {
        val cur = _activeCheckSession.value ?: return ""
        val idx = cur.currentStepIndex
        val updatedSteps = cur.steps.mapIndexed { i, st ->
            if (i <= idx) st.copy(isDone = true) else st
        }
        val nextIdx = idx + 1
        return if (nextIdx >= updatedSteps.size) {
            _activeCheckSession.value = null
            val msg = "Excelente! Você completou todas as ${updatedSteps.size} etapas de \"${cur.taskTitle}\". Quer marcar a tarefa como concluída?"
            deliverCheckMessage(cur.taskTitle, msg, channel, onEmitChat, "Modo Check concluído")
            msg
        } else {
            val nextStep = updatedSteps[nextIdx]
            val msg = "Etapa ${idx + 1} marcada como feita! Agora seguimos para a etapa ${nextIdx + 1}/${updatedSteps.size}: \"${nextStep.label}\"."
            _activeCheckSession.value = cur.copy(
                steps = updatedSteps,
                currentStepIndex = nextIdx,
                awaitingAnswerForIndex = null,
                lastCheckMessage = msg,
            )
            deliverCheckMessage(cur.taskTitle, msg, channel, onEmitChat, "Modo Check")
            msg
        }
    }

    fun evaluateActiveCheckSession(
        nowMs: Long = System.currentTimeMillis(),
        channel: CheckModeChannel,
        tasks: List<TaskItemEntity> = emptyList(),
        metadataById: Map<String, FurnitureTaskState> = emptyMap(),
        smartAlarm: SmartAlarmSettings = SmartAlarmSettings(),
        onEmitChat: (String, String) -> Unit,
    ) {
        if (!smartAlarm.checkModeEnabled) return

        // Regra do Modo Check: só acompanha sessão ativa se a tarefa foi iniciada (rodando ou pausada)
        // ou se a exceção configurável de atraso de hoje estiver ativa.
        val cur = _activeCheckSession.value
        if (cur != null) {
            val meta = metadataById[cur.taskId]
            val task = tasks.firstOrNull { it.id == cur.taskId }
            val isTest = cur.taskId == "test_smart_alarm"
            val isStartedOrPaused = isTest || isTaskStartedOrPaused(meta)
            val allowedByOverdueException = smartAlarm.checkAllowOverdueTodayWithoutStart &&
                task != null &&
                com.example.lousa.model.CalendarScheduleEngine.isScheduledForTodayAndOverdue(task, meta, nowMs)

            if (!isStartedOrPaused && !allowedByOverdueException) {
                return
            }

            val idx = cur.currentStepIndex
            val step = cur.steps.getOrNull(idx)
            if (step != null) {
                // Se ainda não avisou o fim da etapa atual e o tempo chegou -> manda o check-in!
                if (cur.awaitingAnswerForIndex != idx && nowMs >= step.dueAtMs) {
                    val isFollowUp = idx > 0 && cur.awaitingAnswerForIndex == idx - 1
                    val msg = buildCheckInMessage(
                        taskTitle = cur.taskTitle,
                        stepIndex = idx,
                        totalSteps = cur.steps.size,
                        stepLabel = step.label,
                        isFollowUpAfterSilence = isFollowUp,
                    )
                    _activeCheckSession.value = cur.copy(
                        awaitingAnswerForIndex = idx,
                        lastCheckMessage = msg,
                    )
                    deliverCheckMessage(cur.taskTitle, msg, channel, onEmitChat, "Check etapa ${idx + 1}/${cur.steps.size}")
                    return
                }

                // Se ficou em silêncio na etapa atual e já chegou o tempo da etapa seguinte -> avança e acompanha!
                if (cur.awaitingAnswerForIndex == idx) {
                    val nextIdx = idx + 1
                    val nextStep = cur.steps.getOrNull(nextIdx)
                    if (nextStep != null && nowMs >= nextStep.dueAtMs) {
                        val msg = buildCheckInMessage(
                            taskTitle = cur.taskTitle,
                            stepIndex = nextIdx,
                            totalSteps = cur.steps.size,
                            stepLabel = nextStep.label,
                            isFollowUpAfterSilence = true,
                        )
                        _activeCheckSession.value = cur.copy(
                            currentStepIndex = nextIdx,
                            awaitingAnswerForIndex = nextIdx,
                            lastCheckMessage = msg,
                        )
                        deliverCheckMessage(cur.taskTitle, msg, channel, onEmitChat, "Check etapa ${nextIdx + 1}/${cur.steps.size}")
                        return
                    }
                }
            }
        }

        // Exceção configurável: tarefa agendada para hoje cujo horário já passou, mesmo sem timer iniciado
        if (smartAlarm.checkAllowOverdueTodayWithoutStart) {
            val today = todayIsoDate(nowMs)
            val overdue = tasks.firstOrNull { t ->
                if (t.isDeleted || t.isCompleted) return@firstOrNull false
                val m = metadataById[t.id]
                if (isTaskStartedOrPaused(m)) return@firstOrNull false
                val key = "${t.id}@$today"
                if (key in overdueCheckAskedKeys) return@firstOrNull false
                com.example.lousa.model.CalendarScheduleEngine.isScheduledForTodayAndOverdue(t, m, nowMs)
            }
            if (overdue != null) {
                overdueCheckAskedKeys.add("${overdue.id}@$today")
                val meta = metadataById[overdue.id]
                val timeHint = meta?.effectiveStartTimeText()?.takeIf { it.isNotBlank() }?.let { " (marcada para $it)" }.orEmpty()
                val msg = "Modo Check: a tarefa \"${overdue.title}\"$timeHint ainda não foi iniciada e o horário de hoje já passou. Quer que eu inicie o timer agora?"
                deliverCheckMessage(overdue.title, msg, channel, onEmitChat, "Check atraso hoje")
            }
        }
    }

    private fun deliverCheckMessage(
        taskTitle: String,
        message: String,
        channel: CheckModeChannel,
        onEmitChat: (String, String) -> Unit,
        summary: String,
    ) {
        onEmitChat(message, summary)
        val useVoice = channel == CheckModeChannel.CHAT_VOICE || channel == CheckModeChannel.CHAT_VOICE_NOTIF_BG
        val useNotif = channel == CheckModeChannel.CHAT_AND_NOTIF ||
            (channel == CheckModeChannel.CHAT_VOICE_NOTIF_BG && !isAppInForeground())
        if (useVoice) _speechEvents.tryEmit(message)
        if (useNotif) {
            postNotification(
                ctx = context,
                notificationId = (taskTitle + "_check").hashCode(),
                title = "Modo Check · $taskTitle",
                message = message,
            )
        }
    }

    private fun TaskItemEntity.taskIdSafe(fallback: String): String = id.ifBlank { fallback }

    /**
     * Agenda ou cancela um alarme de data/horário via AlarmManager para tocar mesmo em segundo plano.
     */
    fun scheduleDateTimeAlarm(task: FurnitureTaskState, defaultSmart: SmartAlarmSettings = SmartAlarmSettings()) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = task.taskId.hashCode()
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = ACTION_TASK_ALARM
            putExtra(EXTRA_TASK_ID, task.taskId)
            putExtra(EXTRA_TASK_TITLE, task.title)
            putExtra(EXTRA_PLAY_SOUND, task.alarm.playSound)
            putExtra(EXTRA_NOTIFY_PHONE, task.alarm.notifyPhone)
            putExtra(EXTRA_SOUND_REPEAT_MIN, (task.alarm.soundRepeatMinutes ?: defaultSmart.soundRepeatMinutes).coerceIn(0, 120))
            putExtra(EXTRA_NOTIF_REPEAT_MIN, 0)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = task.alarm.scheduledAtMs
        if (!task.alarm.dateTimeEnabled || task.isCompleted || triggerAt == null || triggerAt <= System.currentTimeMillis()) {
            runCatching { alarmManager.cancel(pi) }
            return
        }
        val alreadyFired = task.alarm.lastDateTimeFiredAtMs != null && task.alarm.lastDateTimeFiredAtMs >= triggerAt
        if (!alreadyFired) {
            clearDateTimeAlarmFireKey(task.taskId, triggerAt)
        }
        runCatching {
            scheduleWakeupAlarm(alarmManager, triggerAt, pi)
        }
    }

    /**
     * Agenda ou cancela o alarme do Modo Backtime via AlarmManager para tocar no horário exato
     * mesmo com o app em segundo plano ou em modo Doze.
     */
    fun scheduleBacktimeAlarm(backtime: BacktimeSettings, nowMs: Long = System.currentTimeMillis()) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildBacktimePendingIntent(context, backtime.intervalHours, backtime.tone.label, backtime.alertChannel.name)
        if (!backtime.enabled) {
            runCatching { alarmManager.cancel(pi) }
            return
        }
        val triggerAt = backtime.nextTriggerAtMs(nowMs)?.coerceAtLeast(nowMs + 1_000L) ?: return
        runCatching {
            scheduleWakeupAlarm(alarmManager, triggerAt, pi)
        }
    }

    /**
     * Avalia alarmes de data/horário, alarmes ociosos individuais e alarme ocioso do Modo Diário.
     */
    fun evaluateDueAlarms(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        dailyMode: DailyModeSettings,
        sermonMode: SermonModeSettings,
        smartAlarm: SmartAlarmSettings = SmartAlarmSettings(),
        nowMs: Long = System.currentTimeMillis(),
        onMarkTaskDateTimeFired: (taskId: String, firedAtMs: Long) -> Unit,
        onMarkTaskIdleFired: (taskId: String, firedAtMs: Long) -> Unit,
        onMarkDailyIdleFired: (firedAtMs: Long) -> Unit,
    ) {
        val activeTasks = tasks.filter { !it.isDeleted && !it.isCompleted }

        // 1. Alarmes individuais (data/horário e tempo ocioso)
        for (task in activeTasks) {
            val meta = metadataById[task.id] ?: continue
            val alarm = meta.alarm

            // Data/horário -> dispara Alarme Inteligente completo (1x com dedup em memória + persistência)
            val scheduledAt = alarm.scheduledAtMs
            if (alarm.dateTimeEnabled && scheduledAt != null && nowMs >= scheduledAt) {
                val alreadyFiredForThisTime = alarm.lastDateTimeFiredAtMs != null &&
                    alarm.lastDateTimeFiredAtMs >= scheduledAt
                val activeSameTask = _smartAlarmSession.value?.taskId == task.id
                if (!alreadyFiredForThisTime && !activeSameTask && tryClaimDateTimeAlarmFire(task.id, scheduledAt)) {
                    onMarkTaskDateTimeFired(task.id, nowMs)
                    startSmartAlarm(
                        task = task,
                        meta = meta,
                        allTasks = activeTasks,
                        smartSettings = smartAlarm,
                        nowMs = nowMs,
                    )
                }
            }

            // Tempo ocioso individual
            if (alarm.idleEnabled && !meta.isTimerRunning) {
                val thresholdMs = alarm.idleThresholdMinutes.coerceAtLeast(1) * 60_000L
                val idleMs = meta.idleDurationMs(nowMs)
                val lastFired = alarm.lastIdleFiredAtMs ?: 0L
                if (idleMs >= thresholdMs && (nowMs - lastFired) >= thresholdMs) {
                    onMarkTaskIdleFired(task.id, nowMs)
                    scope.launch {
                        val (title, msg, isSermon) = buildIdleMessage(
                            triggerTask = task,
                            triggerMeta = meta,
                            idleMinutes = idleMs / 60_000L,
                            allTasks = activeTasks,
                            metadataById = metadataById,
                            sermonMode = sermonMode,
                            nowMs = nowMs,
                        )
                        dispatchAlert(
                            title = title,
                            message = msg,
                            playSound = alarm.playSound,
                            voiceAi = alarm.voiceAi,
                            notifyPhone = alarm.notifyPhone,
                            isSermon = isSermon,
                            notificationId = (task.id + "_idle").hashCode(),
                        )
                    }
                }
            }
        }

        // 2. Alarme de tempo ocioso do Modo Diário
        if (dailyMode.enabled && dailyMode.idleAlarmEnabled) {
            val thresholdMs = dailyMode.idleAlarmMinutes.coerceAtLeast(1) * 60_000L
            val dailyIds = dailyMode.dailyTaskIds.toSet()
            val pendingDaily = activeTasks.filter { dailyIds.isEmpty() || it.id in dailyIds }
            val anyRunning = pendingDaily.any { metadataById[it.id]?.isTimerRunning == true }
            if (pendingDaily.isNotEmpty() && !anyRunning) {
                val maxIdleMs = pendingDaily.maxOfOrNull { metadataById[it.id]?.idleDurationMs(nowMs) ?: 0L } ?: 0L
                val lastDailyFired = dailyMode.lastIdleAlarmFiredAtMs ?: 0L
                if (maxIdleMs >= thresholdMs && (nowMs - lastDailyFired) >= thresholdMs) {
                    onMarkDailyIdleFired(nowMs)
                    val topTask = pickPriorityTask(pendingDaily, metadataById, nowMs)
                    scope.launch {
                        val (title, msg, isSermon) = buildIdleMessage(
                            triggerTask = topTask,
                            triggerMeta = topTask?.let { metadataById[it.id] },
                            idleMinutes = maxIdleMs / 60_000L,
                            allTasks = activeTasks,
                            metadataById = metadataById,
                            sermonMode = sermonMode,
                            nowMs = nowMs,
                        )
                        dispatchAlert(
                            title = title,
                            message = msg,
                            playSound = dailyMode.idlePlaySound,
                            voiceAi = dailyMode.idleVoiceAi,
                            notifyPhone = dailyMode.idleNotifyPhone,
                            isSermon = isSermon,
                            notificationId = DAILY_IDLE_NOTIFICATION_ID,
                        )
                    }
                }
            }
        }
    }

    /**
     * Avalia se alguma tarefa em execução atingiu sua duração definida (durationMinutes)
     * e dispara a pergunta de acompanhamento (finalizou? pausa/próxima/continuar/alarme).
     */
    fun evaluateDueDurationAlerts(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        nowMs: Long = System.currentTimeMillis(),
        onMarkFired: (taskId: String, startedAtMs: Long) -> Unit,
        onEmitAssistantMessage: (String) -> Unit,
    ) {
        val activeTasks = tasks.filter { !it.isDeleted && !it.isCompleted }
        for (task in activeTasks) {
            val meta = metadataById[task.id] ?: continue
            val startedAt = meta.runningStartedAtMs ?: continue
            if (!meta.isTimerRunning || meta.durationMinutes <= 0) continue
            if (meta.durationAlertFiredForStartMs == startedAt) continue
            val targetMs = meta.durationMinutes.toLong() * 60_000L
            if (meta.currentElapsedMs(nowMs) >= targetMs) {
                onMarkFired(task.id, startedAt)
                val msg = "O tempo de ${meta.durationMinutes} min da tarefa \"${task.title}\" acabou! Você finalizou a tarefa?"
                _durationFollowUp.value = TaskDurationFollowUp(
                    taskId = task.id,
                    taskTitle = task.title,
                    durationMinutes = meta.durationMinutes,
                    stage = DurationFollowUpStage.ASK_FINISHED,
                    createdAtMs = nowMs,
                )
                onEmitAssistantMessage(msg)
                dispatchAlert(
                    title = "Tempo concluído: ${task.title}",
                    message = msg,
                    playSound = meta.alarm.playSound,
                    voiceAi = true,
                    notifyPhone = true,
                    isSermon = false,
                    notificationId = (task.id + "_duration").hashCode(),
                )
                break
            }
        }
    }

    /**
     * Dispara manualmente um teste real de aviso / Modo Sermão usando as tarefas e toggles atuais.
     */
    fun triggerTestAlarmOrSermon(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        dailyMode: DailyModeSettings,
        sermonMode: SermonModeSettings,
    ) {
        val nowMs = System.currentTimeMillis()
        val pending = tasks.filter { !it.isDeleted && !it.isCompleted }
        val focus = pickPriorityTask(pending, metadataById, nowMs)
        val focusMeta = focus?.let { metadataById[it.id] }
        val idleMins = focusMeta?.let { (it.idleDurationMs(nowMs) / 60_000L).coerceAtLeast(1L) } ?: 15L
        scope.launch {
            val (title, msg, isSermon) = buildIdleMessage(
                triggerTask = focus,
                triggerMeta = focusMeta,
                idleMinutes = idleMins,
                allTasks = pending,
                metadataById = metadataById,
                sermonMode = sermonMode,
                nowMs = nowMs,
            )
            dispatchAlert(
                title = title,
                message = msg,
                playSound = dailyMode.idlePlaySound,
                voiceAi = dailyMode.idleVoiceAi,
                notifyPhone = dailyMode.idleNotifyPhone,
                isSermon = isSermon,
                notificationId = TEST_NOTIFICATION_ID,
            )
        }
    }

    // ------------------------------------------------------------------
    // Modo Backtime enxuto (1 dado pré-selecionado por disparo)
    // ------------------------------------------------------------------

    fun evaluateBacktime(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        dailyMode: DailyModeSettings,
        backtime: BacktimeSettings,
        nowMs: Long = System.currentTimeMillis(),
        onMarkFired: (firedAtMs: Long, nextRotationIndex: Int) -> Unit,
    ) {
        if (!backtime.enabled) return
        val intervalMs = backtime.intervalHours.coerceIn(1, 24) * 3_600_000L
        val lastFired = backtime.lastFiredAtMs ?: nowMs
        if (nowMs - lastFired < intervalMs) return
        triggerBacktimeNow(
            tasks = tasks,
            metadataById = metadataById,
            dailyMode = dailyMode,
            backtime = backtime,
            nowMs = nowMs,
            onMarkFired = onMarkFired,
        )
    }

    fun triggerBacktimeNow(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        dailyMode: DailyModeSettings,
        backtime: BacktimeSettings,
        nowMs: Long = System.currentTimeMillis(),
        onMarkFired: ((firedAtMs: Long, nextRotationIndex: Int) -> Unit)? = null,
    ) {
        val pending = tasks.filter { !it.isDeleted && !it.isCompleted }
        val (datumType, singleFact) = selectSingleBacktimeFact(
            pending = pending,
            metadataById = metadataById,
            dailyMode = dailyMode,
            rotationIndex = backtime.rotationIndex,
            nowMs = nowMs,
        )
        // Regra estrita: só sugere uma task se ela tiver duração média real <= 10 minutos
        val shortTaskTitle = pending
            .firstOrNull { task ->
                val avg = metadataById[task.id]?.averageDurationMs
                avg != null && avg in 1L..TEN_MINUTES_MS
            }
            ?.title

        val nextRotation = (backtime.rotationIndex + 1) % 3
        onMarkFired?.invoke(nowMs, nextRotation)

        val question = "O que você está fazendo agora?"
        val session = BacktimePendingSession(
            id = nowMs,
            datumType = datumType,
            singleFact = singleFact,
            tone = backtime.tone,
            alertChannel = backtime.alertChannel,
            shortTaskTitle = shortTaskTitle,
            question = question,
        )
        _backtimeSession.value = session

        val useVoice = backtime.alertChannel == BacktimeAlertChannel.VOICE || backtime.alertChannel == BacktimeAlertChannel.BOTH
        val useNotif = backtime.alertChannel == BacktimeAlertChannel.NOTIFICATION || backtime.alertChannel == BacktimeAlertChannel.BOTH
        if (useNotif) {
            postNotification(
                ctx = context,
                notificationId = BACKTIME_NOTIFICATION_ID,
                title = "Backtime · ${backtime.tone.label}",
                message = question,
            )
        }
        if (useVoice) {
            _speechEvents.tryEmit(question)
        }
    }

    suspend fun submitBacktimeAnswer(userActivity: String, emitVoice: Boolean = false): String {
        val clean = userActivity.trim()
        val current = _backtimeSession.value ?: return ""
        if (clean.isEmpty()) return ""
        _backtimeSession.value = current.copy(userAnswer = clean, isReplying = true)
        val reply = runCatching {
            generateBacktimeReply(
                current.singleFact,
                current.tone,
                current.shortTaskTitle,
                clean,
            )
        }.getOrElse {
            current.singleFact
        }
        _backtimeSession.value = current.copy(
            userAnswer = clean,
            replyText = reply,
            isReplying = false,
        )
        val useNotif = current.alertChannel == BacktimeAlertChannel.NOTIFICATION || current.alertChannel == BacktimeAlertChannel.BOTH
        val useVoice = emitVoice && (current.alertChannel == BacktimeAlertChannel.VOICE || current.alertChannel == BacktimeAlertChannel.BOTH)
        if (useNotif) {
            postNotification(
                ctx = context,
                notificationId = BACKTIME_NOTIFICATION_ID,
                title = "Backtime · ${current.tone.label}",
                message = reply,
            )
        }
        if (useVoice) {
            _speechEvents.tryEmit(reply)
        }
        return reply
    }

    private fun selectSingleBacktimeFact(
        pending: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        dailyMode: DailyModeSettings,
        rotationIndex: Int,
        nowMs: Long,
    ): Pair<BacktimeDatumType, String> {
        val slot = ((rotationIndex % 3) + 3) % 3
        return when (slot) {
            0 -> {
                val critical = pickPriorityTask(pending, metadataById, nowMs)
                val idleMs = critical?.let {
                    metadataById[it.id]?.idleDurationMs(nowMs)
                        ?: (nowMs - it.createdAtMs).coerceAtLeast(0L)
                } ?: 0L
                val text = if (critical == null) {
                    "Tempo parado da task mais crítica: 0m"
                } else {
                    "Tempo parado da task mais crítica: ${formatLousaDuration(idleMs)}"
                }
                BacktimeDatumType.IDLE_CRITICAL to text
            }
            1 -> {
                val today = todayIsoDate(nowMs)
                val count = when {
                    dailyMode.enabled && dailyMode.dailyTaskIds.isNotEmpty() -> {
                        val dailyIds = dailyMode.dailyTaskIds.toSet()
                        pending.count { it.id in dailyIds }
                    }
                    else -> {
                        val todayDated = pending.count { it.dueDateIso == today }
                        if (todayDated > 0) todayDated else pending.size
                    }
                }
                BacktimeDatumType.PENDING_TODAY to "Pendentes do dia: $count"
            }
            else -> {
                val oldest = pending.minByOrNull { it.createdAtMs }
                val text = if (oldest == null) {
                    "Task mais antiga: nenhuma pendente"
                } else {
                    val days = ((nowMs - oldest.createdAtMs).coerceAtLeast(0L) / 86_400_000L)
                    val dayLabel = if (days == 1L) "1 dia" else "$days dias"
                    "Task mais antiga: \"${oldest.title}\" ($dayLabel)"
                }
                BacktimeDatumType.OLDEST_TASK to text
            }
        }
    }

    private suspend fun buildIdleMessage(
        triggerTask: TaskItemEntity?,
        triggerMeta: FurnitureTaskState?,
        idleMinutes: Long,
        allTasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        sermonMode: SermonModeSettings,
        nowMs: Long,
    ): Triple<String, String, Boolean> {
        val today = todayIsoDate(nowMs)
        if (!sermonMode.enabled) {
            val label = triggerTask?.title ?: "suas tarefas"
            val msg = "Tempo ocioso (${idleMinutes} min): \"$label\" ainda está pendente. Que tal iniciar agora?"
            return Triple("Lembrete de ociosidade", msg, false)
        }

        val parts = mutableListOf<String>()
        var chosenFocus: TaskItemEntity? = triggerTask

        // 1. Consultar agenda fixa por prioridade
        val fixedToday = allTasks
            .filter {
                val meta = metadataById[it.id]
                meta?.scheduleType == TaskScheduleType.FIXED && it.dueDateIso == today
            }
            .sortedByDescending { priorityRank(it.priority) }

        val anyFixed = allTasks
            .filter { metadataById[it.id]?.scheduleType == TaskScheduleType.FIXED }
            .sortedWith(compareBy<TaskItemEntity> { it.dueDateIso ?: "9999-99-99" }.thenByDescending { priorityRank(it.priority) })

        val scheduleTask = fixedToday.firstOrNull() ?: anyFixed.firstOrNull()

        if (sermonMode.checkSchedule) {
            if (scheduleTask != null) {
                chosenFocus = scheduleTask
                val whenText = if (scheduleTask.dueDateIso == today) "para hoje" else "agendada (${scheduleTask.dueDateIso ?: "fixa"})"
                parts.add("Agenda fixa prioritária $whenText: \"${scheduleTask.title}\" (prioridade ${TaskPriority.fromName(scheduleTask.priority).label}).")
            } else {
                parts.add("Nenhuma tarefa fixa pendente na agenda.")
            }
        }

        // 2. Se não tiver agendada (ou usuário marcou), buscar uma task pendente
        if (sermonMode.checkOnePending && (!sermonMode.checkSchedule || scheduleTask == null)) {
            val pendingPick = pickPriorityTask(allTasks, metadataById, nowMs)
            if (pendingPick != null) {
                chosenFocus = chosenFocus ?: pendingPick
                val idleBadge = metadataById[pendingPick.id]?.let {
                    formatShortNegativeIdle(it.idleDurationMs(nowMs))
                } ?: "-${idleMinutes}m"
                parts.add("Tarefa pendente sugerida: \"${pendingPick.title}\" (parada $idleBadge).")
            }
        }

        // 3. Listar as 5 pendentes
        if (sermonMode.listTop5Pending && allTasks.isNotEmpty()) {
            val top5 = allTasks
                .sortedWith(
                    compareByDescending<TaskItemEntity> { priorityRank(it.priority) }
                        .thenByDescending { metadataById[it.id]?.idleDurationMs(nowMs) ?: 0L },
                )
                .take(5)
                .mapIndexed { idx, t -> "${idx + 1}. ${t.title}" }
                .joinToString(", ")
            parts.add("Top ${minOf(5, allTasks.size)} pendentes: $top5.")
        }

        val summaryText = parts.joinToString(" ").ifBlank {
            "Você está há $idleMinutes minutos sem executar \"${triggerTask?.title ?: "suas tarefas"}\"."
        }

        // 4. Toggle separado "Dar sermão"
        return if (sermonMode.giveSermon && chosenFocus != null) {
            val desc = metadataById[chosenFocus.id]?.description?.ifBlank { chosenFocus.notes } ?: chosenFocus.notes
            val sermon = runCatching {
                generateSermonText(chosenFocus.title, desc, idleMinutes, summaryText)
            }.getOrElse {
                "Acorda! Você está adiando \"${chosenFocus.title}\" há $idleMinutes minutos. Essa tarefa é importante para manter sua rotina em dia; se continuar adiando, o atraso acumula e vira estresse depois. Comece agora por 5 minutos!"
            }
            Triple("Modo Sermão: ${chosenFocus.title}", "$summaryText $sermon".trim(), true)
        } else {
            Triple("Modo Sermão · Lembrete", summaryText, true)
        }
    }

    private fun pickPriorityTask(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        nowMs: Long,
    ): TaskItemEntity? = tasks.sortedWith(
        compareByDescending<TaskItemEntity> { priorityRank(it.priority) }
            .thenByDescending { metadataById[it.id]?.idleDurationMs(nowMs) ?: 0L },
    ).firstOrNull()

    private fun priorityRank(raw: String): Int = when (TaskPriority.fromName(raw)) {
        TaskPriority.HIGH -> 3
        TaskPriority.MEDIUM -> 2
        TaskPriority.LOW -> 1
    }

    private fun dispatchAlert(
        title: String,
        message: String,
        playSound: Boolean,
        voiceAi: Boolean,
        notifyPhone: Boolean,
        isSermon: Boolean,
        notificationId: Int,
    ) {
        _activeBanner.value = TaskAlarmBanner(
            title = title,
            message = message,
            isSermon = isSermon,
        )
        if (playSound) {
            playAlarmSoundBriefly(context)
        }
        if (notifyPhone) {
            postNotification(context, notificationId, title, message)
        }
        if (voiceAi) {
            _speechEvents.tryEmit(message)
        }
    }

    private fun playAlarmSoundBriefly(ctx: Context) {
        mainHandler.post {
            runCatching {
                activeRingtone?.let { if (it.isPlaying) it.stop() }
                stopStaticRingtone()
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(ctx, uri) ?: return@runCatching
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { ringtone.isLooping = false }
                }
                activeRingtone = ringtone
                staticActiveRingtone = ringtone
                ringtone.play()
                mainHandler.postDelayed({
                    runCatching {
                        if (activeRingtone === ringtone && ringtone.isPlaying) {
                            ringtone.stop()
                        }
                        if (staticActiveRingtone === ringtone) {
                            staticActiveRingtone = null
                        }
                    }
                }, 4000L)
            }
        }
    }

    private fun stopActiveRingtone() {
        mainHandler.post {
            runCatching {
                activeRingtone?.let { if (it.isPlaying) it.stop() }
                activeRingtone = null
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "chispa_task_alarms"
        const val HIGH_ALARM_CHANNEL_ID = "chispa_smart_alarm_high"
        const val ACTION_TASK_ALARM = "com.example.lousa.ACTION_TASK_ALARM"
        const val ACTION_DISMISS_TASK_ALARM = "com.example.lousa.ACTION_DISMISS_TASK_ALARM"
        const val ACTION_BACKTIME_ALARM = "com.example.lousa.ACTION_BACKTIME_ALARM"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_PLAY_SOUND = "extra_play_sound"
        const val EXTRA_NOTIFY_PHONE = "extra_notify_phone"
        const val EXTRA_SOUND_REPEAT_MIN = "extra_sound_repeat_min"
        const val EXTRA_NOTIF_REPEAT_MIN = "extra_notif_repeat_min"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_BACKTIME_INTERVAL_HOURS = "extra_backtime_interval_hours"
        const val EXTRA_BACKTIME_TONE_LABEL = "extra_backtime_tone_label"
        const val EXTRA_BACKTIME_CHANNEL_NAME = "extra_backtime_channel_name"
        private const val BACKTIME_ALARM_REQ_CODE = 94030
        private const val DAILY_IDLE_NOTIFICATION_ID = 9401
        private const val TEST_NOTIFICATION_ID = 9402
        const val BACKTIME_NOTIFICATION_ID = 9403
        private const val TEN_MINUTES_MS = 10L * 60L * 1000L

        @Volatile
        var staticActiveRingtone: Ringtone? = null

        fun stopStaticRingtone() {
            Handler(Looper.getMainLooper()).post {
                runCatching {
                    staticActiveRingtone?.let { if (it.isPlaying) it.stop() }
                    staticActiveRingtone = null
                }
            }
        }

        @Volatile
        var liveBacktimeTriggerHandler: (() -> Unit)? = null

        @Volatile
        var liveTaskAlarmHandler: ((taskId: String) -> Unit)? = null

        @Volatile
        var liveSmartAlarmDismissHandler: ((taskId: String) -> Unit)? = null

        fun isAppInForeground(): Boolean {
            return runCatching {
                val info = ActivityManager.RunningAppProcessInfo()
                ActivityManager.getMyMemoryState(info)
                info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
                    info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
            }.getOrDefault(false)
        }

        fun scheduleWakeupAlarm(alarmManager: AlarmManager, triggerAtMs: Long, pi: PendingIntent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                val scheduledExact = runCatching {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                }.isSuccess
                if (scheduledExact) return
            }
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }

        fun cancelTaskAlarmNotificationAndPending(ctx: Context, taskId: String) {
            runCatching {
                NotificationManagerCompat.from(ctx).cancel(taskId.hashCode())
            }
            val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val mainPi = PendingIntent.getBroadcast(
                ctx,
                taskId.hashCode(),
                Intent(ctx, TaskAlarmReceiver::class.java).apply { action = ACTION_TASK_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val repeatPi = PendingIntent.getBroadcast(
                ctx,
                (taskId + "_repeat").hashCode(),
                Intent(ctx, TaskAlarmReceiver::class.java).apply { action = ACTION_TASK_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching { alarmManager.cancel(mainPi) }
            runCatching { alarmManager.cancel(repeatPi) }
        }

        fun buildBacktimePendingIntent(
            ctx: Context,
            intervalHours: Int,
            toneLabel: String,
            channelName: String,
        ): PendingIntent {
            val intent = Intent(ctx, TaskAlarmReceiver::class.java).apply {
                action = ACTION_BACKTIME_ALARM
                putExtra(EXTRA_BACKTIME_INTERVAL_HOURS, intervalHours.coerceIn(1, 24))
                putExtra(EXTRA_BACKTIME_TONE_LABEL, toneLabel)
                putExtra(EXTRA_BACKTIME_CHANNEL_NAME, channelName)
            }
            return PendingIntent.getBroadcast(
                ctx,
                BACKTIME_ALARM_REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Alarmes e Modo Sermão",
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply {
                        description = "Lembretes de tarefas agendadas, tempo ocioso e Modo Sermão."
                        enableVibration(true)
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }

        fun ensureHighPriorityAlarmChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (nm.getNotificationChannel(HIGH_ALARM_CHANNEL_ID) == null) {
                    val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    val ch = NotificationChannel(
                        HIGH_ALARM_CHANNEL_ID,
                        "Alarme Inteligente (Tela bloqueada)",
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply {
                        description = "Alertas de alarme inteligente visíveis mesmo com a tela bloqueada."
                        enableVibration(true)
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                        setSound(soundUri, audioAttrs)
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }

        fun postHighPriorityAlarmNotification(
            ctx: Context,
            taskId: String,
            title: String,
            message: String,
            suppressChannelSound: Boolean = false,
        ) {
            ensureHighPriorityAlarmChannel(ctx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    ctx,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentPi = PendingIntent.getActivity(
                ctx,
                taskId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val dismissIntent = Intent(ctx, TaskAlarmReceiver::class.java).apply {
                action = ACTION_DISMISS_TASK_ALARM
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_NOTIFICATION_ID, taskId.hashCode())
            }
            val dismissPi = PendingIntent.getBroadcast(
                ctx,
                (taskId + "_dismiss").hashCode(),
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(ctx, HIGH_ALARM_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setSilent(suppressChannelSound)
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Parar notificação", dismissPi)
                .build()
            runCatching {
                NotificationManagerCompat.from(ctx).notify(taskId.hashCode(), notification)
            }
        }

        fun postNotification(ctx: Context, notificationId: Int, title: String, message: String) {
            ensureChannel(ctx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    ctx,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                ctx,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val dismissIntent = Intent(ctx, TaskAlarmReceiver::class.java).apply {
                action = ACTION_DISMISS_TASK_ALARM
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            val dismissPi = PendingIntent.getBroadcast(
                ctx,
                notificationId + 500_000,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Parar notificação", dismissPi)
                .build()
            runCatching {
                NotificationManagerCompat.from(ctx).notify(notificationId, notification)
            }
        }
    }
}

/**
 * Receiver disparado pelo AlarmManager para alarmes de tarefa, repetição, dispensa e Backtime.
 */
class TaskAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            TaskAlarmSermonEngine.ACTION_DISMISS_TASK_ALARM -> {
                val taskId = intent.getStringExtra(TaskAlarmSermonEngine.EXTRA_TASK_ID).orEmpty()
                val notifId = intent.getIntExtra(TaskAlarmSermonEngine.EXTRA_NOTIFICATION_ID, 0)
                TaskAlarmSermonEngine.stopStaticRingtone()
                if (notifId != 0) {
                    runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
                }
                if (taskId.isNotEmpty()) {
                    TaskAlarmSermonEngine.cancelTaskAlarmNotificationAndPending(context, taskId)
                }
                TaskAlarmSermonEngine.liveSmartAlarmDismissHandler?.invoke(taskId)
                return
            }
            TaskAlarmSermonEngine.ACTION_BACKTIME_ALARM -> {
                val intervalHours = intent.getIntExtra(TaskAlarmSermonEngine.EXTRA_BACKTIME_INTERVAL_HOURS, 2).coerceIn(1, 24)
                val toneLabel = intent.getStringExtra(TaskAlarmSermonEngine.EXTRA_BACKTIME_TONE_LABEL) ?: BacktimeTone.DIRETO.label
                val channelName = intent.getStringExtra(TaskAlarmSermonEngine.EXTRA_BACKTIME_CHANNEL_NAME) ?: BacktimeAlertChannel.BOTH.name
                val channel = runCatching { BacktimeAlertChannel.valueOf(channelName) }.getOrDefault(BacktimeAlertChannel.BOTH)

                val liveHandler = TaskAlarmSermonEngine.liveBacktimeTriggerHandler
                if (liveHandler != null) {
                    liveHandler.invoke()
                    return
                }

                val useNotif = channel == BacktimeAlertChannel.NOTIFICATION || channel == BacktimeAlertChannel.BOTH
                val useVoice = channel == BacktimeAlertChannel.VOICE || channel == BacktimeAlertChannel.BOTH
                if (useVoice) {
                    runCatching {
                        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        val ringtone = RingtoneManager.getRingtone(context, uri)
                        ringtone?.play()
                        Handler(Looper.getMainLooper()).postDelayed(
                            { runCatching { if (ringtone?.isPlaying == true) ringtone.stop() } },
                            2500L,
                        )
                    }
                }
                if (useNotif) {
                    TaskAlarmSermonEngine.postNotification(
                        ctx = context,
                        notificationId = TaskAlarmSermonEngine.BACKTIME_NOTIFICATION_ID,
                        title = "Backtime · $toneLabel",
                        message = "O que você está fazendo agora?",
                    )
                }
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                if (alarmManager != null) {
                    val nextTriggerAt = System.currentTimeMillis() + intervalHours * 3_600_000L
                    val nextPi = TaskAlarmSermonEngine.buildBacktimePendingIntent(context, intervalHours, toneLabel, channel.name)
                    TaskAlarmSermonEngine.scheduleWakeupAlarm(alarmManager, nextTriggerAt, nextPi)
                }
                return
            }
        }

        val title = intent?.getStringExtra(TaskAlarmSermonEngine.EXTRA_TASK_TITLE) ?: "Tarefa"
        val taskId = intent?.getStringExtra(TaskAlarmSermonEngine.EXTRA_TASK_ID) ?: title
        val playSound = intent?.getBooleanExtra(TaskAlarmSermonEngine.EXTRA_PLAY_SOUND, true) ?: true
        val notifyPhone = intent?.getBooleanExtra(TaskAlarmSermonEngine.EXTRA_NOTIFY_PHONE, true) ?: true
        val soundRepeatMin = intent?.getIntExtra(TaskAlarmSermonEngine.EXTRA_SOUND_REPEAT_MIN, 0) ?: 0
        val notifRepeatMin = intent?.getIntExtra(TaskAlarmSermonEngine.EXTRA_NOTIF_REPEAT_MIN, 0) ?: 0

        val liveTaskHandler = TaskAlarmSermonEngine.liveTaskAlarmHandler
        if (liveTaskHandler != null) {
            liveTaskHandler.invoke(taskId)
            return
        }

        // App fechado / tela bloqueada sem processo ativo: toca 1x (sem looping), envia notificação com botão Parar notificação
        if (playSound) {
            runCatching {
                TaskAlarmSermonEngine.stopStaticRingtone()
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                if (ringtone != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        runCatching { ringtone.isLooping = false }
                    }
                    TaskAlarmSermonEngine.staticActiveRingtone = ringtone
                    ringtone.play()
                    Handler(Looper.getMainLooper()).postDelayed(
                        {
                            runCatching {
                                if (ringtone.isPlaying) ringtone.stop()
                                if (TaskAlarmSermonEngine.staticActiveRingtone === ringtone) {
                                    TaskAlarmSermonEngine.staticActiveRingtone = null
                                }
                            }
                        },
                        4000L,
                    )
                }
            }
        }
        if (notifyPhone) {
            TaskAlarmSermonEngine.postHighPriorityAlarmNotification(
                ctx = context,
                taskId = taskId,
                title = "Alarme: $title",
                message = "Hora de executar \"$title\"! Toque para responder ou pare a notificação.",
                suppressChannelSound = playSound,
            )
        }
        // Reagenda via AlarmManager SOMENTE se repetição de som estiver ativada (notificação sempre exibe 1 única vez!)
        if (playSound && soundRepeatMin > 0) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            if (alarmManager != null) {
                val repeatIntent = Intent(context, TaskAlarmReceiver::class.java).apply {
                    action = TaskAlarmSermonEngine.ACTION_TASK_ALARM
                    putExtra(TaskAlarmSermonEngine.EXTRA_TASK_ID, taskId)
                    putExtra(TaskAlarmSermonEngine.EXTRA_TASK_TITLE, title)
                    putExtra(TaskAlarmSermonEngine.EXTRA_PLAY_SOUND, true)
                    putExtra(TaskAlarmSermonEngine.EXTRA_NOTIFY_PHONE, false)
                    putExtra(TaskAlarmSermonEngine.EXTRA_SOUND_REPEAT_MIN, soundRepeatMin)
                    putExtra(TaskAlarmSermonEngine.EXTRA_NOTIF_REPEAT_MIN, 0)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    (taskId + "_repeat").hashCode(),
                    repeatIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                TaskAlarmSermonEngine.scheduleWakeupAlarm(
                    alarmManager,
                    System.currentTimeMillis() + soundRepeatMin * 60_000L,
                    pi,
                )
            }
        }
    }
}
