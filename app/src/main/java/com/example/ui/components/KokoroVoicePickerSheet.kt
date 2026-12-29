package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.KokoroHelpers
import com.example.data.model.KokoroVoice
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KokoroVoicePickerSheet(
    title: String,
    subtitle: String,
    voices: List<KokoroVoice>,
    selectedVoiceId: String,
    preferredLanguageCode: String,
    isLoading: Boolean,
    errorMessage: String?,
    allowDefaultOption: Boolean = false,
    isUsingDefault: Boolean = false,
    onSelectDefault: (() -> Unit)? = null,
    onSelectVoice: (KokoroVoice) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val groups = remember(voices) { KokoroHelpers.groupVoicesByLanguage(voices) }

    val initialGroupKey = remember(groups, selectedVoiceId, preferredLanguageCode) {
        val fromSelected = selectedVoiceId.takeIf { it.isNotBlank() }?.let { KokoroHelpers.kokoroLanguageKey(it) }
        val fromPreferred = KokoroHelpers.languageKeyForLocale(preferredLanguageCode)
        when {
            fromSelected != null && groups.any { it.key == fromSelected } -> fromSelected
            groups.any { it.key == fromPreferred } -> fromPreferred
            else -> groups.firstOrNull()?.key.orEmpty()
        }
    }

    var activeGroupKey by remember(groups) { mutableStateOf(initialGroupKey) }
    LaunchedEffect(initialGroupKey, groups) {
        if (groups.isNotEmpty() && groups.none { it.key == activeGroupKey }) {
            activeGroupKey = initialGroupKey
        }
    }

    val activeGroup = remember(groups, activeGroupKey) {
        groups.firstOrNull { it.key == activeGroupKey } ?: groups.firstOrNull()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChispaSurface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sheet drag pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(ChispaBorder),
            )

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = ChispaInk,
                        ),
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("kokoro_picker_refresh"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ChispaSpark,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Atualizar catálogo de vozes Kokoro",
                                tint = ChispaInk,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("kokoro_picker_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar seletor de vozes",
                            tint = ChispaInkMuted,
                        )
                    }
                }
            }

            if (allowDefaultOption && onSelectDefault != null) {
                Surface(
                    onClick = {
                        onSelectDefault()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 52.dp)
                        .testTag("kokoro_picker_default_option"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isUsingDefault) ChispaSparkSoft else ChispaCream,
                    border = BorderStroke(1.2.dp, if (isUsingDefault) ChispaSpark else ChispaBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(text = "\uD83C\uDDE7\uD83C\uDDF7", fontSize = 22.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Padrão automático (Santa)",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isUsingDefault) ChispaSparkDark else ChispaInk,
                                ),
                            )
                            Text(
                                text = "Usa ${KokoroHelpers.DEFAULT_TUTOR_KOKORO_VOICE_ID} · Português (Brasil)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ChispaInkMuted,
                                    fontFamily = MonoFontFamily,
                                ),
                            )
                        }
                        if (isUsingDefault) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(ChispaSpark),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selecionado",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.error),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            when {
                isLoading && groups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = ChispaSpark)
                            Text(
                                text = "Carregando catálogo de vozes…",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                            )
                        }
                    }
                }
                groups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = ChispaInkMuted,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "Nenhuma voz carregada ainda. Toque em atualizar para buscar as vozes por idioma.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                            )
                        }
                    }
                }
                else -> {
                    // Step 1: Idioma com bandeira
                    Text(
                        text = "1. Escolha o idioma",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = ChispaInkMuted,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(groups, key = { it.key }) { group ->
                            val selected = activeGroup?.key == group.key
                            Surface(
                                onClick = { activeGroupKey = group.key },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("kokoro_lang_chip_${group.key}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) ChispaSparkSoft else ChispaCream,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) ChispaSpark else ChispaBorder,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(text = group.flagEmoji, fontSize = 18.sp)
                                    Text(
                                        text = group.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) ChispaSparkDark else ChispaInk,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (selected) ChispaSpark.copy(alpha = 0.16f) else ChispaBorder.copy(alpha = 0.6f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "${group.voices.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (selected) ChispaSparkDark else ChispaInkMuted,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = ChispaBorder,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    // Step 2: Vozes do idioma selecionado
                    activeGroup?.let { group ->
                        val countLabel = if (group.voices.size == 1) "1 voz" else "${group.voices.size} vozes"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "2. Vozes em ${group.flagEmoji} ${group.label}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = ChispaInk,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(group.voices, key = { it.id }) { voice ->
                                val isSelected = !isUsingDefault && voice.id.equals(selectedVoiceId, ignoreCase = true)
                                val gender = KokoroHelpers.kokoroVoiceGenderLabel(voice.id)
                                val cleanTitle = KokoroHelpers.cleanVoiceTitle(voice)
                                Surface(
                                    onClick = {
                                        onSelectVoice(voice)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("kokoro_voice_item_${voice.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) ChispaSparkSoft else ChispaCream,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) ChispaSpark else ChispaBorder,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) ChispaSpark.copy(alpha = 0.16f) else ChispaBorder.copy(alpha = 0.45f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(text = group.flagEmoji, fontSize = 18.sp)
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = cleanTitle,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) ChispaSparkDark else ChispaInk,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = buildString {
                                                    if (gender.isNotEmpty()) {
                                                        append(gender).append(" · ")
                                                    }
                                                    append(voice.id)
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = ChispaInkMuted,
                                                    fontFamily = MonoFontFamily,
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(ChispaSpark),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Voz selecionada",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp),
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
        }
    }
}
