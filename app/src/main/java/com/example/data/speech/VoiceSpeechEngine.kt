package com.example.data.speech

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min
import kotlin.math.sqrt

class VoiceSpeechEngine(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionToken = AtomicInteger(0)

    private var recognizer: SpeechRecognizer? = null
    private var silenceRunnable: Runnable? = null
    private var watchdogRunnable: Runnable? = null
    private var pendingStartRunnable: Runnable? = null
    private var transcript: String = ""
    private var started = false
    private var speechStartMs: Long = 0L
    private var lastPartialMs: Long = 0L
    private var lastVoiceEnergyMs: Long = 0L
    private var lastRmsDispatchMs: Long = 0L
    private var smoothedPauseMs: Double = 420.0
    private var partialUpdateCount: Int = 0
    private var adaptiveSilenceMsActive: Long = 1650L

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

    fun createRecognitionIntent(bcp47: String): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // Keep endpointing crisp yet tolerant of natural micro-pauses.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1700L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 700L)
        }


    fun startListening(
        bcp47: String,
        autoSubmitOnSilence: Boolean,
        silenceMs: Long = 1650L,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onError: (String, Boolean) -> Unit,
        onEnd: (Boolean) -> Unit,
    ): Boolean {
        if (!isAvailable()) {
            onError("Reconhecimento de voz não disponível neste dispositivo. Use o botão Type.", true)
            return false
        }

        val wasMonitoring = monitoring
        if (wasMonitoring) {
            stopBargeInMonitor()
        }

        val myToken = sessionToken.incrementAndGet()
        clearTimers()

        val launch = Runnable {
            if (myToken != sessionToken.get()) return@Runnable

            // Destroy any prior recognizer synchronously on the main thread
            // so it can never race and destroy the new recognizer created below.
            destroyRecognizerNow()
            transcript = ""
            started = false
            speechStartMs = 0L
            lastPartialMs = 0L
            lastVoiceEnergyMs = 0L
            lastRmsDispatchMs = 0L
            smoothedPauseMs = 420.0
            partialUpdateCount = 0
            adaptiveSilenceMsActive = silenceMs.coerceIn(750L, 1650L)

            val rec = runCatching {
                SpeechRecognizer.createSpeechRecognizer(context)
            }.getOrElse {
                onError("Não foi possível inicializar o serviço de voz. Use o botão Type.", true)
                return@Runnable
            }
            recognizer = rec

            val watchdog = Runnable {
                if (myToken == sessionToken.get() && !started) {
                    sessionToken.incrementAndGet()
                    clearTimers()
                    destroyRecognizerNow()
                    onError(
                        "O reconhecimento de voz não respondeu a tempo. Verifique a conexão/microfone ou use Type.",
                        true,
                    )
                }
            }
            watchdogRunnable = watchdog
            mainHandler.postDelayed(watchdog, 7000L)

            rec.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (myToken != sessionToken.get()) return
                    started = true
                    watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                    watchdogRunnable = null
                }

                override fun onBeginningOfSpeech() {
                    if (myToken != sessionToken.get()) return
                    started = true
                    if (speechStartMs == 0L) speechStartMs = System.currentTimeMillis()
                    lastVoiceEnergyMs = System.currentTimeMillis()
                    watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                    watchdogRunnable = null
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (myToken != sessionToken.get()) return
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    val now = System.currentTimeMillis()
                    if (normalized > 0.22f) {
                        lastVoiceEnergyMs = now
                        // User is still actively vocalizing: postpone auto-submit so we never cut off mid-word.
                        if (autoSubmitOnSilence && transcript.isNotBlank()) {
                            scheduleAdaptiveSubmit(
                                myToken = myToken,
                                baseSilenceMs = silenceMs,
                                onFinal = onFinal,
                                onEnd = onEnd,
                            )
                        }
                    }
                    if (now - lastRmsDispatchMs >= 60L) {
                        lastRmsDispatchMs = now
                        onLevel(normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (myToken != sessionToken.get()) return
                    clearTimers()
                    val hadPartial = transcript.isNotBlank()
                    destroyRecognizerDeferred()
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
                    if (myToken != sessionToken.get()) return
                    clearTimers()
                    val best = pickBestHypothesis(results)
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
                    if (myToken != sessionToken.get()) return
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
                            val gap = (now - lastPartialMs).coerceIn(80L, 2600L).toDouble()
                            smoothedPauseMs = smoothedPauseMs * 0.65 + gap * 0.35
                            partialUpdateCount += 1
                        }
                        lastPartialMs = now
                        lastVoiceEnergyMs = now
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

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = createRecognitionIntent(bcp47)
            runCatching {
                rec.startListening(intent)
            }.onFailure {
                clearTimers()
                destroyRecognizerNow()
                onError("Não foi possível iniciar o reconhecimento de voz. Use o modo Type.", true)
            }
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

    fun finishListening(): String {
        val captured = transcript.trim()
        stopListening()
        return captured
    }

    fun stopListening() {
        sessionToken.incrementAndGet()
        clearTimers()
        runOnMain {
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
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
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
                                if (level > 0.42f) {
                                    if (bargeAboveSinceMs == 0L) {
                                        bargeAboveSinceMs = now
                                    } else if (now - bargeAboveSinceMs > 250L) {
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
        silenceRunnable?.let { mainHandler.removeCallbacks(it) }
        silenceRunnable = null
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    fun destroy() {
        stopBargeInMonitor()
        stopListening()
    }
}
