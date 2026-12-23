package com.example.data.reader

import com.example.data.model.ReaderBlockStats
import kotlin.math.abs
import kotlin.math.roundToLong

enum class EyeGestureEvent {
    GAZE_RIGHT_NEXT,
    GAZE_LEFT_PREV,
    WINK_RIGHT_NEXT,
    WINK_LEFT_PREV,
}

data class EyeTrackingSample(
    val timestampMs: Long,
    /** Normalized horizontal gaze offset (-1 = far left, 0 = neutral, +1 = far right). */
    val gazeX: Float,
    /** Eye open probability 0f (closed) .. 1f (open). */
    val leftEyeOpenProb: Float,
    val rightEyeOpenProb: Float,
)

/**
 * Deterministic calibration and anti-jitter state machine for optional local eye-tracking.
 * Enforces:
 * - Calibration neutral baseline offset.
 * - Minimum intentional hold duration before firing.
 * - Strictly ONE word movement per gesture.
 * - Mandatory return to neutral position before accepting another gesture.
 *
 * NOTE: Hardware camera capture + landmark/blink inference require approved dependencies
 * (CameraX + ML Kit Face Detection or MediaPipe Face Landmarker) and CAMERA permission.
 */
class EyeGestureStateMachine(
    private val gazeThreshold: Float = 0.34f,
    private val gazeNeutralBand: Float = 0.16f,
    private val blinkClosedThreshold: Float = 0.28f,
    private val blinkOpenThreshold: Float = 0.65f,
    private val minHoldMs: Long = 180L,
    private val cooldownMs: Long = 260L,
    private var winkEnabled: Boolean = true,
    private var gazeEnabled: Boolean = false,
) {
    private var neutralGazeX: Float = 0f
    private var calibrated: Boolean = false
    private var mustReturnToNeutral: Boolean = false
    private var pendingGesture: EyeGestureEvent? = null
    private var pendingSinceMs: Long = 0L
    private var lastTriggerMs: Long = Long.MIN_VALUE / 2

    fun setGestureConfig(winkEnabled: Boolean, gazeEnabled: Boolean) {
        this.winkEnabled = winkEnabled
        this.gazeEnabled = gazeEnabled
        pendingGesture = null
        pendingSinceMs = 0L
    }

    fun calibrate(neutralSamples: List<EyeTrackingSample>): Boolean {
        if (neutralSamples.isEmpty()) return false
        neutralGazeX = neutralSamples.map { it.gazeX }.average().toFloat()
        calibrated = true
        mustReturnToNeutral = false
        pendingGesture = null
        return true
    }

    fun reset() {
        neutralGazeX = 0f
        calibrated = false
        mustReturnToNeutral = false
        pendingGesture = null
        pendingSinceMs = 0L
    }

    fun isCalibrated(): Boolean = calibrated

    fun processSample(sample: EyeTrackingSample): EyeGestureEvent? {
        if (!calibrated) return null
        if (!winkEnabled && !gazeEnabled) {
            pendingGesture = null
            return null
        }

        val relativeGaze = sample.gazeX - neutralGazeX
        val isGazeNeutral = !gazeEnabled || abs(relativeGaze) <= gazeNeutralBand
        val bothEyesOpen = sample.leftEyeOpenProb >= blinkOpenThreshold &&
            sample.rightEyeOpenProb >= blinkOpenThreshold
        val isNeutral = isGazeNeutral && bothEyesOpen

        if (mustReturnToNeutral) {
            if (isNeutral) {
                mustReturnToNeutral = false
                pendingGesture = null
            }
            return null
        }

        val detected = when {
            // Intentional single-eye wink only (ignores simultaneous blink of both eyes).
            winkEnabled && sample.rightEyeOpenProb <= blinkClosedThreshold && sample.leftEyeOpenProb >= blinkOpenThreshold ->
                EyeGestureEvent.WINK_RIGHT_NEXT
            winkEnabled && sample.leftEyeOpenProb <= blinkClosedThreshold && sample.rightEyeOpenProb >= blinkOpenThreshold ->
                EyeGestureEvent.WINK_LEFT_PREV
            gazeEnabled && relativeGaze >= gazeThreshold && bothEyesOpen ->
                EyeGestureEvent.GAZE_RIGHT_NEXT
            gazeEnabled && relativeGaze <= -gazeThreshold && bothEyesOpen ->
                EyeGestureEvent.GAZE_LEFT_PREV
            else -> null
        }

        if (detected == null) {
            pendingGesture = null
            return null
        }

        if (detected != pendingGesture) {
            pendingGesture = detected
            pendingSinceMs = sample.timestampMs
            return null
        }

        val heldMs = sample.timestampMs - pendingSinceMs
        val sinceLastMs = sample.timestampMs - lastTriggerMs
        if (heldMs >= minHoldMs && sinceLastMs >= cooldownMs) {
            mustReturnToNeutral = true
            pendingGesture = null
            lastTriggerMs = sample.timestampMs
            return detected
        }
        return null
    }
}

/**
 * Pure helper functions for word-level reading, timers, auto-advance scoring, and block stats.
 */
object ReaderWordEngine {
    fun splitIntoWords(text: String): List<String> =
        text.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

    fun buildBlockKey(fileName: String, globalIndex: Int, text: String): String {
        val snippet = text.trim().take(80)
        return "${fileName.trim()}::${globalIndex}::${snippet.hashCode()}"
    }

    fun formatWordSeconds(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val tenths = clamped / 100L
        val whole = tenths / 10L
        val frac = tenths % 10L
        return "$whole,${frac} s"
    }

    fun formatBlockSeconds(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000.0).roundToLong()
        return if (totalSeconds >= 60L) {
            val mins = totalSeconds / 60L
            val secs = totalSeconds % 60L
            "${mins}m ${secs} s"
        } else {
            "$totalSeconds s"
        }
    }

    fun formatBlockStatsSummary(stats: ReaderBlockStats): String {
        val parts = mutableListOf<String>()
        stats.lastAttemptMs?.let { parts.add("Último: ${formatBlockSeconds(it)}") }
        stats.bestRecordMs?.let { parts.add("Recorde: ${formatBlockSeconds(it)}") }
        val repLabel = if (stats.repetitions == 1) "1 repetição" else "${stats.repetitions} repetições"
        parts.add(repLabel)
        return parts.joinToString(" · ")
    }

    fun scoreDeltaOnAdvance(
        autoAdvanceEnabled: Boolean,
        isPaused: Boolean,
        isIntentional: Boolean,
        timedOut: Boolean,
    ): Int {
        if (!autoAdvanceEnabled || isPaused) return 0
        return when {
            timedOut -> -1
            isIntentional -> 1
            else -> 0
        }
    }

    fun recordAttemptCompletion(
        existing: ReaderBlockStats,
        attemptElapsedMs: Long,
    ): ReaderBlockStats {
        val safeElapsed = attemptElapsedMs.coerceAtLeast(0L)
        val nextBest = when {
            existing.bestRecordMs == null -> safeElapsed
            safeElapsed < existing.bestRecordMs -> safeElapsed
            else -> existing.bestRecordMs
        }
        return existing.copy(
            lastAttemptMs = safeElapsed,
            bestRecordMs = nextBest,
        )
    }

    fun recordRepeatStart(existing: ReaderBlockStats): ReaderBlockStats =
        existing.copy(repetitions = existing.repetitions + 1)
}
