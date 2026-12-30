package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.UserLanguageEntity
import com.example.data.model.AppRoute
import com.example.data.model.CefrLevel
import com.example.data.model.CefrPhrasePlan
import com.example.data.model.CharacterRoster
import com.example.data.model.CharacterTrioBundle
import com.example.data.model.CorrectionStage
import com.example.data.model.DUO_PARTNER_NAME
import com.example.data.model.DUO_PRIMARY_NAME
import com.example.data.model.DuoSpeaker
import com.example.data.model.FlameMood
import com.example.data.model.FlameShopCatalog
import com.example.data.model.FlameShopItem
import com.example.data.model.FuelDropKind
import com.example.data.model.TutorCharacterSpec
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceInteractionState
import com.example.data.model.VoicePhase
import com.example.data.model.WaterThreatMode
import com.example.data.model.flameSizeBonusMultiplier
import com.example.data.model.getTargetLanguage
import com.example.ui.components.CharacterShowcaseSheet
import com.example.ui.components.ChispaCard
import com.example.ui.components.ExpressiveFlameMascot
import com.example.ui.components.FallingFuelArt
import com.example.ui.components.FallingFuelInstance
import com.example.ui.components.FirewoodPropArt
import com.example.ui.components.FlameCharacterVariant
import com.example.ui.components.FlameXpShopSheet
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.LanguageFlagButton
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.LessonProgressHud
import com.example.ui.components.LessonWrapUpOverlay
import com.example.ui.components.LessonXpRewardOverlay
import com.example.ui.components.PlannedRepeatPhraseCard
import com.example.ui.components.StructuredReplyCards
import com.example.ui.components.WaterCupPropArt
import com.example.ui.components.flamePaletteForCharacter
import com.example.ui.components.flamePaletteForMood
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInfo
import com.example.ui.theme.ChispaInfoSoft
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceHomeScreen(
    activeLanguage: UserLanguageEntity,
    allLanguages: List<UserLanguageEntity>,
    preferences: UserPreferences,
    voiceState: VoiceInteractionState,
    onSwitchLanguage: (String) -> Unit,
    onCycleRoast: () -> Unit,
    onToggleConversationMode: (Boolean) -> Unit,
    onToggleAlwaysOpenMic: (Boolean) -> Unit = {},
    onToggleMuteVoiceCueSounds: (Boolean) -> Unit = {},
    onToggleMicLanguage: () -> Unit,
    onStartListening: () -> Unit,
    onFinishListening: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onEndConversation: () -> Unit,
    onSubmitText: (String) -> Unit,
    onReplayLastReply: () -> Unit,
    onSaveFlashcard: (String, String) -> Unit,
    onClearSituation: () -> Unit,
    onClearGrammarContext: () -> Unit,
    onSplashWater: () -> Unit,
    onFeedFuel: (FuelDropKind) -> Unit,
    onSplashWaterOnPartner: () -> Unit = {},
    onFeedFuelToPartner: (FuelDropKind) -> Unit = {},
    onWaterThreatChanged: (Boolean) -> Unit,
    onWaterThreatHeldLong: () -> Unit,
    onPermissionDenied: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onPurchaseFlameItem: (FlameShopItem) -> Unit = {},
    onEquipFlameItem: (FlameShopItem) -> Unit = {},
    onUnlockCharacter: (TutorCharacterSpec) -> Unit = {},
    onUnlockCharacterTrio: (CharacterTrioBundle) -> Unit = {},
    onToggleActiveCharacter: (String) -> Unit = {},
    onSwapActiveCharacter: (enterId: String, exitId: String) -> Unit = { _, _ -> },
    onStartNextLesson: () -> Unit = {},
    onToggleLessonMusicMute: () -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showControlsSheet by remember { mutableStateOf(false) }
    var showShopSheet by remember { mutableStateOf(false) }
    var showCharacterShowcase by remember { mutableStateOf(false) }
    var showTypeBox by remember { mutableStateOf(false) }
    var typedInput by remember { mutableStateOf("") }
    var dismissedError by remember(voiceState.errorMessage) { mutableStateOf(false) }

    // Interactive drag state for top-left firewood & top-right water cup
    var woodDragging by remember { mutableStateOf(false) }
    var woodDragDelta by remember { mutableStateOf(Offset.Zero) }
    var waterDragging by remember { mutableStateOf(false) }
    var waterDragDelta by remember { mutableStateOf(Offset.Zero) }
    var isWaterInThreatZone by remember { mutableStateOf(false) }
    var isWaterNearPartner by remember { mutableStateOf(false) }
    var isWoodNearFlame by remember { mutableStateOf(false) }
    var isWoodNearPartner by remember { mutableStateOf(false) }
    var dragEyeTarget by remember { mutableStateOf<Offset?>(null) }
    val showDuoPair = preferences.duoModeEnabled && voiceState.duoPartnerVisible

    // Sky-dropped fuel items when fuel runs low (paper, twig, log)
    val fallingItems = remember { mutableStateListOf<FallingFuelInstance>() }
    var nextDropId by remember { mutableLongStateOf(1L) }
    var activeFallingDragId by remember { mutableStateOf<Long?>(null) }
    var activeFallingDragDelta by remember { mutableStateOf(Offset.Zero) }

    val waterSloshAnim by rememberInfiniteTransition(label = "water_slosh").animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "slosh_phase",
    )

    // Hold-water-threat timer triggers spoken scared/defiant reaction!
    LaunchedEffect(isWaterInThreatZone) {
        onWaterThreatChanged(isWaterInThreatZone)
        if (isWaterInThreatZone) {
            delay(620L)
            if (isWaterInThreatZone) {
                onWaterThreatHeldLong()
            }
        }
    }

    // Spawn and animate falling sky fuel items whenever either active flame runs low while idle
    val anyFlameLow = voiceState.fuelLevel <= 0.44f || (showDuoPair && voiceState.duoPartnerFuelLevel <= 0.44f)
    val unlockedSkyDrops = remember(preferences.ownedFlameItems) {
        FlameShopCatalog.unlockedSkyDrops(preferences.ownedFlameItems)
    }
    LaunchedEffect(anyFlameLow, voiceState.phase, unlockedSkyDrops) {
        if (!anyFlameLow || voiceState.phase != VoicePhase.IDLE) {
            return@LaunchedEffect
        }
        var spawnTimerMs = 900L
        val frameMs = 48L
        while (anyFlameLow && voiceState.phase == VoicePhase.IDLE) {
            spawnTimerMs -= frameMs
            if (spawnTimerMs <= 0L && fallingItems.size < 2) {
                val pick = Random.nextFloat()
                val kind = if (unlockedSkyDrops.isNotEmpty() && pick > 0.56f) {
                    unlockedSkyDrops[Random.nextInt(unlockedSkyDrops.size)]
                } else {
                    when {
                        pick < 0.34f -> FuelDropKind.PAPER
                        pick < 0.62f -> FuelDropKind.TWIG
                        else -> FuelDropKind.LOG
                    }
                }
                fallingItems.add(
                    FallingFuelInstance(
                        id = nextDropId++,
                        kind = kind,
                        xFraction = 0.14f + Random.nextFloat() * 0.72f,
                        yFraction = -0.06f,
                        driftPhase = Random.nextFloat() * 6.28f,
                        speedPerSec = when (kind) {
                            FuelDropKind.PAPER -> 0.085f
                            FuelDropKind.TWIG -> 0.125f
                            FuelDropKind.LOG -> 0.155f
                            FuelDropKind.CHARCOAL -> 0.165f
                            FuelDropKind.RESIN_OIL -> 0.145f
                            FuelDropKind.SUPER_COAL -> 0.180f
                        },
                        rotationDeg = -22f + Random.nextFloat() * 44f,
                    ),
                )
                spawnTimerMs = 3600L + Random.nextLong(1800L)
            }
            val dt = frameMs / 1000f
            for (i in fallingItems.indices.reversed()) {
                val item = fallingItems[i]
                if (!item.isDragging) {
                    val nextY = item.yFraction + item.speedPerSec * dt
                    if (nextY > 1.06f) {
                        fallingItems.removeAt(i)
                    } else {
                        fallingItems[i] = item.copy(
                            yFraction = nextY,
                            driftPhase = item.driftPhase + dt * 2.4f,
                            rotationDeg = item.rotationDeg + sin(item.driftPhase.toDouble()).toFloat() * 0.55f,
                        )
                    }
                }
            }
            delay(frameMs)
        }
    }

    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val effectiveMood = when {
        voiceState.waterThreatMode == WaterThreatMode.SCARED -> FlameMood.CUTE
        voiceState.waterThreatMode == WaterThreatMode.DEFIANT -> FlameMood.ANGRY
        isWoodNearFlame -> FlameMood.HAPPY
        else -> voiceState.mood
    }
    val palette = remember(effectiveMood) { flamePaletteForMood(effectiveMood) }
    val animatedBgTint by animateColorAsState(
        targetValue = palette.bgTint,
        animationSpec = tween(durationMillis = 480),
        label = "voice_bg_tint",
    )

    val fallbackSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                onSubmitText(spoken)
            }
        }
    }

    val explanationLangCode = remember(preferences.nativeLanguage, preferences.explanationLanguage) {
        preferences.effectiveExplanationLanguageCode()
    }
    val micLangTag = if (voiceState.micUsesNativeLanguage) {
        when (explanationLangCode.lowercase()) {
            "pt" -> "pt-BR"
            "en" -> "en-US"
            else -> explanationLangCode
        }
    } else {
        targetLang.bcp47
    }
    val micShortLabel = remember(micLangTag) {
        micLangTag.substringBefore('-').uppercase()
    }

    val startVoiceWithFallback: () -> Unit = {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            onStartListening()
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, micLangTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, micLangTag)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale em $micShortLabel…")
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                runCatching { fallbackSpeechLauncher.launch(intent) }
                    .onFailure { onStartListening() }
            } else {
                onStartListening()
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startVoiceWithFallback() else onPermissionDenied()
    }

    val requestStartVoice: () -> Unit = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startVoiceWithFallback()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Hands-free auto-open mic when the always-open toggle is enabled (no tap required).
    var triedAutoMicPerm by remember(preferences.alwaysOpenMicEnabled) { mutableStateOf(false) }
    LaunchedEffect(
        preferences.alwaysOpenMicEnabled,
        voiceState.phase,
        showTypeBox,
        showControlsSheet,
        showLanguagePicker,
        voiceState.errorMessage,
    ) {
        if (!preferences.alwaysOpenMicEnabled) return@LaunchedEffect
        if (voiceState.phase != VoicePhase.IDLE) return@LaunchedEffect
        if (showTypeBox || showControlsSheet || showLanguagePicker) return@LaunchedEffect
        if (voiceState.errorMessage != null) return@LaunchedEffect
        delay(220L)
        if (!preferences.alwaysOpenMicEnabled || voiceState.phase != VoicePhase.IDLE) return@LaunchedEffect
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startVoiceWithFallback()
        } else if (!triedAutoMicPerm) {
            triedAutoMicPerm = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onFlameTap: () -> Unit = {
        when (voiceState.phase) {
            VoicePhase.IDLE -> requestStartVoice()
            VoicePhase.LISTENING -> onFinishListening()
            VoicePhase.SPEAKING -> onInterruptAndListen()
            VoicePhase.THINKING -> Unit
        }
    }

    // Minimalist full-focus dark gradient stage — only the expressive flame + subtle corner props
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D14),
                        animatedBgTint,
                        Color(0xFF090B12),
                    ),
                ),
            ),
    ) {
        val stageW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val stageH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val flameCenter = Offset(stageW / 2f, stageH / 2f)
        val flameACenter = if (showDuoPair) Offset(stageW * 0.30f, stageH / 2f) else flameCenter
        val flameBCenter = Offset(stageW * 0.70f, stageH / 2f)
        val dropRadiusPx = minOf(stageW, stageH) * if (showDuoPair) 0.27f else 0.29f
        val threatRadiusPx = minOf(stageW, stageH) * 0.45f
        val propSizeDp = 54.dp
        val propSizePx = with(density) { propSizeDp.toPx() }
        val woodHomeCenter = Offset(with(density) { 18.dp.toPx() } + propSizePx / 2f, with(density) { 16.dp.toPx() } + propSizePx / 2f)
        val waterHomeCenter = Offset(stageW - with(density) { 18.dp.toPx() } - propSizePx / 2f, with(density) { 16.dp.toPx() } + propSizePx / 2f)

        // Synced correction spotlight above the flame (shows wrong -> suggested, and stays up while repeating)
        val activeReply = voiceState.lastReply
        val hasPendingRepeat = voiceState.pendingRepeatPhrase.isNotBlank()
        val rawWrong = if (voiceState.phase == VoicePhase.LISTENING && hasPendingRepeat) "" else activeReply?.wrongPhrase.orEmpty()
        val displaySuggested = when {
            hasPendingRepeat -> voiceState.pendingRepeatPhrase
            else -> activeReply?.suggestedPhrase.orEmpty()
        }
        val onlyMinorDiff = rawWrong.isNotBlank() &&
            displaySuggested.isNotBlank() &&
            com.example.data.remote.ChispaApiClient.isRepeatAttemptMatched(rawWrong, displaySuggested)
        val displayWrong = if (onlyMinorDiff) "" else rawWrong
        val effectiveStage = when {
            hasPendingRepeat && voiceState.phase == VoicePhase.LISTENING -> CorrectionStage.SHOW_CORRECT
            else -> voiceState.correctionStage
        }
        val showSpotlight = (displaySuggested.isNotBlank() || displayWrong.isNotBlank()) &&
            voiceState.phase != VoicePhase.THINKING &&
            (effectiveStage != CorrectionStage.HIDDEN) &&
            (voiceState.phase != VoicePhase.LISTENING || hasPendingRepeat)

        // Compact lesson progress counter (e.g. 3/15) and CEFR-scaled countdown timer
        LessonProgressHud(
            session = voiceState.lessonSession,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp, start = 80.dp, end = 80.dp),
        )

        // Top Duo life bars (Chispa & Brasa) cleanly framed between corner props
        if (showDuoPair) {
            val partnerSpeakingTop = voiceState.phase == VoicePhase.SPEAKING &&
                voiceState.duoActiveSpeaker == DuoSpeaker.VOICE_B
            val primarySpeakingTop = voiceState.phase == VoicePhase.SPEAKING &&
                voiceState.duoActiveSpeaker == DuoSpeaker.VOICE_A
            DuoTopHealthBars(
                primaryName = DUO_PRIMARY_NAME,
                primaryFuel = voiceState.fuelLevel,
                primarySpeaking = primarySpeakingTop,
                partnerName = DUO_PARTNER_NAME,
                partnerFuel = voiceState.duoPartnerFuelLevel,
                partnerSpeaking = partnerSpeakingTop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(top = 56.dp, start = 80.dp, end = 80.dp)
                    .testTag("duo_top_health_bars"),
            )
        }

        val currentCefr = remember(activeLanguage.cefrLevel) {
            CefrLevel.fromCode(activeLanguage.cefrLevel)
        }
        val plannedPhrase = remember(currentCefr, preferences.masteredPhrases) {
            CefrPhrasePlan.nextPlannedPhrase(currentCefr, preferences.masteredPhrases)
        }
        val isPersonalizedPending = remember(hasPendingRepeat, voiceState.pendingRepeatPhrase, plannedPhrase.english) {
            hasPendingRepeat &&
                CefrPhrasePlan.normalizePhraseKey(voiceState.pendingRepeatPhrase) !=
                CefrPhrasePlan.normalizePhraseKey(plannedPhrase.english)
        }
        val showRepeatBanner = !showSpotlight &&
            voiceState.phase != VoicePhase.THINKING &&
            (hasPendingRepeat || plannedPhrase.english.isNotBlank())
        val bannerPhrase = if (hasPendingRepeat) voiceState.pendingRepeatPhrase else plannedPhrase.english
        val bannerHint = if (hasPendingRepeat) "" else plannedPhrase.hintPt

        AnimatedVisibility(
            visible = showSpotlight,
            enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { -it / 4 },
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp)
                .padding(top = if (showDuoPair) 118.dp else 64.dp),
        ) {
            CorrectionSpotlight(
                wrongPhrase = displayWrong,
                suggestedPhrase = displaySuggested,
                stage = effectiveStage,
                isRepeatPending = hasPendingRepeat,
                repeatAttempts = voiceState.repeatAttempts,
            )
        }

        AnimatedVisibility(
            visible = showRepeatBanner,
            enter = fadeIn(tween(240)) + slideInVertically(tween(240)) { -it / 4 },
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 78.dp)
                .padding(top = if (showDuoPair) 118.dp else 60.dp),
        ) {
            PlannedRepeatPhraseCard(
                cefrLevel = currentCefr,
                phrase = bannerPhrase,
                hintPt = bannerHint,
                repeatAttempts = voiceState.repeatAttempts,
                isActiveTarget = hasPendingRepeat,
                isPersonalizedExercise = isPersonalizedPending,
                onPracticeClick = { onFlameTap() },
            )
        }

        // Centerpiece: Large expressive flame mascot (tap to speak / send / interrupt)
        val flameScaleBoost = remember(preferences.spendableXp, preferences.equippedFlameItemId) {
            flameSizeBonusMultiplier(preferences.spendableXp, preferences.equippedFlameItemId)
        }
        val primaryAngryHappy = (voiceState.mood == FlameMood.ANGRY) &&
            (voiceState.consecutiveWins > 0 || isWoodNearFlame)
        val partnerAngryHappy = (voiceState.duoPartnerMood == FlameMood.ANGRY) &&
            (voiceState.consecutiveWins > 0 || isWoodNearPartner)

        val activeRosterSpecs = remember(preferences.activeCharacterIds, preferences.unlockedCharacterIds) {
            CharacterRoster.resolveActiveSpecs(
                activeIds = preferences.activeCharacterIds,
                unlockedIds = preferences.unlockedCharacterIds,
            )
        }
        val useRosterMultiStage = activeRosterSpecs.size >= 2

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = if (showDuoPair || useRosterMultiStage) 10.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (useRosterMultiStage) {
                val activeSpeakerId = voiceState.activeCharacterSpeakerId
                val speakerIdx = activeRosterSpecs.indexOfFirst { it.id == activeSpeakerId }
                val baseDp = if (activeRosterSpecs.size >= 3) 140f else 196f

                // Name badges strip at top of multi-character stage
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    activeRosterSpecs.forEach { spec ->
                        val isTalking = voiceState.phase == VoicePhase.SPEAKING &&
                            (activeSpeakerId == spec.id || (activeSpeakerId.isBlank() && spec.id == activeRosterSpecs.first().id))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(spec.bgTintHex).copy(alpha = if (isTalking) 0.92f else 0.56f),
                            border = BorderStroke(
                                if (isTalking) 1.5.dp else 1.dp,
                                Color(spec.midColorHex).copy(alpha = if (isTalking) 0.95f else 0.38f),
                            ),
                        ) {
                            Text(
                                text = "${spec.originFlag} ${spec.name}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isTalking) Color.White else Color.White.copy(alpha = 0.78f),
                                    fontWeight = if (isTalking) FontWeight.Bold else FontWeight.Medium,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("roster_flames_row"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    activeRosterSpecs.forEachIndexed { idx, spec ->
                        val isTalking = voiceState.phase == VoicePhase.SPEAKING &&
                            (activeSpeakerId == spec.id || (activeSpeakerId.isBlank() && idx == 0))
                        val charFuel = voiceState.characterFuelLevels[spec.id] ?: voiceState.fuelLevel
                        val charSize by animateDpAsState(
                            targetValue = (baseDp * flameScaleBoost * (if (isTalking) 1.09f else 0.94f)).coerceIn(118f, 248f).dp,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 150f),
                            label = "roster_size_${spec.id}",
                        )
                        val gazeOffset = when {
                            dragEyeTarget != null -> dragEyeTarget
                            voiceState.duoTalkingToEachOther && speakerIdx >= 0 && speakerIdx != idx -> {
                                Offset(if (speakerIdx > idx) 0.9f else -0.9f, -0.02f)
                            }
                            else -> null
                        }
                        ExpressiveFlameMascot(
                            phase = if (isTalking) VoicePhase.SPEAKING else VoicePhase.IDLE,
                            mood = if (isTalking && voiceState.mood == FlameMood.NEUTRAL) FlameMood.ANGRY else voiceState.mood,
                            audioLevel = if (isTalking) voiceState.audioLevel.coerceAtLeast(0.32f) else 0.04f,
                            flameEnergy = if (isTalking) voiceState.flameEnergy.coerceAtLeast(1.02f) else voiceState.flameEnergy * 0.88f,
                            fuelLevel = charFuel,
                            glancingAtFuel = false,
                            sparkBurstToken = if (isTalking) voiceState.sparkBurstToken else 0,
                            splashEffectToken = if (idx == 0) voiceState.splashEffectToken else 0,
                            waterThreatMode = if (idx == 0) voiceState.waterThreatMode else WaterThreatMode.NONE,
                            woodHoverActive = isWoodNearFlame && idx == 0,
                            dragTargetOffset = gazeOffset,
                            size = charSize,
                            customPalette = flamePaletteForCharacter(spec),
                            customEyeStyle = spec.eyeStyle,
                            isAngryHappy = primaryAngryHappy,
                            onClick = onFlameTap,
                            modifier = Modifier
                                .padding(horizontal = if (activeRosterSpecs.size >= 3) 0.dp else 4.dp)
                                .testTag(if (idx == 0) "voice_orb_button" else "roster_orb_${spec.id}"),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = voiceState.lastBanterLine.isNotBlank(),
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(240)),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .padding(horizontal = 12.dp)
                            .testTag("silence_banter_subtitle"),
                    ) {
                        Text(
                            text = voiceState.lastBanterLine,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFFEF08A),
                                fontWeight = FontWeight.SemiBold,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            } else if (showDuoPair) {
                val fuelDiff = voiceState.fuelLevel - voiceState.duoPartnerFuelLevel
                val sizeA by animateDpAsState(
                    targetValue = ((232f + (voiceState.fuelLevel - 0.5f) * 38f + fuelDiff * 28f) * flameScaleBoost).coerceIn(150f, 302f).dp,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 140f),
                    label = "duo_size_a",
                )
                val sizeB by animateDpAsState(
                    targetValue = ((232f + (voiceState.duoPartnerFuelLevel - 0.5f) * 38f - fuelDiff * 28f) * flameScaleBoost).coerceIn(150f, 302f).dp,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 140f),
                    label = "duo_size_b",
                )
                val partnerSpeaking = voiceState.phase == VoicePhase.SPEAKING &&
                    voiceState.duoActiveSpeaker == DuoSpeaker.VOICE_B
                val primaryPhase = if (partnerSpeaking) VoicePhase.IDLE else voiceState.phase
                val primaryAudio = if (partnerSpeaking) 0.04f else voiceState.audioLevel
                val partnerPhase = if (partnerSpeaking) VoicePhase.SPEAKING else VoicePhase.IDLE
                val partnerAudio = if (partnerSpeaking) voiceState.audioLevel else 0.03f

                val isTalkingToEachOther = voiceState.phase == VoicePhase.SPEAKING &&
                    voiceState.duoTalkingToEachOther &&
                    dragEyeTarget == null
                val gazeAX by animateFloatAsState(
                    targetValue = if (isTalkingToEachOther) 0.94f else 0f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 180f),
                    label = "duo_gaze_a",
                )
                val gazeBX by animateFloatAsState(
                    targetValue = if (isTalkingToEachOther) -0.94f else 0f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 180f),
                    label = "duo_gaze_b",
                )
                val primaryEyeTarget = dragEyeTarget ?: if (gazeAX != 0f) Offset(gazeAX, -0.02f) else null
                val partnerEyeTarget = dragEyeTarget ?: if (gazeBX != 0f) Offset(gazeBX, -0.02f) else null

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duo_flames_row"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    ExpressiveFlameMascot(
                        phase = primaryPhase,
                        mood = voiceState.mood,
                        audioLevel = primaryAudio,
                        flameEnergy = voiceState.flameEnergy,
                        fuelLevel = voiceState.fuelLevel,
                        glancingAtFuel = voiceState.glancingAtFuel && !isTalkingToEachOther,
                        sparkBurstToken = voiceState.sparkBurstToken,
                        splashEffectToken = voiceState.splashEffectToken,
                        waterThreatMode = if (!isWaterNearPartner) voiceState.waterThreatMode else WaterThreatMode.NONE,
                        woodHoverActive = isWoodNearFlame && !isWoodNearPartner,
                        dragTargetOffset = primaryEyeTarget,
                        size = sizeA,
                        variant = FlameCharacterVariant.PRIMARY,
                        isAngryHappy = primaryAngryHappy,
                        onClick = onFlameTap,
                        modifier = Modifier
                            .offset(x = 18.dp)
                            .testTag("voice_orb_button"),
                    )

                    ExpressiveFlameMascot(
                        phase = partnerPhase,
                        mood = voiceState.duoPartnerMood,
                        audioLevel = partnerAudio,
                        flameEnergy = voiceState.duoPartnerEnergy,
                        fuelLevel = voiceState.duoPartnerFuelLevel,
                        glancingAtFuel = voiceState.duoPartnerFuelLevel <= 0.36f && !partnerSpeaking && !isTalkingToEachOther,
                        sparkBurstToken = voiceState.duoPartnerSparkBurstToken,
                        splashEffectToken = voiceState.duoPartnerSplashEffectToken,
                        waterThreatMode = if (isWaterNearPartner && isWaterInThreatZone) WaterThreatMode.DEFIANT else WaterThreatMode.NONE,
                        woodHoverActive = isWoodNearPartner,
                        dragTargetOffset = partnerEyeTarget,
                        size = sizeB,
                        variant = FlameCharacterVariant.PARTNER,
                        isAngryHappy = partnerAngryHappy,
                        onClick = onFlameTap,
                        modifier = Modifier
                            .offset(x = (-18).dp)
                            .testTag("voice_partner_orb_button"),
                    )
                }
            } else {
                val soloSpec = activeRosterSpecs.first()
                val soloSize by animateDpAsState(
                    targetValue = (304f * flameScaleBoost * (0.88f + voiceState.fuelLevel * 0.16f)).coerceIn(236f, 362f).dp,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 140f),
                    label = "solo_flame_size",
                )
                ExpressiveFlameMascot(
                    phase = voiceState.phase,
                    mood = voiceState.mood,
                    audioLevel = voiceState.audioLevel,
                    flameEnergy = voiceState.flameEnergy,
                    fuelLevel = voiceState.fuelLevel,
                    glancingAtFuel = voiceState.glancingAtFuel,
                    sparkBurstToken = voiceState.sparkBurstToken,
                    splashEffectToken = voiceState.splashEffectToken,
                    waterThreatMode = voiceState.waterThreatMode,
                    woodHoverActive = isWoodNearFlame,
                    dragTargetOffset = dragEyeTarget,
                    size = soloSize,
                    customPalette = if (soloSpec.id != "chispa") flamePaletteForCharacter(soloSpec) else null,
                    customEyeStyle = soloSpec.eyeStyle,
                    isAngryHappy = primaryAngryHappy,
                    onClick = onFlameTap,
                    modifier = Modifier.testTag("voice_orb_button"),
                )

                // Small fuel bar directly underneath the flame so anxious glances point right at it!
                FlameFuelBar(
                    fuelLevel = voiceState.fuelLevel,
                    glancingAtFuel = voiceState.glancingAtFuel,
                    modifier = Modifier.testTag("flame_fuel_bar"),
                )
            }

            // Instant cheeky reaction caption when interacting with water, firewood, or low fuel
            AnimatedVisibility(
                visible = voiceState.propCaption.isNotBlank(),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(260)),
            ) {
                Text(
                    text = voiceState.propCaption,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = palette.spark.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Medium,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .padding(horizontal = 12.dp),
                )
            }

            // Status & loading progress moved to bottom bar right above the character showcase icon
            // so the flame(s) get maximum visual breathing room in the center stage.

            if (preferences.showVoiceLatencyDebug) {
                voiceState.lastVoiceMetrics?.let { metrics ->
                    Text(
                        text = metrics.toCompactBadge(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.spark.copy(alpha = 0.72f),
                            fontFamily = MonoFontFamily,
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("foguinho_latency_badge"),
                    )
                }
            }
        }

        // Falling sky fuel items (paper, twig, log) when fuel is low — drag any item onto the flame!
        fallingItems.forEach { item ->
            val isThisDragged = activeFallingDragId == item.id
            val swayPx = sin(item.driftPhase.toDouble()).toFloat() * with(density) { 14.dp.toPx() }
            val baseX = item.xFraction * stageW + swayPx
            val baseY = item.yFraction * stageH
            val drawX = baseX + if (isThisDragged) activeFallingDragDelta.x else 0f
            val drawY = baseY + if (isThisDragged) activeFallingDragDelta.y else 0f

            Box(
                modifier = Modifier
                    .offset { IntOffset((drawX - propSizePx / 2f).roundToInt(), (drawY - propSizePx / 2f).roundToInt()) }
                    .pointerInput(item.id) {
                        detectDragGestures(
                            onDragStart = {
                                activeFallingDragId = item.id
                                activeFallingDragDelta = Offset.Zero
                                val idx = fallingItems.indexOfFirst { it.id == item.id }
                                if (idx >= 0) fallingItems[idx] = fallingItems[idx].copy(isDragging = true)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                activeFallingDragDelta += dragAmount
                                val pos = Offset(baseX + activeFallingDragDelta.x, baseY + activeFallingDragDelta.y)
                                val distA = hypot(pos.x - flameACenter.x, pos.y - flameACenter.y)
                                val distB = if (showDuoPair) hypot(pos.x - flameBCenter.x, pos.y - flameBCenter.y) else Float.MAX_VALUE
                                val targetPartner = showDuoPair && distB < distA
                                val nearestCenter = if (targetPartner) flameBCenter else flameACenter
                                val nearestDist = if (targetPartner) distB else distA
                                isWoodNearFlame = nearestDist <= threatRadiusPx && !targetPartner
                                isWoodNearPartner = nearestDist <= threatRadiusPx && targetPartner
                                dragEyeTarget = Offset(
                                    ((pos.x - nearestCenter.x) / (stageW * 0.45f)).coerceIn(-1f, 1f),
                                    ((pos.y - nearestCenter.y) / (stageH * 0.45f)).coerceIn(-1f, 1f),
                                )
                            },
                            onDragEnd = {
                                val pos = Offset(baseX + activeFallingDragDelta.x, baseY + activeFallingDragDelta.y)
                                val distA = hypot(pos.x - flameACenter.x, pos.y - flameACenter.y)
                                val distB = if (showDuoPair) hypot(pos.x - flameBCenter.x, pos.y - flameBCenter.y) else Float.MAX_VALUE
                                val targetPartner = showDuoPair && distB < distA
                                val nearestDist = if (targetPartner) distB else distA
                                if (nearestDist <= dropRadiusPx) {
                                    if (targetPartner) onFeedFuelToPartner(item.kind) else onFeedFuel(item.kind)
                                    fallingItems.removeAll { it.id == item.id }
                                } else {
                                    val idx = fallingItems.indexOfFirst { it.id == item.id }
                                    if (idx >= 0) fallingItems[idx] = fallingItems[idx].copy(isDragging = false)
                                }
                                activeFallingDragId = null
                                activeFallingDragDelta = Offset.Zero
                                isWoodNearFlame = false
                                isWoodNearPartner = false
                                dragEyeTarget = null
                            },
                            onDragCancel = {
                                val idx = fallingItems.indexOfFirst { it.id == item.id }
                                if (idx >= 0) fallingItems[idx] = fallingItems[idx].copy(isDragging = false)
                                activeFallingDragId = null
                                activeFallingDragDelta = Offset.Zero
                                isWoodNearFlame = false
                                isWoodNearPartner = false
                                dragEyeTarget = null
                            },
                        )
                    },
            ) {
                FallingFuelArt(
                    kind = item.kind,
                    rotationDeg = if (isThisDragged) 0f else item.rotationDeg,
                    isDragging = isThisDragged,
                )
            }
        }

        // Top-Left corner: Draggable Firewood / equipped shop item ("Lenha" / "Carvão" / etc.)
        val equippedDropKind = remember(preferences.equippedFlameItemId) {
            when (preferences.equippedFlameItemId) {
                "CHARCOAL" -> FuelDropKind.CHARCOAL
                "RESIN_OIL" -> FuelDropKind.RESIN_OIL
                "SUPER_COAL" -> FuelDropKind.SUPER_COAL
                else -> FuelDropKind.LOG
            }
        }
        FirewoodPropArt(
            size = propSizeDp,
            highlightGlow = voiceState.fuelLevel < 0.36f || woodDragging,
            tiltDeg = if (woodDragging) (woodDragDelta.x * 0.06f).coerceIn(-25f, 25f) else 0f,
            equippedItemId = preferences.equippedFlameItemId,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 18.dp, top = 16.dp)
                .offset { IntOffset(woodDragDelta.x.roundToInt(), woodDragDelta.y.roundToInt()) }
                .testTag("firewood_prop")
                .pointerInput(stageW, stageH, showDuoPair, equippedDropKind) {
                    detectDragGestures(
                        onDragStart = {
                            woodDragging = true
                            woodDragDelta = Offset.Zero
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            woodDragDelta += dragAmount
                            val pos = woodHomeCenter + woodDragDelta
                            val distA = hypot(pos.x - flameACenter.x, pos.y - flameACenter.y)
                            val distB = if (showDuoPair) hypot(pos.x - flameBCenter.x, pos.y - flameBCenter.y) else Float.MAX_VALUE
                            val targetPartner = showDuoPair && distB < distA
                            val nearestCenter = if (targetPartner) flameBCenter else flameACenter
                            val nearestDist = if (targetPartner) distB else distA
                            isWoodNearFlame = nearestDist <= threatRadiusPx && !targetPartner
                            isWoodNearPartner = nearestDist <= threatRadiusPx && targetPartner
                            dragEyeTarget = Offset(
                                ((pos.x - nearestCenter.x) / (stageW * 0.45f)).coerceIn(-1f, 1f),
                                ((pos.y - nearestCenter.y) / (stageH * 0.45f)).coerceIn(-1f, 1f),
                            )
                        },
                        onDragEnd = {
                            val pos = woodHomeCenter + woodDragDelta
                            val distA = hypot(pos.x - flameACenter.x, pos.y - flameACenter.y)
                            val distB = if (showDuoPair) hypot(pos.x - flameBCenter.x, pos.y - flameBCenter.y) else Float.MAX_VALUE
                            val targetPartner = showDuoPair && distB < distA
                            val nearestDist = if (targetPartner) distB else distA
                            if (nearestDist <= dropRadiusPx) {
                                if (targetPartner) onFeedFuelToPartner(equippedDropKind) else onFeedFuel(equippedDropKind)
                            }
                            woodDragging = false
                            woodDragDelta = Offset.Zero
                            isWoodNearFlame = false
                            isWoodNearPartner = false
                            dragEyeTarget = null
                        },
                        onDragCancel = {
                            woodDragging = false
                            woodDragDelta = Offset.Zero
                            isWoodNearFlame = false
                            isWoodNearPartner = false
                            dragEyeTarget = null
                        },
                    )
                },
        )

        // Top-Right corner: Draggable Water Cup ("Copo de água") — threaten or splash to intensify personality!
        WaterCupPropArt(
            size = propSizeDp,
            tiltDeg = if (waterDragging) (-22f - (waterDragDelta.y * 0.05f)).coerceIn(-55f, 18f) else 0f,
            isPouring = isWaterInThreatZone,
            sloshPhase = waterSloshAnim,
            highlightThreat = isWaterInThreatZone,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 18.dp, top = 16.dp)
                .offset { IntOffset(waterDragDelta.x.roundToInt(), waterDragDelta.y.roundToInt()) }
                .testTag("water_cup_prop")
                .pointerInput(stageW, stageH, showDuoPair) {
                    detectDragGestures(
                        onDragStart = {
                            waterDragging = true
                            waterDragDelta = Offset.Zero
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            waterDragDelta += dragAmount
                            val pos = waterHomeCenter + waterDragDelta
                            val distA = hypot(pos.x - flameACenter.x, pos.y - flameACenter.y)
                            val distB = if (showDuoPair) hypot(pos.x - flameBCenter.x, pos.y - flameBCenter.y) else Float.MAX_VALUE
                            val targetPartner = showDuoPair && distB < distA
                            val nearestCenter = if (targetPartner) flameBCenter else flameACenter
                            val nearestDist = if (targetPartner) distB else distA
                            isWaterInThreatZone = nearestDist <= threatRadiusPx
                            isWaterNearPartner = targetPartner && nearestDist <= threatRadiusPx
                            dragEyeTarget = Offset(
                                ((pos.x - nearestCenter.x) / (stageW * 0.45f)).coerceIn(-1f, 1f),
                                ((pos.y - nearestCenter.y) / (stageH * 0.45f)).coerceIn(-1f, 1f),
                            )
                        },
                        onDragEnd = {
                            val pos = waterHomeCenter + waterDragDelta
                            val distA = hypot(pos.x - flameACenter.x, pos.y - flameACenter.y)
                            val distB = if (showDuoPair) hypot(pos.x - flameBCenter.x, pos.y - flameBCenter.y) else Float.MAX_VALUE
                            val targetPartner = showDuoPair && distB < distA
                            val nearestDist = if (targetPartner) distB else distA
                            if (nearestDist <= dropRadiusPx) {
                                if (targetPartner) onSplashWaterOnPartner() else onSplashWater()
                            }
                            waterDragging = false
                            waterDragDelta = Offset.Zero
                            isWaterInThreatZone = false
                            isWaterNearPartner = false
                            dragEyeTarget = null
                        },
                        onDragCancel = {
                            waterDragging = false
                            waterDragDelta = Offset.Zero
                            isWaterInThreatZone = false
                            isWaterNearPartner = false
                            dragEyeTarget = null
                        },
                    )
                },
        )

        // Minimal expandable handle + explicit Mic Language toggle at bottom,
        // with compact status/thinking progress positioned directly above the showcase icon.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (voiceState.phase == VoicePhase.THINKING) {
                ThinkingCountdownCaption(
                    countdownSec = voiceState.thinkingCountdownSec,
                    progress = voiceState.thinkingProgress,
                    stageLabel = voiceState.thinkingStageLabel,
                    accentColor = palette.mid,
                )
            } else {
                Text(
                    text = when (voiceState.phase) {
                        VoicePhase.IDLE -> when {
                            voiceState.waterThreatMode == WaterThreatMode.SCARED -> "Ei… não joga água!"
                            voiceState.waterThreatMode == WaterThreatMode.DEFIANT -> "Acha que tenho medo?"
                            isWoodNearFlame -> "Isso! Solta a lenha aqui!"
                            voiceState.fuelLevel < 0.25f -> "Fogo apagando… arraste lenha ou fale"
                            preferences.alwaysOpenMicEnabled -> "Mic sempre aberto — fale direto"
                            voiceState.mood == FlameMood.HAPPY -> "Toque no fogo para continuar"
                            voiceState.mood == FlameMood.ANGRY -> "Toque no fogo e tente de novo"
                            voiceState.mood == FlameMood.SAD -> "Toque no fogo quando estiver pronto"
                            voiceState.mood == FlameMood.DISGUST -> "Ai… toque no fogo para corrigir"
                            voiceState.mood == FlameMood.CURIOUS -> "Hum… toque no fogo para explicar"
                            voiceState.mood == FlameMood.CUTE -> "Toque no fogo ou jogue lenha"
                            else -> "Toque no fogo para falar"
                        }
                        VoicePhase.LISTENING -> "Ouvindo… toque no fogo para enviar"
                        VoicePhase.SPEAKING -> "Toque para interromper"
                        VoicePhase.THINKING -> ""
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (voiceState.phase == VoicePhase.IDLE && voiceState.fuelLevel < 0.25f) {
                            Color(0xFFFF8A7A)
                        } else {
                            Color.White.copy(alpha = 0.62f)
                        },
                        fontWeight = FontWeight.Medium,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { onToggleAlwaysOpenMic(!preferences.alwaysOpenMicEnabled) },
                shape = RoundedCornerShape(999.dp),
                color = if (preferences.alwaysOpenMicEnabled) {
                    ChispaSpark.copy(alpha = 0.28f)
                } else {
                    Color.White.copy(alpha = 0.08f)
                },
                border = BorderStroke(
                    1.dp,
                    if (preferences.alwaysOpenMicEnabled) {
                        ChispaSpark.copy(alpha = 0.85f)
                    } else {
                        Color.White.copy(alpha = 0.14f)
                    },
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("always_open_mic_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = if (preferences.alwaysOpenMicEnabled) {
                            "Desativar microfone sempre aberto"
                        } else {
                            "Ativar microfone sempre aberto"
                        },
                        tint = if (preferences.alwaysOpenMicEnabled) Color(0xFFFFD099) else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (preferences.alwaysOpenMicEnabled) "Aberto" else "Auto",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (preferences.alwaysOpenMicEnabled) Color(0xFFFFE4C4) else Color.White.copy(alpha = 0.78f),
                        ),
                    )
                }
            }

            Surface(
                onClick = onToggleMicLanguage,
                shape = RoundedCornerShape(999.dp),
                color = if (voiceState.micUsesNativeLanguage) {
                    Color(0xFF14532D).copy(alpha = 0.55f)
                } else {
                    Color.White.copy(alpha = 0.08f)
                },
                border = BorderStroke(
                    1.dp,
                    if (voiceState.micUsesNativeLanguage) {
                        Color(0xFF4ADE80).copy(alpha = 0.65f)
                    } else {
                        Color.White.copy(alpha = 0.14f)
                    },
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("mic_language_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "Alternar idioma do microfone",
                        tint = if (voiceState.micUsesNativeLanguage) Color(0xFF86EFAC) else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = micShortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (voiceState.micUsesNativeLanguage) Color(0xFF86EFAC) else Color.White.copy(alpha = 0.85f),
                        ),
                    )
                }
            }

            Surface(
                onClick = { showCharacterShowcase = true },
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF0E7490).copy(alpha = 0.42f),
                border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.48f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("character_showcase_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Default.Groups,
                        contentDescription = "Abrir vitrine de personagens",
                        tint = Color(0xFF67E8F9),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${preferences.activeCharacterIds.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFCFFAFE),
                        ),
                    )
                }
            }

            Surface(
                onClick = { showShopSheet = true },
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF7C2D12).copy(alpha = 0.42f),
                border = BorderStroke(1.dp, Color(0xFFFDBA74).copy(alpha = 0.48f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("xp_shop_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Default.LocalFireDepartment,
                        contentDescription = "Abrir loja de XP",
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${preferences.spendableXp}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFEF08A),
                        ),
                    )
                }
            }

            Surface(
                onClick = { showControlsSheet = true },
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("expand_controls_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.ExpandLess,
                        contentDescription = "Abrir controles",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Controles",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White.copy(alpha = 0.72f),
                        ),
                    )
                }
            }
        }
        }

        // Error banner drawn above all stage layers so TTS/mic errors are always visible
        if (voiceState.errorMessage != null && !dismissedError) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                InlineErrorBanner(
                    message = voiceState.errorMessage,
                    onDismiss = { dismissedError = true },
                )
            }
        }

        // Animated "Parabéns" + rising "+XP" celebration pop on correct answers
        LessonXpRewardOverlay(
            toast = voiceState.rewardToast,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 176.dp, start = 24.dp, end = 24.dp),
        )

        // End-of-lesson wrap-up summary, casual tutor banter, waiting music & next lesson CTA
        LessonWrapUpOverlay(
            session = voiceState.lessonSession,
            onStartNextLesson = onStartNextLesson,
            onToggleAmbientMusicMute = onToggleLessonMusicMute,
            modifier = Modifier.align(Alignment.Center),
        )
    }

    // All secondary controls, transcript, feedback cards, Type input, Modo Conversa, Settings & Progress
    if (showControlsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showControlsSheet = false },
            sheetState = sheetState,
            containerColor = ChispaCream,
            contentColor = ChispaInk,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top quick bar: language, roast, progress, settings
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LanguageFlagButton(
                        languageCode = activeLanguage.code,
                        cefrLevel = activeLanguage.cefrLevel,
                        onClick = { showLanguagePicker = true },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            onClick = onCycleRoast,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("roast_intensity_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaSparkSoft,
                            border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(preferences.roastIntensity.emoji)
                                Text(
                                    text = preferences.roastIntensity.title,
                                    style = MaterialTheme.typography.labelMedium.copy(color = ChispaSparkDark),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                showControlsSheet = false
                                onNavigate(AppRoute.PROGRESS)
                            },
                            modifier = Modifier.testTag("open_progress_button"),
                        ) {
                            Icon(Icons.Default.BarChart, contentDescription = "Progress", tint = ChispaInk)
                        }
                        IconButton(
                            onClick = {
                                showControlsSheet = false
                                onNavigate(AppRoute.SETTINGS)
                            },
                            modifier = Modifier.testTag("open_settings_button"),
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ChispaInk)
                        }
                    }
                }

                // XP / Streak chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = targetLang.name,
                        style = MaterialTheme.typography.titleSmall.copy(color = ChispaInkSecondary),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ChispaSurface,
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = ChispaSpark,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${activeLanguage.streakDays}d · ${activeLanguage.xpTotal} XP",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    color = ChispaSparkDark,
                                ),
                            )
                        }
                    }
                }

                // Active Situation / Grammar continuation banners
                voiceState.activeSituation?.let { sit ->
                    ChispaCard(
                        containerColor = ChispaSparkSoft,
                        borderColor = ChispaSpark.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ROLEPLAY · ${sit.title}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        color = ChispaSparkDark,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(sit.objective, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                            }
                            IconButton(onClick = onClearSituation) {
                                Icon(Icons.Default.Close, contentDescription = "End roleplay", tint = ChispaSparkDark)
                            }
                        }
                    }
                }

                voiceState.activeGrammarContext?.let { gram ->
                    ChispaCard(
                        containerColor = ChispaInfoSoft,
                        borderColor = ChispaInfo.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GRAMÁTICA · ${gram.topicTitle} (${gram.score}/${gram.totalQuestions})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        color = ChispaInfo,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(gram.summary, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                            }
                            IconButton(onClick = onClearGrammarContext) {
                                Icon(Icons.Default.Close, contentDescription = "Close grammar context", tint = ChispaInfo)
                            }
                        }
                    }
                }

                // Modo Conversa toggle
                ChispaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = if (preferences.conversationModeEnabled) ChispaSpark else ChispaInkSecondary,
                            )
                            Column {
                                Text("Modo Conversa", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (preferences.conversationModeEnabled) {
                                        "Contínuo: auto-envio e interrupção ao falar"
                                    } else {
                                        "Turno a turno tocando no fogo"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                )
                            }
                        }
                        Switch(
                            checked = preferences.conversationModeEnabled,
                            onCheckedChange = onToggleConversationMode,
                            modifier = Modifier.testTag("conversation_mode_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }
                }

                // Mic sempre aberto (hands-free) toggle
                ChispaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (preferences.alwaysOpenMicEnabled) ChispaSpark else ChispaInkSecondary,
                            )
                            Column {
                                Text("Mic sempre aberto", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (preferences.alwaysOpenMicEnabled) {
                                        "Abre sozinho e escuta sem precisar clicar"
                                    } else {
                                        "Clique no fogo para começar a falar"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                )
                            }
                        }
                        Switch(
                            checked = preferences.alwaysOpenMicEnabled,
                            onCheckedChange = onToggleAlwaysOpenMic,
                            modifier = Modifier.testTag("always_open_mic_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }
                }

                // Mute voice cue/beep sounds toggle (enabled/muted by default)
                ChispaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.VolumeOff,
                                contentDescription = null,
                                tint = if (preferences.muteVoiceCueSounds) ChispaSpark else ChispaInkSecondary,
                            )
                            Column {
                                Text("Mutar sons do áudio de voz", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (preferences.muteVoiceCueSounds) {
                                        "Bipes de início/fim do microfone silenciados"
                                    } else {
                                        "Bipes de início/fim do microfone ativos"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                )
                            }
                        }
                        Switch(
                            checked = preferences.muteVoiceCueSounds,
                            onCheckedChange = onToggleMuteVoiceCueSounds,
                            modifier = Modifier.testTag("mute_voice_cue_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }
                }

                // Speak / Type / End buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (voiceState.phase == VoicePhase.LISTENING || voiceState.phase == VoicePhase.SPEAKING) {
                        Button(
                            onClick = {
                                showControlsSheet = false
                                if (voiceState.phase == VoicePhase.SPEAKING) onInterruptAndListen()
                                else onFinishListening()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("voice_primary_action"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (voiceState.phase == VoicePhase.SPEAKING) "Interromper" else "Enviar Voz")
                        }
                        if (voiceState.conversationSessionActive) {
                            OutlinedButton(
                                onClick = {
                                    onEndConversation()
                                    showControlsSheet = false
                                },
                                modifier = Modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("end_conversation_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ChispaBorder),
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = "Encerrar conversa", tint = ChispaInk)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("End", color = ChispaInk)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                showControlsSheet = false
                                requestStartVoice()
                            },
                            enabled = voiceState.phase != VoicePhase.THINKING,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("speak_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speak")
                        }
                    }

                    OutlinedButton(
                        onClick = { showTypeBox = !showTypeBox },
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("toggle_type_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = null, tint = ChispaInk)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Type", color = ChispaInk)
                    }
                }

                // Inline Type box
                AnimatedVisibility(visible = showTypeBox) {
                    ChispaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = typedInput,
                                onValueChange = { typedInput = it },
                                placeholder = { Text("Digite em ${targetLang.nameEn}…") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_type_input"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                            )
                            IconButton(
                                onClick = {
                                    if (typedInput.isNotBlank()) {
                                        val toSend = typedInput
                                        typedInput = ""
                                        showTypeBox = false
                                        showControlsSheet = false
                                        onSubmitText(toSend)
                                    }
                                },
                                modifier = Modifier.testTag("voice_type_send"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar texto", tint = ChispaSpark)
                            }
                        }
                    }
                }

                // Last transcript & structured reply cards (with Ouvir & Salvar card)
                if (voiceState.partialTranscript.isNotBlank()) {
                    Text(
                        text = "Transcrição ao vivo: \"${voiceState.partialTranscript}\"",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                    )
                }

                if (voiceState.lastUserUtterance.isNotBlank()) {
                    Text(
                        text = "Você: \"${voiceState.lastUserUtterance}\"",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                voiceState.lastReply?.let { reply ->
                    StructuredReplyCards(
                        correction = reply.correction,
                        roast = reply.roast,
                        nextChallenge = reply.nextChallenge,
                        isPlaceholder = reply.isPlaceholder,
                        onReplay = {
                            onReplayLastReply()
                            showControlsSheet = false
                        },
                        onSaveFlashcard = {
                            onSaveFlashcard(reply.correction, voiceState.lastUserUtterance)
                        },
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showCharacterShowcase) {
        CharacterShowcaseSheet(
            spendableXp = preferences.spendableXp,
            unlockedCharacterIds = preferences.unlockedCharacterIds,
            activeCharacterIds = preferences.activeCharacterIds,
            onUnlockCharacter = onUnlockCharacter,
            onUnlockTrio = onUnlockCharacterTrio,
            onToggleActiveCharacter = onToggleActiveCharacter,
            onSwapActiveCharacter = onSwapActiveCharacter,
            onDismiss = { showCharacterShowcase = false },
        )
    }

    if (showShopSheet) {
        FlameXpShopSheet(
            spendableXp = preferences.spendableXp,
            ownedItems = preferences.ownedFlameItems,
            equippedItemId = preferences.equippedFlameItemId,
            onPurchaseItem = onPurchaseFlameItem,
            onEquipItem = onEquipFlameItem,
            onDismiss = { showShopSheet = false },
        )
    }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            activeCode = activeLanguage.code,
            userLanguages = allLanguages,
            onSelect = onSwitchLanguage,
            onDismiss = { showLanguagePicker = false },
        )
    }
}

