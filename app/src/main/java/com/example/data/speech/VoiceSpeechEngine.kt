package com.example.data.speech

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.model.VoiceSilenceProfile
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min
import kotlin.math.sqrt

class VoiceSpeechEngine(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionToken = AtomicInteger(0)
    private val segmentToken = AtomicInteger(0)

    private var recognizer: SpeechRecognizer? = null
    private var silenceRunnable: Runnable? = null
    private var watchdogRunnable: Runnable? = null
    private var pendingStartRunnable: Runnable? = null
    private var pendingSegmentRunnable: Runnable? = null
    private var transcript: String = ""
    private val committedSegments = mutableListOf<String>()
    private var currentSegmentText: String = ""
    private var activePatientOnFinal: ((String) -> Unit)? = null
    private var activePatientOnEnd: ((Boolean) -> Unit)? = null
    private var segmentRetriesAfterSpeech: Int = 0
    private var lastSegmentResultMs: Long = 0L
    private var lastRecognizedTextMs: Long = 0L
    private var started = false
    private var speechStartMs: Long = 0L
    private var lastPartialMs: Long = 0L
    private var lastVoiceEnergyMs: Long = 0L
    private var lastRmsDispatchMs: Long = 0L
    private var smoothedPauseMs: Double = 420.0
    private var partialUpdateCount: Int = 0
    private var adaptiveSilenceMsActive: Long = 1650L

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mutedStreamsByUs = mutableSetOf<Int>()
    private var unmuteCueRunnable: Runnable? = null
    private var unmuteMediaRunnable: Runnable? = null
    @Volatile
    private var activeMuteCueSounds: Boolean = true

    // Lightweight AudioRecord RMS monitor for live barge-in while speaking
    private val monitorExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "chispa-barge-in").apply { isDaemon = true }
    }
    private val recordLock = Any()
    private var activeRecord: AudioRecord? = null
    private val monitorToken = AtomicInteger(0)
    @Volatile
    private var monitoring = false
    @Volatile
    private var bargeInArmed = false
    private var bargeAboveSinceMs: Long = 0L

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun lastSpeechActivityTimestampMs(): Long =
        maxOf(lastPartialMs, lastSegmentResultMs, lastRecognizedTextMs, lastVoiceEnergyMs)

    fun createRecognitionIntent(
        bcp47: String,
        patientUtteranceMode: Boolean = false,
        silenceProfile: VoiceSilenceProfile? = null,
    ): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            when {
                silenceProfile != null -> {
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                        silenceProfile.completeSilenceExtraMs,
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                        silenceProfile.possiblyCompleteExtraMs,
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                        silenceProfile.minLengthExtraMs,
                    )
                }
                patientUtteranceMode -> {
                    // Generous endpointing so natural breaths and slower speakers are never cut off mid-sentence.
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000L)
                }
                else -> {
                    // Keep endpointing crisp yet tolerant of natural micro-pauses.
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1700L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 700L)
                }
            }
        }


    fun startListening(
        bcp47: String,
        autoSubmitOnSilence: Boolean,
        silenceMs: Long = 1650L,
        patientUtteranceMode: Boolean = false,
        silenceProfile: VoiceSilenceProfile? = null,
        muteCueSounds: Boolean = true,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onError: (String, Boolean) -> Unit,
        onEnd: (Boolean) -> Unit,
    ): Boolean {
        activeMuteCueSounds = muteCueSounds
        if (!isAvailable()) {
            onError("Reconhecimento de voz não disponível neste dispositivo. Use o botão Type.", true)
            return false
        }

        val wasMonitoring = monitoring
        if (wasMonitoring) {
            stopBargeInMonitor()
        }

        val myToken = sessionToken.incrementAndGet()
        segmentToken.incrementAndGet()
        clearTimers()

        val launch = Runnable {
            if (myToken != sessionToken.get()) return@Runnable

            // Destroy any prior recognizer synchronously on the main thread
            // so it can never race and destroy the new recognizer created below.
            destroyRecognizerNow()
            transcript = ""
            committedSegments.clear()
            currentSegmentText = ""
            segmentRetriesAfterSpeech = 0
            lastSegmentResultMs = 0L
            lastRecognizedTextMs = 0L
            started = false
            speechStartMs = 0L
            lastPartialMs = 0L
            lastVoiceEnergyMs = 0L
            lastRmsDispatchMs = 0L
            val effectivePatient = silenceProfile?.patientMode ?: patientUtteranceMode
            val effectiveSilenceMs = silenceProfile?.silenceMs ?: silenceMs
            smoothedPauseMs = when (silenceProfile) {
                VoiceSilenceProfile.FAST -> 320.0
                VoiceSilenceProfile.BALANCED -> 420.0
                VoiceSilenceProfile.PATIENT -> 750.0
                null -> if (effectivePatient) 750.0 else 420.0
            }
            partialUpdateCount = 0
            adaptiveSilenceMsActive = if (effectivePatient) {
                effectiveSilenceMs.coerceIn(2200L, 4800L)
            } else {
                effectiveSilenceMs.coerceIn(750L, 1650L)
            }
            activePatientOnFinal = if (effectivePatient) onFinal else null
            activePatientOnEnd = if (effectivePatient) onEnd else null

            launchRecognitionSegment(
                myToken = myToken,
                bcp47 = bcp47,
                autoSubmitOnSilence = autoSubmitOnSilence,
                silenceMs = effectiveSilenceMs,
                patientUtteranceMode = effectivePatient,
                silenceProfile = silenceProfile,
                isInitialSegment = true,
                onPartial = onPartial,
                onFinal = onFinal,
                onLevel = onLevel,
                onError = onError,
                onEnd = onEnd,
            )
        }

        if (wasMonitoring) {
            pendingStartRunnable = launch
            // Brief delay for audio HAL to release AudioRecord before SpeechRecognizer grabs the mic.
            mainHandler.postDelayed(launch, 160L)
        } else {
            runOnMain(launch)
        }
        return true
    }

    private fun launchRecognitionSegment(
        myToken: Int,
        bcp47: String,
        autoSubmitOnSilence: Boolean,
        silenceMs: Long,
        patientUtteranceMode: Boolean,
        silenceProfile: VoiceSilenceProfile? = null,
        isInitialSegment: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onError: (String, Boolean) -> Unit,
        onEnd: (Boolean) -> Unit,
    ) {
        if (myToken != sessionToken.get()) return
        val mySegToken = segmentToken.incrementAndGet()
        destroyRecognizerNow()

        val rec = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context)
        }.getOrElse {
            if (patientUtteranceMode && buildFullTranscript().isNotBlank()) {
                // Deliver whatever was already captured instead of discarding the user's words.
                finalizePatientUtterance(myToken)
            } else {
                onError("Não foi possível inicializar o serviço de voz. Use o botão Type.", true)
            }
            return
        }
        recognizer = rec

        if (isInitialSegment) {
            val watchdog = Runnable {
                if (myToken == sessionToken.get() && !started) {
                    sessionToken.incrementAndGet()
                    segmentToken.incrementAndGet()
                    clearTimers()
                    destroyRecognizerNow()
                    clearPatientCallbacks()
                    onError(
                        "O reconhecimento de voz não respondeu a tempo. Verifique a conexão/microfone ou use Type.",
                        true,
                    )
                }
            }
            watchdogRunnable = watchdog
            mainHandler.postDelayed(watchdog, 7000L)
        }

        fun scheduleStandbySegmentRestart(delayMs: Long) {
            if (!patientUtteranceMode || myToken != sessionToken.get()) return
            pendingSegmentRunnable?.let { mainHandler.removeCallbacks(it) }
            val next = Runnable {
                if (myToken != sessionToken.get()) return@Runnable
                launchRecognitionSegment(
                    myToken = myToken,
                    bcp47 = bcp47,
                    autoSubmitOnSilence = autoSubmitOnSilence,
                    silenceMs = silenceMs,
                    patientUtteranceMode = true,
                    silenceProfile = silenceProfile,
                    isInitialSegment = false,
                    onPartial = onPartial,
                    onFinal = onFinal,
                    onLevel = onLevel,
                    onError = onError,
                    onEnd = onEnd,
                )
            }
            pendingSegmentRunnable = next
            mainHandler.postDelayed(next, delayMs)
        }

        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (myToken != sessionToken.get() || mySegToken != segmentToken.get()) return
                started = true
                watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                watchdogRunnable = null
                if (activeMuteCueSounds) {
                    scheduleUnmuteMedia(180L)
                    scheduleUnmuteSystemCues(320L)
                }
            }

            override fun onBeginningOfSpeech() {
                if (myToken != sessionToken.get() || mySegToken != segmentToken.get()) return
                started = true
                val now = System.currentTimeMillis()
                if (speechStartMs == 0L) speechStartMs = now
                lastVoiceEnergyMs = now
                watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                watchdogRunnable = null
                if (patientUtteranceMode && buildFullTranscript().isNotBlank()) {
                    // User resumed speaking after a pause: push back finalization!
                    schedulePatientFinalize(myToken, silenceMs)
                }
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (myToken != sessionToken.get() || mySegToken != segmentToken.get()) return
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                val now = System.currentTimeMillis()
                val energyThreshold = if (patientUtteranceMode) 0.28f else 0.22f
                if (normalized > energyThreshold) {
                    lastVoiceEnergyMs = now
                    // User is still actively vocalizing: postpone auto-submit so we never cut off mid-word.
                    if (autoSubmitOnSilence && transcript.isNotBlank()) {
                        if (patientUtteranceMode) {
                            // Only let RMS keep alive up to a bounded grace past the last recognized words
                            // so constant background noise can never stall forever.
                            val sinceText = if (lastRecognizedTextMs > 0L) now - lastRecognizedTextMs else 0L
                            if (sinceText < adaptiveSilenceMsActive + 2200L) {
                                schedulePatientFinalize(myToken, silenceMs)
                            }
                        } else {
                            scheduleAdaptiveSubmit(
                                myToken = myToken,
                                baseSilenceMs = silenceMs,
                                onFinal = onFinal,
                                onEnd = onEnd,
                            )
                        }
                    }
                }
                if (now - lastRmsDispatchMs >= 60L) {
                    lastRmsDispatchMs = now
                    onLevel(normalized)
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (activeMuteCueSounds) {
                    muteSystemCueStreamsBriefly(450L)
                }
            }

            override fun onError(error: Int) {
                if (myToken != sessionToken.get() || mySegToken != segmentToken.get()) return
                releaseMediaMuteNow()
                if (activeMuteCueSounds) {
                    muteSystemCueStreamsBriefly(350L)
                }
                val fullSoFar = if (patientUtteranceMode) buildFullTranscript() else transcript.trim()
                val hadPartial = fullSoFar.isNotBlank()
                destroyRecognizerDeferred()

                if (patientUtteranceMode && hadPartial) {
                    val isTransient = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == 11
                    if (isTransient) {
                        // Keep waiting calmly for the rest of the phrase or finalize once silence elapses.
                        val now = System.currentTimeMillis()
                        val sinceText = if (lastRecognizedTextMs > 0L) now - lastRecognizedTextMs else 0L
                        val remainingMs = adaptiveSilenceMsActive - sinceText
                        if (remainingMs > 900L && segmentRetriesAfterSpeech < 3) {
                            segmentRetriesAfterSpeech += 1
                            scheduleStandbySegmentRestart(220L)
                        }
                        if (silenceRunnable == null) {
                            schedulePatientFinalize(myToken, silenceMs)
                        }
                        return
                    }
                    // Fatal error after already capturing text: deliver the captured phrase cleanly!
                    finalizePatientUtterance(myToken)
                    return
                }

                clearTimers()
                clearPatientCallbacks()
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        mainHandler.post { onEnd(hadPartial) }
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        mainHandler.post { onError("Permissão de microfone negada. Libere nas configurações do app ou use Type.", true) }
                    }
                    SpeechRecognizer.ERROR_AUDIO -> {
                        mainHandler.post { onError("Erro ao capturar áudio do microfone. Tente novamente ou digite.", true) }
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                        mainHandler.post { onError("Reconhecimento de voz sem rede. Verifique a conexão ou use o modo Type.", true) }
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        mainHandler.post { onError("Microfone ocupado. Aguarde um instante e tente novamente.", false) }
                    }
                    SpeechRecognizer.ERROR_SERVER,
                    11 -> { // ERROR_SERVER_DISCONNECTED
                        mainHandler.post { onError("Serviço de reconhecimento de voz desconectado. Tente novamente ou use Type.", false) }
                    }
                    12, // ERROR_LANGUAGE_NOT_SUPPORTED
                    13 -> { // ERROR_LANGUAGE_UNAVAILABLE
                        mainHandler.post { onError("Idioma ($bcp47) indisponível para reconhecimento de voz neste aparelho. Use Type ou baixe o pacote de voz.", true) }
                    }
                    SpeechRecognizer.ERROR_CLIENT -> {
                        mainHandler.post { onError("Falha ao iniciar o microfone. Tente novamente ou use Type.", false) }
                    }
                    else -> {
                        mainHandler.post { onError("Erro no reconhecimento de voz ($error). Tente novamente ou digite.", false) }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (myToken != sessionToken.get() || mySegToken != segmentToken.get()) return
                releaseMediaMuteNow()
                if (activeMuteCueSounds) {
                    muteSystemCueStreamsBriefly(380L)
                }
                val best = pickBestHypothesis(results)
                if (patientUtteranceMode) {
                    val now = System.currentTimeMillis()
                    val mergedSeg = mergeSegmentText(currentSegmentText, best)
                    if (mergedSeg.isNotBlank()) {
                        commitSegment(mergedSeg)
                        currentSegmentText = ""
                        lastSegmentResultMs = now
                        lastPartialMs = now
                        lastVoiceEnergyMs = now
                        lastRecognizedTextMs = now
                        segmentRetriesAfterSpeech = 0
                    }
                    val fullText = buildFullTranscript()
                    transcript = fullText
                    destroyRecognizerDeferred()
                    if (fullText.isNotBlank()) {
                        mainHandler.post {
                            if (myToken == sessionToken.get()) {
                                onPartial(fullText)
                            }
                        }
                        if (autoSubmitOnSilence) {
                            adaptiveSilenceMsActive = computePatientSilenceMs(fullText, silenceMs, now)
                            schedulePatientFinalize(myToken, silenceMs)
                            // Re-open mic quietly so if the user pauses briefly and finishes the sentence,
                            // the continuation appends seamlessly to fullText.
                            scheduleStandbySegmentRestart(140L)
                        } else {
                            finalizePatientUtterance(myToken)
                        }
                    } else {
                        clearTimers()
                        clearPatientCallbacks()
                        mainHandler.post { onEnd(false) }
                    }
                    return
                }

                clearTimers()
                val finalText = best.ifEmpty { transcript.trim() }
                transcript = finalText
                destroyRecognizerDeferred()
                mainHandler.post {
                    if (finalText.isNotEmpty()) {
                        onFinal(finalText)
                    } else {
                        onEnd(false)
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (myToken != sessionToken.get() || mySegToken != segmentToken.get()) return
                started = true
                watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                watchdogRunnable = null
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    if (speechStartMs == 0L) speechStartMs = now
                    if (lastPartialMs > 0L) {
                        val gap = (now - lastPartialMs).coerceIn(80L, 3800L).toDouble()
                        smoothedPauseMs = smoothedPauseMs * 0.65 + gap * 0.35
                        partialUpdateCount += 1
                    }
                    lastPartialMs = now
                    lastVoiceEnergyMs = now
                    lastRecognizedTextMs = now
                    segmentRetriesAfterSpeech = 0

                    if (patientUtteranceMode) {
                        currentSegmentText = mergeSegmentText(currentSegmentText, partial)
                        val fullText = buildFullTranscript()
                        transcript = fullText
                        onPartial(fullText)
                        if (autoSubmitOnSilence) {
                            adaptiveSilenceMsActive = computePatientSilenceMs(fullText, silenceMs, now)
                            schedulePatientFinalize(myToken, silenceMs)
                        }
                    } else {
                        transcript = partial
                        onPartial(partial)
                        if (autoSubmitOnSilence) {
                            adaptiveSilenceMsActive = computeAdaptiveSilenceMs(partial, silenceMs, now)
                            scheduleAdaptiveSubmit(
                                myToken = myToken,
                                baseSilenceMs = silenceMs,
                                onFinal = onFinal,
                                onEnd = onEnd,
                            )
                        }
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = createRecognitionIntent(bcp47, patientUtteranceMode, silenceProfile)
        if (activeMuteCueSounds) {
            muteCueStreamsForStart()
        }
        runCatching {
            rec.startListening(intent)
        }.onFailure {
            releaseAllMutedStreamsNow()
            if (patientUtteranceMode && buildFullTranscript().isNotBlank()) {
                finalizePatientUtterance(myToken)
            } else {
                clearTimers()
                clearPatientCallbacks()
                destroyRecognizerNow()
                onError("Não foi possível iniciar o reconhecimento de voz. Use o modo Type.", true)
            }
        }
    }

    private fun pickBestHypothesis(results: Bundle?): String {
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (matches.isEmpty()) return ""
        val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
        if (scores != null && scores.size == matches.size) {
            var bestIdx = 0
            var bestScore = scores[0]
            for (i in 1 until matches.size) {
                val s = scores[i]
                if (s > bestScore + 0.03f) {
                    bestScore = s
                    bestIdx = i
                }
            }
            return matches[bestIdx]
        }
        return matches.first()
    }

    private fun computeAdaptiveSilenceMs(text: String, baseSilenceMs: Long, nowMs: Long): Long {
        val trimmed = text.trim()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val wordCount = words.size
        val lastWord = words.lastOrNull()?.lowercase()?.trimEnd(',', ';', ':', '-', '—').orEmpty()

        val endsWithFinalPunct = trimmed.endsWith(".") || trimmed.endsWith("?") || trimmed.endsWith("!")
        val trailingConnectors = setOf(
            "to", "the", "a", "an", "and", "or", "but", "because", "if", "when", "that", "with",
            "for", "of", "in", "on", "at", "by", "from", "about", "like", "so", "then", "is",
            "are", "was", "were", "have", "has", "will", "would", "can", "could", "my", "your",
            "i", "we", "they", "it",
            "e", "ou", "mas", "porque", "que", "de", "do", "da", "dos", "das", "para", "pra",
            "com", "em", "no", "na", "por", "um", "uma", "o", "a", "os", "as", "se", "eu", "é",
        )
        val looksIncomplete = wordCount <= 2 ||
            trimmed.endsWith(",") ||
            trimmed.endsWith("…") ||
            trimmed.endsWith("...") ||
            lastWord in trailingConnectors

        val elapsedSec = if (speechStartMs > 0L) ((nowMs - speechStartMs) / 1000.0).coerceAtLeast(0.5) else 0.9
        val wpm = (wordCount / elapsedSec) * 60.0

        var target = baseSilenceMs.toDouble()
        if (partialUpdateCount >= 2) {
            target = (smoothedPauseMs * 1.45).coerceIn(800.0, 1450.0)
        }
        when {
            wpm < 85.0 && wordCount >= 2 -> target += 240.0
            wpm > 145.0 && wordCount >= 4 && !looksIncomplete -> target -= 200.0
        }
        if (looksIncomplete) target += 320.0
        if (endsWithFinalPunct && wordCount >= 2) target -= 250.0

        return target.toLong().coerceIn(750L, 1650L)
    }

    private fun scheduleAdaptiveSubmit(
        myToken: Int,
        baseSilenceMs: Long,
        onFinal: (String) -> Unit,
        onEnd: (Boolean) -> Unit,
    ) {
        silenceRunnable?.let { mainHandler.removeCallbacks(it) }
        val waitMs = if (transcript.isNotBlank()) adaptiveSilenceMsActive else baseSilenceMs
        val sr = object : Runnable {
            override fun run() {
                if (myToken != sessionToken.get()) return
                val now = System.currentTimeMillis()
                val sinceEnergy = now - lastVoiceEnergyMs
                val sincePartial = now - lastPartialMs
                if (lastVoiceEnergyMs > 0L && sinceEnergy < 400L) {
                    mainHandler.postDelayed(this, 260L)
                    return
                }
                if (lastPartialMs > 0L && sincePartial < adaptiveSilenceMsActive - 60L) {
                    val remaining = (adaptiveSilenceMsActive - sincePartial).coerceIn(140L, 800L)
                    mainHandler.postDelayed(this, remaining)
                    return
                }
                val rec = recognizer
                if (rec != null) {
                    if (activeMuteCueSounds) {
                        muteCueStreamsForInterrupt(380L)
                    }
                    runCatching { rec.stopListening() }
                    val fallbackRunnable = Runnable {
                        if (myToken != sessionToken.get()) return@Runnable
                        val captured = transcript.trim()
                        sessionToken.incrementAndGet()
                        clearTimers()
                        destroyRecognizerNow()
                        if (captured.isNotEmpty()) {
                            onFinal(captured)
                        } else {
                            onEnd(false)
                        }
                    }
                    silenceRunnable = fallbackRunnable
                    mainHandler.postDelayed(fallbackRunnable, 420L)
                    return
                }
                val captured = transcript.trim()
                sessionToken.incrementAndGet()
                clearTimers()
                destroyRecognizerNow()
                if (captured.isNotEmpty()) {
                    onFinal(captured)
                } else {
                    onEnd(false)
                }
            }
        }
        silenceRunnable = sr
        mainHandler.postDelayed(sr, waitMs)
    }

    private fun computePatientSilenceMs(text: String, baseSilenceMs: Long, nowMs: Long): Long {
        val trimmed = text.trim()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val wordCount = words.size
        val lastWord = normalizeToken(words.lastOrNull().orEmpty())

        val endsWithFinalPunct = trimmed.endsWith(".") || trimmed.endsWith("?") || trimmed.endsWith("!")
        val trailingIncompleteWords = setOf(
            "to", "the", "a", "an", "and", "or", "but", "because", "if", "when", "that", "with",
            "for", "of", "in", "on", "at", "by", "from", "about", "like", "so", "then", "is",
            "are", "was", "were", "have", "has", "will", "would", "can", "could", "my", "your",
            "i", "we", "they", "it",
            "e", "ou", "mas", "porque", "que", "de", "do", "da", "dos", "das", "para", "pra",
            "pro", "com", "em", "no", "na", "nos", "nas", "por", "um", "uma", "o", "a", "os",
            "as", "se", "eu", "é", "ao", "às", "criar", "nova", "novo", "tarefa", "task",
            "editar", "mudar", "excluir", "apagar", "concluir", "marcar", "iniciar", "parar",
            "reiniciar", "consultar", "como", "modo", "chamada", "sobre", "titulo", "título",
            "descricao", "descrição", "requisitos", "regra", "regras",
        )
        val looksIncomplete = wordCount <= 2 ||
            trimmed.endsWith(",") ||
            trimmed.endsWith("…") ||
            trimmed.endsWith("...") ||
            lastWord in trailingIncompleteWords

        val elapsedSec = if (speechStartMs > 0L) ((nowMs - speechStartMs) / 1000.0).coerceAtLeast(0.6) else 1.0
        val wpm = (wordCount / elapsedSec) * 60.0

        var target = baseSilenceMs.coerceAtLeast(2600L).toDouble()
        if (partialUpdateCount >= 3 && smoothedPauseMs > 650.0) {
            // Respect speakers who naturally pause longer between phrases.
            target = maxOf(target, (smoothedPauseMs * 1.9).coerceIn(2600.0, 4400.0))
        }
        when {
            wpm < 95.0 && wordCount >= 2 -> target += 850.0
            wpm > 155.0 && wordCount >= 5 && !looksIncomplete -> target -= 450.0
        }
        if (looksIncomplete) target += 1250.0
        if (endsWithFinalPunct && wordCount >= 3 && !looksIncomplete) target -= 350.0

        return target.toLong().coerceIn(2000L, 5400L)
    }

    private fun schedulePatientFinalize(myToken: Int, baseSilenceMs: Long) {
        silenceRunnable?.let { mainHandler.removeCallbacks(it) }
        val waitMs = adaptiveSilenceMsActive.coerceIn(2000L, 5400L)
        val sr = object : Runnable {
            override fun run() {
                if (myToken != sessionToken.get()) return
                val now = System.currentTimeMillis()
                val sinceText = now - maxOf(lastPartialMs, lastSegmentResultMs, lastRecognizedTextMs)
                val sinceEnergy = now - lastVoiceEnergyMs
                // Allow brief active vocalization grace, bounded so room noise never hangs forever.
                if (lastVoiceEnergyMs > 0L && sinceEnergy < 550L && sinceText < waitMs + 2200L) {
                    mainHandler.postDelayed(this, 350L)
                    return
                }
                if (lastRecognizedTextMs > 0L && sinceText < adaptiveSilenceMsActive - 80L) {
                    val remaining = (adaptiveSilenceMsActive - sinceText).coerceIn(160L, 900L)
                    mainHandler.postDelayed(this, remaining)
                    return
                }
                finalizePatientUtterance(myToken)
            }
        }
        silenceRunnable = sr
        mainHandler.postDelayed(sr, waitMs)
    }

    private fun finalizePatientUtterance(myToken: Int) {
        if (myToken != sessionToken.get()) return
        val captured = buildFullTranscript()
        val cbFinal = activePatientOnFinal
        val cbEnd = activePatientOnEnd
        sessionToken.incrementAndGet()
        segmentToken.incrementAndGet()
        clearTimers()
        clearPatientCallbacks()
        destroyRecognizerNow()
        mainHandler.post {
            if (captured.isNotEmpty()) {
                cbFinal?.invoke(captured)
            } else {
                cbEnd?.invoke(false)
            }
        }
    }

    fun submitPatientUtteranceNow() {
        if (activePatientOnFinal == null) return
        val captured = buildFullTranscript()
        if (captured.isEmpty()) return
        val cbFinal = activePatientOnFinal
        sessionToken.incrementAndGet()
        segmentToken.incrementAndGet()
        clearTimers()
        clearPatientCallbacks()
        runOnMain {
            destroyRecognizerNow()
            cbFinal?.invoke(captured)
        }
    }

    private fun clearPatientCallbacks() {
        activePatientOnFinal = null
        activePatientOnEnd = null
    }

    private fun commitSegment(segment: String) {
        val clean = segment.trim()
        if (clean.isEmpty()) return
        if (committedSegments.isEmpty()) {
            committedSegments.add(clean)
            return
        }
        val merged = appendWithoutOverlap(committedSegments.last(), clean)
        committedSegments[committedSegments.lastIndex] = merged
    }

    private fun buildFullTranscript(): String {
        val base = committedSegments.joinToString(" ").trim()
        val cur = currentSegmentText.trim()
        return appendWithoutOverlap(base, cur).trim()
    }

    private fun mergeSegmentText(previous: String, incoming: String): String {
        val prev = previous.trim()
        val inc = incoming.trim()
        if (prev.isEmpty()) return inc
        if (inc.isEmpty()) return prev

        val prevTokens = prev.split(Regex("\\s+")).map(::normalizeToken).filter { it.isNotEmpty() }
        val incTokens = inc.split(Regex("\\s+")).map(::normalizeToken).filter { it.isNotEmpty() }
        if (prevTokens.isEmpty()) return inc
        if (incTokens.isEmpty()) return prev

        if (incTokens == prevTokens) return inc

        // Reject truncated fragments (e.g. "criar tarefa ir para" suddenly shrinking to "para").
        if (incTokens.size < prevTokens.size && isContiguousSublist(prevTokens, incTokens)) {
            return prev
        }
        if (prevTokens.size >= 3 && incTokens.size <= prevTokens.size - 2) {
            val shared = incTokens.count { it in prevTokens }
            if (shared > 0) return prev
        }

        // Normal refinement or expansion within the same utterance.
        if (incTokens.size >= prevTokens.size - 1) {
            val sharedPrefix = prevTokens.zip(incTokens).takeWhile { (a, b) -> a == b }.size
            if (sharedPrefix > 0 || incTokens.any { it in prevTokens }) {
                return inc
            }
        }

        // Disjoint fresh segment emitted after a pause: preserve both without losing words.
        return appendWithoutOverlap(prev, inc)
    }

    private fun appendWithoutOverlap(base: String, addition: String): String {
        val b = base.trim()
        val a = addition.trim()
        if (b.isEmpty()) return a
        if (a.isEmpty()) return b

        val bWords = b.split(Regex("\\s+")).filter { it.isNotBlank() }
        val aWords = a.split(Regex("\\s+")).filter { it.isNotBlank() }
        val bNorm = bWords.map(::normalizeToken)
        val aNorm = aWords.map(::normalizeToken)

        // If addition is already fully contained at the end of base, skip duplicate.
        if (aNorm.size <= bNorm.size && bNorm.takeLast(aNorm.size) == aNorm) {
            return b
        }
        // If recognizer re-emitted the entire base plus extra words, adopt the fuller string.
        if (aNorm.size >= bNorm.size && aNorm.take(bNorm.size) == bNorm) {
            return a
        }

        val maxOverlap = minOf(6, bNorm.size, aNorm.size)
        for (k in maxOverlap downTo 1) {
            if (bNorm.takeLast(k) == aNorm.take(k)) {
                val tail = aWords.drop(k).joinToString(" ")
                return if (tail.isEmpty()) b else "$b $tail"
            }
        }
        return "$b $a"
    }

    private fun isContiguousSublist(haystack: List<String>, needle: List<String>): Boolean {
        if (needle.isEmpty() || needle.size > haystack.size) return false
        for (start in 0..(haystack.size - needle.size)) {
            if (haystack.subList(start, start + needle.size) == needle) return true
        }
        return false
    }

    private fun normalizeToken(raw: String): String =
        raw.lowercase().trim { !it.isLetterOrDigit() }

    fun finishListening(): String {
        val captured = buildFullTranscript().ifBlank { transcript.trim() }
        stopListening()
        return captured
    }

    fun stopListening() {
        sessionToken.incrementAndGet()
        segmentToken.incrementAndGet()
        clearTimers()
        clearPatientCallbacks()
        runOnMain {
            if (activeMuteCueSounds && recognizer != null) {
                muteCueStreamsForInterrupt(380L)
            } else {
                releaseMediaMuteNow()
            }
            destroyRecognizerNow()
        }
    }

    private fun destroyRecognizerDeferred() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.setRecognitionListener(null) }
            mainHandler.post {
                runCatching { current.stopListening() }
                runCatching { current.cancel() }
                runCatching { current.destroy() }
            }
        }
    }

    private fun destroyRecognizerNow() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.setRecognitionListener(null) }
            runCatching { current.stopListening() }
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    private fun runOnMain(action: Runnable) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run()
        } else {
            mainHandler.post(action)
        }
    }

    @SuppressLint("MissingPermission")
    fun startBargeInMonitor(onBargeIn: () -> Unit, onLevel: (Float) -> Unit) {
        stopBargeInMonitor()
        val myMonitorToken = monitorToken.incrementAndGet()
        monitoring = true
        bargeInArmed = true
        bargeAboveSinceMs = 0L

        runCatching {
            monitorExecutor.execute {
                if (!monitoring || myMonitorToken != monitorToken.get()) return@execute
                val sampleRate = 16_000
                val minBuf = runCatching {
                    AudioRecord.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    )
                }.getOrDefault(-1)
                if (minBuf <= 0 || myMonitorToken != monitorToken.get()) return@execute
                val bufferSize = maxOf(minBuf, 2048)
                val record = runCatching {
                    AudioRecord(
                        // Use MIC (not VOICE_COMMUNICATION) so Android does not enter call/AEC routing
                        // and attenuate or reroute MediaPlayer(USAGE_MEDIA) Kokoro playback.
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize,
                    )
                }.getOrNull() ?: return@execute

                if (record.state != AudioRecord.STATE_INITIALIZED || myMonitorToken != monitorToken.get()) {
                    runCatching { record.release() }
                    return@execute
                }

                synchronized(recordLock) {
                    if (!monitoring || myMonitorToken != monitorToken.get()) {
                        runCatching { record.release() }
                        return@execute
                    }
                    activeRecord = record
                }

                val samples = ShortArray(1024)
                val startedOk = runCatching { record.startRecording() }.isSuccess
                if (!startedOk) {
                    synchronized(recordLock) {
                        if (activeRecord === record) activeRecord = null
                        runCatching { record.release() }
                    }
                    return@execute
                }
                var lastUiPostMs = 0L
                try {
                    while (monitoring && myMonitorToken == monitorToken.get()) {
                        val read = runCatching {
                            record.read(samples, 0, samples.size)
                        }.getOrDefault(-1)
                        if (read < 0) break
                        if (read > 0) {
                            var sum = 0.0
                            for (i in 0 until read) {
                                val norm = samples[i] / 32768.0
                                sum += norm * norm
                            }
                            val rms = sqrt(sum / read)
                            val level = min(1.0, rms * 5.0).toFloat()
                            val now = System.currentTimeMillis()
                            if (now - lastUiPostMs >= 65L) {
                                lastUiPostMs = now
                                mainHandler.post {
                                    if (monitoring && myMonitorToken == monitorToken.get()) {
                                        onLevel(level)
                                    }
                                }
                            }

                            if (bargeInArmed) {
                                if (level > 0.58f) {
                                    if (bargeAboveSinceMs == 0L) {
                                        bargeAboveSinceMs = now
                                    } else if (now - bargeAboveSinceMs > 360L) {
                                        bargeInArmed = false
                                        bargeAboveSinceMs = 0L
                                        mainHandler.post {
                                            if (myMonitorToken == monitorToken.get()) {
                                                onBargeIn()
                                            }
                                        }
                                        break
                                    }
                                } else {
                                    bargeAboveSinceMs = 0L
                                }
                            }
                        }
                    }
                } finally {
                    synchronized(recordLock) {
                        if (activeRecord === record) activeRecord = null
                        runCatching { record.stop() }
                        runCatching { record.release() }
                    }
                }
            }
        }
    }

    fun stopBargeInMonitor() {
        bargeInArmed = false
        monitoring = false
        monitorToken.incrementAndGet()
        synchronized(recordLock) {
            runCatching { activeRecord?.stop() }
        }
    }

    private fun clearTimers() {
        pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingStartRunnable = null
        pendingSegmentRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSegmentRunnable = null
        silenceRunnable?.let { mainHandler.removeCallbacks(it) }
        silenceRunnable = null
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    fun releaseMediaMuteNow() {
        runOnMain {
            unmuteMediaRunnable?.let { mainHandler.removeCallbacks(it) }
            unmuteMediaRunnable = null
            if (mutedStreamsByUs.remove(AudioManager.STREAM_MUSIC)) {
                runCatching { audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0) }
            }
        }
    }

    private fun muteCueStreamsForStart() {
        val am = audioManager ?: return
        runOnMain {
            val streams = listOf(
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.STREAM_SYSTEM,
                AudioManager.STREAM_MUSIC,
            )
            streams.forEach { stream ->
                val alreadyMuted = runCatching { am.isStreamMute(stream) }.getOrDefault(false)
                if (!alreadyMuted && stream !in mutedStreamsByUs) {
                    val ok = runCatching {
                        am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                    }.isSuccess
                    if (ok) mutedStreamsByUs.add(stream)
                }
            }
            // Guarantee rapid restore even if onReadyForSpeech never fires
            scheduleUnmuteMedia(750L)
            scheduleUnmuteSystemCues(900L)
        }
    }

    private fun muteCueStreamsForInterrupt(windowMs: Long) {
        val am = audioManager ?: return
        runOnMain {
            listOf(
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.STREAM_SYSTEM,
                AudioManager.STREAM_MUSIC,
            ).forEach { stream ->
                val alreadyMuted = runCatching { am.isStreamMute(stream) }.getOrDefault(false)
                if (!alreadyMuted && stream !in mutedStreamsByUs) {
                    val ok = runCatching {
                        am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                    }.isSuccess
                    if (ok) mutedStreamsByUs.add(stream)
                }
            }
            scheduleUnmuteMedia(windowMs)
            scheduleUnmuteSystemCues(windowMs + 80L)
        }
    }

    private fun muteSystemCueStreamsBriefly(windowMs: Long) {
        val am = audioManager ?: return
        runOnMain {
            listOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM).forEach { stream ->
                val alreadyMuted = runCatching { am.isStreamMute(stream) }.getOrDefault(false)
                if (!alreadyMuted && stream !in mutedStreamsByUs) {
                    val ok = runCatching {
                        am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                    }.isSuccess
                    if (ok) mutedStreamsByUs.add(stream)
                }
            }
            scheduleUnmuteSystemCues(windowMs)
        }
    }

    private fun scheduleUnmuteMedia(delayMs: Long) {
        unmuteMediaRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            unmuteMediaRunnable = null
            if (mutedStreamsByUs.remove(AudioManager.STREAM_MUSIC)) {
                runCatching { audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0) }
            }
        }
        unmuteMediaRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun scheduleUnmuteSystemCues(delayMs: Long) {
        unmuteCueRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            unmuteCueRunnable = null
            val am = audioManager ?: return@Runnable
            listOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM).forEach { stream ->
                if (mutedStreamsByUs.remove(stream)) {
                    runCatching { am.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0) }
                }
            }
        }
        unmuteCueRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun releaseAllMutedStreamsNow() {
        runOnMain {
            unmuteMediaRunnable?.let { mainHandler.removeCallbacks(it) }
            unmuteMediaRunnable = null
            unmuteCueRunnable?.let { mainHandler.removeCallbacks(it) }
            unmuteCueRunnable = null
            val am = audioManager
            val snapshot = mutedStreamsByUs.toList()
            mutedStreamsByUs.clear()
            snapshot.forEach { stream ->
                runCatching { am?.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0) }
            }
        }
    }

    fun destroy() {
        stopBargeInMonitor()
        stopListening()
        releaseAllMutedStreamsNow()
    }
}
