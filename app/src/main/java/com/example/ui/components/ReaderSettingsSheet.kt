package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderFontChoice
import com.example.data.model.ReaderPageAlignment
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderViewMode
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

data class ReaderPalette(
    val stageBg: Color,
    val pageBg: Color,
    val ink: Color,
    val muted: Color,
    val border: Color,
    val activeBg: Color,
    val activeBorder: Color,
    val translatedInk: Color,
    val isDark: Boolean,
)

fun readerPaletteFor(theme: ReaderBackgroundTheme): ReaderPalette = when (theme) {
    ReaderBackgroundTheme.PAPER -> ReaderPalette(
        stageBg = Color(0xFFF3EFE8),
        pageBg = Color(0xFFFFFDF9),
        ink = Color(0xFF1F1D1A),
        muted = Color(0xFF6B655D),
        border = Color(0xFFE2DBD0),
        activeBg = Color(0xFFFFF1E5),
        activeBorder = Color(0xFFE86A28),
        translatedInk = Color(0xFF2B4C7E),
        isDark = false,
    )
    ReaderBackgroundTheme.SEPIA -> ReaderPalette(
        stageBg = Color(0xFFEADCC3),
        pageBg = Color(0xFFF6ECDA),
        ink = Color(0xFF332617),
        muted = Color(0xFF725F48),
        border = Color(0xFFD6C2A3),
        activeBg = Color(0xFFEFD9B3),
        activeBorder = Color(0xFFC25818),
        translatedInk = Color(0xFF3E4E6E),
        isDark = false,
    )
    ReaderBackgroundTheme.SLATE -> ReaderPalette(
        stageBg = Color(0xFF232833),
        pageBg = Color(0xFF2D3340),
        ink = Color(0xFFF1F5F9),
        muted = Color(0xFF94A3B8),
        border = Color(0xFF40485A),
        activeBg = Color(0xFF3D342B),
        activeBorder = Color(0xFFFF8A4C),
        translatedInk = Color(0xFF93C5FD),
        isDark = true,
    )
    ReaderBackgroundTheme.NIGHT -> ReaderPalette(
        stageBg = Color(0xFF0A0D12),
        pageBg = Color(0xFF131720),
        ink = Color(0xFFE8ECF4),
        muted = Color(0xFF8B95A7),
        border = Color(0xFF252C3B),
        activeBg = Color(0xFF2B1D14),
        activeBorder = Color(0xFFFF8A4C),
        translatedInk = Color(0xFF7DD3FC),
        isDark = true,
    )
}

