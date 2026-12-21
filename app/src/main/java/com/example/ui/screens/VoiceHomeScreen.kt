package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.UserLanguageEntity
import com.example.data.model.CefrLevel
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import com.example.data.model.SupportedLanguages
import com.example.data.model.VoiceInteractionState
import com.example.data.model.VoicePhase
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.components.ChispaMascotAura
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.RoastPillChip
import com.example.ui.components.TutorStructuredCard
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft

@Composable
fun VoiceHomeScreen(
    activeLanguage: UserLanguageEntity?,
    roastIntensity: RoastIntensity,
    responseMode: ResponseMode,
    voiceState: VoiceInteractionState,
    conversationModeEnabled: Boolean,
    isLiveAiEnabled: Boolean,
    onToggleConversationMode: (Boolean) -> Unit,
    onToggleTutorMode: (Boolean) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onSubmitText: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onClearSituation: () -> Unit,
    onClearGrammarContext: () -> Unit,
    onClearError: () -> Unit,
    onCycleRoast: () -> Unit,
    onSwitchLanguage: (String) -> Unit,
    onSavePhrase: (word: String, example: String) -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val langCode = activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
    val language = SupportedLanguages.byCode(langCode)
    val level = CefrLevel.fromCode(activeLanguage?.cefrLevel ?: "A1")

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    var showTypeComposer by rememberSaveable { mutableStateOf(false) }
    var typedInput by rememberSaveable { mutableStateOf("") }
    var isHoldingButton by remember { mutableStateOf(false) }

    var pendingEnableConversation by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            if (pendingEnableConversation) {
                pendingEnableConversation = false
                onToggleConversationMode(true)
            } else {
                onStartListening()
            }
        } else {
            pendingEnableConversation = false
        }
    }

    val buttonScale by animateFloatAsState(
        targetValue = if (isHoldingButton || voiceState.phase == VoicePhase.LISTENING) 1.07f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "hold_button_scale",
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Ultra-minimal top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_language_switcher"),
                    shape = RoundedCornerShape(50),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                    onClick = { showLanguagePicker = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(text = language.flagEmoji, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = level.code,
                            style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch language",
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    RoastPillChip(intensity = roastIntensity, onClick = onCycleRoast)
                    IconButton(
                        onClick = onOpenProgress,
                        modifier = Modifier.testTag("home_progress_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = "Open progress dashboard",
                            tint = SparkOrangeDark,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open settings",
                            tint = InkPrimary,
                        )
                    }
                }
            }

            // Optional active speaking roleplay pill
            AnimatedVisibility(visible = voiceState.activeSituation != null) {
                voiceState.activeSituation?.let { sit ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SparkOrangeSoft,
                        border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ROLEPLAY · ${sit.title}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = sit.objective,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = onClearSituation) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Exit roleplay",
                                    tint = SparkOrangeDark,
                                )
                            }
                        }
                    }
                }
            }

            // Optional active grammar practice voice continuation pill
            AnimatedVisibility(visible = voiceState.activeGrammarContext != null) {
                voiceState.activeGrammarContext?.let { ctx ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SparkOrangeSoft,
                        border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GRAMÁTICA · ${ctx.topicTitle} (${ctx.score}/${ctx.totalQuestions})",
                                    style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = ctx.summary,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = onClearGrammarContext) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Exit grammar voice session",
                                    tint = SparkOrangeDark,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Centered Chispa Mascot with generous breathing room
            ChispaMascotAura(
                phase = voiceState.phase,
                audioLevel = voiceState.audioLevel,
                size = 228.dp,
            )

            Spacer(modifier = Modifier.height(6.dp))

            val statusLabel = when (voiceState.phase) {
                VoicePhase.IDLE -> "Ready when you are."
                VoicePhase.LISTENING -> stringResource(R.string.listening_now)
                VoicePhase.THINKING -> stringResource(R.string.thinking_now)
                VoicePhase.SPEAKING -> stringResource(R.string.speaking_now)
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.headlineMedium.copy(color = InkPrimary),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${language.name} · ${activeLanguage?.xpTotal ?: 0} XP · ${activeLanguage?.streakDays ?: 0}d streak",
                style = MaterialTheme.typography.labelMedium.copy(color = InkMuted),
                textAlign = TextAlign.Center,
            )

            // Live partial transcript or error banner
            AnimatedVisibility(visible = voiceState.partialTranscript.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "\"${voiceState.partialTranscript}\"",
                        style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                        modifier = Modifier.padding(14.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            AnimatedVisibility(visible = voiceState.errorMessage != null) {
                voiceState.errorMessage?.let { err ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ErrorRedSoft,
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.25f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium.copy(color = ErrorRed),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = onClearError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = ErrorRed,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Continuous conversation mode toggle + active mic indicator
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (conversationModeEnabled) ErrorRedSoft else ChispaWhite,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (conversationModeEnabled) ErrorRed.copy(alpha = 0.45f) else ChispaBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("conversation_mode_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        ActiveMicDot(
                            active = conversationModeEnabled && voiceState.phase == VoicePhase.LISTENING,
                            standby = conversationModeEnabled,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.conversation_mode_label),
                                style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                            )
                            Text(
                                text = if (conversationModeEnabled) {
                                    stringResource(R.string.conversation_mode_active)
                                } else {
                                    "Mãos livres · envia após ~1.8s de silêncio"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (conversationModeEnabled) ErrorRed else InkMuted,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Switch(
                        checked = conversationModeEnabled,
                        onCheckedChange = { enable ->
                            if (enable && !hasMicPermission) {
                                pendingEnableConversation = true
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                onToggleConversationMode(enable)
                            }
                        },
                        modifier = Modifier.testTag("conversation_mode_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ChispaWhite,
                            checkedTrackColor = ErrorRed,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val tutorModeEnabled = responseMode == ResponseMode.TUTOR
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (tutorModeEnabled) SparkOrangeSoft else ChispaWhite,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (tutorModeEnabled) SparkOrange.copy(alpha = 0.45f) else ChispaBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tutor_mode_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.tutor_mode_label),
                            style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                        )
                        Text(
                            text = if (tutorModeEnabled) {
                                stringResource(R.string.tutor_mode_active)
                            } else {
                                stringResource(R.string.tutor_mode_inactive)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (tutorModeEnabled) SparkOrangeDark else InkMuted,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Switch(
                        checked = tutorModeEnabled,
                        onCheckedChange = onToggleTutorMode,
                        modifier = Modifier.testTag("tutor_mode_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ChispaWhite,
                            checkedTrackColor = SparkOrange,
                        ),
                    )
                }
            }

            AnimatedVisibility(visible = voiceState.phase == VoicePhase.LISTENING) {
                VoiceWaveformIndicator(
                    audioLevel = voiceState.audioLevel,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary centered voice action button
            val holdButtonLabel = when {
                voiceState.phase == VoicePhase.SPEAKING -> stringResource(R.string.tap_to_interrupt)
                voiceState.phase == VoicePhase.THINKING -> stringResource(R.string.thinking_now)
                conversationModeEnabled && voiceState.phase == VoicePhase.LISTENING -> stringResource(R.string.tap_to_pause_mic)
                conversationModeEnabled -> "Iniciar escuta"
                voiceState.phase == VoicePhase.LISTENING -> stringResource(R.string.listening_now)
                else -> stringResource(R.string.hold_to_speak)
            }
            val buttonBg = when {
                voiceState.phase == VoicePhase.LISTENING && conversationModeEnabled -> ErrorRed
                voiceState.phase == VoicePhase.LISTENING -> SparkOrangeDark
                voiceState.phase == VoicePhase.SPEAKING -> InkPrimary
                voiceState.phase == VoicePhase.THINKING -> SparkOrange.copy(alpha = 0.8f)
                else -> SparkOrange
            }

            val buttonModifier = if (conversationModeEnabled) {
                Modifier
                    .scale(buttonScale)
                    .size(width = 236.dp, height = 74.dp)
                    .testTag("hold_to_speak_button")
                    .semantics {
                        role = Role.Button
                        contentDescription = holdButtonLabel
                    }
                    .pointerInput(hasMicPermission, voiceState.phase) {
                        detectTapGestures(
                            onTap = {
                                if (!hasMicPermission) {
                                    pendingEnableConversation = true
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    return@detectTapGestures
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                when (voiceState.phase) {
                                    VoicePhase.LISTENING -> onStopListening()
                                    VoicePhase.SPEAKING -> onStartListening() // instant barge-in
                                    VoicePhase.IDLE -> onStartListening()
                                    VoicePhase.THINKING -> Unit
                                }
                            },
                        )
                    }
            } else {
                Modifier
                    .scale(buttonScale)
                    .size(width = 236.dp, height = 74.dp)
                    .testTag("hold_to_speak_button")
                    .semantics {
                        role = Role.Button
                        contentDescription = holdButtonLabel
                    }
                    .pointerInput(hasMicPermission, voiceState.phase) {
                        detectTapGestures(
                            onPress = {
                                if (!hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    return@detectTapGestures
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                isHoldingButton = true
                                onStartListening()
                                tryAwaitRelease()
                                isHoldingButton = false
                                onStopListening()
                            },
                        )
                    }
            }

            Surface(
                modifier = buttonModifier,
                shape = CircleShape,
                color = buttonBg,
                shadowElevation = if (voiceState.phase == VoicePhase.LISTENING) 10.dp else 4.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (voiceState.phase == VoicePhase.THINKING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ChispaWhite,
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (
                                voiceState.phase == VoicePhase.SPEAKING ||
                                (conversationModeEnabled && voiceState.phase == VoicePhase.LISTENING)
                            ) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            tint = ChispaWhite,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = holdButtonLabel,
                        style = MaterialTheme.typography.titleMedium.copy(color = ChispaWhite),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Discreet Type fallback button
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { showTypeComposer = !showTypeComposer },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_type_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = null,
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showTypeComposer) "Hide keyboard" else stringResource(R.string.type_instead),
                        style = MaterialTheme.typography.labelLarge.copy(color = InkSecondary),
                    )
                }

                if (voiceState.phase == VoicePhase.SPEAKING) {
                    TextButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "Mute",
                            style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showTypeComposer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = typedInput,
                        onValueChange = { typedInput = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_type_input"),
                        placeholder = { Text("Say something in ${language.name}…") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ChispaWhite,
                            unfocusedContainerColor = ChispaWhite,
                            focusedBorderColor = SparkOrange,
                            unfocusedBorderColor = ChispaBorder,
                        ),
                    )
                    Surface(
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("home_type_send"),
                        shape = CircleShape,
                        color = SparkOrange,
                        onClick = {
                            if (typedInput.isNotBlank()) {
                                onSubmitText(typedInput)
                                typedInput = ""
                            }
                        },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send utterance",
                                tint = ChispaWhite,
                            )
                        }
                    }
                }
            }

            // Live streaming response preview
            AnimatedVisibility(
                visible = voiceState.isStreaming &&
                    (voiceState.streamingText.isNotBlank() || voiceState.streamingReply != null),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp),
                ) {
                    if (voiceState.lastUserUtterance.isNotBlank()) {
                        Text(
                            text = "You: \"${voiceState.lastUserUtterance}\"",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            textAlign = TextAlign.Start,
                        )
                    }
                    val partial = voiceState.streamingReply
                    val hasStructuredPartial = partial != null &&
                        partial.responseMode == ResponseMode.TUTOR &&
                        (partial.correction.isNotBlank() || partial.roast.isNotBlank() || partial.nextChallenge.isNotBlank())
                    if (hasStructuredPartial && partial != null) {
                        TutorStructuredCard(
                            correction = partial.correction,
                            roast = partial.roast,
                            nextChallenge = partial.nextChallenge,
                            isPlaceholder = false,
                        )
                    } else if (voiceState.streamingText.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_streaming_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = ChispaWhite,
                            border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = voiceState.streamingText,
                                style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }

            // Latest tutor feedback card
            if (!voiceState.isStreaming) {
                voiceState.lastReply?.let { reply ->
                    Spacer(modifier = Modifier.height(18.dp))
                    if (voiceState.lastUserUtterance.isNotBlank()) {
                        Text(
                            text = "You: \"${voiceState.lastUserUtterance}\"",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            textAlign = TextAlign.Start,
                        )
                    }
                    val hasStructuredReply = reply.responseMode == ResponseMode.TUTOR &&
                        (reply.correction.isNotBlank() || reply.roast.isNotBlank() || reply.nextChallenge.isNotBlank())
                    if (hasStructuredReply) {
                        TutorStructuredCard(
                            correction = reply.correction,
                            roast = reply.roast,
                            nextChallenge = reply.nextChallenge,
                            isPlaceholder = reply.isPlaceholder,
                        )
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_dynamic_reply_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = ChispaWhite,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Text(
                                text = reply.spokenText,
                                style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { onSpeakText(reply.spokenText) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Replay",
                                style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                            )
                        }
                        TextButton(
                            onClick = {
                                onSavePhrase(
                                    voiceState.lastUserUtterance.ifBlank { "Speaking phrase" },
                                    reply.correction.ifBlank { reply.spokenText },
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = InkSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save to Cards",
                                style = MaterialTheme.typography.labelLarge.copy(color = InkSecondary),
                            )
                        }
                    }
                    if (reply.isPlaceholder) {
                        Spacer(modifier = Modifier.height(4.dp))
                        AiPlaceholderNotice()
                    }
                }
            }

            if (voiceState.lastReply == null && !voiceState.isStreaming && !isLiveAiEnabled) {
                Spacer(modifier = Modifier.height(24.dp))
                AiPlaceholderNotice()
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showLanguagePicker) {
        LanguagePickerSheet(
            title = "Switch or add language",
            selectedCode = langCode,
            onSelect = { onSwitchLanguage(it.code) },
            onDismiss = { showLanguagePicker = false },
        )
    }
}

@Composable
private fun ActiveMicDot(
    active: Boolean,
    standby: Boolean,
) {
    val infinite = rememberInfiniteTransition(label = "mic_dot")
    val pulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_alpha",
    )
    val dotColor = when {
        active -> ErrorRed.copy(alpha = pulse)
        standby -> ErrorRed.copy(alpha = 0.55f)
        else -> InkMuted.copy(alpha = 0.35f)
    }
    Box(
        modifier = Modifier
            .size(12.dp)
            .background(color = dotColor, shape = CircleShape)
            .testTag("active_mic_dot"),
    )
}

@Composable
private fun VoiceWaveformIndicator(
    audioLevel: Float,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave_phase",
    )
    val clamped = audioLevel.coerceIn(0.15f, 1f)
    val multipliers = listOf(0.45f, 0.85f, 1f, 0.72f, 0.92f, 0.58f, 0.4f)
    Row(
        modifier = modifier.height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        multipliers.forEachIndexed { idx, base ->
            val wobble = if (idx % 2 == 0) phase else (1f - phase)
            val barHeight = (8f + 18f * clamped * (base * 0.65f + wobble * 0.35f)).dp
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(barHeight)
                    .background(color = ErrorRed, shape = CircleShape),
            )
        }
    }
}
