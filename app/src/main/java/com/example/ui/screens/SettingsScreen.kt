package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.ui.components.KokoroVoicePickerSheet
import com.example.data.model.AuthUiState
import com.example.data.model.KokoroHelpers
import com.example.data.model.KokoroVoice
import com.example.data.model.MemoryCategory
import com.example.data.model.NATIVE_LANGUAGE_OPTIONS
import com.example.data.model.PersonalityItemKind
import com.example.data.model.RoastIntensity
import com.example.data.model.TtsVoiceMode
import com.example.data.model.TutorSituationType
import com.example.data.model.UserGender
import com.example.data.model.UserPreferences
import com.example.data.model.getNativeLanguageName
import com.example.data.model.getTargetLanguage
import com.example.ui.components.ChispaCard
import com.example.ui.components.GlobalTutorPersonalityCard
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.UserProfileSettingsCard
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

@Composable
fun SettingsScreen(
    activeLanguage: UserLanguageEntity,
    allLanguages: List<UserLanguageEntity>,
    preferences: UserPreferences,
    memories: List<TutorMemoryEntity>,
    kokoroVoices: List<KokoroVoice>,
    isLoadingKokoroVoices: Boolean,
    kokoroVoicesError: String?,
    authState: AuthUiState,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onSwitchLanguage: (String) -> Unit,
    onSetNativeLanguage: (String) -> Unit,
    onSetExplanationLanguage: (String) -> Unit,
    onSetRoastIntensity: (RoastIntensity) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSetMuteVoiceCueSounds: (Boolean) -> Unit = {},
    onSetVoiceSilenceProfile: (com.example.data.model.VoiceSilenceProfile) -> Unit = {},
    onSetShowVoiceLatencyDebug: (Boolean) -> Unit = {},
    onSetHeavySwearMode: (Boolean) -> Unit = {},
    onSetHeavySwearLevel: (com.example.data.model.SwearModeLevel) -> Unit = {},
    onSetVoiceMode: (TtsVoiceMode) -> Unit,
    onSetKokoroVoiceId: (String, String) -> Unit,
    onSetTutorKokoroVoiceId: (String) -> Unit,
    onSetVoiceSpeed: (Float) -> Unit = {},
    onSetDuoModeEnabled: (Boolean) -> Unit = {},
    onSetDuoSecondaryKokoroVoiceId: (String) -> Unit = {},
    onSetDuoSecondaryVoiceSpeed: (Float) -> Unit = {},
    onLoadKokoroVoices: () -> Unit,
    onAddMemory: (String, MemoryCategory) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onUpdateGeneralPersonality: (String) -> Unit,
    onSetSituationEnabled: (TutorSituationType, Boolean) -> Unit,
    onSetSituationTone: (TutorSituationType, String) -> Unit,
    onAddSituationItem: (TutorSituationType, PersonalityItemKind, String) -> Unit,
    onRemoveSituationItem: (TutorSituationType, PersonalityItemKind, String) -> Unit,
    onSetUseCommunityReactions: (Boolean) -> Unit,
    onSetShareTraitsConsent: (Boolean) -> Unit,
    onOpenAuth: () -> Unit,
    onSignOut: () -> Unit,
    onSyncCloud: () -> Unit,
    onOpenAdmin: () -> Unit,
    onRevealAdminIcon: () -> Unit,
    onOpenTasksBoard: () -> Unit = {},
    onSetUserProfileName: (String) -> Unit = {},
    onSetUserGender: (UserGender) -> Unit = {},
    onSetUserAvatarPath: (String) -> Unit = {},
) {
    BackHandler(onBack = onBack)

    var showLanguagePicker by remember { mutableStateOf(false) }
    var showNativeMenu by remember { mutableStateOf(false) }
    var showExplanationMenu by remember { mutableStateOf(false) }
    var showKokoroMenu by remember { mutableStateOf(false) }
    var showTutorKokoroMenu by remember { mutableStateOf(false) }
    var showDuoPartnerKokoroMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var newMemoryText by remember { mutableStateOf("") }
    var newMemoryCategory by remember { mutableStateOf(MemoryCategory.RECURRING_ERROR) }
    var footerTapCount by remember { mutableStateOf(0) }


    val selectedVoiceId = preferences.kokoroVoiceIds[activeLanguage.code]
        ?: KokoroHelpers.recommendedKokoroVoice(activeLanguage.code)
        ?: ""
    val selectedVoiceLabel = remember(selectedVoiceId, kokoroVoices) {
        kokoroVoices.firstOrNull { it.id.equals(selectedVoiceId, ignoreCase = true) }?.let { KokoroHelpers.formatKokoroVoiceDisplay(it) }
            ?: selectedVoiceId.takeIf { it.isNotBlank() }?.let { "${KokoroHelpers.kokoroVoiceFlag(it)} ${KokoroHelpers.kokoroLanguageName(it)} · $it" }
            ?: "Selecione uma voz de pronúncia"
    }
    val resolvedTutorVoiceId = remember(
        preferences.tutorKokoroVoiceId,
        preferences.explanationLanguage,
        preferences.nativeLanguage,
        kokoroVoices,
    ) {
        KokoroHelpers.resolveDefaultTutorVoice(
            availableVoices = kokoroVoices,
            explanationLanguageCode = preferences.effectiveExplanationLanguageCode(),
            savedTutorVoiceId = preferences.tutorKokoroVoiceId,
        ).orEmpty()
    }
    val pmSantaAvailable = remember(kokoroVoices) {
        kokoroVoices.any { it.id.equals(KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID, ignoreCase = true) }
    }
    val resolvedDuoPartnerVoiceId = remember(
        preferences.duoSecondaryKokoroVoiceId,
        resolvedTutorVoiceId,
        preferences.explanationLanguage,
        preferences.nativeLanguage,
        kokoroVoices,
    ) {
        KokoroHelpers.resolveDefaultDuoPartnerVoice(
            availableVoices = kokoroVoices,
            explanationLanguageCode = preferences.effectiveExplanationLanguageCode(),
            primaryTutorVoiceId = resolvedTutorVoiceId,
            savedPartnerVoiceId = preferences.duoSecondaryKokoroVoiceId,
        ).orEmpty()
    }
    val selectedDuoPartnerVoiceLabel = remember(resolvedDuoPartnerVoiceId, kokoroVoices, preferences.duoSecondaryKokoroVoiceId) {
        when {
            preferences.duoSecondaryKokoroVoiceId.isBlank() && resolvedDuoPartnerVoiceId.isNotBlank() -> {
                val match = kokoroVoices.firstOrNull { it.id.equals(resolvedDuoPartnerVoiceId, ignoreCase = true) }
                val suffix = match?.let { KokoroHelpers.formatKokoroVoiceDisplay(it) }
                    ?: "${KokoroHelpers.kokoroVoiceFlag(resolvedDuoPartnerVoiceId)} $resolvedDuoPartnerVoiceId"
                "Automática (distinta) · $suffix"
            }
            resolvedDuoPartnerVoiceId.isNotBlank() ->
                kokoroVoices.firstOrNull { it.id.equals(resolvedDuoPartnerVoiceId, ignoreCase = true) }
                    ?.let { KokoroHelpers.formatKokoroVoiceDisplay(it) }
                    ?: "${KokoroHelpers.kokoroVoiceFlag(resolvedDuoPartnerVoiceId)} ${KokoroHelpers.kokoroLanguageName(resolvedDuoPartnerVoiceId)} · $resolvedDuoPartnerVoiceId"
            else -> "Selecione a voz do 2º fogo"
        }
    }
    val selectedTutorVoiceLabel = remember(resolvedTutorVoiceId, kokoroVoices, preferences.tutorKokoroVoiceId, pmSantaAvailable) {
        when {
            resolvedTutorVoiceId.isNotBlank() -> {
                val base = kokoroVoices.firstOrNull { it.id.equals(resolvedTutorVoiceId, ignoreCase = true) }
                    ?.let { KokoroHelpers.formatKokoroVoiceDisplay(it) }
                    ?: "${KokoroHelpers.kokoroVoiceFlag(resolvedTutorVoiceId)} ${KokoroHelpers.kokoroLanguageName(resolvedTutorVoiceId)} · $resolvedTutorVoiceId"
                if (preferences.tutorKokoroVoiceId.isBlank() && resolvedTutorVoiceId.equals(KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID, ignoreCase = true)) {
                    "$base · padrão"
                } else {
                    base
                }
            }
            else -> "\uD83C\uDDE7\uD83C\uDDF7 Padrão (pm_santa · Português Brasil)"
        }
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChispaInk)
                }
                Text("Settings", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily))
            }

            UserProfileSettingsCard(
                userName = preferences.userName,
                userAvatarPath = preferences.userAvatarPath,
                userGender = preferences.userGender,
                spendableXp = preferences.spendableXp,
                onSaveName = onSetUserProfileName,
                onSetGender = onSetUserGender,
                onSetAvatarPath = onSetUserAvatarPath,
            )

            // Tasks / Lousa floating overlay entry card
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Tasks / Lousa · Overlay", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Overlay flutuante real (microfone contínuo, chat, lousa e tarefas).",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onOpenTasksBoard,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_tasks_board_button"),
                    ) {
                        Text("Abrir", color = ChispaInk)
                    }
                }
            }

            // Optional Supabase Auth & Sync
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = ChispaSparkDark)
                        Text("Optional Cloud Sync (Supabase)", style = MaterialTheme.typography.titleMedium)
                    }
                    when (authState) {
                        is AuthUiState.SignedIn -> {
                            Text(
                                "Signed in as ${authState.user.email ?: authState.user.id}",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaSuccess),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSyncCloud,
                                    enabled = !isSyncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ChispaSurface, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sync Now")
                                    }
                                }
                                OutlinedButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Sign Out", color = ChispaInk)
                                }
                            }
                        }
                        AuthUiState.NotConfigured -> {
                            Text(
                                "Offline-first Room database active. Set SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets to enable optional cloud sync.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                            )
                            OutlinedButton(onClick = onOpenAuth, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("View Cloud Setup", color = ChispaInk)
                            }
                        }
                        else -> {
                            Text(
                                "Sign in to back up language progress, memories, grammar stats, and phrasebook entries.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                            )
                            Button(
                                onClick = onOpenAuth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                            ) {
                                Text("Sign In / Create Account")
                            }
                        }
                    }
                }
            }

            // My Languages (isolated progress)
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("My Languages", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showLanguagePicker = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add / Switch", color = ChispaSparkDark)
                        }
                    }
                    allLanguages.forEach { langEntity ->
                        val meta = getTargetLanguage(langEntity.code)
                        val isCurrent = langEntity.code == activeLanguage.code
                        Surface(
                            onClick = { onSwitchLanguage(langEntity.code) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) ChispaSparkSoft else ChispaCream,
                            border = BorderStroke(1.dp, if (isCurrent) ChispaSpark else ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(meta.flagEmoji, fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meta.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        "${langEntity.cefrLevel} · ${langEntity.xpTotal} XP · ${langEntity.streakDays}d streak",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaInkSecondary),
                                    )
                                }
                                if (isCurrent) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = ChispaSpark)
                                }
                            }
                        }
                    }
                }
            }

            // Native language & Roast intensity
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Tutor Preferences", style = MaterialTheme.typography.titleMedium)

                    Box {
                        Surface(
                            onClick = { showNativeMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_my_language_picker"),
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("My Language: ${getNativeLanguageName(preferences.nativeLanguage)}")
                                Icon(Icons.Default.ExpandMore, contentDescription = null)
                            }
                        }
                        DropdownMenu(
                            expanded = showNativeMenu,
                            onDismissRequest = { showNativeMenu = false },
                            modifier = Modifier.background(ChispaSurface),
                        ) {
                            NATIVE_LANGUAGE_OPTIONS.forEach { (code, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        onSetNativeLanguage(code)
                                        showNativeMenu = false
                                    },
                                )
                            }
                        }
                    }

                    val explanationLabel = if (preferences.explanationLanguage.isBlank()) {
                        "Idioma das explicações: Igual a My Language (${getNativeLanguageName(preferences.nativeLanguage)})"
                    } else {
                        "Idioma das explicações: ${getNativeLanguageName(preferences.explanationLanguage)}"
                    }
                    Box {
                        Surface(
                            onClick = { showExplanationMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_explanation_language_picker"),
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(explanationLabel, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Icon(Icons.Default.ExpandMore, contentDescription = null)
                            }
                        }
                        DropdownMenu(
                            expanded = showExplanationMenu,
                            onDismissRequest = { showExplanationMenu = false },
                            modifier = Modifier.background(ChispaSurface),
                        ) {
                            DropdownMenuItem(
                                text = { Text("Seguir My Language (${getNativeLanguageName(preferences.nativeLanguage)})") },
                                onClick = {
                                    onSetExplanationLanguage("")
                                    showExplanationMenu = false
                                },
                            )
                            NATIVE_LANGUAGE_OPTIONS.forEach { (code, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        onSetExplanationLanguage(code)
                                        showExplanationMenu = false
                                    },
                                )
                            }
                        }
                    }
                    Text(
                        text = "Separado do idioma de estudo (${activeLanguage.code}): trocar o idioma estudado não muda o idioma das explicações.",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                    )


                    Text("Roast Intensity", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoastIntensity.entries.forEach { item ->
                            val selected = preferences.roastIntensity == item
                            Surface(
                                onClick = { onSetRoastIntensity(item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ChispaSparkSoft else ChispaCream,
                                border = BorderStroke(1.5.dp, if (selected) ChispaSpark else ChispaBorder),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                                    Text(
                                        "${item.emoji} ${item.title}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) ChispaSparkDark else ChispaInk,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-speak tutor replies", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            Text("Play feedback aloud automatically after each turn.", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted))
                        }
                        Switch(
                            checked = preferences.autoSpeakEnabled,
                            onCheckedChange = onSetAutoSpeak,
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }
                }
            }

            // Voice Engine (Kokoro-FastAPI vs System Offline)
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice Engine (TTS)", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val isKokoro = preferences.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI
                        Surface(
                            onClick = { onSetVoiceMode(TtsVoiceMode.KOKORO_FASTAPI) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("voice_mode_kokoro"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isKokoro) ChispaSparkSoft else ChispaCream,
                            border = BorderStroke(1.5.dp, if (isKokoro) ChispaSpark else ChispaBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                Text("Kokoro-FastAPI", style = MaterialTheme.typography.labelMedium.copy(color = if (isKokoro) ChispaSparkDark else ChispaInk))
                            }
                        }
                        Surface(
                            onClick = { onSetVoiceMode(TtsVoiceMode.SYSTEM) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("voice_mode_system"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (!isKokoro) ChispaSparkSoft else ChispaCream,
                            border = BorderStroke(1.5.dp, if (!isKokoro) ChispaSpark else ChispaBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                Text("Voz do sistema (Offline)", style = MaterialTheme.typography.labelMedium.copy(color = if (!isKokoro) ChispaSparkDark else ChispaInk))
                            }
                        }
                    }

                    if (preferences.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                        Text(
                            text = "Pronúncia do idioma de estudo (${activeLanguage.code})",
                            style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    onClick = {
                                        if (kokoroVoices.isEmpty()) onLoadKokoroVoices()
                                        showKokoroMenu = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_target_voice_picker"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = ChispaCream,
                                    border = BorderStroke(1.dp, ChispaBorder),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(selectedVoiceLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Icon(Icons.Default.ExpandMore, contentDescription = "Abrir seletor de voz por idioma")
                                    }
                                }
                            }
                            IconButton(onClick = onLoadKokoroVoices, enabled = !isLoadingKokoroVoices) {
                                if (isLoadingKokoroVoices) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ChispaSpark)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Kokoro voices", tint = ChispaInk)
                                }
                            }
                        }

                        Text(
                            text = "Voz do tutor (explicações e reações)",
                            style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                onClick = {
                                    if (kokoroVoices.isEmpty()) onLoadKokoroVoices()
                                    showTutorKokoroMenu = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_tutor_voice_picker"),
                                shape = RoundedCornerShape(12.dp),
                                color = ChispaCream,
                                border = BorderStroke(1.dp, ChispaBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(selectedTutorVoiceLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ExpandMore, contentDescription = "Abrir seletor de voz do tutor por idioma")
                                }
                            }
                        }
                        if (showKokoroMenu) {
                            KokoroVoicePickerSheet(
                                title = "Voz de pronúncia (${activeLanguage.code})",
                                subtitle = "Escolha primeiro o idioma e depois a voz",
                                voices = kokoroVoices,
                                selectedVoiceId = selectedVoiceId,
                                preferredLanguageCode = activeLanguage.code,
                                isLoading = isLoadingKokoroVoices,
                                errorMessage = kokoroVoicesError,
                                onSelectVoice = { voice -> onSetKokoroVoiceId(activeLanguage.code, voice.id) },
                                onRefresh = onLoadKokoroVoices,
                                onDismiss = { showKokoroMenu = false },
                            )
                        }
                        if (showTutorKokoroMenu) {
                            KokoroVoicePickerSheet(
                                title = "Voz do tutor (explicações)",
                                subtitle = "Escolha primeiro o idioma e depois a voz desejada",
                                voices = kokoroVoices,
                                selectedVoiceId = resolvedTutorVoiceId,
                                preferredLanguageCode = preferences.effectiveExplanationLanguageCode(),
                                isLoading = isLoadingKokoroVoices,
                                errorMessage = kokoroVoicesError,
                                allowDefaultOption = true,
                                isUsingDefault = preferences.tutorKokoroVoiceId.isBlank(),
                                onSelectDefault = { onSetTutorKokoroVoiceId("") },
                                onSelectVoice = { voice -> onSetTutorKokoroVoiceId(voice.id) },
                                onRefresh = onLoadKokoroVoices,
                                onDismiss = { showTutorKokoroMenu = false },
                            )
                        }
                        Text(
                            text = "As vozes agora são separadas por idioma com bandeira. A voz do tutor não altera a pronúncia-alvo dos flashcards, frases ou jogos.",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        )
                        if (kokoroVoicesError != null) {
                            InlineErrorBanner(message = kokoroVoicesError, onDismiss = onLoadKokoroVoices)
                        }
                    }

                    HorizontalDivider(color = ChispaBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Velocidade da voz",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        Text(
                            "Padrão: 1.3x. Aplicada na fala do Kokoro e na voz offline do sistema.",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val activeSpeed = preferences.effectiveVoiceSpeed()
                            com.example.data.model.VOICE_SPEED_OPTIONS.forEach { speedOption ->
                                val selected = kotlin.math.abs(activeSpeed - speedOption) < 0.01f
                                val label = com.example.data.model.formatVoiceSpeedLabel(speedOption)
                                Surface(
                                    onClick = { onSetVoiceSpeed(speedOption) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ChispaSpark else ChispaCream,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) ChispaSpark else ChispaBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_voice_speed_${label.replace('.', '_')}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) Color.White else ChispaInk,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ChispaBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Mutar sons do áudio de voz",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                "Silencia os bipes de início/fim do microfone (ativado por padrão).",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                            )
                        }
                        Switch(
                            checked = preferences.muteVoiceCueSounds,
                            onCheckedChange = onSetMuteVoiceCueSounds,
                            modifier = Modifier.testTag("settings_mute_voice_cue_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }

                    HorizontalDivider(color = ChispaBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Tempo de silêncio após falar",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        Text(
                            "Define quanto o Chispa aguarda após você terminar a frase antes de responder.",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            com.example.data.model.VoiceSilenceProfile.entries.forEach { profile ->
                                val selected = preferences.voiceSilenceProfile == profile
                                Surface(
                                    onClick = { onSetVoiceSilenceProfile(profile) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ChispaSpark else ChispaCream,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) ChispaSpark else ChispaBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_silence_profile_${profile.name.lowercase()}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = profile.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) Color.White else ChispaInk,
                                            ),
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = when (profile) {
                                                com.example.data.model.VoiceSilenceProfile.FAST -> "~0,8s"
                                                com.example.data.model.VoiceSilenceProfile.BALANCED -> "~1,2s"
                                                com.example.data.model.VoiceSilenceProfile.PATIENT -> "~2,2s"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (selected) Color.White.copy(alpha = 0.85f) else ChispaInkMuted,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Exibir tempos de resposta (Debug)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                "Mostra um selo discreto com STT, IA e Kokoro do último turno.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                            )
                        }
                        Switch(
                            checked = preferences.showVoiceLatencyDebug,
                            onCheckedChange = onSetShowVoiceLatencyDebug,
                            modifier = Modifier.testTag("settings_voice_latency_debug_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Modo Xingamento",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    "Tom impaciente com analogias do contexto quando houver atraso, enrolação ou erro repetido. Desligável por voz ou aqui.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                )
                                if (preferences.heavySwearModeEnabled && preferences.adminFilterConfig.blockProfanityTerms) {
                                    Text(
                                        "Aviso: o filtro de palavrões do Admin está ativo (nenhum nível usa palavrão explícito).",
                                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaSpark),
                                    )
                                }
                            }
                            Switch(
                                checked = preferences.heavySwearModeEnabled,
                                onCheckedChange = onSetHeavySwearMode,
                                modifier = Modifier.testTag("settings_heavy_swear_mode_switch"),
                                colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            com.example.data.model.SwearModeLevel.entries.forEach { level ->
                                val selected = preferences.heavySwearLevel == level
                                Surface(
                                    onClick = { onSetHeavySwearLevel(level) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ChispaSpark else ChispaCream,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) ChispaSpark else ChispaBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_swear_level_${level.name.lowercase()}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = level.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) Color.White else ChispaInk,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.material3.HorizontalDivider(color = ChispaBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Modo Duo (2º fogo)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    "Quando a impaciência sobe, a Voz A chama um segundo fogo mais agressivo com outra voz Kokoro e troca rápida de falas.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                )
                            }
                            Switch(
                                checked = preferences.duoModeEnabled,
                                onCheckedChange = onSetDuoModeEnabled,
                                modifier = Modifier.testTag("settings_duo_mode_switch"),
                                colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                            )
                        }

                        if (preferences.duoModeEnabled) {
                            Text(
                                text = "Voz do 2º personagem (Voz B)",
                                style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
                            )
                            Surface(
                                onClick = {
                                    if (kokoroVoices.isEmpty()) onLoadKokoroVoices()
                                    showDuoPartnerKokoroMenu = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_duo_voice_picker"),
                                shape = RoundedCornerShape(12.dp),
                                color = ChispaCream,
                                border = BorderStroke(1.dp, ChispaBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        selectedDuoPartnerVoiceLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        Icons.Default.ExpandMore,
                                        contentDescription = "Abrir seletor de voz do segundo personagem",
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Velocidade do 2º personagem (Voz B)",
                                style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
                            )
                            val useGlobalPartnerSpeed = preferences.duoSecondaryVoiceSpeed <= 0f
                            val globalLabel = com.example.data.model.formatVoiceSpeedLabel(preferences.effectiveVoiceSpeed())
                            Surface(
                                onClick = { onSetDuoSecondaryVoiceSpeed(0f) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (useGlobalPartnerSpeed) ChispaSpark else ChispaCream,
                                border = BorderStroke(
                                    1.dp,
                                    if (useGlobalPartnerSpeed) ChispaSpark else ChispaBorder,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_duo_voice_speed_global"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Usar mesma global ($globalLabel)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (useGlobalPartnerSpeed) Color.White else ChispaInk,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                com.example.data.model.VOICE_SPEED_OPTIONS.forEach { speedOption ->
                                    val selected = !useGlobalPartnerSpeed &&
                                        kotlin.math.abs(preferences.duoSecondaryVoiceSpeed - speedOption) < 0.01f
                                    val label = com.example.data.model.formatVoiceSpeedLabel(speedOption)
                                    Surface(
                                        onClick = { onSetDuoSecondaryVoiceSpeed(speedOption) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) ChispaSpark else ChispaCream,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) ChispaSpark else ChispaBorder,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("settings_duo_voice_speed_${label.replace('.', '_')}"),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) Color.White else ChispaInk,
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showDuoPartnerKokoroMenu) {
                            KokoroVoicePickerSheet(
                                title = "Voz do 2º fogo (Voz B)",
                                subtitle = "Escolha uma voz Kokoro diferente da Voz A",
                                voices = kokoroVoices,
                                selectedVoiceId = resolvedDuoPartnerVoiceId,
                                preferredLanguageCode = preferences.effectiveExplanationLanguageCode(),
                                isLoading = isLoadingKokoroVoices,
                                errorMessage = kokoroVoicesError,
                                allowDefaultOption = true,
                                isUsingDefault = preferences.duoSecondaryKokoroVoiceId.isBlank(),
                                onSelectDefault = { onSetDuoSecondaryKokoroVoiceId("") },
                                onSelectVoice = { voice -> onSetDuoSecondaryKokoroVoiceId(voice.id) },
                                onRefresh = onLoadKokoroVoices,
                                onDismiss = { showDuoPartnerKokoroMenu = false },
                            )
                        }
                    }

                }
            }

            // Global Tutor Memories
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Global Tutor Memories", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Shared across all target languages so Chispa remembers your habits and goals.",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newMemoryText,
                            onValueChange = { newMemoryText = it },
                            placeholder = { Text("Add a memory note…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Button(
                            onClick = {
                                if (newMemoryText.isNotBlank()) {
                                    onAddMemory(newMemoryText, newMemoryCategory)
                                    newMemoryText = ""
                                }
                            },
                            enabled = newMemoryText.isNotBlank(),
                            modifier = Modifier.heightIn(min = 52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add memory")
                        }
                    }
                    Box {
                        Surface(
                            onClick = { showCategoryMenu = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Category: ${newMemoryCategory.label}", style = MaterialTheme.typography.labelMedium)
                                Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }, modifier = Modifier.background(ChispaSurface)) {
                            MemoryCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.label) },
                                    onClick = {
                                        newMemoryCategory = cat
                                        showCategoryMenu = false
                                    },
                                )
                            }
                        }
                    }
                    memories.forEach { mem ->
                        Surface(
                            color = ChispaCream,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        mem.category.replace('_', ' '),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaSparkDark),
                                    )
                                    Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete memory", tint = ChispaInkMuted)
                                }
                            }
                        }
                    }
                }
            }

            // Global Tutor Personality (immediately below Global Tutor Memories)
            val personalityAccountScope = when (authState) {
                is AuthUiState.SignedIn -> authState.user.id
                else -> "local"
            }
            GlobalTutorPersonalityCard(
                accountScope = personalityAccountScope,
                personality = preferences.globalPersonality,
                onUpdateGeneral = onUpdateGeneralPersonality,
                onSetSituationEnabled = onSetSituationEnabled,
                onSetSituationTone = onSetSituationTone,
                onAddSituationItem = onAddSituationItem,
                onRemoveSituationItem = onRemoveSituationItem,
                onSetUseCommunityReactions = onSetUseCommunityReactions,
                onSetShareTraitsConsent = onSetShareTraitsConsent,
            )


            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Chispa · v1.0.0",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        color = ChispaInkMuted,
                    ),
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            footerTapCount += 1
                            if (footerTapCount >= 7) {
                                footerTapCount = 0
                                onRevealAdminIcon()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .testTag("settings_version_footer"),
                )
                if (preferences.adminFilterConfig.showAdminIconInSettings) {
                    IconButton(
                        onClick = onOpenAdmin,
                        modifier = Modifier.testTag("settings_admin_footer_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "Painel admin",
                            tint = ChispaInkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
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
