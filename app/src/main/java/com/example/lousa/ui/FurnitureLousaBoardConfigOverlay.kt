package com.example.lousa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.lousa.model.AutoRecoverPreset
import com.example.lousa.model.EraserSizePreset
import com.example.lousa.model.LousaBoardSettings
import com.example.lousa.model.formatLousaDuration
import kotlin.math.abs
import kotlin.math.roundToLong

private val BoardCfgBg = Color(0xFF0B1220)
private val BoardCfgCard = Color(0xFF111C2E)
private val BoardCfgBorder = Color(0xFF22324A)
private val BoardCfgTeal = Color(0xFF14B8A6)
private val BoardCfgMint = Color(0xFF34D399)
private val BoardCfgAmber = Color(0xFFF59E0B)

private val BoardBgColorOptions = listOf(
    "Branca" to 0xFFFFFFFFL,
    "Creme" to 0xFFF8FAFCL,
    "Cinza" to 0xFFE2E8F0L,
    "Menta" to 0xFFECFDF5L,
    "Azul" to 0xFF0C1524L,
    "Escura" to 0xFF0A111DL,
)

private val MeshColorOptions = listOf(
    "Preta" to 0xFF04060AL,
    "Grafite" to 0xFF1E293BL,
    "Marinho" to 0xFF0B1730L,
    "Roxa" to 0xFF1E1030L,
    "Verde" to 0xFF062019L,
    "Clara" to 0xFFE2E8F0L,
)

/**
 * Painel de Config da Lousa (in-box, sem Dialog nativo, seguro dentro do overlay):
 * - Tamanho da borracha (P, M, G, GG + slider)
 * - Tempo para a lousa começar a se fechar/apagar novamente (desativado por padrão)
 *   Lembrando: móveis concluídos sempre permanecem visíveis.
 */
