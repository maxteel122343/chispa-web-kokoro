package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderContentDisplay
import com.example.data.model.ReaderEyeSensitivity
import com.example.data.model.ReaderFontChoice
import com.example.data.model.ReaderPageAlignment
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderSourceKind
import com.example.data.model.ReaderTtsTarget
import com.example.data.model.ReaderUiState
import com.example.data.model.ReaderViewMode
import com.example.data.model.getTargetLanguage
import com.example.data.reader.EyeGestureEvent
import com.example.data.reader.EyeTrackingSnapshot
import com.example.data.reader.EyeTrackingUiStatus
import com.example.data.reader.LocalEyeTracker
import com.example.ui.components.ReaderPalette
import com.example.ui.components.ReaderSettingsSheet
import com.example.ui.components.ReaderWordPracticeCard
import com.example.ui.components.readerFontFamilyFor
import com.example.ui.components.readerPaletteFor
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    activeLanguage: UserLanguageEntity,
    state: ReaderUiState,
    preferences: ReaderPreferences,
    onBack: () -> Unit,
    onImportUri: (Uri) -> Unit,
    onSelectSplitCount: (Int) -> Unit,
    onTranslateNextPart: () -> Unit,
    onRetryTranslation: () -> Unit,
    onCancelTask: () -> Unit,
    onClearDocument: () -> Unit,
    onSetViewMode: (ReaderViewMode) -> Unit,
    onSetPageAlignment: (ReaderPageAlignment) -> Unit,
    onSetFontChoice: (ReaderFontChoice) -> Unit,
    onSetFontSizeSp: (Float) -> Unit,
    onSetBackgroundTheme: (ReaderBackgroundTheme) -> Unit,
    onSetAutoFollowPlayback: (Boolean) -> Unit,
    onSetAutoAdvanceEnabled: (Boolean) -> Unit,
    onSetWordTimeLimitSec: (Float) -> Unit,
    onSetEyeTrackingEnabled: (Boolean) -> Unit,
    onSetEyeWinkGesturesEnabled: (Boolean) -> Unit,
    onSetEyeGazeGesturesEnabled: (Boolean) -> Unit,
    onSetEyeGazeSensitivity: (ReaderEyeSensitivity) -> Unit,
    onSetEyeSmileGesturesEnabled: (Boolean) -> Unit,
    onSetEyeBrowGesturesEnabled: (Boolean) -> Unit,
    onSetEyeCheekLiftEnabled: (Boolean) -> Unit,
    onEyePermissionDenied: () -> Unit,
    onEyeTrackingSnapshot: (EyeTrackingSnapshot) -> Unit,
    onEyeGesture: (EyeGestureEvent) -> Unit,
    onToggleFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onToggleFullscreenControls: () -> Unit,
    onToggleWordStudyExpanded: () -> Unit,
    onScreenActiveChanged: (Boolean) -> Unit,
    onSelectWord: (Int) -> Unit,
    onPreviousWord: () -> Unit,
    onAdvanceWord: () -> Unit,
    onToggleWordStudyPause: () -> Unit,
    onRepeatBlock: () -> Unit,
    onSetContentDisplay: (ReaderContentDisplay) -> Unit,
    onSelectLine: (Int) -> Unit,
    onMoveLine: (Int) -> Unit,
    onSetPageIndex: (Int) -> Unit,
    onToggleAudioPlayback: () -> Unit,
    onSeekAudio: (Long) -> Unit,
    onPlayPdfTts: (ReaderTtsTarget) -> Unit,
    onStopPdfTts: () -> Unit,
) {
    // Back exits fullscreen first before navigating away from Reader.
    BackHandler {
        if (state.isFullscreen) {
            onExitFullscreen()
        } else {
            onBack()
        }
    }

    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val eyeTracker = remember(context) {
        LocalEyeTracker(
            context = context,
            onStatus = onEyeTrackingSnapshot,
            onGesture = onEyeGesture,
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            onSetEyeTrackingEnabled(true)
        } else {
            onEyePermissionDenied()
        }
    }

    val requestToggleEyeTracking: (Boolean) -> Unit = { wantEnabled ->
        if (!wantEnabled) {
            eyeTracker.stop()
            onSetEyeTrackingEnabled(false)
        } else if (hasCameraPermission) {
            onSetEyeTrackingEnabled(true)
        } else {
            // Request CAMERA permission strictly when the user turns ON eye tracking.
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(
        eyeTracker,
        preferences.eyeWinkGesturesEnabled,
        preferences.eyeGazeGesturesEnabled,
        preferences.eyeGestureSensitivity,
        preferences.eyeSmileAsymmetryEnabled,
        preferences.eyeBrowAsymmetryEnabled,
        preferences.eyeCheekLiftEnabled,
    ) {
        eyeTracker.setGestureConfig(
            winkEnabled = preferences.eyeWinkGesturesEnabled,
            gazeEnabled = preferences.eyeGazeGesturesEnabled,
            browEnabled = preferences.eyeBrowAsymmetryEnabled,
            smileEnabled = preferences.eyeSmileAsymmetryEnabled,
            cheekEnabled = preferences.eyeCheekLiftEnabled,
        )
        eyeTracker.setSensitivity(preferences.eyeGestureSensitivity)
    }

    // Bind / unbind camera strictly to active eye-tracking toggle, PDF presence, and foreground lifecycle.
    LaunchedEffect(state.eyeTrackingEnabled, hasCameraPermission, state.sourceKind) {
        if (state.eyeTrackingEnabled && hasCameraPermission && state.sourceKind == ReaderSourceKind.PDF) {
            eyeTracker.start(lifecycleOwner)
        } else {
            eyeTracker.stop()
        }
    }

    // Pause timers & shut down camera immediately on ON_STOP or leaving Reader.
    DisposableEffect(lifecycleOwner, eyeTracker) {
        onScreenActiveChanged(true)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                eyeTracker.stop()
                onSetEyeTrackingEnabled(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            eyeTracker.stop()
            onSetEyeTrackingEnabled(false)
            onScreenActiveChanged(false)
            setSystemBarsVisible(context, view, visible = true)
        }
    }
    LaunchedEffect(state.isFullscreen, state.fullscreenControlsVisible) {
        val showBars = !state.isFullscreen || state.fullscreenControlsVisible
        setSystemBarsVisible(context, view, visible = showBars)
    }

    val controlsVisible = !state.isFullscreen || state.fullscreenControlsVisible

    val palette = remember(preferences.backgroundTheme) { readerPaletteFor(preferences.backgroundTheme) }
    val readerFont = remember(preferences.fontChoice) { readerFontFamilyFor(preferences.fontChoice) }
    val activeTarget = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val usedTarget = remember(state.targetLanguageCodeUsed, activeLanguage.code) {
        getTargetLanguage(state.targetLanguageCodeUsed.ifBlank { activeLanguage.code })
    }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onImportUri(uri) }
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onImportUri(uri) }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(state.hasDocument) {
        if (state.hasDocument) runCatching { focusRequester.requestFocus() }
    }

    val allSegments = remember(state.parts) { state.allSegments }
    val virtualPages = remember(allSegments, preferences.fontSizeSp, state.contentDisplay) {
        buildStableReaderPages(
            segments = allSegments,
            fontSizeSp = preferences.clampedFontSizeSp(),
            display = state.contentDisplay,
        )
    }
    val totalPages = virtualPages.size.coerceAtLeast(1)
    val safePageIndex = state.currentPageIndex.coerceIn(0, (virtualPages.size - 1).coerceAtLeast(0))
    val activePageOfLine = remember(virtualPages, state.activeLineIndex) {
        virtualPages.indexOfFirst { page ->
            page.any { it.globalIndex == state.activeLineIndex }
        }.takeIf { it >= 0 } ?: 0
    }

    val pagerState = rememberPagerState(
        initialPage = safePageIndex,
        pageCount = { totalPages },
    )

    // Keep HorizontalPager synced when state.currentPageIndex changes programmatically (e.g., TTS auto-follow).
    LaunchedEffect(activePageOfLine, preferences.viewMode, virtualPages.size) {
        if (preferences.viewMode == ReaderViewMode.PAGED && virtualPages.isNotEmpty()) {
            val target = activePageOfLine.coerceIn(0, totalPages - 1)
            if (target != pagerState.currentPage) {
                pagerState.animateScrollToPage(target)
            }
            if (target != state.currentPageIndex) {
                onSetPageIndex(target)
            }
        }
    }
    // Sync user horizontal swipe back into ReaderController state.
    LaunchedEffect(pagerState.currentPage, preferences.viewMode) {
        if (preferences.viewMode == ReaderViewMode.PAGED && pagerState.currentPage != state.currentPageIndex) {
            onSetPageIndex(pagerState.currentPage)
        }
    }

    val continuousListState = rememberLazyListState()
    LaunchedEffect(state.activeLineIndex, preferences.viewMode) {
        if (preferences.viewMode == ReaderViewMode.CONTINUOUS && allSegments.isNotEmpty()) {
            val targetIdx = allSegments.indexOfFirst { it.globalIndex == state.activeLineIndex }
            if (targetIdx >= 0) {
                continuousListState.animateScrollToItem(targetIdx)
            }
        }
    }

    // Tap-to-toggle controls ONLY in fullscreen mode.
    val stageFullscreenTapModifier = if (state.isFullscreen) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggleFullscreenControls,
        )
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.stageBg)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (!state.hasDocument || allSegments.isEmpty()) return@onPreviewKeyEvent false
                if (keyEvent.type == KeyEventType.KeyDown) {
                    when (keyEvent.key) {
                        Key.DirectionRight -> {
                            if (state.sourceKind == ReaderSourceKind.PDF && state.wordStudyExpanded && !state.blockCompleted) {
                                onAdvanceWord()
                            } else {
                                onMoveLine(1)
                            }
                            true
                        }
                        Key.DirectionLeft -> {
                            if (state.sourceKind == ReaderSourceKind.PDF && state.wordStudyExpanded && state.activeWordIndex > 0) {
                                onPreviousWord()
                            } else {
                                onMoveLine(-1)
                            }
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        // Top toolbar (smoothly hidden in pure fullscreen)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                color = palette.pageBg,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = palette.ink,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.hasDocument) state.fileName else "Leitor de PDF e Áudio",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    color = palette.ink,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = if (state.hasDocument) {
                                when (state.sourceKind) {
                                    ReaderSourceKind.PDF ->
                                        "${state.pdfPageCount} pág. · ${usedTarget.flagEmoji} ${usedTarget.name}"
                                    ReaderSourceKind.AUDIO ->
                                        "Áudio local · ${formatDuration(state.audioDurationMs)}"
                                    null -> ""
                                }
                            } else {
                                "Tradução para ${activeTarget.flagEmoji} ${activeTarget.name}"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.hasDocument) {
                            IconButton(
                                onClick = onToggleFullscreen,
                                modifier = Modifier.testTag("reader_fullscreen_toggle"),
                            ) {
                                Icon(
                                    if (state.isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = if (state.isFullscreen) "Sair da tela cheia" else "Entrar em tela cheia",
                                    tint = palette.ink,
                                )
                            }
                            IconButton(
                                onClick = onClearDocument,
                                modifier = Modifier.testTag("reader_close_doc_button"),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Fechar documento e descartar temporário",
                                    tint = palette.ink,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("reader_settings_button"),
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "Configurações de leitura",
                                tint = palette.ink,
                            )
                        }
                    }
                    HorizontalDivider(color = palette.border)
                }
            }
        }

        // Busy / Progress bar with cancel
        AnimatedVisibility(visible = state.isBusy && controlsVisible) {
            Surface(color = palette.activeBg, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            state.progressLabel.ifBlank { "Processando…" },
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.ink, fontWeight = FontWeight.Medium),
                        )
                        val frac = state.progressFraction
                        if (frac != null) {
                            LinearProgressIndicator(
                                progress = { frac.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = ChispaSpark,
                                trackColor = palette.border,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = ChispaSpark,
                                trackColor = palette.border,
                            )
                        }
                    }
                    TextButton(
                        onClick = onCancelTask,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_cancel_button"),
                    ) {
                        Text("Cancelar", color = ChispaSparkDark, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Active language mismatch banner
        AnimatedVisibility(
            visible = controlsVisible &&
                state.hasDocument &&
                state.targetLanguageCodeUsed.isNotBlank() &&
                !state.targetLanguageCodeUsed.equals(activeLanguage.code, ignoreCase = true),
        ) {
            Surface(
                color = if (palette.isDark) Color(0xFF3A2B12) else Color(0xFFFFF4D6),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = if (palette.isDark) Color(0xFFFCD34D) else Color(0xFF92400E),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Este documento usou ${usedTarget.flagEmoji} ${usedTarget.name} como destino. O idioma ativo agora é ${activeTarget.flagEmoji} ${activeTarget.name}.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (palette.isDark) Color(0xFFFEF3C7) else Color(0xFF78350F),
                        ),
                    )
                }
            }
        }

        // Error message banner with explicit Retry button when a translation part failed/truncated
        AnimatedVisibility(visible = controlsVisible && !state.errorMessage.isNullOrBlank()) {
            Surface(
                color = if (palette.isDark) Color(0xFF3B1518) else Color(0xFFFEE2E2),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (palette.isDark) Color(0xFFFECACA) else Color(0xFF991B1B),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (state.translationFailedPartIndex != null && !state.isBusy) {
                        TextButton(
                            onClick = onRetryTranslation,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reader_retry_translation_button"),
                        ) {
                            Text(
                                "Tentar novamente",
                                color = if (palette.isDark) Color(0xFFFECACA) else Color(0xFF991B1B),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Main Body
        if (!state.hasDocument) {
            ReaderEmptyState(
                palette = palette,
                activeTargetLabel = "${activeTarget.flagEmoji} ${activeTarget.name}",
                onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else if (state.sourceKind == ReaderSourceKind.PDF) {
            // Controls header (smoothly hidden in pure fullscreen)
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    if (!state.limitationNotice.isNullOrBlank()) {
                        Surface(
                            color = palette.pageBg,
                            border = BorderStroke(1.dp, palette.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = palette.muted, modifier = Modifier.size(15.dp))
                                Text(
                                    state.limitationNotice,
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                )
                            }
                        }
                    }

                    PdfControlsHeader(
                        state = state,
                        preferences = preferences,
                        palette = palette,
                        usedTargetLabel = "${usedTarget.flagEmoji} ${usedTarget.name}",
                        onSetViewMode = onSetViewMode,
                        onSetContentDisplay = onSetContentDisplay,
                        onSelectSplitCount = onSelectSplitCount,
                        onTranslateNextPart = onTranslateNextPart,
                        onToggleWordStudyExpanded = onToggleWordStudyExpanded,
                    )

                    // Live local eye-tracking status & calibration controls (only shown when active or error)
                    AnimatedVisibility(visible = state.eyeTrackingEnabled || !state.eyeTrackingError.isNullOrBlank()) {
                        val isError = !state.eyeTrackingError.isNullOrBlank() && !state.eyeTrackingEnabled
                        Surface(
                            color = if (isError) {
                                if (palette.isDark) Color(0xFF3B1518) else Color(0xFFFEE2E2)
                            } else {
                                palette.activeBg
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isError) Color(0xFFDC2626).copy(alpha = 0.4f) else palette.activeBorder.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("reader_eye_tracking_status_bar"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = if (isError) Color(0xFFDC2626) else ChispaSpark,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = when {
                                        isError -> state.eyeTrackingError.orEmpty()
                                        state.eyeTrackingStatus == EyeTrackingUiStatus.STARTING -> "Iniciando câmera frontal (local)…"
                                        state.eyeTrackingStatus == EyeTrackingUiStatus.CALIBRATING ->
                                            "Calibrando… olhe reto (${state.eyeTrackingCalibrationCollected}/${state.eyeTrackingCalibrationTotal})"
                                        !state.eyeTrackingFaceDetected -> "Câmera local ativa · rosto não detectado"
                                        !state.eyeTrackingLastGesture.isNullOrBlank() ->
                                            "Calibrado · ${state.eyeTrackingLastGesture}"
                                        preferences.eyeWinkGesturesEnabled -> "Calibrado · piscada dir/esq (sem usar cabeça)"
                                        else -> "Calibrado · nenhum gesto ativo"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isError && !palette.isDark) Color(0xFF991B1B) else palette.ink,
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.eyeTrackingEnabled) {
                                    IconButton(
                                        onClick = { eyeTracker.recalibrate() },
                                        modifier = Modifier.testTag("reader_eye_recalibrate_button"),
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Recalibrar leitura com os olhos",
                                            tint = palette.ink,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    TextButton(
                                        onClick = { requestToggleEyeTracking(false) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reader_eye_stop_button"),
                                    ) {
                                        Text("Desligar", color = ChispaSpark, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    val activeSeg = state.activeSegment
                    if (state.wordStudyExpanded && activeSeg != null) {
                        ReaderWordPracticeCard(
                            segment = activeSeg,
                            state = state,
                            preferences = preferences,
                            palette = palette,
                            fontFamily = readerFont,
                            onSelectWord = onSelectWord,
                            onPreviousWord = onPreviousWord,
                            onAdvanceWord = onAdvanceWord,
                            onTogglePause = onToggleWordStudyPause,
                            onRepeatBlock = onRepeatBlock,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Reader Stage: STRICT horizontal paging (HorizontalPager) vs STRICT vertical scroll (LazyColumn)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(stageFullscreenTapModifier)
                    .padding(
                        horizontal = if (state.isFullscreen && !controlsVisible) 8.dp else 12.dp,
                        vertical = if (state.isFullscreen && !controlsVisible) 10.dp else 6.dp,
                    ),
            ) {
                val pageMaxWidth = if (maxWidth > 620.dp) 580.dp else maxWidth * 0.96f
                if (preferences.viewMode == ReaderViewMode.PAGED) {
                    val pageAlign = if (preferences.pageAlignment == ReaderPageAlignment.LEFT) {
                        Alignment.TopStart
                    } else {
                        Alignment.TopEnd
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("reader_horizontal_pager"),
                    ) { pageIdx ->
                        val pageSegments = virtualPages.getOrNull(pageIdx).orEmpty()
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(stageFullscreenTapModifier),
                        ) {
                            Surface(
                                color = palette.pageBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .widthIn(max = pageMaxWidth)
                                    .fillMaxWidth()
                                    .fillMaxHeight()
                                    .align(pageAlign)
                                    .testTag("reader_paged_surface_$pageIdx"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val pdfPageNum = pageSegments.firstOrNull()?.pageNumber
                                    if (pdfPageNum != null) {
                                        Text(
                                            "Página PDF $pdfPageNum · Folha ${pageIdx + 1}/$totalPages · Horizontal ↔",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                color = palette.muted,
                                            ),
                                        )
                                    }
                                    pageSegments.forEach { seg ->
                                        ReaderLineBlock(
                                            segment = seg,
                                            translation = state.translationForSegment(seg.globalIndex),
                                            display = state.contentDisplay,
                                            isActive = seg.globalIndex == state.activeLineIndex,
                                            isTtsActive = seg.globalIndex == state.ttsActiveSegmentIndex,
                                            fontFamily = readerFont,
                                            fontSizeSp = preferences.clampedFontSizeSp(),
                                            palette = palette,
                                            onClick = { onSelectLine(seg.globalIndex) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Strictly vertical continuous reading mode (no horizontal paging)
                    Surface(
                        color = palette.pageBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .align(Alignment.TopCenter)
                            .testTag("reader_continuous_list"),
                    ) {
                        LazyColumn(
                            state = continuousListState,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(allSegments, key = { _, seg -> seg.globalIndex }) { idx, seg ->
                                val prevPage = allSegments.getOrNull(idx - 1)?.pageNumber
                                if (prevPage != seg.pageNumber) {
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = palette.border,
                                            modifier = Modifier.padding(vertical = 4.dp),
                                        )
                                    }
                                    Text(
                                        "Página ${seg.pageNumber} · Rolagem vertical ↕",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = palette.muted,
                                        ),
                                    )
                                }
                                ReaderLineBlock(
                                    segment = seg,
                                    translation = state.translationForSegment(seg.globalIndex),
                                    display = state.contentDisplay,
                                    isActive = seg.globalIndex == state.activeLineIndex,
                                    isTtsActive = seg.globalIndex == state.ttsActiveSegmentIndex,
                                    fontFamily = readerFont,
                                    fontSizeSp = preferences.clampedFontSizeSp(),
                                    palette = palette,
                                    onClick = { onSelectLine(seg.globalIndex) },
                                )
                            }
                        }
                    }
                }
            }

            // Bottom bar: paged nav + Kokoro sequential TTS (smoothly hidden in pure fullscreen)
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    color = palette.pageBg,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    Column {
                        HorizontalDivider(color = palette.border)
                        if (preferences.viewMode == ReaderViewMode.PAGED) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                                        onSetPageIndex(prev)
                                        virtualPages.getOrNull(prev)?.firstOrNull()?.let { onSelectLine(it.globalIndex) }
                                    },
                                    enabled = pagerState.currentPage > 0,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("reader_prev_page"),
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Anterior", color = palette.ink)
                                }
                                Text(
                                    "Página ${pagerState.currentPage + 1} de $totalPages",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        color = palette.ink,
                                    ),
                                )
                                OutlinedButton(
                                    onClick = {
                                        val next = (pagerState.currentPage + 1).coerceAtMost(totalPages - 1)
                                        coroutineScope.launch { pagerState.animateScrollToPage(next) }
                                        onSetPageIndex(next)
                                        virtualPages.getOrNull(next)?.firstOrNull()?.let { onSelectLine(it.globalIndex) }
                                    },
                                    enabled = pagerState.currentPage < totalPages - 1,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("reader_next_page"),
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Text("Próxima", color = palette.ink)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        AnimatedVisibility(visible = state.ttsPlaying && !state.ttsStatusNotice.isNullOrBlank()) {
                            val autoFollowSuffix = if (!preferences.autoFollowPlayback) " · Rolagem/página automática pausada" else ""
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                    .testTag("reader_tts_status_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = ChispaSpark,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${state.ttsStatusNotice.orEmpty()}$autoFollowSuffix",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        color = palette.muted,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val origPlaying = state.ttsPlaying && state.ttsTarget == ReaderTtsTarget.ORIGINAL
                            val transPlaying = state.ttsPlaying && state.ttsTarget == ReaderTtsTarget.TRANSLATED
                            OutlinedButton(
                                onClick = { onPlayPdfTts(ReaderTtsTarget.ORIGINAL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_tts_original_button"),
                                border = BorderStroke(1.dp, if (origPlaying) ChispaSpark else palette.border),
                            ) {
                                Icon(
                                    if (origPlaying) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = if (origPlaying) ChispaSpark else palette.ink,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (origPlaying) "Parar" else "Ouvir original",
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = { onPlayPdfTts(ReaderTtsTarget.TRANSLATED) },
                                enabled = state.translatedPartCount > 0 || transPlaying,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_tts_translated_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChispaSpark,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(
                                    if (transPlaying) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (transPlaying) "Parar" else "Ouvir tradução",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (state.ttsPlaying) {
                                IconButton(
                                    onClick = onStopPdfTts,
                                    modifier = Modifier.testTag("reader_tts_stop_button"),
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "Parar leitura em áudio", tint = palette.ink)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Local imported audio player (honest — zero simulated transcript)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = palette.pageBg,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = ChispaSpark, modifier = Modifier.size(48.dp))
                        Text(
                            state.fileName,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = readerFont, color = palette.ink),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Transcrição automática indisponível neste app até configurar um serviço STT (ex.: Whisper) com timestamps reais.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        )
                        Slider(
                            value = state.audioPositionMs.toFloat().coerceIn(0f, state.audioDurationMs.coerceAtLeast(1L).toFloat()),
                            onValueChange = { onSeekAudio(it.toLong()) },
                            valueRange = 0f..state.audioDurationMs.coerceAtLeast(1L).toFloat(),
                            enabled = state.audioReady && state.audioDurationMs > 0L,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reader_audio_slider"),
                            colors = SliderDefaults.colors(thumbColor = ChispaSpark, activeTrackColor = ChispaSpark),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(formatDuration(state.audioPositionMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = palette.muted))
                            Text(formatDuration(state.audioDurationMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = palette.muted))
                        }
                        Button(
                            onClick = onToggleAudioPlayback,
                            enabled = state.audioReady,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("reader_audio_play_pause_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Icon(if (state.audioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (state.audioPlaying) "Pausar áudio" else "Reproduzir áudio")
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            preferences = preferences,
            onDismiss = { showSettingsSheet = false },
            onSetViewMode = onSetViewMode,
            onSetPageAlignment = onSetPageAlignment,
            onSetFontChoice = onSetFontChoice,
            onSetFontSizeSp = onSetFontSizeSp,
            onSetBackgroundTheme = onSetBackgroundTheme,
            onSetAutoFollowPlayback = onSetAutoFollowPlayback,
            onSetAutoAdvanceEnabled = onSetAutoAdvanceEnabled,
            onSetWordTimeLimitSec = onSetWordTimeLimitSec,
            eyeTrackingEnabled = state.eyeTrackingEnabled,
            onToggleEyeTracking = requestToggleEyeTracking,
            onSetEyeWinkGesturesEnabled = onSetEyeWinkGesturesEnabled,
            onSetEyeGazeGesturesEnabled = onSetEyeGazeGesturesEnabled,
            onSetEyeGazeSensitivity = onSetEyeGazeSensitivity,
            onSetEyeSmileGesturesEnabled = onSetEyeSmileGesturesEnabled,
            onSetEyeBrowGesturesEnabled = onSetEyeBrowGesturesEnabled,
            onSetEyeCheekLiftEnabled = onSetEyeCheekLiftEnabled,
        )
    }
}

@Composable
private fun ReaderEmptyState(
    palette: ReaderPalette,
    activeTargetLabel: String,
    onPickPdf: () -> Unit,
    onPickAudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.pageBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = ChispaSpark, modifier = Modifier.size(36.dp))
                }
            }
            Text(
                "Importar PDF ou Áudio",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily, color = palette.ink),
            )
            Text(
                "Leia o texto original e a tradução para $activeTargetLabel (idioma de estudo ativo) em modo paginado horizontal ou rolagem vertical contínua.",
                style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted),
            )
            Button(
                onClick = onPickPdf,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("reader_import_pdf_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Importar PDF (até 25 MB)")
            }
            OutlinedButton(
                onClick = onPickAudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("reader_import_audio_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border),
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = null, tint = palette.ink)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Importar Áudio (player local, até 40 MB)", color = palette.ink)
            }
            Surface(
                color = palette.pageBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "• Arquivos são processados temporariamente e descartados ao fechar.\n" +
                        "• PDFs escaneados sem texto extraível não possuem OCR.\n" +
                        "• Áudio importado abre no player local; transcrição automática requer um serviço STT configurado.",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PdfControlsHeader(
    state: ReaderUiState,
    preferences: ReaderPreferences,
    palette: ReaderPalette,
    usedTargetLabel: String,
    onSetViewMode: (ReaderViewMode) -> Unit,
    onSetContentDisplay: (ReaderContentDisplay) -> Unit,
    onSelectSplitCount: (Int) -> Unit,
    onTranslateNextPart: () -> Unit,
    onToggleWordStudyExpanded: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Explicit reading mode + word practice toggle row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isPaged = preferences.viewMode == ReaderViewMode.PAGED
            FilterChip(
                selected = isPaged,
                onClick = { onSetViewMode(ReaderViewMode.PAGED) },
                leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Paginado", maxLines = 1) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reader_quick_mode_paged"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.activeBg,
                    selectedLabelColor = palette.ink,
                ),
            )
            FilterChip(
                selected = !isPaged,
                onClick = { onSetViewMode(ReaderViewMode.CONTINUOUS) },
                leadingIcon = { Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Vertical", maxLines = 1) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reader_quick_mode_continuous"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.activeBg,
                    selectedLabelColor = palette.ink,
                ),
            )
            Spacer(modifier = Modifier.weight(1f))
            FilterChip(
                selected = state.wordStudyExpanded,
                onClick = onToggleWordStudyExpanded,
                label = { Text("Palavras", maxLines = 1) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reader_toggle_word_study"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.activeBg,
                    selectedLabelColor = palette.ink,
                ),
            )
        }

        // Original / Translated / Both chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReaderContentDisplay.entries.forEach { mode ->
                val selected = state.contentDisplay == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSetContentDisplay(mode) },
                    label = { Text(mode.label, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reader_display_${mode.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                    ),
                )
            }
        }

        // Long content splitting & incremental translation control
        if (state.isLongContent || !state.allPartsTranslated) {
            Surface(
                color = palette.pageBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val totalParts = state.parts.size
                    val doneParts = state.translatedPartCount
                    Text(
                        text = when {
                            state.allPartsTranslated -> "Tradução completa ($doneParts de $totalParts)"
                            totalParts > 1 && doneParts == 0 -> "Texto longo — escolha 3 ou 5 partes ($usedTargetLabel)"
                            totalParts > 1 -> "Progresso: Parte $doneParts de $totalParts traduzida"
                            else -> "Pronto para traduzir para $usedTargetLabel"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.ink,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )

                    if (state.isLongContent && state.translatedPartCount == 0 && !state.isBusy) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5).forEach { count ->
                                val selected = state.selectedSplitCount == count
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectSplitCount(count) },
                                    label = { Text("Dividir em $count partes") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("reader_split_$count"),
                                )
                            }
                        }
                    }

                    if (!state.allPartsTranslated && !state.isBusy) {
                        val nextIdx = (state.nextUntranslatedPartIndex ?: 0) + 1
                        val btnLabel = if (state.translatedPartCount == 0) {
                            if (state.parts.size > 1) "Traduzir Parte 1 de ${state.parts.size}" else "Traduzir documento"
                        } else {
                            "Continuar tradução (Parte $nextIdx de ${state.parts.size})"
                        }
                        Button(
                            onClick = onTranslateNextPart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reader_continue_translation_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Text(btnLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderLineBlock(
    segment: ReaderSegment,
    translation: String?,
    display: ReaderContentDisplay,
    isActive: Boolean,
    isTtsActive: Boolean,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    palette: ReaderPalette,
    onClick: () -> Unit,
) {
    val highlight = isActive || isTtsActive
    val bgColor = when {
        isTtsActive -> palette.activeBg
        isActive -> palette.activeBg.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    val border = if (isTtsActive) {
        BorderStroke(2.dp, palette.activeBorder)
    } else if (isActive) {
        BorderStroke(1.dp, palette.activeBorder.copy(alpha = 0.55f))
    } else {
        null
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("reader_line_${segment.globalIndex}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (highlight) 10.dp else 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (isTtsActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("reader_line_speaking_${segment.globalIndex}"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Trecho em leitura",
                        tint = palette.activeBorder,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Falando",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.activeBorder,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            if (display == ReaderContentDisplay.BOTH || display == ReaderContentDisplay.ORIGINAL) {
                Text(
                    text = segment.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.48f).sp,
                        color = palette.ink,
                    ),
                )
            }
            if (display == ReaderContentDisplay.BOTH || display == ReaderContentDisplay.TRANSLATED) {
                Text(
                    text = translation ?: "Aguardando tradução desta parte…",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fontFamily,
                        fontSize = (fontSizeSp * 0.96f).sp,
                        lineHeight = (fontSizeSp * 1.44f).sp,
                        color = if (translation != null) palette.translatedInk else palette.muted,
                        fontWeight = if (display == ReaderContentDisplay.TRANSLATED && translation != null) {
                            FontWeight.Normal
                        } else {
                            FontWeight.Medium
                        },
                    ),
                )
            }
        }
    }
}

private fun buildStableReaderPages(
    segments: List<ReaderSegment>,
    fontSizeSp: Float,
    display: ReaderContentDisplay,
): List<List<ReaderSegment>> {
    if (segments.isEmpty()) return emptyList()
    val maxCharsPerPage = when {
        display == ReaderContentDisplay.BOTH -> (920f * (17f / fontSizeSp)).toInt().coerceIn(320, 1200)
        else -> (1450f * (17f / fontSizeSp)).toInt().coerceIn(500, 1800)
    }
    val pages = mutableListOf<List<ReaderSegment>>()
    var currentPage = mutableListOf<ReaderSegment>()
    var currentChars = 0
    var currentPdfPage = segments.first().pageNumber

    for (seg in segments) {
        val segCost = seg.text.length * (if (display == ReaderContentDisplay.BOTH) 2 else 1)
        val pdfPageChanged = seg.pageNumber != currentPdfPage
        val wouldOverflow = currentPage.isNotEmpty() && (currentChars + segCost > maxCharsPerPage)
        if ((pdfPageChanged || wouldOverflow) && currentPage.isNotEmpty()) {
            pages.add(currentPage)
            currentPage = mutableListOf()
            currentChars = 0
            currentPdfPage = seg.pageNumber
        }
        currentPage.add(seg)
        currentChars += segCost
    }
    if (currentPage.isNotEmpty()) pages.add(currentPage)
    return pages
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun setSystemBarsVisible(context: Context, view: android.view.View, visible: Boolean) {
    runCatching {
        val window = context.findActivity()?.window ?: return
        val controller = WindowCompat.getInsetsController(window, view)
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
