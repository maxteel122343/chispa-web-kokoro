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

enum class ReaderContentDisplay(val label: String) {
    BOTH("Ambos"),
    ORIGINAL("Original"),
    TRANSLATED("Tradução"),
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
    val backgroundTheme: ReaderBackgroundTheme = ReaderBackgroundTheme.PAPER,
    /** Audio TTS follow (scroll/page-turn). Completely separate from auto-advance word pacing. */
    val autoFollowPlayback: Boolean = true,
    /** When ON, vertical mode glides gently to follow the reader's gaze instead of snapping blocks to the top. */
    val smoothFollowReadingEnabled: Boolean = false,
    /** When ON, read-aloud repeats only the active block until the reader moves to another block. */
    val loopBlockAudioEnabled: Boolean = false,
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
    val chromocodeMode: ReaderChromocodeMode = ReaderChromocodeMode.CODE_3,
) {
    fun clampedFontSizeSp(): Float = fontSizeSp.coerceIn(MIN_FONT_SP, MAX_FONT_SP)
    fun clampedWordSpacingDp(): Float = wordSpacingDp.coerceIn(MIN_WORD_SPACING_DP, MAX_WORD_SPACING_DP)
    fun clampedWordTimeLimitSec(): Float = wordTimeLimitSec.coerceIn(MIN_WORD_TIME_SEC, MAX_WORD_TIME_SEC)

    companion object {
        const val MIN_FONT_SP = 13f
        const val MAX_FONT_SP = 26f
        const val MIN_WORD_SPACING_DP = 2f
        const val DEFAULT_WORD_SPACING_DP = 4f
        const val MAX_WORD_SPACING_DP = 16f
        const val MIN_WORD_TIME_SEC = 0.5f
        const val MAX_WORD_TIME_SEC = 10.0f
    }
}

data class ReaderSegment(
    val globalIndex: Int,
    val text: String,
    val pageNumber: Int = 1,
    val startMs: Long? = null,
    val endMs: Long? = null,
)

data class ReaderWordInsertion(
    val targetWordIndex: Int,
    val afterSourceWordIndex: Int,
)

data class ReaderWordAlignment(
    val sourceWordToTargetWordIndices: List<List<Int>>,
    val insertions: List<ReaderWordInsertion>,
)

data class ReaderSegmentTranslation(
    val text: String,
    val wordAlignment: ReaderWordAlignment?,
)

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
    val timestampsSupported: Boolean = false,
    val limitationNotice: String? = null,
    val contentDisplay: ReaderContentDisplay = ReaderContentDisplay.BOTH,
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
    val ttsTarget: ReaderTtsTarget = ReaderTtsTarget.TRANSLATED,
    val ttsActiveSegmentIndex: Int? = null,
    val ttsStatusNotice: String? = null,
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
