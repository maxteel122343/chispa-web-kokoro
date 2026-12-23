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
    private val gazeEyeOpenThreshold: Float = 0.45f,
    private var winkEnabled: Boolean = true,
    private var gazeEnabled: Boolean = false,
) {
    private data class GestureTuning(
        val triggerThreshold: Float,
        val neutralBand: Float,
        val driftRecoveryBand: Float,
        val driftRecoveryMs: Long,
        val smoothingAlpha: Float,
        val minHoldMs: Long,
        val cooldownMs: Long,
        val directionMargin: Float,
        val winkClosedThreshold: Float,
        val winkOpenThreshold: Float,
        val winkAsymmetryMin: Float,
        val winkMinHoldMs: Long,
        val winkCooldownMs: Long,
        val cheekTriggerThreshold: Float,
        val cheekNeutralBand: Float,
        val cheekDirectionMargin: Float,
        val cheekMinHoldMs: Long,
    )

    private var sensitivity = ReaderEyeSensitivity.BALANCED
    private var browEnabled = false
    private var smileEnabled = false
    private var cheekEnabled = false
    private var initialNeutralGazeX: Float = 0f
    private var neutralGazeX: Float = 0f
    private var neutralLeftEyeOpen: Float = 0.92f
    private var neutralRightEyeOpen: Float = 0.92f
    private var neutralFaceSignals: Map<String, Float> = emptyMap()
    private var calibrated: Boolean = false
    /** Per-family locks prevent drift on one signal from deadlocking another. */
    private var gazeLockedDirection: Int = 0 // 0 = armed, +1 = right, -1 = left
    private var winkLocked: Boolean = false
    private var faceLocked: Boolean = false
    private var faceLockedDirection: Int = 0 // 0 = armed, +1 = right, -1 = left
    private var gazeRecoverySinceMs: Long = 0L
    private var lastFilteredGazeX: Float = 0f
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
        if (!gazeEnabled) {
            gazeLockedDirection = 0
            gazeRecoverySinceMs = 0L
        }
        if (!winkEnabled) winkLocked = false
        if (!browEnabled && !smileEnabled && !cheekEnabled) {
            faceLocked = false
            faceLockedDirection = 0
        }
        pendingGesture = null
        pendingSinceMs = 0L
    }

    @Synchronized
    fun setSensitivity(sensitivity: ReaderEyeSensitivity) {
        this.sensitivity = sensitivity
        gazeRecoverySinceMs = 0L
        pendingGesture = null
        pendingSinceMs = 0L
    }

    @Synchronized
    fun calibrate(neutralSamples: List<EyeTrackingSample>): Boolean {
        if (neutralSamples.isEmpty()) return false
        val medianGaze = medianFloat(neutralSamples.map { it.gazeX })
        initialNeutralGazeX = medianGaze
        neutralGazeX = medianGaze
        lastFilteredGazeX = medianGaze
        val neutralSignals = neutralSamples.map(::faceSignals)
        neutralFaceSignals = neutralSignals.first().keys.associateWith { key ->
            medianFloat(neutralSignals.map { it.getValue(key) })
        }
        val medianLeftOpen = medianFloat(neutralSamples.map { it.leftEyeOpenProb })
        val medianRightOpen = medianFloat(neutralSamples.map { it.rightEyeOpenProb })
        neutralLeftEyeOpen = medianLeftOpen
        neutralRightEyeOpen = medianRightOpen
        smoothedSample = EyeTrackingSample(
            timestampMs = neutralSamples.last().timestampMs,
            gazeX = medianGaze,
            leftEyeOpenProb = medianLeftOpen,
            rightEyeOpenProb = medianRightOpen,
            browRaiseLeft = neutralFaceSignals.getValue(BROW_RAISE_LEFT),
            browRaiseRight = neutralFaceSignals.getValue(BROW_RAISE_RIGHT),
            browFurrowLeft = neutralFaceSignals.getValue(BROW_FURROW_LEFT),
            browFurrowRight = neutralFaceSignals.getValue(BROW_FURROW_RIGHT),
            smileLeft = neutralFaceSignals.getValue(SMILE_LEFT),
            smileRight = neutralFaceSignals.getValue(SMILE_RIGHT),
            cheekLiftLeft = neutralFaceSignals.getValue(CHEEK_LIFT_LEFT),
            cheekLiftRight = neutralFaceSignals.getValue(CHEEK_LIFT_RIGHT),
        )
        calibrated = true
        gazeLockedDirection = 0
        winkLocked = false
        faceLocked = false
        faceLockedDirection = 0
        gazeRecoverySinceMs = 0L
        pendingGesture = null
        pendingSinceMs = 0L
        return true
    }

    @Synchronized
    fun reset() {
        initialNeutralGazeX = 0f
        neutralGazeX = 0f
        neutralLeftEyeOpen = 0.92f
        neutralRightEyeOpen = 0.92f
        lastFilteredGazeX = 0f
        calibrated = false
        gazeLockedDirection = 0
        winkLocked = false
        faceLocked = false
        faceLockedDirection = 0
        gazeRecoverySinceMs = 0L
        pendingGesture = null
        pendingSinceMs = 0L
        lastTriggerMs = Long.MIN_VALUE / 2
        neutralFaceSignals = emptyMap()
        smoothedSample = null
    }

    /** Clears pending hold state on brief face loss without discarding calibration. */
    @Synchronized
    fun onFaceLost() {
        pendingGesture = null
        pendingSinceMs = 0L
        gazeRecoverySinceMs = 0L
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
        val prevGazeX = smoothedSample?.gazeX ?: sample.gazeX
        val filtered = smooth(sample, tuning.smoothingAlpha)
        val gazeVelocity = abs(filtered.gazeX - prevGazeX)
        lastFilteredGazeX = filtered.gazeX

        val relativeGaze = filtered.gazeX - neutralGazeX
        val faceSignalDeltas = faceSignals(filtered).mapValues { (key, value) ->
            (value - (neutralFaceSignals[key] ?: 0f)).coerceAtLeast(0f)
        }

        val leftDrop = (neutralLeftEyeOpen - filtered.leftEyeOpenProb).coerceAtLeast(0f)
        val rightDrop = (neutralRightEyeOpen - filtered.rightEyeOpenProb).coerceAtLeast(0f)
        val winkAsymmetry = abs(rightDrop - leftDrop)
        val bothEyesOpenForWink = filtered.leftEyeOpenProb >= tuning.winkOpenThreshold &&
            filtered.rightEyeOpenProb >= tuning.winkOpenThreshold
        val winkReleased = bothEyesOpenForWink || (
            filtered.leftEyeOpenProb >= 0.45f &&
                filtered.rightEyeOpenProb >= 0.45f &&
                winkAsymmetry <= tuning.winkAsymmetryMin * 0.5f
            )
        // Slight eyelid droop during lateral gaze is common on front cameras.
        val eyesOpenForGaze = filtered.leftEyeOpenProb >= gazeEyeOpenThreshold &&
            filtered.rightEyeOpenProb >= gazeEyeOpenThreshold
        val faceSignalsNeutral = faceSignalsAreNeutral(
            deltas = faceSignalDeltas,
            releaseThreshold = tuning.neutralBand,
            cheekReleaseThreshold = tuning.cheekNeutralBand,
        )

        // 1) Update per-family neutral locks independently so one drifted signal never stalls the rest.
        if (winkLocked && winkReleased) {
            winkLocked = false
        }
        if (faceLocked) {
            val oppositeCheek = cheekEnabled && (
                (faceLockedDirection > 0 &&
                    (faceSignalDeltas.getValue(CHEEK_LIFT_LEFT) - faceSignalDeltas.getValue(CHEEK_LIFT_RIGHT)) >=
                    tuning.cheekDirectionMargin &&
                    faceSignalDeltas.getValue(CHEEK_LIFT_LEFT) >= tuning.cheekTriggerThreshold) ||
                    (faceLockedDirection < 0 &&
                        (faceSignalDeltas.getValue(CHEEK_LIFT_RIGHT) - faceSignalDeltas.getValue(CHEEK_LIFT_LEFT)) >=
                        tuning.cheekDirectionMargin &&
                        faceSignalDeltas.getValue(CHEEK_LIFT_RIGHT) >= tuning.cheekTriggerThreshold)
                )
            if (faceSignalsNeutral || oppositeCheek) {
                faceLocked = false
                faceLockedDirection = 0
            }
        }
        if (gazeEnabled && gazeLockedDirection != 0) {
            val insideNeutral = abs(relativeGaze) <= tuning.neutralBand
            val crossedToOpposite =
                (gazeLockedDirection > 0 && relativeGaze <= -tuning.triggerThreshold) ||
                    (gazeLockedDirection < 0 && relativeGaze >= tuning.triggerThreshold)
            val calmInsideRecoveryBand =
                abs(relativeGaze) <= tuning.driftRecoveryBand &&
                    gazeVelocity <= MAX_SETTLE_VELOCITY

            when {
                insideNeutral || crossedToOpposite -> {
                    gazeLockedDirection = 0
                    gazeRecoverySinceMs = 0L
                }
                calmInsideRecoveryBand -> {
                    if (gazeRecoverySinceMs == 0L) {
                        gazeRecoverySinceMs = sample.timestampMs
                    } else if (sample.timestampMs - gazeRecoverySinceMs >= tuning.driftRecoveryMs) {
                        // User returned to a slightly shifted resting gaze; re-center gently and unlock.
                        adaptNeutralGaze(filtered.gazeX, weight = 0.35f)
                        gazeLockedDirection = 0
                        gazeRecoverySinceMs = 0L
                    }
                }
                else -> {
                    gazeRecoverySinceMs = 0L
                }
            }
        } else {
            gazeRecoverySinceMs = 0L
        }

        // 2) Evaluate only unlocked gesture families.
        val rightWinkActive = (filtered.rightEyeOpenProb <= tuning.winkClosedThreshold || rightDrop >= 0.34f) &&
            filtered.leftEyeOpenProb >= tuning.winkOpenThreshold &&
            (rightDrop - leftDrop) >= tuning.winkAsymmetryMin
        val leftWinkActive = (filtered.leftEyeOpenProb <= tuning.winkClosedThreshold || leftDrop >= 0.34f) &&
            filtered.rightEyeOpenProb >= tuning.winkOpenThreshold &&
            (leftDrop - rightDrop) >= tuning.winkAsymmetryMin

        val detected = when {
            // Intentional single-eye wink only (ignores simultaneous blink of both eyes).
            winkEnabled && !winkLocked && rightWinkActive ->
                EyeGestureEvent.WINK_RIGHT_NEXT
            winkEnabled && !winkLocked && leftWinkActive ->
                EyeGestureEvent.WINK_LEFT_PREV
            gazeEnabled && gazeLockedDirection == 0 && eyesOpenForGaze &&
                relativeGaze >= tuning.triggerThreshold ->
                EyeGestureEvent.GAZE_RIGHT_NEXT
            gazeEnabled && gazeLockedDirection == 0 && eyesOpenForGaze &&
                relativeGaze <= -tuning.triggerThreshold ->
                EyeGestureEvent.GAZE_LEFT_PREV
            !faceLocked -> detectFacialGesture(faceSignalDeltas, tuning)
            else -> null
        }

        if (detected == null) {
            pendingGesture = null
            // Very gentle baseline adaptation ONLY when idle and resting close to neutral.
            if (gazeEnabled && gazeLockedDirection == 0 && eyesOpenForGaze &&
                abs(relativeGaze) <= tuning.neutralBand * 0.85f &&
                gazeVelocity <= MAX_SETTLE_VELOCITY
            ) {
                adaptNeutralGaze(filtered.gazeX, weight = IDLE_DRIFT_ADAPT_WEIGHT)
            }
            return null
        }

        if (detected != pendingGesture) {
            pendingGesture = detected
            pendingSinceMs = sample.timestampMs
            return null
        }

        val heldMs = sample.timestampMs - pendingSinceMs
        val sinceLastMs = sample.timestampMs - lastTriggerMs
        val minHoldMs = when (detected) {
            EyeGestureEvent.WINK_RIGHT_NEXT,
            EyeGestureEvent.WINK_LEFT_PREV,
            -> tuning.winkMinHoldMs
            EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT,
            EyeGestureEvent.CHEEK_LIFT_LEFT_PREV,
            -> tuning.cheekMinHoldMs
            else -> tuning.minHoldMs
        }
        val cooldownMs = when (detected) {
            EyeGestureEvent.WINK_RIGHT_NEXT,
            EyeGestureEvent.WINK_LEFT_PREV,
            -> tuning.winkCooldownMs
            else -> tuning.cooldownMs
        }
        if (heldMs >= minHoldMs && sinceLastMs >= cooldownMs) {
            when (detected) {
                EyeGestureEvent.GAZE_RIGHT_NEXT -> gazeLockedDirection = 1
                EyeGestureEvent.GAZE_LEFT_PREV -> gazeLockedDirection = -1
                EyeGestureEvent.WINK_RIGHT_NEXT,
                EyeGestureEvent.WINK_LEFT_PREV,
                -> winkLocked = true
                EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT,
                EyeGestureEvent.BROW_RAISE_RIGHT_NEXT,
                EyeGestureEvent.BROW_FURROW_RIGHT_NEXT,
                EyeGestureEvent.SMILE_RIGHT_NEXT,
                -> {
                    faceLocked = true
                    faceLockedDirection = 1
                }
                EyeGestureEvent.CHEEK_LIFT_LEFT_PREV,
                EyeGestureEvent.BROW_RAISE_LEFT_PREV,
                EyeGestureEvent.BROW_FURROW_LEFT_PREV,
                EyeGestureEvent.SMILE_LEFT_PREV,
                -> {
                    faceLocked = true
                    faceLockedDirection = -1
                }
            }
            gazeRecoverySinceMs = 0L
            pendingGesture = null
            pendingSinceMs = 0L
            lastTriggerMs = sample.timestampMs
            return detected
        }
        return null
    }

    private fun adaptNeutralGaze(currentGazeX: Float, weight: Float) {
        val next = neutralGazeX + weight * (currentGazeX - neutralGazeX)
        neutralGazeX = next.coerceIn(
            initialNeutralGazeX - MAX_BASELINE_DRIFT,
            initialNeutralGazeX + MAX_BASELINE_DRIFT,
        )
    }

    private fun medianFloat(values: List<Float>): Float {
        if (values.isEmpty()) return 0f
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) * 0.5f
        }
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
                    max(gazeAlpha, 0.55f) * (sample.cheekLiftLeft - previous.cheekLiftLeft),
                cheekLiftRight = previous.cheekLiftRight +
                    max(gazeAlpha, 0.55f) * (sample.cheekLiftRight - previous.cheekLiftRight),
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

    private fun faceSignalsAreNeutral(
        deltas: Map<String, Float>,
        releaseThreshold: Float,
        cheekReleaseThreshold: Float,
    ): Boolean {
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
            maxOf(deltas.getValue(CHEEK_LIFT_LEFT), deltas.getValue(CHEEK_LIFT_RIGHT)) <= cheekReleaseThreshold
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
                    tuning.triggerThreshold,
                    tuning.directionMargin,
                    EyeGestureEvent.BROW_RAISE_LEFT_PREV,
                    EyeGestureEvent.BROW_RAISE_RIGHT_NEXT,
                )?.let { add(it) }
                directionalCandidate(
                    deltas.getValue(BROW_FURROW_LEFT),
                    deltas.getValue(BROW_FURROW_RIGHT),
                    tuning.triggerThreshold,
                    tuning.directionMargin,
                    EyeGestureEvent.BROW_FURROW_LEFT_PREV,
                    EyeGestureEvent.BROW_FURROW_RIGHT_NEXT,
                )?.let { add(it) }
            }
            if (smileEnabled) {
                directionalCandidate(
                    deltas.getValue(SMILE_LEFT),
                    deltas.getValue(SMILE_RIGHT),
                    tuning.triggerThreshold,
                    tuning.directionMargin,
                    EyeGestureEvent.SMILE_LEFT_PREV,
                    EyeGestureEvent.SMILE_RIGHT_NEXT,
                )?.let { add(it) }
            }
            if (cheekEnabled) {
                directionalCandidate(
                    deltas.getValue(CHEEK_LIFT_LEFT),
                    deltas.getValue(CHEEK_LIFT_RIGHT),
                    tuning.cheekTriggerThreshold,
                    tuning.cheekDirectionMargin,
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
        triggerThreshold: Float,
        directionMargin: Float,
        leftEvent: EyeGestureEvent,
        rightEvent: EyeGestureEvent,
    ): GestureCandidate? {
        val difference = rightValue - leftValue
        val strength = abs(difference)
        if (maxOf(leftValue, rightValue) < triggerThreshold ||
            strength < directionMargin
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
            neutralBand = 0.08f,
            driftRecoveryBand = 0.115f,
            driftRecoveryMs = 550L,
            smoothingAlpha = 0.65f,
            minHoldMs = 80L,
            cooldownMs = 300L,
            directionMargin = 0.07f,
            winkClosedThreshold = 0.48f,
            winkOpenThreshold = 0.50f,
            winkAsymmetryMin = 0.22f,
            winkMinHoldMs = 80L,
            winkCooldownMs = 250L,
            cheekTriggerThreshold = 0.11f,
            cheekNeutralBand = 0.055f,
            cheekDirectionMargin = 0.055f,
            cheekMinHoldMs = 90L,
        )
        ReaderEyeSensitivity.BALANCED -> GestureTuning(
            triggerThreshold = 0.20f,
            neutralBand = 0.11f,
            driftRecoveryBand = 0.15f,
            driftRecoveryMs = 600L,
            smoothingAlpha = 0.50f,
            minHoldMs = 120L,
            cooldownMs = 380L,
            directionMargin = 0.10f,
            winkClosedThreshold = 0.42f,
            winkOpenThreshold = 0.55f,
            winkAsymmetryMin = 0.28f,
            winkMinHoldMs = 110L,
            winkCooldownMs = 300L,
            cheekTriggerThreshold = 0.15f,
            cheekNeutralBand = 0.075f,
            cheekDirectionMargin = 0.075f,
            cheekMinHoldMs = 115L,
        )
        ReaderEyeSensitivity.PRECISE -> GestureTuning(
            triggerThreshold = 0.28f,
            neutralBand = 0.15f,
            driftRecoveryBand = 0.21f,
            driftRecoveryMs = 650L,
            smoothingAlpha = 0.38f,
            minHoldMs = 160L,
            cooldownMs = 520L,
            directionMargin = 0.14f,
            winkClosedThreshold = 0.34f,
            winkOpenThreshold = 0.62f,
            winkAsymmetryMin = 0.34f,
            winkMinHoldMs = 150L,
            winkCooldownMs = 380L,
            cheekTriggerThreshold = 0.22f,
            cheekNeutralBand = 0.105f,
            cheekDirectionMargin = 0.105f,
            cheekMinHoldMs = 150L,
        )
    }

    private companion object {
        const val MAX_BASELINE_DRIFT = 0.25f
        const val MAX_SETTLE_VELOCITY = 0.05f
        const val IDLE_DRIFT_ADAPT_WEIGHT = 0.015f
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

    /** Clamped inter-word horizontal gap in dp for FlowRow word rendering. */
    fun computeWordGapDp(wordSpacingDp: Float): Float =
        wordSpacingDp.coerceIn(
            com.example.data.model.ReaderPreferences.MIN_WORD_SPACING_DP,
            com.example.data.model.ReaderPreferences.MAX_WORD_SPACING_DP,
        )

    /**
     * Extra letter spacing in sp applied ONLY to space characters in prose blocks.
     * Returns 0f at or below default so normal reading keeps native font spacing untouched.
     */
    fun computeExtraSpaceSp(wordSpacingDp: Float): Float {
        val clamped = computeWordGapDp(wordSpacingDp)
        val delta = clamped - com.example.data.model.ReaderPreferences.DEFAULT_WORD_SPACING_DP
        return if (delta <= 0f) 0f else delta * 0.65f
    }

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

    /** Records approximate reading time when leaving a block early without altering best completion record. */
    fun recordPartialBlockExit(
        existing: ReaderBlockStats,
        elapsedMs: Long,
    ): ReaderBlockStats {
        val safeElapsed = elapsedMs.coerceAtLeast(0L)
        if (safeElapsed < 1000L) return existing
        return existing.copy(lastAttemptMs = safeElapsed)
    }

    /** Compact rounded-seconds label shown discreetly at the bottom of a read paragraph (e.g. "60 s"). */
    fun formatParagraphDuration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000.0).roundToLong()
        return "$totalSeconds s"
    }

    /**
     * Computes vertical scroll adjustment in pixels for a visible active paragraph in continuous mode.
     * - Smooth-follow mode keeps the viewport calm inside a comfortable reading band and glides gently
     *   rather than pulling every newly active block straight to the top edge.
     * - Normal mode still glides smoothly with slight top breathing room instead of an abrupt snap.
     */
    fun computeContinuousScrollDeltaPx(
        itemTopPx: Int,
        itemHeightPx: Int,
        viewportStartPx: Int,
        viewportEndPx: Int,
        smoothFollowEnabled: Boolean,
    ): Float {
        val viewportHeight = (viewportEndPx - viewportStartPx).coerceAtLeast(1)
        val itemBottom = itemTopPx + itemHeightPx.coerceAtLeast(0)
        return if (smoothFollowEnabled) {
            val topComfort = viewportStartPx + (viewportHeight * 0.10f).toInt()
            val bottomComfort = viewportStartPx + (viewportHeight * 0.70f).toInt()
            val bottomGuard = viewportEndPx - (viewportHeight * 0.08f).toInt()
            val desiredDownTop = viewportStartPx + (viewportHeight * 0.30f).toInt()
            when {
                itemBottom > bottomGuard -> {
                    val isTall = itemHeightPx > (viewportHeight * 0.70f).toInt()
                    val targetTop = if (isTall) {
                        viewportStartPx + (viewportHeight * 0.10f).toInt()
                    } else {
                        desiredDownTop
                    }
                    (itemTopPx - targetTop).toFloat().coerceAtLeast(0f)
                }
                itemTopPx > bottomComfort ->
                    (itemTopPx - (viewportStartPx + (viewportHeight * 0.40f).toInt())).toFloat()
                itemTopPx < topComfort ->
                    (itemTopPx - topComfort).toFloat()
                else -> 0f
            }
        } else {
            val normalTop = viewportStartPx + (viewportHeight * 0.08f).toInt()
            val delta = itemTopPx - normalTop
            if (kotlin.math.abs(delta) > 8) delta.toFloat() else 0f
        }
    }
}
