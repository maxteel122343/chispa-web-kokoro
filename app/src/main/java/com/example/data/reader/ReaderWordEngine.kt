package com.example.data.reader

import com.example.data.model.ReaderBlockStats
import com.example.data.model.ReaderEyeSensitivity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

enum class EyeGestureEvent {
    GAZE_RIGHT_NEXT,
    GAZE_LEFT_PREV,
    WINK_RIGHT_NEXT,
    WINK_LEFT_PREV,
    BROW_RAISE_RIGHT_NEXT,
    BROW_RAISE_LEFT_PREV,
    BROW_FURROW_RIGHT_NEXT,
    BROW_FURROW_LEFT_PREV,
    SMILE_RIGHT_NEXT,
    SMILE_LEFT_PREV,
    CHEEK_LIFT_RIGHT_NEXT,
    CHEEK_LIFT_LEFT_PREV,
}

data class EyeTrackingSample(
    val timestampMs: Long,
    /** Normalized horizontal gaze offset (-1 = far left, 0 = neutral, +1 = far right). */
    val gazeX: Float,
    /** Eye open probability 0f (closed) .. 1f (open). */
    val leftEyeOpenProb: Float,
    val rightEyeOpenProb: Float,
    val browRaiseLeft: Float = 0f,
    val browRaiseRight: Float = 0f,
    val browFurrowLeft: Float = 0f,
    val browFurrowRight: Float = 0f,
    val smileLeft: Float = 0f,
    val smileRight: Float = 0f,
    val cheekLiftLeft: Float = 0f,
    val cheekLiftRight: Float = 0f,
)

data class EyeTrackingLandmark(val x: Float, val y: Float)

object EyeGazeEstimator {
    private const val IRIS_GAIN = 3.8f

    fun estimate(
        landmarks: List<EyeTrackingLandmark>,
        blendshapes: Map<String, Float>,
    ): Float {
        val gazeRight = blendshapeDirection(
            blendshapes,
            outwardKey = "eyeLookOutRight",
            inwardKey = "eyeLookInLeft",
        )
        val gazeLeft = blendshapeDirection(
            blendshapes,
            outwardKey = "eyeLookOutLeft",
            inwardKey = "eyeLookInRight",
        )
        val irisRatio = averageIrisRatio(landmarks)
        val irisOffset = irisRatio?.let { (0.5f - it) * IRIS_GAIN } ?: 0f
        val irisRight = irisOffset.coerceIn(0f, 1f)
        val irisLeft = (-irisOffset).coerceIn(0f, 1f)

        return (max(gazeRight, irisRight) - max(gazeLeft, irisLeft)).coerceIn(-1f, 1f)
    }

    fun averageIrisRatio(landmarks: List<EyeTrackingLandmark>): Float? {
        if (landmarks.size < 478) return null

        val rightMin = minOf(landmarks[33].x, landmarks[133].x)
        val rightMax = maxOf(landmarks[33].x, landmarks[133].x)
        val leftMin = minOf(landmarks[362].x, landmarks[263].x)
        val leftMax = maxOf(landmarks[362].x, landmarks[263].x)
        val rightSpan = rightMax - rightMin
        val leftSpan = leftMax - leftMin
        if (rightSpan < 0.01f || leftSpan < 0.01f) return null

        val rightRatio = ((landmarks[468].x - rightMin) / rightSpan).coerceIn(0f, 1f)
        val leftRatio = ((landmarks[473].x - leftMin) / leftSpan).coerceIn(0f, 1f)
        return (rightRatio + leftRatio) * 0.5f
    }

    private fun blendshapeDirection(
        blendshapes: Map<String, Float>,
        outwardKey: String,
        inwardKey: String,
    ): Float {
        val outward = blendshapes[outwardKey]?.coerceIn(0f, 1f) ?: 0f
        val inward = blendshapes[inwardKey]?.coerceIn(0f, 1f) ?: 0f
        return max(outward, inward) * 0.65f + ((outward + inward) * 0.5f) * 0.35f
    }
}

