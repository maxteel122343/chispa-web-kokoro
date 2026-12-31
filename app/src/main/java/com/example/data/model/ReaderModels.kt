package com.example.data.model

import kotlinx.serialization.Serializable

enum class ReaderSourceKind {
    PDF,
    AUDIO,
}

@Serializable
enum class ReaderViewMode(val label: String) {
    PAGED("Paginado ↔"),
    CONTINUOUS("Vertical ↕"),
}

@Serializable
enum class ReaderEyeSensitivity(val label: String) {
    HIGH("Alta"),
    BALANCED("Equilibrada"),
    PRECISE("Precisa"),
}

@Serializable
enum class ReaderChromocodeMode(val label: String) {
    CODE_1("Cromocode 1"),
    CODE_2("Cromocode 2"),
    CODE_3("Cromocode 3"),
    CODE_4("Cromocode 4"),
}

@Serializable
enum class ReaderChromocodeColorStyle(val label: String) {
    COLOR_LETTERS("Colorir letras"),
    COLOR_BACKGROUND("Colorir fundo das letras"),
}

@Serializable
enum class ReaderPageAlignment(val label: String) {
    LEFT("Esquerda"),
    RIGHT("Direita"),
}

@Serializable
enum class ReaderFontChoice(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    DISPLAY("Display"),
    MONO("Mono"),
}

@Serializable
enum class ReaderBackgroundTheme(val label: String) {
    PAPER("Papel"),
    SEPIA("Sépia"),
    SLATE("Ardósia"),
    NIGHT("Noite"),
}

@Serializable
enum class ReaderContentDisplay(val label: String) {
    BOTH("Ambos"),
    ORIGINAL("Original"),
    TRANSLATED("Tradução"),
}

data class ReaderBlockVisibility(
    val showOriginal: Boolean,
    val showTranslated: Boolean,
)

/**
 * Single source of truth determining which text blocks are rendered per segment.
 * - `ORIGINAL` always shows strictly the original text (never the translation).
 * - `BOTH` shows original and translation together.
 * - `TRANSLATED` shows strictly the translated text by default; when Chromocode is ON and
 *   its connected toggle [showOriginalWhenChromocodeEnabled] is ON (default), it shows
 *   strictly the coded original text so the page does not force both texts together.
 */
fun resolveReaderBlockVisibility(
    display: ReaderContentDisplay,
    chromocodeEnabled: Boolean,
    showOriginalWhenChromocodeEnabled: Boolean,
): ReaderBlockVisibility = when (display) {
    ReaderContentDisplay.ORIGINAL -> ReaderBlockVisibility(
        showOriginal = true,
        showTranslated = false,
    )
    ReaderContentDisplay.BOTH -> ReaderBlockVisibility(
        showOriginal = true,
        showTranslated = true,
    )
    ReaderContentDisplay.TRANSLATED -> if (chromocodeEnabled && showOriginalWhenChromocodeEnabled) {
        ReaderBlockVisibility(
            showOriginal = true,
            showTranslated = false,
        )
    } else {
        ReaderBlockVisibility(
            showOriginal = false,
            showTranslated = true,
        )
    }
}

enum class ReaderTtsTarget {
    ORIGINAL,
    TRANSLATED,
}

@Serializable
data class ReaderBlockStats(
    val blockKey: String,
    val lastAttemptMs: Long? = null,
    val bestRecordMs: Long? = null,
    val repetitions: Int = 0,
)

