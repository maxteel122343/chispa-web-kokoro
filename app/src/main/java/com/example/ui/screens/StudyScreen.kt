package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.StudyLessonEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.AppRoute
import com.example.data.model.StudySituation
import com.example.data.model.getTargetLanguage
import com.example.data.seed.SeedCatalog
import com.example.ui.components.ChispaCard
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaCreamDeep
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSuccessSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun StudyScreen(
    activeLanguage: UserLanguageEntity,
    lessons: List<StudyLessonEntity>,
    onToggleLesson: (StudyLessonEntity) -> Unit,
    onCompletePlacement: (Map<String, String>) -> Unit,
    onLaunchSituation: (StudySituation) -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenTasksBoard: () -> Unit = {},
) {
    var selectedCategory by remember { mutableStateOf("all") }
    var showPlacement by remember { mutableStateOf(false) }

    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val completedCount = remember(lessons) { lessons.count { it.isCompleted } }
    val progress = if (lessons.isEmpty()) 0f else completedCount.toFloat() / lessons.size
    val groupedUnits = remember(lessons) { lessons.groupBy { it.unitTitle } }
    val filteredSituations = remember(selectedCategory) {
        if (selectedCategory == "all") SeedCatalog.SITUATIONS
        else SeedCatalog.SITUATIONS.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Study Plan", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily))

                // Hero banner
                ChispaCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_chispa_study),
                            contentDescription = "Chispa study banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp),
                        )
                        Surface(
                            color = ChispaInk.copy(alpha = 0.62f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text(
                                    "${targetLang.flagEmoji} ${targetLang.name} · ${activeLanguage.cefrLevel}",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        color = ChispaSurface,
                                        fontFamily = DisplayFontFamily,
                                    ),
                                )
                                Text(
                                    "$completedCount of ${lessons.size} lessons complete",
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaSurface.copy(alpha = 0.9f)),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = ChispaSpark,
                                    trackColor = ChispaSurface.copy(alpha = 0.35f),
                                )
                            }
                        }
                    }
                }

                // Quick actions: Placement Test + Grammar & Phrasebook
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { showPlacement = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("placement_test_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Icon(Icons.Default.Assignment, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CEFR Test", color = ChispaInk)
                    }
                    Button(
                        onClick = onOpenGrammar,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("open_grammar_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Grammar")
                    }
                }

                OutlinedButton(
                    onClick = onOpenReader,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("open_reader_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ChispaBorder),
                ) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reader · PDF & Audio", color = ChispaInk)
                }

                OutlinedButton(
                    onClick = onOpenTasksBoard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("open_tasks_board_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ChispaBorder),
                ) {
                    Icon(Icons.Default.Assignment, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tasks / Lousa · Overlay", color = ChispaInk)
                }
            }
        }

        // Unit lessons
        groupedUnits.forEach { (unitTitle, unitLessons) ->
            item(key = "unit_$unitTitle") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        unitTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    unitLessons.forEach { lesson ->
                        Surface(
                            onClick = { onToggleLesson(lesson) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = if (lesson.isCompleted) ChispaSuccessSoft else ChispaSurface,
                            border = BorderStroke(1.dp, if (lesson.isCompleted) ChispaSuccess.copy(alpha = 0.4f) else ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    if (lesson.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (lesson.isCompleted) "Completed" else "Mark complete",
                                    tint = if (lesson.isCompleted) ChispaSuccess else ChispaInkMuted,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lesson.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                    Text(
                                        "Day ${lesson.day} · ${lesson.estimatedMinutes} min · +25 XP",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = ChispaInkMuted,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 50 Situations header & filters
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "50 Everyday Situations",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SeedCatalog.SITUATION_CATEGORIES.forEach { (id, label) ->
                        FilterChip(
                            selected = selectedCategory == id,
                            onClick = { selectedCategory = id },
                            label = { Text(label) },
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

        items(filteredSituations, key = { it.id }) { sit ->
            Surface(
                onClick = { onLaunchSituation(sit) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(14.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = ChispaSparkSoft,
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.padding(9.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sit.title, style = MaterialTheme.typography.titleSmall)
                        Text(sit.scenario, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Start roleplay", tint = ChispaSpark)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showPlacement) {
        PlacementTestDialog(
            onDismiss = { showPlacement = false },
            onComplete = { answers ->
                showPlacement = false
                onCompletePlacement(answers)
            },
        )
    }
}

@Composable
private fun PlacementTestDialog(
    onDismiss: () -> Unit,
    onComplete: (Map<String, String>) -> Unit,
) {
    val questions = SeedCatalog.ASSESSMENT_BANK
    var idx by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<String, String>() }
    val current = questions[idx]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ChispaCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "CEFR Placement · ${idx + 1}/${questions.size}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close placement test")
                    }
                }
                LinearProgressIndicator(
                    progress = { (idx + 1).toFloat() / questions.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = ChispaSpark,
                    trackColor = ChispaCreamDeep,
                )
                Text(
                    "${current.difficulty.code} · ${current.skill.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaSparkDark),
                )
                Text(current.prompt, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))

                current.options.forEach { option ->
                    val selected = answers[current.id] == option
                    Surface(
                        onClick = { answers[current.id] = option },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) ChispaSparkSoft else ChispaCream,
                        border = BorderStroke(1.5.dp, if (selected) ChispaSpark else ChispaBorder),
                    ) {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (idx > 0) {
                        OutlinedButton(
                            onClick = { idx -= 1 },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Back", color = ChispaInk)
                        }
                    }
                    Button(
                        onClick = {
                            if (idx < questions.lastIndex) idx += 1 else onComplete(answers.toMap())
                        },
                        enabled = answers.containsKey(current.id),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        Text(if (idx < questions.lastIndex) "Next" else "Score & Update Plan")
                    }
                }
            }
        }
    }
}
