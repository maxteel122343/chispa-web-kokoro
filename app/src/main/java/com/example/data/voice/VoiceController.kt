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

/**
 * Coordinates Android SpeechRecognizer (STT) and TextToSpeech (TTS) with
 * explicit BCP-47 language selection, optional continuous hands-free mode
 * (auto-submit after ~1.8s silence), and instant barge-in interruption.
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
    accessTokenProvider: suspend () -> String?,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val kokoroTtsPlayer = KokoroTtsPlayer(
        appContext,
        BuildConfig.CHISPA_TTS_URL,
        accessTokenProvider,
    )
    private var ttsReady = false
    private var isListening = false
    private var isContinuousSession = false
    private var latestPartialText = ""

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
                        mainHandler.post { onSpeakingChanged(false) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { onSpeakingChanged(false) }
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
                            CONTINUOUS_SILENCE_MS,
                        )
                        putExtra(
                            RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                            1500L,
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
                    // Ignore transient recognizer stop errors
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
                // Ignore transient cancel errors
            }
            onAudioLevel(0f)
        }
    }

    suspend fun fetchKokoroVoices(): List<KokoroVoice> = kokoroTtsPlayer.fetchVoices()

    fun speak(text: String, bcp47Language: String, kokoroVoiceId: String?) {
        mainHandler.post {
            stopSpeakingInternal()
            if (text.isBlank()) {
                onSpeakingChanged(false)
                return@post
            }
            val canUseKokoro = BuildConfig.CHISPA_TTS_URL
                .trim()
                .let { it.startsWith("http://") || it.startsWith("https://") } &&
                !BuildConfig.CHISPA_TTS_URL.contains("DEFAULT_VALUE")
            if (useKokoroFastApi() && !canUseKokoro) {
                onError("Kokoro-FastAPI URL is not configured. Choose Voz do sistema to speak offline.")
                return@post
            }
            if (useKokoroFastApi()) {
                if (kokoroVoiceId.isNullOrBlank()) {
                    onError("No Kokoro voice is selected for this language. Choose a voice or use Voz do sistema.")
                    return@post
                }
                kokoroTtsPlayer.speak(
                    text = text,
                    voice = kokoroVoiceId,
                    language = bcp47Language,
                    onStarted = { onSpeakingChanged(true) },
                    onFinished = { onSpeakingChanged(false) },
                    onFailed = { error ->
                        Log.w(TAG, "Kokoro-FastAPI failed; automatic fallback is disabled", error)
                        onError(
                            if (error is SupabaseSessionRequiredException) {
                                "Entre na sua conta para usar a voz Kokoro."
                            } else {
                                "Kokoro-FastAPI is unavailable. Choose Voz do sistema in Settings to speak offline."
                            },
                        )
                    },
                )
            } else {
                speakNative(text, bcp47Language)
            }
        }
    }

    private fun speakNative(text: String, bcp47Language: String) {
        if (!ttsReady) {
            onSpeakingChanged(false)
            return
        }
        try {
            val locale = Locale.forLanguageTag(bcp47Language)
            val result = tts?.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.UK
            }
            tts?.setSpeechRate(0.98f)
            tts?.setPitch(1.04f)
            val utteranceId = UUID.randomUUID().toString()
            onSpeakingChanged(true)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (error: Exception) {
            Log.w(TAG, "Android TTS failed", error)
            onSpeakingChanged(false)
        }
    }

    private fun stopSpeakingInternal() {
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
        mainHandler.postDelayed(silenceSubmitRunnable, CONTINUOUS_SILENCE_MS)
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

            // In continuous mode, treat silence/no-match cleanly without flashing an error banner.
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