@Composable
private fun CorrectionSpotlight(
    wrongPhrase: String,
    suggestedPhrase: String,
    stage: CorrectionStage,
    isRepeatPending: Boolean = false,
    repeatAttempts: Int = 0,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("correction_spotlight"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (wrongPhrase.isNotBlank()) {
            val isDimmed = stage == CorrectionStage.SHOW_CORRECT
            val diffTokens = remember(wrongPhrase, suggestedPhrase) {
                com.example.data.remote.ChispaApiClient.computeSpokenDiffTokens(wrongPhrase, suggestedPhrase)
            }
            val missingWords = remember(wrongPhrase, suggestedPhrase) {
                if (suggestedPhrase.isNotBlank()) {
                    com.example.data.remote.ChispaApiClient.computeMissingWords(wrongPhrase, suggestedPhrase)
                } else {
                    emptyList()
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFF5A52).copy(alpha = if (isDimmed) 0.14f else 0.22f),
                border = BorderStroke(
                    width = 1.dp,
                    color = Color(0xFFFF7A70).copy(alpha = if (isDimmed) 0.28f else 0.55f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Você disse:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFFFB4AE).copy(alpha = 0.92f),
                            letterSpacing = 0.4.sp,
                        ),
                    )
                    val annotatedWrong = remember(diffTokens, isDimmed) {
                        androidx.compose.ui.text.buildAnnotatedString {
                            diffTokens.forEachIndexed { idx, tok ->
                                if (idx > 0) append(" ")
                                if (tok.isWrong) {
                                    pushStyle(
                                        androidx.compose.ui.text.SpanStyle(
                                            color = Color(0xFFFF8A80),
                                            fontWeight = FontWeight.ExtraBold,
                                            textDecoration = TextDecoration.LineThrough,
                                        ),
                                    )
                                    append(tok.text)
                                    pop()
                                } else {
                                    pushStyle(
                                        androidx.compose.ui.text.SpanStyle(
                                            color = Color.White.copy(alpha = if (isDimmed) 0.65f else 0.85f),
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    )
                                    append(tok.text)
                                    pop()
                                }
                            }
                        }
                    }
                    Text(
                        text = annotatedWrong,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (missingWords.isNotEmpty()) {
                        Text(
                            text = "Faltou / troque por: ${missingWords.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFFDE047),
                                fontWeight = FontWeight.SemiBold,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = stage == CorrectionStage.SHOW_CORRECT && suggestedPhrase.isNotBlank(),
            enter = fadeIn(tween(320)) + slideInVertically(tween(320)) { it / 3 },
            exit = fadeOut(tween(180)),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF14532D).copy(alpha = 0.56f),
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.65f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val scaffoldWord = remember(suggestedPhrase, repeatAttempts, isRepeatPending) {
                        if (isRepeatPending && repeatAttempts >= 1) {
                            com.example.data.model.extractScaffoldingWord(suggestedPhrase, repeatAttempts - 1)
                        } else {
                            ""
                        }
                    }
                    Text(
                        text = when {
                            scaffoldWord.isNotBlank() -> "Comece por 1 palavra (depois volte à frase):"
                            isRepeatPending && repeatAttempts >= 1 -> "Repita em voz alta (tentativa ${repeatAttempts + 1}):"
                            isRepeatPending -> "Repita em voz alta:"
                            else -> "Diga assim:"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (scaffoldWord.isNotBlank()) Color(0xFFFDE047) else Color(0xFF86EFAC),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        ),
                        textAlign = TextAlign.Center,
                    )
                    if (scaffoldWord.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = scaffoldWord,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = Color(0xFFFEF08A),
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = suggestedPhrase,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FlameFuelBar(
    fuelLevel: Float,
    glancingAtFuel: Boolean,
    modifier: Modifier = Modifier,
) {
    val clamped = fuelLevel.coerceIn(0f, 1f)
    val smoothFuel by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 480),
        label = "fuel_bar_fill",
    )
    val isLow = clamped < 0.28f
    val targetColor = when {
        clamped < 0.25f -> Color(0xFFFF5A52)
        clamped < 0.52f -> Color(0xFFFFAA33)
        else -> Color(0xFF4ADE80)
    }
    val barColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 420),
        label = "fuel_bar_color",
    )

    val pulseTransition = rememberInfiniteTransition(label = "fuel_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fuel_pulse_alpha",
    )
    val glowAlpha = if (isLow || glancingAtFuel) pulseAlpha else 0.85f

    Row(
        modifier = modifier.widthIn(max = 176.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Default.LocalFireDepartment,
            contentDescription = "Combustível do fogo",
            tint = barColor.copy(alpha = glowAlpha),
            modifier = Modifier.size(16.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = if (glancingAtFuel) 0.18f else 0.10f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(smoothFuel.coerceAtLeast(0.02f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                barColor.copy(alpha = 0.72f * glowAlpha),
                                barColor.copy(alpha = glowAlpha),
                            ),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun DuoTopHealthBars(
    primaryName: String,
    primaryFuel: Float,
    primarySpeaking: Boolean,
    partnerName: String,
    partnerFuel: Float,
    partnerSpeaking: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoCharacterLifeBar(
            name = primaryName,
            fuelLevel = primaryFuel,
            isSpeaking = primarySpeaking,
            baseAccent = Color(0xFFFF9A40),
            isPartner = false,
            modifier = Modifier
                .weight(1f)
                .testTag("duo_primary_life_bar"),
        )
        DuoCharacterLifeBar(
            name = partnerName,
            fuelLevel = partnerFuel,
            isSpeaking = partnerSpeaking,
            baseAccent = Color(0xFFC084FC),
            isPartner = true,
            modifier = Modifier
                .weight(1f)
                .testTag("duo_partner_life_bar"),
        )
    }
}

@Composable
private fun DuoCharacterLifeBar(
    name: String,
    fuelLevel: Float,
    isSpeaking: Boolean,
    baseAccent: Color,
    isPartner: Boolean,
    modifier: Modifier = Modifier,
) {
    val clamped = fuelLevel.coerceIn(0f, 1f)
    val percent = (clamped * 100f).toInt()
    val smoothFuel by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 420),
        label = "duo_life_fill_$name",
    )
    val fillColor by animateColorAsState(
        targetValue = when {
            clamped < 0.25f -> Color(0xFFFF5A52)
            isPartner && clamped > 0.65f -> Color(0xFFE879F9)
            !isPartner && clamped > 0.65f -> Color(0xFF4ADE80)
            else -> baseAccent
        },
        animationSpec = tween(durationMillis = 360),
        label = "duo_life_color_$name",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSpeaking) fillColor.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f),
        animationSpec = tween(durationMillis = 220),
        label = "duo_life_border_$name",
    )
    val bgAlpha = if (isSpeaking) 0.78f else 0.56f

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E141B).copy(alpha = bgAlpha),
        border = BorderStroke(if (isSpeaking) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Vida de $name",
                        tint = fillColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isSpeaking) Color.White else Color.White.copy(alpha = 0.88f),
                            fontWeight = if (isSpeaking) FontWeight.Bold else FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        color = fillColor.copy(alpha = 0.95f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(smoothFuel.coerceAtLeast(0.03f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    fillColor.copy(alpha = 0.78f),
                                    fillColor,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun ThinkingCountdownCaption(
    countdownSec: Int,
    progress: Float,
    stageLabel: String,
    accentColor: Color,
) {
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "think_progress",
    )
    val labelText = when {
        stageLabel.startsWith("Preparando") -> "Preparando voz…"
        countdownSec > 0 -> "Respondendo em ${countdownSec}s…"
        else -> "Quase lá…"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("thinking_countdown"),
    ) {
        Text(
            text = labelText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = MonoFontFamily,
                color = Color.White.copy(alpha = 0.78f),
                fontWeight = FontWeight.Medium,
            ),
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(smoothProgress)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor.copy(alpha = 0.90f)),
            )
        }
    }
}
