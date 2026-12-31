package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppRoute
import com.example.ui.state.ChispaViewModel
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface

private data class NavTab(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
)

private val MAIN_TABS = listOf(
    NavTab(AppRoute.SPEAK, "Speak", Icons.Default.Mic),
    NavTab(AppRoute.CHAT, "Chat", Icons.Default.ChatBubble),
    NavTab(AppRoute.GAMES, "Games", Icons.Default.SportsEsports),
    NavTab(AppRoute.STUDY, "Study", Icons.Default.MenuBook),
    NavTab(AppRoute.CARDS, "Cards", Icons.Default.Style),
)

@Composable
fun ChispaApp(
    viewModel: ChispaViewModel,
    widthSizeClass: WindowWidthSizeClass,
) {
    val isBootstrapped by viewModel.isBootstrapped.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val activeLanguage by viewModel.activeLanguage.collectAsStateWithLifecycle()
    val allLanguages by viewModel.languages.collectAsStateWithLifecycle()
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val dueFlashcards by viewModel.dueFlashcards.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val gameSessions by viewModel.gameSessions.collectAsStateWithLifecycle()
    val grammarTopics by viewModel.grammarTopics.collectAsStateWithLifecycle()
    val grammarSessions by viewModel.grammarSessions.collectAsStateWithLifecycle()
    val phrasebookEntries by viewModel.phrasebookEntries.collectAsStateWithLifecycle()
    val situationHistory by viewModel.situationHistory.collectAsStateWithLifecycle()
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val isChatSending by viewModel.isChatSending.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val kokoroVoices by viewModel.kokoroVoices.collectAsStateWithLifecycle()
    val isLoadingKokoroVoices by viewModel.isLoadingKokoroVoices.collectAsStateWithLifecycle()
    val kokoroVoicesError by viewModel.kokoroVoicesError.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isAuthBusy by viewModel.isAuthBusy.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val authInfo by viewModel.authInfo.collectAsStateWithLifecycle()
    val readerState by viewModel.readerController.state.collectAsStateWithLifecycle()
    val readerPreferences by viewModel.readerController.preferences.collectAsStateWithLifecycle()
    val appContext = androidx.compose.ui.platform.LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setAppForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    if (!isBootstrapped) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChispaCream),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = ChispaSpark)
        }
        return
    }

    if (!preferences.onboardingCompleted) {
        OnboardingScreen(onComplete = viewModel::completeOnboarding)
        return
    }

    val showChrome = currentRoute in setOf(
        AppRoute.SPEAK,
        AppRoute.CHAT,
        AppRoute.GAMES,
        AppRoute.STUDY,
        AppRoute.CARDS,
    )
    val useRail = widthSizeClass != WindowWidthSizeClass.Compact && showChrome
    val isDarkVoiceStage = currentRoute == AppRoute.SPEAK
    val chromeBg = if (isDarkVoiceStage) androidx.compose.ui.graphics.Color(0xFF090B12) else ChispaSurface
    val stageBg = if (isDarkVoiceStage) androidx.compose.ui.graphics.Color(0xFF090B12) else ChispaCream
    val navSelectedIcon = if (isDarkVoiceStage) ChispaSpark else ChispaSparkDark
    val navSelectedIndicator = if (isDarkVoiceStage) androidx.compose.ui.graphics.Color(0xFF261811) else ChispaSparkSoft
    val navUnselected = if (isDarkVoiceStage) androidx.compose.ui.graphics.Color(0xFF7B8092) else ChispaInkMuted

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(stageBg),
        containerColor = stageBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ChispaInk,
                    contentColor = ChispaSurface,
                )
            }
        },
        bottomBar = {
            if (showChrome && !useRail) {
                NavigationBar(
                    containerColor = chromeBg,
                    tonalElevation = androidx.compose.ui.unit.Dp(0f),
                ) {
                    MAIN_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = navSelectedIcon,
                                selectedTextColor = navSelectedIcon,
                                indicatorColor = navSelectedIndicator,
                                unselectedIconColor = navUnselected,
                                unselectedTextColor = navUnselected,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (useRail) {
                NavigationRail(
                    containerColor = chromeBg,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    MAIN_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = navSelectedIcon,
                                selectedTextColor = navSelectedIcon,
                                indicatorColor = navSelectedIndicator,
                                unselectedIconColor = navUnselected,
                                unselectedTextColor = navUnselected,
                            ),
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (currentRoute) {
                    AppRoute.SPEAK -> VoiceHomeScreen(
                        activeLanguage = activeLanguage,
                        allLanguages = allLanguages,
                        preferences = preferences,
                        voiceState = voiceState,
                        onSwitchLanguage = viewModel::switchOrAddLanguage,
                        onCycleRoast = viewModel::cycleRoastIntensity,
                        onToggleConversationMode = viewModel::setConversationModeEnabled,
                        onToggleAlwaysOpenMic = viewModel::setAlwaysOpenMicEnabled,
                        onToggleMuteVoiceCueSounds = viewModel::setMuteVoiceCueSounds,
                        onToggleMicLanguage = viewModel::toggleMicLanguage,
                        onStartListening = viewModel::startVoiceListening,
                        onFinishListening = viewModel::finishVoiceListeningAndSubmit,
                        onInterruptAndListen = viewModel::interruptAndListen,
                        onEndConversation = viewModel::endConversationLoop,
                        onSubmitText = viewModel::submitVoiceUtterance,
                        onReplayLastReply = viewModel::replayLastReply,
                        onSaveFlashcard = viewModel::saveCorrectionToFlashcards,
                        onClearSituation = viewModel::clearSituation,
                        onClearGrammarContext = viewModel::clearGrammarContext,
                        onSplashWater = viewModel::onSplashWaterOnFlame,
                        onFeedFuel = viewModel::onFeedFuelToFlame,
                        onSplashWaterOnPartner = viewModel::onSplashWaterOnPartner,
                        onFeedFuelToPartner = viewModel::onFeedFuelToPartner,
                        onWaterThreatChanged = viewModel::onWaterThreatChanged,
                        onWaterThreatHeldLong = viewModel::onWaterThreatHeldLong,
                        onPermissionDenied = viewModel::onMicPermissionDenied,
                        onNavigate = viewModel::navigateTo,
                        onPurchaseFlameItem = viewModel::purchaseFlameItem,
                        onEquipFlameItem = viewModel::equipFlameItem,
                        onUnlockCharacter = viewModel::unlockCharacter,
                        onUnlockCharacterTrio = viewModel::unlockCharacterTrio,
                        onToggleActiveCharacter = viewModel::toggleActiveCharacter,
                        onSwapActiveCharacter = viewModel::swapActiveCharacter,
                        onStartNextLesson = viewModel::startNextLesson,
                        onToggleLessonMusicMute = viewModel::toggleLessonAmbientMusicMute,
                    )
                    AppRoute.CHAT -> ChatScreen(
                        activeLanguage = activeLanguage,
                        conversations = conversations,
                        selectedChatId = selectedChatId,
                        messages = activeChatMessages,
                        isSending = isChatSending,
                        onSelectChat = viewModel::selectChat,
                        onCreateNewChat = viewModel::createNewChat,
                        onDeleteChat = viewModel::deleteConversation,
                        onSendMessage = viewModel::sendChatMessage,
                        onSpeakText = viewModel::speakText,
                        onSaveFlashcard = viewModel::saveCorrectionToFlashcards,
                    )
                    AppRoute.GAMES -> GamesScreen(
                        activeLanguage = activeLanguage,
                        gameSessions = gameSessions,
                        onRecordCompletion = viewModel::recordGameCompletion,
                        onSpeakText = viewModel::speakText,
                    )
                    AppRoute.STUDY -> StudyScreen(
                        activeLanguage = activeLanguage,
                        lessons = lessons,
                        onToggleLesson = viewModel::toggleLessonCompleted,
                        onCompletePlacement = viewModel::completePlacementTest,
                        onLaunchSituation = viewModel::launchSituation,
                        onOpenGrammar = { viewModel.navigateTo(AppRoute.GRAMMAR) },
                        onOpenReader = { viewModel.navigateTo(AppRoute.READER) },
                        onOpenTasksBoard = { viewModel.navigateTo(AppRoute.TASKS_BOARD) },
                    )
                    AppRoute.READER -> ReaderScreen(
                        activeLanguage = activeLanguage,
                        state = readerState,
                        preferences = readerPreferences,
                        onBack = viewModel::navigateBack,
                        onImportUri = { uri -> viewModel.readerController.importDocument(appContext, uri) },
                        onSelectSplitCount = viewModel.readerController::selectSplitCount,
                        onTranslateNextPart = viewModel.readerController::translateNextPart,
                        onSelectTranslationLanguage = viewModel.readerController::selectTranslationLanguage,
                        onRetranslateInLanguage = viewModel.readerController::retranslateInLanguage,
                        onAlignMissingChromocode = viewModel.readerController::alignMissingChromocodeParts,
                        onRetryTranslation = viewModel.readerController::retryPendingTranslation,
                        onCancelTask = viewModel.readerController::cancelActiveTask,
                        onClearDocument = { viewModel.readerController.clearDocument(appContext) },
                        onSetViewMode = viewModel.readerController::setViewMode,
                        onSetPageAlignment = viewModel.readerController::setPageAlignment,
                        onSetFontChoice = viewModel.readerController::setFontChoice,
                        onSetFontSizeSp = viewModel.readerController::setFontSizeSp,
                        onSetWordSpacingDp = viewModel.readerController::setWordSpacingDp,
                        onResetWordSpacing = viewModel.readerController::resetWordSpacing,
                        onSetChromocodeEnabled = viewModel.readerController::setChromocodeEnabled,
                        onSetShowOriginalWhenChromocodeEnabled = viewModel.readerController::setShowOriginalWhenChromocodeEnabled,
                        onSetChromocodeMode = viewModel.readerController::setChromocodeMode,
                        onSetChromocodeColorStyle = viewModel.readerController::setChromocodeColorStyle,
                        onSetChromocodeShowOrderNumbers = viewModel.readerController::setChromocodeShowOrderNumbers,
                        onSetChromocodeUseDefaultBgForUncolored = viewModel.readerController::setChromocodeUseDefaultBgForUncolored,
                        onSetChromocodeDefaultBgHex = viewModel.readerController::setChromocodeDefaultBgHex,
                        onSetChromocodeLegendPinned = viewModel.readerController::setChromocodeLegendPinned,
                        onSetChromocodeLegendDocked = viewModel.readerController::setChromocodeLegendDocked,
                        onSetChromocodeLegendMinimized = viewModel.readerController::setChromocodeLegendMinimized,
                        onSetChromocodeLegendGeometry = viewModel.readerController::setChromocodeLegendGeometry,
                        onSetShowWordTranslationOnClick = viewModel.readerController::setShowWordTranslationOnClick,
                        onSetShowSentenceTranslationOnClick = viewModel.readerController::setShowSentenceTranslationOnClick,
                        onSetShowOnlyTranslation = viewModel.readerController::setShowOnlyTranslation,
                        onSetCharsPerPartLimit = viewModel.readerController::setCharsPerPartLimit,
                        onSetAutoTranslateFirstPartEnabled = viewModel.readerController::setAutoTranslateFirstPartEnabled,
                        onSetBackgroundTheme = viewModel.readerController::setBackgroundTheme,
                        onSetAutoFollowPlayback = viewModel.readerController::setAutoFollowPlayback,
                        onSetSmoothFollowReadingEnabled = viewModel.readerController::setSmoothFollowReadingEnabled,
                        onSetLoopBlockAudioEnabled = viewModel.readerController::setLoopBlockAudioEnabled,
                        onSetReaderSpeechSpeed = { speed, restartNow ->
                            viewModel.readerController.setReaderSpeechSpeed(speed, restartImmediately = restartNow)
                        },
                        onSetFollowByWordEnabled = viewModel.readerController::setFollowByWordEnabled,
                        onSetFollowBySentenceEnabled = viewModel.readerController::setFollowBySentenceEnabled,
                        onSetAutoAdvanceEnabled = viewModel.readerController::setAutoAdvanceEnabled,
                        onSetWordTimeLimitSec = viewModel.readerController::setWordTimeLimitSec,
                        onSetEyeTrackingEnabled = viewModel.readerController::setEyeTrackingEnabled,
                        onToggleEyeCameraPreview = viewModel.readerController::toggleEyeCameraPreview,
                        onSetEyeWinkGesturesEnabled = viewModel.readerController::setEyeWinkGesturesEnabled,
                        onSetEyeGazeGesturesEnabled = viewModel.readerController::setEyeGazeGesturesEnabled,
                        onSetEyeGazeSensitivity = viewModel.readerController::setEyeGazeSensitivity,
                        onSetEyeSmileGesturesEnabled = viewModel.readerController::setEyeSmileGesturesEnabled,
                        onSetEyeBrowGesturesEnabled = viewModel.readerController::setEyeBrowGesturesEnabled,
                        onSetEyeCheekLiftEnabled = viewModel.readerController::setEyeCheekLiftEnabled,
                        onEyePermissionDenied = viewModel.readerController::onEyePermissionDenied,
                        onEyeTrackingSnapshot = viewModel.readerController::updateEyeTrackingSnapshot,
                        onEyeGesture = viewModel.readerController::onEyeGesture,
                        onToggleFullscreen = viewModel.readerController::toggleFullscreen,
                        onExitFullscreen = viewModel.readerController::exitFullscreen,
                        onToggleFullscreenControls = viewModel.readerController::toggleFullscreenControls,
                        onSetControlsCollapsed = viewModel.readerController::setControlsCollapsed,
                        onRevealControls = viewModel.readerController::revealControls,
                        onToggleWordStudyExpanded = viewModel.readerController::toggleWordStudyExpanded,
                        onScreenActiveChanged = viewModel.readerController::setReaderScreenActive,
                        onSelectWord = viewModel.readerController::selectWord,
                        onPreviousWord = viewModel.readerController::previousWord,
                        onAdvanceWord = { viewModel.readerController.advanceWord(intentional = true) },
                        onToggleWordStudyPause = viewModel.readerController::toggleWordStudyPause,
                        onRepeatBlock = viewModel.readerController::repeatCurrentBlock,
                        onSetContentDisplay = viewModel.readerController::setContentDisplay,
                        onSelectLine = viewModel.readerController::setActiveLineIndex,
                        onMoveLine = viewModel.readerController::moveActiveLine,
                        onSetPageIndex = viewModel.readerController::setCurrentPageIndex,
                        onToggleAudioPlayback = viewModel.readerController::toggleAudioPlayback,
                        onSeekAudio = viewModel.readerController::seekAudioTo,
                        onPlayPdfTts = viewModel.readerController::playPdfTts,
                        onStopPdfTts = viewModel.readerController::stopPdfTts,
                        onOpenHistoryDocument = viewModel.readerController::openHistoryDocument,
                        onBackupAllHistory = viewModel.readerController::backupAllHistory,
                        onBackupDocument = viewModel.readerController::backupDocument,
                        onRestoreHistoryFromBackup = viewModel.readerController::restoreHistoryFromBackup,
                        onClearTranslationHistory = viewModel.readerController::clearTranslationHistory,
                        onDeleteHistoryDocument = { docKey ->
                            viewModel.readerController.deleteHistoryDocument(appContext, docKey)
                        },
                        onRefreshCloudAvailability = viewModel.readerController::refreshCloudAvailability,
                        onDismissBackupStatus = viewModel.readerController::clearBackupStatus,
                        kokoroVoices = kokoroVoices,
                        isLoadingKokoroVoices = isLoadingKokoroVoices,
                        kokoroVoicesError = kokoroVoicesError,
                        savedKokoroVoiceIds = preferences.kokoroVoiceIds,
                        onSelectKokoroVoice = viewModel::applyReaderKokoroVoice,
                        onLoadKokoroVoices = viewModel::loadKokoroVoices,
                        ttsFollowStateFlow = viewModel.readerController.ttsFollowState,
                        wordTimerStateFlow = viewModel.readerController.wordTimerState,
                        audioPositionMsFlow = viewModel.readerController.audioPositionMs,
                    )
                    AppRoute.CARDS -> FlashcardsScreen(
                        activeLanguage = activeLanguage,
                        allCards = flashcards,
                        dueCards = dueFlashcards,
                        onReviewCard = viewModel::reviewCard,
                        onAddCard = viewModel::addFlashcard,
                        onGenerateCards = viewModel::generateFlashcards,
                        onToggleSuspended = viewModel::toggleCardSuspended,
                        onDeleteCard = viewModel::deleteCard,
                        onSpeakText = viewModel::speakText,
                    )
                    AppRoute.GRAMMAR -> GrammarPracticeScreen(
                        grammarTopicStats = grammarTopics,
                        phrasebookEntries = phrasebookEntries,
                        onBack = viewModel::navigateBack,
                        onRecordPractice = viewModel::recordGrammarPractice,
                        onContinueInVoice = viewModel::launchGrammarVoiceContinuation,
                        onAddPhrase = viewModel::addPhrasebookEntry,
                        onDeletePhrase = viewModel::deletePhrasebookEntry,
                        onSpeakText = viewModel::speakText,
                    )
                    AppRoute.PROGRESS -> ProgressScreen(
                        activeLanguage = activeLanguage,
                        lessons = lessons,
                        gameSessions = gameSessions,
                        grammarSessions = grammarSessions,
                        situationHistory = situationHistory,
                        memories = memories,
                        onBack = viewModel::navigateBack,
                    )
                    AppRoute.SETTINGS -> SettingsScreen(
                        activeLanguage = activeLanguage,
                        allLanguages = allLanguages,
                        preferences = preferences,
                        memories = memories,
                        kokoroVoices = kokoroVoices,
                        isLoadingKokoroVoices = isLoadingKokoroVoices,
                        kokoroVoicesError = kokoroVoicesError,
                        authState = authState,
                        isSyncing = isSyncing,
                        onBack = viewModel::navigateBack,
                        onSwitchLanguage = viewModel::switchOrAddLanguage,
                        onSetNativeLanguage = viewModel::setNativeLanguage,
                        onSetExplanationLanguage = viewModel::setExplanationLanguage,
                        onSetRoastIntensity = viewModel::setRoastIntensity,
                        onSetAutoSpeak = viewModel::setAutoSpeak,
                        onSetMuteVoiceCueSounds = viewModel::setMuteVoiceCueSounds,
                        onSetVoiceSilenceProfile = viewModel::setVoiceSilenceProfile,
                        onSetShowVoiceLatencyDebug = viewModel::setShowVoiceLatencyDebug,
                        onSetHeavySwearMode = viewModel::setHeavySwearMode,
                        onSetHeavySwearLevel = viewModel::setHeavySwearLevel,
                        onSetVoiceMode = viewModel::setTtsVoiceMode,
                        onSetKokoroVoiceId = viewModel::setKokoroVoiceId,
                        onSetTutorKokoroVoiceId = viewModel::setTutorKokoroVoiceId,
                        onSetVoiceSpeed = viewModel::setVoiceSpeed,
                        onSetDuoModeEnabled = viewModel::setDuoModeEnabled,
                        onSetDuoSecondaryKokoroVoiceId = viewModel::setDuoSecondaryKokoroVoiceId,
                        onSetDuoSecondaryVoiceSpeed = viewModel::setDuoSecondaryVoiceSpeed,
                        onLoadKokoroVoices = viewModel::loadKokoroVoices,
                        onAddMemory = viewModel::addMemory,
                        onDeleteMemory = viewModel::deleteMemory,
                        onUpdateGeneralPersonality = viewModel::updateGeneralPersonality,
                        onSetSituationEnabled = viewModel::setSituationEnabled,
                        onSetSituationTone = viewModel::setSituationTone,
                        onAddSituationItem = viewModel::addSituationItem,
                        onRemoveSituationItem = viewModel::removeSituationItem,
                        onSetUseCommunityReactions = viewModel::setUseCommunityReactions,
                        onSetShareTraitsConsent = viewModel::setShareTraitsConsent,
                        onOpenAuth = { viewModel.navigateTo(AppRoute.AUTH) },
                        onSignOut = viewModel::signOut,
                        onSyncCloud = viewModel::syncWithCloud,
                        onOpenAdmin = { viewModel.navigateTo(AppRoute.ADMIN) },
                        onRevealAdminIcon = viewModel::revealAdminIconInSettings,
                        onOpenTasksBoard = { viewModel.navigateTo(AppRoute.TASKS_BOARD) },
                        onSetUserProfileName = viewModel::setUserProfileName,
                        onSetUserGender = viewModel::setUserGender,
                        onSetUserAvatarPath = viewModel::setUserAvatarPath,
                    )
                    AppRoute.TASKS_BOARD -> TasksBoardScreen(
                        onBack = viewModel::navigateBack,
                    )
                    AppRoute.ADMIN -> AdminPanelScreen(
                        config = preferences.adminFilterConfig,
                        onBack = viewModel::navigateBack,
                        onUpdateConfig = viewModel::updateAdminFilterConfig,
                    )
                    AppRoute.AUTH -> AuthScreen(
                        authState = authState,
                        isBusy = isAuthBusy,
                        errorMessage = authError,
                        infoMessage = authInfo,
                        onBack = viewModel::navigateBack,
                        onSignIn = { e, p -> viewModel.signIn(e, p) { viewModel.navigateTo(AppRoute.SETTINGS) } },
                        onSignUp = { e, p -> viewModel.signUp(e, p) { viewModel.navigateTo(AppRoute.SETTINGS) } },
                        onClearMessages = viewModel::clearAuthMessages,
                    )
                }
            }
        }
    }
}

