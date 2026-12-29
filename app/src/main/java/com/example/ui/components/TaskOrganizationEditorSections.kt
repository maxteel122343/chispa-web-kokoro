package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TaskItemEntity
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.TASK_CATEGORY_COLOR_PALETTE
import com.example.lousa.model.TaskCategory
import com.example.lousa.model.TaskLinkRule
import com.example.lousa.model.TaskLinkTrigger
import com.example.lousa.model.TaskSubcategory
import com.example.lousa.model.formatDurationFriendly
import com.example.lousa.model.formatLinkTriggerLabel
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
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.MonoFontFamily
import java.util.UUID

@Composable
internal fun CategoryColorPickerRow(
    selectedColorArgb: Long,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TASK_CATEGORY_COLOR_PALETTE.forEach { colorArgb ->
            val selected = colorArgb == selectedColorArgb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onSelectColor(colorArgb) }
                    .padding(3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(colorArgb))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) ChispaInk else Color.White.copy(alpha = 0.7f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Cor selecionada",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategorySelectionSection(
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
    selectedCategoryId: String?,
    selectedSubcategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    onSelectSubcategory: (String?) -> Unit,
    onCreateCategory: ((name: String, colorArgb: Long) -> TaskCategory)?,
    onCreateSubcategory: ((categoryId: String, name: String, colorArgb: Long) -> TaskSubcategory)?,
    onDeleteCategory: ((String) -> Unit)?,
    onDeleteSubcategory: ((String) -> Unit)?,
) {
    var showNewCat by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }
    var newCatColor by remember { mutableLongStateOf(TASK_CATEGORY_COLOR_PALETTE.first()) }

    var showNewSub by remember { mutableStateOf(false) }
    var newSubName by remember { mutableStateOf("") }
    var newSubColor by remember { mutableLongStateOf(TASK_CATEGORY_COLOR_PALETTE[1]) }

    val availableSubs = remember(subcategories, selectedCategoryId) {
        if (selectedCategoryId == null) emptyList()
        else subcategories.filter { it.categoryId == selectedCategoryId }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChispaCream,
        border = BorderStroke(1.dp, ChispaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Categoria e Subcategoria",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = ChispaInk,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                if (onCreateCategory != null) {
                    TextButton(
                        onClick = { showNewCat = !showNewCat },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toggle_new_category_button"),
                    ) {
                        Text(
                            text = if (showNewCat) "Fechar" else "+ Nova",
                            color = ChispaSparkDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Chips de categorias
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = {
                        onSelectCategory(null)
                        onSelectSubcategory(null)
                    },
                    label = { Text("Sem categoria", fontSize = 11.sp) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                categories.forEach { cat ->
                    val isSelected = selectedCategoryId == cat.id
                    val cColor = Color(cat.colorArgb)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (isSelected) {
                                onSelectCategory(null)
                                onSelectSubcategory(null)
                            } else {
                                onSelectCategory(cat.id)
                                onSelectSubcategory(null)
                            }
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(cColor),
                            )
                        },
                        label = { Text(cat.name, fontSize = 11.sp, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cColor.copy(alpha = 0.22f),
                            selectedLabelColor = ChispaInk,
                        ),
                    )
                }
            }

            if (selectedCategoryId != null && onDeleteCategory != null) {
                val activeCat = categories.firstOrNull { it.id == selectedCategoryId }
                if (activeCat != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Selecionada: ${activeCat.name}",
                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                        )
                        TextButton(
                            onClick = {
                                onDeleteCategory(activeCat.id)
                                onSelectCategory(null)
                                onSelectSubcategory(null)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Excluir cat.", color = ChispaDanger, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Criar nova categoria inline
            if (showNewCat && onCreateCategory != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ChispaSurface,
                    border = BorderStroke(1.dp, ChispaBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = newCatName,
                            onValueChange = { newCatName = it },
                            label = { Text("Nome da categoria") },
                            placeholder = { Text("Ex.: Casa, Trabalho, Saúde…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_category_name_input"),
                            shape = RoundedCornerShape(10.dp),
                        )
                        CategoryColorPickerRow(
                            selectedColorArgb = newCatColor,
                            onSelectColor = { newCatColor = it },
                        )
                        Button(
                            onClick = {
                                val clean = newCatName.trim()
                                if (clean.isNotEmpty()) {
                                    val created = onCreateCategory(clean, newCatColor)
                                    onSelectCategory(created.id)
                                    onSelectSubcategory(null)
                                    newCatName = ""
                                    showNewCat = false
                                }
                            },
                            enabled = newCatName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(newCatColor)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_new_category_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Criar categoria", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Subcategorias da categoria selecionada
            if (selectedCategoryId != null) {
                HorizontalDivider(color = ChispaBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Subcategoria (opcional)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = ChispaInkSecondary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    if (onCreateSubcategory != null) {
                        TextButton(
                            onClick = { showNewSub = !showNewSub },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toggle_new_subcategory_button"),
                        ) {
                            Text(
                                text = if (showNewSub) "Fechar" else "+ Nova sub.",
                                color = ChispaSparkDark,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (availableSubs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedSubcategoryId == null,
                            onClick = { onSelectSubcategory(null) },
                            label = { Text("Nenhuma", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        availableSubs.forEach { sub ->
                            val isSelected = selectedSubcategoryId == sub.id
                            val sColor = Color(sub.colorArgb)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectSubcategory(if (isSelected) null else sub.id) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(sColor),
                                    )
                                },
                                trailingIcon = if (onDeleteSubcategory != null && isSelected) {
                                    {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remover subcategoria",
                                            tint = ChispaDanger,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable {
                                                    onDeleteSubcategory(sub.id)
                                                    onSelectSubcategory(null)
                                                },
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = { Text(sub.name, fontSize = 11.sp, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = sColor.copy(alpha = 0.22f),
                                    selectedLabelColor = ChispaInk,
                                ),
                            )
                        }
                    }
                }
                if (showNewSub && onCreateSubcategory != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ChispaSurface,
                        border = BorderStroke(1.dp, ChispaBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = newSubName,
                                onValueChange = { newSubName = it },
                                label = { Text("Nome da subcategoria") },
                                placeholder = { Text("Ex.: Cozinha, Urgente…") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_subcategory_name_input"),
                                shape = RoundedCornerShape(10.dp),
                            )
                            CategoryColorPickerRow(
                                selectedColorArgb = newSubColor,
                                onSelectColor = { newSubColor = it },
                            )
                            Button(
                                onClick = {
                                    val clean = newSubName.trim()
                                    if (clean.isNotEmpty()) {
                                        val created = onCreateSubcategory(selectedCategoryId, clean, newSubColor)
                                        onSelectSubcategory(created.id)
                                        newSubName = ""
                                        showNewSub = false
                                    }
                                },
                                enabled = newSubName.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(newSubColor)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("save_new_subcategory_button"),
                            ) {
                                Text("Criar subcategoria", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeadlineSection(
    deadlineDateIso: String,
    deadlineTimeText: String,
    onDateChange: (String) -> Unit,
    onTimeChange: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChispaCream,
        border = BorderStroke(1.dp, ChispaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(16.dp))
                Text(
                    text = "Prazo limite (Deadline)",
                    style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk, fontWeight = FontWeight.SemiBold),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = deadlineDateIso,
                    onValueChange = { onDateChange(it.take(10)) },
                    label = { Text("Data (AAAA-MM-DD)") },
                    placeholder = { Text("2026-12-30") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("task_editor_deadline_date_input"),
                    shape = RoundedCornerShape(10.dp),
                )
                OutlinedTextField(
                    value = deadlineTimeText,
                    onValueChange = { onTimeChange(it.take(5)) },
                    label = { Text("Hora (HH:MM)") },
                    placeholder = { Text("18:00") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("task_editor_deadline_time_input"),
                    shape = RoundedCornerShape(10.dp),
                )
            }
        }
    }
}

@Composable
internal fun TaskLinkingSection(
    currentTaskId: String?,
    linkingEnabled: Boolean,
    links: List<TaskLinkRule>,
    availableTasks: List<TaskItemEntity>,
    onToggleEnabled: (Boolean) -> Unit,
    onAddRule: (TaskLinkRule) -> Unit,
    onRemoveRule: (String) -> Unit,
) {
    val candidates = remember(availableTasks, currentTaskId) {
        availableTasks.filter { !it.isDeleted && it.id != currentTaskId }
    }
    var selectedTargetId by remember(candidates) { mutableStateOf(candidates.firstOrNull()?.id) }
    var selectedTrigger by remember { mutableStateOf(TaskLinkTrigger.ON_COMPLETE) }
    var delayMinutesText by remember { mutableStateOf("60") }
    var autoStart by remember { mutableStateOf(true) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChispaCream,
        border = BorderStroke(1.dp, ChispaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Link, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Linkagem entre tarefas",
                        style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk, fontWeight = FontWeight.SemiBold),
                    )
                }
                Switch(
                    checked = linkingEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                    modifier = Modifier.testTag("task_editor_linking_switch"),
                )
            }

            if (linkingEnabled) {
                // Regras existentes
                if (links.isNotEmpty()) {
                    links.forEach { rule ->
                        val targetLabel = availableTasks.firstOrNull { it.id == rule.targetTaskId }?.title
                            ?: rule.targetTaskTitle.ifBlank { "Tarefa" }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ChispaSurface,
                            border = BorderStroke(1.dp, ChispaBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "→ $targetLabel",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = ChispaInk,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatLinkTriggerLabel(rule.trigger, rule.delayMinutes).replaceFirstChar { it.uppercase() }} · ${if (rule.autoStart) "Inicia automaticamente" else "Abre pendente"}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                    )
                                }
                                IconButton(onClick = { onRemoveRule(rule.id) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Remover link",
                                        tint = ChispaDanger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (candidates.isEmpty()) {
                    Text(
                        text = "Crie outra tarefa para poder linkar.",
                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                    )
                } else {
                    HorizontalDivider(color = ChispaBorder)
                    Text(
                        text = "Disparar qual tarefa?",
                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        candidates.forEach { task ->
                            FilterChip(
                                selected = selectedTargetId == task.id,
                                onClick = { selectedTargetId = task.id },
                                label = { Text(task.title, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChispaSparkSoft,
                                    selectedLabelColor = ChispaSparkDark,
                                ),
                            )
                        }
                    }

                    Text(
                        text = "Quando disparar?",
                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TaskLinkTrigger.entries.forEach { trig ->
                            FilterChip(
                                selected = selectedTrigger == trig,
                                onClick = { selectedTrigger = trig },
                                label = { Text(trig.shortLabel, fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFE3F2F6),
                                    selectedLabelColor = Color(0xFF1F7A8C),
                                ),
                            )
                        }
                    }

                    if (selectedTrigger == TaskLinkTrigger.AFTER_START_DELAY) {
                        OutlinedTextField(
                            value = delayMinutesText,
                            onValueChange = { delayMinutesText = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Minutos após iniciar (ex.: 300 = 5h)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(15, 30, 60, 120, 300).forEach { mins ->
                                FilterChip(
                                    selected = delayMinutesText == mins.toString(),
                                    onClick = { delayMinutesText = mins.toString() },
                                    label = { Text(formatDurationFriendly(mins), fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Iniciar tarefa destino automaticamente",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                        )
                        Switch(
                            checked = autoStart,
                            onCheckedChange = { autoStart = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = ChispaSuccess),
                        )
                    }

                    Button(
                        onClick = {
                            val target = candidates.firstOrNull { it.id == selectedTargetId } ?: return@Button
                            val delayMins = if (selectedTrigger == TaskLinkTrigger.AFTER_START_DELAY) {
                                delayMinutesText.toIntOrNull()?.coerceIn(1, 10_080) ?: 60
                            } else {
                                0
                            }
                            onAddRule(
                                TaskLinkRule(
                                    id = UUID.randomUUID().toString(),
                                    targetTaskId = target.id,
                                    targetTaskTitle = target.title,
                                    trigger = selectedTrigger,
                                    delayMinutes = delayMins,
                                    autoStart = autoStart,
                                ),
                            )
                        },
                        enabled = selectedTargetId != null,
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("task_editor_add_link_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adicionar link", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SubtasksEditorSection(
    editingTaskId: String?,
    allTasks: List<TaskItemEntity>,
    allMetadataById: Map<String, FurnitureTaskState>,
    selectedParentTaskId: String?,
    newSubtaskTitles: List<String>,
    onSelectParentTaskId: (String?) -> Unit,
    onAddNewSubtaskTitle: (String) -> Unit,
    onRemoveNewSubtaskTitleAt: (Int) -> Unit,
    onToggleSubtaskCompleted: ((TaskItemEntity) -> Unit)?,
    onDeleteSubtask: ((String) -> Unit)?,
) {
    var draftTitle by remember { mutableStateOf("") }
    val existingChildren = remember(editingTaskId, allTasks, allMetadataById) {
        if (editingTaskId == null) emptyList()
        else allTasks.filter { !it.isDeleted && allMetadataById[it.id]?.parentTaskId == editingTaskId }
    }
    val parentCandidates = remember(allTasks, editingTaskId, allMetadataById) {
        allTasks.filter {
            !it.isDeleted &&
                it.id != editingTaskId &&
                allMetadataById[it.id]?.parentTaskId != editingTaskId
        }
    }
    val totalCount = existingChildren.size + newSubtaskTitles.size
    val doneCount = existingChildren.count { it.isCompleted }
    val fraction = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
    val percent = (fraction * 100f).toInt().coerceIn(0, 100)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChispaCream,
        border = BorderStroke(1.dp, ChispaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.SubdirectoryArrowRight, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Subtarefas (com %)",
                        style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk, fontWeight = FontWeight.SemiBold),
                    )
                }
                if (totalCount > 0) {
                    Text(
                        text = "$doneCount/$totalCount · $percent%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (percent == 100) ChispaSuccess else ChispaSparkDark,
                        ),
                    )
                }
            }

            if (totalCount > 0) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = if (percent == 100) ChispaSuccess else ChispaSpark,
                    trackColor = ChispaBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
            }

            // Subtarefas já salvas
            existingChildren.forEach { child ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChispaSurface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = child.isCompleted,
                        onCheckedChange = { onToggleSubtaskCompleted?.invoke(child) },
                        colors = CheckboxDefaults.colors(checkedColor = ChispaSuccess),
                    )
                    Text(
                        text = child.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (child.isCompleted) ChispaInkMuted else ChispaInk,
                            textDecoration = if (child.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (onDeleteSubtask != null) {
                        IconButton(onClick = { onDeleteSubtask(child.id) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Excluir subtarefa",
                                tint = ChispaDanger,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Rascunhos de novas subtarefas
            newSubtaskTitles.forEachIndexed { idx, subTitle ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChispaSurface)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Nova: $subTitle",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { onRemoveNewSubtaskTitleAt(idx) }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Remover subtarefa rascunho",
                            tint = ChispaDanger,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Campo para adicionar subtarefa
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    placeholder = { Text("Adicionar subtarefa…") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("task_editor_subtask_input"),
                    shape = RoundedCornerShape(10.dp),
                )
                Button(
                    onClick = {
                        val clean = draftTitle.trim()
                        if (clean.isNotEmpty()) {
                            onAddNewSubtaskTitle(clean)
                            draftTitle = ""
                        }
                    },
                    enabled = draftTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("task_editor_add_subtask_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Adicionar subtarefa")
                }
            }

            // Vincular esta tarefa como filha de outra (opcional)
            if (parentCandidates.isNotEmpty()) {
                HorizontalDivider(color = ChispaBorder)
                Text(
                    text = "Esta tarefa é filha de: (opcional)",
                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedParentTaskId == null,
                        onClick = { onSelectParentTaskId(null) },
                        label = { Text("Nenhuma", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    parentCandidates.forEach { parent ->
                        FilterChip(
                            selected = selectedParentTaskId == parent.id,
                            onClick = {
                                onSelectParentTaskId(if (selectedParentTaskId == parent.id) null else parent.id)
                            },
                            label = { Text(parent.title, fontSize = 11.sp, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                    }
                }
            }
        }
    }
}