/**
 * Deterministic calibration and anti-jitter state machine for optional local eye-tracking.
 * Enforces:
 * - Calibration neutral baseline offset.
 * - Minimum intentional hold duration before firing.
 * - Strictly ONE word movement per gesture.
 * - Mandatory return to neutral position before accepting another gesture.
 *
 * Camera capture and iris/blink inference use CameraX, MediaPipe Face Landmarker, and CAMERA permission.
 */
class EyeGestureStateMachine(
    private val blinkClosedThreshold: Float = 0.28f,
    private val blinkOpenThreshold: Float = 0.65f,
    private var winkEnabled: Boolean = true,
    private var gazeEnabled: Boolean = false,
) {
    private data class GestureTuning(
        val triggerThreshold: Float,
        val neutralBand: Float,
        val smoothingAlpha: Float,
        val minHoldMs: Long,
        val cooldownMs: Long,
        val directionMargin: Float,
    )

    private var sensitivity = ReaderEyeSensitivity.BALANCED
    private var browEnabled = false
    private var smileEnabled = false
    private var cheekEnabled = false
    private var neutralGazeX: Float = 0f
    private var neutralFaceSignals: Map<String, Float> = emptyMap()
    private var calibrated: Boolean = false
    private var mustReturnToNeutral: Boolean = false
    private var pendingGesture: EyeGestureEvent? = null
    private var pendingSinceMs: Long = 0L
    private var lastTriggerMs: Long = Long.MIN_VALUE / 2
    private var smoothedSample: EyeTrackingSample? = null

    @Synchronized
    fun setGestureConfig(
        winkEnabled: Boolean,
        gazeEnabled: Boolean,
        browEnabled: Boolean,
        smileEnabled: Boolean,
        cheekEnabled: Boolean,
    ) {
        this.winkEnabled = winkEnabled
        this.gazeEnabled = gazeEnabled
        this.browEnabled = browEnabled
        this.smileEnabled = smileEnabled
        this.cheekEnabled = cheekEnabled
        pendingGesture = null
        pendingSinceMs = 0L
    }

    @Synchronized
    fun setSensitivity(sensitivity: ReaderEyeSensitivity) {
        this.sensitivity = sensitivity
        pendingGesture = null
        pendingSinceMs = 0L
    }

    @Synchronized
    fun calibrate(neutralSamples: List<EyeTrackingSample>): Boolean {
        if (neutralSamples.isEmpty()) return false
        neutralGazeX = neutralSamples.map { it.gazeX }.average().toFloat()
        val neutralSignals = neutralSamples.map(::faceSignals)
        neutralFaceSignals = neutralSignals.first().keys.associateWith { key ->
            neutralSignals.map { it.getValue(key) }.average().toFloat()
        }
        smoothedSample = EyeTrackingSample(
            timestampMs = neutralSamples.last().timestampMs,
            gazeX = neutralGazeX,
            leftEyeOpenProb = neutralSamples.map { it.leftEyeOpenProb }.average().toFloat(),
            rightEyeOpenProb = neutralSamples.map { it.rightEyeOpenProb }.average().toFloat(),
            browRaiseLeft = neutralSamples.map { it.browRaiseLeft }.average().toFloat(),
            browRaiseRight = neutralSamples.map { it.browRaiseRight }.average().toFloat(),
            browFurrowLeft = neutralSamples.map { it.browFurrowLeft }.average().toFloat(),
            browFurrowRight = neutralSamples.map { it.browFurrowRight }.average().toFloat(),
            smileLeft = neutralSamples.map { it.smileLeft }.average().toFloat(),
            smileRight = neutralSamples.map { it.smileRight }.average().toFloat(),
            cheekLiftLeft = neutralSamples.map { it.cheekLiftLeft }.average().toFloat(),
            cheekLiftRight = neutralSamples.map { it.cheekLiftRight }.average().toFloat(),
        )
        calibrated = true
        mustReturnToNeutral = false
        pendingGesture = null
        return true
    }

    @Synchronized
    fun reset() {
        neutralGazeX = 0f
        calibrated = false
        mustReturnToNeutral = false
        pendingGesture = null
        pendingSinceMs = 0L
        lastTriggerMs = Long.MIN_VALUE / 2
        neutralFaceSignals = emptyMap()
        smoothedSample = null
    }

    @Synchronized
    fun isCalibrated(): Boolean = calibrated

    @Synchronized
    fun processSample(sample: EyeTrackingSample): EyeGestureEvent? {
        if (!calibrated) return null
        if (!winkEnabled && !gazeEnabled && !browEnabled && !smileEnabled && !cheekEnabled) {
            pendingGesture = null
            return null
        }

        val tuning = sensitivity.tuning()
        val filtered = smooth(sample, tuning.smoothingAlpha)
        val relativeGaze = filtered.gazeX - neutralGazeX
        val faceSignalDeltas = faceSignals(filtered).mapValues { (key, value) ->
            (value - (neutralFaceSignals[key] ?: 0f)).coerceAtLeast(0f)
        }
        val isGazeNeutral = !gazeEnabled || abs(relativeGaze) <= tuning.neutralBand
        val bothEyesOpen = filtered.leftEyeOpenProb >= blinkOpenThreshold &&
            filtered.rightEyeOpenProb >= blinkOpenThreshold
        val eyesNeutral = (!winkEnabled && !gazeEnabled) || bothEyesOpen
        val faceSignalsNeutral = faceSignalsAreNeutral(faceSignalDeltas, tuning.neutralBand)
        val isNeutral = isGazeNeutral && eyesNeutral && faceSignalsNeutral

        if (mustReturnToNeutral) {
            if (isNeutral) {
                mustReturnToNeutral = false
                pendingGesture = null
            }
            return null
        }

        val detected = when {
            // Intentional single-eye wink only (ignores simultaneous blink of both eyes).
            winkEnabled && filtered.rightEyeOpenProb <= blinkClosedThreshold && filtered.leftEyeOpenProb >= blinkOpenThreshold ->
                EyeGestureEvent.WINK_RIGHT_NEXT
            winkEnabled && filtered.leftEyeOpenProb <= blinkClosedThreshold && filtered.rightEyeOpenProb >= blinkOpenThreshold ->
                EyeGestureEvent.WINK_LEFT_PREV
            gazeEnabled && relativeGaze >= tuning.triggerThreshold && bothEyesOpen ->
                EyeGestureEvent.GAZE_RIGHT_NEXT
            gazeEnabled && relativeGaze <= -tuning.triggerThreshold && bothEyesOpen ->
                EyeGestureEvent.GAZE_LEFT_PREV
            else -> detectFacialGesture(faceSignalDeltas, tuning)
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
        val minHoldMs = if (detected.isDirectionalFaceOrGazeGesture()) {
            tuning.minHoldMs
        } else {
            170L
        }
        val cooldownMs = if (detected.isDirectionalFaceOrGazeGesture()) {
            tuning.cooldownMs
        } else {
            260L
        }
        if (heldMs >= minHoldMs && sinceLastMs >= cooldownMs) {
            mustReturnToNeutral = true
            pendingGesture = null
            lastTriggerMs = sample.timestampMs
            return detected
        }
        return null
    }

    private fun smooth(sample: EyeTrackingSample, gazeAlpha: Float): EyeTrackingSample {
        val previous = smoothedSample
        val filtered = if (previous == null) {
            sample
        } else {
            EyeTrackingSample(
                timestampMs = sample.timestampMs,
                gazeX = previous.gazeX + gazeAlpha * (sample.gazeX - previous.gazeX),
                leftEyeOpenProb = previous.leftEyeOpenProb +
                    0.85f * (sample.leftEyeOpenProb - previous.leftEyeOpenProb),
                rightEyeOpenProb = previous.rightEyeOpenProb +
                    0.85f * (sample.rightEyeOpenProb - previous.rightEyeOpenProb),
                browRaiseLeft = previous.browRaiseLeft +
                    gazeAlpha * (sample.browRaiseLeft - previous.browRaiseLeft),
                browRaiseRight = previous.browRaiseRight +
                    gazeAlpha * (sample.browRaiseRight - previous.browRaiseRight),
                browFurrowLeft = previous.browFurrowLeft +
                    gazeAlpha * (sample.browFurrowLeft - previous.browFurrowLeft),
                browFurrowRight = previous.browFurrowRight +
                    gazeAlpha * (sample.browFurrowRight - previous.browFurrowRight),
                smileLeft = previous.smileLeft + gazeAlpha * (sample.smileLeft - previous.smileLeft),
                smileRight = previous.smileRight + gazeAlpha * (sample.smileRight - previous.smileRight),
                cheekLiftLeft = previous.cheekLiftLeft +
                    gazeAlpha * (sample.cheekLiftLeft - previous.cheekLiftLeft),
                cheekLiftRight = previous.cheekLiftRight +
                    gazeAlpha * (sample.cheekLiftRight - previous.cheekLiftRight),
            )
        }
        smoothedSample = filtered
        return filtered
    }

    private fun faceSignals(sample: EyeTrackingSample): Map<String, Float> = mapOf(
        BROW_RAISE_LEFT to sample.browRaiseLeft,
        BROW_RAISE_RIGHT to sample.browRaiseRight,
        BROW_FURROW_LEFT to sample.browFurrowLeft,
        BROW_FURROW_RIGHT to sample.browFurrowRight,
        SMILE_LEFT to sample.smileLeft,
        SMILE_RIGHT to sample.smileRight,
        CHEEK_LIFT_LEFT to sample.cheekLiftLeft,
        CHEEK_LIFT_RIGHT to sample.cheekLiftRight,
    )

    private fun faceSignalsAreNeutral(deltas: Map<String, Float>, releaseThreshold: Float): Boolean {
        if (browEnabled && maxOf(
                deltas.getValue(BROW_RAISE_LEFT),
                deltas.getValue(BROW_RAISE_RIGHT),
                deltas.getValue(BROW_FURROW_LEFT),
                deltas.getValue(BROW_FURROW_RIGHT),
            ) > releaseThreshold
        ) {
            return false
        }
        if (smileEnabled && maxOf(deltas.getValue(SMILE_LEFT), deltas.getValue(SMILE_RIGHT)) > releaseThreshold) {
            return false
        }
        return !cheekEnabled ||
            maxOf(deltas.getValue(CHEEK_LIFT_LEFT), deltas.getValue(CHEEK_LIFT_RIGHT)) <= releaseThreshold
    }

    private fun detectFacialGesture(
        deltas: Map<String, Float>,
        tuning: GestureTuning,
    ): EyeGestureEvent? {
        val candidates = buildList {
            if (browEnabled) {
                directionalCandidate(
                    deltas.getValue(BROW_RAISE_LEFT),
                    deltas.getValue(BROW_RAISE_RIGHT),
                    tuning,
                    EyeGestureEvent.BROW_RAISE_LEFT_PREV,
                    EyeGestureEvent.BROW_RAISE_RIGHT_NEXT,
                )?.let { add(it) }
                directionalCandidate(
                    deltas.getValue(BROW_FURROW_LEFT),
                    deltas.getValue(BROW_FURROW_RIGHT),
                    tuning,
                    EyeGestureEvent.BROW_FURROW_LEFT_PREV,
                    EyeGestureEvent.BROW_FURROW_RIGHT_NEXT,
                )?.let { add(it) }
            }
            if (smileEnabled) {
                directionalCandidate(
                    deltas.getValue(SMILE_LEFT),
                    deltas.getValue(SMILE_RIGHT),
                    tuning,
                    EyeGestureEvent.SMILE_LEFT_PREV,
                    EyeGestureEvent.SMILE_RIGHT_NEXT,
                )?.let { add(it) }
            }
            if (cheekEnabled) {
                directionalCandidate(
                    deltas.getValue(CHEEK_LIFT_LEFT),
                    deltas.getValue(CHEEK_LIFT_RIGHT),
                    tuning,
                    EyeGestureEvent.CHEEK_LIFT_LEFT_PREV,
                    EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT,
                )?.let { add(it) }
            }
        }
        return candidates.maxByOrNull { it.strength }?.event
    }

    private fun directionalCandidate(
        leftValue: Float,
        rightValue: Float,
        tuning: GestureTuning,
        leftEvent: EyeGestureEvent,
        rightEvent: EyeGestureEvent,
    ): GestureCandidate? {
        val difference = rightValue - leftValue
        val strength = abs(difference)
        if (maxOf(leftValue, rightValue) < tuning.triggerThreshold ||
            strength < tuning.directionMargin
        ) {
            return null
        }
        return GestureCandidate(
            event = if (difference > 0f) rightEvent else leftEvent,
            strength = strength,
        )
    }

    private data class GestureCandidate(val event: EyeGestureEvent, val strength: Float)

    private fun EyeGestureEvent.isDirectionalFaceOrGazeGesture(): Boolean = when (this) {
        EyeGestureEvent.GAZE_RIGHT_NEXT,
        EyeGestureEvent.GAZE_LEFT_PREV,
        EyeGestureEvent.BROW_RAISE_RIGHT_NEXT,
        EyeGestureEvent.BROW_RAISE_LEFT_PREV,
        EyeGestureEvent.BROW_FURROW_RIGHT_NEXT,
        EyeGestureEvent.BROW_FURROW_LEFT_PREV,
        EyeGestureEvent.SMILE_RIGHT_NEXT,
        EyeGestureEvent.SMILE_LEFT_PREV,
        EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT,
        EyeGestureEvent.CHEEK_LIFT_LEFT_PREV,
        -> true
        EyeGestureEvent.WINK_RIGHT_NEXT,
        EyeGestureEvent.WINK_LEFT_PREV,
        -> false
    }

    private fun ReaderEyeSensitivity.tuning(): GestureTuning = when (this) {
        ReaderEyeSensitivity.HIGH -> GestureTuning(
            triggerThreshold = 0.15f,
            neutralBand = 0.06f,
            smoothingAlpha = 0.65f,
            minHoldMs = 80L,
            cooldownMs = 320L,
            directionMargin = 0.07f,
        )
        ReaderEyeSensitivity.BALANCED -> GestureTuning(
            triggerThreshold = 0.20f,
            neutralBand = 0.09f,
            smoothingAlpha = 0.50f,
            minHoldMs = 120L,
            cooldownMs = 420L,
            directionMargin = 0.10f,
        )
        ReaderEyeSensitivity.PRECISE -> GestureTuning(
            triggerThreshold = 0.28f,
            neutralBand = 0.12f,
            smoothingAlpha = 0.38f,
            minHoldMs = 160L,
            cooldownMs = 600L,
            directionMargin = 0.14f,
        )
    }

    private companion object {
        const val BROW_RAISE_LEFT = "browRaiseLeft"
        const val BROW_RAISE_RIGHT = "browRaiseRight"
        const val BROW_FURROW_LEFT = "browFurrowLeft"
        const val BROW_FURROW_RIGHT = "browFurrowRight"
        const val SMILE_LEFT = "smileLeft"
        const val SMILE_RIGHT = "smileRight"
        const val CHEEK_LIFT_LEFT = "cheekLiftLeft"
        const val CHEEK_LIFT_RIGHT = "cheekLiftRight"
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
