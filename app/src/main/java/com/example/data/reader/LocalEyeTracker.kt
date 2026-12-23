package com.example.data.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.ReaderEyeSensitivity
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class EyeTrackingUiStatus {
    OFF,
    STARTING,
    CALIBRATING,
    ACTIVE,
    ERROR,
}

data class EyeTrackingSnapshot(
    val status: EyeTrackingUiStatus = EyeTrackingUiStatus.OFF,
    val calibrationCollected: Int = 0,
    val calibrationTotal: Int = LocalEyeTracker.CALIBRATION_SAMPLE_COUNT,
    val faceDetected: Boolean = false,
    val lastGestureLabel: String? = null,
    val errorMessage: String? = null,
)

/**
 * Processes CameraX frames locally with MediaPipe Face Landmarker.
 *
 * Iris landmarks and gaze blendshapes are used for horizontal eye movement; head pose is not
 * used as a gaze substitute. Frames and model results remain in memory and are never uploaded.
 */
class LocalEyeTracker(
    private val context: Context,
    private val onStatus: (EyeTrackingSnapshot) -> Unit,
    private val onGesture: (EyeGestureEvent) -> Unit,
    private val onPreviewFrame: ((Bitmap?) -> Unit)? = null,
) {
    companion object {
        const val CALIBRATION_SAMPLE_COUNT: Int = 12
        private const val FACE_MODEL_ASSET = "face_landmarker.task"
        private const val PREVIEW_INTERVAL_MS = 100L
        private const val PREVIEW_MAX_WIDTH_PX = 180
    }

    private val stateMachine = EyeGestureStateMachine(
        winkEnabled = true,
        gazeEnabled = false,
    )
    private val calibrationSamples = mutableListOf<EyeTrackingSample>()
    private val isRunning = AtomicBoolean(false)
    private val sessionGeneration = AtomicInteger(0)
    private val mainExecutor by lazy { ContextCompat.getMainExecutor(context.applicationContext) }

    @Volatile
    private var analysisExecutor: ExecutorService? = null
    @Volatile
    private var detector: FaceLandmarker? = null
    @Volatile
    private var cameraProvider: ProcessCameraProvider? = null
    @Volatile
    private var imageAnalysis: ImageAnalysis? = null
    @Volatile
    private var lastFaceDetectedState: Boolean? = null
    @Volatile
    private var lastInferenceTimestampMs = 0L
    @Volatile
    private var previewEnabled = false
    @Volatile
    private var lastPreviewTimestampMs = 0L

    fun setPreviewEnabled(enabled: Boolean) {
        previewEnabled = enabled
        if (!enabled) {
            lastPreviewTimestampMs = 0L
            mainExecutor.execute { onPreviewFrame?.invoke(null) }
        }
    }

    fun setGestureConfig(
        winkEnabled: Boolean,
        gazeEnabled: Boolean,
        browEnabled: Boolean,
        smileEnabled: Boolean,
        cheekEnabled: Boolean,
    ) {
        stateMachine.setGestureConfig(
            winkEnabled = winkEnabled,
            gazeEnabled = gazeEnabled,
            browEnabled = browEnabled,
            smileEnabled = smileEnabled,
            cheekEnabled = cheekEnabled,
        )
    }

    fun setSensitivity(sensitivity: ReaderEyeSensitivity) {
        stateMachine.setSensitivity(sensitivity)
    }

    fun start(lifecycleOwner: LifecycleOwner) {
        if (!isRunning.compareAndSet(false, true)) return

        val generation = sessionGeneration.incrementAndGet()
        resetCalibrationInternal(resetTimestamp = true)
        emitStatus(EyeTrackingSnapshot(status = EyeTrackingUiStatus.STARTING))

        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "chispa-eye-tracker").apply { isDaemon = true }
        }
        analysisExecutor = executor

        executor.execute {
            try {
                if (!isCurrentSession(generation)) return@execute
                val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                    .setBaseOptions(
                        BaseOptions.builder()
                            .setModelAssetPath(FACE_MODEL_ASSET)
                            .build(),
                    )
                    .setRunningMode(RunningMode.VIDEO)
                    .setNumFaces(1)
                    .setMinFaceDetectionConfidence(0.4f)
                    .setMinFacePresenceConfidence(0.4f)
                    .setMinTrackingConfidence(0.4f)
                    .setOutputFaceBlendshapes(true)
                    .build()
                val faceLandmarker = FaceLandmarker.createFromOptions(
                    context.applicationContext,
                    options,
                )
                if (!isCurrentSession(generation)) {
                    faceLandmarker.close()
                    return@execute
                }
                detector = faceLandmarker

                val providerFuture = ProcessCameraProvider.getInstance(context.applicationContext)
                providerFuture.addListener(
                    {
                        if (!isCurrentSession(generation)) return@addListener
                        try {
                            val provider = providerFuture.get()
                            cameraProvider = provider
                            val selector = when {
                                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                else -> throw IllegalStateException(
                                    "Câmera frontal não encontrada neste dispositivo.",
                                )
                            }

                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                                .build()
                                .also { useCase ->
                                    useCase.setAnalyzer(executor) { imageProxy ->
                                    analyzeFrame(imageProxy, faceLandmarker, generation)
                                    }
                                }
                            imageAnalysis = analysis

                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, analysis)
                            emitStatus(
                                EyeTrackingSnapshot(
                                    status = EyeTrackingUiStatus.CALIBRATING,
                                    calibrationCollected = 0,
                                    calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                                ),
                            )
                        } catch (error: Exception) {
                            fail(error, generation)
                        }
                    },
                    mainExecutor,
                )
            } catch (error: Exception) {
                fail(error, generation)
            }
        }
    }

    fun recalibrate() {
        if (!isRunning.get()) return
        synchronized(calibrationSamples) {
            // Keep MediaPipe video timestamps monotonic across recalibration.
            resetCalibrationInternal(resetTimestamp = false)
        }
        emitStatus(
            EyeTrackingSnapshot(
                status = EyeTrackingUiStatus.CALIBRATING,
                calibrationCollected = 0,
                calibrationTotal = CALIBRATION_SAMPLE_COUNT,
            ),
        )
    }

    fun stop() {
        if (!isRunning.compareAndSet(true, false)) return
        sessionGeneration.incrementAndGet()

        val analysis = imageAnalysis
        imageAnalysis = null
        val provider = cameraProvider
        cameraProvider = null
        val activeDetector = detector
        detector = null
        val executor = analysisExecutor
        analysisExecutor = null

        analysis?.clearAnalyzer()
        mainExecutor.execute {
            if (analysis != null) {
                provider?.unbind(analysis)
            }
        }
        if (executor != null) {
            try {
                executor.execute { activeDetector?.close() }
                executor.shutdown()
            } catch (_: java.util.concurrent.RejectedExecutionException) {
                activeDetector?.close()
                executor.shutdown()
            }
        } else {
            activeDetector?.close()
        }
        synchronized(calibrationSamples) {
            resetCalibrationInternal(resetTimestamp = true)
        }
        mainExecutor.execute { onPreviewFrame?.invoke(null) }
        emitStatus(EyeTrackingSnapshot(status = EyeTrackingUiStatus.OFF))
    }

    private fun resetCalibrationInternal(resetTimestamp: Boolean) {
        calibrationSamples.clear()
        stateMachine.reset()
        lastFaceDetectedState = null
        lastPreviewTimestampMs = 0L
        if (resetTimestamp) {
            lastInferenceTimestampMs = 0L
        }
    }

    private fun analyzeFrame(
        imageProxy: ImageProxy,
        faceLandmarker: FaceLandmarker,
        generation: Int,
    ) {
        var rawBitmap: Bitmap? = null
        var uprightBitmap: Bitmap? = null
        try {
            if (!isCurrentSession(generation)) return

            val nowMs = SystemClock.uptimeMillis()
            val timestampMs = maxOf(nowMs, lastInferenceTimestampMs + 1L)
            lastInferenceTimestampMs = timestampMs

            val inputBitmap = imageProxy.toBitmap()
            rawBitmap = inputBitmap
            val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()
            val orientedBitmap = if (rotation == 0f) {
                inputBitmap
            } else {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(
                    inputBitmap,
                    0,
                    0,
                    inputBitmap.width,
                    inputBitmap.height,
                    matrix,
                    true,
                )
            }
            uprightBitmap = orientedBitmap

            if (previewEnabled && onPreviewFrame != null &&
                timestampMs - lastPreviewTimestampMs >= PREVIEW_INTERVAL_MS
            ) {
                lastPreviewTimestampMs = timestampMs
                val previewCopy = createMirroredPreviewBitmap(orientedBitmap)
                if (previewCopy != null) {
                    mainExecutor.execute {
                        if (previewEnabled && isCurrentSession(generation)) {
                            onPreviewFrame.invoke(previewCopy)
                        }
                    }
                }
            }

            val result = faceLandmarker.detectForVideo(
                BitmapImageBuilder(orientedBitmap).build(),
                timestampMs,
            )
            if (!isCurrentSession(generation)) return
            val faceLandmarks = result.faceLandmarks().firstOrNull()
            if (faceLandmarks == null) {
                handleNoFace(generation)
                return
            }

            val landmarks = faceLandmarks.map { EyeTrackingLandmark(it.x(), it.y()) }
            val blendshapes = mutableMapOf<String, Float>()
            val blendshapeGroups = result.faceBlendshapes()
            if (blendshapeGroups.isPresent) {
                blendshapeGroups.get().firstOrNull()?.forEach { category ->
                    blendshapes[category.categoryName()] = category.score()
                }
            }
            handleFace(generation, timestampMs, landmarks, blendshapes)
        } catch (error: Exception) {
            if (isCurrentSession(generation)) fail(error, generation)
        } finally {
            if (uprightBitmap != null && uprightBitmap !== rawBitmap) {
                uprightBitmap.recycle()
            }
            rawBitmap?.recycle()
            imageProxy.close()
        }
    }

    private fun createMirroredPreviewBitmap(source: Bitmap): Bitmap? {
        if (source.width <= 0 || source.height <= 0) return null
        val scale = (PREVIEW_MAX_WIDTH_PX.toFloat() / source.width.toFloat()).coerceAtMost(1f)
        val matrix = Matrix().apply {
            // Mirror horizontally for natural selfie preview orientation.
            postScale(-scale, scale)
            postTranslate(source.width * scale, 0f)
        }
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return runCatching {
            val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            canvas.drawBitmap(source, matrix, null)
            out
        }.getOrNull()
    }

    private fun handleNoFace(generation: Int) {
        if (!isCurrentSession(generation)) return
        stateMachine.onFaceLost()
        if (lastFaceDetectedState == false) return
        lastFaceDetectedState = false
        val calibrated = stateMachine.isCalibrated()
        emitStatus(
            EyeTrackingSnapshot(
                status = if (calibrated) EyeTrackingUiStatus.ACTIVE else EyeTrackingUiStatus.CALIBRATING,
                calibrationCollected = if (calibrated) {
                    CALIBRATION_SAMPLE_COUNT
                } else {
                    synchronized(calibrationSamples) { calibrationSamples.size }
                },
                calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                faceDetected = false,
            ),
        )
    }

    private fun handleFace(
        generation: Int,
        timestampMs: Long,
        landmarks: List<EyeTrackingLandmark>,
        blendshapes: Map<String, Float>,
    ) {
        if (!isCurrentSession(generation)) return
        val sample = EyeTrackingSample(
            timestampMs = timestampMs,
            gazeX = EyeGazeEstimator.estimate(landmarks, blendshapes),
            leftEyeOpenProb = 1f - (blendshapes["eyeBlinkLeft"] ?: 0f),
            rightEyeOpenProb = 1f - (blendshapes["eyeBlinkRight"] ?: 0f),
            browRaiseLeft = blendshapes["browOuterUpLeft"] ?: 0f,
            browRaiseRight = blendshapes["browOuterUpRight"] ?: 0f,
            browFurrowLeft = blendshapes["browDownLeft"] ?: 0f,
            browFurrowRight = blendshapes["browDownRight"] ?: 0f,
            smileLeft = blendshapes["mouthSmileLeft"] ?: 0f,
            smileRight = blendshapes["mouthSmileRight"] ?: 0f,
            cheekLiftLeft = blendshapes["cheekSquintLeft"] ?: 0f,
            cheekLiftRight = blendshapes["cheekSquintRight"] ?: 0f,
        )

        if (!stateMachine.isCalibrated()) {
            val bothEyesOpen = sample.leftEyeOpenProb >= 0.65f &&
                sample.rightEyeOpenProb >= 0.65f
            if (!bothEyesOpen) return

            val collected: Int
            val finished: Boolean
            synchronized(calibrationSamples) {
                calibrationSamples.add(sample)
                collected = calibrationSamples.size
                finished = collected >= CALIBRATION_SAMPLE_COUNT
                if (finished) {
                    stateMachine.calibrate(calibrationSamples)
                }
            }
            lastFaceDetectedState = true
            emitStatus(
                EyeTrackingSnapshot(
                    status = if (finished) EyeTrackingUiStatus.ACTIVE else EyeTrackingUiStatus.CALIBRATING,
                    calibrationCollected = collected.coerceAtMost(CALIBRATION_SAMPLE_COUNT),
                    calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                    faceDetected = true,
                ),
            )
            return
        }

        val event = stateMachine.processSample(sample)
        if (event != null) {
            val label = when (event) {
                EyeGestureEvent.GAZE_RIGHT_NEXT -> "Olhar direita (+1)"
                EyeGestureEvent.GAZE_LEFT_PREV -> "Olhar esquerda (-1)"
                EyeGestureEvent.WINK_RIGHT_NEXT -> "Piscada direita (+1)"
                EyeGestureEvent.WINK_LEFT_PREV -> "Piscada esquerda (-1)"
                EyeGestureEvent.BROW_RAISE_RIGHT_NEXT -> "Sobrancelha direita (+1)"
                EyeGestureEvent.BROW_RAISE_LEFT_PREV -> "Sobrancelha esquerda (-1)"
                EyeGestureEvent.BROW_FURROW_RIGHT_NEXT -> "Franzir direita (+1)"
                EyeGestureEvent.BROW_FURROW_LEFT_PREV -> "Franzir esquerda (-1)"
                EyeGestureEvent.SMILE_RIGHT_NEXT -> "Sorriso direito (+1)"
                EyeGestureEvent.SMILE_LEFT_PREV -> "Sorriso esquerdo (-1)"
                EyeGestureEvent.CHEEK_LIFT_RIGHT_NEXT -> "Bochecha direita (+1)"
                EyeGestureEvent.CHEEK_LIFT_LEFT_PREV -> "Bochecha esquerda (-1)"
            }
            lastFaceDetectedState = true
            emitStatus(
                EyeTrackingSnapshot(
                    status = EyeTrackingUiStatus.ACTIVE,
                    calibrationCollected = CALIBRATION_SAMPLE_COUNT,
                    calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                    faceDetected = true,
                    lastGestureLabel = label,
                ),
            )
            mainExecutor.execute {
                if (isCurrentSession(generation)) onGesture(event)
            }
        } else if (lastFaceDetectedState != true) {
            lastFaceDetectedState = true
            emitStatus(
                EyeTrackingSnapshot(
                    status = EyeTrackingUiStatus.ACTIVE,
                    calibrationCollected = CALIBRATION_SAMPLE_COUNT,
                    calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                    faceDetected = true,
                ),
            )
        }
    }

    private fun fail(error: Exception, generation: Int) {
        if (!isCurrentSession(generation)) return
        val message = error.message ?: "Não foi possível iniciar o rastreamento ocular."
        stop()
        emitStatus(
            EyeTrackingSnapshot(
                status = EyeTrackingUiStatus.ERROR,
                errorMessage = message,
            ),
        )
    }

    private fun isCurrentSession(generation: Int): Boolean =
        isRunning.get() && sessionGeneration.get() == generation

    private fun emitStatus(snapshot: EyeTrackingSnapshot) {
        mainExecutor.execute {
            onStatus(snapshot)
        }
    }
}