@Serializable
data class ReaderPreferences(
    val viewMode: ReaderViewMode = ReaderViewMode.PAGED,
    val pageAlignment: ReaderPageAlignment = ReaderPageAlignment.LEFT,
    val fontChoice: ReaderFontChoice = ReaderFontChoice.SANS,
    val fontSizeSp: Float = 17f,
    /** Gap between words in dp (default 4dp mirrors natural single-space prose). */
    val wordSpacingDp: Float = DEFAULT_WORD_SPACING_DP,
    val backgroundTheme: ReaderBackgroundTheme = ReaderBackgroundTheme.NIGHT,
    /** When ON (default for new installs), shows only the translated text unless overridden by Chromocode original toggle. */
    val showOnlyTranslation: Boolean = true,
    /** Persisted display selection so choosing Original/Ambos/Tradução survives restarts accurately. */
    val contentDisplay: ReaderContentDisplay = ReaderContentDisplay.TRANSLATED,
    /** Audio TTS follow (scroll/page-turn). Completely separate from auto-advance word pacing. */
    val autoFollowPlayback: Boolean = true,
    /** When ON, vertical mode glides gently to follow the reader's gaze instead of snapping blocks to the top. */
    val smoothFollowReadingEnabled: Boolean = false,
    /** When ON, read-aloud repeats only the active block until the reader moves to another block. Defaults ON when Cromocode is active. */
    val loopBlockAudioEnabled: Boolean = false,
    /** Fine-grained speech rate for Reader block audio (0.20x..2.00x in 0.05x steps). */
    val readerSpeechSpeed: Float = DEFAULT_READER_SPEECH_SPEED,
    /** When ON, starts voice playback and advances visual highlight word-by-word proportionally. */
    val followByWordEnabled: Boolean = false,
    /** When ON, starts voice playback and advances visual highlight sentence-by-sentence proportionally. */
    val followBySentenceEnabled: Boolean = false,
    /** Separate word pacing & scoring mode (never tied to audio TTS follow). */
    val autoAdvanceEnabled: Boolean = false,
    val wordTimeLimitSec: Float = 2.5f,
    /** Optional eye/gesture preference; always defaults OFF for privacy. */
    val eyeTrackingEnabled: Boolean = false,
    /** Per-gesture toggles for the local MediaPipe Reader tracker. */
    val eyeWinkGesturesEnabled: Boolean = true,
    val eyeGazeGesturesEnabled: Boolean = false,
    val eyeGestureSensitivity: ReaderEyeSensitivity = ReaderEyeSensitivity.BALANCED,
    val eyeSmileAsymmetryEnabled: Boolean = false,
    val eyeBrowAsymmetryEnabled: Boolean = false,
    val eyeCheekLiftEnabled: Boolean = false,
    val chromocodeEnabled: Boolean = false,
    /** Connected toggle beneath Chromocode (default ON): displays the original text so Chromocode can be applied. */
    val showOriginalWhenChromocodeEnabled: Boolean = true,
    val chromocodeMode: ReaderChromocodeMode = ReaderChromocodeMode.CODE_4,
    val chromocodeColorStyle: ReaderChromocodeColorStyle = ReaderChromocodeColorStyle.COLOR_BACKGROUND,
    /** When ON (default), renders superscript original-text word order (1, 2, 3...) above the first letter. */
    val chromocodeShowOrderNumbers: Boolean = true,
    /** When ON (default), uncolored words/letters use the customized default background color so all words have a background. */
    val chromocodeUseDefaultBgForUncolored: Boolean = true,
    /** Customizable single background color hex (#RRGGBB) used for uncolored words/letters. Defaults to neutral gray #5A5A5A. */
    val chromocodeDefaultBgHex: String = DEFAULT_UNCOLORED_BG_HEX,
    /** When ON (default), pins the floating Chromocode legend card in its chosen position and size. */
    val chromocodeLegendPinned: Boolean = true,
    /** When ON, docks the Chromocode legend card fixed inside the reading page above the page header. */
    val chromocodeLegendDocked: Boolean = false,
    /** When ON, collapses the Chromocode legend card to a compact pill/bar. */
    val chromocodeLegendMinimized: Boolean = false,
    /** Saved width in dp for the resizable Chromocode legend card. */
    val chromocodeLegendWidthDp: Float = DEFAULT_LEGEND_WIDTH_DP,
    /** Saved horizontal position fraction (0..1) inside the reader container. */
    val chromocodeLegendOffsetXFraction: Float = 0.04f,
    /** Saved vertical position fraction (0..1) inside the reader container. */
    val chromocodeLegendOffsetYFraction: Float = 0.16f,
    /** When ON, double-tapping a word opens a popup with its translation/meaning (single tap starts word timer). OFF by default. */
    val showWordTranslationOnClick: Boolean = false,
    /** When ON, double-tapping a sentence/paragraph opens a popup with its full translation (single tap selects block). OFF by default. */
    val showSentenceTranslationOnClick: Boolean = false,
    /** Optional Reader-specific target language code selected in the translation panel (null = follow active study language). */
    val preferredTranslationLanguageCode: String? = null,
    /** Character limit per part used to divide uploaded PDFs proportionally. */
    val charsPerPartLimit: Int = DEFAULT_CHARS_PER_PART_LIMIT,
    /** When ON (default), automatically translates Part 1 right after uploading a PDF. */
    val autoTranslateFirstPartEnabled: Boolean = true,
) {
    fun clampedFontSizeSp(): Float = fontSizeSp.coerceIn(MIN_FONT_SP, MAX_FONT_SP)
    fun clampedWordSpacingDp(): Float = wordSpacingDp.coerceIn(MIN_WORD_SPACING_DP, MAX_WORD_SPACING_DP)
    fun clampedWordTimeLimitSec(): Float = wordTimeLimitSec.coerceIn(MIN_WORD_TIME_SEC, MAX_WORD_TIME_SEC)
    fun clampedLegendWidthDp(): Float = chromocodeLegendWidthDp.coerceIn(MIN_LEGEND_WIDTH_DP, MAX_LEGEND_WIDTH_DP)
    fun clampedReaderSpeechSpeed(): Float = sanitizeReaderSpeechSpeed(readerSpeechSpeed)
    fun sanitizedDefaultBgHex(): String = sanitizeChromocodeBgHex(chromocodeDefaultBgHex)
    fun clampedCharsPerPartLimit(): Int =
        charsPerPartLimit.coerceIn(MIN_CHARS_PER_PART_LIMIT, MAX_CHARS_PER_PART_LIMIT)

    companion object {
        const val MIN_FONT_SP = 13f
        const val MAX_FONT_SP = 26f
        const val MIN_WORD_SPACING_DP = 2f
        const val DEFAULT_WORD_SPACING_DP = 4f
        const val MAX_WORD_SPACING_DP = 16f
        const val MIN_WORD_TIME_SEC = 0.5f
        const val MAX_WORD_TIME_SEC = 10.0f
        const val MIN_LEGEND_WIDTH_DP = 212f
        const val DEFAULT_LEGEND_WIDTH_DP = 256f
        const val MAX_LEGEND_WIDTH_DP = 420f
        const val MIN_CHARS_PER_PART_LIMIT = 1_000
        const val DEFAULT_CHARS_PER_PART_LIMIT = 2_500
        const val MAX_CHARS_PER_PART_LIMIT = 15_000
        const val CHARS_PER_PART_STEP = 500
        const val DEFAULT_UNCOLORED_BG_HEX = "#5A5A5A"
    }
}

