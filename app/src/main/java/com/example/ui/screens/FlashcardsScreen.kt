package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.FlashcardEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.SupportedLanguages
import com.example.data.repository.Sm2Algorithm
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkAmberSoft
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft

@Composable
fun FlashcardsScreen(
    activeLanguage: UserLanguageEntity?,
    dueCards: List<FlashcardEntity>,
    allCards: List<FlashcardEntity>,
    onReviewCard: (FlashcardEntity, quality: Int) -> Unit,
    onAddCard: (word: String, definition: String, translation: String, example: String) -> Unit,
    onGenerateCards: (topic: String, count: Int) -> Unit,
    onToggleSuspend: (FlashcardEntity) -> Unit,
    onDeleteCard: (Long) -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = SupportedLanguages.byCode(activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isFlipped by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showGenerateDialog by rememberSaveable { mutableStateOf(false) }

    val filteredLibrary = remember(allCards, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) allCards
        else allCards.filter {
            it.word.contains(q, ignoreCase = true) ||
                it.definition.contains(q, ignoreCase = true) ||
                it.translation.contains(q, ignoreCase = true)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Cards",
                        style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary),
                    )
                    Text(
                        text = "${language.flagEmoji} ${dueCards.size} due · ${allCards.size} total (SM-2)",
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cards_generate_button"),
                        shape = RoundedCornerShape(50),
                        color = SparkAmberSoft,
                        onClick = { showGenerateDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Generate sample cards",
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Generate",
                                style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cards_add_button"),
                        shape = RoundedCornerShape(50),
                        color = SparkOrange,
                        onClick = { showAddDialog = true },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add card",
                                tint = ChispaWhite,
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
                    text = { Text("Review (${dueCards.size})") },
                    modifier = Modifier.testTag("cards_tab_review"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Library (${allCards.size})") },
                    modifier = Modifier.testTag("cards_tab_library"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedTab == 0) {
                val card = dueCards.firstOrNull()
                if (card == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(
                                text = "All caught up!",
                                style = MaterialTheme.typography.headlineMedium.copy(color = InkPrimary),
                            )
                            Text(
                                text = "No cards are due right now for ${language.name}. Add a new card or generate a sample deck above.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    val rotation by animateFloatAsState(
                        targetValue = if (isFlipped) 180f else 0f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                        label = "card_flip",
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 260.dp)
                            .weight(1f, fill = false)
                            .graphicsLayer {
                                rotationY = rotation
                                cameraDistance = 12f * density
                            }
                            .testTag("flashcard_flip_surface"),
                        shape = RoundedCornerShape(26.dp),
                        color = ChispaWhite,
                        border = BorderStroke(1.dp, ChispaBorder),
                        shadowElevation = 2.dp,
                        onClick = { isFlipped = !isFlipped },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                                .graphicsLayer {
                                    if (rotation > 90f) rotationY = 180f
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (rotation <= 90f) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = language.code.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                                    )
                                    Text(
                                        text = card.word,
                                        style = MaterialTheme.typography.displayLarge.copy(color = InkPrimary),
                                        textAlign = TextAlign.Center,
                                    )
                                    IconButton(onClick = { onSpeakText(card.word) }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Pronounce word",
                                            tint = SparkOrangeDark,
                                        )
                                    }
                                    Text(
                                        text = "Tap card to reveal answer",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                    )
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = card.translation,
                                        style = MaterialTheme.typography.headlineMedium.copy(color = SparkOrangeDark),
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = card.definition,
                                        style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                                        textAlign = TextAlign.Center,
                                    )
                                    if (card.exampleSentence.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = ChispaCream,
                                        ) {
                                            Text(
                                                text = "\"${card.exampleSentence}\"",
                                                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                                                modifier = Modifier.padding(12.dp),
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (!isFlipped) {
                        Button(
                            onClick = { isFlipped = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("flashcard_reveal_button"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SparkOrange,
                                contentColor = ChispaWhite,
                            ),
                        ) {
                            Text("Show Answer", style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Sm2Button(
                                label = "Again",
                                interval = Sm2Algorithm.previewIntervalLabel(1, card.repetitions, card.interval, card.easeFactor),
                                bg = ErrorRedSoft,
                                fg = ErrorRed,
                                modifier = Modifier.weight(1f).testTag("sm2_again"),
                            ) {
                                isFlipped = false
                                onReviewCard(card, 1)
                            }
                            Sm2Button(
                                label = "Hard",
                                interval = Sm2Algorithm.previewIntervalLabel(3, card.repetitions, card.interval, card.easeFactor),
                                bg = SparkAmberSoft,
                                fg = SparkOrangeDark,
                                modifier = Modifier.weight(1f).testTag("sm2_hard"),
                            ) {
                                isFlipped = false
                                onReviewCard(card, 3)
                            }
                            Sm2Button(
                                label = "Good",
                                interval = Sm2Algorithm.previewIntervalLabel(4, card.repetitions, card.interval, card.easeFactor),
                                bg = SuccessGreenSoft,
                                fg = SuccessGreen,
                                modifier = Modifier.weight(1f).testTag("sm2_good"),
                            ) {
                                isFlipped = false
                                onReviewCard(card, 4)
                            }
                            Sm2Button(
                                label = "Easy",
                                interval = Sm2Algorithm.previewIntervalLabel(5, card.repetitions, card.interval, card.easeFactor),
                                bg = InfoBlueSoft,
                                fg = InfoBlue,
                                modifier = Modifier.weight(1f).testTag("sm2_easy"),
                            ) {
                                isFlipped = false
                                onReviewCard(card, 5)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search cards…") },
                    leadingIcon = { Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = InkMuted) },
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(filteredLibrary, key = { it.id }) { card ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = ChispaWhite,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.word + if (card.suspended) " (Paused)" else "",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = if (card.suspended) InkMuted else InkPrimary,
                                        ),
                                    )
                                    Text(
                                        text = "${card.translation} · ${card.definition}",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                    )
                                }
                                IconButton(onClick = { onSpeakText(card.word) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Speak card",
                                        tint = SparkOrangeDark,
                                    )
                                }
                                IconButton(onClick = { onToggleSuspend(card) }) {
                                    Icon(
                                        imageVector = if (card.suspended) {
                                            Icons.Rounded.PlayCircleOutline
                                        } else {
                                            Icons.Rounded.PauseCircleOutline
                                        },
                                        contentDescription = if (card.suspended) "Resume card" else "Pause card",
                                        tint = InkSecondary,
                                    )
                                }
                                IconButton(onClick = { onDeleteCard(card.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete card",
                                        tint = ErrorRed,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var word by remember { mutableStateOf("") }
        var translation by remember { mutableStateOf("") }
        var definition by remember { mutableStateOf("") }
        var example by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = ChispaCream,
            title = { Text("Add Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text("Word / Phrase") }, singleLine = true)
                    OutlinedTextField(value = translation, onValueChange = { translation = it }, label = { Text("Translation") }, singleLine = true)
                    OutlinedTextField(value = definition, onValueChange = { definition = it }, label = { Text("Definition") })
                    OutlinedTextField(value = example, onValueChange = { example = it }, label = { Text("Example sentence") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (word.isNotBlank()) {
                            onAddCard(word, definition, translation, example)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SparkOrange),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showGenerateDialog) {
        var topic by remember { mutableStateOf("Ordering coffee & small talk") }
        var count by remember { mutableIntStateOf(4) }
        AlertDialog(
            onDismissRequest = { showGenerateDialog = false },
            containerColor = ChispaCream,
            title = { Text("Generate Sample Cards") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AiPlaceholderNotice()
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Topic") },
                        singleLine = true,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Cards:", style = MaterialTheme.typography.bodyMedium)
                        listOf(3, 4, 6).forEach { n ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (count == n) SparkOrangeSoft else ChispaWhite,
                                border = BorderStroke(1.dp, if (count == n) SparkOrange else ChispaBorder),
                                onClick = { count = n },
                            ) {
                                Text(
                                    text = "$n",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (count == n) SparkOrangeDark else InkPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGenerateCards(topic, count)
                        showGenerateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SparkOrange),
                ) { Text("Generate") }
            },
            dismissButton = {
                TextButton(onClick = { showGenerateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun Sm2Button(
    label: String,
    interval: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge.copy(color = fg))
            Text(text = interval, style = MaterialTheme.typography.labelSmall.copy(color = fg.copy(alpha = 0.85f)))
        }
    }
}
