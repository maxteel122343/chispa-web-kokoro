package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderEyeSensitivity
import com.example.data.model.ReaderFontChoice
import com.example.data.model.ReaderPageAlignment
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderViewMode
import com.example.data.reader.ReaderChromocodeEngine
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onDismiss: () -> Unit,
    onSetViewMode: (ReaderViewMode) -> Unit,
    onSetPageAlignment: (ReaderPageAlignment) -> Unit,
    onSetFontChoice: (ReaderFontChoice) -> Unit,
    onSetFontSizeSp: (Float) -> Unit,
    onSetWordSpacingDp: (Float) -> Unit,
    onResetWordSpacing: () -> Unit,
    onSetChromocodeEnabled: (Boolean) -> Unit,
    onSetChromocodeMode: (ReaderChromocodeMode) -> Unit,
    onSetBackgroundTheme: (ReaderBackgroundTheme) -> Unit,
    onSetAutoFollowPlayback: (Boolean) -> Unit,
    onSetSmoothFollowReadingEnabled: (Boolean) -> Unit,
    onSetLoopBlockAudioEnabled: (Boolean) -> Unit,
    onSetAutoAdvanceEnabled: (Boolean) -> Unit,
    onSetWordTimeLimitSec: (Float) -> Unit,
    eyeTrackingEnabled: Boolean,
    eyeCameraPreviewVisible: Boolean,
    onToggleEyeTracking: (Boolean) -> Unit,
    onToggleEyeCameraPreview: (Boolean) -> Unit,
    onSetEyeWinkGesturesEnabled: (Boolean) -> Unit,
    onSetEyeGazeGesturesEnabled: (Boolean) -> Unit,
    onSetEyeGazeSensitivity: (ReaderEyeSensitivity) -> Unit,
    onSetEyeSmileGesturesEnabled: (Boolean) -> Unit,
    onSetEyeBrowGesturesEnabled: (Boolean) -> Unit,
    onSetEyeCheekLiftEnabled: (Boolean) -> Unit,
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

            GestureOptionRow(
                title = "Acompanhamento suave da tela",
                subtitle = "No modo vertical, mantém o texto numa faixa confortável e ajusta a rolagem suavemente em vez de puxar cada novo bloco para o topo.",
                checked = preferences.smoothFollowReadingEnabled,
                enabled = true,
                onCheckedChange = onSetSmoothFollowReadingEnabled,
                testTag = "reader_smooth_follow_toggle",
            )

            GestureOptionRow(
                title = "Áudio do bloco repetido (loop)",
                subtitle = "Lê em voz alta apenas o bloco atual e repete até você avançar para outro bloco.",
                checked = preferences.loopBlockAudioEnabled,
                enabled = true,
                onCheckedChange = onSetLoopBlockAudioEnabled,
                testTag = "reader_loop_block_audio_toggle",
            )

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
                                "Controle por olhar e expressões (opcional)",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Desativado por padrão. Olhar, piscadas e expressões assimétricas são processados localmente; a câmera para ao sair. Giro da cabeça não substitui o olhar.",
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

                    GestureOptionRow(
                        title = "Prévia da câmera (popup discreto)",
                        subtitle = if (eyeTrackingEnabled) {
                            "Arraste para reposicionar. Ocultar a prévia não desliga o rastreamento."
                        } else {
                            "Ative o controle por olhar para exibir a prévia local."
                        },
                        checked = eyeTrackingEnabled && eyeCameraPreviewVisible,
                        enabled = eyeTrackingEnabled,
                        onCheckedChange = onToggleEyeCameraPreview,
                        testTag = "reader_eye_preview_settings_toggle",
                    )

                    GestureOptionRow(
                        title = "Piscada direita / esquerda",
                        subtitle = "Olho direito +1 palavra; esquerdo -1 palavra. Piscadas duplas são ignoradas.",
                        checked = preferences.eyeWinkGesturesEnabled,
                        enabled = true,
                        onCheckedChange = onSetEyeWinkGesturesEnabled,
                        testTag = "reader_gesture_wink_toggle",
                    )

                    GestureOptionRow(
                        title = "Olhar lateral (pupila/íris)",
                        subtitle = "Olhe para a direita para avançar; para a esquerda para voltar uma palavra.",
                        checked = preferences.eyeGazeGesturesEnabled,
                        enabled = true,
                        onCheckedChange = onSetEyeGazeGesturesEnabled,
                        testTag = "reader_gesture_gaze_toggle",
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sensibilidade dos gestos", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReaderEyeSensitivity.entries.forEach { sensitivity ->
                                FilterChip(
                                    selected = preferences.eyeGestureSensitivity == sensitivity,
                                    onClick = { onSetEyeGazeSensitivity(sensitivity) },
                                    label = { Text(sensitivity.label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("reader_eye_sensitivity_${sensitivity.name.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChispaSparkSoft,
                                        selectedLabelColor = ChispaSparkDark,
                                    ),
                                )
                            }
                        }
                        Text(
                            "Alta responde a sinais pequenos; equilibrada é recomendada; precisa exige gestos mais claros e reduz acionamentos acidentais.",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }

                    GestureOptionRow(
                        title = "Canto da boca assimétrico",
                        subtitle = "Sorrir com um canto: direita avança; esquerda volta uma palavra.",
                        checked = preferences.eyeSmileAsymmetryEnabled,
                        enabled = true,
                        onCheckedChange = onSetEyeSmileGesturesEnabled,
                        testTag = "reader_gesture_smile_toggle",
                    )
                    GestureOptionRow(
                        title = "Sobrancelha assimétrica (um lado)",
                        subtitle = "Levantar ou franzir um lado: direita avança; esquerda volta.",
                        checked = preferences.eyeBrowAsymmetryEnabled,
                        enabled = true,
                        onCheckedChange = onSetEyeBrowGesturesEnabled,
                        testTag = "reader_gesture_brow_toggle",
                    )
                    GestureOptionRow(
                        title = "Elevação unilateral da bochecha",
                        subtitle = "Contrair a bochecha direita avança; a esquerda volta. Inflar uma bochecha não é suportado.",
                        checked = preferences.eyeCheekLiftEnabled,
                        enabled = true,
                        onCheckedChange = onSetEyeCheekLiftEnabled,
                        testTag = "reader_gesture_cheek_toggle",
                    )

                    Text(
                        "A detecção usa íris e sinais faciais calibrados, sem usar giro da cabeça. Expressões simétricas não indicam direção. Cada comando move uma palavra e aguarda o rosto voltar ao neutro. O processamento da câmera é local.",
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

            // Word spacing (default = natural reading spacing)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val currentSpacing = preferences.clampedWordSpacingDp()
                val isDefaultSpacing = abs(currentSpacing - ReaderPreferences.DEFAULT_WORD_SPACING_DP) < 0.05f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Espaçamento entre palavras", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (isDefaultSpacing) {
                            "${currentSpacing.roundToInt()} dp (padrão)"
                        } else {
                            "${currentSpacing.roundToInt()} dp"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = MonoFontFamily,
                            color = ChispaSparkDark,
                        ),
                        modifier = Modifier.testTag("reader_word_spacing_value"),
                    )
                }
                Slider(
                    value = currentSpacing,
                    onValueChange = { raw -> onSetWordSpacingDp(raw.roundToInt().toFloat()) },
                    valueRange = ReaderPreferences.MIN_WORD_SPACING_DP..ReaderPreferences.MAX_WORD_SPACING_DP,
                    steps = (ReaderPreferences.MAX_WORD_SPACING_DP - ReaderPreferences.MIN_WORD_SPACING_DP).roundToInt() - 1,
                    modifier = Modifier.testTag("reader_word_spacing_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = ChispaSpark,
                        activeTrackColor = ChispaSpark,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Padrão normal com quebra de linha preservada.",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onResetWordSpacing,
                        enabled = !isDefaultSpacing,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_word_spacing_reset"),
                    ) {
                        Text(
                            "Restaurar padrão",
                            color = if (isDefaultSpacing) ChispaInkMuted else ChispaSparkDark,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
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

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cromocode", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Codifica as letras da tradução sobre o texto original.",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }
                    Switch(
                        checked = preferences.chromocodeEnabled,
                        onCheckedChange = onSetChromocodeEnabled,
                        modifier = Modifier.testTag("reader_chromocode_toggle"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReaderChromocodeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.chromocodeMode == mode,
                            onClick = { onSetChromocodeMode(mode) },
                            label = { Text(mode.label.removePrefix("Cromocode ")) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("reader_chromocode_${mode.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                    }
                }

                if (preferences.chromocodeEnabled) {
                    ReaderChromocodeLegend(mode = preferences.chromocodeMode)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderChromocodeLegend(mode: ReaderChromocodeMode) {
    val entries = remember(mode) { ReaderChromocodeEngine.legendEntries(mode) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Legenda de cores", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            entries.forEach { entry ->
                val upper = Color(entry.style.upperTone.argb)
                val lower = Color(entry.style.lowerTone.argb)
                Box(
                    modifier = Modifier
                        .size(width = 30.dp, height = 32.dp)
                        .background(Brush.verticalGradient(listOf(upper, lower)), RoundedCornerShape(4.dp))
                        .border(1.dp, ChispaBorder, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        entry.letter.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    if (entry.style.dotted) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 2.dp)
                                .size(4.dp)
                                .background(Color.Black, CircleShape),
                        )
                    }
                }
            }
        }
        if (mode == ReaderChromocodeMode.CODE_3 || mode == ReaderChromocodeMode.CODE_4) {
            Text(
                "Nos códigos 3/4, o ponto distingue letras; Q usa C, Z usa S e W/Y ficam sem código.",
                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
            )
        }
        Text(
            "Para maior contraste, escolha o fundo Noite em Cor de fundo. Letras não latinas ainda não são codificadas.",
            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
        )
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
