package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.FlashcardEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.Sm2Algorithm
import com.example.data.model.getTargetLanguage
import com.example.ui.components.ChispaCard
import com.example.ui.theme.ChispaAmberSoft
import com.example.ui.theme.ChispaAmberText
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaDangerSoft
import com.example.ui.theme.ChispaInfo
import com.example.ui.theme.ChispaInfoSoft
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
fun FlashcardsScreen(
    activeLanguage: UserLanguageEntity,
    allCards: List<FlashcardEntity>,
    dueCards: List<FlashcardEntity>,
    onReviewCard: (FlashcardEntity, Int) -> Unit,
    onAddCard: (String, String, String, String) -> Unit,
    onGenerateCards: (String, Int, (Boolean) -> Unit) -> Unit,
    onToggleSuspended: (FlashcardEntity) -> Unit,
    onDeleteCard: (Long) -> Unit,
    onSpeakText: (String, String) -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showGenerateDialog by remember { mutableStateOf(false) }

    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val currentCard = dueCards.firstOrNull()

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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Flashcards", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily))
                        Text(
                            "${targetLang.flagEmoji} ${targetLang.name} · ${dueCards.size} due / ${allCards.size} total",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { showGenerateDialog = true },
                            modifier = Modifier.testTag("generate_cards_button"),
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Generate flashcards", tint = ChispaSparkDark)
                        }
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_card_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add flashcard", tint = ChispaInk)
                        }
                    }
                }

                // SM-2 review stage
                if (currentCard != null) {
                    ChispaCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                "DUE FOR REVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    color = ChispaSparkDark,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                currentCard.word,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily),
                                textAlign = TextAlign.Center,
                            )
                            IconButton(onClick = { onSpeakText(currentCard.word, "fc_review_${currentCard.id}") }) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "Pronounce word", tint = ChispaSpark)
                            }
                            if (revealed) {
                                if (currentCard.definition.isNotBlank()) {
                                    Text(currentCard.definition, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                                }
                                if (currentCard.translation.isNotBlank()) {
                                    Text(
                                        currentCard.translation,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = ChispaSparkDark, fontWeight = FontWeight.Medium),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                if (currentCard.exampleSentence.isNotBlank()) {
                                    Text(
                                        "\"${currentCard.exampleSentence}\"",
                                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Sm2RatingButton("Again", 1, currentCard, ChispaDangerSoft, ChispaDanger, Modifier.weight(1f)) {
                                        revealed = false
                                        onReviewCard(currentCard, 1)
                                    }
                                    Sm2RatingButton("Hard", 3, currentCard, ChispaAmberSoft, ChispaAmberText, Modifier.weight(1f)) {
                                        revealed = false
                                        onReviewCard(currentCard, 3)
                                    }
                                    Sm2RatingButton("Good", 4, currentCard, ChispaSuccessSoft, ChispaSuccess, Modifier.weight(1f)) {
                                        revealed = false
                                        onReviewCard(currentCard, 4)
                                    }
                                    Sm2RatingButton("Easy", 5, currentCard, ChispaInfoSoft, ChispaInfo, Modifier.weight(1f)) {
                                        revealed = false
                                        onReviewCard(currentCard, 5)
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { revealed = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("reveal_card_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                ) {
                                    Text("Reveal Answer")
                                }
                            }
                        }
                    }
                } else {
                    ChispaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ChispaSuccess, modifier = Modifier.size(36.dp))
                            Text("All caught up!", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "No cards due right now. Add custom words or generate a new batch.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Text("Deck (${allCards.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
        }

        items(allCards, key = { it.id }) { card ->
            ChispaCard(
                containerColor = if (card.suspended) ChispaCream else ChispaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            card.word,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = if (card.suspended) ChispaInkMuted else ChispaInk,
                            ),
                        )
                        if (card.translation.isNotBlank()) {
                            Text(card.translation, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                        }
                        Text(
                            "Interval ${card.interval}d · Ease ${String.format("%.2f", card.easeFactor)}" + if (card.suspended) " · Paused" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaInkMuted),
                        )
                    }
                    IconButton(onClick = { onSpeakText(card.word, "fc_${card.id}") }) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Speak ${card.word}", tint = ChispaInkSecondary)
                    }
                    IconButton(onClick = { onToggleSuspended(card) }) {
                        Icon(
                            if (card.suspended) Icons.Default.PlayCircleOutline else Icons.Default.PauseCircleOutline,
                            contentDescription = if (card.suspended) "Resume card" else "Pause card",
                            tint = ChispaInkSecondary,
                        )
                    }
                    IconButton(onClick = { onDeleteCard(card.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete card", tint = ChispaInkMuted)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCardDialog(
            onDismiss = { showAddDialog = false },
            onSave = { w, d, t, e ->
                showAddDialog = false
                onAddCard(w, d, t, e)
            },
        )
    }

    if (showGenerateDialog) {
        GenerateCardsDialog(
            onDismiss = { showGenerateDialog = false },
            onGenerate = { topic, count, onDone ->
                onGenerateCards(topic, count) {
                    onDone()
                    showGenerateDialog = false
                }
            },
        )
    }
}

@Composable
private fun Sm2RatingButton(
    label: String,
    quality: Int,
    card: FlashcardEntity,
    bgColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val preview = remember(card.id, quality) {
        Sm2Algorithm.previewIntervalLabel(quality, card.repetitions, card.interval, card.easeFactor)
    }
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(color = textColor, fontWeight = FontWeight.Bold))
            Text(preview, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = textColor))
        }
    }
}

@Composable
private fun AddCardDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var word by remember { mutableStateOf("") }
    var definition by remember { mutableStateOf("") }
    var translation by remember { mutableStateOf("") }
    var example by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        ChispaCard(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Add Flashcard", style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text("Word or phrase") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = definition, onValueChange = { definition = it }, label = { Text("Definition") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = translation, onValueChange = { translation = it }, label = { Text("Translation") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = example, onValueChange = { example = it }, label = { Text("Example sentence") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { if (word.isNotBlank()) onSave(word, definition, translation, example) },
                    enabled = word.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                ) {
                    Text("Save Card")
                }
            }
        }
    }
}

@Composable
private fun GenerateCardsDialog(
    onDismiss: () -> Unit,
    onGenerate: (String, Int, () -> Unit) -> Unit,
) {
    var topic by remember { mutableStateOf("Travel & Cafés") }
    var isBusy by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        ChispaCard(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Generate Flashcards", style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily))
                    IconButton(onClick = onDismiss, enabled = !isBusy) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Generates 5 cards tailored to your active language & CEFR level.", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", color = ChispaInk)
                    }
                    Button(
                        onClick = {
                            isBusy = true
                            onGenerate(topic, 5) { isBusy = false }
                        },
                        enabled = !isBusy && topic.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ChispaSurface, strokeWidth = 2.dp)
                        } else {
                            Text("Generate 5")
                        }
                    }
                }
            }
        }
    }
}
