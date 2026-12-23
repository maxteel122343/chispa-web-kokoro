package com.example.data.reader

import com.example.data.model.ReaderBlockStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderWordEngineTest {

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

        // Return to neutral unlocks next gesture.
        assertNull(sm.processSample(EyeTrackingSample(900L, gazeX = 0.05f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.9f)))

        // Left wink triggers previous word.
        assertNull(sm.processSample(EyeTrackingSample(1000L, gazeX = 0.05f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.9f)))
        val winkLeft = sm.processSample(EyeTrackingSample(1220L, gazeX = 0.05f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.9f))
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
        sm.setGestureConfig(winkEnabled = false, gazeEnabled = false)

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
