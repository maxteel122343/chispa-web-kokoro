package com.example.data.reader

import com.example.data.model.ReaderBlockStats
import com.example.data.model.ReaderEyeSensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderWordEngineTest {

    @Test
    fun `iris landmarks produce signed gaze without relying on head movement`() {
        fun landmarks(irisRatio: Float): List<EyeTrackingLandmark> =
            MutableList(478) { EyeTrackingLandmark(0.5f, 0.5f) }.apply {
                this[33] = EyeTrackingLandmark(0.30f, 0.5f)
                this[133] = EyeTrackingLandmark(0.40f, 0.5f)
                this[468] = EyeTrackingLandmark(0.30f + 0.10f * irisRatio, 0.5f)
                this[362] = EyeTrackingLandmark(0.60f, 0.5f)
                this[263] = EyeTrackingLandmark(0.70f, 0.5f)
                this[473] = EyeTrackingLandmark(0.60f + 0.10f * irisRatio, 0.5f)
            }

        assertTrue(EyeGazeEstimator.estimate(landmarks(0.25f), emptyMap()) > 0f)
        assertTrue(EyeGazeEstimator.estimate(landmarks(0.75f), emptyMap()) < 0f)
        assertEquals(0f, EyeGazeEstimator.estimate(emptyList(), emptyMap()), 0f)
        assertTrue(
            EyeGazeEstimator.estimate(
                emptyList(),
                mapOf("eyeLookOutRight" to 0.8f),
            ) > 0f,
        )
        assertEquals(
            0f,
            EyeGazeEstimator.estimate(
                emptyList(),
                mapOf("eyeLookOutRight" to 0.8f, "eyeLookOutLeft" to 0.8f),
            ),
            0f,
        )
    }

    @Test
    fun `high sensitivity accepts a subtle gaze that precise sensitivity filters out`() {
        fun detects(preset: ReaderEyeSensitivity): Boolean {
            val machine = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = true)
            machine.setSensitivity(preset)
            machine.calibrate(
                listOf(
                    EyeTrackingSample(
                        timestampMs = 0L,
                        gazeX = 0f,
                        leftEyeOpenProb = 0.95f,
                        rightEyeOpenProb = 0.95f,
                    ),
                ),
            )
            return listOf(100L, 160L, 240L, 320L).any { timestamp ->
                machine.processSample(
                    EyeTrackingSample(
                        timestampMs = timestamp,
                        gazeX = 0.2f,
                        leftEyeOpenProb = 0.95f,
                        rightEyeOpenProb = 0.95f,
                    ),
                ) == EyeGestureEvent.GAZE_RIGHT_NEXT
            }
        }

        assertTrue(detects(ReaderEyeSensitivity.HIGH))
        assertFalse(detects(ReaderEyeSensitivity.PRECISE))
    }

    @Test
    fun `asymmetric facial gestures are directional while symmetric expressions are ignored`() {
        val directional = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = false)
        directional.setGestureConfig(
            winkEnabled = false,
            gazeEnabled = false,
            browEnabled = true,
            smileEnabled = false,
            cheekEnabled = false,
        )
        directional.calibrate(
            listOf(
                EyeTrackingSample(
                    timestampMs = 0L,
                    gazeX = 0f,
                    leftEyeOpenProb = 0.95f,
                    rightEyeOpenProb = 0.95f,
                    browFurrowLeft = 0.05f,
                    browFurrowRight = 0.05f,
                ),
            ),
        )

        assertNull(
            directional.processSample(
                EyeTrackingSample(
                    timestampMs = 100L,
                    gazeX = 0f,
                    leftEyeOpenProb = 0.95f,
                    rightEyeOpenProb = 0.95f,
                    browFurrowRight = 0.8f,
                ),
            ),
        )
        assertEquals(
            EyeGestureEvent.BROW_FURROW_RIGHT_NEXT,
            directional.processSample(
                EyeTrackingSample(
                    timestampMs = 220L,
                    gazeX = 0f,
                    leftEyeOpenProb = 0.95f,
                    rightEyeOpenProb = 0.95f,
                    browFurrowRight = 0.8f,
                ),
            ),
        )

        val symmetric = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = false)
        symmetric.setGestureConfig(
            winkEnabled = false,
            gazeEnabled = false,
            browEnabled = true,
            smileEnabled = false,
            cheekEnabled = false,
        )
        symmetric.calibrate(
            listOf(
                EyeTrackingSample(
                    timestampMs = 0L,
                    gazeX = 0f,
                    leftEyeOpenProb = 0.95f,
                    rightEyeOpenProb = 0.95f,
                ),
            ),
        )
        listOf(100L, 220L, 340L).forEach { timestamp ->
            assertNull(
                symmetric.processSample(
                    EyeTrackingSample(
                        timestampMs = timestamp,
                        gazeX = 0f,
                        leftEyeOpenProb = 0.95f,
                        rightEyeOpenProb = 0.95f,
                        browFurrowLeft = 0.8f,
                        browFurrowRight = 0.8f,
                    ),
                ),
            )
        }
    }

    @Test
    fun `scoring adds +1 on intentional advance before timeout, -1 on timeout, 0 when paused`() {
        assertEquals(1, ReaderWordEngine.scoreDeltaOnAdvance(autoAdvanceEnabled = true, isPaused = false, isIntentional = true, timedOut = false))
        assertEquals(-1, ReaderWordEngine.scoreDeltaOnAdvance(autoAdvanceEnabled = true, isPaused = false, isIntentional = false, timedOut = true))
        assertEquals(0, ReaderWordEngine.scoreDeltaOnAdvance(autoAdvanceEnabled = true, isPaused = true, isIntentional = true, timedOut = false))
        assertEquals(0, ReaderWordEngine.scoreDeltaOnAdvance(autoAdvanceEnabled = true, isPaused = true, isIntentional = false, timedOut = true))
        assertEquals(0, ReaderWordEngine.scoreDeltaOnAdvance(autoAdvanceEnabled = false, isPaused = false, isIntentional = true, timedOut = false))
    }

    @Test
    fun `block stats preserve record unless new attempt is faster and increment repetitions on repeat`() {
        val initial = ReaderBlockStats(blockKey = "doc::0::1")
        val afterFirst = ReaderWordEngine.recordAttemptCompletion(initial, 50_000L)
        assertEquals(50_000L, afterFirst.lastAttemptMs)
        assertEquals(50_000L, afterFirst.bestRecordMs)

        val afterRepeat1 = ReaderWordEngine.recordRepeatStart(afterFirst)
        assertEquals(1, afterRepeat1.repetitions)
        assertEquals(50_000L, afterRepeat1.lastAttemptMs)
        assertEquals(50_000L, afterRepeat1.bestRecordMs)

        val afterSlower = ReaderWordEngine.recordAttemptCompletion(afterRepeat1, 62_000L)
        assertEquals(62_000L, afterSlower.lastAttemptMs)
        assertEquals(50_000L, afterSlower.bestRecordMs)

        val afterFaster = ReaderWordEngine.recordAttemptCompletion(ReaderWordEngine.recordRepeatStart(afterSlower), 40_000L)
        assertEquals(40_000L, afterFaster.lastAttemptMs)
        assertEquals(40_000L, afterFaster.bestRecordMs)
        assertEquals(2, afterFaster.repetitions)
        assertEquals(
            "Último: 40 s · Recorde: 40 s · 2 repetições",
            ReaderWordEngine.formatBlockStatsSummary(afterFaster),
        )
    }

    @Test
    fun `eye gesture state machine enforces calibration, one word per gesture, and return to neutral`() {
        val sm = EyeGestureStateMachine(winkEnabled = true, gazeEnabled = true)
        // Uncalibrated ignores gestures.
        assertNull(sm.processSample(EyeTrackingSample(0L, gazeX = 0.8f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.9f)))

        assertTrue(sm.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0.05f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f))))

        // Gaze right held past minHoldMs triggers exactly once.
        assertNull(sm.processSample(EyeTrackingSample(100L, gazeX = 0.6f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.9f)))
        val gazeRight = sm.processSample(EyeTrackingSample(320L, gazeX = 0.6f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.9f))
        assertEquals(EyeGestureEvent.GAZE_RIGHT_NEXT, gazeRight)

        // Holding gaze right MUST NOT trigger a second word.
        assertNull(sm.processSample(EyeTrackingSample(800L, gazeX = 0.65f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.9f)))

        // Filtering requires several neutral frames before the next gesture is re-armed.
        listOf(900L, 950L, 1000L).forEach { timestamp ->
            assertNull(
                sm.processSample(
                    EyeTrackingSample(
                        timestamp,
                        gazeX = 0.05f,
                        leftEyeOpenProb = 0.9f,
                        rightEyeOpenProb = 0.9f,
                    ),
                ),
            )
        }

        // Left wink triggers previous word.
        assertNull(sm.processSample(EyeTrackingSample(1050L, gazeX = 0.05f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.9f)))
        val winkLeft = sm.processSample(EyeTrackingSample(1270L, gazeX = 0.05f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.9f))
        assertNotNull(winkLeft)
        assertEquals(EyeGestureEvent.WINK_LEFT_PREV, winkLeft)
    }

    @Test
    fun `default wink-only mode ignores head yaw and gazeX extremes completely`() {
        val sm = EyeGestureStateMachine()
        sm.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))

        // Even extreme head turn / gazeX must NOT trigger any gesture when gazeEnabled == false.
        assertNull(sm.processSample(EyeTrackingSample(100L, gazeX = 0.95f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        assertNull(sm.processSample(EyeTrackingSample(450L, gazeX = 0.95f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        assertNull(sm.processSample(EyeTrackingSample(800L, gazeX = -0.95f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        assertNull(sm.processSample(EyeTrackingSample(1150L, gazeX = -0.95f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))

        // Right wink still triggers exactly once even while gazeX is offset.
        assertNull(sm.processSample(EyeTrackingSample(1300L, gazeX = 0.8f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.1f)))
        assertEquals(
            EyeGestureEvent.WINK_RIGHT_NEXT,
            sm.processSample(EyeTrackingSample(1520L, gazeX = 0.8f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.1f)),
        )
    }

    @Test
    fun `disabling wink gesture stops single-eye wink triggers immediately`() {
        val sm = EyeGestureStateMachine()
        sm.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        sm.setGestureConfig(
            winkEnabled = false,
            gazeEnabled = false,
            browEnabled = false,
            smileEnabled = false,
            cheekEnabled = false,
        )

        assertNull(sm.processSample(EyeTrackingSample(100L, gazeX = 0f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.05f)))
        assertNull(sm.processSample(EyeTrackingSample(400L, gazeX = 0f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.05f)))
    }

    @Test
    fun `simultaneous blink of both eyes is ignored`() {
        val sm = EyeGestureStateMachine()
        sm.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        assertNull(sm.processSample(EyeTrackingSample(100L, gazeX = 0f, leftEyeOpenProb = 0.05f, rightEyeOpenProb = 0.05f)))
        assertNull(sm.processSample(EyeTrackingSample(400L, gazeX = 0f, leftEyeOpenProb = 0.05f, rightEyeOpenProb = 0.05f)))
    }
}