private val HEX_COLOR_REGEX = Regex("^#[0-9A-F]{6}$")

/** Validates and normalizes a #RRGGBB hex string, returning [fallback] when invalid. */
fun sanitizeChromocodeBgHex(
    raw: String,
    fallback: String = ReaderPreferences.DEFAULT_UNCOLORED_BG_HEX,
): String {
    val trimmed = raw.trim().uppercase()
    val withHash = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
    return if (HEX_COLOR_REGEX.matches(withHash)) withHash else fallback
}

/** Parses a #RRGGBB hex string into an opaque ARGB Long (e.g., 0xFF5A5A5A). */
fun parseChromocodeBgArgb(hex: String): Long {
    val normalized = sanitizeChromocodeBgHex(hex)
    val rgb = normalized.removePrefix("#").toLong(16)
    return 0xFF000000L or rgb
}

const val MIN_READER_SPEECH_SPEED = 0.2f
const val DEFAULT_READER_SPEECH_SPEED = 1.0f
const val MAX_READER_SPEECH_SPEED = 2.0f
const val READER_SPEECH_SPEED_STEP = 0.05f

fun sanitizeReaderSpeechSpeed(
    raw: Float,
    fallback: Float = DEFAULT_READER_SPEECH_SPEED,
): Float {
    if (!raw.isFinite() || raw <= 0f) return fallback.coerceIn(MIN_READER_SPEECH_SPEED, MAX_READER_SPEECH_SPEED)
    val clamped = raw.coerceIn(MIN_READER_SPEECH_SPEED, MAX_READER_SPEECH_SPEED)
    val steps = kotlin.math.round((clamped - MIN_READER_SPEECH_SPEED) / READER_SPEECH_SPEED_STEP)
    val snapped = MIN_READER_SPEECH_SPEED + steps * READER_SPEECH_SPEED_STEP
    return (kotlin.math.round(snapped * 100f) / 100f)
        .coerceIn(MIN_READER_SPEECH_SPEED, MAX_READER_SPEECH_SPEED)
}

