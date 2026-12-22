package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.getTargetLanguage
import com.example.ui.components.ChispaCard
import com.example.ui.components.StructuredReplyCards
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun ChatScreen(
    activeLanguage: UserLanguageEntity,
    conversations: List<ConversationEntity>,
    selectedChatId: Long?,
    messages: List<MessageEntity>,
    isSending: Boolean,
    onSelectChat: (Long?) -> Unit,
    onCreateNewChat: () -> Unit,
    onDeleteChat: (Long) -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakText: (String, String) -> Unit,
    onSaveFlashcard: (String, String) -> Unit,
) {
    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }

    if (selectedChatId == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ChispaCream)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Chats",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily),
                        )
                        Text(
                            text = "${targetLang.flagEmoji} ${targetLang.name}",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }
                    Button(
                        onClick = onCreateNewChat,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("new_chat_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Chat")
                    }
                }

                if (conversations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        ChispaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Default.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = ChispaSpark,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text("No conversations yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Start a chat thread to practice writing with structured [CORREÇÃO] / [ROAST] / [DESAFIO] feedback.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            Surface(
                                onClick = { onSelectChat(conv.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = ChispaSurface,
                                border = BorderStroke(1.dp, ChispaBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = conv.source.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                color = ChispaInkMuted,
                                            ),
                                        )
                                    }
                                    IconButton(onClick = { onDeleteChat(conv.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete chat",
                                            tint = ChispaInkMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        BackHandler { onSelectChat(null) }
        val activeConv = conversations.firstOrNull { it.id == selectedChatId }
        var draft by remember { mutableStateOf("") }
        val listState = rememberLazyListState()

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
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
                IconButton(onClick = { onSelectChat(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats", tint = ChispaInk)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeConv?.title ?: "Chat",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${targetLang.flagEmoji} ${targetLang.name} · ${activeLanguage.cefrLevel}",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp),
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
                                color = ChispaSpark,
                                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                                modifier = Modifier.widthIn(max = 320.dp),
                            ) {
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = ChispaSurface,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    } else {
                        StructuredReplyCards(
                            correction = msg.correction.ifBlank { msg.content },
                            roast = msg.roast,
                            nextChallenge = msg.nextChallenge,
                            isPlaceholder = msg.isPlaceholder,
                            onReplay = { onSpeakText(msg.content, "msg_${msg.id}") },
                            onSaveFlashcard = { onSaveFlashcard(msg.correction.ifBlank { msg.content }, msg.nextChallenge) },
                        )
                    }
                }
                if (isSending) {
                    item {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ChispaSpark)
                            Text("Chispa is writing…", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                        }
                    }
                }
            }

            Surface(
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Write a message in ${targetLang.nameEn}…") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 3,
                    )
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank() && !isSending) {
                                val text = draft
                                draft = ""
                                onSendMessage(text)
                            }
                        },
                        enabled = !isSending,
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (draft.isNotBlank()) ChispaSpark else ChispaInkMuted,
                        )
                    }
                }
            }
        }
    }
}
