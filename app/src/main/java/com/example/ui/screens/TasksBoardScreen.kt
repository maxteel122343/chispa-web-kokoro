package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ChispaApplication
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
import com.example.overlay.TasksOverlayService
import com.example.lousa.data.TaskAlarmSermonEngine.SpeakerOwner
import com.example.lousa.ui.FurnitureLousaPanel
import com.example.ui.components.ChispaCard
import com.example.ui.components.TaskChatPanel
import com.example.ui.components.TaskContinuousVoicePanel
import com.example.ui.components.TasksListPanel
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TasksBoardScreen(
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as ChispaApplication }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val tasks by app.tasksRepository.tasksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val board by app.tasksRepository.boardFlow.collectAsStateWithLifecycle(initialValue = LousaBoardPayload())
    val chatMessages by app.tasksRepository.chatMessages.collectAsStateWithLifecycle()
    val chatBusy by app.tasksRepository.isAssistantBusy.collectAsStateWithLifecycle()
    val isSyncing by app.tasksRepository.isSyncing.collectAsStateWithLifecycle()
    val syncStatus by app.tasksRepository.syncStatus.collectAsStateWithLifecycle()
    val overlayRunning by TasksOverlayService.isRunning.collectAsStateWithLifecycle()
    val lastVoiceMetrics by app.tasksRepository.lastVoiceMetrics.collectAsStateWithLifecycle()
    val prefsState by app.preferencesStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())

    var selectedMode by remember { mutableStateOf(OverlayPanelMode.TASKS) }
    var isLousaFullscreen by remember { mutableStateOf(false) }
    var canOverlay by remember { mutableStateOf(TasksOverlayService.canDrawOverlays(context)) }
    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }

    // Dedicated in-screen continuous voice state (never touches VoiceHomeScreen click-to-talk)
    val inScreenSpeech = remember(context) { VoiceSpeechEngine(context.applicationContext) }
    val inScreenTts = remember(context) { KokoroTtsClient(context.applicationContext) }
    var voiceStatus by remember { mutableStateOf(TaskVoiceStatus.IDLE) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var partialTranscript by remember { mutableStateOf("") }
    var lastUserText by remember { mutableStateOf("") }
    var lastReply by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var continuousActive by remember { mutableStateOf(false) }

    fun stopInScreenVoice() {
        continuousActive = false
        inScreenTts.stopKeepAlive()
        inScreenSpeech.stopListening()
        inScreenTts.stopAll()
        app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.MAIN_SCREEN)
        voiceStatus = TaskVoiceStatus.IDLE
        audioLevel = 0f
        partialTranscript = ""
    }

    fun startInScreenListen() {
        if (!continuousActive) return
        if (voiceStatus == TaskVoiceStatus.SPEAKING || voiceStatus == TaskVoiceStatus.THINKING) return
        voiceStatus = TaskVoiceStatus.LISTENING
        partialTranscript = ""
        scope.launch {
            if (!continuousActive || voiceStatus == TaskVoiceStatus.SPEAKING || voiceStatus == TaskVoiceStatus.THINKING) {
                return@launch
            }
            val prefs = app.preferencesStore.current()
            val profile = prefs.voiceSilenceProfile
            val langTag = when (prefs.effectiveExplanationLanguageCode().lowercase()) {
                "pt", "pt-br" -> "pt-BR"
                "en", "en-us" -> "en-US"
                "en-gb" -> "en-GB"
                else -> prefs.effectiveExplanationLanguageCode().ifBlank { "pt-BR" }
            }
            fun processCapturedUtterance(
                finalText: String,
                sttFinalizeMs: Long? = null,
                turnStartMs: Long = System.currentTimeMillis(),
            ) {
                inScreenSpeech.stopListening()
                inScreenSpeech.releaseMediaMuteNow()
                lastUserText = finalText
                voiceStatus = TaskVoiceStatus.THINKING
                voiceError = null
                scope.launch {
                    if (!continuousActive) {
                        voiceStatus = TaskVoiceStatus.IDLE
                        return@launch
                    }
                    if (TasksOverlayService.isRunning.value) {
                        voiceStatus = TaskVoiceStatus.IDLE
                        return@launch
                    }
                    val voiceId = KokoroHelpers.resolveDefaultTutorVoice(
                        availableVoices = emptyList(),
                        explanationLanguageCode = prefs.effectiveExplanationLanguageCode(),
                        savedTutorVoiceId = prefs.tutorKokoroVoiceId,
                    ) ?: KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID

                    var firstSentenceEnqueuedMs: Long? = null
                    var firstAudioStartedMs: Long? = null
                    var capturedRoute: VoiceTurnRoute = VoiceTurnRoute.AI_STREAM
                    var capturedTtft: Long? = null
                    var capturedRetry = false
                    var stopAfterTurn = false

                    app.tasksRepository.alarmEngine.claimSpeaker(SpeakerOwner.MAIN_SCREEN)
                    val session = inScreenTts.openProgressiveSession(
                        scope = scope,
                        languageCode = langTag,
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
                            voiceStatus = TaskVoiceStatus.SPEAKING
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
                            app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.MAIN_SCREEN)
                            if (stopAfterTurn) {
                                stopInScreenVoice()
                            } else {
                                voiceStatus = TaskVoiceStatus.IDLE
                                scope.launch {
                                    delay(380L)
                                    if (continuousActive) startInScreenListen()
                                }
                            }
                        },
                        onError = { errMsg ->
                            // Sempre aguarda/preserva Kokoro na conversa contínua (não troca automaticamente para voz do sistema)
                            Log.w("TasksBoardScreen", "Kokoro TTS error in voice loop: $errMsg")
                            voiceError = errMsg
                            app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.MAIN_SCREEN)
                            if (stopAfterTurn) {
                                stopInScreenVoice()
                            } else {
                                voiceStatus = TaskVoiceStatus.IDLE
                                scope.launch {
                                    delay(900L)
                                    if (continuousActive) startInScreenListen()
                                }
                            }
                        },
                    )

                    val turnResult = runCatching {
                        app.tasksRepository.processVoiceTurnStreaming(
                            userText = finalText,
                            onFirstToken = {},
                            onSentence = { sentence ->
                                if (firstSentenceEnqueuedMs == null) {
                                    firstSentenceEnqueuedMs = System.currentTimeMillis()
                                }
                                session.enqueueSegment(sentence)
                            },
                        )
                    }.getOrElse {
                        val fallback = "Desculpe, houve um erro ao processar sua fala."
                        if (firstSentenceEnqueuedMs == null) firstSentenceEnqueuedMs = System.currentTimeMillis()
                        session.enqueueSegment(fallback)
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
                    lastReply = turnResult.reply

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
                                segmentCount = session.enqueuedCount().coerceAtLeast(1),
                                jsonRetryTriggered = capturedRetry,
                            ),
                        )
                    }

                    if (!continuousActive) {
                        session.cancel()
                        voiceStatus = TaskVoiceStatus.IDLE
                        return@launch
                    }

                    session.markInputComplete()
                }
            }
            inScreenSpeech.startListening(
                bcp47 = langTag,
                autoSubmitOnSilence = true,
                silenceMs = profile.silenceMs,
                patientUtteranceMode = profile.patientMode,
                silenceProfile = profile,
                muteCueSounds = prefs.muteVoiceCueSounds,
                enableLatencyDebugLog = prefs.showVoiceLatencyDebug,
                onPartial = { p -> partialTranscript = p },
                onFinal = { finalText ->
                    val sttEndMs = System.currentTimeMillis()
                    val lastActivity = inScreenSpeech.lastSpeechActivityTimestampMs()
                    val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
                    partialTranscript = ""
                    if (finalText.isNotBlank() && continuousActive) {
                        processCapturedUtterance(finalText, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
                    } else if (continuousActive) {
                        voiceStatus = TaskVoiceStatus.IDLE
                        scope.launch {
                            delay(450L)
                            if (continuousActive) startInScreenListen()
                        }
                    }
                },
                onLevel = { lvl -> audioLevel = lvl },
                onError = { msg, fatal ->
                    voiceError = msg
                    if (fatal) {
                        stopInScreenVoice()
                    } else if (continuousActive) {
                        voiceStatus = TaskVoiceStatus.IDLE
                        scope.launch {
                            delay(900L)
                            if (continuousActive) startInScreenListen()
                        }
                    }
                },
                onEnd = { hadPartial ->
                    if (continuousActive &&
                        voiceStatus != TaskVoiceStatus.THINKING &&
                        voiceStatus != TaskVoiceStatus.SPEAKING
                    ) {
                        val buffered = partialTranscript.trim()
                        val sttEndMs = System.currentTimeMillis()
                        val lastActivity = inScreenSpeech.lastSpeechActivityTimestampMs()
                        val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
                        partialTranscript = ""
                        if (hadPartial && buffered.isNotBlank()) {
                            processCapturedUtterance(buffered, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
                        } else {
                            voiceStatus = TaskVoiceStatus.IDLE
                            scope.launch {
                                delay(450L)
                                if (continuousActive) startInScreenListen()
                            }
                        }
                    }
                },
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopInScreenVoice()
            inScreenSpeech.destroy()
            inScreenTts.shutdown()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canOverlay = TasksOverlayService.canDrawOverlays(context)
                hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMic = granted
        if (granted && selectedMode == OverlayPanelMode.VOICE) {
            voiceError = null
            continuousActive = true
            startInScreenListen()
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        if (TasksOverlayService.canDrawOverlays(context)) {
            TasksOverlayService.start(context)
        }
    }

    val requestOverlayPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            runCatching { context.startActivity(intent) }
        }
    }

    val startOverlayFlow = {
        if (!TasksOverlayService.canDrawOverlays(context)) {
            requestOverlayPermission()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TasksOverlayService.start(context)
        }
    }

    LaunchedEffect(selectedMode) {
        if (selectedMode != OverlayPanelMode.VOICE && continuousActive) {
            stopInScreenVoice()
        }
        if (selectedMode != OverlayPanelMode.BOARD && isLousaFullscreen) {
            isLousaFullscreen = false
        }
    }

    // Para imediatamente a fala da IA quando o usuário clica em "Parar notificação" / "Dispensar"
    LaunchedEffect(Unit) {
        app.tasksRepository.alarmEngine.stopSpeechEvents.collect {
            inScreenTts.stopAll()
            app.tasksRepository.alarmEngine.releaseSpeaker(SpeakerOwner.MAIN_SCREEN)
            if (voiceStatus == TaskVoiceStatus.SPEAKING) {
                voiceStatus = TaskVoiceStatus.IDLE
            }
        }
    }

    // Garante voz única: se o overlay assumir a fala, a tela principal silencia na hora
    LaunchedEffect(Unit) {
        app.tasksRepository.alarmEngine.stopOtherSpeakerEvents.collect { newOwner ->
            if (newOwner != SpeakerOwner.MAIN_SCREEN) {
                inScreenTts.stopAll()
                if (voiceStatus == TaskVoiceStatus.SPEAKING) {
                    voiceStatus = TaskVoiceStatus.IDLE
                }
            }
        }
    }

    // Fala automaticamente avisos/sermões pela voz da IA quando o overlay não está cuidando disso
    LaunchedEffect(Unit) {
        app.tasksRepository.alarmEngine.speechEvents.collect { spoken ->
            if (!TasksOverlayService.isRunning.value) {
                val prefs = app.preferencesStore.current()
                val langCode = prefs.effectiveExplanationLanguageCode()
                val voiceId = KokoroHelpers.resolveDefaultTutorVoice(
                    availableVoices = emptyList(),
                    explanationLanguageCode = langCode,
                    savedTutorVoiceId = prefs.tutorKokoroVoiceId,
                ) ?: KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID
                if (continuousActive) inScreenSpeech.stopListening()
                inScreenSpeech.releaseMediaMuteNow()
                app.tasksRepository.alarmEngine.claimSpeaker(SpeakerOwner.MAIN_SCREEN)
                app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
                inScreenTts.speak(
                    scope = scope,
                    text = spoken,
                    languageCode = langCode,
                    voiceMode = prefs.ttsVoiceMode,
                    kokoroVoiceId = voiceId,
                    onStarted = {
                        app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
                    },
                    onFinished = {
                        app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                        if (continuousActive) {
                            scope.launch {
                                delay(500L)
                                if (continuousActive) startInScreenListen()
                            }
                        }
                    },
                    onError = { errMsg ->
                        Log.w("TasksBoardScreen", "Kokoro TTS error on alarm/backtime speech: $errMsg")
                        voiceError = "Kokoro falhou — usando voz do sistema. ($errMsg)"
                        if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                            inScreenTts.speak(
                                scope = scope,
                                text = spoken,
                                languageCode = langCode,
                                voiceMode = TtsVoiceMode.SYSTEM,
                                kokoroVoiceId = null,
                                onStarted = {
                                    app.tasksRepository.alarmEngine.markSpeechPlaybackStarted()
                                },
                                onFinished = {
                                    app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                                    if (continuousActive) {
                                        scope.launch {
                                            delay(500L)
                                            if (continuousActive) startInScreenListen()
                                        }
                                    }
                                },
                                onError = { sysErr ->
                                    app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                                    Log.e("TasksBoardScreen", "System TTS fallback error on alarm speech: $sysErr")
                                    if (continuousActive) {
                                        scope.launch {
                                            delay(500L)
                                            if (continuousActive) startInScreenListen()
                                        }
                                    }
                                },
                            )
                        } else {
                            app.tasksRepository.alarmEngine.markSpeechPlaybackFinished()
                            if (continuousActive) {
                                scope.launch {
                                    delay(500L)
                                    if (continuousActive) startInScreenListen()
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    if (isLousaFullscreen && selectedMode == OverlayPanelMode.BOARD) {
        BackHandler { isLousaFullscreen = false }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChispaCream),
        ) {
            FurnitureLousaPanel(
                store = app.tasksRepository.furnitureLousa,
                isFullscreen = true,
                onToggleFullscreen = { isLousaFullscreen = false },
                onAiGuidanceSpeak = { guidance ->
                    if (continuousActive) {
                        scope.launch {
                            val prefs = app.preferencesStore.current()
                            val langCode = prefs.effectiveExplanationLanguageCode()
                            val voiceId = KokoroHelpers.resolveDefaultTutorVoice(
                                availableVoices = emptyList(),
                                explanationLanguageCode = langCode,
                                savedTutorVoiceId = prefs.tutorKokoroVoiceId,
                            ) ?: KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID
                            inScreenTts.speak(
                                scope = scope,
                                text = guidance,
                                languageCode = langCode,
                                voiceMode = prefs.ttsVoiceMode,
                                kokoroVoiceId = voiceId,
                                onError = { errMsg ->
                                    Log.w("TasksBoardScreen", "Kokoro TTS error on Lousa guidance: $errMsg")
                                    if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                                        inScreenTts.speak(
                                            scope = scope,
                                            text = guidance,
                                            languageCode = langCode,
                                            voiceMode = TtsVoiceMode.SYSTEM,
                                            kokoroVoiceId = null,
                                        )
                                    }
                                },
                            )
                        }
                    }
                },
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tasks_board_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = ChispaInk)
                    }
                    Text(
                        "Tasks / Lousa",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily),
                    )
                }
                IconButton(
                    onClick = { scope.launch { app.tasksRepository.syncWithSupabase() } },
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("tasks_sync_button"),
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ChispaSpark, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudSync, contentDescription = "Sincronizar com Supabase", tint = ChispaSparkDark)
                    }
                }
            }

            // Real Android SYSTEM_ALERT_WINDOW Overlay control card
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, tint = ChispaSparkDark)
                            Column {
                                Text(
                                    "Overlay Flutuante do Sistema",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = when {
                                        overlayRunning -> "Ativo sobre outros apps · 4 ícones flutuantes"
                                        canOverlay -> "Permissão concedida · pronto para iniciar"
                                        else -> "Requer permissão SYSTEM_ALERT_WINDOW"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (overlayRunning) ChispaSuccess else ChispaInkSecondary,
                                    ),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!canOverlay) {
                            Button(
                                onClick = requestOverlayPermission,
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("grant_overlay_permission_button"),
                            ) {
                                Text("Permitir Overlay")
                            }
                        } else if (overlayRunning) {
                            OutlinedButton(
                                onClick = { TasksOverlayService.stop(context) },
                                border = BorderStroke(1.dp, ChispaBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stop_overlay_button"),
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp), tint = ChispaInk)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Desativar Overlay", color = ChispaInk)
                            }
                        } else {
                            Button(
                                onClick = startOverlayFlow,
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("start_overlay_button"),
                            ) {
                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ativar Overlay")
                            }
                        }
                    }
                    syncStatus?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                color = ChispaInkMuted,
                            ),
                        )
                    }
                }
            }

            // 4 mode chips: Microfone, Chat, Lousa, Tarefas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ModeChip(
                    label = "Voz",
                    icon = Icons.Default.Mic,
                    selected = selectedMode == OverlayPanelMode.VOICE,
                    onClick = { selectedMode = OverlayPanelMode.VOICE },
                    modifier = Modifier.weight(1f),
                )
                ModeChip(
                    label = "Chat",
                    icon = Icons.Default.ChatBubble,
                    selected = selectedMode == OverlayPanelMode.CHAT,
                    onClick = { selectedMode = OverlayPanelMode.CHAT },
                    modifier = Modifier.weight(1f),
                )
                ModeChip(
                    label = "Lousa",
                    icon = Icons.Default.Dashboard,
                    selected = selectedMode == OverlayPanelMode.BOARD,
                    onClick = { selectedMode = OverlayPanelMode.BOARD },
                    modifier = Modifier.weight(1f),
                )
                ModeChip(
                    label = "Tarefas",
                    icon = Icons.Default.Checklist,
                    selected = selectedMode == OverlayPanelMode.TASKS,
                    onClick = { selectedMode = OverlayPanelMode.TASKS },
                    modifier = Modifier.weight(1f),
                )
            }

            // Main content panel
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (selectedMode) {
                        OverlayPanelMode.VOICE -> TaskContinuousVoicePanel(
                            voiceStatus = voiceStatus,
                            audioLevel = audioLevel,
                            partialTranscript = partialTranscript,
                            lastUserText = lastUserText,
                            lastReply = lastReply,
                            errorMessage = voiceError,
                            continuousActive = continuousActive,
                            micPermissionGranted = hasMic,
                            onToggleContinuous = {
                                if (continuousActive) {
                                    stopInScreenVoice()
                                } else {
                                    voiceError = null
                                    continuousActive = true
                                    scope.launch {
                                        val prefs = app.preferencesStore.current()
                                        if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                                            inScreenTts.startKeepAlive(scope)
                                        }
                                    }
                                    startInScreenListen()
                                }
                            },
                            onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onStopVoice = {
                                inScreenTts.stopAll()
                                inScreenSpeech.stopListening()
                                voiceStatus = TaskVoiceStatus.IDLE
                                if (continuousActive) {
                                    scope.launch {
                                        delay(450L)
                                        if (continuousActive) startInScreenListen()
                                    }
                                }
                            },
                            onSubmitNow = {
                                inScreenSpeech.submitPatientUtteranceNow()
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
                            onSendMessage = { msg -> scope.launch { app.tasksRepository.processAssistantInput(msg) } },
                            onClearHistory = { app.tasksRepository.clearChatHistory() },
                        )
                        OverlayPanelMode.BOARD -> FurnitureLousaPanel(
                            store = app.tasksRepository.furnitureLousa,
                            isFullscreen = isLousaFullscreen,
                            onToggleFullscreen = { isLousaFullscreen = !isLousaFullscreen },
                            onAiGuidanceSpeak = { guidance ->
                                if (continuousActive) {
                                    scope.launch {
                                        val prefs = app.preferencesStore.current()
                                        val langCode = prefs.effectiveExplanationLanguageCode()
                                        val voiceId = KokoroHelpers.resolveDefaultTutorVoice(
                                            availableVoices = emptyList(),
                                            explanationLanguageCode = langCode,
                                            savedTutorVoiceId = prefs.tutorKokoroVoiceId,
                                        ) ?: KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID
                                        inScreenTts.speak(
                                            scope = scope,
                                            text = guidance,
                                            languageCode = langCode,
                                            voiceMode = prefs.ttsVoiceMode,
                                            kokoroVoiceId = voiceId,
                                            onError = { errMsg ->
                                                Log.w("TasksBoardScreen", "Kokoro TTS error on Lousa guidance: $errMsg")
                                                if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                                                    inScreenTts.speak(
                                                        scope = scope,
                                                        text = guidance,
                                                        languageCode = langCode,
                                                        voiceMode = TtsVoiceMode.SYSTEM,
                                                        kokoroVoiceId = null,
                                                    )
                                                }
                                            },
                                        )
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
                            val metaMap = remember(lousaState) { app.tasksRepository.furnitureLousa.allMetadataByTaskId() }
                            val dailyTaskIdsSet = remember(lousaState.dailyMode.dailyTaskIds) {
                                lousaState.dailyMode.dailyTaskIds.toSet()
                            }
                            TasksListPanel(
                                tasks = tasks,
                                onCreateTask = { t, n, p -> scope.launch { app.tasksRepository.createTask(t, n, p) } },
                                onUpdateTask = { id, t, n, p -> scope.launch { app.tasksRepository.updateTask(id, t, n, p) } },
                                onToggleCompleted = { task ->
                                    if (task.isCompleted) {
                                        app.tasksRepository.furnitureLousa.markNotCompleted(task.id)
                                    } else {
                                        app.tasksRepository.furnitureLousa.markCompleted(task.id)
                                    }
                                    app.tasksRepository.rescheduleAlarmForTask(task.id)
                                },
                                onDeleteTask = { id -> scope.launch { app.tasksRepository.deleteTask(id) } },
                                taskMetadataById = metaMap,
                                onCreateTaskRich = { payload ->
                                    scope.launch {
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
                                    scope.launch {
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
                                    scope.launch { app.tasksRepository.submitBacktimeAnswer(ans, emitVoice = true) }
                                },
                                onDismissBacktime = { app.tasksRepository.alarmEngine.dismissBacktimeSession() },
                                smartAlarm = lousaState.smartAlarm,
                                smartAlarmSession = smartAlarmSession,
                                activeCheckSession = activeCheckSession,
                                onSaveSmartAlarm = { next -> app.tasksRepository.furnitureLousa.updateSmartAlarmSettings(next) },
                                onTestSmartAlarm = { cfg -> app.tasksRepository.triggerTestSmartAlarm(cfg) },
                                onReplySmartAlarm = { ans ->
                                    scope.launch { app.tasksRepository.submitSmartAlarmReply(ans, emitVoice = true) }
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
                                    scope.launch { app.tasksRepository.confirmPendingWeekSchedule() }
                                },
                                onDismissWeekProposal = { app.tasksRepository.dismissPendingWeekSchedule() },
                                categories = lousaState.categories,
                                subcategories = lousaState.subcategories,
                                onCreateCategory = { name, color -> app.tasksRepository.furnitureLousa.addCategory(name, color) },
                                onCreateSubcategory = { catId, name, color -> app.tasksRepository.furnitureLousa.addSubcategory(catId, name, color) },
                                onDeleteCategory = { catId -> app.tasksRepository.furnitureLousa.deleteCategory(catId) },
                                onDeleteSubcategory = { subId -> app.tasksRepository.furnitureLousa.deleteSubcategory(subId) },
                                onCreateSubtask = { parentId, subTitle ->
                                    scope.launch { app.tasksRepository.createSubtask(parentId, subTitle) }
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
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = { Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp)) },
        modifier = modifier.heightIn(min = 48.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ChispaSparkSoft,
            selectedLabelColor = ChispaSparkDark,
            selectedLeadingIconColor = ChispaSparkDark,
        ),
    )
}
