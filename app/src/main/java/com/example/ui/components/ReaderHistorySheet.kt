package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.ReaderHistoryItem
import com.example.data.model.getTargetLanguage
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.DisplayFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed class HistoryConfirmAction {
    data class ClearTranslations(val item: ReaderHistoryItem) : HistoryConfirmAction()
    data class DeleteDocument(val item: ReaderHistoryItem) : HistoryConfirmAction()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderHistorySheet(
    items: List<ReaderHistoryItem>,
    activeDocumentKey: String?,
    palette: ReaderPalette,
    isBackingUp: Boolean,
    isRestoringBackup: Boolean,
    isCloudAvailable: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    onDismiss: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onBackupAll: () -> Unit,
    onBackupDocument: (String) -> Unit,
    onRestoreFromBackup: () -> Unit,
    onClearTranslations: (String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onDismissStatus: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingAction by remember { mutableStateOf<HistoryConfirmAction?>(null) }
    val busy = isBackingUp || isRestoringBackup

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.pageBg,
        contentColor = palette.ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = null,
                    tint = ChispaSpark,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Histórico de PDFs e Traduções",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = palette.ink,
                        ),
                    )
                    Text(
                        text = when (items.size) {
                            0 -> "Nenhum PDF salvo localmente ainda"
                            1 -> "1 PDF salvo neste dispositivo"
                            else -> "${items.size} PDFs salvos neste dispositivo"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("reader_history_close_button"),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Fechar histórico",
                        tint = palette.ink,
                    )
                }
            }

            // Cloud availability & manual backup controls
            Surface(
                color = if (isCloudAvailable) palette.activeBg else palette.stageBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (isCloudAvailable) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (isCloudAvailable) ChispaSpark else palette.muted,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isCloudAvailable) {
                                "Backup manual conectado ao Supabase. Clique em Backup quando quiser salvar na nuvem."
                            } else {
                                "Modo local ativo. Faça login no Supabase (Configurações) para backup e restauração na nuvem."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.ink),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onBackupAll,
                            enabled = !busy && items.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reader_backup_all_button"),
                        ) {
                            if (isBackingUp) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isBackingUp) "Salvando…" else "Backup")
                        }
                        OutlinedButton(
                            onClick = onRestoreFromBackup,
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reader_restore_backup_button"),
                        ) {
                            if (isRestoringBackup) {
                                CircularProgressIndicator(
                                    color = ChispaSpark,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = palette.ink,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRestoringBackup) "Buscando…" else "Restaurar",
                                color = palette.ink,
                            )
                        }
                    }
                }
            }

            // Inline status feedback
            if (!statusMessage.isNullOrBlank()) {
                val bg = if (statusIsError) {
                    if (palette.isDark) Color(0xFF3B1518) else Color(0xFFFEE2E2)
                } else {
                    if (palette.isDark) Color(0xFF132A1C) else Color(0xFFDCFCE7)
                }
                val fg = if (statusIsError) {
                    if (palette.isDark) Color(0xFFFECACA) else Color(0xFF991B1B)
                } else {
                    if (palette.isDark) Color(0xFF86EFAC) else Color(0xFF166534)
                }
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_history_status_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall.copy(color = fg),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissStatus) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Ocultar mensagem",
                                tint = fg,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            if (items.isEmpty()) {
                Surface(
                    color = palette.stageBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "Quando você importar um PDF, ele e suas traduções serão salvos automaticamente aqui.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.forEach { item ->
                        ReaderHistoryItemCard(
                            item = item,
                            isActive = item.documentKey == activeDocumentKey,
                            palette = palette,
                            busy = busy,
                            onOpen = {
                                onOpenDocument(item.documentKey)
                                onDismiss()
                            },
                            onBackup = { onBackupDocument(item.documentKey) },
                            onRequestClearTranslations = {
                                pendingAction = HistoryConfirmAction.ClearTranslations(item)
                            },
                            onRequestDelete = {
                                pendingAction = HistoryConfirmAction.DeleteDocument(item)
                            },
                        )
                    }
                }
            }
        }
    }

    val confirm = pendingAction
    if (confirm != null) {
        when (confirm) {
            is HistoryConfirmAction.ClearTranslations -> {
                AlertDialog(
                    onDismissRequest = { pendingAction = null },
                    title = { Text("Limpar traduções?") },
                    text = {
                        Text(
                            "As traduções de \"${confirm.item.fileName}\" serão apagadas localmente" +
                                if (confirm.item.isBackedUp || confirm.item.lastBackedUpAtMs != null) {
                                    " e também limpas no banco de dados Supabase."
                                } else {
                                    "."
                                } +
                                " O PDF e o texto original continuarão no histórico.",
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingAction = null
                                onClearTranslations(confirm.item.documentKey)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reader_confirm_clear_translations_button"),
                        ) {
                            Text("Limpar traduções", color = ChispaSparkDark, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { pendingAction = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Cancelar")
                        }
                    },
                )
            }
            is HistoryConfirmAction.DeleteDocument -> {
                AlertDialog(
                    onDismissRequest = { pendingAction = null },
                    title = { Text("Remover PDF do histórico?") },
                    text = {
                        Text(
                            "\"${confirm.item.fileName}\" e todo o histórico de tradução dele serão removidos localmente e do banco de dados Supabase (quando conectado). Essa ação não pode ser desfeita.",
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingAction = null
                                onDeleteDocument(confirm.item.documentKey)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reader_confirm_delete_pdf_button"),
                        ) {
                            Text("Remover", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { pendingAction = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Cancelar")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ReaderHistoryItemCard(
    item: ReaderHistoryItem,
    isActive: Boolean,
    palette: ReaderPalette,
    busy: Boolean,
    onOpen: () -> Unit,
    onBackup: () -> Unit,
    onRequestClearTranslations: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val target = remember(item.targetLanguageCode) {
        getTargetLanguage(item.targetLanguageCode.ifBlank { "en-GB" })
    }
    val progress = if (item.totalPartCount > 0) {
        (item.translatedPartCount.toFloat() / item.totalPartCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val dateLabel = remember(item.updatedAtMs) { formatHistoryTimestamp(item.updatedAtMs) }
    val sizeLabel = remember(item.fileSizeBytes) { formatFileSize(item.fileSizeBytes) }

    Surface(
        color = if (isActive) palette.activeBg else palette.stageBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) ChispaSpark else palette.border,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("reader_history_item_${item.documentKey}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = if (isActive) ChispaSpark else palette.muted,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = palette.ink,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.pdfPageCount} pág. · $sizeLabel · ${target.flagEmoji} ${target.name} · $dateLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isActive) {
                    Surface(
                        color = ChispaSpark,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "Aberto",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Progress bar + backup status badge
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (item.totalPartCount > 0) {
                            "Tradução: ${item.translatedPartCount}/${item.totalPartCount} partes"
                        } else {
                            "Sem traduções"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.ink),
                    )
                    val backupText = if (item.isBackedUp && item.lastBackedUpAtMs != null) {
                        "Backup salvo"
                    } else {
                        "Somente local"
                    }
                    val backupColor = if (item.isBackedUp) {
                        if (palette.isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
                    } else {
                        palette.muted
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (item.isBackedUp) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = backupColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = backupText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = backupColor,
                                fontWeight = if (item.isBackedUp) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 11.sp,
                            ),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = ChispaSpark,
                    trackColor = palette.border,
                )
            }

            // Action row (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpen,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reader_history_open_${item.documentKey}"),
                ) {
                    Text(
                        text = if (isActive) "Continuar" else "Abrir",
                        color = ChispaSparkDark,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onBackup,
                    enabled = !busy,
                    modifier = Modifier.testTag("reader_history_backup_${item.documentKey}"),
                ) {
                    Icon(
                        Icons.Default.CloudUpload,
                        contentDescription = "Fazer backup de ${item.fileName}",
                        tint = if (item.isBackedUp) palette.muted else ChispaSpark,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onRequestClearTranslations,
                    enabled = !busy && item.translatedPartCount > 0,
                    modifier = Modifier.testTag("reader_history_clear_translations_${item.documentKey}"),
                ) {
                    Icon(
                        Icons.Default.CleaningServices,
                        contentDescription = "Limpar traduções de ${item.fileName}",
                        tint = if (item.translatedPartCount > 0) palette.ink else palette.muted.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onRequestDelete,
                    enabled = !busy,
                    modifier = Modifier.testTag("reader_history_delete_${item.documentKey}"),
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Remover ${item.fileName}",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private fun formatHistoryTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return runCatching {
        SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(epochMs))
    }.getOrDefault("")
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format(Locale.getDefault(), "%.1f MB", kb / 1024.0)
    } else {
        String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    }
}