@Composable
fun FurnitureLousaBoardConfigOverlay(
    visible: Boolean,
    settings: LousaBoardSettings,
    boardCount: Int = 1,
    currentBoardTitle: String = "Lousa",
    onDismiss: () -> Unit,
    onSaveSettings: (LousaBoardSettings) -> Unit,
    onDeleteCurrentBoard: (() -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        var eraserRadius by remember(visible, settings) { mutableFloatStateOf(settings.eraserRadiusFraction) }
        var autoRecoverEnabled by remember(visible, settings) { mutableStateOf(settings.autoRecoverEnabled) }
        var autoRecoverDelayMs by remember(visible, settings) { mutableLongStateOf(settings.autoRecoverDelayMs) }
        var defaultTasksPerBoard by remember(visible, settings) { mutableIntStateOf(settings.defaultTasksPerBoard.coerceIn(0, 10)) }
        var boardBgColorArgb by remember(visible, settings) { mutableLongStateOf(settings.boardBackgroundColorArgb) }
        var meshColorArgb by remember(visible, settings) { mutableLongStateOf(settings.meshColorArgb) }
        var confirmDelete by remember(visible) { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC2020617))
                .clickable(onClick = onDismiss)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = BoardCfgBg,
                border = BorderStroke(1.dp, BoardCfgBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag("lousa_board_config_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Configurações da Lousa", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Borracha, área 4× e tempo de fechamento", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("lousa_board_config_close"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar config da lousa", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    HorizontalDivider(color = BoardCfgBorder)

                    // 1. Tamanho da borracha
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BoardCfgCard,
                        border = BorderStroke(1.dp, BoardCfgBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoFixNormal, contentDescription = null, tint = BoardCfgTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tamanho da borracha", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EraserSizePreset.entries.forEach { preset ->
                                    val selected = abs(eraserRadius - preset.radiusFraction) < 0.018f
                                    FilterChip(
                                        selected = selected,
                                        onClick = { eraserRadius = preset.radiusFraction },
                                        label = { Text("${preset.shortLabel} · ${preset.label}", fontSize = 10.5.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = Color(0xFF17263C),
                                            labelColor = Color(0xFFCBD5E1),
                                            selectedContainerColor = BoardCfgTeal,
                                            selectedLabelColor = Color(0xFF042F2E),
                                        ),
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Slider(
                                    value = eraserRadius,
                                    onValueChange = { eraserRadius = it },
                                    valueRange = 0.04f..0.20f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = BoardCfgTeal,
                                        activeTrackColor = BoardCfgTeal,
                                        inactiveTrackColor = Color(0xFF1E293B),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .testTag("board_cfg_eraser_slider"),
                                )
                                Text(
                                    text = "${(eraserRadius * 100f).roundToLong()}",
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }

                    // 2. Auto-apagar / fechar a malha novamente
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BoardCfgCard,
                        border = BorderStroke(1.dp, BoardCfgBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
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
                                    Icon(Icons.Default.HistoryToggleOff, contentDescription = null, tint = BoardCfgAmber, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Fechar malha sozinha", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (autoRecoverEnabled) {
                                                "Após ${formatLousaDuration(autoRecoverDelayMs)}, o trecho limpo volta a fechar"
                                            } else {
                                                "Desativado — a área limpa permanece aberta"
                                            },
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                                Switch(
                                    checked = autoRecoverEnabled,
                                    onCheckedChange = { autoRecoverEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = BoardCfgAmber),
                                    modifier = Modifier.testTag("toggle_auto_recover_mesh"),
                                )
                            }

                            if (autoRecoverEnabled) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    AutoRecoverPreset.entries.forEach { preset ->
                                        val selected = abs(autoRecoverDelayMs - preset.delayMs) < 1000L
                                        FilterChip(
                                            selected = selected,
                                            onClick = { autoRecoverDelayMs = preset.delayMs },
                                            label = { Text(preset.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = Color(0xFF17263C),
                                                labelColor = Color(0xFFCBD5E1),
                                                selectedContainerColor = BoardCfgAmber,
                                                selectedLabelColor = Color(0xFF451A03),
                                            ),
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Tempo", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                                    Slider(
                                        value = (autoRecoverDelayMs / 1000f).coerceIn(10f, 600f),
                                        onValueChange = { secs -> autoRecoverDelayMs = (secs.roundToLong()) * 1000L },
                                        valueRange = 10f..600f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = BoardCfgAmber,
                                            activeTrackColor = BoardCfgAmber,
                                            inactiveTrackColor = Color(0xFF1E293B),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 6.dp)
                                            .height(26.dp)
                                            .testTag("board_cfg_recover_slider"),
                                    )
                                    Text(
                                        text = formatLousaDuration(autoRecoverDelayMs),
                                        color = BoardCfgAmber,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Text(
                                text = "Nota: apenas os móveis marcados como concluídos (V) permanecem visíveis mesmo se a lousa inteira se fechar de novo.",
                                color = BoardCfgMint.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                            )
                        }
                    }

                    // 3. Quantidade padrão de tarefas por nova lousa
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BoardCfgCard,
                        border = BorderStroke(1.dp, BoardCfgBorder),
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
                                    Icon(Icons.Default.GridView, contentDescription = null, tint = BoardCfgTeal, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Tasks por nova lousa", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "Padrão ao criar lousas (sem repetir tasks já usadas)",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    IconButton(
                                        onClick = { defaultTasksPerBoard = (defaultTasksPerBoard - 1).coerceAtLeast(0) },
                                        enabled = defaultTasksPerBoard > 0,
                                        modifier = Modifier.testTag("board_cfg_tasks_minus"),
                                    ) {
                                        Icon(
                                            Icons.Default.Remove,
                                            contentDescription = "Diminuir quantidade padrão",
                                            tint = if (defaultTasksPerBoard > 0) Color.White else Color(0xFF475569),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = defaultTasksPerBoard.toString(),
                                        color = BoardCfgTeal,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp).testTag("board_cfg_tasks_value"),
                                    )
                                    IconButton(
                                        onClick = { defaultTasksPerBoard = (defaultTasksPerBoard + 1).coerceAtMost(10) },
                                        enabled = defaultTasksPerBoard < 10,
                                        modifier = Modifier.testTag("board_cfg_tasks_plus"),
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Aumentar quantidade padrão",
                                            tint = if (defaultTasksPerBoard < 10) Color.White else Color(0xFF475569),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                listOf(0, 3, 5, 8, 10).forEach { count ->
                                    val selected = defaultTasksPerBoard == count
                                    FilterChip(
                                        selected = selected,
                                        onClick = { defaultTasksPerBoard = count },
                                        label = { Text("$count", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = Color(0xFF17263C),
                                            labelColor = Color(0xFFCBD5E1),
                                            selectedContainerColor = BoardCfgTeal,
                                            selectedLabelColor = Color(0xFF042F2E),
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    // 3b. Cores da Lousa e da Malha
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BoardCfgCard,
                        border = BorderStroke(1.dp, BoardCfgBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Palette, contentDescription = null, tint = BoardCfgTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cores da Lousa", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Cor da lousa (padrão: branca)", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    BoardBgColorOptions.forEach { (label, argb) ->
                                        ColorSwatchChip(
                                            label = label,
                                            color = Color(argb),
                                            selected = boardBgColorArgb == argb,
                                            onClick = { boardBgColorArgb = argb },
                                            testTag = "board_bg_color_${label.lowercase()}",
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = BoardCfgBorder.copy(alpha = 0.6f))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Cor da malha que tampa (padrão: preta)", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    MeshColorOptions.forEach { (label, argb) ->
                                        ColorSwatchChip(
                                            label = label,
                                            color = Color(argb),
                                            selected = meshColorArgb == argb,
                                            onClick = { meshColorArgb = argb },
                                            testTag = "mesh_color_${label.lowercase()}",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSaveSettings(
                                LousaBoardSettings(
                                    eraserRadiusFraction = eraserRadius,
                                    autoRecoverEnabled = autoRecoverEnabled,
                                    autoRecoverDelayMs = autoRecoverDelayMs,
                                    defaultTasksPerBoard = defaultTasksPerBoard.coerceIn(0, 10),
                                    boardBackgroundColorArgb = boardBgColorArgb,
                                    meshColorArgb = meshColorArgb,
                                ),
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BoardCfgTeal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("lousa_board_config_save"),
                    ) {
                        Text("Salvar configurações", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }

                    // 4. Excluir lousa atual (com confirmação inline segura no overlay)
                    if (onDeleteCurrentBoard != null) {
                        val canDelete = boardCount > 1
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (canDelete) Color(0xFF231218) else BoardCfgCard,
                            border = BorderStroke(1.dp, if (canDelete) Color(0xFF7F1D1D) else BoardCfgBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (!confirmDelete) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Excluir $currentBoardTitle",
                                                color = if (canDelete) Color(0xFFFCA5A5) else Color(0xFF64748B),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = if (canDelete) {
                                                    "Remove apenas a lousa; suas tarefas continuam salvas."
                                                } else {
                                                    "Crie outra lousa antes de excluir a única existente."
                                                },
                                                color = Color(0xFF94A3B8),
                                                fontSize = 10.sp,
                                            )
                                        }
                                        IconButton(
                                            onClick = { confirmDelete = true },
                                            enabled = canDelete,
                                            modifier = Modifier.testTag("board_cfg_delete_board_button"),
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Excluir lousa atual",
                                                tint = if (canDelete) Color(0xFFF87171) else Color(0xFF475569),
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Confirmar exclusão de $currentBoardTitle? As tarefas pendentes ficam livres para novas lousas.",
                                        color = Color(0xFFFECACA),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { confirmDelete = false },
                                            border = BorderStroke(1.dp, BoardCfgBorder),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) {
                                            Text("Cancelar", color = Color(0xFFCBD5E1), fontSize = 11.5.sp)
                                        }
                                        Button(
                                            onClick = {
                                                confirmDelete = false
                                                onDismiss()
                                                onDeleteCurrentBoard()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("board_cfg_delete_confirm_button"),
                                        ) {
                                            Text("Excluir", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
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
}

@Composable
private fun ColorSwatchChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val lum = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    val checkTint = if (lum > 0.55f) Color(0xFF0F172A) else Color.White
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) BoardCfgTeal else Color(0xFF64748B),
                    shape = CircleShape,
                ),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selecionado",
                    tint = checkTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) BoardCfgTeal else Color(0xFFCBD5E1),
            fontSize = 9.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
