package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ChispaApplication
import com.example.data.local.ConversationEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.AdminFilterConfig
import com.example.data.model.AppRoute
import com.example.data.model.AuthUiState
import com.example.data.model.AuthUser
import com.example.data.model.CefrLevel
import com.example.data.model.CorrectionStage
import com.example.data.model.DEFAULT_TARGET_CODE
import com.example.data.model.FlameMood
import com.example.data.model.FuelDropKind
import com.example.data.model.GameMode
import com.example.data.model.GameType
import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.KokoroHelpers
import com.example.data.model.KokoroVoice
import com.example.data.model.MemoryCategory
import com.example.data.model.PersonalityItemKind
import com.example.data.model.RoastIntensity
import com.example.data.model.SituationPersonalityConfig
import com.example.data.model.Sm2Algorithm
import com.example.data.model.StudySituation
import com.example.data.model.TtsVoiceMode
import com.example.data.model.TutorReply
import com.example.data.model.TutorSituationType
import com.example.data.model.TutorSpeechSection
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceInteractionState
import com.example.data.model.VoicePhase
import com.example.data.model.VoiceTurnMetrics
import com.example.data.model.VoiceTurnRoute
import com.example.data.model.WaterThreatMode
import com.example.data.model.getNativeLanguageName
import com.example.data.model.getTargetLanguage
import com.example.data.remote.ChatHistoryTurn
import com.example.data.remote.ChispaApiClient
import com.example.data.remote.KokoroTtsClient
import com.example.data.remote.MemoryNote
import com.example.data.remote.PersonalityPromptBuilder
import com.example.data.remote.SupabaseRestClient
import com.example.data.remote.TutorRequestPayload
import com.example.data.repository.ChispaRepository
import com.example.data.speech.VoiceSpeechEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChispaViewModel(
    private val repository: ChispaRepository,
    private val apiClient: ChispaApiClient,
    private val ttsClient: KokoroTtsClient,
    private val supabaseClient: SupabaseRestClient,
    private val speechEngine: VoiceSpeechEngine,
    private val readerHistoryDir: java.io.File? = null,
) : ViewModel() {

    private val _isBootstrapped = MutableStateFlow(false)
    val isBootstrapped: StateFlow<Boolean> = _isBootstrapped.asStateFlow()

    val preferences: StateFlow<UserPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val languages: StateFlow<List<UserLanguageEntity>> = repository.languagesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeLanguage: StateFlow<UserLanguageEntity> = languages
        .map { list ->
            list.firstOrNull { it.isActive }
                ?: list.firstOrNull()
                ?: UserLanguageEntity(code = DEFAULT_TARGET_CODE, cefrLevel = CefrLevel.A1.code, isActive = true)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            UserLanguageEntity(code = DEFAULT_TARGET_CODE, cefrLevel = CefrLevel.A1.code, isActive = true),
        )

    private val activeCodeFlow = activeLanguage.map { it.code }.distinctUntilChanged()

    val lessons: StateFlow<List<StudyLessonEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeLessons(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeFlashcards(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dueFlashcards: StateFlow<List<FlashcardEntity>> = flashcards
        .map { list ->
            val today = Sm2Algorithm.todayUtcEpochDay()
            list.filter { !it.suspended && it.nextReviewEpochDay <= today }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeConversations(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedChatId = MutableStateFlow<Long?>(null)
    val selectedChatId: StateFlow<Long?> = _selectedChatId.asStateFlow()

    val activeChatMessages: StateFlow<List<MessageEntity>> = _selectedChatId
        .flatMapLatest { id -> if (id != null) repository.observeMessages(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories: StateFlow<List<TutorMemoryEntity>> = repository.memoriesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val gameSessions: StateFlow<List<GameSessionEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeGameSessions(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val grammarTopics: StateFlow<List<GrammarTopicEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeGrammarTopics(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val grammarSessions: StateFlow<List<GrammarPracticeSessionEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeGrammarSessions(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val phrasebookEntries: StateFlow<List<PhrasebookEntryEntity>> = activeCodeFlow
        .flatMapLatest { repository.observePhrasebook(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val situationHistory: StateFlow<List<SituationHistoryEntity>> = activeCodeFlow
        .flatMapLatest { repository.observeSituationHistory(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _currentRoute = MutableStateFlow(AppRoute.SPEAK)
    val currentRoute: StateFlow<AppRoute> = _currentRoute.asStateFlow()
    private val _previousRoute = MutableStateFlow(AppRoute.SPEAK)

    private val _voiceState = MutableStateFlow(VoiceInteractionState())
    val voiceState: StateFlow<VoiceInteractionState> = _voiceState.asStateFlow()

    private val _isChatSending = MutableStateFlow(false)
    val isChatSending: StateFlow<Boolean> = _isChatSending.asStateFlow()

    private val _isSpeakingText = MutableStateFlow(false)
    val isSpeakingText: StateFlow<Boolean> = _isSpeakingText.asStateFlow()

    private val _speakingKey = MutableStateFlow<String?>(null)
    val speakingKey: StateFlow<String?> = _speakingKey.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _kokoroVoices = MutableStateFlow<List<KokoroVoice>>(emptyList())
    val kokoroVoices: StateFlow<List<KokoroVoice>> = _kokoroVoices.asStateFlow()

    private val _isLoadingKokoroVoices = MutableStateFlow(false)
    val isLoadingKokoroVoices: StateFlow<Boolean> = _isLoadingKokoroVoices.asStateFlow()

    private val _kokoroVoicesError = MutableStateFlow<String?>(null)
    val kokoroVoicesError: StateFlow<String?> = _kokoroVoicesError.asStateFlow()

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Loading)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authInfo = MutableStateFlow<String?>(null)
    val authInfo: StateFlow<String?> = _authInfo.asStateFlow()

    val liveAiEnabled: Boolean = apiClient.isLiveAiEnabled()

    private var voiceConversationId: Long? = null
    @Volatile
    private var isAppForeground = true
    private var conversationSessionActive = false
    private var reopenAfterTts = false
    private var nudgeCount = 0
    private var emptyListenRetries = 0
    private var lastValidTargetWordAttemptMs = 0L
    private var nudgeJob: Job? = null
    private var bargeInArmJob: Job? = null
    private var pendingVoiceSubmitJob: Job? = null
    private var restartListenJob: Job? = null
    private var thinkingTimerJob: Job? = null
    private var correctionSyncJob: Job? = null
    private var fuelMonitorJob: Job? = null
    private var propReactionJob: Job? = null
    private var propCaptionClearJob: Job? = null
    private var lessonTimerJob: Job? = null
    private var rewardToastClearJob: Job? = null
    private var rewardToastSeq = 0
    private var praiseVariantSeq = 0
    private val lessonAudioFeedback = com.example.audio.LessonAudioFeedback()
    private var lastThreatSpeechMs: Long = 0L
    private var lastWoodBegMs: Long = 0L
    private var lastPropSpeechMs: Long = 0L
    private var estimatedThinkMs: Long = if (liveAiEnabled) 4200L else 850L
    private var chatConsecutiveMistakes = 0
    private var chatPendingRepeatPhrase = ""
    private var chatRepeatAttempts = 0
    private val recentlyUsedPersonalityItems = ArrayDeque<String>()
    private var supabaseAccessToken: String? = null
    private var bannerJob: Job? = null

    val readerController = ReaderController(
        scope = viewModelScope,
        preferencesStore = repository.preferencesStore,
        historyDao = repository.readerDocumentHistoryDao,
        apiClient = apiClient,
        ttsClient = ttsClient,
        supabaseClient = supabaseClient,
        activeTargetLanguageCode = { activeLanguage.value.code },
        ttsVoiceMode = { preferences.value.ttsVoiceMode },
        resolveTargetVoice = { code ->
            KokoroHelpers.resolveStrictLanguageVoice(
                languageCode = code,
                savedVoiceId = preferences.value.kokoroVoiceIds[code],
                availableVoices = _kokoroVoices.value,
            )
        },
        resolveOriginalVoice = { resolvedTutorExplanationVoice() },
        onBanner = { msg -> showBanner(msg) },
        historyDir = readerHistoryDir,
        originalLanguageCode = { preferences.value.effectiveExplanationLanguageCode() },
        ttsVoiceSpeed = { preferences.value.effectiveVoiceSpeed() },
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            _isBootstrapped.value = true
            initLessonSessionIfNeeded()
            initAuth()
        }
        startFuelMonitor()
        startLessonTimer()
    }

    private fun initLessonSessionIfNeeded() {
        val currentCefr = CefrLevel.fromCode(activeLanguage.value.cefrLevel)
        val mastered = preferences.value.masteredPhrases
        _voiceState.update { prev ->
            if (prev.lessonSession.completedPhrases == 0 && prev.lessonSession.errorCount == 0 &&
                prev.lessonSession.phase == com.example.data.model.LessonPhase.ACTIVE
            ) {
                prev.copy(
                    lessonSession = com.example.data.model.createLessonSession(
                        level = currentCefr,
                        masteredPhrases = mastered,
                        lessonNumber = prev.lessonSession.lessonNumber,
                    ),
                )
            } else {
                prev
            }
        }
    }

    private fun startLessonTimer() {
        lessonTimerJob?.cancel()
        lessonTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                if (!isAppForeground || _currentRoute.value != AppRoute.SPEAK) continue
                val currentLesson = _voiceState.value.lessonSession
                if (currentLesson.phase != com.example.data.model.LessonPhase.ACTIVE) continue
                val nextRemaining = (currentLesson.remainingSec - 1).coerceAtLeast(0)
                _voiceState.update { prev ->
                    if (prev.lessonSession.phase != com.example.data.model.LessonPhase.ACTIVE) prev
                    else prev.copy(lessonSession = prev.lessonSession.copy(remainingSec = nextRemaining))
                }
                if (nextRemaining == 0) {
                    triggerLessonWrapUp()
                }
            }
        }
    }

    fun toggleLessonAmbientMusicMute() {
        var shouldMute = false
        _voiceState.update { prev ->
            shouldMute = !prev.lessonSession.ambientMusicMuted
            prev.copy(
                lessonSession = prev.lessonSession.copy(
                    ambientMusicMuted = shouldMute,
                    isAmbientMusicPlaying = if (shouldMute) false else prev.lessonSession.phase == com.example.data.model.LessonPhase.READY_FOR_NEXT,
                ),
            )
        }
        if (shouldMute) {
            lessonAudioFeedback.stopAmbientMusic()
        } else if (_voiceState.value.lessonSession.phase == com.example.data.model.LessonPhase.READY_FOR_NEXT) {
            lessonAudioFeedback.startAmbientMusic()
        }
    }

    fun startNextLesson() {
        lessonAudioFeedback.stopAmbientMusic()
        ttsClient.stopAll()
        _isSpeakingText.value = false
        _speakingKey.value = null
        val prevLesson = _voiceState.value.lessonSession
        val currentCefr = CefrLevel.fromCode(activeLanguage.value.cefrLevel)
        val mastered = preferences.value.masteredPhrases
        val carryOver = com.example.data.model.computeRemainingLevelPhrases(currentCefr, mastered)
            .ifEmpty { prevLesson.remainingLevelPhrases }
        val nextSession = com.example.data.model.createLessonSession(
            level = currentCefr,
            masteredPhrases = mastered,
            lessonNumber = prevLesson.lessonNumber + 1,
            carryOverPhrases = carryOver,
        )
        _voiceState.update { prev ->
            prev.copy(
                phase = VoicePhase.IDLE,
                audioLevel = 0f,
                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                duoTalkingToEachOther = false,
                pendingRepeatPhrase = "",
                repeatAttempts = 0,
                lessonSession = nextSession,
            )
        }
    }

    private fun triggerLessonWrapUp() {
        val snap = _voiceState.value
        if (snap.lessonSession.phase != com.example.data.model.LessonPhase.ACTIVE) return
        val prefs = preferences.value
        val currentCefr = CefrLevel.fromCode(activeLanguage.value.cefrLevel)
        val remainingPhrases = com.example.data.model.computeRemainingLevelPhrases(
            level = currentCefr,
            masteredPhrases = prefs.masteredPhrases,
        )
        val updatedBase = snap.lessonSession.copy(
            remainingSec = 0,
            remainingLevelPhrases = remainingPhrases,
            phase = com.example.data.model.LessonPhase.WRAPPING_UP,
            wrapUpNextButtonVisible = false,
        )
        val duoEnabled = prefs.duoModeEnabled
        val wrapLines = com.example.data.model.buildLessonWrapUpScript(
            session = updatedBase,
            userName = prefs.userName,
            userGender = prefs.userGender,
            duoEnabled = duoEnabled,
            primaryName = com.example.data.model.DUO_PRIMARY_NAME,
            partnerName = com.example.data.model.DUO_PARTNER_NAME,
        )

        // Stop active mic/barge-in so wrap-up speaks cleanly to the user
        bargeInArmJob?.cancel()
        nudgeJob?.cancel()
        restartListenJob?.cancel()
        thinkingTimerJob?.cancel()
        pendingVoiceSubmitJob?.cancel()
        speechEngine.stopBargeInMonitor()
        speechEngine.stopListening()
        speechEngine.releaseMediaMuteNow()
        conversationSessionActive = false

        _voiceState.update { prev ->
            prev.copy(
                phase = VoicePhase.SPEAKING,
                conversationSessionActive = false,
                duoPartnerVisible = prev.duoPartnerVisible || duoEnabled,
                thinkingCountdownSec = 0,
                thinkingProgress = 0f,
                lessonSession = updatedBase.copy(
                    wrapUpLines = wrapLines,
                    wrapUpActiveSpeakerIndex = 0,
                ),
            )
        }

        val explanationLang = prefs.effectiveExplanationLanguageCode()
        val tutorVoice = resolvedTutorExplanationVoice() ?: resolvedKokoroVoiceFor(activeLanguage.value.code)
        val partnerVoice = if (duoEnabled) (resolvedDuoPartnerVoice() ?: tutorVoice) else tutorVoice

        fun finishWrapUpWaitingState() {
            val muted = _voiceState.value.lessonSession.ambientMusicMuted
            val shouldPlayMusic = !muted && isAppForeground && _currentRoute.value == AppRoute.SPEAK
            if (shouldPlayMusic) {
                lessonAudioFeedback.startAmbientMusic()
            }
            _isSpeakingText.value = false
            _speakingKey.value = null
            _voiceState.update { prev ->
                prev.copy(
                    phase = VoicePhase.IDLE,
                    audioLevel = 0f,
                    duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                    duoTalkingToEachOther = false,
                    lessonSession = prev.lessonSession.copy(
                        phase = com.example.data.model.LessonPhase.READY_FOR_NEXT,
                        wrapUpNextButtonVisible = true,
                        wrapUpActiveSpeakerIndex = -1,
                        isAmbientMusicPlaying = shouldPlayMusic,
                    ),
                )
            }
        }

        val session = ttsClient.openProgressiveSession(
            scope = viewModelScope,
            languageCode = explanationLang,
            voiceMode = prefs.ttsVoiceMode,
            kokoroVoiceId = tutorVoice,
            speechSpeed = prefs.effectiveVoiceSpeed(),
            onStarted = {
                _isSpeakingText.value = true
            },
            onSegmentStarted = { idx ->
                val line = wrapLines.getOrNull(idx)
                val speaker = if (line?.isPartner == true) {
                    com.example.data.model.DuoSpeaker.VOICE_B
                } else {
                    com.example.data.model.DuoSpeaker.VOICE_A
                }
                _voiceState.update { prev ->
                    prev.copy(
                        duoActiveSpeaker = speaker,
                        duoTalkingToEachOther = line?.isPartner == true,
                        lessonSession = prev.lessonSession.copy(wrapUpActiveSpeakerIndex = idx),
                    )
                }
            },
            onFinished = { finishWrapUpWaitingState() },
            onError = { finishWrapUpWaitingState() },
        )

        wrapLines.forEach { line ->
            val vId = if (line.isPartner) partnerVoice else tutorVoice
            val speed = if (line.isPartner) prefs.resolveDuoPartnerVoiceSpeed() else prefs.effectiveVoiceSpeed()
            session.enqueueSegment(line.text, vId, explanationLang, speed)
        }
        session.markInputComplete()
    }

    private fun startFuelMonitor() {
        fuelMonitorJob?.cancel()
        fuelMonitorJob = viewModelScope.launch {
            var glanceCountdownMs = 2600L
            var glanceRemainingMs = 0L
            var lowFuelBegSent = false
            val tickMs = 500L
            while (true) {
                delay(tickMs)
                if (!isAppForeground || _currentRoute.value != AppRoute.SPEAK) {
                    if (_voiceState.value.glancingAtFuel) {
                        _voiceState.update { it.copy(glancingAtFuel = false) }
                    }
                    continue
                }
                val snap = _voiceState.value
                if (snap.phase != VoicePhase.IDLE) {
                    glanceRemainingMs = 0L
                    if (snap.glancingAtFuel) {
                        _voiceState.update { it.copy(glancingAtFuel = false) }
                    }
                    continue
                }
                // Gentle passive drain slowed by XP balance & equipped/owned fire shop items
                val currentPrefs = preferences.value
                val decayMult = com.example.data.model.burnDecayMultiplier(
                    xpBalance = currentPrefs.spendableXp,
                    ownedItems = currentPrefs.ownedFlameItems,
                    equippedItemId = currentPrefs.equippedFlameItemId,
                )
                val drainedFuel = (snap.fuelLevel - 0.006f * decayMult).coerceIn(0f, 1f)
                if (drainedFuel > 0.45f) {
                    lowFuelBegSent = false
                }
                val shouldGlance = if (drainedFuel <= 0.42f) {
                    if (glanceRemainingMs > 0L) {
                        glanceRemainingMs -= tickMs
                        true
                    } else {
                        glanceCountdownMs -= tickMs
                        if (glanceCountdownMs <= 0L) {
                            glanceRemainingMs = if (drainedFuel < 0.22f) 2400L else 1700L
                            glanceCountdownMs = if (drainedFuel < 0.22f) 1800L else 3200L
                            true
                        } else {
                            false
                        }
                    }
                } else {
                    glanceRemainingMs = 0L
                    glanceCountdownMs = 2400L
                    false
                }
                if (drainedFuel != snap.fuelLevel || shouldGlance != snap.glancingAtFuel || snap.duoPartnerVisible) {
                    val nextPartnerFuel = if (snap.duoPartnerVisible) {
                        (snap.duoPartnerFuelLevel - 0.005f * decayMult).coerceIn(0.06f, 1f)
                    } else {
                        snap.duoPartnerFuelLevel
                    }
                    _voiceState.update {
                        it.copy(
                            fuelLevel = drainedFuel,
                            glancingAtFuel = shouldGlance,
                            duoPartnerFuelLevel = nextPartnerFuel,
                        )
                    }
                }
                val nowMs = System.currentTimeMillis()
                if (!lowFuelBegSent &&
                    drainedFuel <= 0.22f &&
                    snap.waterThreatMode == WaterThreatMode.NONE &&
                    nowMs - lastWoodBegMs >= 30_000L &&
                    nowMs - lastPropSpeechMs >= 8_000L
                ) {
                    lowFuelBegSent = true
                    lastWoodBegMs = nowMs
                    triggerPropReaction("beg_for_wood", speakAllowed = true)
                }
            }
        }
    }

    fun onWaterThreatChanged(isThreatening: Boolean) {
        val current = _voiceState.value
        if (!isThreatening) {
            if (current.waterThreatMode != WaterThreatMode.NONE) {
                _voiceState.update { it.copy(waterThreatMode = WaterThreatMode.NONE) }
            }
            return
        }
        if (current.waterThreatMode != WaterThreatMode.NONE) return
        val scaredBias = if (current.waterHits >= 2) 0.40 else 0.58
        val chosenMode = if (kotlin.random.Random.nextDouble() < scaredBias) {
            WaterThreatMode.SCARED
        } else {
            WaterThreatMode.DEFIANT
        }
        _voiceState.update {
            it.copy(
                waterThreatMode = chosenMode,
                recentPropContext = if (chosenMode == WaterThreatMode.SCARED) {
                    "The learner threatened to splash water on your flame and you felt scared."
                } else {
                    "The learner threatened to splash water on your flame and you acted bold and defiant."
                },
            )
        }
    }

    fun onWaterThreatHeldLong() {
        val snap = _voiceState.value
        if (snap.waterThreatMode == WaterThreatMode.NONE) return
        val now = System.currentTimeMillis()
        if (now - lastThreatSpeechMs < 4200L) return
        lastThreatSpeechMs = now
        val eventKey = if (snap.waterThreatMode == WaterThreatMode.SCARED) {
            "threatened_water_scared"
        } else {
            "threatened_water_defiant"
        }
        triggerPropReaction(eventKey, speakAllowed = snap.phase == VoicePhase.IDLE)
    }

    fun onSplashWaterOnFlame() {
        val now = System.currentTimeMillis()
        _voiceState.update { prev ->
            val nextHits = prev.waterHits + 1
            val nextMood = if (nextHits % 2 == 1) FlameMood.ANGRY else FlameMood.SAD
            prev.copy(
                fuelLevel = (prev.fuelLevel - 0.28f).coerceIn(0.06f, 1f),
                flameEnergy = (prev.flameEnergy - 0.22f).coerceIn(0.28f, 1.45f),
                splashEffectToken = prev.splashEffectToken + 1,
                waterHits = nextHits,
                psychologicalIntensity = (prev.psychologicalIntensity + 0.22f).coerceIn(0f, 1f),
                waterThreatMode = WaterThreatMode.NONE,
                mood = nextMood,
                recentPropContext = "The learner just splashed cold water on your flame (hit #$nextHits)!",
            )
        }
        val canSpeak = _voiceState.value.phase == VoicePhase.IDLE && (now - lastPropSpeechMs >= 1400L)
        triggerPropReaction("splashed_water", speakAllowed = canSpeak)
    }

    fun onFeedFuelToFlame(kind: FuelDropKind) {
        val now = System.currentTimeMillis()
        _voiceState.update { prev ->
            val nextFeeds = prev.woodFeeds + 1
            val nextMood = if (nextFeeds >= 2 && nextFeeds % 3 == 0) FlameMood.CUTE else FlameMood.HAPPY
            prev.copy(
                fuelLevel = (prev.fuelLevel + kind.fuelGain).coerceIn(0f, 1f),
                flameEnergy = (prev.flameEnergy + kind.energyGain).coerceIn(0.28f, 1.45f),
                sparkBurstToken = prev.sparkBurstToken + 1,
                woodFeeds = nextFeeds,
                psychologicalIntensity = (prev.psychologicalIntensity + 0.12f).coerceIn(0f, 1f),
                waterThreatMode = WaterThreatMode.NONE,
                glancingAtFuel = false,
                mood = nextMood,
                recentPropContext = "The learner fed you ${kind.label} (feed #$nextFeeds)!",
            )
        }
        val eventKey = when (kind) {
            FuelDropKind.PAPER -> "fed_paper"
            FuelDropKind.TWIG -> "fed_twig"
            FuelDropKind.LOG,
            FuelDropKind.CHARCOAL,
            FuelDropKind.RESIN_OIL,
            FuelDropKind.SUPER_COAL -> "fed_wood"
        }
        val canSpeak = _voiceState.value.phase == VoicePhase.IDLE && (now - lastPropSpeechMs >= 1400L)
        triggerPropReaction(eventKey, speakAllowed = canSpeak)
    }

    fun onSplashWaterOnPartner() {
        val now = System.currentTimeMillis()
        val snap = _voiceState.updateAndGet { prev ->
            val nextHits = prev.duoPartnerWaterHits + 1
            val nextFuel = (prev.duoPartnerFuelLevel - 0.28f).coerceIn(0.06f, 1f)
            val note = "The learner just splashed cold water on the second flame (${com.example.data.model.DUO_PARTNER_NAME}, Voz B, hit #$nextHits, Voz B fuel=${(nextFuel * 100).toInt()}%, ${com.example.data.model.DUO_PRIMARY_NAME} fuel=${(prev.fuelLevel * 100).toInt()}%)."
            prev.copy(
                duoPartnerFuelLevel = nextFuel,
                duoPartnerEnergy = (prev.duoPartnerEnergy - 0.22f).coerceIn(0.28f, 1.45f),
                duoPartnerSplashEffectToken = prev.duoPartnerSplashEffectToken + 1,
                duoPartnerWaterHits = nextHits,
                duoPartnerMood = if (nextHits % 2 == 1) FlameMood.ANGRY else FlameMood.DISGUST,
                psychologicalIntensity = (prev.psychologicalIntensity + 0.18f).coerceIn(0f, 1f),
                recentPropContext = note,
                propCaption = "${com.example.data.model.DUO_PARTNER_NAME} chiou! Agora vai sobrar pra você.",
            )
        }
        propCaptionClearJob?.cancel()
        propCaptionClearJob = viewModelScope.launch {
            delay(3200L)
            _voiceState.update { it.copy(propCaption = "") }
        }
        if (snap.phase == VoicePhase.IDLE && now - lastPropSpeechMs >= 1800L) {
            lastPropSpeechMs = now
            val partnerVoice = resolvedDuoPartnerVoice()
            val explanationLang = preferences.value.effectiveExplanationLanguageCode()
            if (partnerVoice != null) {
                ttsClient.speak(
                    scope = viewModelScope,
                    text = "Água em mim, seu idiota? Agora eu vou pegar mais pesado!",
                    languageCode = explanationLang,
                    voiceMode = preferences.value.ttsVoiceMode,
                    kokoroVoiceId = partnerVoice,
                    speechSpeed = preferences.value.resolveDuoPartnerVoiceSpeed(),
                    onStarted = {
                        _voiceState.update {
                            it.copy(
                                phase = VoicePhase.SPEAKING,
                                audioLevel = 0.5f,
                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.VOICE_B,
                                duoTalkingToEachOther = false,
                            )
                        }
                    },
                    onFinished = {
                        _voiceState.update {
                            it.copy(
                                phase = VoicePhase.IDLE,
                                audioLevel = 0f,
                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                duoTalkingToEachOther = false,
                            )
                        }
                    },
                    onError = {
                        _voiceState.update {
                            it.copy(
                                phase = VoicePhase.IDLE,
                                audioLevel = 0f,
                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                duoTalkingToEachOther = false,
                            )
                        }
                    },
                )
            }
        }
    }

    fun onFeedFuelToPartner(kind: FuelDropKind) {
        val now = System.currentTimeMillis()
        val snap = _voiceState.updateAndGet { prev ->
            val nextFeeds = prev.duoPartnerWoodFeeds + 1
            val nextFuel = (prev.duoPartnerFuelLevel + kind.fuelGain).coerceIn(0f, 1f)
            val partnerAhead = nextFuel > prev.fuelLevel + 0.10f
            val note = if (partnerAhead) {
                "The learner just fed ${kind.label} to the second flame (${com.example.data.model.DUO_PARTNER_NAME}, Voz B, fuel=${(nextFuel * 100).toInt()}%) so Voz B is now BETTER FED than ${com.example.data.model.DUO_PRIMARY_NAME} (Voz A, fuel=${(prev.fuelLevel * 100).toInt()}%)! Next turn Voz B can complain that Voz A keeps nagging too much."
            } else {
                "The learner just fed ${kind.label} to the second flame (${com.example.data.model.DUO_PARTNER_NAME}, Voz B, feed #$nextFeeds, fuel=${(nextFuel * 100).toInt()}% vs ${com.example.data.model.DUO_PRIMARY_NAME} ${(prev.fuelLevel * 100).toInt()}%)."
            }
            prev.copy(
                duoPartnerFuelLevel = nextFuel,
                duoPartnerEnergy = (prev.duoPartnerEnergy + kind.energyGain).coerceIn(0.28f, 1.45f),
                duoPartnerSparkBurstToken = prev.duoPartnerSparkBurstToken + 1,
                duoPartnerWoodFeeds = nextFeeds,
                duoPartnerMood = if (partnerAhead) FlameMood.HAPPY else FlameMood.CURIOUS,
                mood = if (partnerAhead) FlameMood.ANGRY else prev.mood,
                recentPropContext = note,
                propCaption = if (partnerAhead) {
                    "${com.example.data.model.DUO_PARTNER_NAME} cresceu mais que ${com.example.data.model.DUO_PRIMARY_NAME}!"
                } else {
                    "${com.example.data.model.DUO_PARTNER_NAME} recebeu ${kind.label.lowercase()}."
                },
            )
        }
        propCaptionClearJob?.cancel()
        propCaptionClearJob = viewModelScope.launch {
            delay(3200L)
            _voiceState.update { it.copy(propCaption = "") }
        }
        val partnerAhead = snap.duoPartnerFuelLevel > snap.fuelLevel + 0.10f
        if (partnerAhead && snap.phase == VoicePhase.IDLE && now - lastPropSpeechMs >= 2200L) {
            lastPropSpeechMs = now
            val partnerVoice = resolvedDuoPartnerVoice()
            val tutorVoice = resolvedTutorExplanationVoice()
            val explanationLang = preferences.value.effectiveExplanationLanguageCode()
            if (partnerVoice != null && tutorVoice != null) {
                val banter = listOf(
                    SpeechChunk("Para de xingar o cara o tempo todo, sua insuportável.", explanationLang, partnerVoice, com.example.data.model.DuoSpeaker.VOICE_B),
                    SpeechChunk("Você que tá mole, seu folgado.", explanationLang, tutorVoice, com.example.data.model.DuoSpeaker.VOICE_A),
                )
                val prefsNow = preferences.value
                val session = ttsClient.openProgressiveSession(
                    scope = viewModelScope,
                    languageCode = explanationLang,
                    voiceMode = prefsNow.ttsVoiceMode,
                    kokoroVoiceId = partnerVoice,
                    speechSpeed = prefsNow.effectiveVoiceSpeed(),
                    onStarted = {
                        _voiceState.update {
                            it.copy(
                                phase = VoicePhase.SPEAKING,
                                audioLevel = 0.5f,
                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.VOICE_B,
                                duoTalkingToEachOther = true,
                            )
                        }
                    },
                    onSegmentStarted = { idx ->
                        val sp = banter.getOrNull(idx)?.speaker ?: com.example.data.model.DuoSpeaker.VOICE_A
                        _voiceState.update { it.copy(duoActiveSpeaker = sp, duoTalkingToEachOther = true) }
                    },
                    onFinished = {
                        _voiceState.update {
                            it.copy(
                                phase = VoicePhase.IDLE,
                                audioLevel = 0f,
                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                duoTalkingToEachOther = false,
                            )
                        }
                    },
                    onError = {
                        _voiceState.update {
                            it.copy(
                                phase = VoicePhase.IDLE,
                                audioLevel = 0f,
                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                duoTalkingToEachOther = false,
                            )
                        }
                    },
                )
                banter.forEach {
                    val segSpeed = if (it.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                        prefsNow.resolveDuoPartnerVoiceSpeed()
                    } else {
                        prefsNow.effectiveVoiceSpeed()
                    }
                    session.enqueueSegment(it.text, it.voiceId, it.langCode, segSpeed)
                }
                session.markInputComplete()
            }
        }
    }

    private fun triggerPropReaction(eventKey: String, speakAllowed: Boolean) {
        propReactionJob?.cancel()
        propCaptionClearJob?.cancel()
        val activeLang = activeLanguage.value
        val prefs = preferences.value
        val target = getTargetLanguage(activeLang.code)
        val snap = _voiceState.value

        propReactionJob = viewModelScope.launch {
            try {
                val memories = repository.getRecentMemories(6).map { MemoryNote(it.category, it.content) }
                val result = apiClient.requestPropReaction(
                    eventKey = eventKey,
                    targetLanguageCode = target.code,
                    targetLanguageName = target.nameEn,
                    nativeLanguageName = getNativeLanguageName(prefs.nativeLanguage),
                    cefrLevel = activeLang.cefrLevel,
                    memories = memories,
                    waterHits = snap.waterHits,
                    woodFeeds = snap.woodFeeds,
                    psychologicalIntensity = snap.psychologicalIntensity,
                    roastIntensity = prefs.roastIntensity,
                )
                _voiceState.update { prev ->
                    prev.copy(
                        mood = result.mood,
                        propCaption = result.line,
                    )
                }
                propCaptionClearJob = viewModelScope.launch {
                    delay(4800L)
                    _voiceState.update { it.copy(propCaption = "") }
                }
                if (speakAllowed && isAppForeground && _currentRoute.value == AppRoute.SPEAK && _voiceState.value.phase == VoicePhase.IDLE) {
                    lastPropSpeechMs = System.currentTimeMillis()
                    val explanationLang = prefs.effectiveExplanationLanguageCode()
                    val kokoroVoice = resolvedTutorExplanationVoice() ?: resolvedKokoroVoiceFor(activeLang.code)
                    ttsClient.speakSegments(
                        scope = viewModelScope,
                        segments = listOf(result.line),
                        languageCode = explanationLang,
                        voiceMode = prefs.ttsVoiceMode,
                        kokoroVoiceId = kokoroVoice,
                        speechSpeed = prefs.effectiveVoiceSpeed(),
                        onStarted = {
                            _isSpeakingText.value = true
                            _voiceState.update { it.copy(phase = VoicePhase.SPEAKING, audioLevel = 0.42f) }
                        },
                        onSegmentStarted = {},
                        onFinished = {
                            _isSpeakingText.value = false
                            _speakingKey.value = null
                            _voiceState.update {
                                if (it.phase == VoicePhase.SPEAKING) it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) else it
                            }
                        },
                        onError = {
                            _isSpeakingText.value = false
                            _speakingKey.value = null
                            _voiceState.update {
                                if (it.phase == VoicePhase.SPEAKING) it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) else it
                            }
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Non-fatal prop reaction error — never kill the app.
            }
        }
    }

    private suspend fun initAuth() {
        if (!supabaseClient.isConfigured()) {
            _authState.value = AuthUiState.NotConfigured
            return
        }
        val session = repository.preferencesStore.getSupabaseSession()
        if (session != null) {
            supabaseAccessToken = session.first
            _authState.value = AuthUiState.SignedIn(
                AuthUser(id = session.second, email = session.third.ifBlank { null }),
            )
        } else {
            _authState.value = AuthUiState.SignedOut
        }
    }

    private fun syncFoguinhoKeepAlive() {
        val isSpeakForeground = isAppForeground && _currentRoute.value == AppRoute.SPEAK
        if (isSpeakForeground) {
            apiClient.startKeepAlive(viewModelScope, owner = "foguinho")
        } else {
            apiClient.stopKeepAlive(owner = "foguinho")
        }
        val shouldWarmTts = isSpeakForeground &&
            preferences.value.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI
        if (shouldWarmTts) {
            ttsClient.startKeepAlive(viewModelScope)
        } else {
            ttsClient.stopKeepAlive()
        }
    }

    fun setAppForeground(inForeground: Boolean) {
        isAppForeground = inForeground
        if (!inForeground) {
            propReactionJob?.cancel()
            propCaptionClearJob?.cancel()
            lessonAudioFeedback.stopAmbientMusic()
            endConversationLoop()
            readerController.pausePlayback()
        } else if (_currentRoute.value == AppRoute.SPEAK &&
            _voiceState.value.lessonSession.phase == com.example.data.model.LessonPhase.READY_FOR_NEXT &&
            !_voiceState.value.lessonSession.ambientMusicMuted
        ) {
            lessonAudioFeedback.startAmbientMusic()
        }
        syncFoguinhoKeepAlive()
    }

    fun navigateTo(route: AppRoute) {
        if (route == _currentRoute.value) return
        if (_currentRoute.value == AppRoute.SPEAK && route != AppRoute.SPEAK) {
            propReactionJob?.cancel()
            propCaptionClearJob?.cancel()
            lessonAudioFeedback.stopAmbientMusic()
            endConversationLoop()
        }
        if (_currentRoute.value == AppRoute.READER && route != AppRoute.READER) {
            readerController.pausePlayback()
        }
        if (_currentRoute.value != AppRoute.SETTINGS &&
            _currentRoute.value != AppRoute.AUTH &&
            _currentRoute.value != AppRoute.PROGRESS
        ) {
            _previousRoute.value = _currentRoute.value
        }
        _currentRoute.value = route
        syncFoguinhoKeepAlive()
    }

    fun navigateBack() {
        val target = when (_currentRoute.value) {
            AppRoute.GRAMMAR, AppRoute.READER -> AppRoute.STUDY
            AppRoute.ADMIN -> AppRoute.SETTINGS
            AppRoute.AUTH -> if (preferences.value.onboardingCompleted) AppRoute.SETTINGS else AppRoute.SPEAK
            AppRoute.SETTINGS, AppRoute.PROGRESS -> _previousRoute.value.takeIf { it != _currentRoute.value } ?: AppRoute.SPEAK
            else -> AppRoute.SPEAK
        }
        if (_currentRoute.value == AppRoute.READER) {
            readerController.pausePlayback()
        }
        _currentRoute.value = target
        syncFoguinhoKeepAlive()
    }


    fun clearStatusBanner() {
        bannerJob?.cancel()
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        bannerJob?.cancel()
        _statusBanner.value = message
        bannerJob = viewModelScope.launch {
            delay(4500L)
            _statusBanner.value = null
        }
    }

    fun completeOnboarding(targetCode: String, level: CefrLevel, intensity: RoastIntensity, nativeCode: String) {
        viewModelScope.launch {
            repository.completeOnboarding(targetCode, level, intensity, nativeCode)
            voiceConversationId = null
            _selectedChatId.value = null
            chatPendingRepeatPhrase = ""
            chatRepeatAttempts = 0
            _voiceState.value = VoiceInteractionState()
            _currentRoute.value = AppRoute.SPEAK
        }
    }

    fun switchOrAddLanguage(code: String) {
        endConversationLoop()
        viewModelScope.launch {
            repository.switchOrAddLanguage(code)
            voiceConversationId = null
            _selectedChatId.value = null
            chatPendingRepeatPhrase = ""
            chatRepeatAttempts = 0
            _voiceState.update {
                it.copy(
                    activeSituation = null,
                    activeGrammarContext = null,
                    lastReply = null,
                    lastUserUtterance = "",
                    partialTranscript = "",
                    errorMessage = null,
                    pendingRepeatPhrase = "",
                    repeatAttempts = 0,
                )
            }
            val target = getTargetLanguage(code)
            showBanner("Idioma ativo: ${target.flagEmoji} ${target.name}")
        }
    }

    fun setNativeLanguage(code: String) {
        viewModelScope.launch { repository.preferencesStore.setNativeLanguage(code) }
    }

    fun setExplanationLanguage(code: String) {
        viewModelScope.launch { repository.preferencesStore.setExplanationLanguage(code) }
    }

    fun setRoastIntensity(intensity: RoastIntensity) {
        viewModelScope.launch { repository.preferencesStore.setRoastIntensity(intensity) }
    }

    fun cycleRoastIntensity() {
        setRoastIntensity(preferences.value.roastIntensity.next())
    }

    // --- Global Tutor Personality ---

    fun updateGeneralPersonality(text: String) {
        val cleaned = text.trim().take(PersonalityPromptBuilder.MAX_GENERAL_CHARS)
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                current.copy(generalPersonality = cleaned)
            }
        }
    }

    fun setSituationEnabled(type: TutorSituationType, enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                val updatedMap = current.situations.toMutableMap()
                updatedMap[type] = current.configFor(type).copy(enabled = enabled)
                current.copy(situations = updatedMap)
            }
        }
    }

    fun setSituationTone(type: TutorSituationType, tone: String) {
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                val updatedMap = current.situations.toMutableMap()
                updatedMap[type] = current.configFor(type).copy(tone = tone.trim().take(48))
                current.copy(situations = updatedMap)
            }
        }
    }

    fun addSituationItem(type: TutorSituationType, kind: PersonalityItemKind, rawValue: String) {
        val value = rawValue.trim().take(120)
        if (value.isEmpty()) return
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                val cfg = current.configFor(type)
                val updatedCfg = when (kind) {
                    PersonalityItemKind.PHRASE -> cfg.copy(phrases = appendUnique(cfg.phrases, value, 12))
                    PersonalityItemKind.WORD -> cfg.copy(words = appendUnique(cfg.words, value, 16))
                    PersonalityItemKind.ADJECTIVE -> cfg.copy(adjectives = appendUnique(cfg.adjectives, value, 16))
                    PersonalityItemKind.SURPRISE_EXPRESSION -> cfg.copy(surpriseExpressions = appendUnique(cfg.surpriseExpressions, value, 12))
                    PersonalityItemKind.ANALOGY -> cfg.copy(analogies = appendUnique(cfg.analogies, value, 10))
                }
                val updatedMap = current.situations.toMutableMap()
                updatedMap[type] = updatedCfg
                current.copy(situations = updatedMap)
            }
        }
    }

    fun removeSituationItem(type: TutorSituationType, kind: PersonalityItemKind, value: String) {
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                val cfg = current.configFor(type)
                val updatedCfg = when (kind) {
                    PersonalityItemKind.PHRASE -> cfg.copy(phrases = cfg.phrases.filterNot { it == value })
                    PersonalityItemKind.WORD -> cfg.copy(words = cfg.words.filterNot { it == value })
                    PersonalityItemKind.ADJECTIVE -> cfg.copy(adjectives = cfg.adjectives.filterNot { it == value })
                    PersonalityItemKind.SURPRISE_EXPRESSION -> cfg.copy(surpriseExpressions = cfg.surpriseExpressions.filterNot { it == value })
                    PersonalityItemKind.ANALOGY -> cfg.copy(analogies = cfg.analogies.filterNot { it == value })
                }
                val updatedMap = current.situations.toMutableMap()
                updatedMap[type] = updatedCfg
                current.copy(situations = updatedMap)
            }
        }
    }

    private fun appendUnique(existing: List<String>, newValue: String, maxItems: Int): List<String> {
        if (existing.any { it.equals(newValue, ignoreCase = true) }) return existing
        if (existing.size >= maxItems) return existing
        return existing + newValue
    }

    fun setUseCommunityReactions(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                current.copy(useCommunityReactions = enabled)
            }
        }
    }

    fun setShareTraitsConsent(granted: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.updateGlobalPersonality { current ->
                if (granted) {
                    current.copy(
                        shareTraitsAnonymously = true,
                        shareTraitsConsentAt = System.currentTimeMillis(),
                    )
                } else {
                    current.copy(
                        shareTraitsAnonymously = false,
                        shareTraitsConsentAt = 0L,
                    )
                }
            }
        }
    }

    fun updateAdminFilterConfig(transform: (AdminFilterConfig) -> AdminFilterConfig) {
        viewModelScope.launch {
            repository.preferencesStore.updateAdminFilterConfig(transform)
        }
    }

    fun revealAdminIconInSettings() {
        if (preferences.value.adminFilterConfig.showAdminIconInSettings) return
        viewModelScope.launch {
            repository.preferencesStore.updateAdminFilterConfig { it.copy(showAdminIconInSettings = true) }
            showBanner("Painel admin liberado no rodapé de Settings.")
        }
    }

    private fun recordUsedPersonalityItems(
        replyText: String,
        personality: GlobalTutorPersonality,
        explanationLanguageCode: String,
        filterConfig: AdminFilterConfig,
    ) {
        val matched = PersonalityPromptBuilder.findUsedItemsInText(
            replyText = replyText,
            personality = personality,
            explanationLanguageCode = explanationLanguageCode,
            filterConfig = filterConfig,
        )

        for (item in matched) {
            recentlyUsedPersonalityItems.removeAll { it.equals(item, ignoreCase = true) }
            recentlyUsedPersonalityItems.addLast(item)
            while (recentlyUsedPersonalityItems.size > 6) {
                recentlyUsedPersonalityItems.removeFirst()
            }
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setAutoSpeak(enabled) }
    }

    fun setTtsVoiceMode(mode: TtsVoiceMode) {
        viewModelScope.launch {
            repository.preferencesStore.setTtsVoiceMode(mode)
            if (mode == TtsVoiceMode.KOKORO_FASTAPI && _kokoroVoices.value.isEmpty()) {
                loadKokoroVoices()
            }
            syncFoguinhoKeepAlive()
        }
    }

    fun setKokoroVoiceId(languageCode: String, voiceId: String) {
        viewModelScope.launch { repository.preferencesStore.setKokoroVoiceId(languageCode, voiceId) }
    }

    fun applyReaderKokoroVoice(languageCode: String, voiceId: String) {
        viewModelScope.launch { repository.preferencesStore.setKokoroVoiceId(languageCode, voiceId) }
        readerController.applyVoiceToActiveReading(languageCode, voiceId)
    }

    fun setTutorKokoroVoiceId(voiceId: String) {
        viewModelScope.launch { repository.preferencesStore.setTutorKokoroVoiceId(voiceId) }
    }

    fun setDuoModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setDuoModeEnabled(enabled)
            if (!enabled) {
                _voiceState.update {
                    it.copy(
                        duoPartnerVisible = false,
                        duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                        duoTalkingToEachOther = false,
                    )
                }
            }
            showBanner(if (enabled) "Modo Duo ativado." else "Modo Duo desativado.")
        }
    }

    fun setUserProfileName(name: String) {
        viewModelScope.launch {
            repository.preferencesStore.setUserProfileName(name)
        }
    }

    fun setUserGender(gender: com.example.data.model.UserGender) {
        viewModelScope.launch {
            repository.preferencesStore.setUserGender(gender)
        }
    }

    fun setUserAvatarPath(path: String) {
        viewModelScope.launch {
            repository.preferencesStore.setUserAvatarPath(path)
        }
    }

    fun purchaseFlameItem(item: com.example.data.model.FlameShopItem) {
        viewModelScope.launch {
            val ok = repository.preferencesStore.purchaseFlameItem(item.id.storageKey, item.xpCost)
            if (ok) {
                _voiceState.update { prev ->
                    prev.copy(
                        fuelLevel = (prev.fuelLevel + 0.14f).coerceIn(0f, 1f),
                        flameEnergy = (prev.flameEnergy + 0.16f).coerceIn(0.3f, 1.45f),
                        sparkBurstToken = prev.sparkBurstToken + 1,
                        propCaption = "${item.name} equipado! A chama vai durar mais.",
                    )
                }
            }
        }
    }

    fun equipFlameItem(item: com.example.data.model.FlameShopItem) {
        viewModelScope.launch {
            repository.preferencesStore.equipFlameItem(item.id.storageKey)
            _voiceState.update { prev ->
                prev.copy(propCaption = "${item.name} pronto para jogar no fogo.")
            }
        }
    }

    private var banterRotationSeed: Int = 0
    private val recentBanterLines = mutableListOf<String>()

    fun unlockCharacter(spec: com.example.data.model.TutorCharacterSpec) {
        viewModelScope.launch {
            val ok = repository.preferencesStore.unlockCharacter(spec.id, spec.xpCost)
            if (ok) {
                _voiceState.update { prev ->
                    prev.copy(
                        sparkBurstToken = prev.sparkBurstToken + 1,
                        propCaption = "${spec.name} desbloqueado(a)!",
                    )
                }
            }
        }
    }

    fun unlockCharacterTrio(bundle: com.example.data.model.CharacterTrioBundle) {
        viewModelScope.launch {
            val ok = repository.preferencesStore.unlockCharacterTrio(bundle.characterIds, bundle.bundleXpCost)
            if (ok) {
                _voiceState.update { prev ->
                    prev.copy(
                        sparkBurstToken = prev.sparkBurstToken + 1,
                        propCaption = "${bundle.title} liberado e em cena!",
                    )
                }
            }
        }
    }

    fun toggleActiveCharacter(characterId: String) {
        viewModelScope.launch {
            repository.preferencesStore.toggleOrSwapActiveCharacter(characterId, replaceId = null)
        }
    }

    fun swapActiveCharacter(enterId: String, exitId: String) {
        viewModelScope.launch {
            repository.preferencesStore.toggleOrSwapActiveCharacter(enterId, replaceId = exitId)
        }
    }

    fun setDuoSecondaryKokoroVoiceId(voiceId: String) {
        viewModelScope.launch { repository.preferencesStore.setDuoSecondaryKokoroVoiceId(voiceId) }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch { repository.preferencesStore.setVoiceSpeed(speed) }
    }

    fun setDuoSecondaryVoiceSpeed(speed: Float) {
        viewModelScope.launch { repository.preferencesStore.setDuoSecondaryVoiceSpeed(speed) }
    }

    /** Strictly for target study language pronunciation (flashcards, phrasebook, games, drills). */
    fun resolvedKokoroVoiceFor(languageCode: String): String? =
        preferences.value.kokoroVoiceIds[languageCode]?.takeIf { it.isNotBlank() }
            ?: KokoroHelpers.recommendedKokoroVoice(languageCode)

    /** Separate tutor voice for explanations/reactions; prefers pm_santa when available in catalog. */
    fun resolvedTutorExplanationVoice(): String? {
        val prefs = preferences.value
        val explanationLang = prefs.effectiveExplanationLanguageCode()
        return KokoroHelpers.resolveDefaultTutorVoice(
            availableVoices = _kokoroVoices.value,
            explanationLanguageCode = explanationLang,
            savedTutorVoiceId = prefs.tutorKokoroVoiceId,
        )
    }

    /** Distinct secondary Kokoro voice for Modo Duo (Voz B). */
    fun resolvedDuoPartnerVoice(): String? {
        val prefs = preferences.value
        val explanationLang = prefs.effectiveExplanationLanguageCode()
        return KokoroHelpers.resolveDefaultDuoPartnerVoice(
            availableVoices = _kokoroVoices.value,
            explanationLanguageCode = explanationLang,
            primaryTutorVoiceId = resolvedTutorExplanationVoice(),
            savedPartnerVoiceId = prefs.duoSecondaryKokoroVoiceId,
        )
    }

    fun loadKokoroVoices() {
        if (_isLoadingKokoroVoices.value) return
        _isLoadingKokoroVoices.value = true
        _kokoroVoicesError.value = null
        viewModelScope.launch {
            runCatching { ttsClient.fetchKokoroVoices() }
                .onSuccess { voices ->
                    _kokoroVoices.value = voices
                    _kokoroVoicesError.value = null
                }
                .onFailure { err ->
                    _kokoroVoicesError.value = err.message ?: "Não foi possível carregar o catálogo Kokoro-FastAPI."
                }
            _isLoadingKokoroVoices.value = false
        }
    }

    fun setConversationModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setConversationMode(enabled)
            if (!enabled && !preferences.value.alwaysOpenMicEnabled) {
                endConversationLoop()
            } else if (enabled) {
                nudgeCount = 0
                showBanner("Modo Conversa ligado — toque no orbe para começar.")
            }
        }
    }

    fun setAlwaysOpenMicEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setAlwaysOpenMic(enabled)
            if (enabled) {
                conversationSessionActive = true
                nudgeCount = 0
                emptyListenRetries = 0
                _voiceState.update { it.copy(errorMessage = null, conversationSessionActive = true) }
                showBanner("Mic sempre aberto ativado — fale sem precisar clicar.")
            } else {
                endConversationLoop()
                showBanner("Mic sempre aberto desativado.")
            }
        }
    }

    fun setMuteVoiceCueSounds(muted: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setMuteVoiceCueSounds(muted)
            showBanner(
                if (muted) "Sons de início/fim da voz silenciados." else "Sons de início/fim da voz ativados.",
            )
        }
    }

    fun setVoiceSilenceProfile(profile: com.example.data.model.VoiceSilenceProfile) {
        viewModelScope.launch {
            repository.preferencesStore.setVoiceSilenceProfile(profile)
            showBanner("Perfil de silêncio: ${profile.label} (${profile.subtitle}).")
        }
    }

    fun setShowVoiceLatencyDebug(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setShowVoiceLatencyDebug(enabled)
        }
    }

    fun setHeavySwearMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setHeavySwearMode(enabled)
            showBanner(
                if (enabled) "Modo Xingamento (${preferences.value.heavySwearLevel.label}) ativado."
                else "Modo Xingamento desativado.",
            )
        }
    }

    fun setHeavySwearLevel(level: com.example.data.model.SwearModeLevel) {
        viewModelScope.launch {
            repository.preferencesStore.setHeavySwearLevel(level)
            showBanner("Nível de xingamento: ${level.label}.")
        }
    }

    // --- Speech & Voice Loop ---

    private fun clearVoiceTimers() {
        nudgeJob?.cancel()
        nudgeJob = null
        bargeInArmJob?.cancel()
        bargeInArmJob = null
        restartListenJob?.cancel()
        restartListenJob = null
        thinkingTimerJob?.cancel()
        thinkingTimerJob = null
        correctionSyncJob?.cancel()
        correctionSyncJob = null
    }

    fun interruptAndListen() {
        clearVoiceTimers()
        pendingVoiceSubmitJob?.cancel()
        ttsClient.stopAll()
        _isSpeakingText.value = false
        _speakingKey.value = null
        startListeningInternal()
    }

    fun endConversationLoop() {
        conversationSessionActive = false
        reopenAfterTts = false
        nudgeCount = 0
        emptyListenRetries = 0
        clearVoiceTimers()
        pendingVoiceSubmitJob?.cancel()
        speechEngine.stopBargeInMonitor()
        speechEngine.stopListening()
        ttsClient.stopAll()
        _isSpeakingText.value = false
        _speakingKey.value = null
        _voiceState.update {
            it.copy(
                phase = VoicePhase.IDLE,
                partialTranscript = "",
                audioLevel = 0f,
                conversationSessionActive = false,
                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                duoTalkingToEachOther = false,
            )
        }
    }

    fun startVoiceListening() {
        emptyListenRetries = 0
        if (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled) {
            conversationSessionActive = true
            nudgeCount = 0
        }
        startListeningInternal()
    }

    fun onMicPermissionDenied() {
        _voiceState.update {
            it.copy(
                phase = VoicePhase.IDLE,
                errorMessage = "Permissão de microfone negada. Use o botão Type para responder por texto.",
            )
        }
    }

    private fun normalizeBcp47ForSpeech(rawCode: String): String {
        val code = rawCode.trim()
        if (code.contains('-') && code.length >= 5) return code
        return when (code.lowercase()) {
            "pt" -> "pt-BR"
            "en" -> "en-US"
            "es" -> "es-ES"
            "fr" -> "fr-FR"
            "de" -> "de-DE"
            "it" -> "it-IT"
            "ja" -> "ja-JP"
            "ko" -> "ko-KR"
            "zh", "zh-hans" -> "zh-CN"
            "zh-hant" -> "zh-TW"
            "nl" -> "nl-NL"
            "pl" -> "pl-PL"
            "ru" -> "ru-RU"
            "sv" -> "sv-SE"
            "da" -> "da-DK"
            "fi" -> "fi-FI"
            "cs" -> "cs-CZ"
            "hr" -> "hr-HR"
            "ro" -> "ro-RO"
            "tr" -> "tr-TR"
            else -> if (code.isNotBlank()) code else DEFAULT_TARGET_CODE
        }
    }

    fun toggleMicLanguage() {
        val nextNative = !_voiceState.value.micUsesNativeLanguage
        _voiceState.update { it.copy(micUsesNativeLanguage = nextNative) }
        val prefs = preferences.value
        val explanationLang = prefs.effectiveExplanationLanguageCode()
        val label = if (nextNative) {
            getNativeLanguageName(explanationLang)
        } else {
            getTargetLanguage(activeLanguage.value.code).name
        }
        showBanner("Microfone: $label")
        if (_voiceState.value.phase == VoicePhase.LISTENING) {
            startListeningInternal()
        }
    }

    private fun startListeningInternal() {
        clearVoiceTimers()
        ttsClient.stopAll()
        val activeLang = activeLanguage.value
        val prefs = preferences.value
        val target = getTargetLanguage(activeLang.code)
        val useNativeMic = _voiceState.value.micUsesNativeLanguage
        val sttBcp47 = if (useNativeMic) {
            normalizeBcp47ForSpeech(prefs.effectiveExplanationLanguageCode())
        } else {
            target.bcp47
        }
        val liveMode = (prefs.conversationModeEnabled || prefs.alwaysOpenMicEnabled) && conversationSessionActive

        _voiceState.update {
            it.copy(
                phase = VoicePhase.LISTENING,
                partialTranscript = "",
                errorMessage = null,
                conversationSessionActive = conversationSessionActive,
                mood = FlameMood.NEUTRAL,
                glancingAtFuel = false,
                correctionStage = CorrectionStage.HIDDEN,
            )
        }

        syncFoguinhoKeepAlive()
        val profile = preferences.value.voiceSilenceProfile
        val applyWarmup = reopenAfterTts
        reopenAfterTts = false
        val activeLevelPhraseForStt = com.example.data.model.CefrPhrasePlan.nextPlannedPhrase(
            CefrLevel.fromCode(activeLanguage.value.cefrLevel),
            prefs.masteredPhrases,
        ).english
        val expectedTargetTokens = ChispaApiClient.extractTargetTokensForStt(
            _voiceState.value.pendingRepeatPhrase.ifBlank { activeLevelPhraseForStt },
        )
        val started = speechEngine.startListening(
            bcp47 = sttBcp47,
            autoSubmitOnSilence = true,
            silenceMs = profile.silenceMs,
            patientUtteranceMode = profile.patientMode,
            silenceProfile = profile,
            muteCueSounds = prefs.muteVoiceCueSounds,
            warmupProtectionMs = if (applyWarmup) 300L else 0L,
            enableLatencyDebugLog = prefs.showVoiceLatencyDebug,
            expectedTargetTokens = expectedTargetTokens,
            onPartial = { partial ->
                clearVoiceTimers()
                emptyListenRetries = 0
                _voiceState.update { it.copy(partialTranscript = partial, errorMessage = null) }
            },
            onFinal = { finalText ->
                val sttEndMs = System.currentTimeMillis()
                val lastActivity = speechEngine.lastSpeechActivityTimestampMs()
                val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
                clearVoiceTimers()
                emptyListenRetries = 0
                if (finalText.isNotBlank()) {
                    nudgeCount = 0
                    submitVoiceUtterance(finalText, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
                } else {
                    scheduleSilenceOrIdle()
                }
            },
            onLevel = { level ->
                _voiceState.update { it.copy(audioLevel = level) }
            },
            onError = { message, disableLive ->
                clearVoiceTimers()
                emptyListenRetries = 0
                if (disableLive) {
                    conversationSessionActive = false
                }
                _voiceState.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        audioLevel = 0f,
                        errorMessage = message,
                        conversationSessionActive = conversationSessionActive,
                    )
                }
            },
            onEnd = { hadSpeech ->
                if (_voiceState.value.phase == VoicePhase.LISTENING) {
                    val buffered = _voiceState.value.partialTranscript.trim()
                        .ifBlank { speechEngine.lastCapturedTranscript() }
                    val pendingTarget = _voiceState.value.pendingRepeatPhrase
                    val bufferedMatchesTargetWord = pendingTarget.isNotBlank() &&
                        buffered.isNotBlank() &&
                        ChispaApiClient.isSingleWordPartOfTarget(buffered, pendingTarget)
                    if (buffered.isNotBlank() && (hadSpeech || bufferedMatchesTargetWord)) {
                        val sttEndMs = System.currentTimeMillis()
                        val lastActivity = speechEngine.lastSpeechActivityTimestampMs()
                        val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
                        clearVoiceTimers()
                        emptyListenRetries = 0
                        nudgeCount = 0
                        submitVoiceUtterance(buffered, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
                    } else if (!hadSpeech) {
                        scheduleSilenceOrIdle()
                    }
                }
            },
        )

        if (!started) {
            conversationSessionActive = false
            emptyListenRetries = 0
            _voiceState.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    audioLevel = 0f,
                    conversationSessionActive = false,
                )
            }
            return
        }

        if (liveMode) {
            nudgeJob = viewModelScope.launch {
                delay(7_500L)
                if (conversationSessionActive && _voiceState.value.phase == VoicePhase.LISTENING) {
                    val pendingTarget = _voiceState.value.pendingRepeatPhrase
                    val buffered = _voiceState.value.partialTranscript.trim()
                        .ifBlank { speechEngine.lastCapturedTranscript() }
                    if (pendingTarget.isNotBlank() &&
                        buffered.isNotBlank() &&
                        ChispaApiClient.isSingleWordPartOfTarget(buffered, pendingTarget)
                    ) {
                        nudgeCount = 0
                        emptyListenRetries = 0
                        submitVoiceUtterance(buffered)
                        return@launch
                    }
                    if ((System.currentTimeMillis() - lastValidTargetWordAttemptMs) < 9_000L &&
                        pendingTarget.isNotBlank()
                    ) {
                        return@launch
                    }
                    if (nudgeCount < 2 || preferences.value.alwaysOpenMicEnabled) {
                        nudgeCount = if (nudgeCount < 2) nudgeCount + 1 else 1
                        emptyListenRetries = 0
                        speechEngine.stopListening()
                        sendProactiveNudge()
                    } else {
                        endConversationLoop()
                        showBanner("Modo Conversa pausado após silêncio prolongado.")
                    }
                }
            }
        }
    }

    private fun scheduleSilenceOrIdle() {
        val prefs = preferences.value
        val liveMode = (prefs.conversationModeEnabled || prefs.alwaysOpenMicEnabled) && conversationSessionActive
        val pendingTarget = _voiceState.value.pendingRepeatPhrase
        val buffered = _voiceState.value.partialTranscript.trim()
            .ifBlank { speechEngine.lastCapturedTranscript() }
        if (pendingTarget.isNotBlank() &&
            buffered.isNotBlank() &&
            ChispaApiClient.isSingleWordPartOfTarget(buffered, pendingTarget)
        ) {
            clearVoiceTimers()
            emptyListenRetries = 0
            nudgeCount = 0
            submitVoiceUtterance(buffered)
            return
        }
        if (!liveMode) {
            emptyListenRetries = 0
            _voiceState.update { it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) }
            return
        }
        if ((System.currentTimeMillis() - lastValidTargetWordAttemptMs) < 9_000L &&
            pendingTarget.isNotBlank()
        ) {
            emptyListenRetries = 0
            restartListenJob = viewModelScope.launch {
                delay(650L)
                if (conversationSessionActive && _voiceState.value.phase == VoicePhase.LISTENING) {
                    startListeningInternal()
                }
            }
            return
        }
        emptyListenRetries += 1
        if (emptyListenRetries >= 2) {
            emptyListenRetries = 0
            if (nudgeCount < 2 || prefs.alwaysOpenMicEnabled) {
                nudgeCount = if (nudgeCount < 2) nudgeCount + 1 else 1
                speechEngine.stopListening()
                sendProactiveNudge()
            } else {
                endConversationLoop()
                showBanner("Modo Conversa pausado após silêncio prolongado.")
            }
            return
        }
        restartListenJob = viewModelScope.launch {
            delay(650L)
            if (conversationSessionActive && _voiceState.value.phase == VoicePhase.LISTENING) {
                startListeningInternal()
            }
        }
    }

    fun finishVoiceListeningAndSubmit() {
        val sttEndMs = System.currentTimeMillis()
        val lastActivity = speechEngine.lastSpeechActivityTimestampMs()
        val sttMs = if (lastActivity > 0L) (sttEndMs - lastActivity).coerceAtLeast(0L) else null
        clearVoiceTimers()
        val captured = speechEngine.finishListening()
        if (captured.isNotBlank()) {
            nudgeCount = 0
            submitVoiceUtterance(captured, sttFinalizeMs = sttMs, turnStartMs = sttEndMs)
        } else {
            _voiceState.update { it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) }
        }
    }

    fun submitVoiceUtterance(
        rawText: String,
        sttFinalizeMs: Long? = null,
        turnStartMs: Long = System.currentTimeMillis(),
    ) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        clearVoiceTimers()
        speechEngine.stopListening()
        speechEngine.stopBargeInMonitor()
        nudgeCount = 0
        pendingVoiceSubmitJob?.cancel()

        val activeLang = activeLanguage.value
        val prefs = preferences.value
        if (prefs.heavySwearModeEnabled &&
            com.example.data.repository.LocalVoiceCommandRouter.isDisableHeavySwearCommand(text)
        ) {
            setHeavySwearMode(false)
            _voiceState.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    partialTranscript = "",
                    lastUserUtterance = text,
                    audioLevel = 0f,
                )
            }
            return
        }
        val target = getTargetLanguage(activeLang.code)
        val situation = _voiceState.value.activeSituation
        val grammarContext = _voiceState.value.activeGrammarContext
        val liveMode = (prefs.conversationModeEnabled || prefs.alwaysOpenMicEnabled) && conversationSessionActive

        val thinkStartedMs = System.currentTimeMillis()
        val targetEtaMs = estimatedThinkMs.coerceIn(1000L, 12_000L)

        _voiceState.update { prev ->
            val rescuedLowFuel = prev.fuelLevel < 0.35f
            prev.copy(
                phase = VoicePhase.THINKING,
                partialTranscript = "",
                lastUserUtterance = text,
                errorMessage = null,
                audioLevel = 0.25f,
                fuelLevel = (prev.fuelLevel + 0.18f).coerceIn(0f, 1f),
                sparkBurstToken = if (rescuedLowFuel) prev.sparkBurstToken + 1 else prev.sparkBurstToken,
                glancingAtFuel = false,
                correctionStage = CorrectionStage.HIDDEN,
                thinkingCountdownSec = ((targetEtaMs + 999L) / 1000L).toInt().coerceAtLeast(1),
                thinkingProgress = 0.05f,
                thinkingStageLabel = "Analisando…",
            )
        }

        startThinkingCountdown(thinkStartedMs, targetEtaMs)

        val shouldStreamSpeak = (prefs.autoSpeakEnabled || liveMode) && isAppForeground && _currentRoute.value == AppRoute.SPEAK
        val explanationLang = prefs.effectiveExplanationLanguageCode()
        val targetVoice = resolvedKokoroVoiceFor(activeLang.code)
        val tutorKokoroVoice = resolvedTutorExplanationVoice() ?: targetVoice
        val duoPartnerVoice = resolvedDuoPartnerVoice() ?: tutorKokoroVoice

        pendingVoiceSubmitJob = viewModelScope.launch {
            var activeSession: KokoroTtsClient.ProgressiveSpeechSession? = null
            try {
                val (recent, recentMemories, savedExpressions) = coroutineScope {
                    val recentDeferred = async {
                        voiceConversationId?.let { repository.getRecentMessages(it, 6) }.orEmpty()
                            .map { ChatHistoryTurn(it.role, it.content) }
                    }
                    val memoriesDeferred = async {
                        repository.getRecentMemories(6)
                            .map { MemoryNote(it.category, it.content) }
                    }
                    val expressionsDeferred = async {
                        repository.getExpressionMemories(activeLang.code, 5)
                    }
                    Triple(recentDeferred.await(), memoriesDeferred.await(), expressionsDeferred.await())
                }

                val currentCefrLevel = CefrLevel.fromCode(activeLang.cefrLevel)
                val currentPlannedPhrase = com.example.data.model.CefrPhrasePlan.nextPlannedPhrase(
                    currentCefrLevel,
                    prefs.masteredPhrases,
                ).english
                val currentPendingRepeat = _voiceState.value.pendingRepeatPhrase.trim()
                val currentRepeatAttempts = _voiceState.value.repeatAttempts
                val matchedPendingRepeat = currentPendingRepeat.isNotEmpty() &&
                    ChispaApiClient.isRepeatAttemptMatched(text, currentPendingRepeat)
                val matchedLevelExercise = currentPendingRepeat.isEmpty() &&
                    currentPlannedPhrase.isNotBlank() &&
                    ChispaApiClient.isRepeatAttemptMatched(text, currentPlannedPhrase)
                val matchedRepeat = matchedPendingRepeat || matchedLevelExercise
                val justCompletedPhrase = when {
                    matchedPendingRepeat -> currentPendingRepeat
                    matchedLevelExercise -> currentPlannedPhrase
                    else -> ""
                }
                val effectiveMastered = if (justCompletedPhrase.isNotBlank()) {
                    prefs.masteredPhrases + com.example.data.model.CefrPhrasePlan.normalizePhraseKey(justCompletedPhrase)
                } else {
                    prefs.masteredPhrases
                }
                val nextLevelPhrase = com.example.data.model.CefrPhrasePlan.nextPlannedPhrase(
                    currentCefrLevel,
                    effectiveMastered,
                ).english
                val matchedTargetWord = if (currentPendingRepeat.isNotEmpty() && !matchedRepeat) {
                    ChispaApiClient.findMatchedTargetWord(text, currentPendingRepeat)
                } else {
                    null
                }
                val userMatchedTargetWord = matchedTargetWord != null
                if (userMatchedTargetWord) {
                    lastValidTargetWordAttemptMs = System.currentTimeMillis()
                    nudgeCount = 0
                    emptyListenRetries = 0
                }
                val reachedLimit = currentPendingRepeat.isNotEmpty() &&
                    !matchedRepeat &&
                    !userMatchedTargetWord &&
                    (currentRepeatAttempts + 1) >= MAX_REPEAT_ATTEMPTS

                val spokenCode = if (_voiceState.value.micUsesNativeLanguage) {
                    normalizeBcp47ForSpeech(explanationLang)
                } else {
                    target.bcp47
                }
                val spokenName = if (_voiceState.value.micUsesNativeLanguage) {
                    getNativeLanguageName(explanationLang)
                } else {
                    target.nameEn
                }
                val payload = TutorRequestPayload(
                    userText = text,
                    targetLanguageCode = target.code,
                    targetLanguageName = target.nameEn,
                    nativeLanguageCode = prefs.nativeLanguage,
                    nativeLanguageName = getNativeLanguageName(prefs.nativeLanguage),
                    explanationLanguageCode = explanationLang,
                    explanationLanguageName = getNativeLanguageName(explanationLang),
                    spokenInputLanguageCode = spokenCode,
                    spokenInputLanguageName = spokenName,
                    cefrLevel = activeLang.cefrLevel,
                    roastIntensity = prefs.roastIntensity,
                    heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                    heavySwearLevel = prefs.heavySwearLevel,
                    conversationMode = liveMode,
                    isNudge = false,
                    recentHistory = recent,
                    activeSituation = situation,
                    grammarContext = grammarContext,
                    memories = recentMemories,
                    savedExpressions = savedExpressions,
                    globalPersonality = prefs.globalPersonality,
                    adminFilterConfig = prefs.adminFilterConfig,
                    consecutiveMistakes = _voiceState.value.consecutiveMistakes,
                    recentlyUsedPersonalityItems = recentlyUsedPersonalityItems.toList(),
                    pendingRepeatPhrase = if (matchedRepeat || reachedLimit) "" else currentPendingRepeat,
                    repeatAttemptCount = if (matchedRepeat || reachedLimit) 0 else currentRepeatAttempts,
                    userMatchedRepeat = matchedRepeat,
                    userMatchedTargetWord = userMatchedTargetWord,
                    matchedTargetWord = matchedTargetWord.orEmpty(),
                    justCompletedRepeatPhrase = justCompletedPhrase,
                    repeatLimitReached = reachedLimit,
                    failedRepeatPhrase = if (reachedLimit) currentPendingRepeat else "",
                    fuelLevel = _voiceState.value.fuelLevel,
                    psychologicalIntensity = _voiceState.value.psychologicalIntensity,
                    waterHits = _voiceState.value.waterHits,
                    woodFeeds = _voiceState.value.woodFeeds,
                    recentPropContext = _voiceState.value.recentPropContext,
                    duoModeEnabled = prefs.duoModeEnabled,
                    duoPartnerVisible = _voiceState.value.duoPartnerVisible,
                    duoPartnerFuelLevel = _voiceState.value.duoPartnerFuelLevel,
                    duoPartnerWoodFeeds = _voiceState.value.duoPartnerWoodFeeds,
                    duoPartnerWaterHits = _voiceState.value.duoPartnerWaterHits,
                    userName = prefs.userName,
                    userGender = prefs.userGender,
                    nextPlannedPhrase = nextLevelPhrase,
                    consecutiveWins = _voiceState.value.consecutiveWins,
                )

                val rawReply: TutorReply
                if (shouldStreamSpeak) {
                    val enqueuedChunks = java.util.Collections.synchronizedList(mutableListOf<SpeechChunk>())
                    val aiFirstTokenMsRef = java.util.concurrent.atomic.AtomicReference<Long?>(null)
                    val firstSentenceEnqueuedMsRef = java.util.concurrent.atomic.AtomicReference<Long?>(null)
                    val firstAudioStartedMsRef = java.util.concurrent.atomic.AtomicReference<Long?>(null)
                    val firstCorrectionChunkIdxRef = java.util.concurrent.atomic.AtomicInteger(-1)
                    val streamHasWrongRef = java.util.concurrent.atomic.AtomicBoolean(false)
                    val initialHasSuggestion = currentPendingRepeat.isNotEmpty() && !matchedRepeat && !reachedLimit
                    val streamHasSuggestionRef = java.util.concurrent.atomic.AtomicBoolean(initialHasSuggestion)
                    val finalHasSuggestionRef = java.util.concurrent.atomic.AtomicBoolean(initialHasSuggestion)
                    val streamInputCompleteRef = java.util.concurrent.atomic.AtomicBoolean(false)

                    speechEngine.releaseMediaMuteNow()
                    fun schedulePostSpeechOrIdle() {
                        if (liveMode &&
                            conversationSessionActive &&
                            isAppForeground &&
                            _currentRoute.value == AppRoute.SPEAK &&
                            (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled)
                        ) {
                            restartListenJob?.cancel()
                            restartListenJob = viewModelScope.launch {
                                delay(280L)
                                if (isAppForeground &&
                                    _currentRoute.value == AppRoute.SPEAK &&
                                    conversationSessionActive &&
                                    (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled)
                                ) {
                                    reopenAfterTts = true
                                    startListeningInternal()
                                }
                            }
                        } else {
                            _voiceState.update {
                                it.copy(
                                    phase = VoicePhase.IDLE,
                                    audioLevel = 0f,
                                    duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                    duoTalkingToEachOther = false,
                                    thinkingCountdownSec = 0,
                                    thinkingProgress = 0f,
                                    correctionStage = if (finalHasSuggestionRef.get()) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                                )
                            }
                        }
                    }

                    val session = ttsClient.openProgressiveSession(
                        scope = viewModelScope,
                        languageCode = explanationLang,
                        voiceMode = prefs.ttsVoiceMode,
                        kokoroVoiceId = tutorKokoroVoice,
                        speechSpeed = prefs.effectiveVoiceSpeed(),
                        onStarted = {
                            val now = System.currentTimeMillis()
                            firstAudioStartedMsRef.compareAndSet(null, now)
                            thinkingTimerJob?.cancel()
                            _isSpeakingText.value = true
                            val ttsMs = firstSentenceEnqueuedMsRef.get()?.let { (now - it).coerceAtLeast(0L) }
                            val totalMs = (now - turnStartMs).coerceAtLeast(0L) + (sttFinalizeMs ?: 0L)
                            val hasReactionFirst = firstCorrectionChunkIdxRef.get() > 0
                            val hasWrongNow = streamHasWrongRef.get()
                            val hasSuggestionNow = streamHasSuggestionRef.get()
                            _voiceState.update {
                                it.copy(
                                    phase = VoicePhase.SPEAKING,
                                    audioLevel = 0.45f,
                                    thinkingCountdownSec = 0,
                                    thinkingProgress = 0f,
                                    correctionStage = when {
                                        hasWrongNow && hasSuggestionNow -> CorrectionStage.SHOW_WRONG
                                        hasSuggestionNow && !hasReactionFirst -> CorrectionStage.SHOW_CORRECT
                                        else -> CorrectionStage.HIDDEN
                                    },
                                    lastVoiceMetrics = VoiceTurnMetrics(
                                        route = VoiceTurnRoute.AI_STREAM,
                                        sttFinalizeMs = sttFinalizeMs,
                                        aiFirstTokenMs = aiFirstTokenMsRef.get(),
                                        kokoroFirstAudioMs = ttsMs,
                                        totalLatencyMs = totalMs,
                                        segmentCount = enqueuedChunks.size.coerceAtLeast(1),
                                    ),
                                )
                            }
                            if (liveMode && conversationSessionActive && isAppForeground && _currentRoute.value == AppRoute.SPEAK) {
                                bargeInArmJob?.cancel()
                                bargeInArmJob = viewModelScope.launch {
                                    delay(650L)
                                    if (isAppForeground &&
                                        _currentRoute.value == AppRoute.SPEAK &&
                                        conversationSessionActive &&
                                        _voiceState.value.phase == VoicePhase.SPEAKING
                                    ) {
                                        speechEngine.startBargeInMonitor(
                                            onBargeIn = { interruptAndListen() },
                                            onLevel = { level ->
                                                _voiceState.update { it.copy(audioLevel = maxOf(0.2f, level)) }
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        onSegmentStarted = { segmentIndex ->
                            val corrIdx = firstCorrectionChunkIdxRef.get()
                            val (activeSpeaker, hasDuoPartner, isFinalSegment) = synchronized(enqueuedChunks) {
                                val sp = enqueuedChunks.getOrNull(segmentIndex)?.speaker
                                    ?: com.example.data.model.DuoSpeaker.VOICE_A
                                val hasB = enqueuedChunks.any { it.speaker == com.example.data.model.DuoSpeaker.VOICE_B }
                                val isLast = streamInputCompleteRef.get() && segmentIndex >= enqueuedChunks.lastIndex
                                Triple(sp, hasB, isLast)
                            }
                            val talkingMutual = prefs.duoModeEnabled &&
                                !isFinalSegment &&
                                (activeSpeaker == com.example.data.model.DuoSpeaker.VOICE_B || hasDuoPartner)
                            _voiceState.update { prev ->
                                prev.copy(
                                    duoActiveSpeaker = activeSpeaker,
                                    duoPartnerVisible = prev.duoPartnerVisible || activeSpeaker == com.example.data.model.DuoSpeaker.VOICE_B,
                                    duoTalkingToEachOther = talkingMutual,
                                    correctionStage = if (corrIdx >= 0 && segmentIndex >= corrIdx && (streamHasSuggestionRef.get() || finalHasSuggestionRef.get())) {
                                        CorrectionStage.SHOW_CORRECT
                                    } else {
                                        prev.correctionStage
                                    },
                                )
                            }
                            if (corrIdx >= 0 && segmentIndex >= corrIdx && (streamHasSuggestionRef.get() || finalHasSuggestionRef.get())) {
                                correctionSyncJob?.cancel()
                            }
                        },
                        onFinished = { segCount ->
                            bargeInArmJob?.cancel()
                            correctionSyncJob?.cancel()
                            thinkingTimerJob?.cancel()
                            speechEngine.stopBargeInMonitor()
                            _isSpeakingText.value = false
                            _speakingKey.value = null
                            val now = System.currentTimeMillis()
                            val firstAudio = firstAudioStartedMsRef.get()
                            val firstEnq = firstSentenceEnqueuedMsRef.get()
                            val ttsMs = if (firstAudio != null && firstEnq != null) {
                                (firstAudio - firstEnq).coerceAtLeast(0L)
                            } else {
                                null
                            }
                            val totalMs = ((firstAudio ?: now) - turnStartMs).coerceAtLeast(0L) + (sttFinalizeMs ?: 0L)
                            _voiceState.update {
                                it.copy(
                                    lastVoiceMetrics = VoiceTurnMetrics(
                                        route = VoiceTurnRoute.AI_STREAM,
                                        sttFinalizeMs = sttFinalizeMs,
                                        aiFirstTokenMs = aiFirstTokenMsRef.get(),
                                        kokoroFirstAudioMs = ttsMs,
                                        totalLatencyMs = totalMs,
                                        segmentCount = segCount,
                                    ),
                                )
                            }
                            schedulePostSpeechOrIdle()
                        },
                        onError = { message ->
                            bargeInArmJob?.cancel()
                            correctionSyncJob?.cancel()
                            thinkingTimerJob?.cancel()
                            speechEngine.stopBargeInMonitor()
                            _voiceState.update { it.copy(errorMessage = message) }
                            showBanner(message)
                            val fallbackChunks = synchronized(enqueuedChunks) { enqueuedChunks.toList() }
                            if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI && fallbackChunks.isNotEmpty()) {
                                speechEngine.releaseMediaMuteNow()
                                ttsClient.speakSegments(
                                    scope = viewModelScope,
                                    segments = fallbackChunks.map { it.text },
                                    languageCode = explanationLang,
                                    voiceMode = TtsVoiceMode.SYSTEM,
                                    kokoroVoiceId = null,
                                    segmentLanguageCodes = fallbackChunks.map { it.langCode },
                                    speechSpeed = prefs.effectiveVoiceSpeed(),
                                    segmentSpeeds = fallbackChunks.map {
                                        if (it.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                                            prefs.resolveDuoPartnerVoiceSpeed()
                                        } else {
                                            prefs.effectiveVoiceSpeed()
                                        }
                                    },
                                    onStarted = {
                                        _isSpeakingText.value = true
                                        _voiceState.update {
                                            it.copy(
                                                phase = VoicePhase.SPEAKING,
                                                audioLevel = 0.4f,
                                                thinkingCountdownSec = 0,
                                                thinkingProgress = 0f,
                                                correctionStage = if (finalHasSuggestionRef.get()) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                                            )
                                        }
                                    },
                                    onFinished = {
                                        _isSpeakingText.value = false
                                        _speakingKey.value = null
                                        schedulePostSpeechOrIdle()
                                    },
                                    onError = {
                                        _isSpeakingText.value = false
                                        _speakingKey.value = null
                                        _voiceState.update {
                                            it.copy(
                                                phase = VoicePhase.IDLE,
                                                audioLevel = 0f,
                                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                                duoTalkingToEachOther = false,
                                                thinkingCountdownSec = 0,
                                                thinkingProgress = 0f,
                                            )
                                        }
                                    },
                                )
                            } else {
                                _isSpeakingText.value = false
                                _speakingKey.value = null
                                _voiceState.update {
                                    it.copy(
                                        phase = VoicePhase.IDLE,
                                        audioLevel = 0f,
                                        duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                        duoTalkingToEachOther = false,
                                        thinkingCountdownSec = 0,
                                        thinkingProgress = 0f,
                                    )
                                }
                            }
                        },
                    )
                    activeSession = session

                    val (streamReply, streamedAny) = apiClient.requestTutorReplyStreaming(
                        payload = payload,
                        onFirstToken = {
                            aiFirstTokenMsRef.compareAndSet(null, (System.currentTimeMillis() - thinkStartedMs).coerceAtLeast(0L))
                            _voiceState.update {
                                if (it.phase == VoicePhase.THINKING) {
                                    it.copy(thinkingStageLabel = "Preparando voz…", thinkingProgress = maxOf(it.thinkingProgress, 0.45f))
                                } else it
                            }
                        },
                        onMetadata = { mood, wrong, suggested ->
                            if (wrong.isNotBlank()) streamHasWrongRef.set(true)
                            if (suggested.isNotBlank()) streamHasSuggestionRef.set(true)
                            if (mood != null) {
                                _voiceState.update { prev ->
                                    if (prev.phase == VoicePhase.THINKING || prev.phase == VoicePhase.SPEAKING) {
                                        prev.copy(mood = mood)
                                    } else {
                                        prev
                                    }
                                }
                            }
                        },
                        onSentence = { section, sentence, suggestedPhrase, wrongPhrase ->
                            firstSentenceEnqueuedMsRef.compareAndSet(null, System.currentTimeMillis())
                            if (section != TutorSpeechSection.ROAST && section != TutorSpeechSection.VOICE_A && section != TutorSpeechSection.VOICE_B) {
                                firstCorrectionChunkIdxRef.compareAndSet(-1, enqueuedChunks.size)
                            }
                            val isPartnerLine = section == TutorSpeechSection.VOICE_B && prefs.duoModeEnabled
                            val lineSpeaker = if (isPartnerLine) {
                                com.example.data.model.DuoSpeaker.VOICE_B
                            } else {
                                com.example.data.model.DuoSpeaker.VOICE_A
                            }
                            if (isPartnerLine) {
                                _voiceState.update { prev ->
                                    if (prev.duoPartnerVisible) prev else prev.copy(duoPartnerVisible = true, duoPartnerMood = FlameMood.ANGRY)
                                }
                            }
                            val lineVoice = if (isPartnerLine) duoPartnerVoice else tutorKokoroVoice
                            val chunks = splitTextByTargetLanguage(
                                rawText = sentence,
                                explanationLang = explanationLang,
                                explanationVoice = lineVoice,
                                targetLang = activeLang.code,
                                targetVoice = targetVoice,
                                extraTargetPhrases = listOf(suggestedPhrase, wrongPhrase, currentPendingRepeat),
                                speaker = lineSpeaker,
                            )
                            chunks.forEach { chunk ->
                                enqueuedChunks.add(chunk)
                                val segSpeed = if (chunk.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                                    prefs.resolveDuoPartnerVoiceSpeed()
                                } else {
                                    prefs.effectiveVoiceSpeed()
                                }
                                session.enqueueSegment(chunk.text, chunk.voiceId, chunk.langCode, segSpeed)
                            }
                        },
                    )
                    rawReply = streamReply
                    if (!streamedAny) {
                        val (chunks, corrIdx) = buildSpeechChunks(
                            reply = rawReply,
                            explanationLang = explanationLang,
                            targetLang = activeLang.code,
                            tutorVoice = tutorKokoroVoice,
                            targetVoice = targetVoice,
                            duoPartnerVoice = if (prefs.duoModeEnabled) duoPartnerVoice else null,
                        )
                        if (corrIdx > 0 && corrIdx < chunks.size) {
                            firstCorrectionChunkIdxRef.set(corrIdx)
                        }
                        if (chunks.isNotEmpty()) {
                            firstSentenceEnqueuedMsRef.compareAndSet(null, System.currentTimeMillis())
                        }
                        if (prefs.duoModeEnabled && chunks.any { it.speaker == com.example.data.model.DuoSpeaker.VOICE_B }) {
                            _voiceState.update { it.copy(duoPartnerVisible = true, duoPartnerMood = FlameMood.ANGRY) }
                        }
                        chunks.forEach { chunk ->
                            enqueuedChunks.add(chunk)
                            val segSpeed = if (chunk.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                                prefs.resolveDuoPartnerVoiceSpeed()
                            } else {
                                prefs.effectiveVoiceSpeed()
                            }
                            session.enqueueSegment(chunk.text, chunk.voiceId, chunk.langCode, segSpeed)
                        }
                    }

                    // Resolve final suggestion/wrong flags before closing session
                    val resolvedSuggestion = when {
                        currentPendingRepeat.isNotEmpty() && matchedRepeat -> false
                        reachedLimit -> false
                        currentPendingRepeat.isNotEmpty() -> true
                        else -> rawReply.suggestedPhrase.isNotBlank()
                    }
                    streamHasWrongRef.set(rawReply.wrongPhrase.isNotBlank())
                    streamHasSuggestionRef.set(resolvedSuggestion)
                    finalHasSuggestionRef.set(resolvedSuggestion)
                    streamInputCompleteRef.set(true)
                    session.markInputComplete()
                } else {
                    rawReply = apiClient.requestTutorReply(payload)
                }

                recordUsedPersonalityItems(rawReply.spokenText, prefs.globalPersonality, explanationLang, prefs.adminFilterConfig)

                // Resolve persistent repeat state cleanly across turns (capped at MAX_REPEAT_ATTEMPTS)
                val nextPendingRepeat: String
                val nextRepeatAttempts: Int
                val reply: TutorReply = when {
                    matchedRepeat -> {
                        nextPendingRepeat = ""
                        nextRepeatAttempts = 0
                        rawReply.copy(
                            mood = FlameMood.HAPPY,
                            suggestedPhrase = "",
                            wrongPhrase = "",
                        )
                    }
                    reachedLimit -> {
                        nextPendingRepeat = ""
                        nextRepeatAttempts = 0
                        rawReply.copy(
                            suggestedPhrase = "",
                            wrongPhrase = "",
                        )
                    }
                    currentPendingRepeat.isNotEmpty() && userMatchedTargetWord -> {
                        nextPendingRepeat = currentPendingRepeat
                        nextRepeatAttempts = currentRepeatAttempts
                        rawReply.copy(
                            suggestedPhrase = currentPendingRepeat,
                            wrongPhrase = "",
                            mood = if (rawReply.mood == FlameMood.SAD || rawReply.mood == FlameMood.DISGUST) FlameMood.HAPPY else rawReply.mood,
                        )
                    }
                    currentPendingRepeat.isNotEmpty() -> {
                        nextPendingRepeat = currentPendingRepeat
                        nextRepeatAttempts = currentRepeatAttempts + 1
                        rawReply.copy(
                            suggestedPhrase = currentPendingRepeat,
                            mood = if (nextRepeatAttempts >= 2 && rawReply.mood == FlameMood.HAPPY) FlameMood.SAD else if (rawReply.mood == FlameMood.HAPPY) FlameMood.ANGRY else rawReply.mood,
                        )
                    }
                    rawReply.suggestedPhrase.isNotBlank() -> {
                        val normalizedSuggestion = com.example.data.model.CefrPhrasePlan.normalizePhraseKey(rawReply.suggestedPhrase)
                        if (normalizedSuggestion in effectiveMastered) {
                            nextPendingRepeat = ""
                            nextRepeatAttempts = 0
                            rawReply.copy(suggestedPhrase = "")
                        } else {
                            nextPendingRepeat = rawReply.suggestedPhrase.trim()
                            nextRepeatAttempts = 0
                            rawReply
                        }
                    }
                    else -> {
                        nextPendingRepeat = ""
                        nextRepeatAttempts = 0
                        rawReply
                    }
                }

                // Adapt future countdown ETA from actual measured LLM turnaround
                val elapsedMs = (System.currentTimeMillis() - thinkStartedMs).coerceIn(500L, 15_000L)
                estimatedThinkMs = (estimatedThinkMs * 0.6 + elapsedMs * 0.4).toLong()

                _voiceState.update { prev ->
                    applyMoodVitality(prev, reply.mood).copy(
                        lastReply = reply,
                        audioLevel = if (prev.phase == VoicePhase.SPEAKING) prev.audioLevel else 0f,
                        thinkingStageLabel = "Preparando voz…",
                        thinkingProgress = if (shouldStreamSpeak) maxOf(prev.thinkingProgress, 0.86f) else 1f,
                        pendingRepeatPhrase = nextPendingRepeat,
                        repeatAttempts = nextRepeatAttempts,
                        recentPropContext = "",
                        psychologicalIntensity = (prev.psychologicalIntensity - 0.05f).coerceIn(0f, 1f),
                    )
                }

                // Track lesson progress, AI-created phrases, hits/errors, XP burst toast, & reward chime
                val normalizedJustCompleted = com.example.data.model.CefrPhrasePlan.normalizePhraseKey(justCompletedPhrase)
                val normalizedAiSuggested = com.example.data.model.CefrPhrasePlan.normalizePhraseKey(nextPendingRepeat)
                val bankKeysForLevel = com.example.data.model.CefrPhrasePlan.phrasesFor(CefrLevel.fromCode(activeLang.cefrLevel))
                    .map { com.example.data.model.CefrPhrasePlan.normalizePhraseKey(it.english) }
                    .toSet()
                val isNewAiPersonalizedPhrase = normalizedAiSuggested.isNotBlank() &&
                    normalizedAiSuggested !in bankKeysForLevel
                val turnXpAward = if (matchedRepeat) reply.xpAwarded.coerceAtLeast(15) else reply.xpAwarded
                val realSpokenError = !matchedRepeat && !userMatchedTargetWord &&
                    (rawReply.wrongPhrase.isNotBlank() || (currentPendingRepeat.isNotEmpty() && !reachedLimit))
                val errorSnippet = when {
                    rawReply.wrongPhrase.isNotBlank() -> rawReply.wrongPhrase.trim().take(48)
                    currentPendingRepeat.isNotEmpty() -> currentPendingRepeat.trim().take(48)
                    else -> ""
                }
                val updatedRemainingPhrases = com.example.data.model.computeRemainingLevelPhrases(
                    level = CefrLevel.fromCode(activeLang.cefrLevel),
                    masteredPhrases = effectiveMastered,
                )
                var rewardToShow: com.example.data.model.LessonRewardToast? = null
                _voiceState.update { prev ->
                    val ls = prev.lessonSession
                    val newPersonalizedKeys = if (isNewAiPersonalizedPhrase) {
                        ls.personalizedPhraseKeys + normalizedAiSuggested
                    } else {
                        ls.personalizedPhraseKeys
                    }
                    val extraFromNewPersonalized = if (isNewAiPersonalizedPhrase && normalizedAiSuggested !in ls.personalizedPhraseKeys) {
                        1
                    } else {
                        0
                    }
                    val nextCompleted = if (matchedRepeat) ls.completedPhrases + 1 else ls.completedPhrases
                    val nextTarget = maxOf(ls.targetPhraseCount + extraFromNewPersonalized, nextCompleted)
                    val nextCorrect = if (matchedRepeat) ls.correctCount + 1 else ls.correctCount
                    val nextErrors = if (realSpokenError) ls.errorCount + 1 else ls.errorCount
                    val nextMissed = if (realSpokenError && errorSnippet.isNotBlank()) {
                        (listOf(errorSnippet) + ls.missedWords).distinct().take(4)
                    } else {
                        ls.missedWords
                    }
                    if (matchedRepeat) {
                        rewardToShow = com.example.data.model.LessonRewardToast(
                            token = ++rewardToastSeq,
                            xpAmount = turnXpAward,
                            headline = com.example.data.model.buildDirectPraiseHeadline(
                                userName = prefs.userName,
                                userGender = prefs.userGender,
                                variantIndex = praiseVariantSeq++,
                            ),
                            subtitle = if (normalizedJustCompleted.isNotBlank()) "+$turnXpAward XP · Frase dominada" else "+$turnXpAward XP",
                        )
                    }
                    prev.copy(
                        lessonSession = ls.copy(
                            targetPhraseCount = nextTarget,
                            completedPhrases = nextCompleted,
                            correctCount = nextCorrect,
                            errorCount = nextErrors,
                            xpEarnedInLesson = ls.xpEarnedInLesson + if (matchedRepeat) turnXpAward else 0,
                            personalizedPhraseKeys = newPersonalizedKeys,
                            missedWords = nextMissed,
                            remainingLevelPhrases = updatedRemainingPhrases,
                        ),
                        rewardToast = rewardToShow ?: prev.rewardToast,
                    )
                }
                if (rewardToShow != null) {
                    lessonAudioFeedback.playRewardChime()
                    rewardToastClearJob?.cancel()
                    val toastToken = rewardToShow!!.token
                    rewardToastClearJob = viewModelScope.launch {
                        delay(2600L)
                        _voiceState.update { prev ->
                            if (prev.rewardToast?.token == toastToken) prev.copy(rewardToast = null) else prev
                        }
                    }
                }

                // Track mastered phrases & auto-advance CEFR only on sustained clean win streaks
                if (matchedRepeat && justCompletedPhrase.isNotBlank()) {
                    viewModelScope.launch {
                        repository.preferencesStore.markPhraseMastered(normalizedJustCompleted)
                    }
                }
                val updatedStreak = _voiceState.value.consecutiveWins
                val currentCefr = CefrLevel.fromCode(activeLang.cefrLevel)
                val nextCefr = com.example.data.model.shouldAdvanceCefrLevel(updatedStreak, currentCefr)
                if (nextCefr != null) {
                    viewModelScope.launch {
                        repository.updateCefrLevel(activeLang.code, nextCefr)
                        _voiceState.update { prev ->
                            prev.copy(propCaption = "Nível subiu para ${nextCefr.code}! Bora acelerar.")
                        }
                    }
                }

                // Persist to Room asynchronously so TTS begins IMMEDIATELY without blocking on DB writes!
                viewModelScope.launch {
                    try {
                        val savedConvId = repository.persistTutorTurn(
                            conversationId = voiceConversationId,
                            languageCode = activeLang.code,
                            userText = text,
                            source = if (situation != null) "situation" else "voice",
                            situation = situation,
                            grammarContext = grammarContext,
                            reply = if (matchedRepeat) reply.copy(xpAwarded = turnXpAward) else reply,
                        )
                        voiceConversationId = savedConvId
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Avoid crashing the session on transient DB errors.
                    }
                }

                if (!shouldStreamSpeak) {
                    thinkingTimerJob?.cancel()
                    _voiceState.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            thinkingCountdownSec = 0,
                            thinkingProgress = 0f,
                            correctionStage = if (reply.suggestedPhrase.isNotBlank()) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                        )
                    }
                }
            } catch (e: CancellationException) {
                activeSession?.cancel()
                throw e
            } catch (e: Exception) {
                activeSession?.cancel()
                thinkingTimerJob?.cancel()
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Erro inesperado ao processar sua fala. Tente novamente."
                _voiceState.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        audioLevel = 0f,
                        thinkingCountdownSec = 0,
                        thinkingProgress = 0f,
                        errorMessage = msg,
                    )
                }
                showBanner(msg)
            }
        }
    }

    private fun startThinkingCountdown(startedMs: Long, etaMs: Long) {
        thinkingTimerJob?.cancel()
        thinkingTimerJob = viewModelScope.launch {
            while (true) {
                val state = _voiceState.value
                if (state.phase != VoicePhase.THINKING) break
                val elapsed = System.currentTimeMillis() - startedMs
                val remainingMs = (etaMs - elapsed).coerceAtLeast(0L)
                val sec = ((remainingMs + 999L) / 1000L).toInt()
                val progress = (elapsed.toFloat() / etaMs.toFloat()).coerceIn(0.05f, 0.92f)
                _voiceState.update {
                    it.copy(
                        thinkingCountdownSec = sec,
                        thinkingProgress = maxOf(it.thinkingProgress, progress),
                    )
                }
                delay(180L)
            }
        }
    }

    private fun sendProactiveNudge() {
        val pendingRepeatGuard = _voiceState.value.pendingRepeatPhrase.trim()
        if (pendingRepeatGuard.isNotBlank() &&
            (System.currentTimeMillis() - lastValidTargetWordAttemptMs) < 9_000L
        ) {
            if (conversationSessionActive && isAppForeground && _currentRoute.value == AppRoute.SPEAK) {
                startListeningInternal()
            }
            return
        }
        val activeLang = activeLanguage.value
        val prefs = preferences.value
        val activeSpecs = com.example.data.model.CharacterRoster.resolveActiveSpecs(
            activeIds = prefs.activeCharacterIds,
            unlockedIds = prefs.unlockedCharacterIds,
        )
        if (activeSpecs.size >= 2) {
            sendRosterSilenceBanter(activeSpecs, prefs)
            return
        }
        val target = getTargetLanguage(activeLang.code)
        val nudgeStartMs = System.currentTimeMillis()
        _voiceState.update {
            it.copy(
                phase = VoicePhase.THINKING,
                partialTranscript = "",
                audioLevel = 0.2f,
                glancingAtFuel = false,
                duoPartnerVisible = it.duoPartnerVisible || prefs.duoModeEnabled,
                duoTalkingToEachOther = prefs.duoModeEnabled,
                thinkingCountdownSec = ((estimatedThinkMs + 999L) / 1000L).toInt().coerceAtLeast(1),
                thinkingProgress = 0.08f,
                thinkingStageLabel = "Analisando…",
            )
        }
        startThinkingCountdown(nudgeStartMs, estimatedThinkMs)
        pendingVoiceSubmitJob = viewModelScope.launch {
            var activeSession: KokoroTtsClient.ProgressiveSpeechSession? = null
            try {
                val (recent, nudgeMemories, nudgeExpressions) = coroutineScope {
                    val recentDeferred = async {
                        voiceConversationId?.let { repository.getRecentMessages(it, 6) }.orEmpty()
                            .map { ChatHistoryTurn(it.role, it.content) }
                    }
                    val memoriesDeferred = async {
                        repository.getRecentMemories(6)
                            .map { MemoryNote(it.category, it.content) }
                    }
                    val expressionsDeferred = async {
                        repository.getExpressionMemories(activeLang.code, 5)
                    }
                    Triple(recentDeferred.await(), memoriesDeferred.await(), expressionsDeferred.await())
                }
                val pendingRepeat = _voiceState.value.pendingRepeatPhrase.trim()
                val explanationLang = prefs.effectiveExplanationLanguageCode()
                val targetVoice = resolvedKokoroVoiceFor(activeLang.code)
                val tutorKokoroVoice = resolvedTutorExplanationVoice() ?: targetVoice
                val duoPartnerVoice = resolvedDuoPartnerVoice() ?: tutorKokoroVoice
                val payload = TutorRequestPayload(
                    userText = "",
                    targetLanguageCode = target.code,
                    targetLanguageName = target.nameEn,
                    nativeLanguageCode = prefs.nativeLanguage,
                    nativeLanguageName = getNativeLanguageName(prefs.nativeLanguage),
                    explanationLanguageCode = explanationLang,
                    explanationLanguageName = getNativeLanguageName(explanationLang),
                    cefrLevel = activeLang.cefrLevel,
                    roastIntensity = prefs.roastIntensity,
                    heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                    heavySwearLevel = prefs.heavySwearLevel,
                    conversationMode = true,
                    isNudge = true,
                    recentHistory = recent,
                    activeSituation = _voiceState.value.activeSituation,
                    grammarContext = _voiceState.value.activeGrammarContext,
                    memories = nudgeMemories,
                    savedExpressions = nudgeExpressions,
                    globalPersonality = prefs.globalPersonality,
                    adminFilterConfig = prefs.adminFilterConfig,
                    consecutiveMistakes = _voiceState.value.consecutiveMistakes,
                    recentlyUsedPersonalityItems = recentlyUsedPersonalityItems.toList(),
                    pendingRepeatPhrase = pendingRepeat,
                    repeatAttemptCount = _voiceState.value.repeatAttempts,
                    fuelLevel = _voiceState.value.fuelLevel,
                    psychologicalIntensity = _voiceState.value.psychologicalIntensity,
                    waterHits = _voiceState.value.waterHits,
                    woodFeeds = _voiceState.value.woodFeeds,
                    recentPropContext = _voiceState.value.recentPropContext,
                    duoModeEnabled = prefs.duoModeEnabled,
                    duoPartnerVisible = _voiceState.value.duoPartnerVisible,
                    duoPartnerFuelLevel = _voiceState.value.duoPartnerFuelLevel,
                    duoPartnerWoodFeeds = _voiceState.value.duoPartnerWoodFeeds,
                    duoPartnerWaterHits = _voiceState.value.duoPartnerWaterHits,
                    userName = prefs.userName,
                    userGender = prefs.userGender,
                    nextPlannedPhrase = com.example.data.model.CefrPhrasePlan.nextPlannedPhrase(
                        CefrLevel.fromCode(activeLang.cefrLevel),
                        prefs.masteredPhrases,
                    ).english,
                    consecutiveWins = _voiceState.value.consecutiveWins,
                )

                val shouldStream = isAppForeground && _currentRoute.value == AppRoute.SPEAK
                val reply: TutorReply
                if (shouldStream) {
                    val enqueuedChunks = java.util.Collections.synchronizedList(mutableListOf<SpeechChunk>())
                    val aiFirstTokenMsRef = java.util.concurrent.atomic.AtomicReference<Long?>(null)
                    val firstSentenceEnqueuedMsRef = java.util.concurrent.atomic.AtomicReference<Long?>(null)
                    val firstAudioStartedMsRef = java.util.concurrent.atomic.AtomicReference<Long?>(null)
                    val firstCorrectionChunkIdxRef = java.util.concurrent.atomic.AtomicInteger(-1)
                    val hasSuggestionRef = java.util.concurrent.atomic.AtomicBoolean(pendingRepeat.isNotEmpty())
                    val streamInputCompleteRef = java.util.concurrent.atomic.AtomicBoolean(false)
                    val isLiveTurn = conversationSessionActive

                    speechEngine.releaseMediaMuteNow()
                    fun schedulePostNudge() {
                        if (isLiveTurn &&
                            conversationSessionActive &&
                            isAppForeground &&
                            _currentRoute.value == AppRoute.SPEAK &&
                            (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled)
                        ) {
                            restartListenJob?.cancel()
                            restartListenJob = viewModelScope.launch {
                                delay(280L)
                                if (isAppForeground &&
                                    _currentRoute.value == AppRoute.SPEAK &&
                                    conversationSessionActive &&
                                    (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled)
                                ) {
                                    reopenAfterTts = true
                                    startListeningInternal()
                                }
                            }
                        } else {
                            _voiceState.update {
                                it.copy(
                                    phase = VoicePhase.IDLE,
                                    audioLevel = 0f,
                                    duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                    duoTalkingToEachOther = false,
                                    thinkingCountdownSec = 0,
                                    thinkingProgress = 0f,
                                    correctionStage = if (hasSuggestionRef.get()) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                                )
                            }
                        }
                    }

                    val session = ttsClient.openProgressiveSession(
                        scope = viewModelScope,
                        languageCode = explanationLang,
                        voiceMode = prefs.ttsVoiceMode,
                        kokoroVoiceId = tutorKokoroVoice,
                        speechSpeed = prefs.effectiveVoiceSpeed(),
                        onStarted = {
                            val now = System.currentTimeMillis()
                            firstAudioStartedMsRef.compareAndSet(null, now)
                            thinkingTimerJob?.cancel()
                            _isSpeakingText.value = true
                            val ttsMs = firstSentenceEnqueuedMsRef.get()?.let { (now - it).coerceAtLeast(0L) }
                            val totalMs = (now - nudgeStartMs).coerceAtLeast(0L)
                            _voiceState.update {
                                it.copy(
                                    phase = VoicePhase.SPEAKING,
                                    audioLevel = 0.45f,
                                    thinkingCountdownSec = 0,
                                    thinkingProgress = 0f,
                                    correctionStage = if (hasSuggestionRef.get() && firstCorrectionChunkIdxRef.get() <= 0) {
                                        CorrectionStage.SHOW_CORRECT
                                    } else {
                                        CorrectionStage.HIDDEN
                                    },
                                    lastVoiceMetrics = VoiceTurnMetrics(
                                        route = VoiceTurnRoute.AI_STREAM,
                                        aiFirstTokenMs = aiFirstTokenMsRef.get(),
                                        kokoroFirstAudioMs = ttsMs,
                                        totalLatencyMs = totalMs,
                                        segmentCount = enqueuedChunks.size.coerceAtLeast(1),
                                    ),
                                )
                            }
                            if (isLiveTurn && conversationSessionActive && isAppForeground && _currentRoute.value == AppRoute.SPEAK) {
                                bargeInArmJob?.cancel()
                                bargeInArmJob = viewModelScope.launch {
                                    delay(650L)
                                    if (isAppForeground &&
                                        _currentRoute.value == AppRoute.SPEAK &&
                                        conversationSessionActive &&
                                        _voiceState.value.phase == VoicePhase.SPEAKING
                                    ) {
                                        speechEngine.startBargeInMonitor(
                                            onBargeIn = { interruptAndListen() },
                                            onLevel = { level ->
                                                _voiceState.update { it.copy(audioLevel = maxOf(0.2f, level)) }
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        onSegmentStarted = { segmentIndex ->
                            val corrIdx = firstCorrectionChunkIdxRef.get()
                            val (activeSpeaker, hasDuoPartner, isFinalSegment) = synchronized(enqueuedChunks) {
                                val sp = enqueuedChunks.getOrNull(segmentIndex)?.speaker
                                    ?: com.example.data.model.DuoSpeaker.VOICE_A
                                val hasB = enqueuedChunks.any { it.speaker == com.example.data.model.DuoSpeaker.VOICE_B }
                                val isLast = streamInputCompleteRef.get() && segmentIndex >= enqueuedChunks.lastIndex
                                Triple(sp, hasB, isLast)
                            }
                            val talkingMutual = prefs.duoModeEnabled &&
                                !isFinalSegment &&
                                (activeSpeaker == com.example.data.model.DuoSpeaker.VOICE_B || hasDuoPartner)
                            _voiceState.update { prev ->
                                prev.copy(
                                    duoActiveSpeaker = activeSpeaker,
                                    duoPartnerVisible = prev.duoPartnerVisible || activeSpeaker == com.example.data.model.DuoSpeaker.VOICE_B,
                                    duoTalkingToEachOther = talkingMutual,
                                    correctionStage = if (corrIdx >= 0 && segmentIndex >= corrIdx && hasSuggestionRef.get()) {
                                        CorrectionStage.SHOW_CORRECT
                                    } else {
                                        prev.correctionStage
                                    },
                                )
                            }
                            if (corrIdx >= 0 && segmentIndex >= corrIdx && hasSuggestionRef.get()) {
                                correctionSyncJob?.cancel()
                            }
                        },
                        onFinished = { segCount ->
                            bargeInArmJob?.cancel()
                            correctionSyncJob?.cancel()
                            thinkingTimerJob?.cancel()
                            speechEngine.stopBargeInMonitor()
                            _isSpeakingText.value = false
                            _speakingKey.value = null
                            val now = System.currentTimeMillis()
                            val firstAudio = firstAudioStartedMsRef.get()
                            val firstEnq = firstSentenceEnqueuedMsRef.get()
                            val ttsMs = if (firstAudio != null && firstEnq != null) {
                                (firstAudio - firstEnq).coerceAtLeast(0L)
                            } else null
                            _voiceState.update {
                                it.copy(
                                    lastVoiceMetrics = VoiceTurnMetrics(
                                        route = VoiceTurnRoute.AI_STREAM,
                                        aiFirstTokenMs = aiFirstTokenMsRef.get(),
                                        kokoroFirstAudioMs = ttsMs,
                                        totalLatencyMs = ((firstAudio ?: now) - nudgeStartMs).coerceAtLeast(0L),
                                        segmentCount = segCount,
                                    ),
                                )
                            }
                            schedulePostNudge()
                        },
                        onError = { message ->
                            bargeInArmJob?.cancel()
                            correctionSyncJob?.cancel()
                            thinkingTimerJob?.cancel()
                            speechEngine.stopBargeInMonitor()
                            _voiceState.update { it.copy(errorMessage = message) }
                            showBanner(message)
                            val fallbackChunks = synchronized(enqueuedChunks) { enqueuedChunks.toList() }
                            if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI && fallbackChunks.isNotEmpty()) {
                                speechEngine.releaseMediaMuteNow()
                                val sysSession = ttsClient.openProgressiveSession(
                                    scope = viewModelScope,
                                    languageCode = explanationLang,
                                    voiceMode = TtsVoiceMode.SYSTEM,
                                    kokoroVoiceId = null,
                                    speechSpeed = prefs.effectiveVoiceSpeed(),
                                    onStarted = {
                                        _isSpeakingText.value = true
                                        _voiceState.update {
                                            it.copy(
                                                phase = VoicePhase.SPEAKING,
                                                audioLevel = 0.4f,
                                                thinkingCountdownSec = 0,
                                                thinkingProgress = 0f,
                                                correctionStage = if (hasSuggestionRef.get()) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                                            )
                                        }
                                    },
                                    onFinished = {
                                        _isSpeakingText.value = false
                                        _speakingKey.value = null
                                        schedulePostNudge()
                                    },
                                    onError = {
                                        _isSpeakingText.value = false
                                        _speakingKey.value = null
                                        _voiceState.update {
                                            it.copy(
                                                phase = VoicePhase.IDLE,
                                                audioLevel = 0f,
                                                duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                                duoTalkingToEachOther = false,
                                                thinkingCountdownSec = 0,
                                                thinkingProgress = 0f,
                                            )
                                        }
                                    },
                                )
                                fallbackChunks.forEach {
                                    val segSpeed = if (it.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                                        prefs.resolveDuoPartnerVoiceSpeed()
                                    } else {
                                        prefs.effectiveVoiceSpeed()
                                    }
                                    sysSession.enqueueSegment(it.text, null, it.langCode, segSpeed)
                                }
                                sysSession.markInputComplete()
                            } else {
                                _isSpeakingText.value = false
                                _speakingKey.value = null
                                _voiceState.update {
                                    it.copy(
                                        phase = VoicePhase.IDLE,
                                        audioLevel = 0f,
                                        duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                        duoTalkingToEachOther = false,
                                        thinkingCountdownSec = 0,
                                        thinkingProgress = 0f,
                                    )
                                }
                            }
                        },
                    )
                    activeSession = session

                    val (streamReply, streamedAny) = apiClient.requestTutorReplyStreaming(
                        payload = payload,
                        onFirstToken = {
                            aiFirstTokenMsRef.compareAndSet(null, (System.currentTimeMillis() - nudgeStartMs).coerceAtLeast(0L))
                            _voiceState.update {
                                if (it.phase == VoicePhase.THINKING) {
                                    it.copy(thinkingStageLabel = "Preparando voz…", thinkingProgress = maxOf(it.thinkingProgress, 0.45f))
                                } else it
                            }
                        },
                        onMetadata = { mood, _, suggested ->
                            if (suggested.isNotBlank()) hasSuggestionRef.set(true)
                            if (mood != null) {
                                _voiceState.update { prev ->
                                    if (prev.phase == VoicePhase.THINKING || prev.phase == VoicePhase.SPEAKING) {
                                        prev.copy(mood = mood)
                                    } else {
                                        prev
                                    }
                                }
                            }
                        },
                        onSentence = { section, sentence, suggestedPhrase, wrongPhrase ->
                            firstSentenceEnqueuedMsRef.compareAndSet(null, System.currentTimeMillis())
                            if (section != TutorSpeechSection.ROAST && section != TutorSpeechSection.VOICE_A && section != TutorSpeechSection.VOICE_B) {
                                firstCorrectionChunkIdxRef.compareAndSet(-1, enqueuedChunks.size)
                            }
                            val isPartnerLine = section == TutorSpeechSection.VOICE_B && prefs.duoModeEnabled
                            val lineSpeaker = if (isPartnerLine) {
                                com.example.data.model.DuoSpeaker.VOICE_B
                            } else {
                                com.example.data.model.DuoSpeaker.VOICE_A
                            }
                            if (isPartnerLine) {
                                _voiceState.update { prev ->
                                    if (prev.duoPartnerVisible) prev else prev.copy(duoPartnerVisible = true, duoPartnerMood = FlameMood.ANGRY)
                                }
                            }
                            val lineVoice = if (isPartnerLine) duoPartnerVoice else tutorKokoroVoice
                            val chunks = splitTextByTargetLanguage(
                                rawText = sentence,
                                explanationLang = explanationLang,
                                explanationVoice = lineVoice,
                                targetLang = activeLang.code,
                                targetVoice = targetVoice,
                                extraTargetPhrases = listOf(suggestedPhrase, wrongPhrase, pendingRepeat),
                                speaker = lineSpeaker,
                            )
                            chunks.forEach { chunk ->
                                enqueuedChunks.add(chunk)
                                val segSpeed = if (chunk.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                                    prefs.resolveDuoPartnerVoiceSpeed()
                                } else {
                                    prefs.effectiveVoiceSpeed()
                                }
                                session.enqueueSegment(chunk.text, chunk.voiceId, chunk.langCode, segSpeed)
                            }
                        },
                    )
                    reply = streamReply
                    if (!streamedAny) {
                        val (chunks, corrIdx) = buildSpeechChunks(
                            reply = reply,
                            explanationLang = explanationLang,
                            targetLang = activeLang.code,
                            tutorVoice = tutorKokoroVoice,
                            targetVoice = targetVoice,
                            duoPartnerVoice = if (prefs.duoModeEnabled) duoPartnerVoice else null,
                        )
                        if (corrIdx > 0 && corrIdx < chunks.size) firstCorrectionChunkIdxRef.set(corrIdx)
                        if (chunks.isNotEmpty()) firstSentenceEnqueuedMsRef.compareAndSet(null, System.currentTimeMillis())
                        if (prefs.duoModeEnabled && chunks.any { it.speaker == com.example.data.model.DuoSpeaker.VOICE_B }) {
                            _voiceState.update { it.copy(duoPartnerVisible = true, duoPartnerMood = FlameMood.ANGRY) }
                        }
                        chunks.forEach { chunk ->
                            enqueuedChunks.add(chunk)
                            val segSpeed = if (chunk.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                                prefs.resolveDuoPartnerVoiceSpeed()
                            } else {
                                prefs.effectiveVoiceSpeed()
                            }
                            session.enqueueSegment(chunk.text, chunk.voiceId, chunk.langCode, segSpeed)
                        }
                    }
                    hasSuggestionRef.set(pendingRepeat.isNotEmpty() || reply.suggestedPhrase.isNotBlank())
                    streamInputCompleteRef.set(true)
                    session.markInputComplete()
                } else {
                    reply = apiClient.requestTutorReply(payload)
                }

                recordUsedPersonalityItems(reply.spokenText, prefs.globalPersonality, explanationLang, prefs.adminFilterConfig)
                val nudgeReply = if (pendingRepeat.isNotEmpty()) reply.copy(suggestedPhrase = pendingRepeat) else reply
                _voiceState.update { prev ->
                    applyMoodVitality(prev, nudgeReply.mood).copy(lastReply = nudgeReply)
                }
                if (!shouldStream) {
                    thinkingTimerJob?.cancel()
                    _voiceState.update {
                        it.copy(phase = VoicePhase.IDLE, audioLevel = 0f, thinkingCountdownSec = 0, thinkingProgress = 0f)
                    }
                }
            } catch (e: CancellationException) {
                activeSession?.cancel()
                throw e
            } catch (_: Exception) {
                activeSession?.cancel()
                thinkingTimerJob?.cancel()
                _voiceState.update {
                    it.copy(phase = VoicePhase.IDLE, audioLevel = 0f, thinkingCountdownSec = 0, thinkingProgress = 0f)
                }
            }
        }
    }

    private fun applyMoodVitality(
        prev: VoiceInteractionState,
        newMood: FlameMood,
    ): VoiceInteractionState {
        return when (newMood) {
            FlameMood.HAPPY -> {
                val nextEnergy = (prev.flameEnergy + 0.16f).coerceIn(0.30f, 1.42f)
                prev.copy(
                    mood = newMood,
                    flameEnergy = nextEnergy,
                    fuelLevel = (prev.fuelLevel + 0.14f).coerceIn(0f, 1f),
                    sparkBurstToken = prev.sparkBurstToken + 1,
                    consecutiveWins = prev.consecutiveWins + 1,
                    consecutiveMistakes = 0,
                )
            }
            FlameMood.ANGRY -> {
                val nextMistakes = prev.consecutiveMistakes + 1
                // Cheeky confident roast grows the flame like throwing firewood on a campfire,
                // but if the learner keeps failing repeatedly (3+ in a row) it starts cooling down.
                val delta = if (nextMistakes <= 2) 0.22f else -0.18f
                val nextEnergy = (prev.flameEnergy + delta).coerceIn(0.30f, 1.42f)
                prev.copy(
                    mood = if (nextMistakes >= 4) FlameMood.SAD else newMood,
                    flameEnergy = nextEnergy,
                    fuelLevel = (prev.fuelLevel + if (nextMistakes <= 2) 0.08f else 0.02f).coerceIn(0f, 1f),
                    sparkBurstToken = if (delta > 0f) prev.sparkBurstToken + 1 else prev.sparkBurstToken,
                    consecutiveMistakes = nextMistakes,
                    consecutiveWins = 0,
                )
            }
            FlameMood.DISGUST -> {
                val nextMistakes = prev.consecutiveMistakes + 1
                val delta = if (nextMistakes == 1) 0.06f else -0.18f
                val nextEnergy = (prev.flameEnergy + delta).coerceIn(0.28f, 1.35f)
                prev.copy(
                    mood = newMood,
                    flameEnergy = nextEnergy,
                    fuelLevel = (prev.fuelLevel + 0.03f).coerceIn(0f, 1f),
                    sparkBurstToken = if (delta > 0f) prev.sparkBurstToken + 1 else prev.sparkBurstToken,
                    consecutiveMistakes = nextMistakes,
                    consecutiveWins = 0,
                )
            }
            FlameMood.SAD -> {
                val nextEnergy = (prev.flameEnergy - 0.20f).coerceIn(0.28f, 1.35f)
                prev.copy(
                    mood = newMood,
                    flameEnergy = nextEnergy,
                    consecutiveMistakes = prev.consecutiveMistakes + 1,
                    consecutiveWins = 0,
                )
            }
            FlameMood.CURIOUS -> prev.copy(
                mood = newMood,
                flameEnergy = (prev.flameEnergy + 0.06f).coerceIn(0.35f, 1.40f),
                fuelLevel = (prev.fuelLevel + 0.05f).coerceIn(0f, 1f),
            )
            FlameMood.CUTE -> prev.copy(
                mood = newMood,
                flameEnergy = (prev.flameEnergy + 0.08f).coerceIn(0.35f, 1.38f),
                fuelLevel = (prev.fuelLevel + 0.06f).coerceIn(0f, 1f),
                sparkBurstToken = prev.sparkBurstToken + 1,
            )
            FlameMood.NEUTRAL -> prev.copy(
                mood = newMood,
                flameEnergy = (prev.flameEnergy * 0.9f + 0.85f * 0.1f).coerceIn(0.35f, 1.35f),
            )
        }
    }

    private data class SpeechChunk(
        val text: String,
        val langCode: String,
        val voiceId: String?,
        val speaker: com.example.data.model.DuoSpeaker = com.example.data.model.DuoSpeaker.VOICE_A,
    )

    private fun baseLanguage(code: String): String =
        code.trim().substringBefore('-').substringBefore('_').lowercase()

    private fun splitTextByTargetLanguage(
        rawText: String,
        explanationLang: String,
        explanationVoice: String?,
        targetLang: String,
        targetVoice: String?,
        extraTargetPhrases: List<String>,
        speaker: com.example.data.model.DuoSpeaker = com.example.data.model.DuoSpeaker.VOICE_A,
    ): List<SpeechChunk> {
        val text = rawText.trim()
        if (text.isEmpty()) return emptyList()
        if (baseLanguage(targetLang) == baseLanguage(explanationLang)) {
            return listOf(SpeechChunk(text, explanationLang, explanationVoice, speaker))
        }

        // Identify non-overlapping ranges that belong to the target study language:
        // 1) Quoted expressions ("..." / “...”) produced per system prompt rule
        // 2) Exact occurrences of suggestedPhrase / wrongPhrase even if unquoted
        val ranges = mutableListOf<IntRange>()
        val quoteRegex = Regex("[\"“]([^\"”]{2,140})[\"”]")
        quoteRegex.findAll(text).forEach { match ->
            val inner = match.groupValues[1]
            if (inner.count { it.isLetter() } >= 2) {
                ranges.add(match.range)
            }
        }

        val candidates = extraTargetPhrases
            .map { it.trim().trim('"', '“', '”', '.', ',', '!', '?') }
            .filter { it.length >= 2 && it.count { ch -> ch.isLetter() } >= 2 }
            .distinctBy { it.lowercase() }
            .sortedByDescending { it.length }

        candidates.forEach { phrase ->
            val phraseRegex = Regex("(?<!\\p{L})${Regex.escape(phrase)}(?!\\p{L})", RegexOption.IGNORE_CASE)
            phraseRegex.findAll(text).forEach { match ->
                val overlaps = ranges.any { existing ->
                    match.range.first <= existing.last && match.range.last >= existing.first
                }
                if (!overlaps) {
                    ranges.add(match.range)
                }
            }
        }

        if (ranges.isEmpty()) {
            return listOf(SpeechChunk(text, explanationLang, explanationVoice, speaker))
        }

        val sortedRanges = ranges.sortedBy { it.first }
        val rawChunks = mutableListOf<SpeechChunk>()
        var cursor = 0
        for (range in sortedRanges) {
            if (range.first > cursor) {
                val before = text.substring(cursor, range.first).trim()
                if (before.any { it.isLetterOrDigit() }) {
                    rawChunks.add(SpeechChunk(before, explanationLang, explanationVoice, speaker))
                }
            }
            val targetSlice = text.substring(range.first, range.last + 1)
                .trim('"', '“', '”', ' ')
            if (targetSlice.any { it.isLetterOrDigit() }) {
                rawChunks.add(SpeechChunk(targetSlice, targetLang, targetVoice, speaker))
            }
            cursor = range.last + 1
        }
        if (cursor < text.length) {
            val after = text.substring(cursor).trim()
            if (after.any { it.isLetterOrDigit() }) {
                rawChunks.add(SpeechChunk(after, explanationLang, explanationVoice, speaker))
            }
        }

        // Merge consecutive chunks using the same (langCode, voiceId, speaker) to minimize TTS round-trips
        val merged = mutableListOf<SpeechChunk>()
        for (chunk in rawChunks) {
            val last = merged.lastOrNull()
            if (last != null && last.langCode == chunk.langCode && last.voiceId == chunk.voiceId && last.speaker == chunk.speaker) {
                merged[merged.lastIndex] = last.copy(text = "${last.text} ${chunk.text}")
            } else {
                merged.add(chunk)
            }
        }
        return merged
    }

    private fun buildSpeechChunks(
        reply: TutorReply,
        explanationLang: String,
        targetLang: String,
        tutorVoice: String?,
        targetVoice: String?,
        duoPartnerVoice: String? = null,
    ): Pair<List<SpeechChunk>, Int> {
        val extraTargets = listOf(reply.suggestedPhrase, reply.wrongPhrase)
        if (duoPartnerVoice != null && reply.duoTurns.isNotEmpty()) {
            val duoChunks = reply.duoTurns.flatMap { turn ->
                val sp = if (turn.isPartner) com.example.data.model.DuoSpeaker.VOICE_B else com.example.data.model.DuoSpeaker.VOICE_A
                val voice = if (turn.isPartner) duoPartnerVoice else tutorVoice
                splitTextByTargetLanguage(
                    rawText = turn.text,
                    explanationLang = explanationLang,
                    explanationVoice = voice,
                    targetLang = targetLang,
                    targetVoice = targetVoice,
                    extraTargetPhrases = extraTargets,
                    speaker = sp,
                )
            }
            if (duoChunks.isNotEmpty()) {
                return duoChunks to 0
            }
        }
        val reactionChunks = splitTextByTargetLanguage(
            rawText = reply.roast,
            explanationLang = explanationLang,
            explanationVoice = tutorVoice,
            targetLang = targetLang,
            targetVoice = targetVoice,
            extraTargetPhrases = extraTargets,
        )
        val teachingText = listOf(reply.correction.trim(), reply.nextChallenge.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        val teachingChunks = splitTextByTargetLanguage(
            rawText = teachingText,
            explanationLang = explanationLang,
            explanationVoice = tutorVoice,
            targetLang = targetLang,
            targetVoice = targetVoice,
            extraTargetPhrases = extraTargets,
        )
        val combined = reactionChunks + teachingChunks
        if (combined.isNotEmpty()) {
            return combined to reactionChunks.size
        }
        val fallback = splitTextByTargetLanguage(
            rawText = reply.spokenText,
            explanationLang = explanationLang,
            explanationVoice = tutorVoice,
            targetLang = targetLang,
            targetVoice = targetVoice,
            extraTargetPhrases = extraTargets,
        )
        return fallback to 0
    }

    private fun speakTutorReply(reply: TutorReply, languageCode: String, isLiveTurn: Boolean) {
        val prefs = preferences.value
        val explanationLang = prefs.effectiveExplanationLanguageCode()
        val targetVoice = resolvedKokoroVoiceFor(languageCode)
        val tutorKokoroVoice = resolvedTutorExplanationVoice() ?: targetVoice
        val duoPartnerVoice = if (prefs.duoModeEnabled) resolvedDuoPartnerVoice() else null
        val (chunks, correctionStartChunkIdx) = buildSpeechChunks(
            reply = reply,
            explanationLang = explanationLang,
            targetLang = languageCode,
            tutorVoice = tutorKokoroVoice,
            targetVoice = targetVoice,
            duoPartnerVoice = duoPartnerVoice,
        )
        if (prefs.duoModeEnabled && chunks.any { it.speaker == com.example.data.model.DuoSpeaker.VOICE_B }) {
            _voiceState.update { it.copy(duoPartnerVisible = true, duoPartnerMood = FlameMood.ANGRY) }
        }
        val segments = chunks.map { it.text }
        val segmentVoices = chunks.map { it.voiceId }
        val segmentLanguages = chunks.map { it.langCode }
        val hasReactionFirst = correctionStartChunkIdx > 0 && correctionStartChunkIdx < chunks.size
        val hasSuggestion = reply.suggestedPhrase.isNotBlank()
        val hasWrong = reply.wrongPhrase.isNotBlank()

        speechEngine.releaseMediaMuteNow()

        fun schedulePostSpeechOrIdle() {
            if (isLiveTurn &&
                conversationSessionActive &&
                isAppForeground &&
                _currentRoute.value == AppRoute.SPEAK &&
                (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled)
            ) {
                restartListenJob?.cancel()
                restartListenJob = viewModelScope.launch {
                    delay(280L)
                    if (isAppForeground &&
                        _currentRoute.value == AppRoute.SPEAK &&
                        conversationSessionActive &&
                        (preferences.value.conversationModeEnabled || preferences.value.alwaysOpenMicEnabled)
                    ) {
                        reopenAfterTts = true
                        startListeningInternal()
                    }
                }
            } else {
                _voiceState.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        audioLevel = 0f,
                        duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                        duoTalkingToEachOther = false,
                        thinkingCountdownSec = 0,
                        thinkingProgress = 0f,
                        correctionStage = if (hasSuggestion) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                    )
                }
            }
        }

        val session = ttsClient.openProgressiveSession(
            scope = viewModelScope,
            languageCode = explanationLang,
            voiceMode = prefs.ttsVoiceMode,
            kokoroVoiceId = tutorKokoroVoice,
            speechSpeed = prefs.effectiveVoiceSpeed(),
            onStarted = {
                thinkingTimerJob?.cancel()
                _isSpeakingText.value = true
                _voiceState.update {
                    it.copy(
                        phase = VoicePhase.SPEAKING,
                        audioLevel = 0.45f,
                        thinkingCountdownSec = 0,
                        thinkingProgress = 0f,
                        correctionStage = when {
                            hasWrong && hasSuggestion -> CorrectionStage.SHOW_WRONG
                            hasSuggestion && !hasReactionFirst -> CorrectionStage.SHOW_CORRECT
                            else -> CorrectionStage.HIDDEN
                        },
                    )
                }
                // Arm barge-in only AFTER audio actually starts playing, with a short grace window,
                // so AudioRecord never collides with MediaPlayer preparation or routes media silently.
                if (isLiveTurn && conversationSessionActive && isAppForeground && _currentRoute.value == AppRoute.SPEAK) {
                    bargeInArmJob?.cancel()
                    bargeInArmJob = viewModelScope.launch {
                        delay(650L)
                        if (isAppForeground &&
                            _currentRoute.value == AppRoute.SPEAK &&
                            conversationSessionActive &&
                            _voiceState.value.phase == VoicePhase.SPEAKING
                        ) {
                            speechEngine.startBargeInMonitor(
                                onBargeIn = { interruptAndListen() },
                                onLevel = { level ->
                                    _voiceState.update { it.copy(audioLevel = maxOf(0.2f, level)) }
                                },
                            )
                        }
                    }
                }
                // If there is no separate reaction segment, fall back to a smooth timer inside segment 0
                correctionSyncJob?.cancel()
                if (!hasReactionFirst && hasWrong && hasSuggestion) {
                    val wrongIntroMs = (segments.firstOrNull().orEmpty().length * 26L).coerceIn(1150L, 2600L)
                    correctionSyncJob = viewModelScope.launch {
                        delay(wrongIntroMs)
                        if (_voiceState.value.phase == VoicePhase.SPEAKING) {
                            _voiceState.update { it.copy(correctionStage = CorrectionStage.SHOW_CORRECT) }
                        }
                    }
                }
            },
            onSegmentStarted = { segmentIndex ->
                val activeSpeaker = chunks.getOrNull(segmentIndex)?.speaker ?: com.example.data.model.DuoSpeaker.VOICE_A
                val hasDuoPair = prefs.duoModeEnabled && chunks.any { it.speaker == com.example.data.model.DuoSpeaker.VOICE_B }
                val talkingMutual = hasDuoPair && segmentIndex < chunks.lastIndex
                _voiceState.update { prev ->
                    prev.copy(
                        duoActiveSpeaker = activeSpeaker,
                        duoPartnerVisible = prev.duoPartnerVisible || activeSpeaker == com.example.data.model.DuoSpeaker.VOICE_B,
                        duoTalkingToEachOther = talkingMutual,
                        correctionStage = if (hasReactionFirst && segmentIndex >= correctionStartChunkIdx && hasSuggestion) {
                            CorrectionStage.SHOW_CORRECT
                        } else {
                            prev.correctionStage
                        },
                    )
                }
                // Switch from wrong/hidden to SHOW_CORRECT precisely when didactic correction chunks begin
                if (hasReactionFirst && segmentIndex >= correctionStartChunkIdx && hasSuggestion) {
                    correctionSyncJob?.cancel()
                }
            },
            onFinished = {
                bargeInArmJob?.cancel()
                correctionSyncJob?.cancel()
                thinkingTimerJob?.cancel()
                speechEngine.stopBargeInMonitor()
                _isSpeakingText.value = false
                _speakingKey.value = null
                schedulePostSpeechOrIdle()
            },
            onError = { message ->
                bargeInArmJob?.cancel()
                correctionSyncJob?.cancel()
                thinkingTimerJob?.cancel()
                speechEngine.stopBargeInMonitor()
                _voiceState.update { it.copy(errorMessage = message) }
                showBanner(message)
                // Fall back once to System TTS so the user actually hears the reply instead of silence
                if (prefs.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI && segments.isNotEmpty()) {
                    speechEngine.releaseMediaMuteNow()
                    val sysSession = ttsClient.openProgressiveSession(
                        scope = viewModelScope,
                        languageCode = explanationLang,
                        voiceMode = TtsVoiceMode.SYSTEM,
                        kokoroVoiceId = null,
                        speechSpeed = prefs.effectiveVoiceSpeed(),
                        onStarted = {
                            _isSpeakingText.value = true
                            _voiceState.update {
                                it.copy(
                                    phase = VoicePhase.SPEAKING,
                                    audioLevel = 0.4f,
                                    thinkingCountdownSec = 0,
                                    thinkingProgress = 0f,
                                    correctionStage = if (hasSuggestion) CorrectionStage.SHOW_CORRECT else CorrectionStage.HIDDEN,
                                )
                            }
                        },
                        onFinished = {
                            _isSpeakingText.value = false
                            _speakingKey.value = null
                            schedulePostSpeechOrIdle()
                        },
                        onError = {
                            _isSpeakingText.value = false
                            _speakingKey.value = null
                            _voiceState.update {
                                it.copy(
                                    phase = VoicePhase.IDLE,
                                    audioLevel = 0f,
                                    duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                                    duoTalkingToEachOther = false,
                                    thinkingCountdownSec = 0,
                                    thinkingProgress = 0f,
                                )
                            }
                        },
                    )
                    chunks.forEach {
                        val segSpeed = if (it.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                            prefs.resolveDuoPartnerVoiceSpeed()
                        } else {
                            prefs.effectiveVoiceSpeed()
                        }
                        sysSession.enqueueSegment(it.text, null, it.langCode, segSpeed)
                    }
                    sysSession.markInputComplete()
                } else {
                    _isSpeakingText.value = false
                    _speakingKey.value = null
                    _voiceState.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            audioLevel = 0f,
                            duoActiveSpeaker = com.example.data.model.DuoSpeaker.NONE,
                            duoTalkingToEachOther = false,
                            thinkingCountdownSec = 0,
                            thinkingProgress = 0f,
                        )
                    }
                }
            },
        )
        chunks.forEach { chunk ->
            val segSpeed = if (chunk.speaker == com.example.data.model.DuoSpeaker.VOICE_B) {
                prefs.resolveDuoPartnerVoiceSpeed()
            } else {
                prefs.effectiveVoiceSpeed()
            }
            session.enqueueSegment(chunk.text, chunk.voiceId, chunk.langCode, segSpeed)
        }
        session.markInputComplete()
    }

    private fun sendRosterSilenceBanter(
        activeSpecs: List<com.example.data.model.TutorCharacterSpec>,
        prefs: com.example.data.model.UserPreferences,
    ) {
        val seed = banterRotationSeed++
        val explanationLang = prefs.effectiveExplanationLanguageCode()
        pendingVoiceSubmitJob?.cancel()
        pendingVoiceSubmitJob = viewModelScope.launch {
            val turns = apiClient.generateRosterSilenceBanter(
                activeCharacters = activeSpecs,
                recentLines = recentBanterLines.toList(),
                userName = prefs.userName,
                userGender = prefs.userGender,
                rotationSeed = seed,
            )
            if (turns.isEmpty()) return@launch
            turns.forEach { t ->
                recentBanterLines.add("[${t.speakerName}] ${t.text}")
            }
            while (recentBanterLines.size > 16) recentBanterLines.removeAt(0)

            // Assign a distinct Kokoro voice per character in scene
            val availableVoices = _kokoroVoices.value
            val usedVoices = mutableSetOf<String>()
            val voiceByCharacterId = mutableMapOf<String, String>()
            for (spec in activeSpecs) {
                val chosen = com.example.data.model.CharacterRoster.resolveVoiceId(spec, availableVoices, usedVoices)
                voiceByCharacterId[spec.id] = chosen
                usedVoices.add(chosen.lowercase())
            }

            speechEngine.releaseMediaMuteNow()
            val firstTurn = turns.first()
            _voiceState.update {
                it.copy(
                    phase = VoicePhase.SPEAKING,
                    duoTalkingToEachOther = true,
                    activeCharacterSpeakerId = firstTurn.characterId,
                    lastBanterLine = "${firstTurn.speakerName}: ${firstTurn.text}",
                    audioLevel = 0.45f,
                )
            }
            val session = ttsClient.openProgressiveSession(
                scope = viewModelScope,
                languageCode = explanationLang,
                voiceMode = prefs.ttsVoiceMode,
                kokoroVoiceId = voiceByCharacterId[firstTurn.characterId],
                speechSpeed = prefs.effectiveVoiceSpeed(),
                onStarted = {
                    _isSpeakingText.value = true
                },
                onSegmentStarted = { segmentIndex ->
                    val turn = turns.getOrNull(segmentIndex) ?: return@openProgressiveSession
                    _voiceState.update { prev ->
                        prev.copy(
                            phase = VoicePhase.SPEAKING,
                            duoTalkingToEachOther = true,
                            activeCharacterSpeakerId = turn.characterId,
                            lastBanterLine = "${turn.speakerName}: ${turn.text}",
                            audioLevel = 0.55f,
                        )
                    }
                },
                onFinished = {
                    _isSpeakingText.value = false
                    _voiceState.update { prev ->
                        prev.copy(
                            phase = VoicePhase.IDLE,
                            duoTalkingToEachOther = false,
                            activeCharacterSpeakerId = "",
                            lastBanterLine = "",
                            audioLevel = 0f,
                        )
                    }
                },
                onError = {
                    _isSpeakingText.value = false
                    _voiceState.update { prev ->
                        prev.copy(
                            phase = VoicePhase.IDLE,
                            duoTalkingToEachOther = false,
                            activeCharacterSpeakerId = "",
                            lastBanterLine = "",
                            audioLevel = 0f,
                        )
                    }
                },
            )
            val primaryCharId = activeSpecs.firstOrNull()?.id
            turns.forEach { turn ->
                val segSpeed = if (turn.characterId == primaryCharId) {
                    prefs.effectiveVoiceSpeed()
                } else {
                    prefs.resolveDuoPartnerVoiceSpeed()
                }
                session.enqueueSegment(
                    rawText = turn.text,
                    voiceId = voiceByCharacterId[turn.characterId],
                    languageCode = explanationLang,
                    speed = segSpeed,
                )
            }
            session.markInputComplete()
        }
    }

    fun replayLastReply() {
        val reply = _voiceState.value.lastReply ?: return
        speakTutorReply(reply, activeLanguage.value.code, isLiveTurn = false)
    }

    fun speakText(text: String, key: String, languageCode: String = activeLanguage.value.code) {
        if (text.isBlank()) return
        if (_speakingKey.value == key && _isSpeakingText.value) {
            stopSpeaking()
            return
        }
        val prefs = preferences.value
        _speakingKey.value = key
        ttsClient.speak(
            scope = viewModelScope,
            text = text,
            languageCode = languageCode,
            voiceMode = prefs.ttsVoiceMode,
            kokoroVoiceId = resolvedKokoroVoiceFor(languageCode),
            speechSpeed = prefs.effectiveVoiceSpeed(),
            onStarted = { _isSpeakingText.value = true },
            onFinished = {
                _isSpeakingText.value = false
                _speakingKey.value = null
            },
            onError = { message ->
                _isSpeakingText.value = false
                _speakingKey.value = null
                showBanner(message)
            },
        )
    }

    fun stopSpeaking() {
        ttsClient.stopAll()
        _isSpeakingText.value = false
        _speakingKey.value = null
        if (_voiceState.value.phase == VoicePhase.SPEAKING) {
            _voiceState.update { it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) }
        }
    }

    fun launchSituation(situation: StudySituation) {
        val activeLang = activeLanguage.value
        voiceConversationId = null
        _voiceState.update {
            it.copy(
                activeSituation = situation,
                activeGrammarContext = null,
                lastReply = null,
                lastUserUtterance = "",
                errorMessage = null,
            )
        }
        viewModelScope.launch { repository.recordSituationStart(activeLang.code, situation) }
        _currentRoute.value = AppRoute.SPEAK
    }

    fun clearSituation() {
        voiceConversationId = null
        _voiceState.update { it.copy(activeSituation = null) }
    }

    fun launchGrammarVoiceContinuation(ctx: ActiveGrammarVoiceContext) {
        voiceConversationId = null
        _voiceState.update {
            it.copy(
                activeGrammarContext = ctx,
                activeSituation = null,
                lastReply = null,
                lastUserUtterance = "",
                errorMessage = null,
            )
        }
        _currentRoute.value = AppRoute.SPEAK
    }

    fun clearGrammarContext() {
        voiceConversationId = null
        _voiceState.update { it.copy(activeGrammarContext = null) }
    }

    // --- Chat ---

    fun selectChat(id: Long?) {
        _selectedChatId.value = id
    }

    fun createNewChat() {
        viewModelScope.launch {
            val id = repository.createNewChat(activeLanguage.value.code)
            _selectedChatId.value = id
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_selectedChatId.value == id) _selectedChatId.value = null
        }
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isChatSending.value) return
        _isChatSending.value = true
        val activeLang = activeLanguage.value
        val prefs = preferences.value
        val target = getTargetLanguage(activeLang.code)
        val convId = _selectedChatId.value

        viewModelScope.launch {
            try {
                val (recent, recentMemories, savedExpressions) = coroutineScope {
                    val recentDeferred = async {
                        convId?.let { repository.getRecentMessages(it, 8) }.orEmpty()
                            .map { ChatHistoryTurn(it.role, it.content) }
                    }
                    val memoriesDeferred = async {
                        repository.getRecentMemories(10)
                            .map { MemoryNote(it.category, it.content) }
                    }
                    val expressionsDeferred = async {
                        repository.getExpressionMemories(activeLang.code, 8)
                    }
                    Triple(recentDeferred.await(), memoriesDeferred.await(), expressionsDeferred.await())
                }
                val currentPendingRepeat = chatPendingRepeatPhrase.trim()
                val currentRepeatAttempts = chatRepeatAttempts
                val matchedRepeat = currentPendingRepeat.isNotEmpty() &&
                    ChispaApiClient.isRepeatAttemptMatched(text, currentPendingRepeat)
                val reachedLimit = currentPendingRepeat.isNotEmpty() &&
                    !matchedRepeat &&
                    (currentRepeatAttempts + 1) >= MAX_REPEAT_ATTEMPTS

                val explanationLang = prefs.effectiveExplanationLanguageCode()
                val rawReply = apiClient.requestTutorReply(
                    TutorRequestPayload(
                        userText = text,
                        targetLanguageCode = target.code,
                        targetLanguageName = target.nameEn,
                        nativeLanguageCode = prefs.nativeLanguage,
                        nativeLanguageName = getNativeLanguageName(prefs.nativeLanguage),
                        explanationLanguageCode = explanationLang,
                        explanationLanguageName = getNativeLanguageName(explanationLang),
                        cefrLevel = activeLang.cefrLevel,
                        roastIntensity = prefs.roastIntensity,
                        heavySwearModeEnabled = prefs.heavySwearModeEnabled,
                        heavySwearLevel = prefs.heavySwearLevel,
                        conversationMode = false,
                        recentHistory = recent,
                        memories = recentMemories,
                        savedExpressions = savedExpressions,
                        globalPersonality = prefs.globalPersonality,
                        adminFilterConfig = prefs.adminFilterConfig,
                        consecutiveMistakes = chatConsecutiveMistakes,
                        recentlyUsedPersonalityItems = recentlyUsedPersonalityItems.toList(),
                        pendingRepeatPhrase = if (matchedRepeat || reachedLimit) "" else currentPendingRepeat,
                        repeatAttemptCount = if (matchedRepeat || reachedLimit) 0 else currentRepeatAttempts,
                        userMatchedRepeat = matchedRepeat,
                        justCompletedRepeatPhrase = if (matchedRepeat) currentPendingRepeat else "",
                        repeatLimitReached = reachedLimit,
                        failedRepeatPhrase = if (reachedLimit) currentPendingRepeat else "",
                    ),
                )
                val reply = when {
                    currentPendingRepeat.isNotEmpty() && matchedRepeat -> {
                        chatPendingRepeatPhrase = ""
                        chatRepeatAttempts = 0
                        rawReply.copy(mood = FlameMood.HAPPY, suggestedPhrase = "", wrongPhrase = "")
                    }
                    reachedLimit -> {
                        chatPendingRepeatPhrase = ""
                        chatRepeatAttempts = 0
                        rawReply.copy(suggestedPhrase = "", wrongPhrase = "")
                    }
                    currentPendingRepeat.isNotEmpty() -> {
                        chatPendingRepeatPhrase = currentPendingRepeat
                        chatRepeatAttempts = currentRepeatAttempts + 1
                        rawReply.copy(
                            suggestedPhrase = currentPendingRepeat,
                            mood = if (chatRepeatAttempts >= 2 && rawReply.mood == FlameMood.HAPPY) FlameMood.SAD else if (rawReply.mood == FlameMood.HAPPY) FlameMood.ANGRY else rawReply.mood,
                        )
                    }
                    rawReply.suggestedPhrase.isNotBlank() -> {
                        chatPendingRepeatPhrase = rawReply.suggestedPhrase.trim()
                        chatRepeatAttempts = 0
                        rawReply
                    }
                    else -> {
                        chatPendingRepeatPhrase = ""
                        chatRepeatAttempts = 0
                        rawReply
                    }
                }
                chatConsecutiveMistakes = when (reply.mood) {
                    FlameMood.HAPPY, FlameMood.CUTE -> 0
                    FlameMood.ANGRY, FlameMood.DISGUST, FlameMood.SAD -> chatConsecutiveMistakes + 1
                    FlameMood.NEUTRAL, FlameMood.CURIOUS -> chatConsecutiveMistakes
                }
                recordUsedPersonalityItems(reply.spokenText, prefs.globalPersonality, explanationLang, prefs.adminFilterConfig)

                val savedId = repository.persistTutorTurn(
                    conversationId = convId,
                    languageCode = activeLang.code,
                    userText = text,
                    source = "chat",
                    situation = null,
                    grammarContext = null,
                    reply = reply,
                )
                _selectedChatId.value = savedId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showBanner("Erro ao enviar mensagem: ${e.message ?: "tente novamente."}")
            } finally {
                _isChatSending.value = false
            }
        }
    }

    // --- Study & Placement ---

    fun toggleLessonCompleted(lesson: StudyLessonEntity) {
        viewModelScope.launch { repository.toggleLessonCompleted(lesson) }
    }

    fun completePlacementTest(answers: Map<String, String>) {
        viewModelScope.launch {
            val level = repository.completePlacementTest(activeLanguage.value.code, answers)
            showBanner("Nível atualizado para ${level.code} · Plano reconstruído.")
        }
    }

    // --- Flashcards ---

    fun reviewCard(card: FlashcardEntity, quality: Int) {
        viewModelScope.launch { repository.reviewCard(card, quality) }
    }

    fun addFlashcard(word: String, definition: String, translation: String, exampleSentence: String) {
        viewModelScope.launch {
            repository.addFlashcard(activeLanguage.value.code, word, definition, translation, exampleSentence)
            showBanner("Flashcard salvo no baralho.")
        }
    }

    fun saveCorrectionToFlashcards(correction: String, example: String) {
        val word = correction.trim().take(48)
        if (word.isEmpty()) return
        addFlashcard(
            word = word,
            definition = correction.trim(),
            translation = "Salvo do tutor",
            exampleSentence = example.trim(),
        )
    }

    fun generateFlashcards(topic: String, count: Int, onDone: (Boolean) -> Unit) {
        val activeLang = activeLanguage.value
        val prefs = preferences.value
        val target = getTargetLanguage(activeLang.code)
        viewModelScope.launch {
            val res = apiClient.generateFlashcards(
                topic = topic,
                count = count,
                targetLanguageCode = target.code,
                targetLanguageName = target.nameEn,
                nativeLanguageCode = prefs.nativeLanguage,
                nativeLanguageName = getNativeLanguageName(prefs.nativeLanguage),
                cefrLevel = activeLang.cefrLevel,
            )
            repository.addGeneratedFlashcards(activeLang.code, res.cards, res.isPlaceholder)
            showBanner(
                if (res.isPlaceholder) {
                    "${res.cards.size} cards de exemplo adicionados (configure QWEN_API_KEY para geração ao vivo)."
                } else {
                    "${res.cards.size} cards gerados por IA e adicionados."
                },
            )
            onDone(res.isPlaceholder)
        }
    }

    fun toggleCardSuspended(card: FlashcardEntity) {
        viewModelScope.launch { repository.toggleCardSuspended(card) }
    }

    fun deleteCard(id: Long) {
        viewModelScope.launch { repository.deleteCard(id) }
    }

    // --- Games ---

    fun recordGameCompletion(
        gameType: GameType,
        mode: GameMode,
        score: Int,
        maxScore: Int,
        onAwarded: (Int) -> Unit = {},
    ) {
        viewModelScope.launch {
            val awarded = repository.recordGameCompletion(activeLanguage.value.code, gameType, mode, score, maxScore)
            onAwarded(awarded)
            showBanner(if (awarded > 0) "+$awarded XP conquistados!" else "Limite diário de 45 XP em jogos atingido hoje (UTC).")
        }
    }

    // --- Grammar & Phrasebook ---

    fun recordGrammarPractice(topicSlug: String, topicTitle: String, level: CefrLevel, score: Int, total: Int) {
        viewModelScope.launch {
            repository.recordGrammarPractice(activeLanguage.value.code, topicSlug, topicTitle, level, score, total)
        }
    }

    fun addPhrasebookEntry(phrase: String, translation: String, category: String, note: String) {
        viewModelScope.launch {
            repository.addPhrasebookEntry(activeLanguage.value.code, phrase, translation, category, note)
            showBanner("Frase salva no livro de expressões.")
        }
    }

    fun deletePhrasebookEntry(id: Long) {
        viewModelScope.launch { repository.deletePhrasebookEntry(id) }
    }

    // --- Global Memories ---

    fun addMemory(content: String, category: MemoryCategory) {
        viewModelScope.launch { repository.addMemory(activeLanguage.value.code, content, category) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    // --- Optional Supabase Auth & Sync ---

    fun clearAuthMessages() {
        _authError.value = null
        _authInfo.value = null
    }

    fun signIn(email: String, password: String, onSuccess: () -> Unit) {
        if (email.isBlank() || password.length < 6) {
            _authError.value = "Informe um e-mail válido e senha com pelo menos 6 caracteres."
            return
        }
        _isAuthBusy.value = true
        clearAuthMessages()
        viewModelScope.launch {
            supabaseClient.signIn(email, password)
                .onSuccess { session ->
                    supabaseAccessToken = session.accessToken
                    recentlyUsedPersonalityItems.clear()
                    chatConsecutiveMistakes = 0
                    chatPendingRepeatPhrase = ""
                    chatRepeatAttempts = 0
                    repository.preferencesStore.saveSupabaseSession(session.accessToken, session.userId, session.email)
                    _authState.value = AuthUiState.SignedIn(AuthUser(session.userId, session.email))
                    _authInfo.value = "Conectado com sucesso!"
                    viewModelScope.launch {
                        syncGlobalPersonality(session.accessToken, session.userId)
                    }
                    onSuccess()
                }
                .onFailure { _authError.value = it.message ?: "Não foi possível entrar." }
            _isAuthBusy.value = false
        }
    }

    fun signUp(email: String, password: String, onSuccess: () -> Unit) {
        if (email.isBlank() || password.length < 6) {
            _authError.value = "Informe um e-mail válido e senha com pelo menos 6 caracteres."
            return
        }
        _isAuthBusy.value = true
        clearAuthMessages()
        viewModelScope.launch {
            supabaseClient.signUp(email, password)
                .onSuccess { session ->
                    if (session != null) {
                        supabaseAccessToken = session.accessToken
                        recentlyUsedPersonalityItems.clear()
                        chatConsecutiveMistakes = 0
                        chatPendingRepeatPhrase = ""
                        chatRepeatAttempts = 0
                        repository.preferencesStore.saveSupabaseSession(session.accessToken, session.userId, session.email)
                        _authState.value = AuthUiState.SignedIn(AuthUser(session.userId, session.email))
                        _authInfo.value = "Conta criada e conectada!"
                        viewModelScope.launch {
                            syncGlobalPersonality(session.accessToken, session.userId)
                        }
                        onSuccess()
                    } else {
                        _authInfo.value = "Conta criada! Verifique seu e-mail para confirmar antes de entrar."
                    }
                }
                .onFailure { _authError.value = it.message ?: "Não foi possível criar a conta." }
            _isAuthBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            supabaseAccessToken?.let { supabaseClient.signOut(it) }
            supabaseAccessToken = null
            recentlyUsedPersonalityItems.clear()
            chatConsecutiveMistakes = 0
            chatPendingRepeatPhrase = ""
            chatRepeatAttempts = 0
            repository.preferencesStore.clearSupabaseSession()
            _authState.value = if (supabaseClient.isConfigured()) AuthUiState.SignedOut else AuthUiState.NotConfigured
            showBanner("Você saiu da conta Supabase. Modo offline ativo.")
        }
    }

    private suspend fun syncGlobalPersonality(token: String, userId: String): String {
        val local = repository.preferencesStore.getGlobalPersonalityForUser(userId)
        val pullResult = supabaseClient.pullTutorPersonality(token, userId)
        if (pullResult.isFailure) {
            val msg = pullResult.exceptionOrNull()?.message ?: "tabela ainda não criada"
            return "personalidade local mantida ($msg)"
        }
        val remote = pullResult.getOrNull()
        return when {
            remote != null && remote.updatedAt > local.updatedAt -> {
                repository.preferencesStore.replaceGlobalPersonalityForUser(userId, remote)
                "personalidade baixada da nuvem"
            }
            local.hasAnyCustomization() && local.updatedAt > (remote?.updatedAt ?: 0L) -> {
                val pushRes = supabaseClient.pushTutorPersonality(token, userId, local)
                if (pushRes.isSuccess) "personalidade enviada" else "falha ao enviar personalidade"
            }
            local.updatedAt > (remote?.updatedAt ?: 0L) && remote != null -> {
                val pushRes = supabaseClient.pushTutorPersonality(token, userId, local)
                if (pushRes.isSuccess) "personalidade enviada" else "falha ao enviar personalidade"
            }
            else -> "personalidade em dia"
        }
    }

    fun syncWithCloud() {
        val currentAuth = _authState.value
        val token = supabaseAccessToken
        if (currentAuth !is AuthUiState.SignedIn || token.isNullOrBlank()) {
            showBanner("Entre com sua conta Supabase para sincronizar.")
            return
        }
        _isSyncing.value = true
        viewModelScope.launch {
            try {
                val payload = repository.getSyncSnapshot(activeLanguage.value.code)
                val personalityStatus = syncGlobalPersonality(token, currentAuth.user.id)
                supabaseClient.syncTables(
                    accessToken = token,
                    userId = currentAuth.user.id,
                    languages = payload.languages,
                    memories = payload.memories,
                    gameSessions = payload.gameSessions,
                    grammarTopics = payload.grammarTopics,
                    phrasebookEntries = payload.phrasebookEntries,
                    situationHistory = payload.situationHistory,
                ).onSuccess { (pushed, pulled) ->
                    showBanner("Sincronização concluída: $pushed enviados, $pulled idiomas · $personalityStatus.")
                }.onFailure { err ->
                    showBanner("Falha ao sincronizar: ${err.message ?: "verifique as tabelas e a conexão."} · $personalityStatus.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showBanner("Falha ao sincronizar: ${e.message ?: "erro inesperado."}")
            } finally {
                _isSyncing.value = false
            }
        }
    }

    override fun onCleared() {
        lessonTimerJob?.cancel()
        rewardToastClearJob?.cancel()
        lessonAudioFeedback.stopAmbientMusic()
        apiClient.stopKeepAlive(owner = "foguinho")
        ttsClient.stopKeepAlive()
        endConversationLoop()
        readerController.release()
        super.onCleared()
    }

    class Factory(private val app: ChispaApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChispaViewModel(
                repository = app.repository,
                apiClient = app.apiClient,
                ttsClient = app.ttsClient,
                supabaseClient = app.supabaseClient,
                speechEngine = app.speechEngine,
                readerHistoryDir = java.io.File(app.filesDir, "reader_history"),
            ) as T
        }
    }

    companion object {
        private const val MAX_REPEAT_ATTEMPTS = 3
    }
}
