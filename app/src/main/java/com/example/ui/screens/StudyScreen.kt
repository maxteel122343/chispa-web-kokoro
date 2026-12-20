package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.CefrLevel
import com.example.data.model.SeedCatalog
import com.example.data.model.StudySituation
import com.example.data.model.SupportedLanguages
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft

@Composable
fun StudyScreen(
    activeLanguage: UserLanguageEntity?,
    lessons: List<StudyLessonEntity>,
    situationHistory: List<SituationHistoryEntity>,
    onToggleLesson: (StudyLessonEntity) -> Unit,
    onStartSituation: (StudySituation) -> Unit,
    onCompletePlacement: (Map<String, String>) -> CefrLevel,
    onOpenGrammar: () -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = SupportedLanguages.byCode(activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE)
    val level = CefrLevel.fromCode(activeLanguage?.cefrLevel ?: "A1")
    val completedCount = lessons.count { it.isCompleted }
    val progressFraction = if (lessons.isEmpty()) 0f else completedCount.toFloat() / lessons.size
    val practicedIds = remember(situationHistory) {
        situationHistory.groupingBy { it.situationId }.eachCount()
    }
    val categoryCounts = remember {
        SeedCatalog.SITUATIONS.groupingBy { it.category }.eachCount()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("all") }
    var showPlacementDialog by rememberSaveable { mutableStateOf(false) }

    val filteredSituations = remember(searchQuery, selectedCategory) {
        SeedCatalog.SITUATIONS.filter { sit ->
            val catMatch = selectedCategory == "all" || sit.category == selectedCategory
            val q = searchQuery.trim()
            val textMatch = q.isEmpty() ||
                sit.title.contains(q, ignoreCase = true) ||
                sit.scenario.contains(q, ignoreCase = true) ||
                sit.objective.contains(q, ignoreCase = true)
            catMatch && textMatch
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Study",
                style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary),
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Editorial study header banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_chispa_study),
                        contentDescription = "Study plan header illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${language.flagEmoji} ${language.name} · ${level.code}",
                                style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                            )
                            Text(
                                text = "${activeLanguage?.xpTotal ?: 0} XP · ${activeLanguage?.streakDays ?: 0}d streak · $completedCount/${lessons.size} done",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_placement_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = SparkOrangeSoft,
                            onClick = { showPlacementDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Quiz,
                                    contentDescription = "Placement test",
                                    tint = SparkOrangeDark,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Placement",
                                    style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .padding(horizontal = 16.dp),
                        color = SparkOrange,
                        trackColor = SparkOrangeSoft,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick launchers: Grammar & Phrasebook + Progress Dashboard
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("open_grammar_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                    onClick = onOpenGrammar,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = "Grammar and Phrasebook",
                            tint = SparkOrangeDark,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "Grammar",
                                style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Quiz & Phrasebook",
                                style = MaterialTheme.typography.labelSmall.copy(color = InkMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("open_progress_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                    onClick = onOpenProgress,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = "Progress Dashboard",
                            tint = SuccessGreen,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "Progresso",
                                style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "XP, streak & skills",
                                style = MaterialTheme.typography.labelSmall.copy(color = InkMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ChispaCream,
                contentColor = SparkOrangeDark,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Study Plan (${lessons.size})") },
                    modifier = Modifier.testTag("study_tab_plan"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Situations (${SeedCatalog.SITUATIONS.size})") },
                    modifier = Modifier.testTag("study_tab_situations"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(lessons, key = { it.id }) { lesson ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lesson_card_${lesson.id}"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (lesson.isCompleted) SuccessGreenSoft.copy(alpha = 0.55f) else ChispaWhite,
                            border = BorderStroke(
                                1.dp,
                                if (lesson.isCompleted) SuccessGreen.copy(alpha = 0.4f) else ChispaBorder,
                            ),
                            onClick = { onToggleLesson(lesson) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (lesson.isCompleted) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = if (lesson.isCompleted) "Completed" else "Mark complete",
                                    tint = if (lesson.isCompleted) SuccessGreen else InkMuted,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "DAY ${lesson.day} · ${lesson.unitTitle}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = lesson.title,
                                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                    )
                                    Text(
                                        text = "${lesson.estimatedMinutes} min · +25 XP",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("situations_search_input"),
                    placeholder = { Text("Search 50 real-life situations…") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = InkMuted)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ChispaWhite,
                        unfocusedContainerColor = ChispaWhite,
                        focusedBorderColor = SparkOrange,
                        unfocusedBorderColor = ChispaBorder,
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SeedCatalog.SITUATION_CATEGORIES, key = { it.first }) { (key, label) ->
                        val active = key == selectedCategory
                        val count = if (key == "all") SeedCatalog.SITUATIONS.size else (categoryCounts[key] ?: 0)
                        Surface(
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(50),
                            color = if (active) SparkOrange else ChispaWhite,
                            border = BorderStroke(1.dp, if (active) SparkOrange else ChispaBorder),
                            onClick = { selectedCategory = key },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "$label ($count)",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (active) ChispaWhite else InkPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(filteredSituations, key = { it.id }) { sit ->
                        val timesPracticed = practicedIds[sit.id] ?: 0
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("situation_${sit.id}"),
                            shape = RoundedCornerShape(18.dp),
                            color = ChispaWhite,
                            border = BorderStroke(
                                1.dp,
                                if (timesPracticed > 0) SuccessGreen.copy(alpha = 0.45f) else ChispaBorder,
                            ),
                            onClick = { onStartSituation(sit) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = sit.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                        )
                                        if (timesPracticed > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = SuccessGreenSoft,
                                            ) {
                                                Text(
                                                    text = "Praticada ${timesPracticed}x",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = SuccessGreen),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = sit.title,
                                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = sit.scenario,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Meta: ${sit.objective}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SparkOrange,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Start roleplay",
                                            tint = ChispaWhite,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlacementDialog) {
        PlacementTestDialog(
            onDismiss = { showPlacementDialog = false },
            onFinish = { answers ->
                val result = onCompletePlacement(answers)
                showPlacementDialog = false
                result
            },
        )
    }
}

@Composable
private fun PlacementTestDialog(
    onDismiss: () -> Unit,
    onFinish: (Map<String, String>) -> CefrLevel,
) {
    BackHandler(onBack = onDismiss)
    val questions = SeedCatalog.ASSESSMENT_BANK
    var index by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<String, String>() }
    val current = questions[index]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = ChispaCream,
            border = BorderStroke(1.dp, ChispaBorder),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.take_placement_test),
                        style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close quiz")
                    }
                }
                Text(
                    text = "Question ${index + 1} of ${questions.size} · ${current.difficulty.code} (${current.skill})",
                    style = MaterialTheme.typography.labelMedium.copy(color = SparkOrangeDark),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (index + 1).toFloat() / questions.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = SparkOrange,
                    trackColor = SparkOrangeSoft,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = current.prompt,
                    style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                )
                Spacer(modifier = Modifier.height(14.dp))
                current.options.forEach { option ->
                    val selected = answers[current.id] == option
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) SparkOrangeSoft else ChispaWhite,
                        border = BorderStroke(1.dp, if (selected) SparkOrange else ChispaBorder),
                        onClick = { answers[current.id] = option },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = if (selected) SparkOrangeDark else InkPrimary,
                                ),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Button(
                        onClick = { if (index > 0) index-- },
                        enabled = index > 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChispaWhite,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = {
                            if (index < questions.lastIndex) {
                                index++
                            } else {
                                onFinish(answers.toMap())
                            }
                        },
                        enabled = answers.containsKey(current.id),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SparkOrange,
                            contentColor = ChispaWhite,
                        ),
                    ) {
                        Text(if (index < questions.lastIndex) "Next" else "Score & Save")
                    }
                }
            }
        }
    }
}
