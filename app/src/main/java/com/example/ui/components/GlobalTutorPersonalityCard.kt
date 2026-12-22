package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.model.GlobalTutorPersonality
import com.example.data.model.PERSONALITY_TONE_OPTIONS
import com.example.data.model.PersonalityItemKind
import com.example.data.model.SituationPersonalityConfig
import com.example.data.model.TutorSituationType
import com.example.data.remote.PersonalityPromptBuilder
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalTutorPersonalityCard(
    accountScope: String,
    personality: GlobalTutorPersonality,
    onUpdateGeneral: (String) -> Unit,
    onSetSituationEnabled: (TutorSituationType, Boolean) -> Unit,
    onSetSituationTone: (TutorSituationType, String) -> Unit,
    onAddSituationItem: (TutorSituationType, PersonalityItemKind, String) -> Unit,
    onRemoveSituationItem: (TutorSituationType, PersonalityItemKind, String) -> Unit,
    onSetUseCommunityReactions: (Boolean) -> Unit,
    onSetShareTraitsConsent: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var generalDraft by remember(accountScope) { mutableStateOf(personality.generalPersonality) }
    var hasUserEditedGeneral by remember(accountScope) { mutableStateOf(false) }
    var expandedSituation by remember(accountScope) { mutableStateOf<TutorSituationType?>(null) }
    var showShareConsentDialog by remember(accountScope) { mutableStateOf(false) }

    // Hydrate once if DataStore finishes emitting after initial composition without overwriting active typing
    LaunchedEffect(accountScope, personality.generalPersonality) {
        if (!hasUserEditedGeneral && personality.generalPersonality != generalDraft) {
            generalDraft = personality.generalPersonality
        }
    }

    // Auto-save after brief typing pause so edits survive closing the app immediately
    LaunchedEffect(generalDraft) {
        delay(400L)
        if (generalDraft.trim() != personality.generalPersonality) {
            onUpdateGeneral(generalDraft)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (generalDraft.trim() != personality.generalPersonality) {
                onUpdateGeneral(generalDraft)
            }
        }
    }

    ChispaCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_tutor_personality_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = ChispaSparkDark,
                )
                Text(
                    text = "Global Tutor Personality",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Text(
                text = "Personalidade global salva por conta (local e sincronizada com Supabase ao usar Sync Now / login). Frases, palavras e analogias são usadas apenas na situação certa, sem repetição mecânica, sem substituir correções, idioma-alvo ou nível CEFR.",
                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
            )

            OutlinedTextField(
                value = generalDraft,
                onValueChange = { next ->
                    if (next.length <= PersonalityPromptBuilder.MAX_GENERAL_CHARS) {
                        hasUserEditedGeneral = true
                        generalDraft = next
                    }
                },
                label = { Text("Personalidade geral do Chispa") },
                placeholder = { Text("Ex.: Direto, espirituoso, encorajador sem ser bajulador…") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personality_general_input"),
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Text(
                        text = "${generalDraft.length}/${PersonalityPromptBuilder.MAX_GENERAL_CHARS} · Salvo automaticamente",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            color = ChispaInkMuted,
                        ),
                    )
                },
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ChispaCream,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Reações da comunidade",
                        style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk),
                    )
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
                            Text(
                                text = "Use community reactions",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = "Usa a biblioteca compartilhada de reações anonimizadas, sempre na situação correta.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                            )

                        }
                        Switch(
                            checked = personality.useCommunityReactions,
                            onCheckedChange = onSetUseCommunityReactions,
                            modifier = Modifier.testTag("personality_use_community_toggle"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }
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
                            Text(
                                text = "Compartilhar traços anonimamente",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = if (personality.shareTraitsAnonymously) {
                                    "Consentimento ativo. Apenas traços anônimos de reação podem ser compartilhados; memórias pessoais e textos privados nunca são enviados."
                                } else {
                                    "Desativado por padrão. Ao ativar, pediremos sua permissão explícita garantindo anonimato total."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (personality.shareTraitsAnonymously) ChispaSparkDark else ChispaInkSecondary,
                                ),
                            )
                        }
                        Switch(
                            checked = personality.shareTraitsAnonymously,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) {
                                    showShareConsentDialog = true
                                } else {
                                    onSetShareTraitsConsent(false)
                                }
                            },
                            modifier = Modifier.testTag("personality_share_traits_toggle"),
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                        )
                    }
                }
            }

            Text(
                text = "Reações por situação",
                style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk),
            )

            TutorSituationType.entries.forEach { situation ->
                val cfg = personality.configFor(situation)
                val isExpanded = expandedSituation == situation
                SituationPersonalitySection(
                    situation = situation,
                    config = cfg,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedSituation = if (isExpanded) null else situation
                    },
                    onToggleEnabled = { enabled -> onSetSituationEnabled(situation, enabled) },
                    onSelectTone = { tone -> onSetSituationTone(situation, tone) },
                    onAddItem = { kind, value -> onAddSituationItem(situation, kind, value) },
                    onRemoveItem = { kind, value -> onRemoveSituationItem(situation, kind, value) },
                )
            }
        }
    }

    if (showShareConsentDialog) {
        AlertDialog(
            onDismissRequest = { showShareConsentDialog = false },
            modifier = Modifier.testTag("personality_share_consent_dialog"),
            title = {
                Text("Permitir compartilhamento anônimo?")
            },
            text = {
                Text(
                    "Ao confirmar, você autoriza que apenas traços de reação aprovados e totalmente anonimizados (tons, frases curtas, expressões e analogias desta seção) possam contribuir para a biblioteca da comunidade.\n\n" +
                        "Suas memórias pessoais (Global Tutor Memories), conversas, áudios, e-mail e identificador de conta nunca são compartilhados. Você pode revogar essa permissão a qualquer momento desligando o toggle.",
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showShareConsentDialog = false
                        onSetShareTraitsConsent(true)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("personality_share_consent_confirm"),
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                ) {
                    Text("Concordo e ativar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showShareConsentDialog = false },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("personality_share_consent_cancel"),
                ) {
                    Text("Cancelar", color = ChispaInkSecondary)
                }
            },
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SituationPersonalitySection(
    situation: TutorSituationType,
    config: SituationPersonalityConfig,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectTone: (String) -> Unit,
    onAddItem: (PersonalityItemKind, String) -> Unit,
    onRemoveItem: (PersonalityItemKind, String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("personality_situation_${situation.promptTag.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = ChispaCream,
        border = BorderStroke(
            width = 1.dp,
            color = if (config.enabled && config.hasContent()) ChispaSpark.copy(alpha = 0.45f) else ChispaBorder,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onToggleExpand,
                    color = ChispaCream,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Recolher ${situation.title}" else "Expandir ${situation.title}",
                            tint = ChispaInkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = situation.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (config.enabled) ChispaInk else ChispaInkMuted,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            val meta = buildList {
                                if (!config.enabled) {
                                    add("Desativada")
                                } else {
                                    if (config.tone.isNotBlank()) add(config.tone)
                                    val count = config.totalCustomItems()
                                    if (count > 0) add("$count item(ns)")
                                }
                            }.joinToString(" · ").ifEmpty { "Toque para personalizar" }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    color = if (config.enabled && config.hasContent()) ChispaSparkDark else ChispaInkMuted,
                                ),
                            )
                        }
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("personality_switch_${situation.promptTag.lowercase()}"),
                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = situation.description,
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                    )

                    Text(
                        text = "Tom da reação",
                        style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PERSONALITY_TONE_OPTIONS.forEach { tone ->
                            val selected = config.tone.equals(tone, ignoreCase = true)
                            Surface(
                                onClick = { onSelectTone(if (selected) "" else tone) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) ChispaSparkSoft else ChispaCream,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) ChispaSpark else ChispaBorder,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tone,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) ChispaSparkDark else ChispaInkSecondary,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    PersonalityItemEditor(
                        situation = situation,
                        kind = PersonalityItemKind.SURPRISE_EXPRESSION,
                        items = config.surpriseExpressions,
                        onAdd = { onAddItem(PersonalityItemKind.SURPRISE_EXPRESSION, it) },
                        onRemove = { onRemoveItem(PersonalityItemKind.SURPRISE_EXPRESSION, it) },
                    )
                    PersonalityItemEditor(
                        situation = situation,
                        kind = PersonalityItemKind.ADJECTIVE,
                        items = config.adjectives,
                        onAdd = { onAddItem(PersonalityItemKind.ADJECTIVE, it) },
                        onRemove = { onRemoveItem(PersonalityItemKind.ADJECTIVE, it) },
                    )
                    PersonalityItemEditor(
                        situation = situation,
                        kind = PersonalityItemKind.ANALOGY,
                        items = config.analogies,
                        onAdd = { onAddItem(PersonalityItemKind.ANALOGY, it) },
                        onRemove = { onRemoveItem(PersonalityItemKind.ANALOGY, it) },
                    )
                    PersonalityItemEditor(
                        situation = situation,
                        kind = PersonalityItemKind.PHRASE,
                        items = config.phrases,
                        onAdd = { onAddItem(PersonalityItemKind.PHRASE, it) },
                        onRemove = { onRemoveItem(PersonalityItemKind.PHRASE, it) },
                    )
                    PersonalityItemEditor(
                        situation = situation,
                        kind = PersonalityItemKind.WORD,
                        items = config.words,
                        onAdd = { onAddItem(PersonalityItemKind.WORD, it) },
                        onRemove = { onRemoveItem(PersonalityItemKind.WORD, it) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalityItemEditor(
    situation: TutorSituationType,
    kind: PersonalityItemKind,
    items: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var draft by remember(situation, kind) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = kind.label,
            style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 120) draft = it },
                placeholder = { Text(kind.placeholder, style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("personality_input_${situation.promptTag.lowercase()}_${kind.name.lowercase()}"),
                shape = RoundedCornerShape(10.dp),
            )
            Button(
                onClick = {
                    val cleaned = draft.trim()
                    if (cleaned.isNotEmpty()) {
                        onAdd(cleaned)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("personality_add_${situation.promptTag.lowercase()}_${kind.name.lowercase()}"),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar em ${kind.label}")
            }
        }
        if (items.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ChispaSparkSoft,
                        border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            IconButton(
                                onClick = { onRemove(item) },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remover $item",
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
