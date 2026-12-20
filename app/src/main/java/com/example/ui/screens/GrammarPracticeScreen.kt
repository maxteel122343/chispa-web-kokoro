package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.GrammarQuestionType
import com.example.data.model.GrammarTopicTemplate
import com.example.data.model.PracticeCatalog
import com.example.data.model.SupportedLanguages
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import java.text.Normalizer

@Composable
fun GrammarPracticeScreen(
    activeLanguage: UserLanguageEntity?,
    grammarTopics: List<GrammarTopicEntity>,
    grammarSessions: List<GrammarPracticeSessionEntity>,
    phrasebookEntries: List<PhrasebookEntryEntity>,
    onBack: () -> Unit,
    onRecordPractice: (topicSlug: String, topicTitle: String, cefrLevel: String, score: Int, total: Int) -> Unit,
    onContinueInVoice: (ActiveGrammarVoiceContext) -> Unit,
    onAddPhrase: (phrase: String, translation: String, category: String, note: String) -> Unit,
    onDeletePhrase: (Long) -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val langCode = activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
    val language = SupportedLanguages.byCode(langCode)
    val templates = remember(langCode) { PracticeCatalog.grammarTopics(langCode) }
    val statsBySlug = remember(grammarTopics) { grammarTopics.associateBy { it.slug } }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeTopic by remember { mutableStateOf<GrammarTopicTemplate?>(null) }
    var phraseSearch by rememberSaveable { mutableStateOf("") }
    var showAddPhraseDialog by rememberSaveable { mutableStateOf(false) }

    activeTopic?.let { topic ->
        GrammarQuizView(
            topic = topic,
            onClose = { activeTopic = null },
            onComplete = { score, total ->
                onRecordPractice(topic.slug, topic.title, topic.cefrLevel.code, score, total)
            },
            onContinueInVoice = { score, total ->
                activeTopic = null
                onContinueInVoice(
                    ActiveGrammarVoiceContext(
                        topicSlug = topic.slug,
                        topicTitle = topic.title,
                        cefrLevel = topic.cefrLevel.code,
                        score = score,
                        totalQuestions = total,
                        summary = topic.summary,
                    ),
                )
            },
            modifier = modifier,
        )
        return
    }

    val filteredPhrases = remember(phrasebookEntries, phraseSearch) {
        val q = phraseSearch.trim()
        if (q.isEmpty()) phrasebookEntries
        else phrasebookEntries.filter {
            it.phrase.contains(q, ignoreCase = true) ||
                it.translation.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("grammar_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = InkPrimary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Grammar & Phrasebook",
                        style = MaterialTheme.typography.headlineSmall.copy(color = InkPrimary),
                    )
                    Text(
                        text = "${language.flagEmoji} ${language.name} · 5 questões por tópico",
                        style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                    )
                }
                if (selectedTab == 1) {
                    IconButton(
                        onClick = { showAddPhraseDialog = true },
                        modifier = Modifier.testTag("phrasebook_add_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Adicionar frase",
                            tint = SparkOrangeDark,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ChispaCream,
                contentColor = SparkOrangeDark,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Gramática (${templates.size})") },
                    modifier = Modifier.testTag("grammar_tab_topics"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Phrasebook (${phrasebookEntries.size})") },
                    modifier = Modifier.testTag("grammar_tab_phrasebook"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                val badgeColors = listOf(InfoBlue, SuccessGreen, Color(0xFF9333EA), Color(0xFFEC4899), SparkOrange)
                val badgeIcons = listOf(
                    Icons.Rounded.History,
                    Icons.Rounded.AutoStories,
                    Icons.Rounded.LocalOffer,
                    Icons.Rounded.Tune,
                    Icons.Rounded.ChatBubbleOutline,
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(templates.withIndex().toList(), key = { it.value.slug }) { (idx, topic) ->
                        val stats = statsBySlug[topic.slug]
                        val pct = if (stats != null && stats.attemptsCount > 0) {
                            ((stats.correctCount.toFloat() / stats.attemptsCount) * 100f).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        val iconColor = badgeColors[idx % badgeColors.size]
                        val iconVec = badgeIcons[idx % badgeIcons.size]

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grammar_topic_${topic.slug}"),
                            shape = RoundedCornerShape(20.dp),
                            color = ChispaWhite,
                            border = BorderStroke(1.dp, ChispaBorder),
                            onClick = { activeTopic = topic },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .background(iconColor, shape = CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = topic.title,
                                        tint = ChispaWhite,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = topic.title,
                                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                    )
                                    Text(
                                        text = "${topic.cefrLevel.code} · ${topic.questions.size} questões",
                                        style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (stats == null || stats.attemptsCount == 0) {
                                            "Novo tópico"
                                        } else {
                                            "$pct% de acerto · ${stats.completedSessions} sessões"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { pct / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = SparkOrange,
                                        trackColor = SparkOrangeSoft,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SparkOrange,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Praticar",
                                            style = MaterialTheme.typography.labelMedium.copy(color = ChispaWhite),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = ChispaWhite,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Mascot motivation banner matching Grammar mockup
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = SparkOrangeSoft,
                            border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.25f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_chispa_mascot),
                                    contentDescription = "Chispa encouragement",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape),
                                )
                                Text(
                                    text = "Continue praticando e ilumine seu ${language.name}! Ao terminar um quiz, continue em voz com o Chispa.",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (grammarSessions.isNotEmpty()) {
                        item {
                            Text(
                                text = "Últimas práticas",
                                style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                            )
                        }
                        items(grammarSessions.take(5), key = { it.id }) { sess ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = ChispaWhite,
                                border = BorderStroke(1.dp, ChispaBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${sess.topicTitle} (${sess.cefrLevel})",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                    )
                                    Text(
                                        text = "${sess.score}/${sess.totalQuestions}",
                                        style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = phraseSearch,
                    onValueChange = { phraseSearch = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phrasebook_search_input"),
                    placeholder = { Text("Buscar no phrasebook pessoal…") },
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
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filteredPhrases, key = { it.id }) { entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = ChispaWhite,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.category.uppercase()} · ${entry.cefrLevel}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    )
                                    Text(
                                        text = entry.phrase,
                                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                                    )
                                    if (entry.translation.isNotBlank()) {
                                        Text(
                                            text = entry.translation,
                                            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                                        )
                                    }
                                    if (entry.note.isNotBlank()) {
                                        Text(
                                            text = entry.note,
                                            style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                        )
                                    }
                                }
                                IconButton(onClick = { onSpeakText(entry.phrase) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Ouvir frase",
                                        tint = SparkOrangeDark,
                                    )
                                }
                                IconButton(onClick = { onDeletePhrase(entry.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remover frase",
                                        tint = InkMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPhraseDialog) {
        AddPhraseDialog(
            onDismiss = { showAddPhraseDialog = false },
            onSave = { phrase, translation, category, note ->
                onAddPhrase(phrase, translation, category, note)
                showAddPhraseDialog = false
            },
        )
    }
}

@Composable
private fun GrammarQuizView(
    topic: GrammarTopicTemplate,
    onClose: () -> Unit,
    onComplete: (score: Int, total: Int) -> Unit,
    onContinueInVoice: (score: Int, total: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    var index by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var typedAnswer by remember { mutableStateOf("") }
    var answered by remember { mutableStateOf(false) }
    var isRight by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    val question = topic.questions[index]

    if (finished) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(ChispaCream)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_chispa_mascot),
                        contentDescription = "Chispa quiz complete",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape),
                    )
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "${topic.title}: $score/${topic.questions.size}",
                        style = MaterialTheme.typography.headlineSmall.copy(color = InkPrimary),
                    )
                    Text(
                        text = "+${10 + score * 2} XP salvos! Agora coloque essa regra em prática falando com o Chispa.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                    )
                    Button(
                        onClick = { onContinueInVoice(score, topic.questions.size) },
                        colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("grammar_continue_voice_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Continuar em voz com Chispa")
                    }
                    OutlinedButton(
                        onClick = onClose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Voltar para tópicos")
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Fechar quiz",
                    tint = InkPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                )
                Text(
                    text = "Questão ${index + 1} de ${topic.questions.size} · ${topic.cefrLevel.code}",
                    style = MaterialTheme.typography.labelMedium.copy(color = SparkOrangeDark),
                )
            }
            Text(
                text = "${(((index + 1).toFloat() / topic.questions.size) * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge.copy(color = InkMuted),
            )
        }
        LinearProgressIndicator(
            progress = { (index + 1).toFloat() / topic.questions.size },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = SparkOrange,
            trackColor = SparkOrangeSoft,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ChispaWhite,
            border = BorderStroke(1.dp, ChispaBorder),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (question.type == GrammarQuestionType.MULTIPLE_CHOICE) {
                        "ESCOLHA A OPÇÃO CORRETA"
                    } else {
                        "COMPLETE A LACUNA"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = question.prompt,
                    style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                )
            }
        }

        if (question.type == GrammarQuestionType.MULTIPLE_CHOICE) {
            question.options.forEachIndexed { optIdx, option ->
                val letter = listOf("A", "B", "C", "D").getOrElse(optIdx) { "?" }
                val picked = selectedOption == optIdx
                val correct = optIdx == question.correctOptionIndex
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        !answered && picked -> SparkOrangeSoft
                        answered && correct -> SuccessGreenSoft
                        answered && picked -> ErrorRedSoft
                        else -> ChispaWhite
                    },
                    border = BorderStroke(
                        1.5.dp,
                        when {
                            !answered && picked -> SparkOrange
                            answered && correct -> SuccessGreen
                            answered && picked -> ErrorRed
                            else -> ChispaBorder
                        },
                    ),
                    enabled = !answered,
                    onClick = { selectedOption = optIdx },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(ChispaCream, shape = CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = InkPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = typedAnswer,
                onValueChange = { if (!answered) typedAnswer = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grammar_fill_input"),
                placeholder = { Text("Digite a palavra ou forma correta…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ChispaWhite,
                    unfocusedContainerColor = ChispaWhite,
                    focusedBorderColor = SparkOrange,
                    unfocusedBorderColor = ChispaBorder,
                ),
            )
        }

        AnimatedVisibility(visible = answered) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (isRight) SuccessGreenSoft else ErrorRedSoft,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isRight) "Correto!" else {
                            val expected = if (question.type == GrammarQuestionType.MULTIPLE_CHOICE) {
                                question.options[question.correctOptionIndex]
                            } else {
                                question.acceptedAnswers.firstOrNull().orEmpty()
                            }
                            "Resposta esperada: $expected"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = if (isRight) SuccessGreen else ErrorRed,
                        ),
                    )
                    Text(
                        text = question.explanation,
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                    )
                }
            }
        }

        if (!answered) {
            Button(
                onClick = {
                    val ok = if (question.type == GrammarQuestionType.MULTIPLE_CHOICE) {
                        selectedOption == question.correctOptionIndex
                    } else {
                        val normalized = Normalizer.normalize(typedAnswer.trim(), Normalizer.Form.NFC).lowercase()
                        question.acceptedAnswers.any {
                            Normalizer.normalize(it.trim(), Normalizer.Form.NFC).lowercase() == normalized
                        }
                    }
                    isRight = ok
                    if (ok) score++
                    answered = true
                },
                enabled = if (question.type == GrammarQuestionType.MULTIPLE_CHOICE) selectedOption != null else typedAnswer.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("grammar_check_button"),
            ) {
                Text("Conferir resposta")
            }
        } else {
            Button(
                onClick = {
                    if (index < topic.questions.lastIndex) {
                        index++
                        selectedOption = null
                        typedAnswer = ""
                        answered = false
                        isRight = false
                    } else {
                        onComplete(score, topic.questions.size)
                        finished = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("grammar_next_button"),
            ) {
                Text(if (index < topic.questions.lastIndex) "Próxima questão" else "Ver resultado")
            }
        }
    }
}

@Composable
private fun AddPhraseDialog(
    onDismiss: () -> Unit,
    onSave: (phrase: String, translation: String, category: String, note: String) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var phrase by remember { mutableStateOf("") }
    var translation by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Everyday") }
    var note by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            color = ChispaCream,
            border = BorderStroke(1.dp, ChispaBorder),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Nova frase",
                        style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Fechar")
                    }
                }
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Frase no idioma alvo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = translation,
                    onValueChange = { translation = it },
                    label = { Text("Tradução / significado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Categoria (ex: Work, Travel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota de uso (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onSave(phrase, translation, category, note) },
                    enabled = phrase.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                ) {
                    Text("Salvar no Phrasebook")
                }
            }
        }
    }
}
