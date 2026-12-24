package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ALL_TARGET_LANGUAGES
import com.example.data.model.ReaderBackgroundTheme
import com.example.data.model.ReaderChromocodeColorStyle
import com.example.data.model.ReaderChromocodeMode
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
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.getTargetLanguage
import com.example.data.model.resolveReaderBlockVisibility
import com.example.data.reader.EyeGestureEvent
import com.example.data.reader.EyeTrackingSnapshot
import com.example.data.reader.EyeTrackingUiStatus
import com.example.data.reader.LocalEyeTracker
import com.example.data.reader.ReaderChromocodeEngine
import com.example.data.reader.ReaderWordEngine
import com.example.data.model.ReaderHistoryItem
import com.example.ui.components.ChromocodeLegendCard
import com.example.ui.components.ChromocodeTitleLine
import com.example.ui.components.ReaderChromocodeParagraphCells
import com.example.ui.components.ReaderEyePreviewPopup
import com.example.ui.components.ReaderHistorySheet
import com.example.ui.components.ReaderInteractiveWordFlow
import com.example.ui.components.ReaderPalette
import com.example.ui.components.ReaderSettingsSheet
import com.example.ui.components.ReaderWordControlsBar
import com.example.ui.components.buildChromocodeAnnotatedText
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
    onSetWordSpacingDp: (Float) -> Unit,
    onResetWordSpacing: () -> Unit,
    onSetChromocodeEnabled: (Boolean) -> Unit,
    onSetShowOriginalWhenChromocodeEnabled: (Boolean) -> Unit,
    onSetChromocodeMode: (ReaderChromocodeMode) -> Unit,
    onSetChromocodeColorStyle: (ReaderChromocodeColorStyle) -> Unit,
    onSetShowOnlyTranslation: (Boolean) -> Unit,
    onSetCharsPerPartLimit: (Int) -> Unit,
    onSetAutoTranslateFirstPartEnabled: (Boolean) -> Unit,
    onSetBackgroundTheme: (ReaderBackgroundTheme) -> Unit,
    onSetAutoFollowPlayback: (Boolean) -> Unit,
    onSetSmoothFollowReadingEnabled: (Boolean) -> Unit,
    onSetLoopBlockAudioEnabled: (Boolean) -> Unit,
    onSetAutoAdvanceEnabled: (Boolean) -> Unit,
    onSetWordTimeLimitSec: (Float) -> Unit,
    onSetEyeTrackingEnabled: (Boolean) -> Unit,
    onToggleEyeCameraPreview: () -> Unit,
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
    onSetControlsCollapsed: (Boolean) -> Unit,
    onRevealControls: () -> Unit,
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
    onOpenHistoryDocument: (String) -> Unit,
    onBackupAllHistory: () -> Unit,
    onBackupDocument: (String) -> Unit,
    onRestoreHistoryFromBackup: () -> Unit,
    onClearTranslationHistory: (String) -> Unit,
    onDeleteHistoryDocument: (String) -> Unit,
    onRefreshCloudAvailability: () -> Unit,
    onDismissBackupStatus: () -> Unit,
    onSelectTranslationLanguage: (String) -> Unit,
    onRetranslateInLanguage: (String) -> Unit,
    onAlignMissingChromocode: () -> Unit,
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

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var noticeDismissed by remember(state.fileName) { mutableStateOf(false) }
    var eyeStatusExpanded by remember { mutableStateOf(false) }
    var translationPanelExpanded by remember(state.fileName) { mutableStateOf(false) }
    var showChromocodeLegend by remember { mutableStateOf(false) }
    val hasEyeError = !state.eyeTrackingError.isNullOrBlank() && !state.eyeTrackingEnabled
    LaunchedEffect(hasEyeError) {
        if (hasEyeError) eyeStatusExpanded = true
    }

    val eyeTracker = remember(context) {
        LocalEyeTracker(
            context = context,
            onStatus = onEyeTrackingSnapshot,
            onGesture = onEyeGesture,
            onPreviewFrame = { frame -> previewBitmap = frame },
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
            previewBitmap = null
            eyeTracker.stop()
        }
    }

    // Toggling the preview NEVER interrupts eye tracking.
    LaunchedEffect(eyeTracker, state.eyeTrackingEnabled, state.eyeCameraPreviewVisible) {
        val showPreview = state.eyeTrackingEnabled && state.eyeCameraPreviewVisible
        eyeTracker.setPreviewEnabled(showPreview)
        if (!showPreview) {
            previewBitmap = null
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

    val controlsVisible = (!state.isFullscreen || state.fullscreenControlsVisible) && !state.controlsCollapsed

    val palette = remember(preferences.backgroundTheme) { readerPaletteFor(preferences.backgroundTheme) }
    val readerFont = remember(preferences.fontChoice) { readerFontFamilyFor(preferences.fontChoice) }
    val activeTarget = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val usedTarget = remember(
        state.targetLanguageCodeUsed,
        preferences.preferredTranslationLanguageCode,
        activeLanguage.code,
    ) {
        val code = state.targetLanguageCodeUsed
            .ifBlank { preferences.preferredTranslationLanguageCode.orEmpty() }
            .ifBlank { activeLanguage.code }
        getTargetLanguage(code)
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showLanguagePickerDialog by remember { mutableStateOf(false) }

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
    val virtualPages = remember(
        allSegments,
        preferences.fontSizeSp,
        state.contentDisplay,
        preferences.chromocodeEnabled,
        preferences.showOriginalWhenChromocodeEnabled,
    ) {
        buildStableReaderPages(
            segments = allSegments,
            fontSizeSp = preferences.clampedFontSizeSp(),
            display = state.contentDisplay,
            chromocodeEnabled = preferences.chromocodeEnabled,
            showOriginalWhenChromocodeEnabled = preferences.showOriginalWhenChromocodeEnabled,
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
    LaunchedEffect(state.activeLineIndex, preferences.viewMode, preferences.smoothFollowReadingEnabled) {
        if (preferences.viewMode == ReaderViewMode.CONTINUOUS && allSegments.isNotEmpty()) {
            val targetIdx = allSegments.indexOfFirst { it.globalIndex == state.activeLineIndex }
            if (targetIdx >= 0) {
                val layoutInfo = continuousListState.layoutInfo
                val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
                if (visibleItem == null) {
                    continuousListState.animateScrollToItem(targetIdx)
                } else {
                    val deltaPx = ReaderWordEngine.computeContinuousScrollDeltaPx(
                        itemTopPx = visibleItem.offset,
                        itemHeightPx = visibleItem.size,
                        viewportStartPx = layoutInfo.viewportStartOffset,
                        viewportEndPx = layoutInfo.viewportEndOffset,
                        smoothFollowEnabled = preferences.smoothFollowReadingEnabled,
                    )
                    if (deltaPx != 0f) {
                        val durationMs = if (preferences.smoothFollowReadingEnabled) 380 else 240
                        continuousListState.animateScrollBy(
                            value = deltaPx,
                            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
                        )
                    }
                }
            }
        }
    }

    // Double-tap reveals controls when collapsed or expanded/fullscreen WITHOUT consuming drags,
    // single paragraph taps, or pinch-to-zoom gestures.
    val doubleTapToRevealEnabled = state.hasDocument && (!controlsVisible || state.isFullscreen)
    val latestOnRevealControls by rememberUpdatedState(onRevealControls)
    val stageDoubleTapModifier = Modifier.nonConsumingDoubleTap(
        enabled = doubleTapToRevealEnabled,
        onDoubleTap = { latestOnRevealControls() },
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight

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
                            val firstSeg = if (state.sourceKind == ReaderSourceKind.PDF) {
                                allSegments.firstOrNull()
                            } else {
                                null
                            }
                            val titleTranslation = remember(firstSeg?.globalIndex, state.parts) {
                                firstSeg?.let { state.translationForSegment(it.globalIndex) }
                            }
                            val titleAlignment = remember(firstSeg?.globalIndex, state.parts) {
                                firstSeg?.let { state.wordAlignmentForSegment(it.globalIndex) }
                            }
                            val titleVisibility = resolveReaderBlockVisibility(
                                display = state.contentDisplay,
                                chromocodeEnabled = preferences.chromocodeEnabled,
                                showOriginalWhenChromocodeEnabled = preferences.showOriginalWhenChromocodeEnabled,
                            )
                            val titleHasValidChromocode = remember(
                                firstSeg?.text,
                                titleTranslation,
                                titleAlignment,
                                preferences.chromocodeEnabled,
                            ) {
                                if (!preferences.chromocodeEnabled || firstSeg == null || titleTranslation == null) {
                                    false
                                } else {
                                    ReaderChromocodeEngine.isValidAlignment(
                                        titleAlignment,
                                        ReaderWordEngine.splitIntoWords(firstSeg.text).size,
                                        ReaderWordEngine.splitIntoWords(titleTranslation).size,
                                    )
                                }
                            }
                            val isShortTitleSegment = firstSeg != null && firstSeg.text.length <= 120
                            if (
                                state.hasDocument &&
                                state.sourceKind == ReaderSourceKind.PDF &&
                                isShortTitleSegment &&
                                firstSeg != null &&
                                titleTranslation != null &&
                                titleAlignment != null &&
                                titleHasValidChromocode &&
                                titleVisibility.showOriginal
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    ChromocodeTitleLine(
                                        sourceText = firstSeg.text,
                                        translatedText = titleTranslation,
                                        alignment = titleAlignment,
                                        mode = preferences.chromocodeMode,
                                        colorStyle = preferences.chromocodeColorStyle,
                                        fontFamily = DisplayFontFamily,
                                        fontSizeSp = 16f,
                                        palette = palette,
                                    )
                                }
                            } else {
                                val toolbarTitle = when {
                                    !state.hasDocument -> "Leitor de PDF e Áudio"
                                    state.sourceKind == ReaderSourceKind.PDF &&
                                        isShortTitleSegment &&
                                        titleVisibility.showTranslated &&
                                        !titleVisibility.showOriginal &&
                                        !titleTranslation.isNullOrBlank() -> titleTranslation
                                    else -> state.fileName
                                }
                                Text(
                                    text = toolbarTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        color = palette.ink,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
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
                                onClick = { onSetControlsCollapsed(true) },
                                modifier = Modifier.testTag("reader_collapse_controls_button"),
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Recolher controles",
                                    tint = palette.ink,
                                )
                            }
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
                            onClick = {
                                onRefreshCloudAvailability()
                                showHistorySheet = true
                            },
                            modifier = Modifier.testTag("reader_history_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = "Histórico de PDFs e backup",
                                    tint = palette.ink,
                                )
                                if (state.historyItems.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .background(ChispaSpark, CircleShape),
                                    )
                                }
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
                historyItems = state.historyItems,
                onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                onOpenHistoryItem = onOpenHistoryDocument,
                onOpenHistorySheet = {
                    onRefreshCloudAvailability()
                    showHistorySheet = true
                },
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
                    if (!state.limitationNotice.isNullOrBlank() && !noticeDismissed) {
                        Surface(
                            color = palette.pageBg,
                            border = BorderStroke(1.dp, palette.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    state.limitationNotice,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.muted,
                                        fontSize = 10.sp,
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = { noticeDismissed = true },
                                    modifier = Modifier.testTag("reader_dismiss_notice_button"),
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Ocultar aviso",
                                        tint = palette.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    PdfControlsHeader(
                        state = state,
                        preferences = preferences,
                        palette = palette,
                        usedTargetLabel = "${usedTarget.flagEmoji} ${usedTarget.name}",
                        activeLanguageCode = activeLanguage.code,
                        eyeStatusExpanded = eyeStatusExpanded,
                        onToggleEyeStatus = { eyeStatusExpanded = !eyeStatusExpanded },
                        translationPanelExpanded = translationPanelExpanded,
                        onToggleTranslationPanel = { translationPanelExpanded = !translationPanelExpanded },
                        showChromocodeLegend = showChromocodeLegend,
                        onToggleChromocodeLegend = { showChromocodeLegend = !showChromocodeLegend },
                        onSetViewMode = onSetViewMode,
                        onSetContentDisplay = onSetContentDisplay,
                        onSelectSplitCount = onSelectSplitCount,
                        onTranslateNextPart = onTranslateNextPart,
                        onToggleWordStudyExpanded = onToggleWordStudyExpanded,
                        onSetChromocodeEnabled = onSetChromocodeEnabled,
                        onSetSmoothFollowReadingEnabled = onSetSmoothFollowReadingEnabled,
                        onSetLoopBlockAudioEnabled = onSetLoopBlockAudioEnabled,
                        onOpenSettings = { showSettingsSheet = true },
                        onOpenHistory = {
                            onRefreshCloudAvailability()
                            showHistorySheet = true
                        },
                        onBackupActiveDocument = {
                            state.activeDocumentKey?.let(onBackupDocument)
                        },
                        onOpenLanguagePicker = { showLanguagePickerDialog = true },
                        onRetranslateInLanguage = onRetranslateInLanguage,
                        onAlignMissingChromocode = onAlignMissingChromocode,
                    )

                    val hasMissingChromocodeAlignment = remember(state.parts, preferences.chromocodeEnabled) {
                        preferences.chromocodeEnabled && state.parts.any { part ->
                            if (!part.isTranslated) return@any false
                            val translations = part.translatedSegments ?: return@any true
                            val alignments = part.translatedWordAlignments ?: return@any true
                            if (alignments.size != part.segments.size) return@any true
                            part.segments.indices.any { idx ->
                                val tr = translations.getOrNull(idx) ?: return@any true
                                val al = alignments.getOrNull(idx)
                                !ReaderChromocodeEngine.isValidAlignment(
                                    al,
                                    ReaderWordEngine.splitIntoWords(part.segments[idx].text).size,
                                    ReaderWordEngine.splitIntoWords(tr).size,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = hasMissingChromocodeAlignment && state.translatedPartCount > 0 && !state.isBusy) {
                        Surface(
                            color = if (palette.isDark) Color(0xFF1A2230) else Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("reader_chromocode_align_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Default.Palette,
                                    contentDescription = null,
                                    tint = ChispaSpark,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    "Trechos sem alinhamento do Cromocode.",
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.ink),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = onAlignMissingChromocode,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 36.dp)
                                        .testTag("reader_chromocode_align_now_button"),
                                ) {
                                    Text("Alinhar", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = preferences.chromocodeEnabled && showChromocodeLegend) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            ChromocodeLegendCard(
                                mode = preferences.chromocodeMode,
                                palette = palette,
                            )
                        }
                    }

                    // Compact live local eye-tracking status bar (collapsed behind eye icon unless expanded or error).
                    val showEyeBar = (state.eyeTrackingEnabled || !state.eyeTrackingError.isNullOrBlank()) &&
                        (eyeStatusExpanded || hasEyeError)
                    AnimatedVisibility(visible = showEyeBar) {
                        val isError = hasEyeError
                        Surface(
                            color = if (isError) {
                                if (palette.isDark) Color(0xFF3B1518) else Color(0xFFFEE2E2)
                            } else {
                                palette.activeBg
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isError) Color(0xFFDC2626).copy(alpha = 0.4f) else palette.activeBorder.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("reader_eye_tracking_status_bar"),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 0.dp, bottom = 0.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = if (isError) Color(0xFFDC2626) else ChispaSpark,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = when {
                                        isError -> state.eyeTrackingError.orEmpty()
                                        state.eyeTrackingStatus == EyeTrackingUiStatus.STARTING -> "Iniciando câmera local…"
                                        state.eyeTrackingStatus == EyeTrackingUiStatus.CALIBRATING ->
                                            "Calibrando (${state.eyeTrackingCalibrationCollected}/${state.eyeTrackingCalibrationTotal})"
                                        !state.eyeTrackingFaceDetected -> "Sem rosto detectado"
                                        !state.eyeTrackingLastGesture.isNullOrBlank() ->
                                            "Ativo · ${state.eyeTrackingLastGesture}"
                                        preferences.eyeGazeGesturesEnabled -> "Ativo · olhar / piscada"
                                        preferences.eyeWinkGesturesEnabled -> "Ativo · piscada dir/esq"
                                        else -> "Ativo · sem gesto ligado"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isError && !palette.isDark) Color(0xFF991B1B) else palette.ink,
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.eyeTrackingEnabled) {
                                    IconButton(
                                        onClick = onToggleEyeCameraPreview,
                                        modifier = Modifier.testTag("reader_eye_preview_toggle"),
                                    ) {
                                        Icon(
                                            if (state.eyeCameraPreviewVisible) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                            contentDescription = if (state.eyeCameraPreviewVisible) {
                                                "Ocultar prévia da câmera"
                                            } else {
                                                "Mostrar prévia da câmera"
                                            },
                                            tint = if (state.eyeCameraPreviewVisible) ChispaSpark else palette.ink,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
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
                                    IconButton(
                                        onClick = { requestToggleEyeTracking(false) },
                                        modifier = Modifier.testTag("reader_eye_stop_button"),
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Desligar leitura com os olhos",
                                            tint = ChispaSpark,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val activeSeg = state.activeSegment
                    if (state.wordStudyExpanded && activeSeg != null) {
                        ReaderWordControlsBar(
                            segment = activeSeg,
                            state = state,
                            preferences = preferences,
                            palette = palette,
                            onPreviousWord = onPreviousWord,
                            onAdvanceWord = onAdvanceWord,
                            onTogglePause = onToggleWordStudyPause,
                            onRepeatBlock = onRepeatBlock,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Reader Stage: STRICT horizontal paging (HorizontalPager) vs STRICT vertical scroll (LazyColumn).
            // Eye-tracking uses the EXACT same paging/scrolling structure as normal reading mode.
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(stageDoubleTapModifier)
                    .padding(
                        horizontal = if (!controlsVisible) 8.dp else 12.dp,
                        vertical = if (!controlsVisible) 8.dp else 4.dp,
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
                        Box(modifier = Modifier.fillMaxSize()) {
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
                                            wordAlignment = state.wordAlignmentForSegment(seg.globalIndex),
                                            display = state.contentDisplay,
                                            isActive = seg.globalIndex == state.activeLineIndex,
                                            isTtsActive = seg.globalIndex == state.ttsActiveSegmentIndex,
                                            wordStudyEnabled = state.wordStudyExpanded,
                                            readerState = state,
                                            preferences = preferences,
                                            fontFamily = readerFont,
                                            fontSizeSp = preferences.clampedFontSizeSp(),
                                            wordSpacingDp = preferences.clampedWordSpacingDp(),
                                            palette = palette,
                                            onSelectWord = onSelectWord,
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
                                    wordAlignment = state.wordAlignmentForSegment(seg.globalIndex),
                                    display = state.contentDisplay,
                                    isActive = seg.globalIndex == state.activeLineIndex,
                                    isTtsActive = seg.globalIndex == state.ttsActiveSegmentIndex,
                                    wordStudyEnabled = state.wordStudyExpanded,
                                    readerState = state,
                                    preferences = preferences,
                                    fontFamily = readerFont,
                                    fontSizeSp = preferences.clampedFontSizeSp(),
                                    wordSpacingDp = preferences.clampedWordSpacingDp(),
                                    palette = palette,
                                    onSelectWord = onSelectWord,
                                    onClick = { onSelectLine(seg.globalIndex) },
                                )
                            }
                        }
                    }
                }

                // Clear, discreet pill row for fullscreen / collapsed controls (keeps eye-tracking & Chromocode accessible).
                if (!controlsVisible) {
                    val eyeDotColor = when {
                        hasEyeError -> Color(0xFFEF4444)
                        state.eyeTrackingStatus == EyeTrackingUiStatus.ACTIVE && state.eyeTrackingFaceDetected -> Color(0xFF22C55E)
                        state.eyeTrackingStatus == EyeTrackingUiStatus.CALIBRATING -> Color(0xFFF59E0B)
                        else -> Color(0xFF94A3B8)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.eyeTrackingEnabled || hasEyeError) {
                            Surface(
                                onClick = {
                                    if (hasEyeError) {
                                        onRevealControls()
                                    } else {
                                        onToggleEyeCameraPreview()
                                    }
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = palette.pageBg.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, eyeDotColor.copy(alpha = 0.65f)),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_fullscreen_eye_status_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(eyeDotColor, CircleShape),
                                    )
                                    Icon(
                                        Icons.Default.Visibility,
                                        contentDescription = if (hasEyeError) {
                                            "Ver erro da leitura com os olhos"
                                        } else if (state.eyeCameraPreviewVisible) {
                                            "Ocultar prévia da câmera"
                                        } else {
                                            "Mostrar prévia da câmera"
                                        },
                                        tint = eyeDotColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { onSetChromocodeEnabled(!preferences.chromocodeEnabled) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (preferences.chromocodeEnabled) palette.activeBg else palette.pageBg.copy(alpha = 0.94f),
                            border = BorderStroke(
                                1.dp,
                                if (preferences.chromocodeEnabled) palette.activeBorder else palette.border,
                            ),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reader_fullscreen_chromocode_toggle"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Default.Palette,
                                    contentDescription = if (preferences.chromocodeEnabled) {
                                        "Desativar Cromocode"
                                    } else {
                                        "Ativar Cromocode"
                                    },
                                    tint = if (preferences.chromocodeEnabled) ChispaSpark else palette.muted,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    "Cromo",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.ink,
                                        fontWeight = if (preferences.chromocodeEnabled) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                            }
                        }
                        Surface(
                            onClick = onRevealControls,
                            shape = RoundedCornerShape(999.dp),
                            color = palette.pageBg.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, palette.border),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reader_show_controls_chip"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = ChispaSpark,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    "Controles",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.ink,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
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
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        HorizontalDivider(color = palette.border)
                        AnimatedVisibility(visible = state.ttsPlaying && !state.ttsStatusNotice.isNullOrBlank()) {
                            val autoFollowSuffix = if (!preferences.autoFollowPlayback) " · Rolagem pausada" else ""
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .testTag("reader_tts_status_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = ChispaSpark,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${state.ttsStatusNotice.orEmpty()}$autoFollowSuffix",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        color = palette.muted,
                                        fontSize = 10.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Compact single bottom row saving ~50dp of vertical reading space.
                        val origPlaying = state.ttsPlaying && state.ttsTarget == ReaderTtsTarget.ORIGINAL
                        val transPlaying = state.ttsPlaying && state.ttsTarget == ReaderTtsTarget.TRANSLATED
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (preferences.viewMode == ReaderViewMode.PAGED) {
                                IconButton(
                                    onClick = {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                                        onSetPageIndex(prev)
                                        virtualPages.getOrNull(prev)?.firstOrNull()?.let { onSelectLine(it.globalIndex) }
                                    },
                                    enabled = pagerState.currentPage > 0,
                                    modifier = Modifier.testTag("reader_prev_page"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Página anterior",
                                        tint = if (pagerState.currentPage > 0) palette.ink else palette.muted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    "${pagerState.currentPage + 1}/$totalPages",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        color = palette.ink,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                )
                                IconButton(
                                    onClick = {
                                        val next = (pagerState.currentPage + 1).coerceAtMost(totalPages - 1)
                                        coroutineScope.launch { pagerState.animateScrollToPage(next) }
                                        onSetPageIndex(next)
                                        virtualPages.getOrNull(next)?.firstOrNull()?.let { onSelectLine(it.globalIndex) }
                                    },
                                    enabled = pagerState.currentPage < totalPages - 1,
                                    modifier = Modifier.testTag("reader_next_page"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Próxima página",
                                        tint = if (pagerState.currentPage < totalPages - 1) palette.ink else palette.muted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onPlayPdfTts(ReaderTtsTarget.ORIGINAL) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .testTag("reader_tts_original_button"),
                                border = BorderStroke(1.dp, if (origPlaying) ChispaSpark else palette.border),
                            ) {
                                Icon(
                                    when {
                                        origPlaying -> Icons.Default.Stop
                                        preferences.loopBlockAudioEnabled -> Icons.Default.Repeat
                                        else -> Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = null,
                                    tint = if (origPlaying) ChispaSpark else palette.ink,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (origPlaying) "Parar" else "Original",
                                    color = palette.ink,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = { onPlayPdfTts(ReaderTtsTarget.TRANSLATED) },
                                enabled = state.translatedPartCount > 0 || transPlaying,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .testTag("reader_tts_translated_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChispaSpark,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(
                                    when {
                                        transPlaying -> Icons.Default.Stop
                                        preferences.loopBlockAudioEnabled -> Icons.Default.Repeat
                                        else -> Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (transPlaying) "Parar" else "Tradução",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (state.ttsPlaying) {
                                IconButton(
                                    onClick = onStopPdfTts,
                                    modifier = Modifier.testTag("reader_tts_stop_button"),
                                ) {
                                    Icon(
                                        Icons.Default.Stop,
                                        contentDescription = "Parar leitura em áudio",
                                        tint = palette.ink,
                                        modifier = Modifier.size(18.dp),
                                    )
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

        // Full-screen repositionable local-only front-camera preview popup (can be dragged anywhere).
        if (state.hasDocument &&
            state.sourceKind == ReaderSourceKind.PDF &&
            state.eyeTrackingEnabled &&
            state.eyeCameraPreviewVisible
        ) {
            ReaderEyePreviewPopup(
                bitmap = previewBitmap,
                status = state.eyeTrackingStatus,
                faceDetected = state.eyeTrackingFaceDetected,
                containerWidth = screenWidth,
                containerHeight = screenHeight,
                palette = palette,
                onHidePreview = onToggleEyeCameraPreview,
            )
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
            onSetWordSpacingDp = onSetWordSpacingDp,
            onResetWordSpacing = onResetWordSpacing,
            onSetChromocodeEnabled = onSetChromocodeEnabled,
            onSetShowOriginalWhenChromocodeEnabled = onSetShowOriginalWhenChromocodeEnabled,
            onSetChromocodeMode = onSetChromocodeMode,
            onSetChromocodeColorStyle = onSetChromocodeColorStyle,
            onSetShowOnlyTranslation = onSetShowOnlyTranslation,
            onSetCharsPerPartLimit = onSetCharsPerPartLimit,
            onSetAutoTranslateFirstPartEnabled = onSetAutoTranslateFirstPartEnabled,
            onSetBackgroundTheme = onSetBackgroundTheme,
            onSetAutoFollowPlayback = onSetAutoFollowPlayback,
            onSetSmoothFollowReadingEnabled = onSetSmoothFollowReadingEnabled,
            onSetLoopBlockAudioEnabled = onSetLoopBlockAudioEnabled,
            onSetAutoAdvanceEnabled = onSetAutoAdvanceEnabled,
            onSetWordTimeLimitSec = onSetWordTimeLimitSec,
            eyeTrackingEnabled = state.eyeTrackingEnabled,
            eyeCameraPreviewVisible = state.eyeCameraPreviewVisible,
            onToggleEyeTracking = requestToggleEyeTracking,
            onToggleEyeCameraPreview = { onToggleEyeCameraPreview() },
            onSetEyeWinkGesturesEnabled = onSetEyeWinkGesturesEnabled,
            onSetEyeGazeGesturesEnabled = onSetEyeGazeGesturesEnabled,
            onSetEyeGazeSensitivity = onSetEyeGazeSensitivity,
            onSetEyeSmileGesturesEnabled = onSetEyeSmileGesturesEnabled,
            onSetEyeBrowGesturesEnabled = onSetEyeBrowGesturesEnabled,
            onSetEyeCheekLiftEnabled = onSetEyeCheekLiftEnabled,
        )
    }

    if (showHistorySheet) {
        ReaderHistorySheet(
            items = state.historyItems,
            activeDocumentKey = state.activeDocumentKey,
            palette = palette,
            isBackingUp = state.isBackingUp,
            isRestoringBackup = state.isRestoringBackup,
            isCloudAvailable = state.isCloudAvailable,
            statusMessage = state.backupStatusMessage,
            statusIsError = state.backupStatusIsError,
            onDismiss = { showHistorySheet = false },
            onOpenDocument = onOpenHistoryDocument,
            onBackupAll = onBackupAllHistory,
            onBackupDocument = onBackupDocument,
            onRestoreFromBackup = onRestoreHistoryFromBackup,
            onClearTranslations = onClearTranslationHistory,
            onDeleteDocument = onDeleteHistoryDocument,
            onDismissStatus = onDismissBackupStatus,
        )
    }

    if (showLanguagePickerDialog) {
        val currentLanguageCode = state.pendingRetranslateLanguageCode
            ?: state.targetLanguageCodeUsed
                .ifBlank { preferences.preferredTranslationLanguageCode.orEmpty() }
                .ifBlank { activeLanguage.code }
        ReaderTranslationLanguageDialog(
            selectedCode = currentLanguageCode,
            palette = palette,
            onSelect = { code ->
                showLanguagePickerDialog = false
                onSelectTranslationLanguage(code)
            },
            onDismiss = { showLanguagePickerDialog = false },
        )
    }
}

@Composable
private fun ReaderEmptyState(
    palette: ReaderPalette,
    activeTargetLabel: String,
    historyItems: List<ReaderHistoryItem>,
    onPickPdf: () -> Unit,
    onPickAudio: () -> Unit,
    onOpenHistoryItem: (String) -> Unit,
    onOpenHistorySheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_empty_recent_history_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = ChispaSpark,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (historyItems.isEmpty()) {
                                    "Últimos arquivos"
                                } else {
                                    "Últimos arquivos (${historyItems.size})"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = palette.ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                        TextButton(
                            onClick = onOpenHistorySheet,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reader_open_history_empty_button"),
                        ) {
                            Text(
                                text = if (historyItems.isEmpty()) "Backup / Restaurar" else "Ver todos / Backup",
                                color = ChispaSparkDark,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (historyItems.isEmpty()) {
                        Text(
                            text = "Nenhum arquivo salvo ainda. Ao enviar um PDF, ele aparece aqui para você reabrir ou restaurar da nuvem.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    } else {
                        historyItems.take(5).forEach { item ->
                            val lang = getTargetLanguage(item.targetLanguageCode.ifBlank { "en-GB" })
                            val progress = if (item.totalPartCount > 0) {
                                (item.translatedPartCount.toFloat() / item.totalPartCount.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            Surface(
                                color = palette.stageBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable { onOpenHistoryItem(item.documentKey) }
                                    .testTag("reader_recent_pdf_${item.documentKey}"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.PictureAsPdf,
                                            contentDescription = null,
                                            tint = ChispaSpark,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.fileName,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = palette.ink,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${item.pdfPageCount} pág. · ${item.translatedPartCount}/${item.totalPartCount} partes · ${lang.flagEmoji} ${lang.name}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (item.isBackedUp) {
                                            Icon(
                                                Icons.Default.CloudDone,
                                                contentDescription = "Backup salvo",
                                                tint = Color(0xFF15803D),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Abrir ${item.fileName}",
                                            tint = palette.muted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = ChispaSpark,
                                        trackColor = palette.border,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Surface(
                color = palette.pageBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "• PDFs e traduções ficam salvos automaticamente no histórico local.\n" +
                        "• Use o botão Backup no histórico para salvar na sua conta Supabase.\n" +
                        "• PDFs escaneados sem texto extraível não possuem OCR.\n" +
                        "• Áudio importado abre no player local; o arquivo temporário é descartado ao fechar.",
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
    activeLanguageCode: String,
    eyeStatusExpanded: Boolean,
    onToggleEyeStatus: () -> Unit,
    translationPanelExpanded: Boolean,
    onToggleTranslationPanel: () -> Unit,
    showChromocodeLegend: Boolean,
    onToggleChromocodeLegend: () -> Unit,
    onSetViewMode: (ReaderViewMode) -> Unit,
    onSetContentDisplay: (ReaderContentDisplay) -> Unit,
    onSelectSplitCount: (Int) -> Unit,
    onTranslateNextPart: () -> Unit,
    onToggleWordStudyExpanded: () -> Unit,
    onSetChromocodeEnabled: (Boolean) -> Unit,
    onSetSmoothFollowReadingEnabled: (Boolean) -> Unit,
    onSetLoopBlockAudioEnabled: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onBackupActiveDocument: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onRetranslateInLanguage: (String) -> Unit,
    onAlignMissingChromocode: () -> Unit,
) {
    val showTranslationControl = state.hasDocument && state.sourceKind == ReaderSourceKind.PDF
    val showEyeStatusIcon = state.eyeTrackingEnabled || !state.eyeTrackingError.isNullOrBlank()
    val isEyeError = !state.eyeTrackingError.isNullOrBlank() && !state.eyeTrackingEnabled
    val eyeDotColor = when {
        isEyeError -> Color(0xFFEF4444)
        state.eyeTrackingStatus == EyeTrackingUiStatus.ACTIVE && state.eyeTrackingFaceDetected -> Color(0xFF22C55E)
        state.eyeTrackingStatus == EyeTrackingUiStatus.CALIBRATING -> Color(0xFFF59E0B)
        else -> Color(0xFF94A3B8)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Single compact row: scrollable reading chips on the left + pinned eye status icon on the right.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val isPaged = preferences.viewMode == ReaderViewMode.PAGED
                FilterChip(
                    selected = isPaged,
                    onClick = { onSetViewMode(ReaderViewMode.PAGED) },
                    leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Paginado", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("reader_quick_mode_paged"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                    ),
                )
                FilterChip(
                    selected = !isPaged,
                    onClick = { onSetViewMode(ReaderViewMode.CONTINUOUS) },
                    leadingIcon = { Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Vertical", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("reader_quick_mode_continuous"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                    ),
                )
                FilterChip(
                    selected = state.wordStudyExpanded,
                    onClick = onToggleWordStudyExpanded,
                    label = { Text("Palavras", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("reader_toggle_word_study"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                    ),
                )
                FilterChip(
                    selected = preferences.chromocodeEnabled,
                    onClick = { onSetChromocodeEnabled(!preferences.chromocodeEnabled) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text("Cromocode", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("reader_quick_chromocode_toggle"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                        selectedLeadingIconColor = ChispaSpark,
                    ),
                )
                if (preferences.chromocodeEnabled) {
                    FilterChip(
                        selected = showChromocodeLegend,
                        onClick = onToggleChromocodeLegend,
                        label = { Text("Chave", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .testTag("reader_quick_chromocode_legend_toggle"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.activeBg,
                            selectedLabelColor = palette.ink,
                        ),
                    )
                }
                FilterChip(
                    selected = preferences.smoothFollowReadingEnabled,
                    onClick = { onSetSmoothFollowReadingEnabled(!preferences.smoothFollowReadingEnabled) },
                    label = { Text("Suave", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("reader_quick_smooth_follow"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                    ),
                )
                FilterChip(
                    selected = preferences.loopBlockAudioEnabled,
                    onClick = { onSetLoopBlockAudioEnabled(!preferences.loopBlockAudioEnabled) },
                    leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Loop áudio", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("reader_quick_loop_audio"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.activeBg,
                        selectedLabelColor = palette.ink,
                    ),
                )
                if (showTranslationControl) {
                    val totalParts = state.parts.size
                    val doneParts = state.translatedPartCount
                    val chipText = if (totalParts > 1) "Trad. $doneParts/$totalParts" else "Traduzir"
                    FilterChip(
                        selected = translationPanelExpanded,
                        onClick = onToggleTranslationPanel,
                        label = { Text(chipText, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        trailingIcon = {
                            Icon(
                                if (translationPanelExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .testTag("reader_translation_collapse_toggle"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.activeBg,
                            selectedLabelColor = palette.ink,
                        ),
                    )
                }
                ReaderContentDisplay.entries.forEach { mode ->
                    val selected = state.contentDisplay == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSetContentDisplay(mode) },
                        label = { Text(mode.label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .testTag("reader_display_${mode.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.activeBg,
                            selectedLabelColor = palette.ink,
                        ),
                    )
                }
            }

            if (showEyeStatusIcon) {
                IconButton(
                    onClick = onToggleEyeStatus,
                    modifier = Modifier.testTag("reader_eye_status_toggle"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Visibility,
                            contentDescription = if (eyeStatusExpanded) {
                                "Ocultar status de leitura com os olhos"
                            } else {
                                "Mostrar status de leitura com os olhos"
                            },
                            tint = if (eyeStatusExpanded || isEyeError) eyeDotColor else palette.ink,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(7.dp)
                                .background(eyeDotColor, CircleShape),
                        )
                    }
                }
            }
        }

        // Collapsible long content splitting & incremental translation control (minimized by default).
        AnimatedVisibility(visible = showTranslationControl && translationPanelExpanded) {
            Surface(
                color = palette.pageBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val totalParts = state.parts.size
                    val doneParts = state.translatedPartCount
                    val limitChars = preferences.clampedCharsPerPartLimit()
                    val formattedTotal = "%,d".format(state.totalSourceChars).replace(',', '.')
                    val formattedLimit = "%,d".format(limitChars).replace(',', '.')
                    Text(
                        text = when {
                            state.allPartsTranslated -> "Tradução completa ($doneParts de $totalParts)"
                            totalParts > 1 && doneParts == 0 ->
                                "Divisão proporcional: $totalParts partes ($usedTargetLabel)"
                            totalParts > 1 -> "Progresso: Parte $doneParts de $totalParts traduzida"
                            else -> "Pronto para traduzir para $usedTargetLabel"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.ink,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val partLabel = if (totalParts == 1) "1 parte" else "$totalParts partes"
                        Text(
                            text = "$formattedTotal carac. · $partLabel (limite $formattedLimit/parte)",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reader_adjust_part_limit_button"),
                        ) {
                            Text(
                                "Ajustar limite",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ChispaSparkDark,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }

                    val selectedLangCode = state.pendingRetranslateLanguageCode
                        ?: state.targetLanguageCodeUsed
                            .ifBlank { preferences.preferredTranslationLanguageCode.orEmpty() }
                            .ifBlank { activeLanguageCode }
                    val selectedLang = getTargetLanguage(selectedLangCode)
                    val missingAlignment = remember(state.parts, preferences.chromocodeEnabled) {
                        preferences.chromocodeEnabled && state.parts.any { part ->
                            part.isTranslated && (
                                part.translatedWordAlignments == null ||
                                    part.translatedWordAlignments.size != part.segments.size ||
                                    part.translatedWordAlignments.any { it == null }
                                )
                        }
                    }

                    Surface(
                        onClick = onOpenLanguagePicker,
                        color = palette.stageBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reader_panel_language_selector"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Idioma:",
                                style = MaterialTheme.typography.labelMedium.copy(color = palette.muted),
                            )
                            Text(
                                text = selectedLang.flagEmoji,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = selectedLang.name,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = palette.ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = "Selecionar idioma de tradução",
                                tint = palette.muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    val pendingCode = state.pendingRetranslateLanguageCode
                    if (pendingCode != null && state.translatedPartCount > 0 && !state.isBusy) {
                        val pendingLang = getTargetLanguage(pendingCode)
                        OutlinedButton(
                            onClick = { onRetranslateInLanguage(pendingCode) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, ChispaSpark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 48.dp)
                                .testTag("reader_retranslate_new_language_button"),
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                tint = ChispaSpark,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Retraduzir para ${pendingLang.flagEmoji} ${pendingLang.name}",
                                style = MaterialTheme.typography.labelMedium.copy(color = palette.ink),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else if (missingAlignment && state.translatedPartCount > 0 && !state.isBusy) {
                        OutlinedButton(
                            onClick = onAlignMissingChromocode,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 48.dp)
                                .testTag("reader_retranslate_for_chromocode_button"),
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = null,
                                tint = ChispaSpark,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Gerar alinhamento (Cromocode)",
                                style = MaterialTheme.typography.labelMedium.copy(color = palette.ink),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 38.dp)
                                .testTag("reader_continue_translation_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        ) {
                            Text(btnLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (state.activeDocumentKey != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onBackupActiveDocument,
                                enabled = !state.isBackingUp && !state.isRestoringBackup,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_panel_backup_button"),
                            ) {
                                Icon(
                                    Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    tint = ChispaSpark,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (state.isBackingUp) "Salvando…" else "Backup",
                                    color = palette.ink,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            TextButton(
                                onClick = onOpenHistory,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_panel_history_button"),
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    tint = palette.ink,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Histórico (${state.historyItems.size})",
                                    color = palette.ink,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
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
    wordAlignment: ReaderWordAlignment?,
    display: ReaderContentDisplay,
    isActive: Boolean,
    isTtsActive: Boolean,
    wordStudyEnabled: Boolean,
    readerState: ReaderUiState,
    preferences: ReaderPreferences,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    wordSpacingDp: Float,
    palette: ReaderPalette,
    onSelectWord: (Int) -> Unit,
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
    val extraSpaceSp = remember(wordSpacingDp) {
        ReaderWordEngine.computeExtraSpaceSp(wordSpacingDp)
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
            val visibility = resolveReaderBlockVisibility(
                display = display,
                chromocodeEnabled = preferences.chromocodeEnabled,
                showOriginalWhenChromocodeEnabled = preferences.showOriginalWhenChromocodeEnabled,
            )
            val showOriginalBlock = visibility.showOriginal
            val showTranslatedBlock = visibility.showTranslated

            if (showOriginalBlock) {
                val words = if (isActive && wordStudyEnabled) {
                    remember(segment.globalIndex, segment.text) {
                        ReaderWordEngine.splitIntoWords(segment.text)
                    }
                } else {
                    emptyList()
                }
                if (isActive && wordStudyEnabled && words.isNotEmpty()) {
                    val safeWordIdx = readerState.activeWordIndex.coerceIn(0, words.lastIndex)
                    ReaderInteractiveWordFlow(
                        words = words,
                        safeWordIdx = safeWordIdx,
                        state = readerState,
                        preferences = preferences,
                        palette = palette,
                        fontFamily = fontFamily,
                        onSelectWord = onSelectWord,
                        chromocodeTranslation = translation,
                        wordAlignment = wordAlignment,
                        chromocodeMode = preferences.chromocodeMode,
                    )
                } else {
                    val sourceCount = remember(segment.text) {
                        ReaderWordEngine.splitIntoWords(segment.text).size
                    }
                    val targetCount = remember(translation) {
                        translation?.let { ReaderWordEngine.splitIntoWords(it).size } ?: 0
                    }
                    val validAlignment = remember(
                        preferences.chromocodeEnabled,
                        translation,
                        wordAlignment,
                        sourceCount,
                        targetCount,
                    ) {
                        if (!preferences.chromocodeEnabled || translation == null) {
                            null
                        } else {
                            wordAlignment?.takeIf {
                                ReaderChromocodeEngine.isValidAlignment(it, sourceCount, targetCount)
                            }
                        }
                    }
                    val chromocodeNotice = when {
                        !preferences.chromocodeEnabled -> null
                        translation == null -> "Cromocode disponível após traduzir esta parte."
                        validAlignment == null -> "Cromocode indisponível neste trecho (sem alinhamento válido)."
                        else -> null
                    }
                    val dotColor = if (palette.isDark) Color.White else Color.Black

                    val isTitleHeading = segment.globalIndex == 0 && segment.text.length <= 90
                    val blockFontSizeSp = if (isTitleHeading) fontSizeSp + 2f else fontSizeSp
                    val blockFontWeight = if (isTitleHeading) FontWeight.SemiBold else FontWeight.Normal

                    if (
                        validAlignment != null &&
                        translation != null &&
                        preferences.chromocodeColorStyle == ReaderChromocodeColorStyle.COLOR_BACKGROUND
                    ) {
                        val wordGapDp = remember(wordSpacingDp) {
                            ReaderWordEngine.computeWordGapDp(wordSpacingDp)
                        }
                        ReaderChromocodeParagraphCells(
                            sourceText = segment.text,
                            translatedText = translation,
                            alignment = validAlignment,
                            mode = preferences.chromocodeMode,
                            fontFamily = fontFamily,
                            fontSizeSp = blockFontSizeSp,
                            wordGapDp = wordGapDp,
                            palette = palette,
                            fontWeight = blockFontWeight,
                        )
                    } else {
                        val originalAnnotated = remember(
                            segment.text,
                            extraSpaceSp,
                            translation,
                            validAlignment,
                            preferences.chromocodeEnabled,
                            preferences.chromocodeMode,
                            preferences.chromocodeColorStyle,
                            blockFontSizeSp,
                            palette.activeBorder,
                            palette.isDark,
                        ) {
                            if (validAlignment != null && translation != null) {
                                buildChromocodeAnnotatedText(
                                    sourceText = segment.text,
                                    translatedText = translation,
                                    alignment = validAlignment,
                                    mode = preferences.chromocodeMode,
                                    fontSizeSp = blockFontSizeSp,
                                    orderColor = palette.activeBorder,
                                    extraSpaceSp = extraSpaceSp,
                                    dotColor = dotColor,
                                    colorStyle = preferences.chromocodeColorStyle,
                                )
                            } else {
                                buildWordSpacedText(segment.text, extraSpaceSp)
                            }
                        }
                        Text(
                            text = originalAnnotated,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = fontFamily,
                                fontSize = blockFontSizeSp.sp,
                                lineHeight = (blockFontSizeSp * 1.48f).sp,
                                fontWeight = blockFontWeight,
                                color = palette.ink,
                            ),
                        )
                    }
                    if (chromocodeNotice != null) {
                        Text(
                            text = chromocodeNotice,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                            ),
                            modifier = Modifier.testTag("reader_chromocode_unavailable_${segment.globalIndex}"),
                        )
                    }
                }
            }
            if (showTranslatedBlock) {
                val isTitleHeading = segment.globalIndex == 0 && segment.text.length <= 90
                val translatedFontSizeSp = if (isTitleHeading) fontSizeSp + 1.5f else fontSizeSp * 0.96f
                val translatedRaw = translation ?: "Aguardando tradução desta parte…"
                val translatedAnnotated = remember(translatedRaw, extraSpaceSp) {
                    buildWordSpacedText(translatedRaw, extraSpaceSp)
                }
                Text(
                    text = translatedAnnotated,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fontFamily,
                        fontSize = translatedFontSizeSp.sp,
                        lineHeight = (translatedFontSizeSp * 1.44f).sp,
                        color = if (translation != null) palette.translatedInk else palette.muted,
                        fontWeight = when {
                            isTitleHeading && translation != null -> FontWeight.SemiBold
                            showOriginalBlock && translation != null -> FontWeight.Medium
                            else -> FontWeight.Normal
                        },
                    ),
                )
            }
            val blockKey = remember(readerState.fileName, segment.globalIndex, segment.text) {
                ReaderWordEngine.buildBlockKey(readerState.fileName, segment.globalIndex, segment.text)
            }
            val blockStats = readerState.blockStatsMap[blockKey]
            val readDurationMs = blockStats?.lastAttemptMs ?: blockStats?.bestRecordMs
            if (readDurationMs != null && readDurationMs >= 500L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 1.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = ReaderWordEngine.formatParagraphDuration(readDurationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = palette.muted.copy(alpha = 0.78f),
                        ),
                        maxLines = 1,
                        modifier = Modifier.testTag("reader_line_duration_${segment.globalIndex}"),
                    )
                }
            }
        }
    }
}

private fun buildWordSpacedText(text: String, extraSpaceSp: Float) = buildAnnotatedString {
    append(text)
    if (extraSpaceSp > 0f) {
        val style = SpanStyle(letterSpacing = extraSpaceSp.sp)
        text.forEachIndexed { index, ch ->
            if (ch == ' ') {
                addStyle(style, index, index + 1)
            }
        }
    }
}

/**
 * Observes double-taps in the final pointer pass without consuming events, so scrolling,
 * horizontal paging, paragraph clicks, and pinch/zoom gestures continue unaffected.
 */
private fun Modifier.nonConsumingDoubleTap(
    enabled: Boolean,
    onDoubleTap: () -> Unit,
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(Unit) {
        val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
        val touchSlop = viewConfiguration.touchSlop
        val doubleTapSlop = touchSlop * 3f
        var lastTapUpTimeMs = 0L
        var lastTapPos = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val downTime = SystemClock.uptimeMillis()
            val downPos = down.position
            var movedOrMulti = false
            var upPos = downPos
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Final)
                if (event.changes.size > 1) {
                    movedOrMulti = true
                }
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    if (change != null) upPos = change.position
                    break
                }
                if ((change.position - downPos).getDistance() > touchSlop) {
                    movedOrMulti = true
                }
            }
            val upTime = SystemClock.uptimeMillis()
            if (!movedOrMulti && (upTime - downTime) <= doubleTapTimeout) {
                val isSecondTap = lastTapUpTimeMs > 0L &&
                    (upTime - lastTapUpTimeMs) <= doubleTapTimeout &&
                    (upPos - lastTapPos).getDistance() <= doubleTapSlop
                if (isSecondTap) {
                    lastTapUpTimeMs = 0L
                    onDoubleTap()
                } else {
                    lastTapUpTimeMs = upTime
                    lastTapPos = upPos
                }
            } else {
                lastTapUpTimeMs = 0L
            }
        }
    }
}

private fun buildStableReaderPages(
    segments: List<ReaderSegment>,
    fontSizeSp: Float,
    display: ReaderContentDisplay,
    chromocodeEnabled: Boolean = false,
    showOriginalWhenChromocodeEnabled: Boolean = true,
): List<List<ReaderSegment>> {
    if (segments.isEmpty()) return emptyList()
    val visibility = resolveReaderBlockVisibility(
        display = display,
        chromocodeEnabled = chromocodeEnabled,
        showOriginalWhenChromocodeEnabled = showOriginalWhenChromocodeEnabled,
    )
    val showsBothBlocks = visibility.showOriginal && visibility.showTranslated
    val maxCharsPerPage = when {
        showsBothBlocks -> (920f * (17f / fontSizeSp)).toInt().coerceIn(320, 1200)
        else -> (1450f * (17f / fontSizeSp)).toInt().coerceIn(500, 1800)
    }
    val pages = mutableListOf<List<ReaderSegment>>()
    var currentPage = mutableListOf<ReaderSegment>()
    var currentChars = 0
    var currentPdfPage = segments.first().pageNumber

    for (seg in segments) {
        val segCost = seg.text.length * (if (showsBothBlocks) 2 else 1)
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

@Composable
private fun ReaderTranslationLanguageDialog(
    selectedCode: String,
    palette: ReaderPalette,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            ALL_TARGET_LANGUAGES
        } else {
            ALL_TARGET_LANGUAGES.filter {
                it.name.lowercase().contains(q) ||
                    it.nameEn.lowercase().contains(q) ||
                    it.code.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = palette.pageBg,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 28.dp)
                .heightIn(max = 580.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Idioma de tradução",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            color = palette.ink,
                        ),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reader_language_picker_close"),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Fechar seletor de idioma",
                            tint = palette.ink,
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar idioma…", color = palette.muted) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = palette.muted)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("reader_language_search_input"),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.code }) { lang ->
                        val isCurrent = lang.code.equals(selectedCode, ignoreCase = true)
                        Surface(
                            onClick = { onSelect(lang.code) },
                            color = if (isCurrent) palette.activeBg else palette.stageBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isCurrent) 1.5.dp else 1.dp,
                                color = if (isCurrent) palette.activeBorder else palette.border,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("reader_language_option_${lang.code}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = lang.flagEmoji,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = palette.ink,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = lang.nameEn,
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Idioma selecionado",
                                        tint = ChispaSpark,
                                        modifier = Modifier.size(20.dp),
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
