package com.example.ui.components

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
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lousa.model.TASK_CATEGORY_COLOR_PALETTE
import com.example.lousa.model.TaskCategory
import com.example.lousa.model.TaskSubcategory
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface

/**
 * Modal 100% in-box (seguro no overlay WindowManager) para criar uma nova
 * Categoria com cor (e subcategoria opcional) diretamente pela barra de abas.
 */
@Composable
fun CreateCategoryTabOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, colorArgb: Long, subcategoryName: String?, pinAsDefault: Boolean) -> Unit,
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        var catName by remember(visible) { mutableStateOf("") }
        var catColor by remember(visible) { mutableLongStateOf(TASK_CATEGORY_COLOR_PALETTE.first()) }
        var subName by remember(visible) { mutableStateOf("") }
        var pinTab by remember(visible) { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99090D16))
                .clickable(onClick = onDismiss)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag("create_category_tab_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(catColor)),
                            )
                            Text(
                                text = "Nova aba de Categoria",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = ChispaInk,
                                ),
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = ChispaInkSecondary)
                        }
                    }

                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it.take(30) },
                        label = { Text("Nome da categoria (ex: Trabalho, Casa)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_tab_name_input"),
                    )

                    Text(
                        text = "Cor da categoria:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ChispaInkSecondary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    CategoryColorPaletteRow(
                        selectedColorArgb = catColor,
                        onSelectColor = { catColor = it },
                    )

                    OutlinedTextField(
                        value = subName,
                        onValueChange = { subName = it.take(30) },
                        label = { Text("Subcategoria inicial (opcional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_tab_sub_input"),
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ChispaCream,
                        border = BorderStroke(1.dp, ChispaBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = null,
                                    tint = ChispaSparkDark,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Fixar esta aba como padrão",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = ChispaInk,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                            }
                            Switch(
                                checked = pinTab,
                                onCheckedChange = { pinTab = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                modifier = Modifier.testTag("category_tab_pin_switch"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Cancelar", color = ChispaInkSecondary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                val clean = catName.trim()
                                if (clean.isNotEmpty()) {
                                    onCreate(clean, catColor, subName.trim().takeIf { it.isNotEmpty() }, pinTab)
                                    onDismiss()
                                }
                            },
                            enabled = catName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("category_tab_save_button"),
                        ) {
                            Text("Criar aba", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modal 100% in-box para mover/organizar uma tarefa na Categoria e Subcategoria
 * correspondente diretamente pelo ícone do card da tarefa.
 */
@Composable
fun MoveTaskCategoryOverlay(
    taskTitle: String?,
    currentCategoryId: String?,
    currentSubcategoryId: String?,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
    onDismiss: () -> Unit,
    onAssign: (categoryId: String?, subcategoryId: String?) -> Unit,
    onCreateCategory: ((String, Long) -> TaskCategory)? = null,
    onCreateSubcategory: ((String, String, Long) -> TaskSubcategory)? = null,
) {
    AnimatedVisibility(visible = taskTitle != null, enter = fadeIn(), exit = fadeOut()) {
        var selectedCatId by remember(taskTitle, currentCategoryId) { mutableStateOf(currentCategoryId) }
        var selectedSubId by remember(taskTitle, currentSubcategoryId) { mutableStateOf(currentSubcategoryId) }
        var showQuickNewCat by remember(taskTitle) { mutableStateOf(false) }
        var quickCatName by remember(taskTitle) { mutableStateOf("") }
        var quickCatColor by remember(taskTitle) { mutableLongStateOf(TASK_CATEGORY_COLOR_PALETTE.first()) }
        var quickSubName by remember(taskTitle) { mutableStateOf("") }

        val subsForSelected = remember(selectedCatId, subcategories) {
            selectedCatId?.let { cid -> subcategories.filter { it.categoryId == cid } }.orEmpty()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99090D16))
                .clickable(onClick = onDismiss)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag("move_task_category_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = ChispaSparkDark,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = "Organizar tarefa",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = ChispaInk,
                                    ),
                                )
                                Text(
                                    text = taskTitle.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = ChispaInkSecondary)
                        }
                    }

                    Text(
                        text = "Escolha a categoria:",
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
                        FilterChip(
                            selected = selectedCatId == null,
                            onClick = {
                                selectedCatId = null
                                selectedSubId = null
                            },
                            label = { Text("Sem categoria", fontSize = 11.sp) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("move_cat_none"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                        categories.forEach { cat ->
                            val c = Color(cat.colorArgb)
                            FilterChip(
                                selected = selectedCatId == cat.id,
                                onClick = {
                                    selectedCatId = cat.id
                                    if (subcategories.none { it.id == selectedSubId && it.categoryId == cat.id }) {
                                        selectedSubId = null
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(c),
                                    )
                                },
                                label = { Text(cat.name, fontSize = 11.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("move_cat_${cat.id}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = c.copy(alpha = 0.2f),
                                    selectedLabelColor = ChispaInk,
                                ),
                            )
                        }
                        if (onCreateCategory != null) {
                            FilterChip(
                                selected = showQuickNewCat,
                                onClick = { showQuickNewCat = !showQuickNewCat },
                                leadingIcon = {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Nova", fontSize = 11.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("move_cat_new_toggle"),
                            )
                        }
                    }

                    AnimatedVisibility(visible = showQuickNewCat && onCreateCategory != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = quickCatName,
                                    onValueChange = { quickCatName = it.take(30) },
                                    label = { Text("Nome da nova categoria") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CategoryColorPaletteRow(
                                    selectedColorArgb = quickCatColor,
                                    onSelectColor = { quickCatColor = it },
                                )
                                Button(
                                    onClick = {
                                        val clean = quickCatName.trim()
                                        if (clean.isNotEmpty() && onCreateCategory != null) {
                                            val created = onCreateCategory(clean, quickCatColor)
                                            selectedCatId = created.id
                                            selectedSubId = null
                                            quickCatName = ""
                                            showQuickNewCat = false
                                        }
                                    },
                                    enabled = quickCatName.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Criar e selecionar", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    if (selectedCatId != null) {
                        HorizontalDivider(color = ChispaBorder)
                        Text(
                            text = "Subcategoria:",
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
                            FilterChip(
                                selected = selectedSubId == null,
                                onClick = { selectedSubId = null },
                                label = { Text("Nenhuma", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChispaSparkSoft,
                                    selectedLabelColor = ChispaSparkDark,
                                ),
                            )
                            subsForSelected.forEach { sub ->
                                val sc = Color(sub.colorArgb)
                                FilterChip(
                                    selected = selectedSubId == sub.id,
                                    onClick = { selectedSubId = sub.id },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(sc),
                                        )
                                    },
                                    label = { Text(sub.name, fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = sc.copy(alpha = 0.2f),
                                        selectedLabelColor = ChispaInk,
                                    ),
                                )
                            }
                        }

                        if (onCreateSubcategory != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = quickSubName,
                                    onValueChange = { quickSubName = it.take(30) },
                                    placeholder = { Text("Nova subcategoria…", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val clean = quickSubName.trim()
                                        val cid = selectedCatId
                                        if (clean.isNotEmpty() && cid != null) {
                                            val parentColor = categories.firstOrNull { it.id == cid }?.colorArgb
                                                ?: TASK_CATEGORY_COLOR_PALETTE[1]
                                            val created = onCreateSubcategory(cid, clean, parentColor)
                                            selectedSubId = created.id
                                            quickSubName = ""
                                        }
                                    },
                                    enabled = quickSubName.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Adicionar subcategoria", tint = Color.White)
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
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Cancelar", color = ChispaInkSecondary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                onAssign(selectedCatId, selectedSubId)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("move_task_category_save"),
                        ) {
                            Text("Salvar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryColorPaletteRow(
    selectedColorArgb: Long,
    onSelectColor: (Long) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TASK_CATEGORY_COLOR_PALETTE.forEach { colorArgb ->
            val selected = colorArgb == selectedColorArgb
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(colorArgb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) ChispaInk else Color.White.copy(alpha = 0.65f),
                        shape = CircleShape,
                    )
                    .clickable { onSelectColor(colorArgb) },
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Cor selecionada",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
