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
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.UserLanguageEntity
import com.example.data.model.AppRoute
import com.example.data.model.CorrectionStage
import com.example.data.model.FlameMood
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceInteractionState
import com.example.data.model.VoicePhase
import com.example.data.model.getTargetLanguage
import com.example.ui.components.ChispaCard
import com.example.ui.components.ExpressiveFlameMascot
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.LanguageFlagButton
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.StructuredReplyCards
import com.example.ui.components.flamePaletteForMood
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
    onStartListening: () -> Unit,
    onFinishListening: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onEndConversation: () -> Unit,
    onSubmitText: (String) -> Unit,
    onReplayLastReply: () -> Unit,
    onSaveFlashcard: (String, String) -> Unit,
    onClearSituation: () -> Unit,
    onClearGrammarContext: () -> Unit,
    onPermissionDenied: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val context = LocalContext.current
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showControlsSheet by remember { mutableStateOf(false) }
    var showTypeBox by remember { mutableStateOf(false) }
    var typedInput by remember { mutableStateOf("") }
    var dismissedError by remember(voiceState.errorMessage) { mutableStateOf(false) }

    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val palette = remember(voiceState.mood) { flamePaletteForMood(voiceState.mood) }
    val animatedBgTint by animateColorAsState(
        targetValue = palette.bgTint,
        animationSpec = tween(durationMillis = 550),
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

    val startVoiceWithFallback: () -> Unit = {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            onStartListening()
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, targetLang.bcp47)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, targetLang.bcp47)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale em ${targetLang.name}…")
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

    val onFlameTap: () -> Unit = {
        when (voiceState.phase) {
            VoicePhase.IDLE -> requestStartVoice()
            VoicePhase.LISTENING -> onFinishListening()
            VoicePhase.SPEAKING -> onInterruptAndListen()
            VoicePhase.THINKING -> Unit
        }
    }

    // Minimalist full-focus dark gradient stage — only the expressive flame in the center
    Box(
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
        // Error banner appears only if an error occurs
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

        // Synced correction spotlight above the flame (shows wrong -> suggested, and stays up while repeating)
        val activeReply = voiceState.lastReply
        val hasPendingRepeat = voiceState.pendingRepeatPhrase.isNotBlank()
        val displayWrong = if (voiceState.phase == VoicePhase.LISTENING && hasPendingRepeat) "" else activeReply?.wrongPhrase.orEmpty()
        val displaySuggested = when {
            hasPendingRepeat -> voiceState.pendingRepeatPhrase
            else -> activeReply?.suggestedPhrase.orEmpty()
        }
        val effectiveStage = when {
            hasPendingRepeat && voiceState.phase == VoicePhase.LISTENING -> CorrectionStage.SHOW_CORRECT
            else -> voiceState.correctionStage
        }
        val showSpotlight = (displaySuggested.isNotBlank() || displayWrong.isNotBlank()) &&
            voiceState.phase != VoicePhase.THINKING &&
            (effectiveStage != CorrectionStage.HIDDEN) &&
            (voiceState.phase != VoicePhase.LISTENING || hasPendingRepeat)

        AnimatedVisibility(
            visible = showSpotlight,
            enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { -it / 4 },
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp)
                .padding(top = 42.dp),
        ) {
            CorrectionSpotlight(
                wrongPhrase = displayWrong,
                suggestedPhrase = displaySuggested,
                stage = effectiveStage,
                isRepeatPending = hasPendingRepeat,
                repeatAttempts = voiceState.repeatAttempts,
            )
        }

        // Centerpiece: Large expressive flame mascot (tap to speak / send / interrupt)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveFlameMascot(
                phase = voiceState.phase,
                mood = voiceState.mood,
                audioLevel = voiceState.audioLevel,
                flameEnergy = voiceState.flameEnergy,
                fuelLevel = voiceState.fuelLevel,
                glancingAtFuel = voiceState.glancingAtFuel,
                sparkBurstToken = voiceState.sparkBurstToken,
                size = 290.dp,
                onClick = onFlameTap,
                modifier = Modifier.testTag("voice_orb_button"),
            )

            // Small fuel bar directly underneath the flame so anxious glances point right at it!
            FlameFuelBar(
                fuelLevel = voiceState.fuelLevel,
                glancingAtFuel = voiceState.glancingAtFuel,
                modifier = Modifier.testTag("flame_fuel_bar"),
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Ultra-subtle live status caption or thinking countdown timer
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
                            voiceState.fuelLevel < 0.25f -> "Fogo apagando… toque para alimentar"
                            voiceState.mood == FlameMood.HAPPY -> "Toque no fogo para continuar"
                            voiceState.mood == FlameMood.ANGRY -> "Toque no fogo e tente de novo"
                            voiceState.mood == FlameMood.SAD -> "Toque no fogo quando estiver pronto"
                            voiceState.mood == FlameMood.DISGUST -> "Ai… toque no fogo para corrigir"
                            else -> "Toque no fogo para falar"
                        }
                        VoicePhase.LISTENING -> "Ouvindo… toque no fogo para enviar"
                        VoicePhase.SPEAKING -> "Toque para interromper"
                        VoicePhase.THINKING -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (voiceState.phase == VoicePhase.IDLE && voiceState.fuelLevel < 0.25f) {
                            Color(0xFFFF8A7A)
                        } else {
                            Color.White.copy(alpha = 0.58f)
                        },
                        fontWeight = FontWeight.Medium,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Minimal expandable handle at bottom — hides Type, Speak, Modo Conversa, Ouvir, Salvar card, etc.
        Surface(
            onClick = { showControlsSheet = true },
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .heightIn(min = 48.dp)
                .testTag("expand_controls_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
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
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFF5A52).copy(alpha = if (isDimmed) 0.10f else 0.18f),
                border = BorderStroke(
                    width = 1.dp,
                    color = Color(0xFFFF7A70).copy(alpha = if (isDimmed) 0.18f else 0.42f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Em vez de:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFFFB4AE).copy(alpha = if (isDimmed) 0.65f else 0.92f),
                            letterSpacing = 0.4.sp,
                        ),
                    )
                    Text(
                        text = wrongPhrase,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.White.copy(alpha = if (isDimmed) 0.55f else 0.94f),
                            textDecoration = TextDecoration.LineThrough,
                            fontWeight = FontWeight.Medium,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                    Text(
                        text = when {
                            isRepeatPending && repeatAttempts >= 1 -> "Repita em voz alta (tentativa ${repeatAttempts + 1}):"
                            isRepeatPending -> "Repita em voz alta:"
                            else -> "Diga assim:"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        ),
                    )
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
