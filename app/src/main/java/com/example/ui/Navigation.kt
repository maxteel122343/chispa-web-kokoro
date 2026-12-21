package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.FlashcardsScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.GrammarPracticeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.VoiceHomeScreen
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft
import com.example.ui.viewmodel.ChispaViewModel
import kotlinx.serialization.Serializable

@Serializable
data object SpeakRoute

@Serializable
data object ChatRoute

@Serializable
data object GamesRoute

@Serializable
data object StudyRoute

@Serializable
data object CardsRoute

@Serializable
data object GrammarRoute

@Serializable
data object ProgressRoute

@Serializable
data object SettingsRoute

@Serializable
data object AuthRoute

private data class NavTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopTabs = listOf(
    NavTab(SpeakRoute, R.string.nav_speak, Icons.Rounded.Mic, Icons.Outlined.MicNone, "nav_speak"),
    NavTab(ChatRoute, R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    NavTab(GamesRoute, R.string.nav_games, Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_games"),
    NavTab(StudyRoute, R.string.nav_study, Icons.Rounded.School, Icons.Outlined.School, "nav_study"),
    NavTab(CardsRoute, R.string.nav_cards, Icons.Rounded.Style, Icons.Outlined.Style, "nav_cards"),
)

@Composable
fun ChispaApp(viewModel: ChispaViewModel) {
    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val languages by viewModel.languages.collectAsStateWithLifecycle()
    val activeLanguage by viewModel.activeLanguage.collectAsStateWithLifecycle()
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val dueFlashcards by viewModel.dueFlashcards.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val chatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val gameSessions by viewModel.gameSessions.collectAsStateWithLifecycle()
    val grammarTopics by viewModel.grammarTopics.collectAsStateWithLifecycle()
    val grammarSessions by viewModel.grammarSessions.collectAsStateWithLifecycle()
    val phrasebookEntries by viewModel.phrasebookEntries.collectAsStateWithLifecycle()
    val situationHistory by viewModel.situationHistory.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val kokoroVoices by viewModel.kokoroVoices.collectAsStateWithLifecycle()
    val isLoadingKokoroVoices by viewModel.isLoadingKokoroVoices.collectAsStateWithLifecycle()
    val kokoroVoicesError by viewModel.kokoroVoicesError.collectAsStateWithLifecycle()
    val isChatSending by viewModel.isChatSending.collectAsStateWithLifecycle()
    val chatStreamingText by viewModel.chatStreamingText.collectAsStateWithLifecycle()
    val chatStreamingReply by viewModel.chatStreamingReply.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isAuthBusy by viewModel.isAuthBusy.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val authInfo by viewModel.authInfo.collectAsStateWithLifecycle()

    if (!isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChispaCream),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = SparkOrange)
        }
        return
    }

    if (!preferences.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { targetCode, level, intensity, nativeCode ->
                viewModel.completeOnboarding(targetCode, level, intensity, nativeCode)
            },
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isSettingsRoute = currentDestination?.hasRoute(SettingsRoute::class) == true ||
        currentDestination?.hasRoute(AuthRoute::class) == true ||
        currentDestination?.hasRoute(GrammarRoute::class) == true ||
        currentDestination?.hasRoute(ProgressRoute::class) == true
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    fun navigateTop(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ChispaCream,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && !isSettingsRoute) {
                    NavigationBar(
                        containerColor = ChispaWhite,
                        tonalElevation = 0.dp,
                    ) {
                        TopTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SparkOrangeDark,
                                    selectedTextColor = SparkOrangeDark,
                                    indicatorColor = SparkOrangeSoft,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted,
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
                if (useRail && !isSettingsRoute) {
                    NavigationRail(
                        containerColor = ChispaWhite,
                        modifier = Modifier.windowInsetsPadding(WindowInsets(top = 8.dp)),
                    ) {
                        TopTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SparkOrangeDark,
                                    selectedTextColor = SparkOrangeDark,
                                    indicatorColor = SparkOrangeSoft,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkPrimary,
                                ),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = SpeakRoute,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<SpeakRoute> {
                        DisposableEffect(Unit) {
                            viewModel.setVoiceScreenActive(true)
                            onDispose { viewModel.setVoiceScreenActive(false) }
                        }
                        VoiceHomeScreen(
                            activeLanguage = activeLanguage,
                            roastIntensity = preferences.roastIntensity,
                            responseMode = preferences.responseMode,
                            voiceState = voiceState,
                            conversationModeEnabled = preferences.conversationModeEnabled,
                            isLiveAiEnabled = viewModel.isLiveAiEnabled,
                            onToggleConversationMode = viewModel::setConversationMode,
                            onToggleTutorMode = { enabled ->
                                viewModel.setResponseMode(
                                    if (enabled) ResponseMode.TUTOR else ResponseMode.DYNAMIC,
                                )
                            },
                            onStartListening = viewModel::startVoiceListening,
                            onStopListening = viewModel::stopVoiceListening,
                            onSubmitText = viewModel::submitVoiceUtterance,
                            onSpeakText = { text -> viewModel.speakText(text) },
                            onStopSpeaking = viewModel::stopSpeaking,
                            onClearSituation = viewModel::clearActiveSituation,
                            onClearGrammarContext = viewModel::clearActiveGrammarContext,
                            onClearError = viewModel::clearVoiceError,
                            onCycleRoast = {
                                val next = RoastIntensity.entries[
                                    (preferences.roastIntensity.ordinal + 1) % RoastIntensity.entries.size,
                                ]
                                viewModel.setRoastIntensity(next)
                            },
                            onSwitchLanguage = { code -> viewModel.switchOrAddLanguage(code) },
                            onSavePhrase = viewModel::savePhraseToFlashcards,
                            onOpenProgress = { navController.navigate(ProgressRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                        )
                    }

                    composable<ChatRoute> {
                        ChatScreen(
                            activeLanguage = activeLanguage,
                            conversations = conversations,
                            selectedChatId = selectedChatId,
                            messages = chatMessages,
                            responseMode = preferences.responseMode,
                            isSending = isChatSending,
                            streamingText = chatStreamingText,
                            streamingReply = chatStreamingReply,
                            isLiveAiEnabled = viewModel.isLiveAiEnabled,
                            onToggleTutorMode = { enabled ->
                                viewModel.setResponseMode(
                                    if (enabled) ResponseMode.TUTOR else ResponseMode.DYNAMIC,
                                )
                            },
                            onSelectConversation = viewModel::selectConversation,
                            onNewChat = viewModel::startNewChat,
                            onDeleteConversation = viewModel::deleteConversation,
                            onSendMessage = viewModel::sendChatMessage,
                            onSpeakText = { text -> viewModel.speakText(text) },
                            onSavePhrase = viewModel::savePhraseToFlashcards,
                        )
                    }

                    composable<GamesRoute> {
                        GamesScreen(
                            activeLanguage = activeLanguage,
                            gameSessions = gameSessions,
                            onCompleteGame = viewModel::recordGameCompletion,
                            onSpeakText = { text -> viewModel.speakText(text) },
                        )
                    }

                    composable<StudyRoute> {
                        StudyScreen(
                            activeLanguage = activeLanguage,
                            lessons = lessons,
                            situationHistory = situationHistory,
                            onToggleLesson = viewModel::toggleLessonCompleted,
                            onStartSituation = { situation ->
                                viewModel.startSituationRoleplay(situation)
                                navigateTop(SpeakRoute)
                            },
                            onCompletePlacement = viewModel::completePlacementTest,
                            onOpenGrammar = { navController.navigate(GrammarRoute) },
                            onOpenProgress = { navController.navigate(ProgressRoute) },
                        )
                    }

                    composable<GrammarRoute> {
                        GrammarPracticeScreen(
                            activeLanguage = activeLanguage,
                            grammarTopics = grammarTopics,
                            grammarSessions = grammarSessions,
                            phrasebookEntries = phrasebookEntries,
                            onBack = { navController.popBackStack() },
                            onRecordPractice = viewModel::recordGrammarPractice,
                            onContinueInVoice = { ctx ->
                                viewModel.startGrammarVoicePractice(ctx)
                                navigateTop(SpeakRoute)
                            },
                            onAddPhrase = viewModel::addPhrasebookEntry,
                            onDeletePhrase = viewModel::deletePhrasebookEntry,
                            onSpeakText = { text -> viewModel.speakText(text) },
                        )
                    }

                    composable<ProgressRoute> {
                        ProgressScreen(
                            activeLanguage = activeLanguage,
                            lessons = lessons,
                            conversations = conversations,
                            gameSessions = gameSessions,
                            grammarTopics = grammarTopics,
                            grammarSessions = grammarSessions,
                            situationHistory = situationHistory,
                            memories = memories,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<CardsRoute> {
                        FlashcardsScreen(
                            activeLanguage = activeLanguage,
                            dueCards = dueFlashcards,
                            allCards = flashcards,
                            onReviewCard = viewModel::reviewCard,
                            onAddCard = viewModel::addFlashcard,
                            onGenerateCards = viewModel::generateFlashcards,
                            onToggleSuspend = viewModel::toggleCardSuspended,
                            onDeleteCard = viewModel::deleteFlashcard,
                            onSpeakText = { text -> viewModel.speakText(text) },
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            activeLanguage = activeLanguage,
                            userLanguages = languages,
                            preferences = preferences,
                            kokoroVoices = kokoroVoices,
                            isLoadingKokoroVoices = isLoadingKokoroVoices,
                            kokoroVoicesError = kokoroVoicesError,
                            memories = memories,
                            authState = authState,
                            isSyncing = isSyncing,
                            isLiveAiEnabled = viewModel.isLiveAiEnabled,
                            onBack = { navController.popBackStack() },
                            onOpenAuth = {
                                viewModel.clearAuthMessages()
                                navController.navigate(AuthRoute)
                            },
                            onSyncNow = viewModel::syncWithCloud,
                            onSignOut = viewModel::signOut,
                            onSwitchOrAddLanguage = { code -> viewModel.switchOrAddLanguage(code) },
                            onSetNativeLanguage = viewModel::setNativeLanguage,
                            onSetRoastIntensity = viewModel::setRoastIntensity,
                            onSetAutoSpeak = viewModel::setAutoSpeak,
                            onSetTtsVoiceMode = viewModel::setTtsVoiceMode,
                            onSetKokoroVoiceId = viewModel::setKokoroVoiceId,
                            onLoadKokoroVoices = { viewModel.loadKokoroVoices() },
                            onRetryLoadKokoroVoices = { viewModel.loadKokoroVoices(force = true) },
                            onAddMemory = viewModel::addMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                        )
                    }

                    composable<AuthRoute> {
                        AuthScreen(
                            authState = authState,
                            isBusy = isAuthBusy,
                            errorMessage = authError,
                            infoMessage = authInfo,
                            onSignIn = { email, password ->
                                viewModel.signIn(email, password) {
                                    navController.popBackStack()
                                }
                            },
                            onSignUp = { email, password ->
                                viewModel.signUp(email, password) {
                                    navController.popBackStack()
                                }
                            },
                            onClearMessages = viewModel::clearAuthMessages,
                            onContinueOffline = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}
