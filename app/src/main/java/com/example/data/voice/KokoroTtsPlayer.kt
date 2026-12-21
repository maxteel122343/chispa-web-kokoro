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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.ArrayDeque
import java.util.UUID

class KokoroTtsPlayer(
    context: Context,
    private val endpointUrl: String,
    private val accessTokenProvider: suspend () -> String?,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefetchSemaphore = Semaphore(permits = MAX_PARALLEL_PREFETCH)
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

    private enum class SegmentState { FETCHING, READY, FAILED }

    private class QueuedSegment(
        var state: SegmentState = SegmentState.FETCHING,
        var file: File? = null,
        var prefetchJob: Job? = null,
    )

    private val queue: ArrayDeque<QueuedSegment> = ArrayDeque()
    private val prefetchJobs: MutableList<Job> = mutableListOf()
    private var mediaPlayer: MediaPlayer? = null
    private var activeTempFile: File? = null

    private var activeRequestId = 0L
    private var queueOpen = false
    private var isPlayingItem = false
    private var sessionHasStarted = false
    private var sessionOnStarted: (() -> Unit)? = null
    private var sessionOnAllFinished: (() -> Unit)? = null
    private var sessionOnFailed: ((Throwable) -> Unit)? = null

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
        val sessionId = beginQueueSession(
            onStarted = onStarted,
            onAllFinished = onFinished,
            onFailed = onFailed,
        )
        enqueueSegment(sessionId, text, voice, language)
        finishQueueSession(sessionId)
    }

    fun beginQueueSession(
        onStarted: () -> Unit,
        onAllFinished: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ): Long {
        stopInternal()
        val sessionId = ++activeRequestId
        queueOpen = true
        isPlayingItem = false
        sessionHasStarted = false
        sessionOnStarted = onStarted
        sessionOnAllFinished = onAllFinished
        sessionOnFailed = onFailed
        return sessionId
    }

    fun enqueueSegment(
        sessionId: Long,
        text: String,
        voice: String,
        language: String,
    ) {
        val clean = text.trim()
        if (sessionId != activeRequestId || !queueOpen || clean.isEmpty()) return

        if (!isEndpointConfigured()) {
            failSession(sessionId, IllegalStateException("Kokoro TTS endpoint isn't configured"))
            return
        }

        val item = QueuedSegment()
        queue.addLast(item)

        val job = scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    prefetchSemaphore.withPermit {
                        fetchSegmentAudio(clean, voice, language)
                    }
                }
                if (sessionId != activeRequestId) {
                    file.delete()
                    return@launch
                }
                item.file = file
                item.state = SegmentState.READY
                pumpQueue(sessionId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: SupabaseSessionRequiredException) {
                Log.w(TAG, "Kokoro auth required during queued synthesis", error)
                failSession(sessionId, error)
            } catch (error: Exception) {
                Log.w(TAG, "Kokoro queued segment failed", error)
                if (sessionId != activeRequestId) return@launch
                item.state = SegmentState.FAILED
                if (!sessionHasStarted && queue.peekFirst() === item) {
                    failSession(sessionId, error)
                } else {
                    pumpQueue(sessionId)
                }
            } finally {
                prefetchJobs.remove(item.prefetchJob)
                item.prefetchJob = null
            }
        }
        item.prefetchJob = job
        prefetchJobs.add(job)
    }

    fun finishQueueSession(sessionId: Long) {
        if (sessionId != activeRequestId) return
        queueOpen = false
        pumpQueue(sessionId)
    }

    fun stop() {
        stopInternal()
    }

    fun release() {
        stopInternal()
        scope.cancel()
        httpClient.close()
    }

    private suspend fun fetchSegmentAudio(
        text: String,
        voice: String,
        language: String,
    ): File {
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
        return file
    }

    private fun pumpQueue(sessionId: Long) {
        if (sessionId != activeRequestId || isPlayingItem) return

        while (queue.isNotEmpty() && queue.peekFirst()?.state == SegmentState.FAILED) {
            val dropped = queue.removeFirst()
            dropped.file?.delete()
            dropped.file = null
        }

        val next = queue.peekFirst()
        if (next == null) {
            if (!queueOpen) {
                val callback = sessionOnAllFinished
                clearSessionState()
                activeRequestId++
                callback?.invoke()
            }
            return
        }

        if (next.state != SegmentState.READY) return

        queue.removeFirst()
        val file = next.file
        next.file = null
        if (file == null || !file.exists()) {
            pumpQueue(sessionId)
            return
        }

        isPlayingItem = true
        startMedia(file, sessionId)
    }

    private fun stopInternal() {
        activeRequestId++
        clearSessionState()
        cleanupMedia()
    }

    private fun clearSessionState() {
        queueOpen = false
        isPlayingItem = false
        sessionHasStarted = false
        sessionOnStarted = null
        sessionOnAllFinished = null
        sessionOnFailed = null

        prefetchJobs.toList().forEach { it.cancel() }
        prefetchJobs.clear()

        while (queue.isNotEmpty()) {
            val item = queue.removeFirst()
            item.prefetchJob?.cancel()
            item.prefetchJob = null
            item.file?.delete()
            item.file = null
        }
    }

    private fun startMedia(file: File, sessionId: Long) {
        activeTempFile = file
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
                    if (sessionId != activeRequestId) {
                        cleanupMedia()
                        return@setOnPreparedListener
                    }
                    try {
                        start()
                        if (!sessionHasStarted) {
                            sessionHasStarted = true
                            sessionOnStarted?.invoke()
                        }
                    } catch (error: Exception) {
                        handleMediaFailure(sessionId, error)
                    }
                }
                setOnCompletionListener {
                    if (sessionId == activeRequestId) {
                        cleanupMedia()
                        isPlayingItem = false
                        pumpQueue(sessionId)
                    }
                }
                setOnErrorListener { _, what, extra ->
                    handleMediaFailure(sessionId, IOException("MediaPlayer error ($what/$extra)"))
                    true
                }
                prepareAsync()
            }
        } catch (error: Exception) {
            handleMediaFailure(sessionId, error)
        }
    }

    private fun handleMediaFailure(sessionId: Long, error: Throwable) {
        if (sessionId != activeRequestId) return
        cleanupMedia()
        isPlayingItem = false
        if (!sessionHasStarted) {
            failSession(sessionId, error)
        } else {
            Log.w(TAG, "Kokoro segment playback error; advancing queue", error)
            pumpQueue(sessionId)
        }
    }

    private fun failSession(sessionId: Long, error: Throwable) {
        if (sessionId != activeRequestId) return
        Log.w(TAG, "Kokoro session failed", error)
        val callback = sessionOnFailed
        activeRequestId++
        clearSessionState()
        cleanupMedia()
        callback?.invoke(error)
    }

    private fun cleanupMedia() {
        try {
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) {
            // Best-effort cleanup for a stopped or already released player.
        }
        mediaPlayer = null
        activeTempFile?.delete()
        activeTempFile = null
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
        private const val MAX_PARALLEL_PREFETCH = 3
    }
}

