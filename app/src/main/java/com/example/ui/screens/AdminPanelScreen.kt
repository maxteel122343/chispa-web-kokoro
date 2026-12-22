package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminFilterConfig
import com.example.data.model.RepertoireFilter
import com.example.ui.components.ChispaCard
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    config: AdminFilterConfig,
    onBack: () -> Unit,
    onUpdateConfig: ((AdminFilterConfig) -> AdminFilterConfig) -> Unit,
) {
    BackHandler(onBack = onBack)

    var blockedDraft by remember { mutableStateOf("") }
    var allowedDraft by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf(config.customFilterNote) }
    var hasEditedNote by remember { mutableStateOf(false) }
    var testInput by remember { mutableStateOf("") }

    LaunchedEffect(config.customFilterNote) {
        if (!hasEditedNote && config.customFilterNote != noteDraft) {
            noteDraft = config.customFilterNote
        }
    }

    LaunchedEffect(noteDraft) {
        delay(350L)
        if (noteDraft.trim() != config.customFilterNote) {
            val trimmed = noteDraft.trim()
            onUpdateConfig { it.copy(customFilterNote = trimmed) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val trimmed = noteDraft.trim()
            if (trimmed != config.customFilterNote) {
                onUpdateConfig { it.copy(customFilterNote = trimmed) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("admin_panel_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = ChispaInk)
                    }
                    Text(
                        text = "Admin Repertoire",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily),
                    )
                }
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    tint = ChispaSparkDark,
                )
            }

            // Active status summary
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val active = config.hasActiveRestrictions()
                    Text(
                        text = if (active) "Status: Filtros ativos" else "Status: Modo livre (sem filtros ativos)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = if (active) ChispaSparkDark else ChispaSuccess,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = "Controle aqui o que pode ou não passar pelo repertório de reações e instruções do tutor. Todos os filtros vêm desligados por padrão.",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                    )
                }
            }

            // Filter toggles
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Filtros automáticos", style = MaterialTheme.typography.titleMedium)

                    AdminToggleRow(
                        title = "Exigir tom leve / encorajador",
                        subtitle = "Quando ativo, instrui o prompt a manter provocações leves e encorajadoras.",
                        checked = config.requireLightEncouragingTone,
                        testTag = "admin_toggle_light_tone",
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(requireLightEncouragingTone = enabled) }
                        },
                    )
                    AdminToggleRow(
                        title = "Bloquear termos de humilhação",
                        subtitle = "Quando ativo, filtra termos considerados humilhantes no repertório e orienta o prompt.",
                        checked = config.blockHumiliationTerms,
                        testTag = "admin_toggle_humiliation",
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(blockHumiliationTerms = enabled) }
                        },
                    )
                    AdminToggleRow(
                        title = "Bloquear palavrões",
                        subtitle = "Quando ativo, filtra palavrões conhecidos no repertório e orienta o prompt.",
                        checked = config.blockProfanityTerms,
                        testTag = "admin_toggle_profanity",
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(blockProfanityTerms = enabled) }
                        },
                    )
                    AdminToggleRow(
                        title = "Exibir ícone admin no rodapé de Settings",
                        subtitle = "Oculto por padrão para usuários finais. Desligue para esconder novamente.",
                        checked = config.showAdminIconInSettings,
                        testTag = "admin_toggle_show_icon",
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(showAdminIconInSettings = enabled) }
                        },
                    )
                }
            }

            // Blocklist / Allowlist editors
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Regras de repertório (lista)", style = MaterialTheme.typography.titleMedium)

                    TermListEditor(
                        title = "Não pode passar (blocklist)",
                        placeholder = "Ex.: palavra ou expressão bloqueada",
                        draft = blockedDraft,
                        items = config.customBlockedTerms,
                        inputTag = "admin_blocked_input",
                        addTag = "admin_blocked_add",
                        onDraftChange = { blockedDraft = it },
                        onAdd = { term ->
                            onUpdateConfig { current ->
                                if (current.customBlockedTerms.any { it.equals(term, ignoreCase = true) }) current
                                else current.copy(customBlockedTerms = current.customBlockedTerms + term)
                            }
                            blockedDraft = ""
                        },
                        onRemove = { term ->
                            onUpdateConfig { current ->
                                current.copy(customBlockedTerms = current.customBlockedTerms.filterNot { it == term })
                            }
                        },
                    )

                    TermListEditor(
                        title = "Sempre permitir (allowlist)",
                        placeholder = "Ex.: termo liberado mesmo com filtro ativo",
                        draft = allowedDraft,
                        items = config.customAllowedTerms,
                        inputTag = "admin_allowed_input",
                        addTag = "admin_allowed_add",
                        onDraftChange = { allowedDraft = it },
                        onAdd = { term ->
                            onUpdateConfig { current ->
                                if (current.customAllowedTerms.any { it.equals(term, ignoreCase = true) }) current
                                else current.copy(customAllowedTerms = current.customAllowedTerms + term)
                            }
                            allowedDraft = ""
                        },
                        onRemove = { term ->
                            onUpdateConfig { current ->
                                current.copy(customAllowedTerms = current.customAllowedTerms.filterNot { it == term })
                            }
                        },
                    )

                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = {
                            if (it.length <= 280) {
                                hasEditedNote = true
                                noteDraft = it
                            }
                        },
                        label = { Text("Diretriz extra para o prompt (opcional)") },
                        placeholder = { Text("Ex.: Permitir humor ácido moderado em erros recorrentes…") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_filter_note_input"),
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            Text(
                                "${noteDraft.length}/280 · Salvo automaticamente",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    color = ChispaInkMuted,
                                ),
                            )
                        },
                    )
                }
            }

            // Live tester
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Testar repertório", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = testInput,
                        onValueChange = { testInput = it },
                        placeholder = { Text("Digite uma frase para testar se passa…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_tester_input"),
                        shape = RoundedCornerShape(12.dp),
                    )
                    if (testInput.isNotBlank()) {
                        val eval = remember(testInput, config) {
                            RepertoireFilter.evaluate(testInput, config)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (eval.allowed) ChispaSparkSoft else ChispaDanger.copy(alpha = 0.12f),
                            border = BorderStroke(
                                1.dp,
                                if (eval.allowed) ChispaSuccess.copy(alpha = 0.5f) else ChispaDanger.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (eval.allowed) Icons.Default.CheckCircle else Icons.Default.Block,
                                    contentDescription = null,
                                    tint = if (eval.allowed) ChispaSuccess else ChispaDanger,
                                )
                                Column {
                                    Text(
                                        text = if (eval.allowed) "PASSA" else "BLOQUEADO",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = if (eval.allowed) ChispaSuccess else ChispaDanger,
                                        ),
                                    )
                                    Text(
                                        text = eval.reason,
                                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    noteDraft = ""
                    hasEditedNote = true
                    onUpdateConfig {
                        AdminFilterConfig(showAdminIconInSettings = it.showAdminIconInSettings)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admin_reset_button"),
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, tint = ChispaInk)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Limpar filtros e listas", color = ChispaInk)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AdminToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TermListEditor(
    title: String,
    placeholder: String,
    draft: String,
    items: List<String>,
    inputTag: String,
    addTag: String,
    onDraftChange: (String) -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 80) onDraftChange(it) },
                placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag(inputTag),
                shape = RoundedCornerShape(10.dp),
            )
            Button(
                onClick = {
                    val cleaned = draft.trim()
                    if (cleaned.isNotEmpty()) onAdd(cleaned)
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag(addTag),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar termo")
            }
        }
        if (items.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items.forEach { term ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ChispaSparkSoft,
                        border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(term, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                            IconButton(onClick = { onRemove(term) }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remover $term",
                                    tint = ChispaSparkDark,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
