package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ResponseMode
import com.example.data.model.SupportedLanguages
import com.example.data.model.TutorReply
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.components.TutorStructuredCard
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft

@Composable
fun ChatScreen(
    activeLanguage: UserLanguageEntity?,
    conversations: List<ConversationEntity>,
    selectedChatId: Long?,
    messages: List<MessageEntity>,
    responseMode: ResponseMode,
    isSending: Boolean,
    streamingText: String,
    streamingReply: TutorReply?,
    isLiveAiEnabled: Boolean,
    onToggleTutorMode: (Boolean) -> Unit,
    onSelectConversation: (Long?) -> Unit,
    onNewChat: () -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onSavePhrase: (word: String, example: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = SupportedLanguages.byCode(activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE)
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText.length) {
        val total = messages.size + if (isSending && (streamingText.isNotBlank() || streamingReply != null)) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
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
                        text = "Chat",
                        style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary),
                    )
                    Text(
                        text = "${language.flagEmoji} ${language.name} conversations",
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val tutorEnabled = responseMode == ResponseMode.TUTOR
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chat_tutor_mode_chip"),
                        shape = RoundedCornerShape(50),
                        color = if (tutorEnabled) SparkOrange else ChispaWhite,
                        border = BorderStroke(1.dp, if (tutorEnabled) SparkOrange else ChispaBorder),
                        onClick = { onToggleTutorMode(!tutorEnabled) },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.tutor_mode_label),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (tutorEnabled) ChispaWhite else InkPrimary,
                                ),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chat_new_button"),
                        shape = RoundedCornerShape(50),
                        color = SparkOrangeSoft,
                        border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.4f)),
                        onClick = onNewChat,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New chat",
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                            )
                        }
                    }
                }
            }

            if (!isLiveAiEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                AiPlaceholderNotice()
            }
            Spacer(modifier = Modifier.height(10.dp))

            // Horizontal thread switcher
            if (conversations.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val active = conv.id == selectedChatId
                        Surface(
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(50),
                            color = if (active) InkPrimary else ChispaWhite,
                            border = BorderStroke(1.dp, if (active) InkPrimary else ChispaBorder),
                            onClick = { onSelectConversation(conv.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = conv.title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (active) ChispaWhite else InkPrimary,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 150.dp),
                                )
                                IconButton(
                                    onClick = { onDeleteConversation(conv.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete conversation",
                                        tint = if (active) ChispaWhite.copy(alpha = 0.8f) else InkMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Message timeline
            if (messages.isEmpty() && !isSending) {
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
                            text = if (responseMode == ResponseMode.TUTOR) {
                                "Start a Tutor session"
                            } else {
                                "Start a natural conversation"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                        )
                        Text(
                            text = if (responseMode == ResponseMode.TUTOR) {
                                "Write a sentence in ${language.name} below. Chispa replies with [CORREÇÃO], [ROAST], and [DESAFIO]."
                            } else {
                                "Write a sentence in ${language.name} below for a natural, flowing reply."
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        if (msg.role == "user") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Surface(
                                    modifier = Modifier.widthIn(max = 300.dp),
                                    shape = RoundedCornerShape(
                                        topStart = 20.dp,
                                        topEnd = 20.dp,
                                        bottomStart = 20.dp,
                                        bottomEnd = 6.dp,
                                    ),
                                    color = SparkOrange,
                                ) {
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.bodyLarge.copy(color = ChispaWhite),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (msg.correction.isNotBlank() || msg.roast.isNotBlank() || msg.nextChallenge.isNotBlank()) {
                                    TutorStructuredCard(
                                        correction = msg.correction,
                                        roast = msg.roast,
                                        nextChallenge = msg.nextChallenge,
                                        isPlaceholder = msg.isPlaceholder,
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = ChispaWhite,
                                        border = BorderStroke(1.dp, ChispaBorder),
                                    ) {
                                        Text(
                                            text = msg.content,
                                            style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { onSpeakText(msg.content) }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Read reply aloud",
                                            tint = SparkOrangeDark,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onSavePhrase(
                                                msg.nextChallenge.take(40).ifBlank { "Saved phrase" },
                                                msg.correction.ifBlank { msg.content },
                                            )
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BookmarkAdd,
                                            contentDescription = "Save to flashcards",
                                            tint = InkSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isSending && (streamingText.isNotBlank() || streamingReply != null)) {
                        item(key = "streaming_assistant_bubble") {
                            val hasStructured = streamingReply != null &&
                                streamingReply.responseMode == ResponseMode.TUTOR &&
                                (streamingReply.correction.isNotBlank() ||
                                    streamingReply.roast.isNotBlank() ||
                                    streamingReply.nextChallenge.isNotBlank())
                            if (hasStructured && streamingReply != null) {
                                TutorStructuredCard(
                                    correction = streamingReply.correction,
                                    roast = streamingReply.roast,
                                    nextChallenge = streamingReply.nextChallenge,
                                    isPlaceholder = false,
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.testTag("chat_streaming_bubble"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = ChispaWhite,
                                    border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.4f)),
                                ) {
                                    Text(
                                        text = streamingText,
                                        style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                    placeholder = { Text("Write in ${language.name}…") },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ChispaWhite,
                        unfocusedContainerColor = ChispaWhite,
                        focusedBorderColor = SparkOrange,
                        unfocusedBorderColor = ChispaBorder,
                    ),
                )
                Surface(
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("chat_send_button"),
                    shape = CircleShape,
                    color = SparkOrange,
                    onClick = {
                        if (!isSending && draft.isNotBlank()) {
                            onSendMessage(draft)
                            draft = ""
                        }
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ChispaWhite,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = ChispaWhite,
                            )
                        }
                    }
                }
            }
        }
    }
}
