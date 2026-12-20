package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.TtsVoiceMode
import com.example.data.local.UserLanguageEntity
import com.example.data.local.UserPreferences
import com.example.data.model.MemoryCategory
import com.example.data.model.RoastIntensity
import com.example.data.model.SupportedLanguages
import com.example.data.remote.AuthUiState
import com.example.data.voice.KokoroVoice
import com.example.data.voice.KokoroVoiceCatalog
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft

@Composable
fun SettingsScreen(
    activeLanguage: UserLanguageEntity?,
    userLanguages: List<UserLanguageEntity>,
    preferences: UserPreferences,
    kokoroVoices: List<KokoroVoice>,
    isLoadingKokoroVoices: Boolean,
    kokoroVoicesError: String?,
    memories: List<TutorMemoryEntity>,
    authState: AuthUiState,
    isSyncing: Boolean,
    isLiveAiEnabled: Boolean,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onSwitchOrAddLanguage: (String) -> Unit,
    onSetNativeLanguage: (String) -> Unit,
    onSetRoastIntensity: (RoastIntensity) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSetTtsVoiceMode: (TtsVoiceMode) -> Unit,
    onSetKokoroVoiceId: (String, String) -> Unit,
    onLoadKokoroVoices: () -> Unit,
    onRetryLoadKokoroVoices: () -> Unit,
    onAddMemory: (content: String, category: MemoryCategory) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showAddLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showNativePicker by rememberSaveable { mutableStateOf(false) }
    var showAddMemoryDialog by rememberSaveable { mutableStateOf(false) }
    var showKokoroVoicePicker by rememberSaveable { mutableStateOf(false) }
    val activeLanguageCode = activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
    val activeLanguageName = SupportedLanguages.byCode(activeLanguageCode).name
    val recommendedVoiceId = KokoroVoiceCatalog.recommendedVoice(activeLanguageCode)
    val selectedKokoroVoiceId =
        preferences.kokoroVoiceIds[activeLanguageCode] ?: recommendedVoiceId
    val selectedKokoroVoice = kokoroVoices.firstOrNull { it.id == selectedKokoroVoiceId }

    LaunchedEffect(preferences.ttsVoiceMode) {
        if (preferences.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
            onLoadKokoroVoices()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = InkPrimary,
                    )
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary),
                )
            }

            // AI Mode Notice (only shown when running offline placeholder)
            if (!isLiveAiEnabled) {
                AiPlaceholderNotice()
            }

            // Account & Cloud Sync (Supabase)
            SectionLabel("CONTA E SINCRONIZAÇÃO (SUPABASE)")
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (authState) {
                        is AuthUiState.SignedIn -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = "Conectado",
                                    tint = SparkOrangeDark,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = authState.user.email ?: "Conta conectada",
                                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                    )
                                    Text(
                                        text = "Offline-first ativo · Room + Supabase",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !isSyncing,
                                    colors = ButtonDefaults.buttonColors(containerColor = SparkOrange),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_sync_now"),
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = ChispaWhite,
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sincronizar")
                                    }
                                }
                                TextButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_sign_out"),
                                ) {
                                    Text("Sair", color = ErrorRed)
                                }
                            }
                        }
                        is AuthUiState.NotConfigured -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = "Modo local",
                                    tint = InkMuted,
                                )
                                Text(
                                    text = "Modo 100% local. Configure SUPABASE_URL e SUPABASE_ANON_KEY nos Secrets para ativar login e sync.",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            TextButton(
                                onClick = onOpenAuth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_auth"),
                            ) {
                                Text("Ver status da conta", color = SparkOrangeDark)
                            }
                        }
                        else -> {
                            Text(
                                text = "Entre ou crie sua conta para sincronizar XP, streak e memórias entre Android e Web.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                            )
                            Button(
                                onClick = onOpenAuth,
                                colors = ButtonDefaults.buttonColors(containerColor = SparkOrange),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_auth"),
                            ) {
                                Text("Entrar ou criar conta")
                            }
                        }
                    }
                }
            }

            // Multi-language tracks
            SectionLabel("MY LANGUAGES (ISOLATED PROGRESS)")
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    userLanguages.forEach { entity ->
                        val lang = SupportedLanguages.byCode(entity.code)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = if (entity.isActive) SparkOrangeSoft else ChispaCream,
                            border = BorderStroke(1.dp, if (entity.isActive) SparkOrange else ChispaBorder),
                            onClick = { onSwitchOrAddLanguage(entity.code) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = lang.flagEmoji, style = MaterialTheme.typography.titleLarge)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.name,
                                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                    )
                                    Text(
                                        text = "${entity.cefrLevel} · ${entity.xpTotal} XP · ${entity.streakDays}d streak",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                    )
                                }
                                if (entity.isActive) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    )
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { showAddLanguageSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_add_language"),
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null, tint = SparkOrangeDark)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add or switch language (20 available)",
                            style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                        )
                    }
                }
            }

            // Roast intensity & voice
            SectionLabel("CHISPA COACHING & VOICE")
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-speak replies", style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary))
                            Text("Read Correction + Roast + Challenge aloud", style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted))
                        }
                        Switch(
                            checked = preferences.autoSpeakEnabled,
                            onCheckedChange = onSetAutoSpeak,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ChispaWhite,
                                checkedTrackColor = SparkOrange,
                            ),
                        )
                    }

                    Text(
                        text = "Voz de leitura",
                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TtsVoiceMode.entries.forEach { mode ->
                            val selected = mode == preferences.ttsVoiceMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) SparkOrangeSoft else ChispaCream,
                                border = BorderStroke(1.dp, if (selected) SparkOrange else ChispaBorder),
                                onClick = { onSetTtsVoiceMode(mode) },
                            ) {
                                Text(
                                    text = when (mode) {
                                        TtsVoiceMode.KOKORO_FASTAPI -> "Kokoro-FastAPI"
                                        TtsVoiceMode.SYSTEM -> "Voz do sistema"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (selected) SparkOrangeDark else InkPrimary,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 16.dp),
                                )
                            }
                        }
                    }

                    if (preferences.ttsVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
                        Text(
                            text = "Voz Kokoro para $activeLanguageName",
                            style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                        )
                        TextButton(
                            onClick = { showKokoroVoicePicker = true },
                            enabled = kokoroVoices.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedKokoroVoice?.let {
                                            KokoroVoiceCatalog.displayName(it)
                                        }
                                            ?: selectedKokoroVoiceId
                                            ?: "Selecione uma voz Kokoro",
                                        color = InkPrimary,
                                    )
                                    Text(
                                        text = if (selectedKokoroVoiceId == null) {
                                            "Recomendada automaticamente para este idioma"
                                        } else {
                                            "Escolhida para este idioma"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Escolher voz Kokoro",
                                )
                            }
                        }
                        if (kokoroVoices.isNotEmpty()) {
                            Text(
                                text = "${kokoroVoices.size} vozes disponíveis em 8 idiomas.",
                                style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                            )
                        }
                        if (isLoadingKokoroVoices) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = SparkOrange,
                                strokeWidth = 2.dp,
                            )
                        }
                        kokoroVoicesError?.let { error ->
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall.copy(color = ErrorRed),
                            )
                            TextButton(
                                onClick = onRetryLoadKokoroVoices,
                                enabled = !isLoadingKokoroVoices,
                            ) {
                                Text("Tentar carregar novamente", color = SparkOrangeDark)
                            }
                        }
                        if (activeLanguageCode == "pt-PT") {
                            Text(
                                text = "O Kokoro oferece vozes em português brasileiro; a voz recomendada para pt-PT também terá pronúncia brasileira.",
                                style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                            )
                        }
                        if (recommendedVoiceId == null &&
                            preferences.kokoroVoiceIds[activeLanguageCode] == null
                        ) {
                            Text(
                                text = "O Kokoro não tem uma voz nativa recomendada para este idioma. Escolha uma das vozes disponíveis ou use Voz do sistema.",
                                style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoastIntensity.entries.forEach { item ->
                            val selected = item == preferences.roastIntensity
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) SparkOrangeSoft else ChispaCream,
                                border = BorderStroke(1.dp, if (selected) SparkOrange else ChispaBorder),
                                onClick = { onSetRoastIntensity(item) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(text = item.emoji)
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = if (selected) SparkOrangeDark else InkPrimary,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ChispaCream,
                        border = BorderStroke(1.dp, ChispaBorder),
                        onClick = { showNativePicker = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Native language (tips & translations)", style = MaterialTheme.typography.labelMedium.copy(color = InkMuted))
                                Text(
                                    text = SupportedLanguages.nativeName(preferences.nativeLanguage),
                                    style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                )
                            }
                            Icon(imageVector = Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = InkMuted)
                        }
                    }
                }
            }

            // Global Tutor Memories
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionLabel("TUTOR MEMORIES (GLOBAL)")
                TextButton(
                    onClick = { showAddMemoryDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null, tint = SparkOrangeDark)
                    Text("Add", style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark))
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (memories.isEmpty()) {
                        Text(
                            text = "No memories yet. Add recurring errors, interests, or coaching preferences so Chispa keeps them in mind across every language.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                        )
                    } else {
                        memories.forEach { mem ->
                            val category = MemoryCategory.fromName(mem.category)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${category.label.uppercase()} · from ${mem.studyLanguageCode}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    )
                                    Text(
                                        text = mem.content,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                    )
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete memory",
                                        tint = ErrorRed,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showKokoroVoicePicker) {
        AlertDialog(
            onDismissRequest = { showKokoroVoicePicker = false },
            title = { Text("Voz Kokoro · $activeLanguageName") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    item(key = "recommended") {
                        TextButton(
                            onClick = {
                                onSetKokoroVoiceId(activeLanguageCode, "")
                                showKokoroVoicePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Voz recomendada${recommendedVoiceId?.let { " ($it)" } ?: ""}",
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "Usa a recomendação para $activeLanguageName",
                                    style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                )
                            }
                        }
                    }
                    items(kokoroVoices, key = { it.id }) { voice ->
                        TextButton(
                            onClick = {
                                onSetKokoroVoiceId(activeLanguageCode, voice.id)
                                showKokoroVoicePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = voice.name,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "${KokoroVoiceCatalog.languageName(voice.id)} · ${voice.id}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKokoroVoicePicker = false }) {
                    Text("Fechar", color = SparkOrangeDark)
                }
            },
        )
    }

    if (showAddLanguageSheet) {
        LanguagePickerSheet(
            title = "Add or switch target language",
            selectedCode = activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE,
            onSelect = { onSwitchOrAddLanguage(it.code) },
            onDismiss = { showAddLanguageSheet = false },
        )
    }

    if (showNativePicker) {
        AlertDialog(
            onDismissRequest = { showNativePicker = false },
            containerColor = ChispaCream,
            title = { Text("Native Language") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SupportedLanguages.NATIVE_OPTIONS.forEach { (code, name) ->
                        val active = code == preferences.nativeLanguage
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SparkOrangeSoft else ChispaWhite,
                            onClick = {
                                onSetNativeLanguage(code)
                                showNativePicker = false
                            },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = "$name ($code)",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (active) SparkOrangeDark else InkPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNativePicker = false }) { Text("Close") }
            },
        )
    }

    if (showAddMemoryDialog) {
        var note by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(MemoryCategory.RECURRING_ERROR) }
        AlertDialog(
            onDismissRequest = { showAddMemoryDialog = false },
            containerColor = ChispaCream,
            title = { Text("Add Tutor Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("What should Chispa remember?") },
                        placeholder = { Text("e.g., I keep mixing up 'for' and 'since'") },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoryCategory.entries.forEach { item ->
                            val active = item == category
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) SparkOrangeSoft else ChispaWhite,
                                border = BorderStroke(1.dp, if (active) SparkOrange else ChispaBorder),
                                onClick = { category = item },
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = if (active) SparkOrangeDark else InkSecondary,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (note.isNotBlank()) {
                            onAddMemory(note, category)
                            showAddMemoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SparkOrange),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemoryDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(color = InkMuted),
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
