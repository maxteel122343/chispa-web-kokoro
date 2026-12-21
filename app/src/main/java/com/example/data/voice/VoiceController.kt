package com.example.data.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.BuildConfig
import com.example.data.remote.SupabaseSessionRequiredException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * Coordinates Android SpeechRecognizer (STT) and TTS (authenticated Kokoro-FastAPI queue
 * or offline Android TextToSpeech) with explicit BCP-47 language selection, optional
 * continuous hands-free mode (default ~1.8s silence, configurable), and instant barge-in.
 */
class VoiceController(
    context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onAudioLevel: (Float) -> Unit,
    private val onError: (String) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onSilenceTimeout: () -> Unit = {},
    private val useKokoroFastApi: () -> Boolean,
    private val accessTokenProvider: () -> String? = { null },
    private val continuousSilenceMsProvider: () -> Long = { CONTINUOUS_SILENCE_MS },
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val kokoroTtsPlayer = KokoroTtsPlayer(
        context = appContext,
        endpointUrl = BuildConfig.CHISPA_TTS_URL,
        accessTokenProvider = accessTokenProvider,
    )
    private var ttsReady = false
    private var isListening = false
    private var isContinuousSession = false
    private var latestPartialText = ""

    private var activeQueueTurnId = -1L
    private var activeQueueUsingKokoro = false
    private var activeQueueLanguage = "en-GB"
    private val nativePendingUtterances = AtomicInteger(0)
    private var nativeQueueClosed = false

    private val silenceSubmitRunnable = Runnable {
        if (isListening && isContinuousSession && latestPartialText.isNotBlank()) {
            val captured = latestPartialText.trim()
            latestPartialText = ""
            isListening = false
            onAudioLevel(0f)
            try {
                speechRecognizer?.cancel()
            } catch (_: Throwable) {
                // Safe cancel
            }
            if (captured.isNotEmpty()) {
                onFinalResult(captured)
            }
        }
    }

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { onSpeakingChanged(true) }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            val remaining = nativePendingUtterances.decrementAndGet().coerceAtLeast(0)
                            if (remaining == 0 && nativeQueueClosed) {
                                onSpeakingChanged(false)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            nativePendingUtterances.set(0)
                            nativeQueueClosed = true
                            onSpeakingChanged(false)
                        }
                    }
                })
            }
        } catch (_: Throwable) {
            ttsReady = false
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean = try {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    } catch (_: Throwable) {
        false
    }

    fun warmUpKokoro() {
        if (useKokoroFastApi()) {
            kokoroTtsPlayer.warmUp()
        }
    }

    fun startListening(bcp47Language: String, continuousMode: Boolean = false) {
        mainHandler.post {
            stopSpeakingInternal()
            clearSilenceTimer()
            latestPartialText = ""
            isContinuousSession = continuousMode

            if (!isSpeechRecognitionAvailable()) {
                isContinuousSession = false
                onError("Speech recognition isn't available on this device. Tap Type to chat!")
                return@post
            }

            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                        setRecognitionListener(createListener())
                    }
                }
                val silenceMs = continuousSilenceMsProvider().coerceIn(900L, 3500L)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47Language)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47Language)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    if (continuousMode) {
                        putExtra(
                            RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                            silenceMs,
                        )
                        putExtra(
                            RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                            (silenceMs - 300L).coerceAtLeast(600L),
                        )
                    }
                }
                isListening = true
                onAudioLevel(0.15f)
                speechRecognizer?.startListening(intent)
            } catch (_: Throwable) {
                isListening = false
                isContinuousSession = false
                onAudioLevel(0f)
                onError("Couldn't start the microphone recognizer. Tap Type to chat instead.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            clearSilenceTimer()
            latestPartialText = ""
            if (isListening) {
                isListening = false
                try {
                    speechRecognizer?.stopListening()
                } catch (_: Throwable) {
                    // Ignore
                }
                onAudioLevel(0f)
            }
        }
    }

    fun cancelListening() {
        mainHandler.post {
            clearSilenceTimer()
            latestPartialText = ""
            isContinuousSession = false
            isListening = false
            try {
                speechRecognizer?.cancel()
            } catch (_: Throwable) {
                // Ignore
            }
            onAudioLevel(0f)
        }
    }

    suspend fun fetchKokoroVoices(): List<KokoroVoice> = kokoroTtsPlayer.fetchVoices()

    fun beginSpeechQueue(bcp47Language: String, kokoroVoiceId: String?): Boolean {
        var accepted = true
        mainHandler.post {
            stopSpeakingInternal()
            activeQueueLanguage = bcp47Language
            nativePendingUtterances.set(0)
            nativeQueueClosed = false

            if (useKokoroFastApi()) {
                if (!isKokoroUrlConfigured()) {
                    activeQueueTurnId = -1L
                    activeQueueUsingKokoro = false
                    accepted = false
                    onError("URL do Kokoro-FastAPI não configurada. Escolha Voz do sistema em Settings.")
                    return@post
                }
                if (kokoroVoiceId.isNullOrBlank()) {
                    activeQueueTurnId = -1L
                    activeQueueUsingKokoro = false
                    accepted = false
                    onError("Nenhuma voz Kokoro selecionada para este idioma.")
                    return@post
                }
                activeQueueUsingKokoro = true
                activeQueueTurnId = kokoroTtsPlayer.beginTurn(
                    voice = kokoroVoiceId,
                    language = bcp47Language,
                    onStarted = { onSpeakingChanged(true) },
                    onFinished = { onSpeakingChanged(false) },
                    onFailed = { error ->
                        Log.w(TAG, "Kokoro-FastAPI failed; automatic fallback is disabled", error)
                        onError(formatKokoroError(error))
                    },
                )
            } else {
                activeQueueUsingKokoro = false
                activeQueueTurnId = -1L
                prepareNativeTtsLanguage(bcp47Language)
            }
        }
        return accepted
    }

    fun enqueueSpeechSegment(index: Int, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        mainHandler.post {
            if (activeQueueUsingKokoro) {
                if (activeQueueTurnId >= 0L) {
                    kokoroTtsPlayer.enqueueSegment(activeQueueTurnId, index, clean)
                }
            } else {
                speakNativeSegment(clean, queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD)
            }
        }
    }

    fun finishSpeechQueue() {
        mainHandler.post {
            if (activeQueueUsingKokoro) {
                if (activeQueueTurnId >= 0L) {
                    kokoroTtsPlayer.finishTurn(activeQueueTurnId)
                }
            } else {
                nativeQueueClosed = true
                if (nativePendingUtterances.get() <= 0) {
                    onSpeakingChanged(false)
                }
            }
        }
    }

    fun speak(text: String, bcp47Language: String, kokoroVoiceId: String?) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            mainHandler.post { onSpeakingChanged(false) }
            return
        }
        beginSpeechQueue(bcp47Language, kokoroVoiceId)
        enqueueSpeechSegment(0, clean)
        finishSpeechQueue()
    }

    private fun prepareNativeTtsLanguage(bcp47Language: String) {
        if (!ttsReady) return
        try {
            val locale = Locale.forLanguageTag(bcp47Language)
            val result = tts?.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.UK
            }
            tts?.setSpeechRate(0.98f)
            tts?.setPitch(1.04f)
        } catch (_: Throwable) {
            // Safe fallback
        }
    }

    private fun speakNativeSegment(text: String, queueMode: Int) {
        if (!ttsReady) {
            onSpeakingChanged(false)
            return
        }
        try {
            if (queueMode == TextToSpeech.QUEUE_FLUSH) {
                prepareNativeTtsLanguage(activeQueueLanguage)
            }
            nativePendingUtterances.incrementAndGet()
            val utteranceId = UUID.randomUUID().toString()
            onSpeakingChanged(true)
            tts?.speak(text, queueMode, null, utteranceId)
        } catch (error: Exception) {
            Log.w(TAG, "Android TTS failed", error)
            nativePendingUtterances.set(0)
            onSpeakingChanged(false)
        }
    }

    private fun stopSpeakingInternal() {
        activeQueueTurnId = -1L
        nativePendingUtterances.set(0)
        nativeQueueClosed = true
        kokoroTtsPlayer.stop()
        try {
            tts?.stop()
        } catch (_: Throwable) {
            // Safe cleanup
        }
        onSpeakingChanged(false)
    }

    fun stopSpeaking() {
        mainHandler.post { stopSpeakingInternal() }
    }

    private fun clearSilenceTimer() {
        mainHandler.removeCallbacks(silenceSubmitRunnable)
    }

    private fun scheduleSilenceSubmit() {
        if (!isContinuousSession || latestPartialText.isBlank()) return
        clearSilenceTimer()
        mainHandler.postDelayed(
            silenceSubmitRunnable,
            continuousSilenceMsProvider().coerceIn(900L, 3500L),
        )
    }

    private fun isKokoroUrlConfigured(): Boolean = BuildConfig.CHISPA_TTS_URL
        .trim()
        .let { it.startsWith("http://") || it.startsWith("https://") } &&
        !BuildConfig.CHISPA_TTS_URL.contains("DEFAULT_VALUE")

    private fun formatKokoroError(error: Throwable): String = when (error) {
        is SupabaseSessionRequiredException ->
            error.message ?: "Entre na sua conta em Settings para usar a voz Kokoro."
        else -> {
            val detail = error.message?.takeIf { it.isNotBlank() } ?: error::class.simpleName.orEmpty()
            "Kokoro-FastAPI falhou ($detail). Escolha Voz do sistema em Settings para modo offline."
        }
    }

    private fun createListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
            onAudioLevel(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            clearSilenceTimer()
            isListening = false
            onAudioLevel(0f)
        }

        override fun onError(error: Int) {
            clearSilenceTimer()
            val pending = latestPartialText.trim()
            latestPartialText = ""
            isListening = false
            onAudioLevel(0f)

            if (isContinuousSession &&
                (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
            ) {
                if (pending.isNotEmpty()) {
                    onFinalResult(pending)
                } else {
                    onSilenceTimeout()
                }
                return
            }

            isContinuousSession = false
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue. Try again or tap Type."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — hold to speak again or tap Type."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Hold the button while talking."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs network access on this device. Tap Type anytime."
                else -> "Couldn't hear that clearly. Give it another go or tap Type."
            }
            onError(msg)
        }

        override fun onResults(results: Bundle?) {
            clearSilenceTimer()
            val fallbackPartial = latestPartialText.trim()
            latestPartialText = ""
            isListening = false
            onAudioLevel(0f)
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
                .ifEmpty { fallbackPartial }
            if (text.isNotEmpty()) {
                onFinalResult(text)
            } else if (isContinuousSession) {
                onSilenceTimeout()
            } else {
                onError("Didn't catch any words. Try again or tap Type.")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                latestPartialText = text
                onPartialResult(text)
                scheduleSilenceSubmit()
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        mainHandler.post {
            clearSilenceTimer()
            isContinuousSession = false
            isListening = false
            try {
                speechRecognizer?.destroy()
            } catch (_: Throwable) {
                // Ignore
            }
            speechRecognizer = null
            kokoroTtsPlayer.release()
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Throwable) {
                // Ignore
            }
            tts = null
        }
    }

    companion object {
        private const val TAG = "VoiceController"
        const val CONTINUOUS_SILENCE_MS = 1800L
    }
}
