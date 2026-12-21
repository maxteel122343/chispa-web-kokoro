package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.ai.LocalPlaceholderTutorAiRepository
import com.example.data.ai.QwenTutorAiRepository
import com.example.data.ai.TutorAiRepository
import com.example.data.ai.TutorTurnEvent
import java.io.Closeable
import com.example.data.local.ChispaDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.local.UserPreferences
import com.example.data.local.TtsVoiceMode
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.GameMode
import com.example.data.model.GameType
import com.example.data.model.MemoryCategory
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import com.example.data.model.StudySituation
import com.example.data.model.SupportedLanguages
import com.example.data.model.TutorReply
import com.example.data.model.VoiceInteractionState
import com.example.data.model.VoicePhase
import com.example.data.remote.AuthUiState
import com.example.data.remote.SupabaseRepository
import com.example.data.remote.SupabaseSessionRequiredException
import com.example.data.repository.ChispaRepository
import com.example.data.voice.KokoroVoice
import com.example.data.voice.KokoroVoiceCatalog
import com.example.data.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ChispaViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class ChispaViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ChispaDatabase.getInstance(application)
    private val preferencesStore = PreferencesStore(application)
    private val placeholderAiRepository = LocalPlaceholderTutorAiRepository()
    private val supabaseRepository = SupabaseRepository()
    private val aiRepository: TutorAiRepository = if (QwenTutorAiRepository.isEndpointConfigured(BuildConfig.CHISPA_CHAT_URL)) {
        QwenTutorAiRepository(
            endpointUrl = BuildConfig.CHISPA_CHAT_URL,
            accessTokenProvider = { supabaseRepository.currentAccessToken() },
            fallbackRepository = placeholderAiRepository,
        )
    } else {
        placeholderAiRepository
    }
    private val repository = ChispaRepository(
        dao = database.dao(),
        preferencesStore = preferencesStore,
        aiRepository = aiRepository,
        supabaseRepository = supabaseRepository,
    )

    val isLiveAiEnabled: Boolean = !aiRepository.isPlaceholderMode
    val authState: StateFlow<AuthUiState> = supabaseRepository.authState

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val languages: StateFlow<List<UserLanguageEntity>> = repository.languages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeLanguage: StateFlow<UserLanguageEntity?> = repository.activeLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lessons: StateFlow<List<StudyLessonEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeLessons(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeFlashcards(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dueFlashcards: StateFlow<List<FlashcardEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeDueFlashcards(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeConversations(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedChatId = MutableStateFlow<Long?>(null)
    val selectedChatId: StateFlow<Long?> = _selectedChatId.asStateFlow()

    val activeChatMessages: StateFlow<List<MessageEntity>> = _selectedChatId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memories: StateFlow<List<TutorMemoryEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gameSessions: StateFlow<List<GameSessionEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeGameSessions(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val grammarTopics: StateFlow<List<GrammarTopicEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeGrammarTopics(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val grammarSessions: StateFlow<List<GrammarPracticeSessionEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeGrammarSessions(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val phrasebookEntries: StateFlow<List<PhrasebookEntryEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observePhrasebook(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val situationHistory: StateFlow<List<SituationHistoryEntity>> = activeLanguage
        .flatMapLatest { lang ->
            if (lang == null) flowOf(emptyList()) else repository.observeSituationHistory(lang.code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _voiceState = MutableStateFlow(VoiceInteractionState())
    val voiceState: StateFlow<VoiceInteractionState> = _voiceState.asStateFlow()

    private val _kokoroVoices = MutableStateFlow<List<KokoroVoice>>(emptyList())
    val kokoroVoices: StateFlow<List<KokoroVoice>> = _kokoroVoices.asStateFlow()

    private val _isLoadingKokoroVoices = MutableStateFlow(false)
    val isLoadingKokoroVoices: StateFlow<Boolean> = _isLoadingKokoroVoices.asStateFlow()

    private val _kokoroVoicesError = MutableStateFlow<String?>(null)
    val kokoroVoicesError: StateFlow<String?> = _kokoroVoicesError.asStateFlow()

    private val _isChatSending = MutableStateFlow(false)
    val isChatSending: StateFlow<Boolean> = _isChatSending.asStateFlow()

    private val _chatStreamingText = MutableStateFlow("")
    val chatStreamingText: StateFlow<String> = _chatStreamingText.asStateFlow()

    private val _chatStreamingReply = MutableStateFlow<TutorReply?>(null)
    val chatStreamingReply: StateFlow<TutorReply?> = _chatStreamingReply.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authInfo = MutableStateFlow<String?>(null)
    val authInfo: StateFlow<String?> = _authInfo.asStateFlow()

    private var voiceConversationId: Long? = null
    private var continuousRestartJob: Job? = null
    private var activeVoiceTurnJob: Job? = null
    private var activeChatTurnJob: Job? = null
    private var pendingContinuousRestart = false
    private var isVoiceScreenActive = true

    private val voiceController = VoiceController(
        context = application,
        onPartialResult = { partial ->
            _voiceState.update { it.copy(partialTranscript = partial, errorMessage = null) }
        },
        onFinalResult = { finalText ->
            _voiceState.update { it.copy(partialTranscript = "", lastUserUtterance = finalText) }
            submitVoiceUtterance(finalText)
        },
        onAudioLevel = { level ->
            _voiceState.update { it.copy(audioLevel = level) }
        },
        onError = { message ->
            _voiceState.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    audioLevel = 0f,
                    errorMessage = message,
                )
            }
        },
        onSpeakingChanged = { speaking ->
            _voiceState.update { current ->
                if (speaking) {
                    current.copy(phase = VoicePhase.SPEAKING)
                } else if (current.phase == VoicePhase.SPEAKING) {
                    current.copy(phase = VoicePhase.IDLE)
                } else {
                    current
                }
            }
            if (!speaking && pendingContinuousRestart && preferences.value.conversationModeEnabled && isVoiceScreenActive) {
                pendingContinuousRestart = false
                scheduleContinuousRestart(delayMs = preferences.value.continuousRestartDelayMs)
            }
        },
        onSilenceTimeout = {
            if (preferences.value.conversationModeEnabled && isVoiceScreenActive) {
                scheduleContinuousRestart(delayMs = 250L)
            } else {
                _voiceState.update { it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) }
            }
        },
        useKokoroFastApi = {
            preferences.value.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI
        },
        accessTokenProvider = {
            supabaseRepository.currentAccessToken()
        },
        continuousSilenceMsProvider = {
            preferences.value.continuousSilenceMs
        },
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            _isInitialized.value = true
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearVoiceError() {
        _voiceState.update { it.copy(errorMessage = null) }
    }

    fun completeOnboarding(
        targetLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        nativeLanguageCode: String,
    ) {
        viewModelScope.launch {
            repository.completeOnboarding(
                targetLanguageCode = targetLanguageCode,
                cefrLevel = cefrLevel,
                roastIntensity = roastIntensity,
                nativeLanguageCode = nativeLanguageCode,
            )
            resetSessionStateForLanguageSwitch()
        }
    }

    fun switchOrAddLanguage(code: String, level: CefrLevel = CefrLevel.A1) {
        viewModelScope.launch {
            voiceController.stopSpeaking()
            voiceController.stopListening()
            repository.addOrActivateLanguage(code, level)
            resetSessionStateForLanguageSwitch()
            val lang = SupportedLanguages.byCode(code)
            _statusBanner.value = "Switched to ${lang.flagEmoji} ${lang.name}"
        }
    }

    private fun resetSessionStateForLanguageSwitch() {
        voiceConversationId = null
        _selectedChatId.value = null
        _voiceState.value = VoiceInteractionState()
    }

    private fun scheduleContinuousRestart(delayMs: Long) {
        continuousRestartJob?.cancel()
        continuousRestartJob = viewModelScope.launch {
            delay(delayMs)
            if (preferences.value.conversationModeEnabled &&
                isVoiceScreenActive &&
                _voiceState.value.phase == VoicePhase.IDLE
            ) {
                startVoiceListening()
            }
        }
    }

    fun setVoiceScreenActive(active: Boolean) {
        isVoiceScreenActive = active
        if (active) {
            voiceController.warmUpKokoro()
        } else {
            pendingContinuousRestart = false
            continuousRestartJob?.cancel()
            if (_voiceState.value.phase == VoicePhase.LISTENING) {
                voiceController.cancelListening()
                _voiceState.update { it.copy(phase = VoicePhase.IDLE, audioLevel = 0f) }
            }
        }
    }

    fun setConversationMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setConversationMode(enabled)
            if (enabled) {
                isVoiceScreenActive = true
                if (_voiceState.value.phase == VoicePhase.IDLE) {
                    startVoiceListening()
                }
            } else {
                pendingContinuousRestart = false
                continuousRestartJob?.cancel()
                voiceController.cancelListening()
                _voiceState.update {
                    if (it.phase == VoicePhase.LISTENING) {
                        it.copy(phase = VoicePhase.IDLE, audioLevel = 0f)
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun startVoiceListening() {
        continuousRestartJob?.cancel()
        activeVoiceTurnJob?.cancel()
        pendingContinuousRestart = false
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        val bcp47 = SupportedLanguages.byCode(code).bcp47
        val continuous = preferences.value.conversationModeEnabled
        // Instant barge-in: stop TTS immediately before opening mic.
        voiceController.stopSpeaking()
        _voiceState.update {
            it.copy(
                phase = VoicePhase.LISTENING,
                partialTranscript = "",
                streamingText = "",
                streamingReply = null,
                errorMessage = null,
            )
        }
        voiceController.startListening(bcp47, continuousMode = continuous)
    }

    fun stopVoiceListening() {
        continuousRestartJob?.cancel()
        pendingContinuousRestart = false
        if (preferences.value.conversationModeEnabled) {
            voiceController.cancelListening()
        } else {
            voiceController.stopListening()
        }
        _voiceState.update { current ->
            if (current.phase == VoicePhase.LISTENING) {
                current.copy(phase = VoicePhase.IDLE, audioLevel = 0f)
            } else {
                current
            }
        }
    }

    fun submitVoiceUtterance(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        continuousRestartJob?.cancel()
        activeVoiceTurnJob?.cancel()
        voiceController.stopSpeaking()

        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        val bcp47 = SupportedLanguages.byCode(code).bcp47
        val voiceId = preferences.value.kokoroVoiceIds[code]
            ?: KokoroVoiceCatalog.recommendedVoice(code)
        val situation = _voiceState.value.activeSituation
        val grammarContext = _voiceState.value.activeGrammarContext
        val keepLooping = preferences.value.conversationModeEnabled && isVoiceScreenActive
        val shouldSpeak = preferences.value.autoSpeakEnabled
        var speechQueueStarted = false
        var speechQueueClosed = false

        activeVoiceTurnJob = viewModelScope.launch {
            _voiceState.update {
                it.copy(
                    phase = VoicePhase.THINKING,
                    lastUserUtterance = clean,
                    partialTranscript = "",
                    streamingText = "",
                    streamingReply = null,
                    errorMessage = null,
                )
            }
            try {
                if (shouldSpeak) {
                    speechQueueStarted = voiceController.beginSpeechQueue(bcp47, voiceId)
                    pendingContinuousRestart = keepLooping && speechQueueStarted
                }
                repository.streamTutorTurn(
                    conversationId = voiceConversationId,
                    languageCode = code,
                    userText = clean,
                    source = "voice",
                    situation = situation,
                    grammarContext = grammarContext,
                    onConversationReady = { convId -> voiceConversationId = convId },
                ).collect { event ->
                    when (event) {
                        is TutorTurnEvent.Partial -> {
                            _voiceState.update {
                                it.copy(
                                    streamingText = event.rawText,
                                    streamingReply = event.previewReply,
                                )
                            }
                        }
                        is TutorTurnEvent.SpeechSegment -> {
                            if (speechQueueStarted) {
                                voiceController.enqueueSpeechSegment(event.index, event.text)
                            }
                        }
                        is TutorTurnEvent.Completed -> {
                            _voiceState.update {
                                it.copy(
                                    phase = if (speechQueueStarted) VoicePhase.SPEAKING else VoicePhase.IDLE,
                                    lastReply = event.reply,
                                    streamingText = "",
                                    streamingReply = null,
                                    audioLevel = 0f,
                                )
                            }
                            if (speechQueueStarted) {
                                speechQueueClosed = true
                                voiceController.finishSpeechQueue()
                            } else if (keepLooping) {
                                scheduleContinuousRestart(delayMs = preferences.value.continuousRestartDelayMs)
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                if (speechQueueStarted && !speechQueueClosed) {
                    voiceController.stopSpeaking()
                }
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Voice tutor turn failed", error)
                pendingContinuousRestart = false
                if (speechQueueStarted) {
                    voiceController.stopSpeaking()
                }
                _voiceState.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        streamingText = "",
                        streamingReply = null,
                        audioLevel = 0f,
                        errorMessage = QwenTutorAiRepository.formatAiError(error),
                    )
                }
            }
        }
    }

    fun startSituationRoleplay(situation: StudySituation) {
        voiceController.stopSpeaking()
        voiceConversationId = null
        _voiceState.value = VoiceInteractionState(activeSituation = situation)
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.recordSituationStarted(code, situation)
        }
    }

    fun clearActiveSituation() {
        voiceConversationId = null
        _voiceState.update { it.copy(activeSituation = null) }
    }

    fun startGrammarVoicePractice(context: ActiveGrammarVoiceContext) {
        voiceController.stopSpeaking()
        voiceConversationId = null
        _voiceState.value = VoiceInteractionState(activeGrammarContext = context)
    }

    fun clearActiveGrammarContext() {
        voiceConversationId = null
        _voiceState.update { it.copy(activeGrammarContext = null) }
    }

    fun recordGameCompletion(
        gameType: GameType,
        mode: GameMode,
        score: Int,
        maxScore: Int,
        detailsJson: String,
    ) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            val xp = repository.recordGameCompletion(code, gameType, mode, score, maxScore, detailsJson)
            if (xp > 0) {
                _statusBanner.value = "${gameType.title}: +$xp XP!"
            }
        }
    }

    fun recordGrammarPractice(
        topicSlug: String,
        topicTitle: String,
        cefrLevel: String,
        score: Int,
        totalQuestions: Int,
    ) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.recordGrammarPracticeSession(code, topicSlug, topicTitle, cefrLevel, score, totalQuestions)
            _statusBanner.value = "Grammar salvo: $score/$totalQuestions"
        }
    }

    fun addPhrasebookEntry(phrase: String, translation: String, category: String, note: String) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.addPhrasebookEntry(code, phrase, translation, category, note)
            _statusBanner.value = "Frase salva no Phrasebook"
        }
    }

    fun deletePhrasebookEntry(id: Long) {
        viewModelScope.launch {
            repository.deletePhrasebookEntry(id)
        }
    }

    fun speakText(text: String, languageCode: String? = null) {
        val code = languageCode ?: activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        val bcp47 = SupportedLanguages.byCode(code).bcp47
        val voiceId = preferences.value.kokoroVoiceIds[code]
            ?: KokoroVoiceCatalog.recommendedVoice(code)
        voiceController.speak(text, bcp47, voiceId)
    }

    fun stopSpeaking() {
        activeVoiceTurnJob?.cancel()
        activeChatTurnJob?.cancel()
        pendingContinuousRestart = false
        voiceController.stopSpeaking()
    }

    fun selectConversation(id: Long?) {
        _selectedChatId.value = id
    }

    fun startNewChat() {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            val newId = repository.createConversation(code, "New Chispa Chat", source = "chat")
            _selectedChatId.value = newId
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_selectedChatId.value == id) _selectedChatId.value = null
        }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        activeChatTurnJob?.cancel()
        voiceController.stopSpeaking()

        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        val bcp47 = SupportedLanguages.byCode(code).bcp47
        val voiceId = preferences.value.kokoroVoiceIds[code]
            ?: KokoroVoiceCatalog.recommendedVoice(code)
        val shouldSpeak = preferences.value.autoSpeakEnabled
        var speechQueueStarted = false

        activeChatTurnJob = viewModelScope.launch {
            _isChatSending.value = true
            _chatStreamingText.value = ""
            _chatStreamingReply.value = null
            try {
                if (shouldSpeak) {
                    speechQueueStarted = voiceController.beginSpeechQueue(bcp47, voiceId)
                }
                repository.streamTutorTurn(
                    conversationId = _selectedChatId.value,
                    languageCode = code,
                    userText = clean,
                    source = "chat",
                    situation = null,
                    onConversationReady = { convId -> _selectedChatId.value = convId },
                ).collect { event ->
                    when (event) {
                        is TutorTurnEvent.Partial -> {
                            _chatStreamingText.value = event.rawText
                            _chatStreamingReply.value = event.previewReply
                        }
                        is TutorTurnEvent.SpeechSegment -> {
                            if (speechQueueStarted) {
                                voiceController.enqueueSpeechSegment(event.index, event.text)
                            }
                        }
                        is TutorTurnEvent.Completed -> {
                            _chatStreamingText.value = ""
                            _chatStreamingReply.value = null
                            if (speechQueueStarted) {
                                voiceController.finishSpeechQueue()
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                if (speechQueueStarted) voiceController.stopSpeaking()
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Chat tutor turn failed", error)
                if (speechQueueStarted) voiceController.stopSpeaking()
                _statusBanner.value = QwenTutorAiRepository.formatAiError(error)
            } finally {
                _chatStreamingText.value = ""
                _chatStreamingReply.value = null
                _isChatSending.value = false
            }
        }
    }

    fun savePhraseToFlashcards(word: String, example: String) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.addFlashcard(
                languageCode = code,
                word = word.take(64),
                definition = "Saved from Chispa session",
                translation = "Tap edit or practice aloud",
                exampleSentence = example,
                source = "chat",
            )
            _statusBanner.value = "Saved phrase to Cards"
        }
    }

    fun toggleLessonCompleted(lesson: StudyLessonEntity) {
        viewModelScope.launch {
            repository.toggleLessonCompleted(lesson)
        }
    }

    fun completePlacementTest(answers: Map<String, String>): CefrLevel {
        val level = repository.scorePlacement(answers)
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.setLanguageLevel(code, level)
            _statusBanner.value = "Level updated to ${level.code} (${level.label})"
        }
        return level
    }

    fun setLanguageLevel(level: CefrLevel) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.setLanguageLevel(code, level)
            _statusBanner.value = "Study plan rebuilt for ${level.code}"
        }
    }

    fun reviewCard(card: FlashcardEntity, quality: Int) {
        viewModelScope.launch {
            repository.reviewFlashcard(card, quality)
        }
    }

    fun addFlashcard(word: String, definition: String, translation: String, example: String) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.addFlashcard(code, word, definition, translation, example, source = "manual")
            _statusBanner.value = "Added \"$word\""
        }
    }

    fun generateFlashcards(topic: String, count: Int) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            val saved = repository.generateAndSaveFlashcards(code, topic, count)
            _statusBanner.value = "Added $saved sample cards for \"$topic\""
        }
    }

    fun toggleCardSuspended(card: FlashcardEntity) {
        viewModelScope.launch {
            repository.toggleCardSuspended(card)
        }
    }

    fun deleteFlashcard(cardId: Long) {
        viewModelScope.launch {
            repository.deleteFlashcard(cardId)
        }
    }

    fun addMemory(content: String, category: MemoryCategory) {
        val code = activeLanguage.value?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
        viewModelScope.launch {
            repository.addMemory(content, category, code)
            _statusBanner.value = "Memory saved"
        }
    }

    fun deleteMemory(memoryId: Long) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
        }
    }

    fun setNativeLanguage(code: String) {
        viewModelScope.launch { repository.setNativeLanguage(code) }
    }

    fun setRoastIntensity(intensity: RoastIntensity) {
        viewModelScope.launch { repository.setRoastIntensity(intensity) }
    }

    fun setResponseMode(mode: ResponseMode) {
        viewModelScope.launch { repository.setResponseMode(mode) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSpeak(enabled) }
    }

    fun setTtsVoiceMode(mode: TtsVoiceMode) {
        viewModelScope.launch { repository.setTtsVoiceMode(mode) }
    }

    fun setKokoroVoiceId(languageCode: String, voiceId: String) {
        viewModelScope.launch { repository.setKokoroVoiceId(languageCode, voiceId) }
    }

    fun loadKokoroVoices(force: Boolean = false) {
        if (_isLoadingKokoroVoices.value || (!force && _kokoroVoices.value.isNotEmpty())) return

        viewModelScope.launch {
            _isLoadingKokoroVoices.value = true
            _kokoroVoicesError.value = null
            try {
                _kokoroVoices.value = voiceController.fetchKokoroVoices()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (auth: SupabaseSessionRequiredException) {
                _kokoroVoicesError.value = auth.message ?: "Entre na sua conta para carregar as vozes Kokoro."
            } catch (error: Exception) {
                Log.w(TAG, "Failed to load Kokoro voice catalog", error)
                val detail = error.message?.takeIf { it.isNotBlank() } ?: error::class.simpleName.orEmpty()
                _kokoroVoicesError.value = "Não foi possível carregar as vozes Kokoro ($detail)."
            } finally {
                _isLoadingKokoroVoices.value = false
            }
        }
    }

    fun clearAuthMessages() {
        _authError.value = null
        _authInfo.value = null
    }

    fun signIn(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authError.value = null
            _authInfo.value = null
            supabaseRepository.signInWithEmail(email, password)
                .onSuccess {
                    _statusBanner.value = "Conta conectada!"
                    syncWithCloud()
                    onSuccess()
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Erro ao entrar."
                }
            _isAuthBusy.value = false
        }
    }

    fun signUp(email: String, password: String, onSignedIn: () -> Unit) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authError.value = null
            _authInfo.value = null
            supabaseRepository.signUpWithEmail(email, password)
                .onSuccess { user ->
                    if (user != null) {
                        _statusBanner.value = "Conta criada com sucesso!"
                        syncWithCloud()
                        onSignedIn()
                    } else {
                        _authInfo.value = "Conta criada! Verifique seu e-mail para confirmar e entrar."
                    }
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Erro ao criar conta."
                }
            _isAuthBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            supabaseRepository.signOut()
                .onSuccess { _statusBanner.value = "Você saiu da conta. Dados locais mantidos." }
                .onFailure { _statusBanner.value = "Falha ao sair. Tente novamente." }
        }
    }

    fun syncWithCloud() {
        viewModelScope.launch {
            if (_isSyncing.value) return@launch
            _isSyncing.value = true
            repository.syncWithCloud()
                .onSuccess { msg -> _statusBanner.value = msg }
                .onFailure { err -> _statusBanner.value = err.message ?: "Falha na sincronização." }
            _isSyncing.value = false
        }
    }

    override fun onCleared() {
        continuousRestartJob?.cancel()
        pendingContinuousRestart = false
        voiceController.release()
        (aiRepository as? Closeable)?.close()
        super.onCleared()
    }
}
