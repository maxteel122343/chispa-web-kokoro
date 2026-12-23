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

    @Test
    fun `word spacing defaults to normal, clamps bounds, and only adds prose space above default`() {
        val defaults = com.example.data.model.ReaderPreferences()
        assertEquals(com.example.data.model.ReaderPreferences.DEFAULT_WORD_SPACING_DP, defaults.wordSpacingDp, 0.001f)
        assertEquals(4f, ReaderWordEngine.computeWordGapDp(defaults.wordSpacingDp), 0.001f)
        assertEquals(0f, ReaderWordEngine.computeExtraSpaceSp(defaults.wordSpacingDp), 0.001f)
        assertEquals(0f, ReaderWordEngine.computeExtraSpaceSp(2f), 0.001f)
        assertTrue(ReaderWordEngine.computeExtraSpaceSp(10f) > 0f)
        assertEquals(
            com.example.data.model.ReaderPreferences.MIN_WORD_SPACING_DP,
            ReaderWordEngine.computeWordGapDp(-5f),
            0.001f,
        )
        assertEquals(
            com.example.data.model.ReaderPreferences.MAX_WORD_SPACING_DP,
            ReaderWordEngine.computeWordGapDp(50f),
            0.001f,
        )

        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val legacyDecoded = json.decodeFromString<com.example.data.model.ReaderPreferences>("""{"fontSizeSp":19.0}""")
        assertEquals(com.example.data.model.ReaderPreferences.DEFAULT_WORD_SPACING_DP, legacyDecoded.wordSpacingDp, 0.001f)
        val saved = defaults.copy(wordSpacingDp = 9f)
        val roundTrip = json.decodeFromString<com.example.data.model.ReaderPreferences>(
            json.encodeToString(com.example.data.model.ReaderPreferences.serializer(), saved),
        )
        assertEquals(9f, roundTrip.wordSpacingDp, 0.001f)
    }

    @Test
    fun `multiple consecutive right and left gaze gestures fire without needing restart`() {
        val sm = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = true)
        sm.setSensitivity(ReaderEyeSensitivity.BALANCED)
        sm.calibrate(List(12) { idx -> EyeTrackingSample(idx * 30L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f) })

        var t = 500L
        val fired = mutableListOf<EyeGestureEvent>()
        fun feed(gazeX: Float, count: Int = 5, stepMs: Long = 60L, eyeOpen: Float = 0.92f) {
            repeat(count) {
                t += stepMs
                sm.processSample(
                    EyeTrackingSample(
                        timestampMs = t,
                        gazeX = gazeX,
                        leftEyeOpenProb = eyeOpen,
                        rightEyeOpenProb = eyeOpen,
                    ),
                )?.let(fired::add)
            }
        }

        // 3 consecutive right gazes separated by neutral return.
        repeat(3) {
            feed(0.45f)
            feed(0.0f)
        }
        // 2 consecutive left gazes separated by neutral return.
        repeat(2) {
            feed(-0.45f)
            feed(0.0f)
        }

        assertEquals(
            listOf(
                EyeGestureEvent.GAZE_RIGHT_NEXT,
                EyeGestureEvent.GAZE_RIGHT_NEXT,
                EyeGestureEvent.GAZE_RIGHT_NEXT,
                EyeGestureEvent.GAZE_LEFT_PREV,
                EyeGestureEvent.GAZE_LEFT_PREV,
            ),
            fired,
        )
    }

    @Test
    fun `gaze unlocks after direct swing to opposite direction without dwelling at zero`() {
        val sm = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = true)
        sm.setSensitivity(ReaderEyeSensitivity.BALANCED)
        sm.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))

        val events = mutableListOf<EyeGestureEvent>()
        var t = 100L
        repeat(6) {
            t += 60L
            sm.processSample(EyeTrackingSample(t, gazeX = 0.45f, leftEyeOpenProb = 0.92f, rightEyeOpenProb = 0.92f))?.let(events::add)
        }
        // Swing directly to left without pausing at 0f.
        repeat(10) {
            t += 60L
            sm.processSample(EyeTrackingSample(t, gazeX = -0.45f, leftEyeOpenProb = 0.92f, rightEyeOpenProb = 0.92f))?.let(events::add)
        }
        assertEquals(listOf(EyeGestureEvent.GAZE_RIGHT_NEXT, EyeGestureEvent.GAZE_LEFT_PREV), events)
    }

    @Test
    fun `drift recovery unlocks gaze when resting posture shifts slightly while active hold stays locked`() {
        val sm = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = true)
        sm.setSensitivity(ReaderEyeSensitivity.BALANCED)
        sm.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))

        var t = 100L
        val events = mutableListOf<EyeGestureEvent>()
        fun feed(gazeX: Float, count: Int, stepMs: Long = 60L) {
            repeat(count) {
                t += stepMs
                sm.processSample(EyeTrackingSample(t, gazeX = gazeX, leftEyeOpenProb = 0.90f, rightEyeOpenProb = 0.90f))?.let(events::add)
            }
        }

        // First right gaze fires once, and holding active gaze must NOT fire again.
        feed(0.50f, count = 20)
        assertEquals(listOf(EyeGestureEvent.GAZE_RIGHT_NEXT), events)

        // Resting gaze settles at +0.13 (outside strict 0.11 neutralBand, inside 0.15 driftRecoveryBand).
        feed(0.13f, count = 16)
        assertEquals(listOf(EyeGestureEvent.GAZE_RIGHT_NEXT), events)

        // Second right gaze MUST fire cleanly after drift recovery.
        feed(0.50f, count = 8)
        assertEquals(listOf(EyeGestureEvent.GAZE_RIGHT_NEXT, EyeGestureEvent.GAZE_RIGHT_NEXT), events)
    }

    @Test
    fun `side gaze tolerates slight eyelid droop and brief face loss without losing calibration`() {
        val sm = EyeGestureStateMachine(winkEnabled = true, gazeEnabled = true)
        sm.setSensitivity(ReaderEyeSensitivity.BALANCED)
        // One outlier sample during calibration should not skew median neutral baseline.
        val cal = MutableList(11) { EyeTrackingSample(it * 20L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f) }
        cal.add(EyeTrackingSample(240L, gazeX = 0.85f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f))
        assertTrue(sm.calibrate(cal))

        // Brief face loss must keep calibration intact.
        sm.onFaceLost()
        assertTrue(sm.isCalibrated())

        // Mild eyelid droop (0.55f) during side gaze still triggers gaze gesture.
        var fired: EyeGestureEvent? = null
        var t = 400L
        repeat(8) {
            t += 60L
            sm.processSample(
                EyeTrackingSample(t, gazeX = 0.42f, leftEyeOpenProb = 0.55f, rightEyeOpenProb = 0.58f),
            )?.let { fired = it }
        }
        assertEquals(EyeGestureEvent.GAZE_RIGHT_NEXT, fired)
    }

    @Test
    fun `natural single-eye winks fire consecutively while symmetric blinks stay ignored`() {
        val balanced = EyeGestureStateMachine(winkEnabled = true, gazeEnabled = false)
        balanced.setSensitivity(ReaderEyeSensitivity.BALANCED)
        balanced.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))

        var t = 100L
        val fired = mutableListOf<EyeGestureEvent>()
        fun feed(left: Float, right: Float, count: Int = 5, stepMs: Long = 50L) {
            repeat(count) {
                t += stepMs
                balanced.processSample(
                    EyeTrackingSample(t, gazeX = 0f, leftEyeOpenProb = left, rightEyeOpenProb = right),
                )?.let(fired::add)
            }
        }

        // Mild symmetric blink (0.35 / 0.35) must be ignored.
        feed(0.35f, 0.35f)
        feed(0.95f, 0.95f)
        assertTrue(fired.isEmpty())

        // Natural right wink with slight left co-contraction.
        feed(0.72f, 0.38f)
        feed(0.92f, 0.92f)
        // Natural left wink with slight right co-contraction.
        feed(0.36f, 0.74f)
        feed(0.92f, 0.92f)
        assertEquals(listOf(EyeGestureEvent.WINK_RIGHT_NEXT, EyeGestureEvent.WINK_LEFT_PREV), fired)

        // High sensitivity accepts stronger co-contraction (0.38 vs 0.62) on single-eye wink.
        val high = EyeGestureStateMachine(winkEnabled = true, gazeEnabled = false)
        high.setSensitivity(ReaderEyeSensitivity.HIGH)
        high.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        var highFired: EyeGestureEvent? = null
        var ht = 100L
        repeat(6) {
            ht += 45L
            high.processSample(
                EyeTrackingSample(ht, gazeX = 0f, leftEyeOpenProb = 0.62f, rightEyeOpenProb = 0.38f),
            )?.let { highFired = it }
        }
        assertEquals(EyeGestureEvent.WINK_RIGHT_NEXT, highFired)
    }

    @Test
    fun `subtle cheek lifts trigger directionally, switch sides directly, and ignore symmetric lifts`() {
        val balanced = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = false)
        balanced.setSensitivity(ReaderEyeSensitivity.BALANCED)
        balanced.setGestureConfig(
            winkEnabled = false,
            gazeEnabled = false,
            browEnabled = false,
            smileEnabled = false,
            cheekEnabled = true,
        )
        balanced.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))

        var t = 100L
        val fired = mutableListOf<EyeGestureEvent>()
        fun feedCheek(left: Float, right: Float, count: Int = 6, stepMs: Long = 50L) {
            repeat(count) {
                t += stepMs
                balanced.processSample(
                    EyeTrackingSample(
                        timestampMs = t,
                        gazeX = 0f,
                        leftEyeOpenProb = 0.95f,
                        rightEyeOpenProb = 0.95f,
                        cheekLiftLeft = left,
                        cheekLiftRight = right,
                    ),
                )?.let(fired::add)
            }
        }

        // Symmetric cheek raise must be ignored.
        feedCheek(0.28f, 0.28f)
        feedCheek(0f, 0f)
        assertTrue(fired.isEmpty())

        // Right cheek lift (~0.19) fires once; direct switch to left cheek lift unlocks & fires without dwelling at 0.
        feedCheek(0.02f, 0.19f)
        feedCheek(0.20f, 0.02f, count = 10)
        assertEquals(listOf(EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT, EyeGestureEvent.CHEEK_LIFT_LEFT_PREV), fired)

        // High sensitivity detects subtler cheek lift (~0.14).
        val high = EyeGestureStateMachine(winkEnabled = false, gazeEnabled = false)
        high.setSensitivity(ReaderEyeSensitivity.HIGH)
        high.setGestureConfig(
            winkEnabled = false,
            gazeEnabled = false,
            browEnabled = false,
            smileEnabled = false,
            cheekEnabled = true,
        )
        high.calibrate(listOf(EyeTrackingSample(0L, gazeX = 0f, leftEyeOpenProb = 0.95f, rightEyeOpenProb = 0.95f)))
        var highFired: EyeGestureEvent? = null
        var ht = 100L
        repeat(6) {
            ht += 45L
            high.processSample(
                EyeTrackingSample(
                    timestampMs = ht,
                    gazeX = 0f,
                    leftEyeOpenProb = 0.95f,
                    rightEyeOpenProb = 0.95f,
                    cheekLiftLeft = 0.01f,
                    cheekLiftRight = 0.14f,
                ),
            )?.let { highFired = it }
        }
        assertEquals(EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT, highFired)
    }

    @Test
    fun `smooth follow scroll keeps comfortable blocks still while gliding near viewport edges`() {
        // Viewport 0..1000. Block in the comfortable middle band should not jump.
        val midDeltaSmooth = ReaderWordEngine.computeContinuousScrollDeltaPx(
            itemTopPx = 320,
            itemHeightPx = 180,
            viewportStartPx = 0,
            viewportEndPx = 1000,
            smoothFollowEnabled = true,
        )
        assertEquals(0f, midDeltaSmooth, 0.01f)

        // Block near the bottom edge glides gently to ~30% from top instead of slamming to y=0.
        val lowerDeltaSmooth = ReaderWordEngine.computeContinuousScrollDeltaPx(
            itemTopPx = 780,
            itemHeightPx = 180,
            viewportStartPx = 0,
            viewportEndPx = 1000,
            smoothFollowEnabled = true,
        )
        assertEquals(480f, lowerDeltaSmooth, 0.01f)

        // Normal mode smoothly shifts toward slight top breathing room (8% = 80px), not hard y=0.
        val normalDelta = ReaderWordEngine.computeContinuousScrollDeltaPx(
            itemTopPx = 320,
            itemHeightPx = 180,
            viewportStartPx = 0,
            viewportEndPx = 1000,
            smoothFollowEnabled = false,
        )
        assertEquals(240f, normalDelta, 0.01f)
    }

    @Test
    fun `partial block exit records approximate time without overwriting faster completion record`() {
        val initial = ReaderBlockStats(blockKey = "doc::2::hash", lastAttemptMs = 42_000L, bestRecordMs = 35_000L)
        // Brief accidental pass (< 1s) is ignored.
        assertEquals(initial, ReaderWordEngine.recordPartialBlockExit(initial, 600L))

        val afterExit = ReaderWordEngine.recordPartialBlockExit(initial, 60_000L)
        assertEquals(60_000L, afterExit.lastAttemptMs)
        assertEquals(35_000L, afterExit.bestRecordMs)
        assertEquals("60 s", ReaderWordEngine.formatParagraphDuration(60_000L))
    }

    @Test
    fun `smooth follow and loop block audio preferences default off and round trip via json`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val legacy = json.decodeFromString<com.example.data.model.ReaderPreferences>("""{"fontSizeSp":18.0}""")
        assertFalse(legacy.smoothFollowReadingEnabled)
        assertFalse(legacy.loopBlockAudioEnabled)

        val enabled = legacy.copy(smoothFollowReadingEnabled = true, loopBlockAudioEnabled = true)
        val roundTrip = json.decodeFromString<com.example.data.model.ReaderPreferences>(
            json.encodeToString(com.example.data.model.ReaderPreferences.serializer(), enabled),
        )
        assertTrue(roundTrip.smoothFollowReadingEnabled)
        assertTrue(roundTrip.loopBlockAudioEnabled)
    }
}