fun formatReaderSpeechSpeed(speed: Float): String =
    String.format(java.util.Locale.US, "%.2fx", sanitizeReaderSpeechSpeed(speed))

@Serializable
data class ReaderSegment(
    val globalIndex: Int,
    val text: String,
    val pageNumber: Int = 1,
    val startMs: Long? = null,
    val endMs: Long? = null,
)

@Serializable
data class ReaderWordInsertion(
    val targetWordIndex: Int,
    val afterSourceWordIndex: Int,
)

@Serializable
data class ReaderWordAlignment(
    val sourceWordToTargetWordIndices: List<List<Int>>,
    val insertions: List<ReaderWordInsertion>,
)

data class ReaderSegmentTranslation(
    val text: String,
    val wordAlignment: ReaderWordAlignment?,
)

@Serializable
data class ReaderChunkPart(
    val partIndex: Int, // 0-based
    val totalParts: Int,
    val segments: List<ReaderSegment>,
    val translatedSegments: List<String>? = null,
    val translatedWordAlignments: List<ReaderWordAlignment?>? = null,
    val targetLanguageCode: String = "",
    val startMs: Long? = null,
    val endMs: Long? = null,
) {
    val isTranslated: Boolean
        get() = translatedSegments != null &&
            translatedSegments.size == segments.size &&
            translatedSegments.all { it.isNotBlank() }
}

