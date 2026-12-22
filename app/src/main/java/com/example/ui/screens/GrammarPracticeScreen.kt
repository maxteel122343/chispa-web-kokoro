package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.GrammarQuestionType
import com.example.data.model.GrammarTopicTemplate
import com.example.data.seed.PracticeCatalog
import com.example.ui.components.ChispaCard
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
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun GrammarPracticeScreen(
    grammarTopicStats: List<GrammarTopicEntity>,
    phrasebookEntries: List<PhrasebookEntryEntity>,
    onBack: () -> Unit,
    onRecordPractice: (String, String, CefrLevel, Int, Int) -> Unit,
    onContinueInVoice: (ActiveGrammarVoiceContext) -> Unit,
    onAddPhrase: (String, String, String, String) -> Unit,
    onDeletePhrase: (Long) -> Unit,
    onSpeakText: (String, String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeTopic by remember { mutableStateOf<GrammarTopicTemplate?>(null) }

    BackHandler {
        if (activeTopic != null) activeTopic = null else onBack()
    }

    if (activeTopic != null) {
        GrammarQuizView(
            topic = activeTopic!!,
            onBack = { activeTopic = null },
            onRecordPractice = onRecordPractice,
            onContinueInVoice = onContinueInVoice,
        )
        return
    }

    val templates = remember { PracticeCatalog.grammarTopics() }
    val statsBySlug = remember(grammarTopicStats) { grammarTopicStats.associateBy { it.slug } }
    var phraseSearch by remember { mutableStateOf("") }
    var showAddPhrase by remember { mutableStateOf(false) }

    val filteredPhrases = remember(phrasebookEntries, phraseSearch) {
        val q = phraseSearch.trim().lowercase()
        if (q.isEmpty()) phrasebookEntries
        else phrasebookEntries.filter {
            it.phrase.lowercase().contains(q) ||
                it.translation.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to study", tint = ChispaInk)
            }
            Text("Grammar & Phrasebook", style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily))
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ChispaCream,
            contentColor = ChispaSparkDark,
            modifier = Modifier.widthIn(max = 640.dp),
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Grammar") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Phrasebook") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(templates, key = { it.slug }) { topic ->
                    val stat = statsBySlug[topic.slug]
                    Surface(
                        onClick = { activeTopic = topic },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = ChispaSurface,
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(topic.title, style = MaterialTheme.typography.titleMedium)
                                Surface(
                                    color = ChispaSparkSoft,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        topic.cefrLevel.code,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = ChispaSparkDark,
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(topic.summary, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                            if (stat != null && stat.completedSessions > 0) {
                                Text(
                                    "${stat.completedSessions} sessions · ${stat.correctCount}/${stat.attemptsCount} correct",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaSuccess),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = phraseSearch,
                        onValueChange = { phraseSearch = it },
                        placeholder = { Text("Search phrases…") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { showAddPhrase = true },
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add phrase")
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredPhrases, key = { it.id }) { entry ->
                        ChispaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.phrase, style = MaterialTheme.typography.titleSmall)
                                    Text(entry.translation, style = MaterialTheme.typography.bodySmall.copy(color = ChispaSparkDark))
                                    if (entry.note.isNotBlank()) {
                                        Text(entry.note, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted))
                                    }
                                }
                                IconButton(onClick = { onSpeakText(entry.phrase, "pb_${entry.id}") }) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = "Speak phrase", tint = ChispaInkSecondary)
                                }
                                IconButton(onClick = { onDeletePhrase(entry.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete phrase", tint = ChispaInkMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPhrase) {
        AddPhraseDialog(
            onDismiss = { showAddPhrase = false },
            onSave = { p, t, c, n ->
                showAddPhrase = false
                onAddPhrase(p, t, c, n)
            },
        )
    }
}

@Composable
private fun GrammarQuizView(
    topic: GrammarTopicTemplate,
    onBack: () -> Unit,
    onRecordPractice: (String, String, CefrLevel, Int, Int) -> Unit,
    onContinueInVoice: (ActiveGrammarVoiceContext) -> Unit,
) {
    var idx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var answered by remember { mutableStateOf(false) }
    var isCorrect by remember { mutableStateOf(false) }
    var fillText by remember { mutableStateOf("") }
    var finished by remember { mutableStateOf(false) }
    val q = topic.questions[idx]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to topics", tint = ChispaInk)
                }
                Text(topic.title, style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily))
            }

            if (finished) {
                ChispaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ChispaSuccess, modifier = Modifier.width(48.dp))
                        Text("Quiz Complete: $score/${topic.questions.size}", style = MaterialTheme.typography.headlineSmall)
                        Text(topic.summary, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                        Button(
                            onClick = {
                                onContinueInVoice(
                                    ActiveGrammarVoiceContext(
                                        topicSlug = topic.slug,
                                        topicTitle = topic.title,
                                        cefrLevel = topic.cefrLevel.code,
                                        score = score,
                                        totalQuestions = topic.questions.size,
                                        summary = topic.summary,
                                    ),
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Continuar em voz com Chispa")
                        }
                    }
                }
            } else {
                Text(
                    "Question ${idx + 1} / ${topic.questions.size}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, color = ChispaInkMuted),
                )
                ChispaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        q.prompt,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(16.dp),
                    )
                }

                if (q.type == GrammarQuestionType.MULTIPLE_CHOICE) {
                    q.options.forEachIndexed { oIdx, opt ->
                        val ok = oIdx == q.correctOptionIndex
                        Surface(
                            onClick = {
                                if (!answered) {
                                    isCorrect = ok
                                    if (ok) score += 1
                                    answered = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (answered && ok) ChispaSuccessSoft else ChispaSurface,
                            border = BorderStroke(1.dp, if (answered && ok) ChispaSuccess else ChispaBorder),
                        ) {
                            Text(opt, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = fillText,
                        onValueChange = { fillText = it },
                        enabled = !answered,
                        label = { Text("Type missing word") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!answered) {
                        Button(
                            onClick = {
                                val ok = q.acceptedAnswers.any { it.trim().equals(fillText.trim(), ignoreCase = true) }
                                isCorrect = ok
                                if (ok) score += 1
                                answered = true
                            },
                            enabled = fillText.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Text("Check Answer")
                        }
                    }
                }

                if (answered) {
                    ChispaCard(
                        containerColor = if (isCorrect) ChispaSuccessSoft else ChispaDangerSoft,
                        borderColor = if (isCorrect) ChispaSuccess else ChispaDanger,
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (isCorrect) "Correct!" else "Not quite",
                                style = MaterialTheme.typography.titleSmall.copy(color = if (isCorrect) ChispaSuccess else ChispaDanger),
                            )
                            Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Button(
                        onClick = {
                            if (idx < topic.questions.lastIndex) {
                                idx += 1
                                answered = false
                                fillText = ""
                            } else {
                                finished = true
                                onRecordPractice(topic.slug, topic.title, topic.cefrLevel, score, topic.questions.size)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        Text(if (idx < topic.questions.lastIndex) "Next Question" else "See Results")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPhraseDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var phrase by remember { mutableStateOf("") }
    var translation by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Everyday") }
    var note by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        ChispaCard(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Add Phrase", style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                OutlinedTextField(value = phrase, onValueChange = { phrase = it }, label = { Text("Phrase") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = translation, onValueChange = { translation = it }, label = { Text("Translation") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Usage note") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { if (phrase.isNotBlank()) onSave(phrase, translation, category, note) },
                    enabled = phrase.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                ) {
                    Text("Save Phrase")
                }
            }
        }
    }
}
