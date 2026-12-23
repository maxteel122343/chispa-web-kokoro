package com.example.data.reader

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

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
 * Fully local, privacy-first CameraX + ML Kit Face Detection tracker.
 *
 * - Processes frames strictly in memory via ImageAnalysis (never records, saves, or uploads).
 * - Detects intentional single-eye winks ONLY (right/left eye open probabilities via ML Kit
 *   CLASSIFICATION_MODE_ALL), ignoring simultaneous double-eye blinks.
 * - Head movement/tilt (headEulerAngleY) is intentionally NOT used as a primary control.
 * - Pupil/iris gaze without head turn, asymmetric mouth corner smiles, and asymmetric eyebrow
 *   raises are NOT reliably exposed by ML Kit Face Detection 16.1.7 and require an approved
 *   MediaPipe Face Landmarker dependency + blendshapes model.
 * - Immediately unbinds the camera and closes the detector when stopped or disposed.
 */
class LocalEyeTracker(
    private val context: Context,
    private val onStatus: (EyeTrackingSnapshot) -> Unit,
    private val onGesture: (EyeGestureEvent) -> Unit,
) {
    companion object {
        const val CALIBRATION_SAMPLE_COUNT: Int = 12
    }

    private val stateMachine = EyeGestureStateMachine(
        blinkClosedThreshold = 0.30f,
        blinkOpenThreshold = 0.65f,
        minHoldMs = 170L,
        cooldownMs = 260L,
        winkEnabled = true,
        gazeEnabled = false,
    )

    fun setWinkGesturesEnabled(enabled: Boolean) {
        stateMachine.setGestureConfig(winkEnabled = enabled, gazeEnabled = false)
    }
    private val calibrationSamples = mutableListOf<EyeTrackingSample>()
    private val isRunning = AtomicBoolean(false)
    private val mainExecutor by lazy { ContextCompat.getMainExecutor(context.applicationContext) }

    @Volatile
    private var analysisExecutor: ExecutorService? = null
    @Volatile
    private var detector: FaceDetector? = null
    @Volatile
    private var cameraProvider: ProcessCameraProvider? = null
    @Volatile
    private var imageAnalysis: ImageAnalysis? = null
    @Volatile
    private var lastFaceDetectedState: Boolean? = null

    fun start(lifecycleOwner: LifecycleOwner) {
        if (!isRunning.compareAndSet(false, true)) return

        resetCalibrationInternal()
        emitStatus(EyeTrackingSnapshot(status = EyeTrackingUiStatus.STARTING))

        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "chispa-eye-tracker").apply { isDaemon = true }
        }
        analysisExecutor = executor

        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .build()
        val faceDetector = FaceDetection.getClient(options)
        detector = faceDetector

        val providerFuture = ProcessCameraProvider.getInstance(context.applicationContext)
        providerFuture.addListener(
            {
                if (!isRunning.get()) return@addListener
                runCatching {
                    val provider = providerFuture.get()
                    cameraProvider = provider

                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> throw IllegalStateException("Câmera frontal não encontrada neste dispositivo.")
                    }

                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { useCase ->
                            useCase.setAnalyzer(executor) { imageProxy ->
                                analyzeFrame(imageProxy, faceDetector)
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
                }.onFailure { err ->
                    stop()
                    emitStatus(
                        EyeTrackingSnapshot(
                            status = EyeTrackingUiStatus.ERROR,
                            errorMessage = err.message ?: "Não foi possível iniciar a câmera frontal.",
                        ),
                    )
                }
            },
            mainExecutor,
        )
    }

    fun recalibrate() {
        if (!isRunning.get()) return
        synchronized(calibrationSamples) {
            resetCalibrationInternal()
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

        val analysis = imageAnalysis
        imageAnalysis = null
        val provider = cameraProvider
        cameraProvider = null
        val activeDetector = detector
        detector = null
        val executor = analysisExecutor
        analysisExecutor = null

        runCatching { analysis?.clearAnalyzer() }
        mainExecutor.execute {
            runCatching {
                if (analysis != null) {
                    provider?.unbind(analysis)
                }
            }
        }
        runCatching { activeDetector?.close() }
        runCatching { executor?.shutdownNow() }
        synchronized(calibrationSamples) { resetCalibrationInternal() }
        emitStatus(EyeTrackingSnapshot(status = EyeTrackingUiStatus.OFF))
    }

    private fun resetCalibrationInternal() {
        calibrationSamples.clear()
        stateMachine.reset()
        lastFaceDetectedState = null
    }

    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    private fun analyzeFrame(imageProxy: ImageProxy, faceDetector: FaceDetector) {
        if (!isRunning.get()) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        } catch (_: Exception) {
            imageProxy.close()
            return
        }

        faceDetector.process(inputImage)
            .addOnSuccessListener { faces ->
                if (!isRunning.get()) return@addOnSuccessListener
                val face = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                if (face == null) {
                    if (lastFaceDetectedState != false && stateMachine.isCalibrated()) {
                        lastFaceDetectedState = false
                        emitStatus(
                            EyeTrackingSnapshot(
                                status = EyeTrackingUiStatus.ACTIVE,
                                calibrationCollected = CALIBRATION_SAMPLE_COUNT,
                                calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                                faceDetected = false,
                            ),
                        )
                    }
                    return@addOnSuccessListener
                }
                handleFace(face)
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun handleFace(face: Face) {
        val leftProb = face.leftEyeOpenProbability ?: return
        val rightProb = face.rightEyeOpenProbability ?: return
        // Head movement/tilt is intentionally NOT used as a primary trigger.
        val sample = EyeTrackingSample(
            timestampMs = System.currentTimeMillis(),
            gazeX = 0f,
            leftEyeOpenProb = leftProb,
            rightEyeOpenProb = rightProb,
        )

        if (!stateMachine.isCalibrated()) {
            val bothOpen = leftProb >= 0.65f && rightProb >= 0.65f
            if (bothOpen) {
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
                if (finished) {
                    lastFaceDetectedState = true
                    emitStatus(
                        EyeTrackingSnapshot(
                            status = EyeTrackingUiStatus.ACTIVE,
                            calibrationCollected = CALIBRATION_SAMPLE_COUNT,
                            calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                            faceDetected = true,
                        ),
                    )
                } else {
                    emitStatus(
                        EyeTrackingSnapshot(
                            status = EyeTrackingUiStatus.CALIBRATING,
                            calibrationCollected = collected,
                            calibrationTotal = CALIBRATION_SAMPLE_COUNT,
                            faceDetected = true,
                        ),
                    )
                }
            }
            return
        }

        val event = stateMachine.processSample(sample)
        if (event != null) {
            val label = when (event) {
                EyeGestureEvent.GAZE_RIGHT_NEXT -> "Olhar direita (+1)"
                EyeGestureEvent.GAZE_LEFT_PREV -> "Olhar esquerda (-1)"
                EyeGestureEvent.WINK_RIGHT_NEXT -> "Piscada direita (+1)"
                EyeGestureEvent.WINK_LEFT_PREV -> "Piscada esquerda (-1)"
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
                if (isRunning.get()) onGesture(event)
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

    private fun emitStatus(snapshot: EyeTrackingSnapshot) {
        mainExecutor.execute {
            onStatus(snapshot)
        }
    }
}
