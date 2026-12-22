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
    private var smoothedPauseMs: Double = 420.0
    private var partialUpdateCount: Int = 0
    private var adaptiveSilenceMsActive: Long = 1650L

    // Lightweight AudioRecord RMS monitor for live barge-in while speaking
    private var monitorThread: Thread? = null
    @Volatile
    private var monitoring = false
    @Volatile
    private var bargeInArmed = false
    private var bargeAboveSinceMs: Long = 0L

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun createRecognitionIntent(bcp47: String): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // Keep Android's built-in endpointing generous so slow speakers and thinking pauses
            // aren't cut off; our adaptive timer handles natural turn-taking.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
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
            smoothedPauseMs = 420.0
            partialUpdateCount = 0
            adaptiveSilenceMsActive = silenceMs.coerceIn(1100L, 2600L)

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
                    if (normalized > 0.22f) {
                        val now = System.currentTimeMillis()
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
                    onLevel(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (myToken != sessionToken.get()) return
                    clearTimers()
                    destroyRecognizerNow()
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            onEnd(transcript.isNotBlank())
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            onError("Permissão de microfone negada. Libere nas configurações do app ou use Type.", true)
                        }
                        SpeechRecognizer.ERROR_AUDIO -> {
                            onError("Erro ao capturar áudio do microfone. Tente novamente ou digite.", true)
                        }
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                            onError("Reconhecimento de voz sem rede. Verifique a conexão ou use o modo Type.", true)
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            onError("Microfone ocupado. Aguarde um instante e tente novamente.", false)
                        }
                        SpeechRecognizer.ERROR_SERVER,
                        11 -> { // ERROR_SERVER_DISCONNECTED
                            onError("Serviço de reconhecimento de voz desconectado. Tente novamente ou use Type.", false)
                        }
                        12, // ERROR_LANGUAGE_NOT_SUPPORTED
                        13 -> { // ERROR_LANGUAGE_UNAVAILABLE
                            onError("Idioma ($bcp47) indisponível para reconhecimento de voz neste aparelho. Use Type ou baixe o pacote de voz.", true)
                        }
                        SpeechRecognizer.ERROR_CLIENT -> {
                            onError("Falha ao iniciar o microfone. Tente novamente ou use Type.", false)
                        }
                        else -> {
                            onError("Erro no reconhecimento de voz ($error). Tente novamente ou digite.", false)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (myToken != sessionToken.get()) return
                    clearTimers()
                    val best = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    val finalText = best.ifEmpty { transcript.trim() }
                    transcript = finalText
                    destroyRecognizerNow()
                    if (finalText.isNotEmpty()) {
                        onFinal(finalText)
                    } else {
                        onEnd(false)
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
            mainHandler.postDelayed(launch, 90L)
        } else {
            runOnMain(launch)
        }
        return true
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

        // Estimate speaker pace from elapsed time vs words spoken.
        val elapsedSec = if (speechStartMs > 0L) ((nowMs - speechStartMs) / 1000.0).coerceAtLeast(0.6) else 1.0
        val wpm = (wordCount / elapsedSec) * 60.0

        var target = baseSilenceMs.toDouble()
        // Adapt to user's observed pause rhythm
        if (partialUpdateCount >= 2) {
            target = (smoothedPauseMs * 1.9).coerceIn(1200.0, 2500.0)
        }
        // Slow speakers get extra breathing room; fast steady speakers get snappier response
        when {
            wpm < 85.0 && wordCount >= 2 -> target += 450.0
            wpm > 155.0 && wordCount >= 5 && !looksIncomplete -> target -= 250.0
        }
        if (looksIncomplete) target += 600.0
        if (endsWithFinalPunct && wordCount >= 3) target -= 350.0

        return target.toLong().coerceIn(1150L, 2800L)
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
                // If user still produced vocal energy or a partial recently, keep waiting.
                if (lastVoiceEnergyMs > 0L && sinceEnergy < 650L) {
                    mainHandler.postDelayed(this, 450L)
                    return
                }
                if (lastPartialMs > 0L && sincePartial < adaptiveSilenceMsActive - 80L) {
                    val remaining = (adaptiveSilenceMsActive - sincePartial).coerceIn(200L, 1200L)
                    mainHandler.postDelayed(this, remaining)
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

    private fun destroyRecognizerNow() {
        val current = recognizer
        recognizer = null
        if (current != null) {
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
        monitoring = true
        bargeInArmed = true
        bargeAboveSinceMs = 0L

        monitorThread = Thread {
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuf <= 0) return@Thread
            val bufferSize = maxOf(minBuf, 2048)
            val record = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            }.getOrNull() ?: return@Thread

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { record.release() }
                return@Thread
            }

            val samples = ShortArray(1024)
            runCatching { record.startRecording() }
            try {
                while (monitoring) {
                    val read = record.read(samples, 0, samples.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            val norm = samples[i] / 32768.0
                            sum += norm * norm
                        }
                        val rms = sqrt(sum / read)
                        val level = min(1.0, rms * 5.0).toFloat()
                        mainHandler.post { onLevel(level) }

                        if (bargeInArmed) {
                            if (level > 0.42f) {
                                val now = System.currentTimeMillis()
                                if (bargeAboveSinceMs == 0L) {
                                    bargeAboveSinceMs = now
                                } else if (now - bargeAboveSinceMs > 250L) {
                                    bargeInArmed = false
                                    bargeAboveSinceMs = 0L
                                    mainHandler.post { onBargeIn() }
                                    break
                                }
                            } else {
                                bargeAboveSinceMs = 0L
                            }
                        }
                    }
                }
            } finally {
                runCatching { record.stop() }
                runCatching { record.release() }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    fun stopBargeInMonitor() {
        bargeInArmed = false
        monitoring = false
        monitorThread = null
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
