package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TaskItemEntity
import com.example.lousa.model.DailyPack
import com.example.lousa.model.DailyPackStats
import com.example.lousa.model.computeLivePackStats
import com.example.lousa.model.isPackExpired
import com.example.lousa.model.packDaysRemaining
import com.example.ui.theme.ChispaAmber
import com.example.ui.theme.ChispaAmberDark
import com.example.ui.theme.ChispaAmberSoft
import com.example.ui.theme.ChispaAmberText
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaDangerSoft
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSuccessSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.MonoFontFamily

/**
 * Seção 100% in-box (sem AlertDialog nativo) para gerenciar Packs do Modo Diário.
 * Preserva o Modo Diário Padrão intacto e permite alternar entre Padrão e um Pack salvo.
 */
@Composable
fun DailyPacksSection(
    tasks: List<TaskItemEntity>,
    dailyPacks: List<DailyPack>,
    activeDailyPackId: String?,
    onCreatePack: (name: String, taskIds: List<String>, durationDays: Int) -> Unit,
    onUpdatePack: (id: String, name: String, taskIds: List<String>, durationDays: Int) -> Unit,
    onDeletePack: (id: String) -> Unit,
    onActivatePack: (id: String) -> Unit,
    onDeactivateToDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowMs = remember(dailyPacks, activeDailyPackId, tasks.size) { System.currentTimeMillis() }
    val existingIds = remember(tasks) { tasks.filter { !it.isDeleted }.map { it.id }.toSet() }
    val completedIds = remember(tasks) { tasks.filter { !it.isDeleted && it.isCompleted }.map { it.id }.toSet() }
    val activePack = activeDailyPackId?.let { id -> dailyPacks.firstOrNull { it.id == id } }

    var showEditor by remember { mutableStateOf(false) }
    var editingPackId by remember { mutableStateOf<String?>(null) }
    var editorName by remember { mutableStateOf("") }
    var editorDays by remember { mutableIntStateOf(7) }
    var editorDaysText by remember { mutableStateOf("7") }
    val editorTaskIds = remember { mutableStateListOf<String>() }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    fun openCreate() {
        editingPackId = null
        editorName = ""
        editorDays = 7
        editorDaysText = "7"
        editorTaskIds.clear()
        showEditor = true
    }

    fun openEdit(pack: DailyPack) {
        editingPackId = pack.id
        editorName = pack.name
        editorDays = pack.durationDays.coerceIn(1, 365)
        editorDaysText = editorDays.toString()
        editorTaskIds.clear()
        editorTaskIds.addAll(pack.taskIds.filter { it in existingIds })
        showEditor = true
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChispaCream,
        border = BorderStroke(
            1.dp,
            if (activePack != null) ChispaSpark.copy(alpha = 0.65f) else ChispaBorder,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Cabeçalho + status atual (Padrão vs Pack ativo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = ChispaSparkDark,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Packs do Modo Diário",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = ChispaInk,
                            ),
                        )
                        val modeLabel = when {
                            activePack == null -> "Ativo agora: Modo Diário Padrão"
                            isPackExpired(activePack, nowMs) -> "Pack \"${activePack.name}\" finalizado"
                            else -> "Ativo: \"${activePack.name}\" · ${packDaysRemaining(activePack, nowMs)} dia(s) rest."
                        }
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (activePack != null) ChispaSparkDark else ChispaInkMuted,
                                fontWeight = if (activePack != null) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        )
                    }
                }
                OutlinedButton(
                    onClick = { if (showEditor) showEditor = false else openCreate() },
                    border = BorderStroke(1.dp, ChispaSpark),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pack_new_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = ChispaSparkDark,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Novo",
                        color = ChispaSparkDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Seletor rápido: Modo Diário Padrão
            Surface(
                onClick = {
                    if (activePack != null) onDeactivateToDefault()
                },
                shape = RoundedCornerShape(10.dp),
                color = if (activePack == null) ChispaSparkSoft else ChispaSurface,
                border = BorderStroke(
                    1.dp,
                    if (activePack == null) ChispaSpark else ChispaBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pack_mode_default_option"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modo Diário Padrão",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (activePack == null) ChispaSparkDark else ChispaInk,
                            ),
                        )
                        Text(
                            text = "Entrega diária normal configurada acima",
                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                        )
                    }
                    if (activePack == null) {
                        PackPill(text = "Ativo", bg = ChispaSpark, ink = Color.White)
                    } else {
                        Text(
                            text = "Usar Padrão",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ChispaSparkDark,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }

            // Editor inline (criar ou editar Pack)
            AnimatedVisibility(visible = showEditor) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ChispaSurface,
                    border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pack_editor_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (editingPackId == null) "Criar novo Pack" else "Editar Pack",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = ChispaSparkDark,
                            ),
                        )
                        OutlinedTextField(
                            value = editorName,
                            onValueChange = { editorName = it.take(40) },
                            label = { Text("Nome do Pack (ex: Fire, Water)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pack_name_input"),
                        )
                        Text(
                            text = "Duração (dias):",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ChispaInkSecondary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(3, 7, 14, 21, 30).forEach { days ->
                                FilterChip(
                                    selected = editorDays == days,
                                    onClick = {
                                        editorDays = days
                                        editorDaysText = days.toString()
                                    },
                                    label = { Text("${days}d", fontSize = 11.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("pack_days_chip_$days"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChispaSparkSoft,
                                        selectedLabelColor = ChispaSparkDark,
                                    ),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    editorDays = (editorDays - 1).coerceAtLeast(1)
                                    editorDaysText = editorDays.toString()
                                },
                                enabled = editorDays > 1,
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Diminuir dias", tint = ChispaInk)
                            }
                            OutlinedTextField(
                                value = editorDaysText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    editorDaysText = digits
                                    digits.toIntOrNull()?.let { editorDays = it.coerceIn(1, 365) }
                                },
                                label = { Text("Dias") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .width(96.dp)
                                    .testTag("pack_days_input"),
                            )
                            IconButton(
                                onClick = {
                                    editorDays = (editorDays + 1).coerceAtMost(365)
                                    editorDaysText = editorDays.toString()
                                },
                                enabled = editorDays < 365,
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Aumentar dias", tint = ChispaInk)
                            }
                        }

                        HorizontalDivider(color = ChispaBorder)

                        Text(
                            text = "Tarefas do Pack (${editorTaskIds.size} selecionada(s)):",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ChispaInkSecondary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        val availableTasks = remember(tasks) { tasks.filter { !it.isDeleted } }
                        if (availableTasks.isEmpty()) {
                            Text(
                                text = "Nenhuma tarefa cadastrada ainda. Crie tarefas na lista ou peça para a IA montar um Pack.",
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ChispaCream,
                                border = BorderStroke(1.dp, ChispaBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 190.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    availableTasks.forEach { task ->
                                        val checked = task.id in editorTaskIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    if (checked) editorTaskIds.remove(task.id)
                                                    else editorTaskIds.add(task.id)
                                                }
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    if (checked) editorTaskIds.remove(task.id)
                                                    else editorTaskIds.add(task.id)
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = ChispaSpark),
                                            )
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = if (task.isCompleted) ChispaInkMuted else ChispaInk,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (task.isCompleted) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Concluída",
                                                    tint = ChispaSuccess,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { showEditor = false },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Cancelar", color = ChispaInkSecondary)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    val safeName = editorName.trim().ifEmpty { "Pack ${dailyPacks.size + 1}" }
                                    val safeDays = editorDays.coerceIn(1, 365)
                                    val safeIds = editorTaskIds.toList()
                                    val targetId = editingPackId
                                    if (targetId == null) {
                                        onCreatePack(safeName, safeIds, safeDays)
                                    } else {
                                        onUpdatePack(targetId, safeName, safeIds, safeDays)
                                    }
                                    showEditor = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("pack_save_button"),
                            ) {
                                Text(
                                    text = if (editingPackId == null) "Criar Pack" else "Salvar Pack",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }

            // Lista de Packs salvos
            if (dailyPacks.isEmpty()) {
                Text(
                    text = "Nenhum Pack salvo ainda. Crie um Pack acima ou peça para a IA (ex: \"cria um pack Fire de 7 dias\").",
                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            } else {
                dailyPacks.forEach { pack ->
                    val isActive = pack.id == activeDailyPackId
                    val expired = isActive && isPackExpired(pack, nowMs)
                    val remainingDays = if (isActive) packDaysRemaining(pack, nowMs) else pack.durationDays
                    val liveStats = computeLivePackStats(pack, existingIds, completedIds)
                    val displayStats: DailyPackStats? = when {
                        isActive && expired -> pack.lastStats ?: liveStats
                        isActive -> liveStats
                        else -> pack.lastStats
                    }
                    val validTaskCount = pack.taskIds.count { it in existingIds }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) ChispaSurface else ChispaSurface.copy(alpha = 0.92f),
                        border = BorderStroke(
                            1.dp,
                            when {
                                expired -> ChispaAmber
                                isActive -> ChispaSpark
                                else -> ChispaBorder
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pack_card_${pack.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = pack.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = ChispaInk,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        when {
                                            expired -> PackPill("Concluído", ChispaAmberSoft, ChispaAmberText)
                                            isActive -> PackPill("Ativo · ${remainingDays}d rest.", ChispaSparkSoft, ChispaSparkDark)
                                        }
                                    }
                                    Text(
                                        text = "$validTaskCount tarefa(s) · ${pack.durationDays} dia(s)",
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { openEdit(pack) },
                                        modifier = Modifier.testTag("pack_edit_${pack.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Editar Pack ${pack.name}",
                                            tint = ChispaInkSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            confirmDeleteId = if (confirmDeleteId == pack.id) null else pack.id
                                        },
                                        modifier = Modifier.testTag("pack_delete_${pack.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Excluir Pack ${pack.name}",
                                            tint = ChispaDanger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            // Estatísticas (ativas ou finais)
                            if (displayStats != null) {
                                PackStatsBlock(
                                    label = when {
                                        expired -> "Resultado final"
                                        isActive -> "Progresso atual"
                                        else -> "Último resultado"
                                    },
                                    stats = displayStats,
                                    accentColor = if (expired) ChispaAmberDark else ChispaSuccess,
                                )
                            }

                            // Confirmação inline de exclusão
                            if (confirmDeleteId == pack.id) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ChispaDangerSoft,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Excluir \"${pack.name}\"?",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = ChispaDanger,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = { confirmDeleteId = null },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Não", color = ChispaInkSecondary, fontSize = 11.sp)
                                        }
                                        TextButton(
                                            onClick = {
                                                confirmDeleteId = null
                                                onDeletePack(pack.id)
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Excluir", color = ChispaDanger, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }

                            // Ação principal (Ativar / Desativar / Reiniciar)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isActive) {
                                    if (expired) {
                                        Button(
                                            onClick = { onActivatePack(pack.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("pack_restart_${pack.id}"),
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Reiniciar", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onDeactivateToDefault,
                                        border = BorderStroke(1.dp, ChispaBorder),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("pack_deactivate_${pack.id}"),
                                    ) {
                                        Icon(Icons.Default.StopCircle, contentDescription = null, tint = ChispaInkSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Voltar p/ Padrão", fontSize = 11.sp, color = ChispaInk, fontWeight = FontWeight.SemiBold)
                                    }
                                } else {
                                    Button(
                                        onClick = { onActivatePack(pack.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("pack_activate_${pack.id}"),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Ativar Pack", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Banner compacto exibido na lista de tarefas quando um Pack está ativo ou finalizado.
 */
@Composable
fun ActivePackSummaryBanner(
    pack: DailyPack,
    tasks: List<TaskItemEntity>,
    nowMs: Long,
    onOpenPacksManager: () -> Unit,
    onRestartPack: () -> Unit,
    onSwitchToDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val existingIds = remember(tasks) { tasks.filter { !it.isDeleted }.map { it.id }.toSet() }
    val completedIds = remember(tasks) { tasks.filter { !it.isDeleted && it.isCompleted }.map { it.id }.toSet() }
    val expired = isPackExpired(pack, nowMs)
    val remainingDays = packDaysRemaining(pack, nowMs)
    val stats = if (expired) {
        pack.lastStats ?: computeLivePackStats(pack, existingIds, completedIds)
    } else {
        computeLivePackStats(pack, existingIds, completedIds)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (expired) ChispaAmberSoft.copy(alpha = 0.85f) else ChispaSparkSoft.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (expired) ChispaAmber else ChispaSpark.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_pack_summary_banner"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = if (expired) ChispaAmberDark else ChispaSparkDark,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = if (expired) "Pack \"${pack.name}\" finalizado!" else "Pack ativo: ${pack.name}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (expired) ChispaAmberText else ChispaSparkDark,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (expired) "Período de ${pack.durationDays} dia(s) encerrado"
                            else "$remainingDays dia(s) restante(s) · ${stats.totalCount} tarefa(s)",
                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                        )
                    }
                }
                TextButton(
                    onClick = onOpenPacksManager,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Gerenciar",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChispaSparkDark,
                    )
                }
            }

            PackStatsBlock(
                label = if (expired) "Estatísticas finais" else "Progresso do Pack",
                stats = stats,
                accentColor = if (expired) ChispaAmberDark else ChispaSuccess,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (expired) {
                    Button(
                        onClick = onRestartPack,
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("banner_pack_restart_button"),
                    ) {
                        Text("Reiniciar Pack", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = onSwitchToDefault,
                    border = BorderStroke(1.dp, if (expired) ChispaAmberDark.copy(alpha = 0.5f) else ChispaSpark.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("banner_pack_default_button"),
                ) {
                    Text(
                        text = "Voltar ao Padrão",
                        fontSize = 11.sp,
                        color = ChispaInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PackStatsBlock(
    label: String,
    stats: DailyPackStats,
    accentColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = ChispaInkSecondary,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Text(
                text = "${stats.percent}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily,
                ),
            )
        }
        LinearProgressIndicator(
            progress = { (stats.percent / 100f).coerceIn(0f, 1f) },
            color = accentColor,
            trackColor = ChispaBorder.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PackPill("${stats.doneCount} feitas", ChispaSuccessSoft, ChispaSuccess)
            PackPill("${stats.notDoneCount} não feitas", ChispaDangerSoft, ChispaDanger)
        }
    }
}

@Composable
private fun PackPill(
    text: String,
    bg: Color,
    ink: Color,
) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = ink,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
