package com.example.lousa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.TaskRequirement
import com.example.lousa.model.formatLousaDate
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatNegativeIdleBadge
import java.util.UUID

private val PanelDark = Color(0xFF0B1220)
private val PanelCard = Color(0xFF111C2E)
private val PanelBorder = Color(0xFF22324A)
private val AccentTeal = Color(0xFF14B8A6)
private val AccentMint = Color(0xFF34D399)
private val AccentAmber = Color(0xFFF59E0B)
private val AccentRed = Color(0xFFF87171)

/**
 * Painel de configuração e estatísticas de um móvel-tarefa da Lousa.
 * Renderizado dentro do próprio container Box (sem android Dialog) para funcionar
 * sem crash tanto na tela do app quanto dentro do WindowManager overlay.
 */
@Composable
fun FurnitureTaskConfigOverlay(
    visible: Boolean,
    task: FurnitureTaskState?,
    nowMs: Long,
    onDismiss: () -> Unit,
    onUpdateToggles: (taskId: String, timerOnClick: Boolean, doubleClickCompletes: Boolean) -> Unit,
    onSaveDetails: (taskId: String, description: String, requirements: List<TaskRequirement>) -> Unit,
) {
    AnimatedVisibility(
        visible = visible && task != null,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val current = task ?: return@AnimatedVisibility
        var descriptionDraft by remember(current.taskId, visible) { mutableStateOf(current.description) }
        var newReqDraft by remember(current.taskId, visible) { mutableStateOf("") }
        val reqDrafts = remember(current.taskId, visible) {
            mutableStateListOf<TaskRequirement>().apply { addAll(current.requirements) }
        }
        var timerOnClick by remember(current.taskId, visible) { mutableStateOf(current.timerOnClick) }
        var doubleClickCompletes by remember(current.taskId, visible) { mutableStateOf(current.doubleClickCompletes) }

        val idleMs = current.idleDurationMs(nowMs)
        val idleRatio = current.negativeProportionalRatio(nowMs)
        val avgMs = current.averageDurationMs
        val bestMs = current.bestDurationMs

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC2020617))
                .clickable(onClick = onDismiss)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = PanelDark,
                border = BorderStroke(1.dp, PanelBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag("furniture_config_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${current.furnitureType.label} · Configurações e métricas",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("furniture_config_close"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar config", tint = Color.White)
                        }
                    }

                    HorizontalDivider(color = PanelBorder)

                    // Toggles obrigatórios do Config do móvel
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PanelCard,
                        border = BorderStroke(1.dp, PanelBorder),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.Timer, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Timer no clique", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "1º clique inicia cronômetro sobre o móvel",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                }
                                Switch(
                                    checked = timerOnClick,
                                    onCheckedChange = { checked ->
                                        timerOnClick = checked
                                        onUpdateToggles(current.taskId, checked, doubleClickCompletes)
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = AccentTeal),
                                    modifier = Modifier.testTag("toggle_timer_on_click"),
                                )
                            }

                            HorizontalDivider(color = PanelBorder.copy(alpha = 0.6f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = AccentMint, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Dois cliques conclui", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "2 cliques seguidos marcam como concluída",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                }
                                Switch(
                                    checked = doubleClickCompletes,
                                    onCheckedChange = { checked ->
                                        doubleClickCompletes = checked
                                        onUpdateToggles(current.taskId, timerOnClick, checked)
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = AccentMint),
                                    modifier = Modifier.testTag("toggle_double_click_complete"),
                                )
                            }
                        }
                    }

                    // Estatísticas & Cronômetro Negativo
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PanelCard,
                        border = BorderStroke(1.dp, PanelBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Histórico e cronômetros", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatMiniPill(
                                    icon = Icons.Default.Check,
                                    label = "Conclusões",
                                    value = "${current.completionCount}×",
                                    tint = AccentMint,
                                    modifier = Modifier.weight(1f),
                                )
                                StatMiniPill(
                                    icon = Icons.Default.Schedule,
                                    label = "Tempo médio",
                                    value = avgMs?.let { formatLousaDuration(it) } ?: "—",
                                    tint = AccentTeal,
                                    modifier = Modifier.weight(1f),
                                )
                                StatMiniPill(
                                    icon = Icons.Default.WorkspacePremium,
                                    label = "Recorde",
                                    value = bestMs?.let { formatLousaDuration(it) } ?: "—",
                                    tint = AccentAmber,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // Cronômetro negativo (baseado no tempo médio)
                            val baseLabel = if (current.hasRealAverageBase) {
                                "base média: ${formatLousaDuration(current.idleBaseDurationMs)}"
                            } else {
                                "base padrão: 30m"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (idleMs > 0L) Color(0x33450A0A) else Color(0x22065F46))
                                    .border(
                                        1.dp,
                                        if (idleMs > 0L) AccentRed.copy(alpha = 0.45f) else AccentMint.copy(alpha = 0.4f),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (current.isTimerRunning) Icons.Default.Timer else Icons.Default.TrendingDown,
                                        contentDescription = null,
                                        tint = if (current.isTimerRunning) AccentMint else AccentRed,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = if (current.isTimerRunning) "Tarefa em andamento" else "Tempo parada (negativo)",
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = baseLabel,
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        current.isTimerRunning -> formatLousaDuration(current.currentElapsedMs(nowMs))
                                        current.isCompleted -> "Concluída"
                                        else -> formatNegativeIdleBadge(idleMs, idleRatio)
                                    },
                                    color = when {
                                        current.isTimerRunning -> AccentMint
                                        current.isCompleted -> AccentMint
                                        else -> AccentRed
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            // Datas de cada conclusão
                            if (current.completionDatesMs.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Datas de conclusão", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        current.completionDatesMs.asReversed().take(10).forEach { ts ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color(0xFF1E293B))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(
                                                    text = formatLousaDate(ts),
                                                    color = Color(0xFFE2E8F0),
                                                    fontSize = 10.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Campo de Descrição
                    OutlinedTextField(
                        value = descriptionDraft,
                        onValueChange = { descriptionDraft = it },
                        label = { Text("Descrição da tarefa") },
                        placeholder = { Text("Explique o objetivo desta tarefa...") },
                        minLines = 2,
                        maxLines = 4,
                        colors = darkFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("furniture_description_input"),
                    )

                    // Campo de Regras / Requisitos
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Regras / Requisitos (a IA checa ao iniciar)",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = newReqDraft,
                                onValueChange = { newReqDraft = it },
                                placeholder = { Text("Ex.: juntar itens de limpeza, pôr luvas...") },
                                singleLine = true,
                                colors = darkFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("furniture_requirement_input"),
                            )
                            Button(
                                onClick = {
                                    val clean = newReqDraft.trim()
                                    if (clean.isNotEmpty()) {
                                        reqDrafts.add(TaskRequirement(id = UUID.randomUUID().toString(), text = clean))
                                        newReqDraft = ""
                                    }
                                },
                                enabled = newReqDraft.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentTeal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("furniture_add_requirement_button"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Adicionar requisito", tint = Color(0xFF042F2E))
                            }
                        }

                        if (reqDrafts.isEmpty()) {
                            Text(
                                text = "Nenhum requisito ainda. Adicione passos para a IA perguntar se você já cumpriu ao iniciar.",
                                color = Color(0xFF64748B),
                                fontSize = 11.sp,
                            )
                        } else {
                            reqDrafts.forEachIndexed { idx, req ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PanelCard)
                                        .padding(start = 2.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = req.isChecked,
                                        onCheckedChange = { checked ->
                                            reqDrafts[idx] = req.copy(isChecked = checked)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = AccentMint,
                                            uncheckedColor = Color(0xFF64748B),
                                        ),
                                    )
                                    Text(
                                        text = req.text,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { reqDrafts.removeAt(idx) },
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Remover requisito",
                                            tint = AccentRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Button(
                        onClick = {
                            onSaveDetails(current.taskId, descriptionDraft, reqDrafts.toList())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentTeal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("furniture_config_save_button"),
                    ) {
                        Text("Salvar detalhes", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, PanelBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = value,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color(0xFFE2E8F0),
    focusedBorderColor = AccentTeal,
    unfocusedBorderColor = PanelBorder,
    focusedLabelColor = AccentTeal,
    unfocusedLabelColor = Color(0xFF94A3B8),
    focusedPlaceholderColor = Color(0xFF64748B),
    unfocusedPlaceholderColor = Color(0xFF64748B),
    cursorColor = AccentTeal,
)