fun readerFontFamilyFor(choice: ReaderFontChoice): FontFamily = when (choice) {
    ReaderFontChoice.SANS -> FontFamily.SansSerif
    ReaderFontChoice.SERIF -> FontFamily.Serif
    ReaderFontChoice.DISPLAY -> DisplayFontFamily
    ReaderFontChoice.MONO -> MonoFontFamily
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onDismiss: () -> Unit,
    onSetViewMode: (ReaderViewMode) -> Unit,
    onSetPageAlignment: (ReaderPageAlignment) -> Unit,
    onSetFontChoice: (ReaderFontChoice) -> Unit,
    onSetFontSizeSp: (Float) -> Unit,
    onSetBackgroundTheme: (ReaderBackgroundTheme) -> Unit,
    onSetAutoFollowPlayback: (Boolean) -> Unit,
    onSetAutoAdvanceEnabled: (Boolean) -> Unit,
    onSetWordTimeLimitSec: (Float) -> Unit,
    eyeTrackingEnabled: Boolean,
    onToggleEyeTracking: (Boolean) -> Unit,
    onSetEyeWinkGesturesEnabled: (Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChispaSurface,
        contentColor = ChispaInk,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Aparência e leitura",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily),
            )

            // View mode: Paged vs Continuous
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Modo de leitura", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderViewMode.entries.forEach { mode ->
                        val selected = preferences.viewMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSetViewMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reader_mode_${mode.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                    }
                }
            }

            // Page alignment (only applicable in Paged mode)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Alinhamento da página (modo paginado)",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (preferences.viewMode == ReaderViewMode.PAGED) ChispaInk else ChispaInkMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderPageAlignment.entries.forEach { alignment ->
                        val selected = preferences.pageAlignment == alignment
                        val icon = if (alignment == ReaderPageAlignment.LEFT) {
                            Icons.AutoMirrored.Filled.FormatAlignLeft
                        } else {
                            Icons.AutoMirrored.Filled.FormatAlignRight
                        }
                        FilterChip(
                            selected = selected,
                            enabled = preferences.viewMode == ReaderViewMode.PAGED,
                            onClick = { onSetPageAlignment(alignment) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text(alignment.label) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reader_align_${alignment.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                    }
                }
            }

            // 1) Audio TTS auto-follow toggle (ON by default, never starts audio by itself)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ChispaSparkSoft.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Acompanhamento automático do áudio (Kokoro)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            "Quando ligado, o leitor rola e troca de página automaticamente para acompanhar o áudio. Mesmo desligado, o trecho falado continua destacado para você não perder o ponto. Não inicia áudio sozinho.",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }
                    Switch(
                        checked = preferences.autoFollowPlayback,
                        onCheckedChange = onSetAutoFollowPlayback,
                        modifier = Modifier.testTag("reader_auto_follow_toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ChispaSpark,
                        ),
                    )
                }
            }

            // 2) SEPARATE auto-advance word pacing & scoring mode
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF15803D).copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color(0xFF15803D).copy(alpha = 0.28f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Avanço automático por palavra (pontuação)",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Modo separado do áudio: soma +1 verde se você avançar antes do tempo; subtrai -1 se o tempo acabar. Não pontua em pausa.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                            )
                        }
                        Switch(
                            checked = preferences.autoAdvanceEnabled,
                            onCheckedChange = onSetAutoAdvanceEnabled,
                            modifier = Modifier.testTag("reader_auto_advance_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF15803D),
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tempo por palavra", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "%.1f s".format(preferences.clampedWordTimeLimitSec()).replace('.', ','),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoFontFamily,
                                color = ChispaSparkDark,
                            ),
                        )
                    }
                    Slider(
                        value = preferences.clampedWordTimeLimitSec(),
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw * 2f) / 2f
                            onSetWordTimeLimitSec(snapped)
                        },
                        valueRange = ReaderPreferences.MIN_WORD_TIME_SEC..ReaderPreferences.MAX_WORD_TIME_SEC,
                        steps = 18,
                        modifier = Modifier.testTag("reader_word_time_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF15803D),
                            activeTrackColor = Color(0xFF15803D),
                        ),
                    )
                }
            }

            // 3) Optional local facial gestures control (starts OFF for privacy on every launch)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Controle por gestos faciais (opcional)",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Inicia desativado por privacidade. Câmera frontal processada localmente (sem salvar/enviar vídeo) e desligada ao sair. Não usa movimento da cabeça como controle principal.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                            )
                        }
                        Switch(
                            checked = eyeTrackingEnabled,
                            onCheckedChange = onToggleEyeTracking,
                            modifier = Modifier.testTag("reader_eye_tracking_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ChispaSpark,
                            ),
                        )
                    }

                    // Supported reliably by installed ML Kit Face Detection 16.1.7
                    GestureOptionRow(
                        title = "Piscada direita / esquerda",
                        subtitle = "Disponível (ML Kit): olho direito +1 palavra, esquerdo -1 palavra. Piscada dupla é ignorada.",
                        checked = preferences.eyeWinkGesturesEnabled,
                        enabled = true,
                        onCheckedChange = onSetEyeWinkGesturesEnabled,
                        testTag = "reader_gesture_wink_toggle",
                    )

                    // Honest unavailable rows (disabled until MediaPipe Face Landmarker is approved)
                    GestureOptionRow(
                        title = "Olhar lateral (pupila/íris)",
                        subtitle = "Indisponível no ML Kit sem mover a cabeça. Requer MediaPipe Face Landmarker.",
                        checked = false,
                        enabled = false,
                        onCheckedChange = {},
                        testTag = "reader_gesture_gaze_toggle",
                    )
                    GestureOptionRow(
                        title = "Canto da boca assimétrico",
                        subtitle = "Indisponível com confiabilidade no ML Kit. Requer MediaPipe Face Landmarker.",
                        checked = false,
                        enabled = false,
                        onCheckedChange = {},
                        testTag = "reader_gesture_smile_toggle",
                    )
                    GestureOptionRow(
                        title = "Sobrancelha assimétrica (um lado)",
                        subtitle = "Indisponível no ML Kit. Requer MediaPipe Face Landmarker (ambas juntas nunca viram direção).",
                        checked = false,
                        enabled = false,
                        onCheckedChange = {},
                        testTag = "reader_gesture_brow_toggle",
                    )

                    Text(
                        "Cada gesto move apenas 1 palavra e exige retorno à expressão neutra. Para ativar olhar lateral, sorriso e sobrancelha assimétrica, é necessário aprovar a dependência MediaPipe Face Landmarker + modelo face_landmarker.task (~3,7 MB).",
                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                    )
                }
            }

            // Font family
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Fonte", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReaderFontChoice.entries.forEach { font ->
                        val selected = preferences.fontChoice == font
                        Surface(
                            onClick = { onSetFontChoice(font) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reader_font_${font.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) ChispaSparkSoft else Color.Transparent,
                            border = BorderStroke(1.5.dp, if (selected) ChispaSpark else ChispaBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = font.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = readerFontFamilyFor(font),
                                        color = if (selected) ChispaSparkDark else ChispaInk,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Font size
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tamanho do texto", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${preferences.clampedFontSizeSp().toInt()} sp",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = MonoFontFamily,
                            color = ChispaSparkDark,
                        ),
                    )
                }
                Slider(
                    value = preferences.clampedFontSizeSp(),
                    onValueChange = onSetFontSizeSp,
                    valueRange = ReaderPreferences.MIN_FONT_SP..ReaderPreferences.MAX_FONT_SP,
                    steps = 12,
                    modifier = Modifier.testTag("reader_font_size_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = ChispaSpark,
                        activeTrackColor = ChispaSpark,
                    ),
                )
            }

            // Background theme
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cor de fundo", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderBackgroundTheme.entries.forEach { bgTheme ->
                        val palette = readerPaletteFor(bgTheme)
                        val selected = preferences.backgroundTheme == bgTheme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                onClick = { onSetBackgroundTheme(bgTheme) },
                                shape = CircleShape,
                                color = palette.pageBg,
                                border = BorderStroke(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) ChispaSpark else palette.border,
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("reader_bg_${bgTheme.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (selected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "${bgTheme.label} selecionado",
                                            tint = if (palette.isDark) Color.White else ChispaSparkDark,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Text(
                                            "Aa",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = palette.ink,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        )
                                    }
                                }
                            }
                            Text(
                                bgTheme.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (selected) ChispaSparkDark else ChispaInkSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun GestureOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) ChispaSparkSoft.copy(alpha = 0.25f) else Color.Transparent,
        border = BorderStroke(1.dp, ChispaBorder.copy(alpha = if (enabled) 1f else 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (enabled) ChispaInk else ChispaInkMuted,
                    ),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (enabled) ChispaInkSecondary else ChispaInkMuted,
                    ),
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ChispaSpark,
                ),
            )
        }
    }
}
