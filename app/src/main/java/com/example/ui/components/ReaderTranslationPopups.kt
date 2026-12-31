package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.DisplayFontFamily

data class ReaderWordPopupData(
    val sourceWord: String,
    val wordOrderNumber: Int,
    val translatedWord: String?,
    val hasAlignment: Boolean,
    val sentenceOriginal: String,
    val sentenceTranslation: String?,
)

data class ReaderSentencePopupData(
    val sentenceOriginal: String,
    val sentenceTranslation: String?,
)

/**
 * Dismissible popup shown ONLY on an explicit word tap (never during scrolling) when
 * "Mostrar tradução da palavra ao clicar" is enabled.
 */
@Composable
fun ReaderWordTranslationPopup(
    data: ReaderWordPopupData,
    palette: ReaderPalette,
    onDismiss: () -> Unit,
    onShowFullSentence: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.pageBg,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 420.dp)
                .testTag("reader_word_translation_popup"),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = ChispaSpark,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tradução da palavra (#${data.wordOrderNumber})",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = palette.ink,
                            fontFamily = DisplayFontFamily,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reader_word_popup_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar tradução da palavra",
                            tint = palette.muted,
                        )
                    }
                }

                Text(
                    text = data.sourceWord,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = palette.ink,
                        fontWeight = FontWeight.Bold,
                    ),
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.activeBg,
                    border = BorderStroke(1.dp, palette.activeBorder.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Significado / tradução",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        )
                        val bodyText = when {
                            !data.translatedWord.isNullOrBlank() -> data.translatedWord
                            data.sentenceTranslation.isNullOrBlank() -> "Aguardando tradução desta parte…"
                            data.hasAlignment -> "Sem equivalente direto na tradução desta frase."
                            else -> "Sem alinhamento por palavra neste trecho."
                        }
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (!data.translatedWord.isNullOrBlank()) {
                                    palette.translatedInk
                                } else {
                                    palette.muted
                                },
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                if (!data.sentenceTranslation.isNullOrBlank()) {
                    HorizontalDivider(color = palette.border)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Frase completa",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        )
                        if (onShowFullSentence != null) {
                            TextButton(
                                onClick = onShowFullSentence,
                                modifier = Modifier.testTag("reader_word_popup_open_sentence"),
                            ) {
                                Text("Ampliar", color = ChispaSpark)
                            }
                        }
                    }
                    Text(
                        text = data.sentenceTranslation,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = palette.translatedInk,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Dismissible popup shown ONLY on an explicit sentence tap (never during scrolling) when
 * "Mostrar tradução da frase ao clicar" is enabled.
 */
@Composable
fun ReaderSentenceTranslationPopup(
    data: ReaderSentencePopupData,
    palette: ReaderPalette,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.pageBg,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("reader_sentence_translation_popup"),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = ChispaSpark,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tradução da frase",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = palette.ink,
                            fontFamily = DisplayFontFamily,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reader_sentence_popup_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar tradução da frase",
                            tint = palette.muted,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Original",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    )
                    Text(
                        text = data.sentenceOriginal,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = palette.ink,
                        ),
                    )
                }

                HorizontalDivider(color = palette.border)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.activeBg,
                    border = BorderStroke(1.dp, palette.activeBorder.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Tradução",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        )
                        Text(
                            text = data.sentenceTranslation?.takeIf { it.isNotBlank() }
                                ?: "Aguardando tradução desta parte…",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (!data.sentenceTranslation.isNullOrBlank()) {
                                    palette.translatedInk
                                } else {
                                    palette.muted
                                },
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}
