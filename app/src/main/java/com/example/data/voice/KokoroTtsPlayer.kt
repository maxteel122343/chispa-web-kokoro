package com.example.data.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.remote.SupabaseSessionRequiredException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID

class KokoroTtsPlayer(
    context: Context,
    private val endpointUrl: String,
    private val accessTokenProvider: suspend () -> String?,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val httpClient = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000L
            requestTimeoutMillis = 180_000L
            socketTimeoutMillis = 180_000L
        }
    }

    private var requestJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tempAudioFile: File? = null
    private var activeRequestId = 0L

    suspend fun fetchVoices(): List<KokoroVoice> = withContext(Dispatchers.IO) {
        if (!isEndpointConfigured()) {
            throw IOException("Kokoro TTS endpoint isn't configured")
        }

        val accessToken = requireAccessToken()
        val response = httpClient.get(endpointUrl) {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        if (response.status.value == 401) {
            throw SupabaseSessionRequiredException()
        }
        if (response.status.value !in 200..299) {
            throw IOException("Kokoro voice catalog returned HTTP ${response.status.value}")
        }

        val voices = response.body<List<KokoroVoice>>()
        if (voices.isEmpty() || voices.any { it.id.isBlank() || it.name.isBlank() }) {
            throw IOException("Kokoro returned an empty or invalid voice catalog")
        }
        voices
    }

    fun speak(
        text: String,
        voice: String,
        language: String,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        stopInternal()
        val requestId = ++activeRequestId

        if (!isEndpointConfigured()) {
            onFailed(IllegalStateException("Kokoro TTS endpoint isn't configured"))
            return
        }

        requestJob = scope.launch(Dispatchers.IO) {
            try {
                val accessToken = requireAccessToken()
                val response: HttpResponse = httpClient.post(endpointUrl) {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                    contentType(ContentType.Application.Json)
                    setBody(
                        KokoroTtsRequest(
                            text = text,
                            voice = voice,
                            language = language,
                            provider = "kokoro_fastapi",
                        ),
                    )
                }
                if (response.status.value == 401) {
                    throw SupabaseSessionRequiredException()
                }
                if (response.status.value !in 200..299) {
                    throw IOException("Kokoro TTS returned HTTP ${response.status.value}")
                }

                val bytes = response.body<ByteArray>()
                if (bytes.size < MIN_AUDIO_BYTES) {
                    throw IOException("Kokoro TTS returned an empty or invalid audio response")
                }

                val file = File(
                    appContext.cacheDir,
                    "chispa-kokoro-${UUID.randomUUID()}.mp3",
                )
                file.writeBytes(bytes)

                withContext(Dispatchers.Main) {
                    if (requestId == activeRequestId) {
                        startMedia(file, requestId, onStarted, onFinished, onFailed)
                    } else {
                        file.delete()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Kokoro request failed", error)
                withContext(Dispatchers.Main) {
                    if (requestId == activeRequestId) {
                        activeRequestId++
                        cleanupMedia()
                        onFailed(error)
                    }
                }
            }
        }
    }

    fun stop() {
        stopInternal()
    }

    fun release() {
        stopInternal()
        scope.cancel()
        httpClient.close()
    }

    private fun stopInternal() {
        activeRequestId++
        requestJob?.cancel()
        requestJob = null
        cleanupMedia()
    }

    private fun startMedia(
        file: File,
        requestId: Long,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        tempAudioFile = file
        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener {
                    if (requestId != activeRequestId) {
                        cleanupMedia()
                        return@setOnPreparedListener
                    }
                    try {
                        start()
                        onStarted()
                    } catch (error: Exception) {
                        fail(requestId, error, onFailed)
                    }
                }
                setOnCompletionListener {
                    if (requestId == activeRequestId) {
                        activeRequestId++
                        cleanupMedia()
                        onFinished()
                    }
                }
                setOnErrorListener { _, what, extra ->
                    fail(
                        requestId,
                        IOException("MediaPlayer error ($what/$extra)"),
                        onFailed,
                    )
                    true
                }
                prepareAsync()
            }
        } catch (error: Exception) {
            fail(requestId, error, onFailed)
        }
    }

    private fun fail(
        requestId: Long,
        error: Throwable,
        onFailed: (Throwable) -> Unit,
    ) {
        if (requestId != activeRequestId) return
        Log.w(TAG, "Kokoro playback failed", error)
        activeRequestId++
        cleanupMedia()
        onFailed(error)
    }

    private fun cleanupMedia() {
        try {
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) {
            // Best-effort cleanup for a stopped or already released player.
        }
        mediaPlayer = null
        tempAudioFile?.delete()
        tempAudioFile = null
    }

    private fun isEndpointConfigured(): Boolean {
        val url = endpointUrl.trim()
        return (url.startsWith("http://") || url.startsWith("https://")) &&
            !url.contains("DEFAULT_VALUE")
    }

    private suspend fun requireAccessToken(): String =
        accessTokenProvider()?.takeIf(String::isNotBlank)
            ?: throw SupabaseSessionRequiredException()

    @Serializable
    private data class KokoroTtsRequest(
        val text: String,
        val voice: String,
        val language: String,
        val provider: String,
    )

    companion object {
        private const val TAG = "KokoroTtsPlayer"
        private const val MIN_AUDIO_BYTES = 100
    }
}
