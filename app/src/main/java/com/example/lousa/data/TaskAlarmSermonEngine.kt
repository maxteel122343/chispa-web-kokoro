package com.example.lousa.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatShortNegativeIdle
import com.example.lousa.model.todayIsoDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _speechEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val speechEvents: SharedFlow<String> = _speechEvents.asSharedFlow()

    init {
        ensureChannel(context)
    }

    fun dismissBanner() {
        _activeBanner.value = null
    }

    fun dismissBacktimeSession() {
        _backtimeSession.value = null
    }

    fun hasAwaitingBacktimeAnswer(): Boolean {
        val s = _backtimeSession.value ?: return false
        return s.replyText == null && !s.isReplying
    }

    /**
     * Agenda ou cancela um alarme de data/horário via AlarmManager para tocar mesmo em segundo plano.
     */
    fun scheduleDateTimeAlarm(task: FurnitureTaskState) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = task.taskId.hashCode()
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = ACTION_TASK_ALARM
            putExtra(EXTRA_TASK_ID, task.taskId)
            putExtra(EXTRA_TASK_TITLE, task.title)
            putExtra(EXTRA_PLAY_SOUND, task.alarm.playSound)
            putExtra(EXTRA_NOTIFY_PHONE, task.alarm.notifyPhone)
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
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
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

            // Data/horário
            val scheduledAt = alarm.scheduledAtMs
            if (alarm.dateTimeEnabled && scheduledAt != null && nowMs >= scheduledAt) {
                val alreadyFiredForThisTime = alarm.lastDateTimeFiredAtMs != null &&
                    alarm.lastDateTimeFiredAtMs >= scheduledAt
                if (!alreadyFiredForThisTime) {
                    onMarkTaskDateTimeFired(task.id, nowMs)
                    val msg = "Alarme da tarefa \"${task.title}\"! Hora de executar esta tarefa."
                    dispatchAlert(
                        title = "Alarme: ${task.title}",
                        message = msg,
                        playSound = alarm.playSound,
                        voiceAi = alarm.voiceAi,
                        notifyPhone = alarm.notifyPhone,
                        isSermon = false,
                        notificationId = task.id.hashCode(),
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
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(ctx, uri) ?: return@runCatching
                ringtone.play()
                mainHandler.postDelayed({ runCatching { if (ringtone.isPlaying) ringtone.stop() } }, 3500L)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "chispa_task_alarms"
        const val ACTION_TASK_ALARM = "com.example.lousa.ACTION_TASK_ALARM"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_PLAY_SOUND = "extra_play_sound"
        const val EXTRA_NOTIFY_PHONE = "extra_notify_phone"
        private const val DAILY_IDLE_NOTIFICATION_ID = 9401
        private const val TEST_NOTIFICATION_ID = 9402
        private const val BACKTIME_NOTIFICATION_ID = 9403
        private const val TEN_MINUTES_MS = 10L * 60L * 1000L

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
                    }
                    nm.createNotificationChannel(ch)
                }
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
            val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching {
                NotificationManagerCompat.from(ctx).notify(notificationId, notification)
            }
        }
    }
}

/**
 * Receiver disparado pelo AlarmManager quando um alarme de data/horário da tarefa chega.
 */
class TaskAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val title = intent?.getStringExtra(TaskAlarmSermonEngine.EXTRA_TASK_TITLE) ?: "Tarefa"
        val taskId = intent?.getStringExtra(TaskAlarmSermonEngine.EXTRA_TASK_ID) ?: title
        val playSound = intent?.getBooleanExtra(TaskAlarmSermonEngine.EXTRA_PLAY_SOUND, true) ?: true
        val notifyPhone = intent?.getBooleanExtra(TaskAlarmSermonEngine.EXTRA_NOTIFY_PHONE, true) ?: true

        if (playSound) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                ringtone?.play()
                Handler(Looper.getMainLooper()).postDelayed(
                    { runCatching { if (ringtone?.isPlaying == true) ringtone.stop() } },
                    3500L,
                )
            }
        }
        if (notifyPhone) {
            TaskAlarmSermonEngine.postNotification(
                ctx = context,
                notificationId = taskId.hashCode(),
                title = "Alarme: $title",
                message = "Hora de executar a tarefa \"$title\"!",
            )
        }
    }
}
