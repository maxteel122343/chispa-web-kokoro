package com.example.overlay

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ChispaApplication
import com.example.MainActivity
import com.example.data.model.KokoroHelpers
import com.example.data.model.LousaBoardPayload
import com.example.data.model.OverlayPanelMode
import com.example.data.model.TaskVoiceStatus
import com.example.data.model.TtsVoiceMode
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceTurnMetrics
import com.example.data.model.VoiceTurnRoute
import com.example.data.remote.KokoroTtsClient
import com.example.data.speech.VoiceSpeechEngine
import com.example.lousa.data.TaskAlarmSermonEngine.SpeakerOwner
import com.example.lousa.ui.FurnitureLousaPanel
import com.example.ui.components.TaskChatPanel
import com.example.ui.components.TaskContinuousVoicePanel
import com.example.ui.components.TasksListPanel
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.ChispaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class TasksOverlayService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val _viewModelStore = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = _viewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var app: ChispaApplication
    private lateinit var speechEngine: VoiceSpeechEngine
    private lateinit var ttsClient: KokoroTtsClient

    private var dockView: ComposeView? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var panelView: ComposeView? = null
    private var panelParams: WindowManager.LayoutParams? = null

    private val _activeMode = MutableStateFlow<OverlayPanelMode?>(null)
    private val _voiceStatus = MutableStateFlow(TaskVoiceStatus.IDLE)
    private val _audioLevel = MutableStateFlow(0f)
    private val _partialTranscript = MutableStateFlow("")
    private val _lastUserText = MutableStateFlow("")
    private val _lastReply = MutableStateFlow("")
    private val _voiceError = MutableStateFlow<String?>(null)
    private val _continuousVoiceActive = MutableStateFlow(false)
    private val _isLousaFullscreen = MutableStateFlow(false)
    private var savedPanelWidth: Int = 0
    private var savedPanelHeight: Int = 0
    private var savedPanelX: Int = 0
    private var savedPanelY: Int = 0
    private var restartVoiceJob: Job? = null
    @Volatile
    private var reopenAfterTts: Boolean = false
    var postTtsReopenDelayMs: Long = DEFAULT_POST_TTS_REOPEN_DELAY_MS
    var postTtsWarmupProtectionMs: Long = DEFAULT_POST_TTS_WARMUP_PROTECTION_MS
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var isDestroying = false

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        app = application as ChispaApplication
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        speechEngine = VoiceSpeechEngine(this)
        ttsClient = KokoroTtsClient(this)

        ensureNotificationChannel()
        startForegroundSafe(withMicrophone = false)

        if (canDrawOverlays(this)) {
            showDockWindow()
            _isRunning.value = true
        } else {
            stopSelf()
        }

        // Fala automaticamente avisos/sermões quando disparados pelo alarme de tempo ocioso ou data/horário
        serviceScope.launch {
            app.tasksRepository.alarmEngine.speechEvents.collect { spoken ->
                _lastReply.value = spoken
                speakAndLoop(spoken)
            }
        }
        // Interrompe imediatamente a fala quando o usuário toca em "Parar notificação" / "Dispensar"
        serviceScope.launch {
            app.tasksRepository.alarmEngine.stopSpeechEvents.collect {
                ttsClient.stopAll()
                app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.OVERLAY)
                if (_voiceStatus.value == TaskVoiceStatus.SPEAKING) {
                    _voiceStatus.value = TaskVoiceStatus.IDLE
                }
            }
        }
        // Garante voz única: se outro emissor assumir a fala, o overlay silencia
        serviceScope.launch {
            app.tasksRepository.alarmEngine.stopOtherSpeakerEvents.collect { newOwner ->
                if (newOwner != SpeakerOwner.OVERLAY) {
                    ttsClient.stopAll()
                    if (_voiceStatus.value == TaskVoiceStatus.SPEAKING) {
                        _voiceStatus.value = TaskVoiceStatus.IDLE
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_OPEN_MODE -> {
                val modeName = intent.getStringExtra(EXTRA_MODE)
                val mode = OverlayPanelMode.entries.firstOrNull { it.name == modeName }
                if (mode != null && canDrawOverlays(this)) {
                    openPanel(mode)
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isDestroying = true
        _isRunning.value = false
        app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.OVERLAY)
        stopContinuousVoice(updateForeground = false)
        removePanelWindow(immediate = true)
        removeDockWindow(immediate = true)
        speechEngine.destroy()
        ttsClient.shutdown()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        _viewModelStore.clear()
        super.onDestroy()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun showDockWindow() {
        if (dockView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            x = 14
            y = 0
        }
        dockParams = params

        val view = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                val activeMode by _activeMode.collectAsStateWithLifecycle()
                val voiceStatus by _voiceStatus.collectAsStateWithLifecycle()
                val continuousActive by _continuousVoiceActive.collectAsStateWithLifecycle()
                ChispaTheme {
                    OverlayDockBar(
                        activeMode = activeMode,
                        continuousVoiceActive = continuousActive,
                        isVoiceActive = voiceStatus == TaskVoiceStatus.LISTENING ||
                            voiceStatus == TaskVoiceStatus.SPEAKING ||
                            voiceStatus == TaskVoiceStatus.THINKING,
                        onSelectMode = { mode ->
                            if (_activeMode.value == mode) {
                                // Closing the modal keeps continuous voice running in the background!
                                closePanel()
                            } else {
                                openPanel(mode)
                            }
                        },
                        onStopVoiceOnly = {
                            stopContinuousVoice(updateForeground = true)
                        },
                        onCloseOverlay = {
                            mainHandler.post { stopSelf() }
                        },
                        onDrag = { dx, dy ->
                            val lp = dockParams ?: return@OverlayDockBar
                            if (dockView !== this || !this.isAttachedToWindow) return@OverlayDockBar
                            val dm = resources.displayMetrics
                            val maxOffsetY = (dm.heightPixels / 2) - (80 * dm.density).roundToInt()
                            lp.x = (lp.x - dx.roundToInt()).coerceIn(0, dm.widthPixels - (56 * dm.density).roundToInt())
                            lp.y = (lp.y + dy.roundToInt()).coerceIn(-maxOffsetY, maxOffsetY)
                            runCatching { windowManager.updateViewLayout(this, lp) }
                        },
                    )
                }
            }
        }
        dockView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun removeDockWindow(immediate: Boolean = false) {
        val view = dockView ?: return
        dockView = null
        dockParams = null
        detachComposeWindow(view, immediate)
    }

    private fun openPanel(mode: OverlayPanelMode) {
        if (mode != OverlayPanelMode.BOARD && _isLousaFullscreen.value) {
            setLousaFullscreen(false)
        }
        _activeMode.value = mode
        ensurePanelWindow(mode)
        // Start continuous hands-free voice when opening Mic if it isn't already running.
        // Switching to Chat/Lousa/Tasks keeps any active voice session alive.
        if (mode == OverlayPanelMode.VOICE && !_continuousVoiceActive.value && hasMicPermission()) {
            startContinuousVoice()
        }
    }

    private fun closePanel() {
        // IMPORTANT: Do NOT stop continuous voice here so the user can keep talking
        // freely with the AI while the modal is closed and only the vertical sidebar stays visible.
        if (_isLousaFullscreen.value) {
            _isLousaFullscreen.value = false
        }
        _activeMode.value = null
        removePanelWindow(immediate = false)
    }

    private fun setLousaFullscreen(enabled: Boolean) {
        val current = _isLousaFullscreen.value
        if (current == enabled) return
        val lp = panelParams ?: run {
            _isLousaFullscreen.value = enabled
            return
        }
        val view = panelView
        if (enabled) {
            savedPanelWidth = lp.width
            savedPanelHeight = lp.height
            savedPanelX = lp.x
            savedPanelY = lp.y
            lp.width = WindowManager.LayoutParams.MATCH_PARENT
            lp.height = WindowManager.LayoutParams.MATCH_PARENT
            lp.x = 0
            lp.y = 0
        } else {
            val dm = resources.displayMetrics
            lp.width = savedPanelWidth.takeIf { it > 0 }
                ?: (dm.widthPixels * 0.92f).roundToInt().coerceAtMost((380 * dm.density).roundToInt())
            lp.height = savedPanelHeight.takeIf { it > 0 }
                ?: (dm.heightPixels * 0.56f).roundToInt().coerceIn(
                    (320 * dm.density).roundToInt(),
                    (520 * dm.density).roundToInt(),
                )
            lp.x = savedPanelX
            lp.y = savedPanelY
        }
        _isLousaFullscreen.value = enabled
        if (view != null && view.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(view, lp) }
        }
    }

    private fun ensurePanelWindow(mode: OverlayPanelMode) {
        val needsKeyboard = mode != OverlayPanelMode.VOICE
        val desiredFlags = if (needsKeyboard) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }

        val existing = panelView
        val existingParams = panelParams
        if (existing != null && existingParams != null) {
            existingParams.flags = desiredFlags
            existingParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            runCatching { windowManager.updateViewLayout(existing, existingParams) }
            return
        }

        val dm = resources.displayMetrics
        val panelWidth = (dm.widthPixels * 0.92f).roundToInt().coerceAtMost((380 * dm.density).roundToInt())
        val panelHeight = (dm.heightPixels * 0.56f).roundToInt().coerceIn(
            (320 * dm.density).roundToInt(),
            (520 * dm.density).roundToInt(),
        )

        val params = WindowManager.LayoutParams(
            panelWidth,
            panelHeight,
            overlayType(),
            desiredFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        panelParams = params

        val view = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                val activeMode by _activeMode.collectAsStateWithLifecycle()
                val tasks by app.tasksRepository.tasksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                val board by app.tasksRepository.boardFlow.collectAsStateWithLifecycle(initialValue = LousaBoardPayload())
                val chatMessages by app.tasksRepository.chatMessages.collectAsStateWithLifecycle()
                val chatBusy by app.tasksRepository.isAssistantBusy.collectAsStateWithLifecycle()
                val lastVoiceMetrics by app.tasksRepository.lastVoiceMetrics.collectAsStateWithLifecycle()
                val prefsState by app.preferencesStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
                val voiceStatus by _voiceStatus.collectAsStateWithLifecycle()
                val audioLevel by _audioLevel.collectAsStateWithLifecycle()
                val partial by _partialTranscript.collectAsStateWithLifecycle()
                val lastUser by _lastUserText.collectAsStateWithLifecycle()
                val lastReply by _lastReply.collectAsStateWithLifecycle()
                val voiceError by _voiceError.collectAsStateWithLifecycle()
                val continuousActive by _continuousVoiceActive.collectAsStateWithLifecycle()
                val isLousaFullscreen by _isLousaFullscreen.collectAsStateWithLifecycle()

                ChispaTheme {
                    Surface(
                        shape = RoundedCornerShape(if (isLousaFullscreen && activeMode == OverlayPanelMode.BOARD) 0.dp else 20.dp),
                        color = ChispaSurface,
                        border = BorderStroke(1.dp, ChispaBorder),
                        shadowElevation = 14.dp,
                    ) {
                        Column {
                            // Panel header with mode tabs + drag + close (escondido na lousa em tela inteira)
                            if (!(isLousaFullscreen && activeMode == OverlayPanelMode.BOARD)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ChispaInk)
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val lp = panelParams ?: return@detectDragGestures
                                            if (panelView !== this@apply || !this@apply.isAttachedToWindow) return@detectDragGestures
                                            lp.x += dragAmount.x.roundToInt()
                                            lp.y += dragAmount.y.roundToInt()
                                            runCatching { windowManager.updateViewLayout(this@apply, lp) }
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        Icons.Default.DragIndicator,
                                        contentDescription = "Mover janela",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = activeMode?.label ?: "Tasks",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { mainHandler.post { closePanel() } },
                                        modifier = Modifier.testTag("overlay_panel_close"),
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Fechar painel",
                                            tint = Color.White,
                                        )
                                    }
                                }
                            }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (activeMode) {
                                    OverlayPanelMode.VOICE -> TaskContinuousVoicePanel(
                                        voiceStatus = voiceStatus,
                                        audioLevel = audioLevel,
                                        partialTranscript = partial,
                                        lastUserText = lastUser,
                                        lastReply = lastReply,
                                        errorMessage = voiceError,
                                        continuousActive = continuousActive,
                                        micPermissionGranted = hasMicPermission(),
                                        onToggleContinuous = {
                                            if (_continuousVoiceActive.value) {
                                                stopContinuousVoice(updateForeground = true)
                                            } else {
                                                startContinuousVoice()
                                            }
                                        },
                                        onRequestMicPermission = { openAppPermissionsScreen() },
                                        onStopVoice = {
                                            ttsClient.stopAll()
                                            speechEngine.stopListening()
                                            if (_continuousVoiceActive.value) {
                                                _voiceStatus.value = TaskVoiceStatus.IDLE
                                                scheduleNextListen(450L)
                                            } else {
                                                _voiceStatus.value = TaskVoiceStatus.IDLE
                                            }
                                        },
                                        onSubmitNow = {
                                            speechEngine.submitPatientUtteranceNow()
                                        },
                                        latencyDebugText = if (prefsState.showVoiceLatencyDebug) {
                                            lastVoiceMetrics?.toCompactBadge()
                                        } else {
                                            null
                                        },
                                    )
                                    OverlayPanelMode.CHAT -> TaskChatPanel(
                                        messages = chatMessages,
                                        isBusy = chatBusy,
                                        onSendMessage = { msg ->
                                            serviceScope.launch { app.tasksRepository.processAssistantInput(msg) }
                                        },
                                        onClearHistory = { app.tasksRepository.clearChatHistory() },
                                    )
                                    OverlayPanelMode.BOARD -> FurnitureLousaPanel(
                                        store = app.tasksRepository.furnitureLousa,
                                        isFullscreen = isLousaFullscreen,
                                        onToggleFullscreen = {
                                            mainHandler.post { setLousaFullscreen(!_isLousaFullscreen.value) }
                                        },
                                        onAiGuidanceSpeak = { guidance ->
                                            serviceScope.launch {
                                                if (_continuousVoiceActive.value) {
                                                    _lastReply.value = guidance
                                                    speakAndLoop(guidance)
                                                }
                                            }
                                        },
                                    )
                                    OverlayPanelMode.TASKS -> {
                                        val lousaState by app.tasksRepository.furnitureLousa.state.collectAsStateWithLifecycle()
                                        val alarmBanner by app.tasksRepository.alarmEngine.activeBanner.collectAsStateWithLifecycle()
                                        val backtimeSession by app.tasksRepository.alarmEngine.backtimeSession.collectAsStateWithLifecycle()
                                        val smartAlarmSession by app.tasksRepository.alarmEngine.smartAlarmSession.collectAsStateWithLifecycle()
                                        val activeCheckSession by app.tasksRepository.alarmEngine.activeCheckSession.collectAsStateWithLifecycle()
                                        val pendingWeekProposal by app.tasksRepository.pendingWeekProposal.collectAsStateWithLifecycle()
                                        val metaMap = androidx.compose.runtime.remember(lousaState) {
                                            app.tasksRepository.furnitureLousa.allMetadataByTaskId()
                                        }
                                        val dailyTaskIdsSet = androidx.compose.runtime.remember(lousaState.dailyMode.dailyTaskIds) {
                                            lousaState.dailyMode.dailyTaskIds.toSet()
                                        }
                                        TasksListPanel(
                                            tasks = tasks,
                                            onCreateTask = { t, n, p ->
                                                serviceScope.launch { app.tasksRepository.createTask(t, n, p) }
                                            },
                                            onUpdateTask = { id, t, n, p ->
                                                serviceScope.launch { app.tasksRepository.updateTask(id, t, n, p) }
                                            },
                                            onToggleCompleted = { task ->
                                                if (task.isCompleted) {
                                                    app.tasksRepository.furnitureLousa.markNotCompleted(task.id)
                                                } else {
                                                    app.tasksRepository.furnitureLousa.markCompleted(task.id)
                                                }
                                                app.tasksRepository.rescheduleAlarmForTask(task.id)
                                            },
                                            onDeleteTask = { id ->
                                                serviceScope.launch { app.tasksRepository.deleteTask(id) }
                                            },
                                            taskMetadataById = metaMap,
                                            onCreateTaskRich = { payload ->
                                                serviceScope.launch {
                                                    val created = app.tasksRepository.createTask(
                                                        title = payload.title,
                                                        notes = payload.description,
                                                        priority = payload.priority,
                                                        dueDateIso = payload.dueDateIso,
                                                    )
                                                    app.tasksRepository.furnitureLousa.applyRichTaskDetails(
                                                        taskId = created.id,
                                                        title = created.title,
                                                        description = payload.description,
                                                        requirements = payload.requirements,
                                                        timerOnClick = payload.timerOnClick,
                                                        doubleClickCompletes = payload.doubleClickCompletes,
                                                        expiresAtDateIso = payload.expiresAtDateIso,
                                                        updateExpiresAt = true,
                                                        scheduleType = payload.scheduleType,
                                                        alarm = payload.alarm,
                                                        durationMinutes = payload.durationMinutes,
                                                        startTimeText = payload.startTimeText,
                                                        recurrence = payload.recurrence,
                                                        categoryId = payload.categoryId,
                                                        updateCategory = true,
                                                        subcategoryId = payload.subcategoryId,
                                                        updateSubcategory = true,
                                                        deadlineAtMs = payload.deadlineAtMs,
                                                        deadlineDateIso = payload.deadlineDateIso,
                                                        deadlineTimeText = payload.deadlineTimeText,
                                                        updateDeadline = true,
                                                        linkingEnabled = payload.linkingEnabled,
                                                        links = payload.links,
                                                        parentTaskId = payload.parentTaskId,
                                                        updateParentTask = true,
                                                        improvementNotes = payload.improvementNotes,
                                                        lockConfig = payload.lockConfig,
                                                    )
                                                    payload.newSubtaskTitles.forEach { subTitle ->
                                                        app.tasksRepository.createSubtask(
                                                            parentTaskId = created.id,
                                                            title = subTitle,
                                                            categoryId = payload.categoryId,
                                                            subcategoryId = payload.subcategoryId,
                                                        )
                                                    }
                                                    app.tasksRepository.rescheduleAlarmForTask(created.id)
                                                }
                                            },
                                            onUpdateTaskRich = { id, payload ->
                                                serviceScope.launch {
                                                    app.tasksRepository.updateTask(
                                                        taskId = id,
                                                        title = payload.title,
                                                        notes = payload.description,
                                                        priority = payload.priority,
                                                        dueDateIso = payload.dueDateIso,
                                                    )
                                                    app.tasksRepository.furnitureLousa.applyRichTaskDetails(
                                                        taskId = id,
                                                        title = payload.title,
                                                        description = payload.description,
                                                        requirements = payload.requirements,
                                                        timerOnClick = payload.timerOnClick,
                                                        doubleClickCompletes = payload.doubleClickCompletes,
                                                        expiresAtDateIso = payload.expiresAtDateIso,
                                                        updateExpiresAt = true,
                                                        scheduleType = payload.scheduleType,
                                                        alarm = payload.alarm,
                                                        durationMinutes = payload.durationMinutes,
                                                        startTimeText = payload.startTimeText,
                                                        recurrence = payload.recurrence,
                                                        categoryId = payload.categoryId,
                                                        updateCategory = true,
                                                        subcategoryId = payload.subcategoryId,
                                                        updateSubcategory = true,
                                                        deadlineAtMs = payload.deadlineAtMs,
                                                        deadlineDateIso = payload.deadlineDateIso,
                                                        deadlineTimeText = payload.deadlineTimeText,
                                                        updateDeadline = true,
                                                        linkingEnabled = payload.linkingEnabled,
                                                        links = payload.links,
                                                        parentTaskId = payload.parentTaskId,
                                                        updateParentTask = true,
                                                        improvementNotes = payload.improvementNotes,
                                                        lockConfig = payload.lockConfig,
                                                    )
                                                    payload.newSubtaskTitles.forEach { subTitle ->
                                                        app.tasksRepository.createSubtask(
                                                            parentTaskId = id,
                                                            title = subTitle,
                                                            categoryId = payload.categoryId,
                                                            subcategoryId = payload.subcategoryId,
                                                        )
                                                    }
                                                    app.tasksRepository.rescheduleAlarmForTask(id)
                                                }
                                            },
                                            onToggleRequirement = { taskId, reqId ->
                                                app.tasksRepository.furnitureLousa.toggleRequirement(taskId, reqId)
                                            },
                                            dailyMode = lousaState.dailyMode,
                                            sermonMode = lousaState.sermonMode,
                                            dailyTaskIds = dailyTaskIdsSet,
                                            alarmBanner = alarmBanner,
                                            onSaveDailyMode = { next -> app.tasksRepository.furnitureLousa.updateDailyMode(next) },
                                            onSaveSermonMode = { next -> app.tasksRepository.furnitureLousa.updateSermonMode(next) },
                                            onTestAlarmOrSermon = { d, s -> app.tasksRepository.triggerTestAlarmOrSermon(d, s) },
                                            onDismissAlarmBanner = { app.tasksRepository.alarmEngine.dismissBanner() },
                                            backtime = lousaState.backtime,
                                            backtimeSession = backtimeSession,
                                            onSaveBacktime = { next -> app.tasksRepository.furnitureLousa.updateBacktimeSettings(next) },
                                            onTestBacktime = { cfg -> app.tasksRepository.triggerTestBacktime(cfg) },
                                            onSubmitBacktimeAnswer = { ans ->
                                                serviceScope.launch { app.tasksRepository.submitBacktimeAnswer(ans, emitVoice = true) }
                                            },
                                            onDismissBacktime = { app.tasksRepository.alarmEngine.dismissBacktimeSession() },
                                            smartAlarm = lousaState.smartAlarm,
                                            smartAlarmSession = smartAlarmSession,
                                            activeCheckSession = activeCheckSession,
                                            onSaveSmartAlarm = { next -> app.tasksRepository.furnitureLousa.updateSmartAlarmSettings(next) },
                                            onTestSmartAlarm = { cfg -> app.tasksRepository.triggerTestSmartAlarm(cfg) },
                                            onReplySmartAlarm = { ans ->
                                                serviceScope.launch { app.tasksRepository.submitSmartAlarmReply(ans, emitVoice = true) }
                                            },
                                            onDismissSmartAlarm = { app.tasksRepository.alarmEngine.dismissSmartAlarm() },
                                            onStopNotification = { app.tasksRepository.alarmEngine.stopNotificationOnly() },
                                            onCompleteCheckStep = { app.tasksRepository.completeCurrentCheckStep() },
                                            onDismissCheckSession = { app.tasksRepository.dismissCheckSession() },
                                            onStartTask = { id -> app.tasksRepository.furnitureLousa.startTask(id) {} },
                                            onPauseTask = { id -> app.tasksRepository.furnitureLousa.stopTask(id) },
                                            onMarkCompleted = { id ->
                                                app.tasksRepository.furnitureLousa.markCompleted(id)
                                                app.tasksRepository.rescheduleAlarmForTask(id)
                                            },
                                            onMarkNotCompleted = { id ->
                                                app.tasksRepository.furnitureLousa.markNotCompleted(id)
                                                app.tasksRepository.rescheduleAlarmForTask(id)
                                            },
                                            onToggleTaskAlarm = { id, dateIso -> app.tasksRepository.toggleTaskAlarm(id, dateIso) },
                                            pendingWeekProposal = pendingWeekProposal,
                                            onConfirmWeekProposal = {
                                                serviceScope.launch { app.tasksRepository.confirmPendingWeekSchedule() }
                                            },
                                            onDismissWeekProposal = { app.tasksRepository.dismissPendingWeekSchedule() },
                                            categories = lousaState.categories,
                                            subcategories = lousaState.subcategories,
                                            onCreateCategory = { name, color -> app.tasksRepository.furnitureLousa.addCategory(name, color) },
                                            onCreateSubcategory = { catId, name, color -> app.tasksRepository.furnitureLousa.addSubcategory(catId, name, color) },
                                            onDeleteCategory = { catId -> app.tasksRepository.furnitureLousa.deleteCategory(catId) },
                                            onDeleteSubcategory = { subId -> app.tasksRepository.furnitureLousa.deleteSubcategory(subId) },
                                            onCreateSubtask = { parentId, subTitle ->
                                                serviceScope.launch { app.tasksRepository.createSubtask(parentId, subTitle) }
                                            },
                                            dailyPacks = lousaState.dailyPacks,
                                            activeDailyPackId = lousaState.activeDailyPackId,
                                            onCreateDailyPack = { name, taskIds, days ->
                                                app.tasksRepository.furnitureLousa.createDailyPack(name, taskIds, days)
                                            },
                                            onUpdateDailyPack = { id, name, taskIds, days ->
                                                app.tasksRepository.furnitureLousa.updateDailyPack(id, name, taskIds, days)
                                            },
                                            onDeleteDailyPack = { id ->
                                                app.tasksRepository.furnitureLousa.deleteDailyPack(id)
                                            },
                                            onActivateDailyPack = { id ->
                                                app.tasksRepository.furnitureLousa.activateDailyPack(id)
                                            },
                                            onDeactivateDailyPackToDefault = {
                                                app.tasksRepository.furnitureLousa.deactivateDailyPackToDefault()
                                            },
                                            pinnedFilterTab = lousaState.pinnedFilterTab,
                                            taskOrderByTab = lousaState.taskOrderByTab,
                                            onSetPinnedFilterTab = { key ->
                                                app.tasksRepository.furnitureLousa.setPinnedFilterTab(key)
                                            },
                                            onToggleTaskPinned = { id ->
                                                app.tasksRepository.furnitureLousa.toggleTaskPinned(id)
                                            },
                                            onAssignTaskCategory = { taskId, catId, subId ->
                                                app.tasksRepository.furnitureLousa.assignTaskCategory(taskId, catId, subId)
                                            },
                                            onMoveTaskInTabOrder = { tabKey, visibleIds, taskId, dir ->
                                                app.tasksRepository.furnitureLousa.moveTaskInTabOrder(tabKey, visibleIds, taskId, dir)
                                            },
                                            pointsSummary = lousaState.points,
                                            onAddRequirement = { taskId, text, type ->
                                                app.tasksRepository.furnitureLousa.addRequirementToTask(taskId, text, type)
                                            },
                                            onRemoveRequirement = { taskId, reqId ->
                                                app.tasksRepository.furnitureLousa.removeRequirementFromTask(taskId, reqId)
                                            },
                                            onAddImprovementNote = { taskId, text ->
                                                app.tasksRepository.furnitureLousa.addImprovementNote(taskId, text)
                                            },
                                            onRemoveImprovementNote = { taskId, noteId ->
                                                app.tasksRepository.furnitureLousa.removeImprovementNote(taskId, noteId)
                                            },
                                            onUnlockTask = { taskId ->
                                                app.tasksRepository.furnitureLousa.unlockTask(taskId)
                                            },
                                            onPostponeTask = { taskId ->
                                                app.tasksRepository.furnitureLousa.postponeTask(taskId)
                                            },
                                            onUpdateLockConfig = { taskId, cfg ->
                                                app.tasksRepository.furnitureLousa.updateTaskLockConfig(taskId, cfg)
                                            },
                                        )
                                    }
                                    null -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
        panelView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun removePanelWindow(immediate: Boolean = false) {
        val view = panelView ?: return
        panelView = null
        panelParams = null
        detachComposeWindow(view, immediate)
    }

    private fun detachComposeWindow(view: ComposeView, immediate: Boolean) {
        view.visibility = View.GONE
        val action = Runnable {
            runCatching { view.disposeComposition() }
            runCatching {
                if (view.isAttachedToWindow) {
                    windowManager.removeView(view)
                }
            }
        }
        if (immediate) {
            action.run()
        } else {
            mainHandler.post(action)
        }
    }

    // Continuous hands-free voice loop (never touches VoiceHomeScreen click-to-talk)
    private fun startContinuousVoice() {
        if (!hasMicPermission()) {
            _voiceError.value = "Permissão de microfone negada. Libere nas configurações do Chispa."
            return
        }
        startForegroundSafe(withMicrophone = true)
        _continuousVoiceActive.value = true
        _voiceError.value = null
        reopenAfterTts = false
        // Pré-aquece e mantém servidor Kokoro e API do Qwen acordados enquanto o modo voz contínuo estiver ativo
        app.apiClient.startKeepAlive(serviceScope, owner = "overlay")
        serviceScope.launch {
            val prefs = app.preferencesStore.current()
            if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                ttsClient.startKeepAlive(serviceScope)
            }
        }
        listenNextTurn()
    }

    private fun stopContinuousVoice(updateForeground: Boolean = true) {
        _continuousVoiceActive.value = false
        reopenAfterTts = false
        restartVoiceJob?.cancel()
        restartVoiceJob = null
        app.apiClient.stopKeepAlive(owner = "overlay")
        ttsClient.stopKeepAlive()
        speechEngine.stopListening()
        ttsClient.stopAll()
        app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.OVERLAY)
        _voiceStatus.value = TaskVoiceStatus.IDLE
        _audioLevel.value = 0f
        _partialTranscript.value = ""
        if (updateForeground && !isDestroying) {
            startForegroundSafe(withMicrophone = false)
        }
    }

    private fun listenNextTurn() {
        if (!_continuousVoiceActive.value) return
        // Never interrupt AI thinking/speaking or pick up speaker echo.
        if (_voiceStatus.value == TaskVoiceStatus.SPEAKING || _voiceStatus.value == TaskVoiceStatus.THINKING) {
            return
        }
        _voiceStatus.value = TaskVoiceStatus.LISTENING
        _partialTranscript.value = ""
        serviceScope.launch {
            if (!_continuousVoiceActive.value ||
                _voiceStatus.value == TaskVoiceStatus.SPEAKING ||
                _voiceStatus.value == TaskVoiceStatus.THINKING
            ) {
                return@launch
            }
            val prefs = app.preferencesStore.current()
            val profile = prefs.voiceSilenceProfile
            val langTag = normalizeSpeechLang(prefs.effectiveExplanationLanguageCode())
            val applyWarmup = reopenAfterTts
            reopenAfterTts = false
            speechEngine.startListening(
                bcp47 = langTag,
                autoSubmitOnSilence = true,
                silenceMs = profile.silenceMs,
                patientUtteranceMode = profile.patientMode,
                silenceProfile = profile,
                muteCueSounds = prefs.muteVoiceCueSounds,
                warmupProtectionMs = if (applyWarmup) postTtsWarmupProtectionMs.coerceIn(0L, 600L) else 0L,
                enableLatencyDebugLog = prefs.showVoiceLatencyDebug,
                onPartial = { p -> _partialTranscript.value = p },
                onFinal = { finalText ->
                    val sttEndMs = System.currentTimeMillis()
                    val lastActivity = speechEngine.lastSpeechActivityTimestampMs()
                    val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
                    _partialTranscript.value = ""
                    if (finalText.isNotBlank() && _continuousVoiceActive.value) {
                        handleVoiceUtterance(finalText, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
                    } else if (_continuousVoiceActive.value) {
                        _voiceStatus.value = TaskVoiceStatus.IDLE
                        scheduleNextListen(450L)
                    }
                },
                onLevel = { lvl -> _audioLevel.value = lvl },
                onError = { msg, fatal ->
                    _voiceError.value = msg
                    if (fatal) {
                        stopContinuousVoice()
                    } else {
                        _voiceStatus.value = TaskVoiceStatus.IDLE
                        scheduleNextListen(900L)
                    }
                },
                onEnd = { hadPartial ->
                    if (_continuousVoiceActive.value &&
                        _voiceStatus.value != TaskVoiceStatus.THINKING &&
                        _voiceStatus.value != TaskVoiceStatus.SPEAKING
                    ) {
                        val buffered = _partialTranscript.value.trim()
                        val sttEndMs = System.currentTimeMillis()
                        val lastActivity = speechEngine.lastSpeechActivityTimestampMs()
                        val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
                        _partialTranscript.value = ""
                        if (hadPartial && buffered.isNotBlank()) {
                            handleVoiceUtterance(buffered, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
                        } else {
                            _voiceStatus.value = TaskVoiceStatus.IDLE
                            scheduleNextListen(450L)
                        }
                    }
                },
            )
        }
    }

    private fun handleVoiceUtterance(
        text: String,
        sttFinalizeMs: Long? = null,
        turnStartMs: Long = System.currentTimeMillis(),
    ) {
        speechEngine.stopListening()
        speechEngine.releaseMediaMuteNow()
        _lastUserText.value = text
        _voiceStatus.value = TaskVoiceStatus.THINKING
        _voiceError.value = null
        serviceScope.launch {
            val prefs = app.preferencesStore.current()
            val langCode = prefs.effectiveExplanationLanguageCode()
            val voiceId = KokoroHelpers.resolveDefaultTutorVoice(
                availableVoices = emptyList(),
                explanationLanguageCode = langCode,
                savedTutorVoiceId = prefs.tutorKokoroVoiceId,
            ) ?: KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID

            var firstSentenceEnqueuedMs: Long? = null
            var firstAudioStartedMs: Long? = null
            var capturedRoute: VoiceTurnRoute = VoiceTurnRoute.AI_STREAM
            var capturedTtft: Long? = null
            var capturedRetry = false
            var stopAfterTurn = false

            app.tasksRepository.alarmEngine.claimSpeaker(SpeakerOwner.OVERLAY)
            val session = if (_continuousVoiceActive.value) {
                ttsClient.openProgressiveSession(
                    scope = serviceScope,
                    languageCode = normalizeSpeechLang(langCode),
                    voiceMode = prefs.ttsVoiceMode,
                    kokoroVoiceId = voiceId,
                    speechSpeed = prefs.effectiveVoiceSpeed(),
                    onStarted = {
                        val now = System.currentTimeMillis()
                        if (firstAudioStartedMs == null) {
                            firstAudioStartedMs = now
                            val ttsMs = firstSentenceEnqueuedMs?.let { (now - it).coerceAtLeast(0L) }
                            val totalMs = (now - turnStartMs).coerceAtLeast(0L) + (sttFinalizeMs ?: 0L)
                            app.tasksRepository.updateLastVoiceMetrics(
                                VoiceTurnMetrics(
                                    route = capturedRoute,
                                    sttFinalizeMs = sttFinalizeMs,
                                    aiFirstTokenMs = capturedTtft,
                                    kokoroFirstAudioMs = ttsMs,
                                    totalLatencyMs = totalMs,
                                    segmentCount = 1,
                                    jsonRetryTriggered = capturedRetry,
                                ),
                            )
                        }
                        _voiceStatus.value = TaskVoiceStatus.SPEAKING
                        app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
                    },
                    onFinished = { segCount ->
                        val now = System.currentTimeMillis()
                        val ttsMs = if (firstAudioStartedMs != null && firstSentenceEnqueuedMs != null) {
                            (firstAudioStartedMs!! - firstSentenceEnqueuedMs!!).coerceAtLeast(0L)
                        } else {
                            null
                        }
                        val totalMs = ((firstAudioStartedMs ?: now) - turnStartMs).coerceAtLeast(0L) + (sttFinalizeMs ?: 0L)
                        app.tasksRepository.updateLastVoiceMetrics(
                            VoiceTurnMetrics(
                                route = capturedRoute,
                                sttFinalizeMs = sttFinalizeMs,
                                aiFirstTokenMs = capturedTtft,
                                kokoroFirstAudioMs = ttsMs,
                                totalLatencyMs = totalMs,
                                segmentCount = segCount,
                                jsonRetryTriggered = capturedRetry,
                            ),
                        )
                        app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                        if (stopAfterTurn) {
                            stopContinuousVoice(updateForeground = true)
                        } else {
                            _voiceStatus.value = TaskVoiceStatus.IDLE
                            // Warmup delay configurável (280–400 ms) para evitar eco/corte do início ao reabrir o mic.
                            reopenAfterTts = true
                            scheduleNextListen(postTtsReopenDelayMs.coerceIn(280L, 400L))
                        }
                    },
                    onError = { errMsg ->
                        // Mantém Kokoro como voz única conforme decisão do usuário (não troca para voz do sistema)
                        Log.w("TasksOverlayService", "Kokoro TTS error: $errMsg")
                        _voiceError.value = errMsg
                        app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                        if (stopAfterTurn) {
                            stopContinuousVoice(updateForeground = true)
                        } else {
                            _voiceStatus.value = TaskVoiceStatus.IDLE
                            scheduleNextListen(900L)
                        }
                    },
                )
            } else {
                null
            }

            val turnResult = runCatching {
                app.tasksRepository.processVoiceTurnStreaming(
                    userText = text,
                    onFirstToken = {},
                    onSentence = { sentence ->
                        if (firstSentenceEnqueuedMs == null) {
                            firstSentenceEnqueuedMs = System.currentTimeMillis()
                        }
                        session?.enqueueSegment(sentence)
                    },
                )
            }.getOrElse {
                val fallback = "Desculpe, houve um erro ao processar sua fala."
                if (firstSentenceEnqueuedMs == null) firstSentenceEnqueuedMs = System.currentTimeMillis()
                session?.enqueueSegment(fallback)
                com.example.data.repository.TasksRepository.VoiceTurnResult(
                    reply = fallback,
                    route = VoiceTurnRoute.LOCAL_FAST_PATH,
                    aiFirstTokenMs = null,
                )
            }

            capturedRoute = turnResult.route
            capturedTtft = turnResult.aiFirstTokenMs
            capturedRetry = turnResult.jsonRetryTriggered
            stopAfterTurn = turnResult.stopContinuousVoice
            _lastReply.value = turnResult.reply

            if (firstAudioStartedMs != null) {
                val ttsMs = firstSentenceEnqueuedMs?.let { (firstAudioStartedMs!! - it).coerceAtLeast(0L) }
                val totalMs = (firstAudioStartedMs!! - turnStartMs).coerceAtLeast(0L) + (sttFinalizeMs ?: 0L)
                app.tasksRepository.updateLastVoiceMetrics(
                    VoiceTurnMetrics(
                        route = capturedRoute,
                        sttFinalizeMs = sttFinalizeMs,
                        aiFirstTokenMs = capturedTtft,
                        kokoroFirstAudioMs = ttsMs,
                        totalLatencyMs = totalMs,
                        segmentCount = session?.enqueuedCount()?.coerceAtLeast(1) ?: 1,
                        jsonRetryTriggered = capturedRetry,
                    ),
                )
            }

            if (!_continuousVoiceActive.value) {
                session?.cancel()
                _voiceStatus.value = TaskVoiceStatus.IDLE
                return@launch
            }

            // Fecha entrada da fila progressiva para concluir após reproduzir a última frase
            session?.markInputComplete()
        }
    }

    private suspend fun speakAndLoop(text: String) {
        speechEngine.stopListening()
        speechEngine.releaseMediaMuteNow()
        val prefs = app.preferencesStore.current()
        val langCode = prefs.effectiveExplanationLanguageCode()
        val voiceId = KokoroHelpers.resolveDefaultTutorVoice(
            availableVoices = emptyList(),
            explanationLanguageCode = langCode,
            savedTutorVoiceId = prefs.tutorKokoroVoiceId,
        ) ?: KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID
        _voiceStatus.value = TaskVoiceStatus.SPEAKING
        app.tasksRepository.alarmEngine.claimSpeaker(SpeakerOwner.OVERLAY)
        app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
        ttsClient.speak(
            scope = serviceScope,
            text = text,
            languageCode = normalizeSpeechLang(langCode),
            voiceMode = prefs.ttsVoiceMode,
            kokoroVoiceId = voiceId,
            speechSpeed = prefs.effectiveVoiceSpeed(),
            onStarted = {
                _voiceStatus.value = TaskVoiceStatus.SPEAKING
                app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
            },
            onFinished = {
                app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                _voiceStatus.value = TaskVoiceStatus.IDLE
                reopenAfterTts = true
                scheduleNextListen(postTtsReopenDelayMs.coerceIn(280L, 400L))
            },
            onError = { errMsg ->
                Log.w("TasksOverlayService", "Kokoro TTS error: $errMsg")
                _voiceError.value = "Kokoro falhou — usando voz do sistema. ($errMsg)"
                // Fall back to system TTS once even when continuous voice is off (e.g. alarms/Backtime)
                if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                    ttsClient.speak(
                        scope = serviceScope,
                        text = text,
                        languageCode = normalizeSpeechLang(langCode),
                        voiceMode = TtsVoiceMode.SYSTEM,
                        kokoroVoiceId = null,
                        speechSpeed = prefs.effectiveVoiceSpeed(),
                        onStarted = {
                            app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
                        },
                        onFinished = {
                            app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                            _voiceStatus.value = TaskVoiceStatus.IDLE
                            scheduleNextListen(550L)
                        },
                        onError = { sysErr ->
                            app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                            Log.e("TasksOverlayService", "System TTS fallback error: $sysErr")
                            _voiceError.value = sysErr
                            _voiceStatus.value = TaskVoiceStatus.IDLE
                            scheduleNextListen(650L)
                        },
                    )
                } else {
                    app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                    _voiceStatus.value = TaskVoiceStatus.IDLE
                    scheduleNextListen(650L)
                }
            },
        )
    }

    private fun scheduleNextListen(delayMs: Long) {
        restartVoiceJob?.cancel()
        if (!_continuousVoiceActive.value) {
            _voiceStatus.value = TaskVoiceStatus.IDLE
            return
        }
        restartVoiceJob = serviceScope.launch {
            delay(delayMs)
            if (_continuousVoiceActive.value) {
                listenNextTurn()
            }
        }
    }

    private fun normalizeSpeechLang(raw: String): String = when (raw.trim().lowercase()) {
        "pt", "pt-br" -> "pt-BR"
        "pt-pt" -> "pt-PT"
        "en", "en-us" -> "en-US"
        "en-gb" -> "en-GB"
        "es" -> "es-ES"
        "fr" -> "fr-FR"
        else -> raw.trim().ifEmpty { "pt-BR" }
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun openAppPermissionsScreen() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun attachLifecycleOwners(view: ComposeView) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Chispa Tasks / Lousa Overlay",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Mantém o overlay flutuante de tarefas, lousa e voz ativo."
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TasksOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Chispa Tasks / Lousa ativo")
            .setContentText("Overlay flutuante pronto: voz, chat, lousa e tarefas.")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Fechar", stopIntent)
            .build()
    }

    private fun startForegroundSafe(withMicrophone: Boolean) {
        if (isDestroying) return
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fgsType = if (withMicrophone && hasMicPermission()) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            runCatching { startForeground(NOTIFICATION_ID, notification, fgsType) }
                .onFailure {
                    runCatching {
                        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                    }
                }
        } else {
            runCatching { startForeground(NOTIFICATION_ID, notification) }
        }
    }

    companion object {
        private const val CHANNEL_ID = "chispa_tasks_overlay_channel"
        private const val NOTIFICATION_ID = 4401
        private const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        private const val ACTION_OPEN_MODE = "com.example.overlay.ACTION_OPEN_MODE"
        private const val EXTRA_MODE = "extra_mode"
        const val DEFAULT_POST_TTS_REOPEN_DELAY_MS = 340L
        const val DEFAULT_POST_TTS_WARMUP_PROTECTION_MS = 340L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlays(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }

        fun start(context: Context, initialMode: OverlayPanelMode? = null) {
            val intent = Intent(context, TasksOverlayService::class.java).apply {
                if (initialMode != null) {
                    action = ACTION_OPEN_MODE
                    putExtra(EXTRA_MODE, initialMode.name)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TasksOverlayService::class.java))
        }
    }
}

@Composable
private fun OverlayDockBar(
    activeMode: OverlayPanelMode?,
    continuousVoiceActive: Boolean,
    isVoiceActive: Boolean,
    onSelectMode: (OverlayPanelMode) -> Unit,
    onStopVoiceOnly: () -> Unit,
    onCloseOverlay: () -> Unit,
    onDrag: (Float, Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ChispaInk.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.dp,
            color = if (continuousVoiceActive) Color(0xFF22C55E).copy(alpha = 0.72f) else ChispaSpark.copy(alpha = 0.5f),
        ),
        shadowElevation = 12.dp,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(horizontal = 2.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = "Arrastar barra lateral",
                tint = Color(0xFF64748B),
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .size(16.dp),
            )
            DockIconButton(
                icon = Icons.Default.Mic,
                description = if (continuousVoiceActive) "Voz contínua ativa — toque para abrir ou minimizar painel" else "Voz contínua IA",
                selected = activeMode == OverlayPanelMode.VOICE || continuousVoiceActive,
                highlightColor = if (continuousVoiceActive || isVoiceActive) Color(0xFF22C55E) else ChispaSpark,
                onClick = { onSelectMode(OverlayPanelMode.VOICE) },
                testTag = "overlay_dock_mic",
            )
            if (continuousVoiceActive) {
                IconButton(
                    onClick = onStopVoiceOnly,
                    modifier = Modifier.testTag("overlay_dock_stop_voice"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .background(color = Color(0xFFDC2626).copy(alpha = 0.88f), shape = CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MicOff,
                            contentDescription = "Encerrar voz contínua",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            DockIconButton(
                icon = Icons.Default.ChatBubble,
                description = "Chat de tarefas",
                selected = activeMode == OverlayPanelMode.CHAT,
                highlightColor = ChispaSpark,
                onClick = { onSelectMode(OverlayPanelMode.CHAT) },
                testTag = "overlay_dock_chat",
            )
            DockIconButton(
                icon = Icons.Default.Dashboard,
                description = "Lousa",
                selected = activeMode == OverlayPanelMode.BOARD,
                highlightColor = ChispaSpark,
                onClick = { onSelectMode(OverlayPanelMode.BOARD) },
                testTag = "overlay_dock_board",
            )
            DockIconButton(
                icon = Icons.Default.Checklist,
                description = "Lista de tarefas",
                selected = activeMode == OverlayPanelMode.TASKS,
                highlightColor = ChispaSpark,
                onClick = { onSelectMode(OverlayPanelMode.TASKS) },
                testTag = "overlay_dock_tasks",
            )
            HorizontalDivider(
                color = Color(0xFF334155),
                thickness = 1.dp,
                modifier = Modifier
                    .width(24.dp)
                    .padding(vertical = 2.dp),
            )
            IconButton(
                onClick = onCloseOverlay,
                modifier = Modifier.testTag("overlay_dock_close"),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Fechar overlay",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    description: String,
    selected: Boolean,
    highlightColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = if (selected) highlightColor else Color.Transparent,
                    shape = CircleShape,
                ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (selected) Color.White else ChispaSparkSoft,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