data class ReaderHistoryItem(
    val documentKey: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pdfPageCount: Int,
    val totalSourceChars: Int,
    val charsPerPartLimit: Int,
    val targetLanguageCode: String,
    val translatedPartCount: Int,
    val totalPartCount: Int,
    val activeLineIndex: Int,
    val currentPageIndex: Int,
    val isBackedUp: Boolean,
    val lastBackedUpAtMs: Long?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

data class ReaderUiState(
    val isBusy: Boolean = false,
    val progressLabel: String = "",
    val progressFraction: Float? = null,
    val errorMessage: String? = null,
    val translationFailedPartIndex: Int? = null,
    val sourceKind: ReaderSourceKind? = null,
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val pdfPageCount: Int = 0,
    val totalSourceChars: Int = 0,
    val isLongContent: Boolean = false,
    val selectedSplitCount: Int = 1, // 1 for short content; 3 or 5 for long content
    val parts: List<ReaderChunkPart> = emptyList(),
    val targetLanguageCodeUsed: String = "",
    /** When user switches language on an already-translated PDF, stores destination pending explicit re-translation. */
    val pendingRetranslateLanguageCode: String? = null,
    val timestampsSupported: Boolean = false,
    val limitationNotice: String? = null,
    val contentDisplay: ReaderContentDisplay = ReaderContentDisplay.TRANSLATED,
    val activeLineIndex: Int = 0,
    val currentPageIndex: Int = 0,
    // Fullscreen & collapsible chrome (preserves page, scroll position, and zoom)
    val isFullscreen: Boolean = false,
    val fullscreenControlsVisible: Boolean = false,
    val controlsCollapsed: Boolean = false,
    // Optional eye-tracking session state (always starts OFF for privacy on every launch)
    val eyeTrackingEnabled: Boolean = false,
    val eyeCameraPreviewVisible: Boolean = false,
    val eyeTrackingStatus: com.example.data.reader.EyeTrackingUiStatus = com.example.data.reader.EyeTrackingUiStatus.OFF,
    val eyeTrackingCalibrationCollected: Int = 0,
    val eyeTrackingCalibrationTotal: Int = 12,
    val eyeTrackingFaceDetected: Boolean = false,
    val eyeTrackingLastGesture: String? = null,
    val eyeTrackingError: String? = null,
    // Word-level active reading, auto-advance scoring, and block timer/records
    val wordStudyExpanded: Boolean = true,
    val activeWordIndex: Int = 0,
    val wordElapsedMs: Long = 0L,
    val wordDurationsMs: Map<Int, Long> = emptyMap(),
    val isWordStudyPaused: Boolean = false,
    val sessionScore: Int = 0,
    val lastScoreDelta: Int? = null,
    val lastScoreEventId: Long = 0L,
    val blockElapsedMs: Long = 0L,
    val blockCompleted: Boolean = false,
    val blockStatsMap: Map<String, ReaderBlockStats> = emptyMap(),
    // Imported audio local playback state
    val audioReady: Boolean = false,
    val audioPlaying: Boolean = false,
    val audioPositionMs: Long = 0L,
    val audioDurationMs: Long = 0L,
    // PDF TTS playback state (reuses KokoroTtsClient)
    val ttsPlaying: Boolean = false,
    val ttsLoading: Boolean = false,
    val ttsTarget: ReaderTtsTarget = ReaderTtsTarget.TRANSLATED,
    val ttsActiveSegmentIndex: Int? = null,
    val ttsActiveWordIndex: Int? = null,
    val ttsActiveSentenceWordRange: IntRange? = null,
    val ttsStatusNotice: String? = null,
    // Local PDF & translation history + manual Supabase backup state
    val activeDocumentKey: String? = null,
    val historyItems: List<ReaderHistoryItem> = emptyList(),
    val isBackingUp: Boolean = false,
    val isRestoringBackup: Boolean = false,
    val backupStatusMessage: String? = null,
    val backupStatusIsError: Boolean = false,
    val isCloudAvailable: Boolean = false,
) {
    val hasDocument: Boolean
        get() = sourceKind != null

    val allSegments: List<ReaderSegment>
        get() = parts.flatMap { it.segments }

    val activeSegment: ReaderSegment?
        get() = allSegments.firstOrNull { it.globalIndex == activeLineIndex }

    val translatedPartCount: Int
        get() = parts.count { it.isTranslated }

    val nextUntranslatedPartIndex: Int?
        get() = parts.indexOfFirst { !it.isTranslated }.takeIf { it >= 0 }

    val allPartsTranslated: Boolean
        get() = parts.isNotEmpty() && parts.all { it.isTranslated }

    fun translationForSegment(globalIndex: Int): String? {
        for (part in parts) {
            if (!part.isTranslated) continue
            val localIdx = part.segments.indexOfFirst { it.globalIndex == globalIndex }
            if (localIdx >= 0) {
                return part.translatedSegments?.getOrNull(localIdx)
            }
        }
        return null
    }

    fun wordAlignmentForSegment(globalIndex: Int): ReaderWordAlignment? {
        for (part in parts) {
            if (!part.isTranslated) continue
            val localIdx = part.segments.indexOfFirst { it.globalIndex == globalIndex }
            if (localIdx >= 0) {
                return part.translatedWordAlignments?.getOrNull(localIdx)
            }
        }
        return null
    }
}

data class ReaderTtsFollowState(
    val wordIndex: Int? = null,
    val sentenceWordRange: IntRange? = null,
)

data class ReaderWordTimerState(
    val wordElapsedMs: Long = 0L,
    val blockElapsedMs: Long = 0L,
)

