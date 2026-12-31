package com.example.ui.state

import android.content.Context
import android.net.Uri
import com.example.data.local.PreferencesStore
import com.example.data.local.ReaderDocumentHistoryDao
import com.example.data.local.ReaderDocumentHistoryEntity
import com.example.data.model.KokoroHelpers
import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderContentDisplay
import com.example.data.model.ReaderEyeSensitivity
import com.example.data.model.ReaderFontChoice
import com.example.data.model.ReaderPageAlignment
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderSourceKind
import com.example.data.model.ReaderTtsFollowState
import com.example.data.model.ReaderTtsTarget
import com.example.data.model.ReaderUiState
import com.example.data.model.ReaderViewMode
import com.example.data.model.ReaderWordTimerState
import com.example.data.model.TtsVoiceMode
import com.example.data.model.getTargetLanguage
import com.example.data.reader.EyeGestureEvent
import com.example.data.reader.EyeTrackingSnapshot
import com.example.data.reader.EyeTrackingUiStatus
import com.example.data.reader.ReaderAudioPlayer
import com.example.data.reader.ReaderChromocodeEngine
import com.example.data.reader.ReaderDocumentProcessor
import com.example.data.model.MIN_READER_SPEECH_SPEED
import com.example.data.model.formatReaderSpeechSpeed
import com.example.data.model.sanitizeReaderSpeechSpeed
import com.example.data.reader.ReaderFollowEstimator
import com.example.data.reader.ReaderHistoryCodec
import com.example.data.reader.ReaderTranslationValidator
import com.example.data.reader.ReaderTtsPayloadBuilder
import com.example.data.reader.ReaderWordEngine
import com.example.data.remote.ChispaApiClient
import com.example.data.remote.KokoroTtsClient
import com.example.data.remote.SupabaseRestClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class ReaderController(
    private val scope: CoroutineScope,
    private val preferencesStore: PreferencesStore,
    private val historyDao: ReaderDocumentHistoryDao,
    private val apiClient: ChispaApiClient,
    private val ttsClient: KokoroTtsClient,
    private val supabaseClient: SupabaseRestClient,
    private val activeTargetLanguageCode: () -> String,
    private val ttsVoiceMode: () -> TtsVoiceMode,
    private val resolveTargetVoice: (String) -> String?,
    private val resolveOriginalVoice: () -> String?,
    private val onBanner: (String) -> Unit,
    private val historyDir: File? = null,
    private val originalLanguageCode: () -> String = activeTargetLanguageCode,
    private val ttsVoiceSpeed: () -> Float = { com.example.data.model.DEFAULT_VOICE_SPEED },
) {
    private val _preferences = MutableStateFlow(ReaderPreferences())
    val preferences: StateFlow<ReaderPreferences> = _preferences.asStateFlow()

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    // Dedicated high-frequency leaf flows so word/sentence highlights, timers, and audio position
    // never trigger full-screen recompositions of menus, buttons, or inactive paragraphs.
    private val _ttsFollowState = MutableStateFlow(ReaderTtsFollowState())
    val ttsFollowState: StateFlow<ReaderTtsFollowState> = _ttsFollowState.asStateFlow()

    private val _wordTimerState = MutableStateFlow(ReaderWordTimerState())
    val wordTimerState: StateFlow<ReaderWordTimerState> = _wordTimerState.asStateFlow()

    private val _audioPositionMs = MutableStateFlow(0L)
    val audioPositionMs: StateFlow<Long> = _audioPositionMs.asStateFlow()

    private val audioPlayer = ReaderAudioPlayer()
    private var loadedSegments: List<ReaderSegment> = emptyList()
    private var taskJob: Job? = null
    private var audioPollJob: Job? = null
    private var wordTimerJob: Job? = null
    private var positionSaveJob: Job? = null
    private var ttsFollowJob: Job? = null
    private var ttsSpeedRestartJob: Job? = null
    private var activeSpokenSegmentText: String? = null
    private var activeSpokenSegmentStartedAtMs: Long = 0L
    private var lastTickAtMs: Long = 0L
    private var isReaderActive: Boolean = false
    private var prefsPersistSeq: Long = 0L
    private var lastHydratedPersistSeq: Long = 0L
    private val appliedVoicesByLang = ConcurrentHashMap<String, String>()

    init {
        scope.launch {
            preferencesStore.readerBlockStatsFlow.collect { stats ->
                _state.update { it.copy(blockStatsMap = stats) }
            }
        }
        scope.launch {
            historyDao.observeSummaries()
                .catch { err ->
                    _state.update {
                        it.copy(
                            backupStatusMessage = err.message ?: "Erro ao ler histórico local.",
                            backupStatusIsError = true,
                        )
                    }
                }
                .collect { rows ->
                    val mapped = rows.map(ReaderHistoryCodec::toHistoryItem)
                    _state.update { it.copy(historyItems = mapped) }
                }
        }
        scope.launch {
            preferencesStore.readerPreferencesFlow.collect { prefs ->
                // Avoid overwriting newer optimistic in-memory edits with an older DataStore snapshot.
                if (prefsPersistSeq == lastHydratedPersistSeq) {
                    _preferences.value = prefs
                }
                _state.update { prev ->
                    if (!hasAppliedInitialDisplay) {
                        hasAppliedInitialDisplay = true
                        prev.copy(contentDisplay = prefs.contentDisplay)
                    } else {
                        prev
                    }
                }
            }
        }
        refreshCloudAvailability()
    }

    private fun updatePrefsOptimistic(transform: (ReaderPreferences) -> ReaderPreferences) {
        val next = transform(_preferences.value)
        if (next == _preferences.value) return
        _preferences.value = next
        val seq = ++prefsPersistSeq
        scope.launch(Dispatchers.IO) {
            preferencesStore.updateReaderPreferences(transform)
            if (seq > lastHydratedPersistSeq) {
                lastHydratedPersistSeq = seq
            }
        }
    }

    private var hasAppliedInitialDisplay: Boolean = false

    private fun basePreservedState(
        isBusy: Boolean = false,
        progressLabel: String = "",
        progressFraction: Float? = null,
        errorMessage: String? = null,
        targetLanguageCodeUsed: String = "",
    ): ReaderUiState {
        val prev = _state.value
        return ReaderUiState(
            isBusy = isBusy,
            progressLabel = progressLabel,
            progressFraction = progressFraction,
            errorMessage = errorMessage,
            targetLanguageCodeUsed = targetLanguageCodeUsed,
            contentDisplay = prev.contentDisplay,
            blockStatsMap = prev.blockStatsMap,
            historyItems = prev.historyItems,
            isCloudAvailable = prev.isCloudAvailable,
            backupStatusMessage = prev.backupStatusMessage,
            backupStatusIsError = prev.backupStatusIsError,
        )
    }

    fun setViewMode(mode: ReaderViewMode) {
        updatePrefsOptimistic { it.copy(viewMode = mode) }
    }

    fun setPageAlignment(alignment: ReaderPageAlignment) {
        updatePrefsOptimistic { it.copy(pageAlignment = alignment) }
    }

    fun setFontChoice(font: ReaderFontChoice) {
        updatePrefsOptimistic { it.copy(fontChoice = font) }
    }

    fun setFontSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(ReaderPreferences.MIN_FONT_SP, ReaderPreferences.MAX_FONT_SP)
        updatePrefsOptimistic { it.copy(fontSizeSp = clamped) }
    }

    fun setWordSpacingDp(spacingDp: Float) {
        val clamped = spacingDp.coerceIn(
            ReaderPreferences.MIN_WORD_SPACING_DP,
            ReaderPreferences.MAX_WORD_SPACING_DP,
        )
        updatePrefsOptimistic { it.copy(wordSpacingDp = clamped) }
    }

    fun resetWordSpacing() {
        updatePrefsOptimistic {
            it.copy(wordSpacingDp = ReaderPreferences.DEFAULT_WORD_SPACING_DP)
        }
    }

    fun setChromocodeEnabled(enabled: Boolean) {
        val snap = _state.value
        val wasLooping = preferences.value.loopBlockAudioEnabled
        updatePrefsOptimistic {
            if (enabled) {
                // When Cromocode is enabled, block audio loop defaults ON (user can still turn it OFF manually).
                it.copy(chromocodeEnabled = true, loopBlockAudioEnabled = true)
            } else {
                it.copy(chromocodeEnabled = false)
            }
        }
        if (enabled && !wasLooping && snap.ttsPlaying && snap.sourceKind == ReaderSourceKind.PDF) {
            startPdfTtsInternal(target = snap.ttsTarget, loopCurrentBlock = true)
        }
    }

    fun setShowOriginalWhenChromocodeEnabled(enabled: Boolean) {
        updatePrefsOptimistic {
            it.copy(showOriginalWhenChromocodeEnabled = enabled)
        }
    }

    fun setChromocodeMode(mode: ReaderChromocodeMode) {
        updatePrefsOptimistic { it.copy(chromocodeMode = mode) }
    }

    fun setChromocodeColorStyle(style: ReaderChromocodeColorStyle) {
        updatePrefsOptimistic { it.copy(chromocodeColorStyle = style) }
    }

    fun setChromocodeShowOrderNumbers(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(chromocodeShowOrderNumbers = enabled) }
    }

    fun setChromocodeUseDefaultBgForUncolored(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(chromocodeUseDefaultBgForUncolored = enabled) }
    }

    fun setChromocodeDefaultBgHex(hex: String) {
        val sanitized = com.example.data.model.sanitizeChromocodeBgHex(hex)
        updatePrefsOptimistic { it.copy(chromocodeDefaultBgHex = sanitized) }
    }

    fun setChromocodeLegendPinned(pinned: Boolean) {
        updatePrefsOptimistic { it.copy(chromocodeLegendPinned = pinned) }
    }

    fun setChromocodeLegendDocked(docked: Boolean) {
        updatePrefsOptimistic { it.copy(chromocodeLegendDocked = docked) }
    }

    fun setChromocodeLegendMinimized(minimized: Boolean) {
        updatePrefsOptimistic { it.copy(chromocodeLegendMinimized = minimized) }
    }

    fun setChromocodeLegendGeometry(
        widthDp: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
    ) {
        val clampedWidth = widthDp.coerceIn(
            ReaderPreferences.MIN_LEGEND_WIDTH_DP,
            ReaderPreferences.MAX_LEGEND_WIDTH_DP,
        )
        val clampedX = offsetXFraction.coerceIn(0f, 1f)
        val clampedY = offsetYFraction.coerceIn(0f, 1f)
        updatePrefsOptimistic {
            it.copy(
                chromocodeLegendWidthDp = clampedWidth,
                chromocodeLegendOffsetXFraction = clampedX,
                chromocodeLegendOffsetYFraction = clampedY,
            )
        }
    }

    fun setShowWordTranslationOnClick(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(showWordTranslationOnClick = enabled) }
    }

    fun setShowSentenceTranslationOnClick(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(showSentenceTranslationOnClick = enabled) }
    }

    fun setShowOnlyTranslation(enabled: Boolean) {
        hasAppliedInitialDisplay = true
        val nextDisplay = if (enabled) ReaderContentDisplay.TRANSLATED else ReaderContentDisplay.BOTH
        _state.update { it.copy(contentDisplay = nextDisplay) }
        updatePrefsOptimistic {
            it.copy(
                showOnlyTranslation = enabled,
                contentDisplay = nextDisplay,
            )
        }
    }

    fun setCharsPerPartLimit(limit: Int) {
        val step = ReaderPreferences.CHARS_PER_PART_STEP
        val snapped = ((limit + step / 2) / step) * step
        val clamped = snapped.coerceIn(
            ReaderPreferences.MIN_CHARS_PER_PART_LIMIT,
            ReaderPreferences.MAX_CHARS_PER_PART_LIMIT,
        )
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(charsPerPartLimit = clamped) } }
        val snap = _state.value
        if (
            snap.sourceKind == ReaderSourceKind.PDF &&
            !snap.isBusy &&
            snap.translatedPartCount == 0 &&
            loadedSegments.isNotEmpty()
        ) {
            val newParts = ReaderDocumentProcessor.splitIntoPartsByCharLimit(loadedSegments, clamped)
            _state.update {
                it.copy(
                    isLongContent = newParts.size > 1,
                    selectedSplitCount = newParts.size,
                    parts = newParts,
                    errorMessage = null,
                )
            }
            scope.launch { persistCurrentDocument(markUnsynced = true, overrideCharsPerPart = clamped) }
        }
    }

    fun setAutoTranslateFirstPartEnabled(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(autoTranslateFirstPartEnabled = enabled) }
    }

    fun setBackgroundTheme(theme: ReaderBackgroundTheme) {
        updatePrefsOptimistic { it.copy(backgroundTheme = theme) }
    }

    /** Toggles auto-scroll/auto-page-turn without starting audio playback. */
    fun setAutoFollowPlayback(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(autoFollowPlayback = enabled) }
        if (enabled) {
            _state.update { prev ->
                val spokenIdx = prev.ttsActiveSegmentIndex
                if (prev.ttsPlaying && spokenIdx != null) {
                    prev.copy(activeLineIndex = spokenIdx)
                } else {
                    prev
                }
            }
        }
    }

    fun setSmoothFollowReadingEnabled(enabled: Boolean) {
        updatePrefsOptimistic { it.copy(smoothFollowReadingEnabled = enabled) }
    }

    fun setLoopBlockAudioEnabled(enabled: Boolean) {
        val snap = _state.value
        updatePrefsOptimistic { it.copy(loopBlockAudioEnabled = enabled) }
        if (snap.ttsPlaying && snap.sourceKind == ReaderSourceKind.PDF) {
            startPdfTtsInternal(target = snap.ttsTarget, loopCurrentBlock = enabled)
        }
    }

    /**
     * Adjusts Reader block audio speed smoothly across 0.20x..2.00x (0.05x steps).
     * For Kokoro playback, applies the speed instantaneously on the active MediaPlayer without
     * re-requesting audio over HTTP (restarting the block from 0ms in loop mode, or continuing from
     * the current position in continuous mode). Offline system TTS restarts locally with a short debounce.
     */
    fun setReaderSpeechSpeed(speed: Float, restartImmediately: Boolean = false) {
        val sanitized = sanitizeReaderSpeechSpeed(speed)
        updatePrefsOptimistic { it.copy(readerSpeechSpeed = sanitized) }
        val snap = _state.value
        if ((snap.ttsPlaying || snap.ttsLoading) && snap.sourceKind == ReaderSourceKind.PDF) {
            ttsSpeedRestartJob?.cancel()
            val newSpeedTag = formatReaderSpeechSpeed(sanitized)
            val updatedNotice = snap.ttsStatusNotice?.let { notice ->
                notice.replace(Regex("\\d+\\.\\d{2}x"), newSpeedTag)
            }
            if (updatedNotice != null && updatedNotice != snap.ttsStatusNotice) {
                _state.update { it.copy(ttsStatusNotice = updatedNotice) }
            }
            val restartBlock = preferences.value.loopBlockAudioEnabled
            val handledLive = ttsClient.updateLiveSpeechSpeed(
                newSpeed = sanitized,
                restartCurrentSegment = restartBlock,
                onSpeedApplied = { effectiveDurationMs, effectiveElapsedMs ->
                    val spokenText = activeSpokenSegmentText
                    if (!spokenText.isNullOrBlank()) {
                        activeSpokenSegmentStartedAtMs = System.currentTimeMillis() - effectiveElapsedMs
                        startVisualFollowJob(
                            text = spokenText,
                            speechSpeed = sanitized,
                            exactDurationMs = effectiveDurationMs.takeIf { it > 0L },
                            elapsedAlreadyMs = effectiveElapsedMs,
                        )
                    }
                },
            )
            if (!handledLive) {
                ttsSpeedRestartJob = scope.launch {
                    if (!restartImmediately) {
                        delay(120L)
                    }
                    val latest = _state.value
                    if ((latest.ttsPlaying || latest.ttsLoading) && latest.sourceKind == ReaderSourceKind.PDF) {
                        startPdfTtsInternal(
                            target = latest.ttsTarget,
                            loopCurrentBlock = preferences.value.loopBlockAudioEnabled,
                            overrideSpeechSpeed = sanitized,
                        )
                    }
                }
            }
        }
    }

    /**
     * Toggles word-by-word visual reading follow (mutually exclusive with sentence follow).
     * When turned ON with a PDF loaded, automatically starts audio playback if idle.
     */
    fun setFollowByWordEnabled(enabled: Boolean) {
        updatePrefsOptimistic {
            it.copy(
                followByWordEnabled = enabled,
                followBySentenceEnabled = if (enabled) false else it.followBySentenceEnabled,
            )
        }
        if (enabled) {
            val snap = _state.value
            if (snap.sourceKind == ReaderSourceKind.PDF && loadedSegments.isNotEmpty()) {
                if (snap.ttsPlaying) {
                    val text = activeSpokenSegmentText ?: resolveActiveSegmentTextForTarget(snap.ttsTarget)
                    if (!text.isNullOrBlank()) {
                        startVisualFollowJob(
                            text = text,
                            speechSpeed = preferences.value.clampedReaderSpeechSpeed(),
                            forceWord = true,
                            forceSentence = false,
                        )
                    }
                } else {
                    startPdfTtsInternal(
                        target = resolveDefaultFollowTarget(),
                        loopCurrentBlock = preferences.value.loopBlockAudioEnabled,
                        overrideFollowByWord = true,
                        overrideFollowBySentence = false,
                    )
                }
            }
        } else {
            stopVisualFollowJob()
            _ttsFollowState.value = ReaderTtsFollowState()
            _state.update { it.copy(ttsActiveWordIndex = null, ttsActiveSentenceWordRange = null) }
        }
    }

    /**
     * Toggles sentence-by-sentence visual reading follow (mutually exclusive with word follow).
     * When turned ON with a PDF loaded, automatically starts audio playback if idle.
     */
    fun setFollowBySentenceEnabled(enabled: Boolean) {
        updatePrefsOptimistic {
            it.copy(
                followBySentenceEnabled = enabled,
                followByWordEnabled = if (enabled) false else it.followByWordEnabled,
            )
        }
        if (enabled) {
            val snap = _state.value
            if (snap.sourceKind == ReaderSourceKind.PDF && loadedSegments.isNotEmpty()) {
                if (snap.ttsPlaying) {
                    val text = activeSpokenSegmentText ?: resolveActiveSegmentTextForTarget(snap.ttsTarget)
                    if (!text.isNullOrBlank()) {
                        startVisualFollowJob(
                            text = text,
                            speechSpeed = preferences.value.clampedReaderSpeechSpeed(),
                            forceWord = false,
                            forceSentence = true,
                        )
                    }
                } else {
                    startPdfTtsInternal(
                        target = resolveDefaultFollowTarget(),
                        loopCurrentBlock = preferences.value.loopBlockAudioEnabled,
                        overrideFollowByWord = false,
                        overrideFollowBySentence = true,
                    )
                }
            }
        } else {
            stopVisualFollowJob()
            _ttsFollowState.value = ReaderTtsFollowState()
            _state.update { it.copy(ttsActiveWordIndex = null, ttsActiveSentenceWordRange = null) }
        }
    }

    private fun resolveDefaultFollowTarget(): ReaderTtsTarget {
        val snap = _state.value
        val prefs = preferences.value
        val visibility = com.example.data.model.resolveReaderBlockVisibility(
            display = snap.contentDisplay,
            chromocodeEnabled = prefs.chromocodeEnabled,
            showOriginalWhenChromocodeEnabled = prefs.showOriginalWhenChromocodeEnabled,
        )
        return when {
            visibility.showOriginal && !visibility.showTranslated -> ReaderTtsTarget.ORIGINAL
            visibility.showTranslated && snap.translationForSegment(snap.activeLineIndex) != null ->
                ReaderTtsTarget.TRANSLATED
            else -> ReaderTtsTarget.ORIGINAL
        }
    }

    private fun resolveActiveSegmentTextForTarget(target: ReaderTtsTarget): String? {
        val snap = _state.value
        val segIdx = snap.ttsActiveSegmentIndex ?: snap.activeLineIndex
        return when (target) {
            ReaderTtsTarget.ORIGINAL -> snap.allSegments.firstOrNull { it.globalIndex == segIdx }?.text
            ReaderTtsTarget.TRANSLATED -> snap.translationForSegment(segIdx)
        }
    }

    fun setAutoAdvanceEnabled(enabled: Boolean) {
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(autoAdvanceEnabled = enabled) } }
        if (enabled && _state.value.sourceKind == ReaderSourceKind.PDF) {
            _wordTimerState.value = _wordTimerState.value.copy(wordElapsedMs = 0L)
            _state.update { it.copy(wordElapsedMs = 0L, isWordStudyPaused = false) }
            ensureWordTimerRunning()
        }
    }

    fun setWordTimeLimitSec(seconds: Float) {
        val clamped = seconds.coerceIn(ReaderPreferences.MIN_WORD_TIME_SEC, ReaderPreferences.MAX_WORD_TIME_SEC)
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(wordTimeLimitSec = clamped) } }
    }

    /**
     * Privacy-first session-only eye-tracking toggle. Always starts OFF on every app launch.
     * Camera permission is requested by the UI strictly when the user turns this toggle ON.
     */
    fun setEyeTrackingEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                eyeTrackingEnabled = enabled,
                eyeCameraPreviewVisible = if (enabled) it.eyeCameraPreviewVisible else false,
                eyeTrackingStatus = if (enabled) EyeTrackingUiStatus.STARTING else EyeTrackingUiStatus.OFF,
                eyeTrackingCalibrationCollected = 0,
                eyeTrackingFaceDetected = false,
                eyeTrackingLastGesture = null,
                eyeTrackingError = null,
            )
        }
    }

    fun setEyeCameraPreviewVisible(visible: Boolean) {
        _state.update { prev ->
            if (!prev.eyeTrackingEnabled && visible) prev else prev.copy(eyeCameraPreviewVisible = visible)
        }
    }

    fun toggleEyeCameraPreview() {
        _state.update { prev ->
            if (!prev.eyeTrackingEnabled) prev else prev.copy(eyeCameraPreviewVisible = !prev.eyeCameraPreviewVisible)
        }
    }

    fun onEyePermissionDenied() {
        _state.update {
            it.copy(
                eyeTrackingEnabled = false,
                eyeCameraPreviewVisible = false,
                eyeTrackingStatus = EyeTrackingUiStatus.ERROR,
                eyeTrackingError = "Permissão de câmera negada. A leitura com os olhos permanece desativada.",
            )
        }
        onBanner("Permissão de câmera negada. O recurso continua desativado.")
    }

    fun updateEyeTrackingSnapshot(snapshot: EyeTrackingSnapshot) {
        _state.update { prev ->
            val failed = snapshot.status == EyeTrackingUiStatus.ERROR
            prev.copy(
                eyeTrackingStatus = snapshot.status,
                eyeTrackingCalibrationCollected = snapshot.calibrationCollected,
                eyeTrackingCalibrationTotal = snapshot.calibrationTotal,
                eyeTrackingFaceDetected = snapshot.faceDetected,
                eyeTrackingLastGesture = snapshot.lastGestureLabel ?: prev.eyeTrackingLastGesture,
                eyeTrackingError = snapshot.errorMessage,
                eyeTrackingEnabled = if (failed) false else prev.eyeTrackingEnabled,
                eyeCameraPreviewVisible = if (failed) false else prev.eyeCameraPreviewVisible,
            )
        }
    }

    fun setEyeWinkGesturesEnabled(enabled: Boolean) {
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(eyeWinkGesturesEnabled = enabled) } }
    }

    fun setEyeGazeGesturesEnabled(enabled: Boolean) {
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(eyeGazeGesturesEnabled = enabled) } }
    }

    fun setEyeGazeSensitivity(sensitivity: ReaderEyeSensitivity) {
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(eyeGestureSensitivity = sensitivity) } }
    }

    fun setEyeSmileGesturesEnabled(enabled: Boolean) {
        scope.launch {
            preferencesStore.updateReaderPreferences { it.copy(eyeSmileAsymmetryEnabled = enabled) }
        }
    }

    fun setEyeBrowGesturesEnabled(enabled: Boolean) {
        scope.launch {
            preferencesStore.updateReaderPreferences { it.copy(eyeBrowAsymmetryEnabled = enabled) }
        }
    }

    fun setEyeCheekLiftEnabled(enabled: Boolean) {
        scope.launch { preferencesStore.updateReaderPreferences { it.copy(eyeCheekLiftEnabled = enabled) } }
    }

    fun onEyeGesture(event: EyeGestureEvent) {
        if (!_state.value.eyeTrackingEnabled) return
        val prefs = preferences.value
        val stepNext: () -> Unit = {
            val snap = _state.value
            if (snap.blockCompleted) {
                if (snap.activeLineIndex < loadedSegments.lastIndex) {
                    moveActiveLine(1)
                }
            } else {
                advanceWord(intentional = true)
            }
        }
        val stepPrev: () -> Unit = {
            val snap = _state.value
            if (snap.activeWordIndex <= 0) {
                if (snap.activeLineIndex > 0) {
                    moveActiveLine(-1)
                }
            } else {
                previousWord()
            }
        }
        when (event) {
            EyeGestureEvent.WINK_RIGHT_NEXT ->
                if (prefs.eyeWinkGesturesEnabled) stepNext()
            EyeGestureEvent.WINK_LEFT_PREV ->
                if (prefs.eyeWinkGesturesEnabled) stepPrev()
            EyeGestureEvent.GAZE_RIGHT_NEXT ->
                if (prefs.eyeGazeGesturesEnabled) stepNext()
            EyeGestureEvent.GAZE_LEFT_PREV ->
                if (prefs.eyeGazeGesturesEnabled) stepPrev()
            EyeGestureEvent.BROW_RAISE_RIGHT_NEXT,
            EyeGestureEvent.BROW_FURROW_RIGHT_NEXT,
            -> if (prefs.eyeBrowAsymmetryEnabled) stepNext()
            EyeGestureEvent.BROW_RAISE_LEFT_PREV,
            EyeGestureEvent.BROW_FURROW_LEFT_PREV,
            -> if (prefs.eyeBrowAsymmetryEnabled) stepPrev()
            EyeGestureEvent.SMILE_RIGHT_NEXT ->
                if (prefs.eyeSmileAsymmetryEnabled) stepNext()
            EyeGestureEvent.SMILE_LEFT_PREV ->
                if (prefs.eyeSmileAsymmetryEnabled) stepPrev()
            EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT ->
                if (prefs.eyeCheekLiftEnabled) stepNext()
            EyeGestureEvent.CHEEK_LIFT_LEFT_PREV ->
                if (prefs.eyeCheekLiftEnabled) stepPrev()
        }
    }

    fun toggleFullscreen() {
        _state.update { prev ->
            val entering = !prev.isFullscreen
            prev.copy(
                isFullscreen = entering,
                fullscreenControlsVisible = false,
                controlsCollapsed = false,
            )
        }
    }

    fun exitFullscreen() {
        _state.update {
            it.copy(
                isFullscreen = false,
                fullscreenControlsVisible = false,
                controlsCollapsed = false,
            )
        }
    }

    fun toggleFullscreenControls() {
        _state.update { prev ->
            if (!prev.isFullscreen) prev else prev.copy(fullscreenControlsVisible = !prev.fullscreenControlsVisible)
        }
    }

    fun setControlsCollapsed(collapsed: Boolean) {
        _state.update { prev ->
            if (prev.isFullscreen) {
                prev.copy(fullscreenControlsVisible = !collapsed, controlsCollapsed = false)
            } else {
                prev.copy(controlsCollapsed = collapsed)
            }
        }
    }

    fun toggleControlsCollapsed() {
        _state.update { prev ->
            if (prev.isFullscreen) {
                prev.copy(fullscreenControlsVisible = !prev.fullscreenControlsVisible)
            } else {
                prev.copy(controlsCollapsed = !prev.controlsCollapsed)
            }
        }
    }

    /** Brings reader controls back without resetting page, scroll position, or zoom. */
    fun revealControls() {
        _state.update { prev ->
            prev.copy(
                controlsCollapsed = false,
                fullscreenControlsVisible = if (prev.isFullscreen) true else prev.fullscreenControlsVisible,
            )
        }
    }

    fun toggleWordStudyExpanded() {
        _state.update { prev ->
            val next = !prev.wordStudyExpanded
            prev.copy(wordStudyExpanded = next)
        }
        if (_state.value.wordStudyExpanded && !_state.value.isWordStudyPaused) {
            ensureWordTimerRunning()
        } else {
            stopWordTimer()
        }
    }

    fun setReaderScreenActive(active: Boolean) {
        isReaderActive = active
        if (active) {
            if (_state.value.sourceKind == ReaderSourceKind.PDF &&
                _state.value.wordStudyExpanded &&
                !_state.value.isWordStudyPaused &&
                !_state.value.blockCompleted
            ) {
                ensureWordTimerRunning()
            }
        } else {
            stopWordTimer()
        }
    }

    fun setContentDisplay(display: ReaderContentDisplay) {
        hasAppliedInitialDisplay = true
        _state.update { it.copy(contentDisplay = display) }
        val showOnlyTrans = display == ReaderContentDisplay.TRANSLATED
        scope.launch {
            preferencesStore.updateReaderPreferences {
                it.copy(
                    showOnlyTranslation = showOnlyTrans,
                    contentDisplay = display,
                )
            }
        }
    }

    fun setActiveLineIndex(index: Int) {
        val maxIdx = (loadedSegments.size - 1).coerceAtLeast(0)
        val clamped = index.coerceIn(0, maxIdx)
        val prevSnap = _state.value
        val changed = clamped != prevSnap.activeLineIndex
        val prevBlockElapsed = _wordTimerState.value.blockElapsedMs.coerceAtLeast(prevSnap.blockElapsedMs)
        if (changed && !prevSnap.blockCompleted && prevBlockElapsed >= 1000L) {
            val prevKey = currentBlockKey(prevSnap)
            val elapsed = prevBlockElapsed
            if (prevKey.isNotBlank()) {
                scope.launch {
                    preferencesStore.updateReaderBlockStats(prevKey) { existing ->
                        ReaderWordEngine.recordPartialBlockExit(existing, elapsed)
                    }
                }
            }
        }
        if (changed) {
            _wordTimerState.value = ReaderWordTimerState()
        }
        _state.update { prev ->
            if (changed) {
                prev.copy(
                    activeLineIndex = clamped,
                    activeWordIndex = 0,
                    wordElapsedMs = 0L,
                    wordDurationsMs = emptyMap(),
                    blockElapsedMs = 0L,
                    blockCompleted = false,
                )
            } else {
                prev
            }
        }
        if (changed) {
            lastTickAtMs = System.currentTimeMillis()
            if (!_state.value.isWordStudyPaused) ensureWordTimerRunning()
            // In single-block loop mode, moving to a new block switches looping audio to the new block.
            val currentSnap = _state.value
            if (currentSnap.ttsPlaying &&
                currentSnap.sourceKind == ReaderSourceKind.PDF &&
                preferences.value.loopBlockAudioEnabled
            ) {
                startPdfTtsInternal(target = currentSnap.ttsTarget, loopCurrentBlock = true)
            }
            schedulePositionSave()
        }
    }

    fun moveActiveLine(delta: Int) {
        val total = loadedSegments.size
        if (total <= 0) return
        val next = (_state.value.activeLineIndex + delta).coerceIn(0, total - 1)
        setActiveLineIndex(next)
    }

    fun setCurrentPageIndex(pageIndex: Int) {
        val clamped = pageIndex.coerceAtLeast(0)
        if (_state.value.currentPageIndex != clamped) {
            _state.update { it.copy(currentPageIndex = clamped) }
            schedulePositionSave()
        }
    }

    // --- Word-level active reading, auto-advance scoring, block timer & repeat ---

    private fun currentBlockWords(snap: ReaderUiState = _state.value): List<String> {
        val seg = loadedSegments.firstOrNull { it.globalIndex == snap.activeLineIndex } ?: return emptyList()
        return ReaderWordEngine.splitIntoWords(seg.text)
    }

    private fun currentBlockKey(snap: ReaderUiState = _state.value): String {
        val seg = loadedSegments.firstOrNull { it.globalIndex == snap.activeLineIndex } ?: return ""
        return ReaderWordEngine.buildBlockKey(snap.fileName, seg.globalIndex, seg.text)
    }

    private fun ensureWordTimerRunning() {
        val snap = _state.value
        if (!isReaderActive ||
            snap.sourceKind != ReaderSourceKind.PDF ||
            !snap.wordStudyExpanded ||
            snap.isWordStudyPaused ||
            snap.blockCompleted ||
            currentBlockWords(snap).isEmpty()
        ) {
            stopWordTimer()
            return
        }
        if (wordTimerJob?.isActive == true) return
        lastTickAtMs = System.currentTimeMillis()
        wordTimerJob = scope.launch {
            while (true) {
                val tickDelayMs = if (preferences.value.autoAdvanceEnabled) 120L else 500L
                delay(tickDelayMs)
                val now = System.currentTimeMillis()
                val delta = (now - lastTickAtMs).coerceIn(0L, 1_000L)
                lastTickAtMs = now
                val current = _state.value
                if (!isReaderActive ||
                    current.sourceKind != ReaderSourceKind.PDF ||
                    !current.wordStudyExpanded ||
                    current.isWordStudyPaused ||
                    current.blockCompleted
                ) {
                    break
                }
                val words = currentBlockWords(current)
                if (words.isEmpty()) break

                val timerNow = _wordTimerState.value
                val nextWordElapsed = timerNow.wordElapsedMs + delta
                val nextBlockElapsed = timerNow.blockElapsedMs + delta
                val prefs = preferences.value
                val limitMs = (prefs.clampedWordTimeLimitSec() * 1000f).toLong()

                if (prefs.autoAdvanceEnabled && nextWordElapsed >= limitMs) {
                    applyAdvanceWord(
                        words = words,
                        recordedWordMs = limitMs,
                        blockElapsedAtEvent = nextBlockElapsed,
                        intentional = false,
                        timedOut = true,
                    )
                } else {
                    _wordTimerState.value = ReaderWordTimerState(
                        wordElapsedMs = nextWordElapsed,
                        blockElapsedMs = nextBlockElapsed,
                    )
                }
            }
        }
    }

    private fun stopWordTimer() {
        wordTimerJob?.cancel()
        wordTimerJob = null
    }

    fun toggleWordStudyPause() {
        val nextPaused = !_state.value.isWordStudyPaused
        _state.update { it.copy(isWordStudyPaused = nextPaused) }
        if (nextPaused) {
            stopWordTimer()
        } else {
            lastTickAtMs = System.currentTimeMillis()
            ensureWordTimerRunning()
        }
    }

    fun advanceWord(intentional: Boolean = true) {
        val snap = _state.value
        val words = currentBlockWords(snap)
        if (words.isEmpty() || snap.blockCompleted) return
        val timerNow = _wordTimerState.value
        applyAdvanceWord(
            words = words,
            recordedWordMs = timerNow.wordElapsedMs,
            blockElapsedAtEvent = timerNow.blockElapsedMs,
            intentional = intentional,
            timedOut = false,
        )
    }

    fun previousWord() {
        val snap = _state.value
        if (snap.activeWordIndex <= 0) return
        _wordTimerState.value = _wordTimerState.value.copy(wordElapsedMs = 0L)
        _state.update { prev ->
            prev.copy(
                activeWordIndex = (prev.activeWordIndex - 1).coerceAtLeast(0),
                wordElapsedMs = 0L,
                blockCompleted = false,
            )
        }
        lastTickAtMs = System.currentTimeMillis()
        if (!_state.value.isWordStudyPaused) ensureWordTimerRunning()
    }

    fun selectWord(wordIndex: Int) {
        val snap = _state.value
        val words = currentBlockWords(snap)
        if (words.isEmpty()) return
        val clamped = wordIndex.coerceIn(0, words.lastIndex)
        if (clamped == snap.activeWordIndex + 1 && !snap.blockCompleted) {
            advanceWord(intentional = true)
            return
        }
        _wordTimerState.value = _wordTimerState.value.copy(wordElapsedMs = 0L)
        _state.update { prev ->
            prev.copy(
                activeWordIndex = clamped,
                wordElapsedMs = 0L,
                blockCompleted = false,
            )
        }
        lastTickAtMs = System.currentTimeMillis()
        if (!_state.value.isWordStudyPaused) ensureWordTimerRunning()
    }

    private fun applyAdvanceWord(
        words: List<String>,
        recordedWordMs: Long,
        blockElapsedAtEvent: Long,
        intentional: Boolean,
        timedOut: Boolean,
    ) {
        val snap = _state.value
        val prefs = preferences.value
        val scoreDelta = ReaderWordEngine.scoreDeltaOnAdvance(
            autoAdvanceEnabled = prefs.autoAdvanceEnabled,
            isPaused = snap.isWordStudyPaused,
            isIntentional = intentional,
            timedOut = timedOut,
        )
        val updatedDurations = snap.wordDurationsMs.toMutableMap().apply {
            put(snap.activeWordIndex, recordedWordMs)
        }
        val isLastWord = snap.activeWordIndex >= words.lastIndex
        val nextEventId = if (scoreDelta != 0) snap.lastScoreEventId + 1 else snap.lastScoreEventId
        val nextDelta = if (scoreDelta != 0) scoreDelta else snap.lastScoreDelta

        _wordTimerState.value = ReaderWordTimerState(
            wordElapsedMs = 0L,
            blockElapsedMs = blockElapsedAtEvent,
        )
        if (isLastWord) {
            stopWordTimer()
            val key = currentBlockKey(snap)
            _state.update { prev ->
                prev.copy(
                    wordDurationsMs = updatedDurations,
                    wordElapsedMs = 0L,
                    blockElapsedMs = blockElapsedAtEvent,
                    blockCompleted = true,
                    sessionScore = prev.sessionScore + scoreDelta,
                    lastScoreDelta = nextDelta,
                    lastScoreEventId = nextEventId,
                )
            }
            if (key.isNotBlank()) {
                scope.launch {
                    preferencesStore.updateReaderBlockStats(key) { existing ->
                        ReaderWordEngine.recordAttemptCompletion(existing, blockElapsedAtEvent)
                    }
                }
            }
        } else {
            _state.update { prev ->
                prev.copy(
                    activeWordIndex = prev.activeWordIndex + 1,
                    wordElapsedMs = 0L,
                    wordDurationsMs = updatedDurations,
                    blockElapsedMs = blockElapsedAtEvent,
                    sessionScore = prev.sessionScore + scoreDelta,
                    lastScoreDelta = nextDelta,
                    lastScoreEventId = nextEventId,
                )
            }
            lastTickAtMs = System.currentTimeMillis()
            if (!snap.isWordStudyPaused) ensureWordTimerRunning()
        }
    }

    /**
     * Restarts the active block from word 0, preserves previous attempt/record, and increments
     * repetitions in local DataStore storage.
     */
    fun repeatCurrentBlock() {
        val snap = _state.value
        val key = currentBlockKey(snap)
        if (key.isNotBlank()) {
            scope.launch {
                preferencesStore.updateReaderBlockStats(key) { existing ->
                    ReaderWordEngine.recordRepeatStart(existing)
                }
            }
        }
        _wordTimerState.value = ReaderWordTimerState()
        _state.update { prev ->
            prev.copy(
                activeWordIndex = 0,
                wordElapsedMs = 0L,
                wordDurationsMs = emptyMap(),
                blockElapsedMs = 0L,
                blockCompleted = false,
                isWordStudyPaused = false,
            )
        }
        lastTickAtMs = System.currentTimeMillis()
        ensureWordTimerRunning()
    }

    fun importDocument(context: Context, uri: Uri) {
        cancelActiveTask()
        stopAllPlayback(deleteTempAudio = true)

        val (fileName, _) = ReaderDocumentProcessor.queryDisplayNameAndSize(context, uri)
        val kind = ReaderDocumentProcessor.detectSourceKind(context, uri, fileName)
        if (kind == null) {
            _state.update {
                it.copy(
                    errorMessage = "Formato não suportado. Selecione um arquivo PDF (.pdf) ou áudio (.mp3, .m4a, .wav, .ogg).",
                )
            }
            return
        }

        when (kind) {
            ReaderSourceKind.PDF -> importPdf(context, uri)
            ReaderSourceKind.AUDIO -> importAudio(context, uri)
        }
    }

    private fun effectiveTargetLanguageCode(): String =
        preferences.value.preferredTranslationLanguageCode
            ?.takeIf { it.isNotBlank() }
            ?: activeTargetLanguageCode()

    private fun importPdf(context: Context, uri: Uri) {
        val targetSnapshot = effectiveTargetLanguageCode()
        loadedSegments = emptyList()
        _state.value = basePreservedState(
            isBusy = true,
            progressLabel = "Abrindo PDF…",
            progressFraction = null,
            targetLanguageCodeUsed = targetSnapshot,
        )

        taskJob = scope.launch {
            try {
                val extracted = ReaderDocumentProcessor.extractPdf(
                    context = context,
                    uri = uri,
                    onProgress = { label, fraction ->
                        _state.update { it.copy(progressLabel = label, progressFraction = fraction) }
                    },
                )
                ensureActive()
                extracted.onSuccess { pdf ->
                    loadedSegments = pdf.segments
                    val currentPrefs = preferences.value
                    val charsLimit = currentPrefs.clampedCharsPerPartLimit()
                    val parts = withContext(Dispatchers.Default) {
                        ReaderDocumentProcessor.splitIntoPartsByCharLimit(
                            segments = pdf.segments,
                            maxCharsPerPart = charsLimit,
                        )
                    }
                    val docKey = ReaderHistoryCodec.newDocumentKey()
                    val preserved = _state.value
                    _state.value = ReaderUiState(
                        isBusy = false,
                        sourceKind = ReaderSourceKind.PDF,
                        fileName = pdf.fileName,
                        fileSizeBytes = pdf.fileSizeBytes,
                        pdfPageCount = pdf.pageCount,
                        totalSourceChars = pdf.totalChars,
                        isLongContent = parts.size > 1,
                        selectedSplitCount = parts.size,
                        parts = parts,
                        targetLanguageCodeUsed = targetSnapshot,
                        timestampsSupported = false,
                        limitationNotice = buildPdfNotice(pdf.pageCount),
                        contentDisplay = preserved.contentDisplay,
                        activeLineIndex = 0,
                        currentPageIndex = 0,
                        blockStatsMap = preserved.blockStatsMap,
                        activeDocumentKey = docKey,
                        historyItems = preserved.historyItems,
                        isCloudAvailable = preserved.isCloudAvailable,
                        backupStatusMessage = preserved.backupStatusMessage,
                        backupStatusIsError = preserved.backupStatusIsError,
                    )
                    scope.launch(Dispatchers.IO) {
                        persistCurrentDocument(markUnsynced = true, overrideCharsPerPart = charsLimit)
                    }
                    ensureWordTimerRunning()
                    // Give the reader a brief breath to render page 1 smoothly before starting background translation.
                    if (currentPrefs.autoTranslateFirstPartEnabled && parts.isNotEmpty()) {
                        delay(250L)
                        ensureActive()
                        translateNextPartInternal(targetSnapshot)
                    }
                }.onFailure { err ->
                    _state.value = basePreservedState(
                        isBusy = false,
                        errorMessage = err.message ?: "Não foi possível ler o texto deste PDF.",
                    )
                }
            } catch (e: CancellationException) {
                _state.value = basePreservedState(errorMessage = "Importação cancelada.")
                throw e
            } catch (e: Exception) {
                _state.value = basePreservedState(
                    isBusy = false,
                    errorMessage = e.message ?: "Erro inesperado ao importar o PDF.",
                )
            }
        }
    }

    private fun buildPdfNotice(pageCount: Int): String {
        val truncated = if (pageCount > ReaderDocumentProcessor.MAX_PDF_PAGES) {
            " Apenas as primeiras ${ReaderDocumentProcessor.MAX_PDF_PAGES} de $pageCount páginas foram lidas."
        } else {
            ""
        }
        return "Reprodução de PDF gera áudio Kokoro em sequência por parágrafo/bloco curto, destacando cada trecho ao iniciar (sem timestamps palavra por palavra).$truncated"
    }

    private fun importAudio(context: Context, uri: Uri) {
        val targetSnapshot = activeTargetLanguageCode()
        loadedSegments = emptyList()
        _state.value = basePreservedState(
            isBusy = true,
            progressLabel = "Preparando áudio temporário…",
            targetLanguageCodeUsed = targetSnapshot,
        )

        taskJob = scope.launch {
            try {
                val staged = ReaderDocumentProcessor.stageTempAudioForPlayback(
                    context = context,
                    uri = uri,
                    onProgress = { label, fraction ->
                        _state.update { it.copy(progressLabel = label, progressFraction = fraction) }
                    },
                )
                ensureActive()
                staged.onSuccess { audio ->
                    val preserved = _state.value
                    _state.value = ReaderUiState(
                        isBusy = false,
                        sourceKind = ReaderSourceKind.AUDIO,
                        fileName = audio.fileName,
                        fileSizeBytes = audio.fileSizeBytes,
                        targetLanguageCodeUsed = targetSnapshot,
                        timestampsSupported = false,
                        limitationNotice = "Nenhum serviço de transcrição de arquivos de áudio está configurado neste app (sem endpoint STT/Whisper). Você pode reproduzir, pausar e avançar o áudio localmente; o arquivo temporário é descartado ao fechar.",
                        contentDisplay = preserved.contentDisplay,
                        audioReady = false,
                        audioPositionMs = 0L,
                        audioDurationMs = 0L,
                        blockStatsMap = preserved.blockStatsMap,
                        historyItems = preserved.historyItems,
                        isCloudAvailable = preserved.isCloudAvailable,
                        backupStatusMessage = preserved.backupStatusMessage,
                        backupStatusIsError = preserved.backupStatusIsError,
                    )
                    audioPlayer.load(
                        file = audio.tempAudioFile,
                        onPrepared = { durationMs ->
                            _state.update {
                                it.copy(audioReady = true, audioDurationMs = durationMs, errorMessage = null)
                            }
                        },
                        onCompletion = {
                            stopAudioPolling()
                            val dur = _state.value.audioDurationMs
                            _audioPositionMs.value = dur
                            _state.update {
                                it.copy(audioPlaying = false, audioPositionMs = dur)
                            }
                        },
                        onError = { message ->
                            stopAudioPolling()
                            _state.update {
                                it.copy(audioReady = false, audioPlaying = false, errorMessage = message)
                            }
                        },
                    )
                }.onFailure { err ->
                    _state.value = basePreservedState(
                        isBusy = false,
                        errorMessage = err.message ?: "Não foi possível carregar o arquivo de áudio.",
                    )
                }
            } catch (e: CancellationException) {
                _state.value = basePreservedState(errorMessage = "Importação de áudio cancelada.")
                throw e
            } catch (e: Exception) {
                _state.value = basePreservedState(
                    isBusy = false,
                    errorMessage = e.message ?: "Erro inesperado ao importar áudio.",
                )
            }
        }
    }

    fun selectSplitCount(count: Int) {
        val snap = _state.value
        if (!snap.isLongContent || snap.isBusy || snap.translatedPartCount > 0) return
        val requested = if (count == 5) 5 else 3
        val newParts = ReaderDocumentProcessor.splitIntoParts(loadedSegments, requested)
        _state.update {
            it.copy(
                selectedSplitCount = newParts.size,
                parts = newParts,
                errorMessage = null,
            )
        }
        scope.launch { persistCurrentDocument(markUnsynced = true) }
    }

    fun selectTranslationLanguage(languageCode: String) {
        val cleanCode = languageCode.trim()
        if (cleanCode.isEmpty()) return
        scope.launch {
            preferencesStore.updateReaderPreferences {
                it.copy(preferredTranslationLanguageCode = cleanCode)
            }
        }
        val snap = _state.value
        if (snap.sourceKind != ReaderSourceKind.PDF) {
            _state.update { it.copy(targetLanguageCodeUsed = cleanCode, pendingRetranslateLanguageCode = null) }
            return
        }
        if (snap.translatedPartCount == 0) {
            _state.update { it.copy(targetLanguageCodeUsed = cleanCode, pendingRetranslateLanguageCode = null) }
            scope.launch { persistCurrentDocument(markUnsynced = true) }
        } else if (!snap.targetLanguageCodeUsed.equals(cleanCode, ignoreCase = true)) {
            _state.update { it.copy(pendingRetranslateLanguageCode = cleanCode) }
        } else {
            _state.update { it.copy(pendingRetranslateLanguageCode = null) }
        }
    }

    fun retranslateInLanguage(languageCode: String) {
        val snap = _state.value
        if (snap.isBusy || snap.sourceKind != ReaderSourceKind.PDF || snap.parts.isEmpty()) return
        val cleanCode = languageCode.trim().ifBlank { effectiveTargetLanguageCode() }
        val clearedParts = ReaderHistoryCodec.clearTranslations(snap.parts)
        _state.update {
            it.copy(
                parts = clearedParts,
                targetLanguageCodeUsed = cleanCode,
                pendingRetranslateLanguageCode = null,
                translationFailedPartIndex = null,
                errorMessage = null,
            )
        }
        scope.launch {
            preferencesStore.updateReaderPreferences {
                it.copy(preferredTranslationLanguageCode = cleanCode)
            }
            persistCurrentDocument(markUnsynced = true)
        }
        taskJob?.cancel()
        taskJob = scope.launch {
            translateNextPartInternal(cleanCode)
        }
    }

    fun alignMissingChromocodeParts() {
        val snap = _state.value
        if (snap.isBusy || snap.sourceKind != ReaderSourceKind.PDF) return
        val targetCode = snap.targetLanguageCodeUsed.ifBlank { effectiveTargetLanguageCode() }
        val targetLang = getTargetLanguage(targetCode)
        val partsSnapshot = snap.parts
        taskJob?.cancel()
        taskJob = scope.launch {
            val pendingTargets = withContext(Dispatchers.Default) {
                buildList {
                    partsSnapshot.forEachIndexed { partIdx, part ->
                        if (!part.isTranslated) return@forEachIndexed
                        val translations = part.translatedSegments ?: return@forEachIndexed
                        val alignments = part.translatedWordAlignments
                        part.segments.forEachIndexed { segIdx, seg ->
                            val tr = translations.getOrNull(segIdx)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                            val existing = alignments?.getOrNull(segIdx)
                            val valid = ReaderChromocodeEngine.isValidAlignment(
                                existing,
                                ReaderWordEngine.splitIntoWords(seg.text).size,
                                ReaderWordEngine.splitIntoWords(tr).size,
                            )
                            if (!valid) {
                                add(Triple(partIdx, segIdx, seg.text to tr))
                            }
                        }
                    }
                }
            }
            if (pendingTargets.isEmpty()) return@launch
            _state.update {
                it.copy(
                    isBusy = true,
                    progressLabel = "Gerando alinhamento do Cromocode…",
                    progressFraction = 0f,
                    errorMessage = null,
                )
            }
            val result = apiClient.alignSegments(
                pairs = pendingTargets.map { it.third },
                targetLanguageCode = targetLang.code,
                targetLanguageName = targetLang.nameEn,
                onProgress = { done, total ->
                    val fraction = if (total > 0) done.toFloat() / total.toFloat() else null
                    _state.update {
                        it.copy(
                            progressLabel = "Alinhando Cromocode ($done/$total trechos)…",
                            progressFraction = fraction,
                        )
                    }
                },
            )
            result.onSuccess { computed ->
                var alignedCount = 0
                val updatedParts = _state.value.parts.mapIndexed { pIdx, part ->
                    if (!part.isTranslated) return@mapIndexed part
                    val mutableAlignments = MutableList<com.example.data.model.ReaderWordAlignment?>(part.segments.size) { sIdx ->
                        part.translatedWordAlignments?.getOrNull(sIdx)
                    }
                    var changed = false
                    pendingTargets.forEachIndexed { listIdx, (tp, ts, _) ->
                        if (tp == pIdx) {
                            val newAlign = computed.getOrNull(listIdx)
                            if (newAlign != null) {
                                mutableAlignments[ts] = newAlign
                                alignedCount += 1
                                changed = true
                            }
                        }
                    }
                    if (changed) part.copy(translatedWordAlignments = mutableAlignments.toList()) else part
                }
                _state.update {
                    it.copy(
                        isBusy = false,
                        progressLabel = "",
                        progressFraction = null,
                        parts = updatedParts,
                    )
                }
                if (alignedCount > 0) {
                    persistCurrentDocument(markUnsynced = true)
                    onBanner("Cromocode alinhado em $alignedCount trecho(s).")
                } else {
                    _state.update {
                        it.copy(errorMessage = "Não foi possível alinhar os trechos para o Cromocode. Tente retraduzir a parte.")
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        progressLabel = "",
                        progressFraction = null,
                        errorMessage = err.message ?: "Falha ao gerar alinhamento do Cromocode.",
                    )
                }
            }
        }
    }

    fun translateNextPart() {
        val snap = _state.value
        if (snap.isBusy || snap.sourceKind != ReaderSourceKind.PDF) return
        if (snap.allPartsTranslated) return
        val targetCode = snap.targetLanguageCodeUsed.ifBlank { effectiveTargetLanguageCode() }
        taskJob?.cancel()
        taskJob = scope.launch {
            translateNextPartInternal(targetCode)
        }
    }

    fun retryPendingTranslation() {
        translateNextPart()
    }

    private suspend fun translateNextPartInternal(targetCode: String) {
        val snap = _state.value
        val nextIdx = snap.nextUntranslatedPartIndex ?: return
        val part = snap.parts.getOrNull(nextIdx) ?: return
        val targetLang = getTargetLanguage(targetCode)

        _state.update {
            it.copy(
                isBusy = true,
                progressLabel = "Traduzindo parte ${nextIdx + 1} de ${snap.parts.size} para ${targetLang.flagEmoji} ${targetLang.name}…",
                progressFraction = null,
                errorMessage = null,
                translationFailedPartIndex = null,
                targetLanguageCodeUsed = targetCode,
            )
        }

        try {
            var lastProgressEmitMs = 0L
            val result = apiClient.translateSegments(
                segments = part.segments.map { it.text },
                targetLanguageCode = targetLang.code,
                targetLanguageName = targetLang.nameEn,
                onProgress = { completed, total ->
                    val nowMs = System.currentTimeMillis()
                    if (completed == 0 || completed == total || nowMs - lastProgressEmitMs >= 200L) {
                        lastProgressEmitMs = nowMs
                        val fraction = if (total > 0) completed.toFloat() / total.toFloat() else null
                        val detail = if (total > 0) " · $completed/$total trechos" else ""
                        _state.update {
                            it.copy(
                                progressLabel = "Traduzindo parte ${nextIdx + 1} de ${snap.parts.size}$detail…",
                                progressFraction = fraction,
                            )
                        }
                    }
                },
            )
            result.onSuccess { translated ->
                val currentParts = _state.value.parts
                val applied = withContext(Dispatchers.Default) {
                    val translatedTexts = translated.map { it.text }
                    val wordAlignments = translated.map { it.wordAlignment }
                    ReaderTranslationValidator.applyValidatedPartTranslation(
                        parts = currentParts,
                        partIndex = nextIdx,
                        translatedSegments = translatedTexts,
                        targetLanguageCode = targetLang.code,
                        wordAlignments = wordAlignments,
                    )
                }
                if (applied == null) {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            progressLabel = "",
                            progressFraction = null,
                            translationFailedPartIndex = nextIdx,
                            errorMessage = "Parte ${nextIdx + 1} retornou incompleta e não foi marcada como concluída. Tente novamente.",
                        )
                    }
                    return
                }
                _state.update { prev ->
                    prev.copy(
                        isBusy = false,
                        progressLabel = "",
                        progressFraction = null,
                        parts = applied,
                        targetLanguageCodeUsed = targetLang.code,
                        translationFailedPartIndex = null,
                        errorMessage = null,
                    )
                }
                scope.launch(Dispatchers.IO) {
                    persistCurrentDocument(markUnsynced = true)
                }
                if (snap.parts.size > 1) {
                    val done = nextIdx + 1
                    onBanner("Parte $done de ${snap.parts.size} traduzida para ${targetLang.name}.")
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        progressLabel = "",
                        progressFraction = null,
                        translationFailedPartIndex = nextIdx,
                        errorMessage = err.message ?: "Não foi possível traduzir a parte ${nextIdx + 1}. Tente novamente.",
                    )
                }
            }
        } catch (e: CancellationException) {
            _state.update {
                it.copy(isBusy = false, progressLabel = "", progressFraction = null)
            }
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isBusy = false,
                    progressLabel = "",
                    progressFraction = null,
                    translationFailedPartIndex = nextIdx,
                    errorMessage = e.message ?: "Erro inesperado ao traduzir a parte ${nextIdx + 1}.",
                )
            }
        }
    }

    fun cancelActiveTask() {
        taskJob?.cancel()
        taskJob = null
        _state.update { it.copy(isBusy = false, progressLabel = "", progressFraction = null) }
    }

    // --- Local Imported Audio Playback ---

    fun toggleAudioPlayback() {
        val snap = _state.value
        if (!snap.audioReady) return
        if (snap.audioPlaying) {
            pauseAudioPlayback()
        } else {
            stopPdfTts()
            if (snap.audioDurationMs > 0L && _audioPositionMs.value >= snap.audioDurationMs - 250L) {
                audioPlayer.seekTo(0L)
                _audioPositionMs.value = 0L
            }
            if (audioPlayer.play()) {
                _state.update { it.copy(audioPlaying = true, errorMessage = null) }
                startAudioPolling()
            }
        }
    }

    fun pauseAudioPlayback() {
        stopAudioPolling()
        audioPlayer.pause()
        val pos = audioPlayer.currentPositionMs()
        _audioPositionMs.value = pos
        _state.update { it.copy(audioPlaying = false, audioPositionMs = pos) }
    }

    fun seekAudioTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.audioDurationMs.coerceAtLeast(0L))
        audioPlayer.seekTo(clamped)
        _audioPositionMs.value = clamped
    }

    private fun startAudioPolling() {
        audioPollJob?.cancel()
        audioPollJob = scope.launch {
            while (true) {
                val pos = audioPlayer.currentPositionMs()
                val playing = audioPlayer.isPlaying()
                _audioPositionMs.value = pos
                if (!playing) {
                    _state.update { it.copy(audioPositionMs = pos, audioPlaying = false) }
                    break
                }
                delay(200L)
            }
        }
    }

    private fun stopAudioPolling() {
        audioPollJob?.cancel()
        audioPollJob = null
    }

    // --- PDF TTS Playback via existing KokoroTtsClient ---

    fun playPdfTts(target: ReaderTtsTarget) {
        val snap = _state.value
        if (snap.sourceKind != ReaderSourceKind.PDF || loadedSegments.isEmpty()) return
        if ((snap.ttsPlaying || snap.ttsLoading) && snap.ttsTarget == target) {
            stopPdfTts()
            return
        }
        startPdfTtsInternal(
            target = target,
            loopCurrentBlock = preferences.value.loopBlockAudioEnabled,
        )
    }

    fun applyVoiceToActiveReading(languageCode: String, voiceId: String) {
        val cleanLang = languageCode.trim()
        val cleanVoice = voiceId.trim()
        if (cleanLang.isEmpty() || cleanVoice.isEmpty()) return
        appliedVoicesByLang[cleanLang.lowercase()] = cleanVoice
        val origLang = originalLanguageCode().trim()
        if (origLang.isNotEmpty() &&
            (origLang.equals(cleanLang, ignoreCase = true) ||
                KokoroHelpers.isVoiceMatchingLanguage(cleanVoice, origLang))
        ) {
            appliedVoicesByLang[origLang.lowercase()] = cleanVoice
        }

        val langName = getTargetLanguage(cleanLang).name
        val snap = _state.value
        val appliedNotice = "Voz aplicada à leitura: $cleanVoice ($langName)"
        onBanner(appliedNotice)

        if ((snap.ttsPlaying || snap.ttsLoading) && snap.sourceKind == ReaderSourceKind.PDF) {
            val loopCurrent = preferences.value.loopBlockAudioEnabled
            when (snap.ttsTarget) {
                ReaderTtsTarget.TRANSLATED -> {
                    startPdfTtsInternal(
                        target = ReaderTtsTarget.TRANSLATED,
                        loopCurrentBlock = loopCurrent,
                        overrideTargetVoiceId = cleanVoice,
                        overrideTargetVoiceLang = cleanLang,
                    )
                }
                ReaderTtsTarget.ORIGINAL -> {
                    if (origLang.equals(cleanLang, ignoreCase = true) ||
                        KokoroHelpers.isVoiceMatchingLanguage(cleanVoice, origLang)
                    ) {
                        startPdfTtsInternal(
                            target = ReaderTtsTarget.ORIGINAL,
                            loopCurrentBlock = loopCurrent,
                            overrideOriginalVoiceId = cleanVoice,
                        )
                    } else {
                        _state.update { it.copy(ttsStatusNotice = appliedNotice) }
                    }
                }
            }
        } else {
            _state.update { it.copy(ttsStatusNotice = appliedNotice) }
        }
    }

    private fun startPdfTtsInternal(
        target: ReaderTtsTarget,
        loopCurrentBlock: Boolean,
        overrideSpeechSpeed: Float? = null,
        overrideFollowByWord: Boolean? = null,
        overrideFollowBySentence: Boolean? = null,
        overrideTargetVoiceId: String? = null,
        overrideTargetVoiceLang: String? = null,
        overrideOriginalVoiceId: String? = null,
    ) {
        val snap = _state.value
        if (snap.sourceKind != ReaderSourceKind.PDF || loadedSegments.isEmpty()) return
        ttsSpeedRestartJob?.cancel()
        stopVisualFollowJob()
        if (snap.audioPlaying) {
            pauseAudioPlayback()
        }

        val activeSpeechSpeed = sanitizeReaderSpeechSpeed(
            overrideSpeechSpeed ?: preferences.value.clampedReaderSpeechSpeed(),
        )
        val startFrom = snap.activeLineIndex.coerceIn(0, loadedSegments.lastIndex)
        val fallbackTargetLang = snap.targetLanguageCodeUsed.ifBlank { activeTargetLanguageCode() }
        val origLang = originalLanguageCode().ifBlank { fallbackTargetLang }

        val playableEntries = ReaderTtsPayloadBuilder.buildEntries(
            segments = loadedSegments,
            parts = snap.parts,
            target = target,
            startFromIndex = startFrom,
            loopCurrentBlock = loopCurrentBlock,
            originalLanguageCode = origLang,
            fallbackTargetLanguageCode = fallbackTargetLang,
        )

        if (playableEntries.isEmpty()) {
            if (loopCurrentBlock && snap.ttsPlaying) {
                stopPdfTts()
            }
            onBanner(
                if (target == ReaderTtsTarget.TRANSLATED) {
                    "Traduza a parte atual antes de ouvir a tradução."
                } else {
                    "Nenhum texto original disponível para leitura."
                },
            )
            return
        }

        val defaultLangCode = playableEntries.first().languageCode
        val voiceMode = ttsVoiceMode()
        val segmentLanguageCodes = playableEntries.map { it.languageCode }
        val segmentVoices: List<String?> = if (target == ReaderTtsTarget.TRANSLATED) {
            playableEntries.map { entry ->
                val overrideMatch = overrideTargetVoiceId?.takeIf { candidate ->
                    val sameLang = overrideTargetVoiceLang?.equals(entry.languageCode, ignoreCase = true) == true
                    (sameLang || KokoroHelpers.isVoiceMatchingLanguage(candidate, entry.languageCode)) &&
                        KokoroHelpers.isVoiceMatchingLanguage(candidate, entry.languageCode)
                }
                val appliedMatch = appliedVoicesByLang[entry.languageCode.lowercase()]?.takeIf { candidate ->
                    KokoroHelpers.isVoiceMatchingLanguage(candidate, entry.languageCode)
                }
                val resolved = overrideMatch ?: appliedMatch ?: resolveTargetVoice(entry.languageCode)
                if (resolved != null && KokoroHelpers.isVoiceMatchingLanguage(resolved, entry.languageCode)) {
                    resolved
                } else {
                    null
                }
            }
        } else {
            val appliedOriginal = overrideOriginalVoiceId?.takeIf { candidate ->
                KokoroHelpers.isVoiceMatchingLanguage(candidate, origLang)
            } ?: appliedVoicesByLang[origLang.lowercase()]?.takeIf { candidate ->
                KokoroHelpers.isVoiceMatchingLanguage(candidate, origLang)
            }
            val resolvedOriginal = appliedOriginal ?: resolveOriginalVoice()
            val validOriginal = if (resolvedOriginal != null &&
                KokoroHelpers.isVoiceMatchingLanguage(resolvedOriginal, origLang)
            ) {
                resolvedOriginal
            } else {
                null
            }
            playableEntries.map { validOriginal }
        }

        if (voiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
            val missingIndex = segmentVoices.indexOfFirst { it.isNullOrBlank() }
            if (missingIndex >= 0) {
                val missingLang = getTargetLanguage(segmentLanguageCodes[missingIndex])
                val targetLabel = if (target == ReaderTtsTarget.ORIGINAL) "texto original" else "tradução"
                val msg = "O Kokoro não possui voz compatível para o $targetLabel (${missingLang.name}). Para evitar leitura com sotaque errado, configure uma voz ou selecione Voz do sistema em Configurações."
                _state.update {
                    it.copy(
                        ttsPlaying = false,
                        ttsActiveSegmentIndex = null,
                        ttsActiveWordIndex = null,
                        ttsActiveSentenceWordRange = null,
                        errorMessage = msg,
                    )
                }
                onBanner(msg)
                return
            }
        }

        val speedTag = com.example.data.model.formatReaderSpeechSpeed(activeSpeechSpeed)
        val firstVoice = segmentVoices.firstOrNull()
        val voiceNoticeSuffix = if (voiceMode == TtsVoiceMode.KOKORO_FASTAPI && !firstVoice.isNullOrBlank()) {
            val langTag = if (target == ReaderTtsTarget.ORIGINAL) "Original" else "Tradução"
            " · $langTag · $speedTag · voz $firstVoice (${KokoroHelpers.kokoroLanguageName(firstVoice)})"
        } else {
            val langTag = if (target == ReaderTtsTarget.ORIGINAL) "Original" else "Tradução"
            " · $langTag · $speedTag · voz do sistema (${getTargetLanguage(defaultLangCode).name})"
        }
        val initialNotice = if (loopCurrentBlock) {
            "Loop · Bloco ${startFrom + 1}$voiceNoticeSuffix"
        } else {
            "Bloco 1 de ${playableEntries.size}$voiceNoticeSuffix"
        }

        _ttsFollowState.value = ReaderTtsFollowState()
        _state.update {
            it.copy(
                ttsPlaying = true,
                ttsLoading = false,
                ttsTarget = target,
                ttsActiveSegmentIndex = playableEntries.first().globalIndex,
                ttsActiveWordIndex = null,
                ttsActiveSentenceWordRange = null,
                ttsStatusNotice = initialNotice,
                errorMessage = null,
            )
        }

        ttsClient.speakSegments(
            scope = scope,
            segments = playableEntries.map { it.text },
            languageCode = defaultLangCode,
            voiceMode = voiceMode,
            kokoroVoiceId = firstVoice,
            segmentKokoroVoices = segmentVoices,
            segmentLanguageCodes = segmentLanguageCodes,
            speechSpeed = activeSpeechSpeed,
            minSpeechSpeed = MIN_READER_SPEECH_SPEED,
            loopSingleSegment = loopCurrentBlock,
            onLoadingChanged = { loading ->
                _state.update { it.copy(ttsLoading = loading) }
            },
            onStarted = {
                _state.update { it.copy(ttsPlaying = true, ttsLoading = false) }
            },
            onSegmentStarted = { localIdx ->
                val entry = playableEntries.getOrNull(localIdx) ?: return@speakSegments
                val globalIdx = entry.globalIndex
                val segVoice = segmentVoices.getOrNull(localIdx)
                val liveSpeechSpeed = preferences.value.clampedReaderSpeechSpeed()
                val liveSpeedTag = formatReaderSpeechSpeed(liveSpeechSpeed)
                val segNoticeSuffix = if (voiceMode == TtsVoiceMode.KOKORO_FASTAPI && !segVoice.isNullOrBlank()) {
                    val langTag = if (target == ReaderTtsTarget.ORIGINAL) "Original" else "Tradução"
                    " · $langTag · $liveSpeedTag · voz $segVoice (${KokoroHelpers.kokoroLanguageName(segVoice)})"
                } else {
                    val langTag = if (target == ReaderTtsTarget.ORIGINAL) "Original" else "Tradução"
                    " · $langTag · $liveSpeedTag · voz do sistema (${getTargetLanguage(entry.languageCode).name})"
                }
                val notice = if (loopCurrentBlock) {
                    "Loop · Bloco ${startFrom + 1}$segNoticeSuffix"
                } else {
                    "Bloco ${localIdx + 1} de ${playableEntries.size}$segNoticeSuffix"
                }
                val autoFollow = preferences.value.autoFollowPlayback && !loopCurrentBlock
                activeSpokenSegmentText = entry.text
                activeSpokenSegmentStartedAtMs = System.currentTimeMillis()
                _state.update { prev ->
                    prev.copy(
                        ttsLoading = false,
                        // Always keep the spoken paragraph highlighted so the user never loses their place.
                        ttsActiveSegmentIndex = globalIdx,
                        ttsStatusNotice = notice,
                        // Only move activeLineIndex (which drives auto-scroll & auto-page-turn) when enabled.
                        activeLineIndex = if (autoFollow) globalIdx else prev.activeLineIndex,
                    )
                }
                startVisualFollowJob(
                    text = entry.text,
                    speechSpeed = liveSpeechSpeed,
                    forceWord = overrideFollowByWord,
                    forceSentence = overrideFollowBySentence,
                )
            },
            onSegmentDurationMs = { localIdx, durationMs ->
                val entry = playableEntries.getOrNull(localIdx) ?: return@speakSegments
                if (durationMs > 0L && activeSpokenSegmentText == entry.text) {
                    val liveSpeechSpeed = preferences.value.clampedReaderSpeechSpeed()
                    startVisualFollowJob(
                        text = entry.text,
                        speechSpeed = liveSpeechSpeed,
                        exactDurationMs = durationMs,
                        elapsedAlreadyMs = (System.currentTimeMillis() - activeSpokenSegmentStartedAtMs).coerceAtLeast(0L),
                        forceWord = overrideFollowByWord,
                        forceSentence = overrideFollowBySentence,
                    )
                }
            },
            onFinished = {
                stopVisualFollowJob()
                activeSpokenSegmentText = null
                _ttsFollowState.value = ReaderTtsFollowState()
                _state.update {
                    it.copy(
                        ttsPlaying = false,
                        ttsLoading = false,
                        ttsActiveSegmentIndex = null,
                        ttsActiveWordIndex = null,
                        ttsActiveSentenceWordRange = null,
                    )
                }
            },
            onError = { msg ->
                stopVisualFollowJob()
                activeSpokenSegmentText = null
                _ttsFollowState.value = ReaderTtsFollowState()
                _state.update {
                    it.copy(
                        ttsPlaying = false,
                        ttsLoading = false,
                        ttsActiveSegmentIndex = null,
                        ttsActiveWordIndex = null,
                        ttsActiveSentenceWordRange = null,
                        errorMessage = msg,
                    )
                }
                onBanner(msg)
            },
        )
    }

    private fun startVisualFollowJob(
        text: String,
        speechSpeed: Float,
        exactDurationMs: Long? = null,
        elapsedAlreadyMs: Long = 0L,
        forceWord: Boolean? = null,
        forceSentence: Boolean? = null,
    ) {
        ttsFollowJob?.cancel()
        val prefs = preferences.value
        val byWord = forceWord ?: prefs.followByWordEnabled
        val bySentence = forceSentence ?: (!byWord && prefs.followBySentenceEnabled)
        if (!byWord && !bySentence) {
            _ttsFollowState.value = ReaderTtsFollowState()
            return
        }

        val totalDurationMs = exactDurationMs?.takeIf { it > 0L }
            ?: ReaderFollowEstimator.estimateSegmentDurationMs(text, speechSpeed)
        if (totalDurationMs <= 0L) return

        val startTimeRef = System.currentTimeMillis() - elapsedAlreadyMs.coerceAtLeast(0L)
        // Run follow-timing math on Dispatchers.Default and emit only on _ttsFollowState so
        // UI buttons, menus, headers, and inactive paragraphs never recompose during playback.
        ttsFollowJob = scope.launch(Dispatchers.Default) {
            if (byWord) {
                val words = ReaderFollowEstimator.splitWords(text)
                if (words.isEmpty()) return@launch
                val offsets = ReaderFollowEstimator.computeWordStartOffsetsMs(words, totalDurationMs)
                var lastIdx = -1
                while (true) {
                    val elapsed = (System.currentTimeMillis() - startTimeRef).coerceAtLeast(0L)
                    val activeIdx = ReaderFollowEstimator.activeIndexAt(offsets, elapsed)
                    if (activeIdx != lastIdx) {
                        lastIdx = activeIdx
                        _ttsFollowState.value = ReaderTtsFollowState(
                            wordIndex = activeIdx,
                            sentenceWordRange = null,
                        )
                    }
                    if (activeIdx >= offsets.lastIndex) break
                    val nextOffset = offsets[activeIdx + 1]
                    val waitMs = (nextOffset - elapsed).coerceIn(25L, 250L)
                    delay(waitMs)
                }
            } else {
                val sentences = ReaderFollowEstimator.splitSentenceRanges(text)
                if (sentences.isEmpty()) return@launch
                val offsets = ReaderFollowEstimator.computeSentenceStartOffsetsMs(sentences, totalDurationMs)
                var lastIdx = -1
                while (true) {
                    val elapsed = (System.currentTimeMillis() - startTimeRef).coerceAtLeast(0L)
                    val activeIdx = ReaderFollowEstimator.activeIndexAt(offsets, elapsed)
                    if (activeIdx != lastIdx) {
                        lastIdx = activeIdx
                        val range = sentences[activeIdx].wordRange
                        _ttsFollowState.value = ReaderTtsFollowState(
                            wordIndex = null,
                            sentenceWordRange = range,
                        )
                    }
                    if (activeIdx >= offsets.lastIndex) break
                    val nextOffset = offsets[activeIdx + 1]
                    val waitMs = (nextOffset - elapsed).coerceIn(40L, 400L)
                    delay(waitMs)
                }
            }
        }
    }

    private fun stopVisualFollowJob() {
        ttsFollowJob?.cancel()
        ttsFollowJob = null
    }

    fun stopPdfTts() {
        ttsSpeedRestartJob?.cancel()
        stopVisualFollowJob()
        activeSpokenSegmentText = null
        val hadFollow = _ttsFollowState.value.wordIndex != null ||
            _ttsFollowState.value.sentenceWordRange != null
        _ttsFollowState.value = ReaderTtsFollowState()
        if (_state.value.ttsPlaying ||
            _state.value.ttsLoading ||
            hadFollow ||
            _state.value.ttsActiveSegmentIndex != null ||
            _state.value.ttsActiveWordIndex != null ||
            _state.value.ttsActiveSentenceWordRange != null
        ) {
            ttsClient.stopAll()
            _state.update {
                it.copy(
                    ttsPlaying = false,
                    ttsLoading = false,
                    ttsActiveSegmentIndex = null,
                    ttsActiveWordIndex = null,
                    ttsActiveSentenceWordRange = null,
                )
            }
        }
    }

    fun pausePlayback() {
        if (_state.value.audioPlaying) pauseAudioPlayback()
        stopPdfTts()
        stopWordTimer()
        if (_state.value.eyeTrackingEnabled) {
            setEyeTrackingEnabled(false)
        }
    }

    private fun stopAllPlayback(deleteTempAudio: Boolean) {
        ttsSpeedRestartJob?.cancel()
        stopVisualFollowJob()
        activeSpokenSegmentText = null
        stopWordTimer()
        stopAudioPolling()
        audioPlayer.release(deleteFile = deleteTempAudio)
        ttsClient.stopAll()
    }

    // --- Local PDF & Translation History + Manual Supabase Backup ---

    fun refreshCloudAvailability() {
        scope.launch {
            val available = supabaseClient.isConfigured() && preferencesStore.getSupabaseSession() != null
            _state.update { it.copy(isCloudAvailable = available) }
        }
    }

    fun clearBackupStatus() {
        _state.update { it.copy(backupStatusMessage = null, backupStatusIsError = false) }
    }

    private fun setBackupStatus(message: String, isError: Boolean) {
        _state.update { it.copy(backupStatusMessage = message, backupStatusIsError = isError) }
        onBanner(message)
    }

    private suspend fun persistCurrentDocument(
        markUnsynced: Boolean,
        overrideCharsPerPart: Int? = null,
    ) {
        val snap = _state.value
        val docKey = snap.activeDocumentKey ?: return
        if (snap.sourceKind != ReaderSourceKind.PDF || snap.parts.isEmpty()) return
        val fallbackTarget = activeTargetLanguageCode()
        val fallbackCharsLimit = preferences.value.clampedCharsPerPartLimit()
        try {
            withContext(Dispatchers.IO) {
                val existing = historyDao.getByKey(docKey)
                val now = System.currentTimeMillis()
                val storedPayload = ReaderHistoryCodec.storePartsPayload(
                    historyDir = historyDir,
                    documentKey = docKey,
                    parts = snap.parts,
                )
                val entity = ReaderDocumentHistoryEntity(
                    documentKey = docKey,
                    fileName = snap.fileName,
                    fileSizeBytes = snap.fileSizeBytes,
                    pdfPageCount = snap.pdfPageCount,
                    totalSourceChars = snap.totalSourceChars,
                    charsPerPartLimit = overrideCharsPerPart
                        ?: existing?.charsPerPartLimit
                        ?: fallbackCharsLimit,
                    targetLanguageCode = snap.targetLanguageCodeUsed.ifBlank { fallbackTarget },
                    partsJson = storedPayload,
                    translatedPartCount = snap.translatedPartCount,
                    totalPartCount = snap.parts.size,
                    activeLineIndex = snap.activeLineIndex,
                    currentPageIndex = snap.currentPageIndex,
                    isBackedUp = if (markUnsynced) false else (existing?.isBackedUp ?: false),
                    lastBackedUpAtMs = existing?.lastBackedUpAtMs,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now,
                )
                historyDao.upsert(entity)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    backupStatusMessage = "Não foi possível salvar no histórico local: ${e.message ?: "erro de armazenamento."}",
                    backupStatusIsError = true,
                )
            }
        }
    }

    private fun schedulePositionSave() {
        val snap = _state.value
        val docKey = snap.activeDocumentKey ?: return
        if (snap.sourceKind != ReaderSourceKind.PDF) return
        positionSaveJob?.cancel()
        positionSaveJob = scope.launch {
            delay(600L)
            val current = _state.value
            if (current.activeDocumentKey != docKey || current.sourceKind != ReaderSourceKind.PDF) return@launch
            runCatching {
                withContext(Dispatchers.IO) {
                    historyDao.updatePosition(
                        documentKey = docKey,
                        activeLineIndex = current.activeLineIndex,
                        currentPageIndex = current.currentPageIndex,
                    )
                }
            }
        }
    }

    fun openHistoryDocument(documentKey: String) {
        cancelActiveTask()
        stopAllPlayback(deleteTempAudio = true)
        positionSaveJob?.cancel()
        scope.launch {
            val loaded = runCatching {
                withContext(Dispatchers.IO) {
                    val doc = historyDao.getByKey(documentKey) ?: return@withContext null
                    val parts = ReaderHistoryCodec.decodeParts(historyDir, doc.partsJson)
                    doc to parts
                }
            }.getOrElse { err ->
                setBackupStatus("Erro ao abrir PDF do histórico: ${err.message ?: "falha local."}", isError = true)
                return@launch
            }
            if (loaded == null) {
                setBackupStatus("Documento não encontrado no histórico local.", isError = true)
                return@launch
            }
            val (doc, parts) = loaded
            if (parts.isEmpty()) {
                setBackupStatus("Não foi possível restaurar os trechos de \"${doc.fileName}\".", isError = true)
                return@launch
            }
            loadedSegments = parts.flatMap { it.segments }
            val preserved = _state.value
            val maxLine = (loadedSegments.size - 1).coerceAtLeast(0)
            _state.value = ReaderUiState(
                isBusy = false,
                sourceKind = ReaderSourceKind.PDF,
                fileName = doc.fileName,
                fileSizeBytes = doc.fileSizeBytes,
                pdfPageCount = doc.pdfPageCount,
                totalSourceChars = doc.totalSourceChars,
                isLongContent = parts.size > 1,
                selectedSplitCount = parts.size,
                parts = parts,
                targetLanguageCodeUsed = doc.targetLanguageCode.ifBlank { effectiveTargetLanguageCode() },
                timestampsSupported = false,
                limitationNotice = buildPdfNotice(doc.pdfPageCount),
                contentDisplay = preserved.contentDisplay,
                activeLineIndex = doc.activeLineIndex.coerceIn(0, maxLine),
                currentPageIndex = doc.currentPageIndex.coerceAtLeast(0),
                blockStatsMap = preserved.blockStatsMap,
                activeDocumentKey = doc.documentKey,
                historyItems = preserved.historyItems,
                isCloudAvailable = preserved.isCloudAvailable,
                backupStatusMessage = null,
                backupStatusIsError = false,
            )
            ensureWordTimerRunning()
            onBanner("PDF \"${doc.fileName}\" reaberto do histórico local.")
        }
    }

    fun backupDocument(documentKey: String) {
        if (_state.value.isBackingUp || _state.value.isRestoringBackup) return
        scope.launch {
            val session = resolveSupabaseSessionForBackup() ?: return@launch
            val docForCloud = runCatching {
                withContext(Dispatchers.IO) {
                    val doc = historyDao.getByKey(documentKey) ?: return@withContext null
                    val fullJson = ReaderHistoryCodec.resolvePartsJson(historyDir, doc.partsJson)
                    doc.copy(partsJson = fullJson)
                }
            }.getOrElse { err ->
                setBackupStatus("Erro ao preparar PDF para backup: ${err.message ?: "falha local."}", isError = true)
                return@launch
            }
            if (docForCloud == null) {
                setBackupStatus("Documento não encontrado localmente.", isError = true)
                return@launch
            }
            _state.update { it.copy(isBackingUp = true, backupStatusMessage = null, backupStatusIsError = false) }
            val now = System.currentTimeMillis()
            val result = supabaseClient.upsertReaderDocument(
                accessToken = session.first,
                userId = session.second,
                doc = docForCloud.copy(updatedAtMs = maxOf(docForCloud.updatedAtMs, now)),
            )
            _state.update { it.copy(isBackingUp = false) }
            result.onSuccess {
                runCatching { withContext(Dispatchers.IO) { historyDao.markBackedUp(documentKey, now) } }
                setBackupStatus("Backup de \"${docForCloud.fileName}\" salvo no banco de dados.", isError = false)
            }.onFailure { err ->
                setBackupStatus(err.message ?: "Falha ao salvar backup no Supabase.", isError = true)
            }
        }
    }

    fun backupAllHistory() {
        if (_state.value.isBackingUp || _state.value.isRestoringBackup) return
        scope.launch {
            val session = resolveSupabaseSessionForBackup() ?: return@launch
            val docsForCloud = runCatching {
                withContext(Dispatchers.IO) {
                    historyDao.getAll().map { doc ->
                        doc.copy(partsJson = ReaderHistoryCodec.resolvePartsJson(historyDir, doc.partsJson))
                    }
                }
            }.getOrElse { err ->
                setBackupStatus("Erro ao ler PDFs para backup: ${err.message ?: "falha local."}", isError = true)
                return@launch
            }
            if (docsForCloud.isEmpty()) {
                setBackupStatus("Nenhum PDF no histórico local para backup.", isError = false)
                return@launch
            }
            _state.update { it.copy(isBackingUp = true, backupStatusMessage = null, backupStatusIsError = false) }
            val now = System.currentTimeMillis()
            val result = supabaseClient.upsertAllReaderDocuments(
                accessToken = session.first,
                userId = session.second,
                docs = docsForCloud,
            )
            _state.update { it.copy(isBackingUp = false) }
            result.onSuccess { count ->
                runCatching {
                    withContext(Dispatchers.IO) {
                        docsForCloud.forEach { historyDao.markBackedUp(it.documentKey, now) }
                    }
                }
                val label = if (count == 1) "1 PDF salvo" else "$count PDFs salvos"
                setBackupStatus("Backup concluído: $label no banco de dados.", isError = false)
            }.onFailure { err ->
                setBackupStatus(err.message ?: "Falha ao salvar backup no Supabase.", isError = true)
            }
        }
    }

    fun restoreHistoryFromBackup() {
        if (_state.value.isBackingUp || _state.value.isRestoringBackup) return
        scope.launch {
            val session = resolveSupabaseSessionForBackup() ?: return@launch
            _state.update { it.copy(isRestoringBackup = true, backupStatusMessage = null, backupStatusIsError = false) }
            val result = supabaseClient.fetchReaderDocuments(
                accessToken = session.first,
                userId = session.second,
            )
            _state.update { it.copy(isRestoringBackup = false) }
            result.onSuccess { remoteDocs ->
                if (remoteDocs.isEmpty()) {
                    setBackupStatus("Nenhum backup de PDF encontrado na sua conta.", isError = false)
                    return@onSuccess
                }
                val mergedCount = runCatching {
                    withContext(Dispatchers.IO) {
                        var count = 0
                        for (remote in remoteDocs) {
                            val local = historyDao.getByKey(remote.documentKey)
                            if (local == null || remote.updatedAtMs >= local.updatedAtMs) {
                                val storedPayload = ReaderHistoryCodec.storeRawPayload(
                                    historyDir = historyDir,
                                    documentKey = remote.documentKey,
                                    rawJson = remote.partsJson,
                                )
                                historyDao.upsert(remote.copy(partsJson = storedPayload))
                                count++
                            }
                        }
                        count
                    }
                }.getOrElse { err ->
                    setBackupStatus("Erro ao salvar backup restaurado: ${err.message ?: "falha local."}", isError = true)
                    return@onSuccess
                }
                val label = if (mergedCount == 1) "1 PDF restaurado/atualizado" else "$mergedCount PDFs restaurados/atualizados"
                setBackupStatus("Restauração concluída: $label.", isError = false)
            }.onFailure { err ->
                setBackupStatus(err.message ?: "Falha ao restaurar backup do Supabase.", isError = true)
            }
        }
    }

    fun clearTranslationHistory(documentKey: String) {
        scope.launch {
            val clearedBundle = runCatching {
                withContext(Dispatchers.IO) {
                    val existing = historyDao.getByKey(documentKey) ?: return@withContext null
                    val decoded = ReaderHistoryCodec.decodeParts(historyDir, existing.partsJson)
                    val clearedParts = ReaderHistoryCodec.clearTranslations(decoded)
                    val now = System.currentTimeMillis()
                    val fullClearedJson = ReaderHistoryCodec.encodeParts(clearedParts)
                    val storedPayload = ReaderHistoryCodec.storeRawPayload(
                        historyDir = historyDir,
                        documentKey = documentKey,
                        rawJson = fullClearedJson,
                    )
                    val clearedEntity = existing.copy(
                        partsJson = storedPayload,
                        translatedPartCount = 0,
                        isBackedUp = false,
                        updatedAtMs = now,
                    )
                    historyDao.upsert(clearedEntity)
                    Triple(existing, clearedEntity.copy(partsJson = fullClearedJson), clearedParts)
                }
            }.getOrElse { err ->
                setBackupStatus("Erro ao limpar traduções: ${err.message ?: "falha local."}", isError = true)
                return@launch
            } ?: return@launch

            val (existing, clearedForCloud, clearedParts) = clearedBundle
            val now = clearedForCloud.updatedAtMs

            if (_state.value.activeDocumentKey == documentKey) {
                stopPdfTts()
                _state.update { prev ->
                    prev.copy(
                        parts = clearedParts,
                        translationFailedPartIndex = null,
                        errorMessage = null,
                    )
                }
            }

            val session = if (supabaseClient.isConfigured()) preferencesStore.getSupabaseSession() else null
            if (session != null && (existing.isBackedUp || existing.lastBackedUpAtMs != null)) {
                val remoteResult = supabaseClient.upsertReaderDocument(
                    accessToken = session.first,
                    userId = session.second,
                    doc = clearedForCloud,
                )
                remoteResult.onSuccess {
                    runCatching { withContext(Dispatchers.IO) { historyDao.markBackedUp(documentKey, now) } }
                    setBackupStatus("Traduções de \"${existing.fileName}\" limpas localmente e no banco.", isError = false)
                }.onFailure { err ->
                    setBackupStatus(
                        "Traduções limpas localmente, mas falhou ao atualizar o banco: ${err.message ?: "erro de rede."}",
                        isError = true,
                    )
                }
            } else {
                setBackupStatus("Traduções de \"${existing.fileName}\" limpas localmente.", isError = false)
            }
        }
    }

    fun deleteHistoryDocument(context: Context, documentKey: String) {
        scope.launch {
            val existingInfo = runCatching {
                withContext(Dispatchers.IO) {
                    val existing = historyDao.getByKey(documentKey)
                    historyDao.deleteByKey(documentKey)
                    ReaderHistoryCodec.deleteExternalPayloadIfAny(historyDir, documentKey)
                    existing
                }
            }.getOrNull()
            val fileName = existingInfo?.fileName ?: "PDF"
            val wasBackedUp = existingInfo?.isBackedUp == true || existingInfo?.lastBackedUpAtMs != null

            if (_state.value.activeDocumentKey == documentKey) {
                clearDocument(context)
            }

            val session = if (supabaseClient.isConfigured()) preferencesStore.getSupabaseSession() else null
            if (session != null) {
                val remoteResult = supabaseClient.deleteReaderDocument(
                    accessToken = session.first,
                    userId = session.second,
                    documentKey = documentKey,
                )
                remoteResult.onSuccess {
                    setBackupStatus("\"$fileName\" removido localmente e do banco de dados.", isError = false)
                }.onFailure { err ->
                    val prefix = if (wasBackedUp) {
                        "\"$fileName\" removido localmente, mas falhou ao remover do banco: "
                    } else {
                        "\"$fileName\" removido localmente (banco não atualizado: "
                    }
                    setBackupStatus("$prefix${err.message ?: "erro de rede."}", isError = wasBackedUp)
                }
            } else {
                val note = if (wasBackedUp) {
                    "\"$fileName\" removido localmente. Faça login no Supabase para remover também do banco."
                } else {
                    "\"$fileName\" removido do histórico local."
                }
                setBackupStatus(note, isError = false)
            }
        }
    }

    private suspend fun resolveSupabaseSessionForBackup(): Triple<String, String, String>? {
        if (!supabaseClient.isConfigured()) {
            _state.update { it.copy(isCloudAvailable = false) }
            setBackupStatus(
                "Supabase não configurado neste app. Configure SUPABASE_URL e SUPABASE_ANON_KEY para usar o backup na nuvem.",
                isError = true,
            )
            return null
        }
        val session = preferencesStore.getSupabaseSession()
        if (session == null) {
            _state.update { it.copy(isCloudAvailable = false) }
            setBackupStatus(
                "Faça login na sua conta (Configurações) para fazer backup ou restaurar PDFs na nuvem.",
                isError = true,
            )
            return null
        }
        _state.update { it.copy(isCloudAvailable = true) }
        return session
    }

    fun clearDocument(context: Context) {
        cancelActiveTask()
        positionSaveJob?.cancel()
        stopAllPlayback(deleteTempAudio = true)
        ReaderDocumentProcessor.cleanupOrphanedTempFiles(context)
        loadedSegments = emptyList()
        _state.value = basePreservedState()
    }

    fun release() {
        cancelActiveTask()
        positionSaveJob?.cancel()
        stopAllPlayback(deleteTempAudio = true)
        loadedSegments = emptyList()
    }
}
