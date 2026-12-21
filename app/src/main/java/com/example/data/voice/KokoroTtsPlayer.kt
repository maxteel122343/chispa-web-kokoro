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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Authenticated Kokoro-FastAPI TTS player supporting:
 * - Supabase Bearer JWT authentication on GET /api/tts and POST /api/tts
 * - Turn-scoped segment queue with parallel prefetch (up to 3) and strict FIFO sequential playback
 * - Full barge-in cancellation and temp `.mp3` cleanup
 * - Light throttled warm-up (`GET` voice catalog)
 */
class KokoroTtsPlayer(
    context: Context,
    private val endpointUrl: String,
    private val accessTokenProvider: () -> String? = { null },
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val httpClient = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 12_000L
            requestTimeoutMillis = 120_000L
            socketTimeoutMillis = 120_000L
        }
    }

    private val prefetchSemaphore = Semaphore(MAX_PARALLEL_PREFETCH)
    private var mediaPlayer: MediaPlayer? = null
    private var activePlayingFile: File? = null
    private var activeRequestId = 0L
    private var activeTurn: TurnState? = null
    private var lastWarmUpAtMs = 0L

    private class TurnState(
        val turnId: Long,
        val voice: String,
        val language: String,
        val onStarted: () -> Unit,
        val onFinished: () -> Unit,
        val onFailed: (Throwable) -> Unit,
    ) {
        val queuedIndexes = Channel<Int>(Channel.UNLIMITED)
        val prefetched = ConcurrentHashMap<Int, CompletableDeferred<File>>()
        val prefetchJobs = mutableListOf<Job>()
        val tempFiles = ConcurrentHashMap.newKeySet<File>()
        var playbackJob: Job? = null
        var startedNotified = false
        var ended = false
    }

    suspend fun fetchVoices(): List<KokoroVoice> = withContext(Dispatchers.IO) {
        if (!isEndpointConfigured()) {
            throw IOException("Kokoro TTS endpoint isn't configured")
        }
        val token = requireAccessToken()

        val response = httpClient.get(endpointUrl) {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        val status = response.status.value
        if (status == 401) {
            throw SupabaseSessionRequiredException("Entre na sua conta para carregar as vozes Kokoro.")
        }
        if (status !in 200..299) {
            throw IOException("Kokoro voice catalog returned HTTP $status")
        }

        val voices = response.body<List<KokoroVoice>>()
        if (voices.isEmpty() || voices.any { it.id.isBlank() || it.name.isBlank() }) {
            throw IOException("Kokoro returned an empty or invalid voice catalog")
        }
        voices
    }

    /**
     * Lightweight, throttled wake-up call (GET voice catalog) to reduce cold-start latency
     * without blocking the UI. Safe to call when opening the Voice screen.
     */
    fun warmUp() {
        val now = System.currentTimeMillis()
        if (now - lastWarmUpAtMs < WARM_UP_THROTTLE_MS) return
        if (!isEndpointConfigured() || accessTokenProvider().isNullOrBlank()) return
        lastWarmUpAtMs = now
        scope.launch(Dispatchers.IO) {
            try {
                fetchVoices()
            } catch (_: CancellationException) {
                // Ignored
            } catch (ex: Exception) {
                Log.d(TAG, "Kokoro warm-up skipped/failed: ${ex.message}")
            }
        }
    }

    fun beginTurn(
        voice: String,
        language: String,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ): Long {
        stopInternal()
        val turnId = ++activeRequestId

        if (!isEndpointConfigured()) {
            onFailed(IllegalStateException("Kokoro TTS endpoint isn't configured"))
            return turnId
        }
        if (accessTokenProvider().isNullOrBlank()) {
            onFailed(SupabaseSessionRequiredException("Entre na sua conta para usar a voz Kokoro."))
            return turnId
        }

        val state = TurnState(
            turnId = turnId,
            voice = voice,
            language = language,
            onStarted = onStarted,
            onFinished = onFinished,
            onFailed = onFailed,
        )
        activeTurn = state

        state.playbackJob = scope.launch {
            try {
                for (segmentIndex in state.queuedIndexes) {
                    if (state.turnId != activeRequestId || state.ended) break
                    val deferred = state.prefetched[segmentIndex] ?: continue
                    val file = try {
                        deferred.await()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Throwable) {
                        failTurn(state, err)
                        return@launch
                    }

                    if (state.turnId != activeRequestId || state.ended) {
                        safeDeleteFile(state, file)
                        break
                    }

                    val completed = CompletableDeferred<Unit>()
                    startMedia(
                        state = state,
                        file = file,
                        onSegmentDone = { completed.complete(Unit) },
                        onSegmentFailed = { err -> completed.completeExceptionally(err) },
                    )
                    try {
                        completed.await()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Throwable) {
                        failTurn(state, err)
                        return@launch
                    }
                }

                if (state.turnId == activeRequestId && !state.ended) {
                    state.ended = true
                    activeTurn = null
                    cleanupTurnFiles(state)
                    state.onFinished()
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        return turnId
    }

    fun enqueueSegment(turnId: Long, index: Int, text: String) {
        val state = activeTurn ?: return
        if (state.turnId != turnId || state.turnId != activeRequestId || state.ended) return
        val clean = text.trim()
        if (clean.isEmpty()) return

        val token = accessTokenProvider()?.takeIf { it.isNotBlank() }
        if (token == null) {
            failTurn(state, SupabaseSessionRequiredException("Entre na sua conta para usar a voz Kokoro."))
            return
        }

        val deferred = CompletableDeferred<File>()
        state.prefetched[index] = deferred
        state.queuedIndexes.trySend(index)

        val job = scope.launch(Dispatchers.IO) {
            try {
                val file = prefetchSemaphore.withPermit {
                    synthesizeToTempFile(
                        token = token,
                        text = clean,
                        voice = state.voice,
                        language = state.language,
                    )
                }
                if (state.turnId != activeRequestId || state.ended) {
                    file.delete()
                    deferred.cancel()
                } else {
                    state.tempFiles += file
                    deferred.complete(file)
                }
            } catch (ce: CancellationException) {
                deferred.cancel(ce)
                throw ce
            } catch (err: Exception) {
                deferred.completeExceptionally(err)
            }
        }
        state.prefetchJobs += job
    }

    fun finishTurn(turnId: Long) {
        val state = activeTurn ?: return
        if (state.turnId != turnId || state.ended) return
        state.queuedIndexes.close()
    }

    fun speak(
        text: String,
        voice: String,
        language: String,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        val turnId = beginTurn(voice, language, onStarted, onFinished, onFailed)
        enqueueSegment(turnId, 0, text)
        finishTurn(turnId)
    }

    fun stop() {
        stopInternal()
    }

    fun release() {
        stopInternal()
        scope.cancel()
        httpClient.close()
    }

    private suspend fun synthesizeToTempFile(
        token: String,
        text: String,
        voice: String,
        language: String,
    ): File {
        val response: HttpResponse = httpClient.post(endpointUrl) {
            header(HttpHeaders.Authorization, "Bearer $token")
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
        val status = response.status.value
        if (status == 401) {
            throw SupabaseSessionRequiredException("Entre na sua conta para usar a voz Kokoro.")
        }
        if (status !in 200..299) {
            throw IOException("Kokoro TTS returned HTTP $status")
        }
        val bytes = response.body<ByteArray>()
        if (bytes.size < MIN_AUDIO_BYTES) {
            throw IOException("Kokoro TTS returned an empty or invalid audio response")
        }
        val file = File(appContext.cacheDir, "chispa-kokoro-${UUID.randomUUID()}.mp3")
        file.writeBytes(bytes)
        return file
    }

    private fun startMedia(
        state: TurnState,
        file: File,
        onSegmentDone: () -> Unit,
        onSegmentFailed: (Throwable) -> Unit,
    ) {
        cleanupMedia()
        activePlayingFile = file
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
                    if (state.turnId != activeRequestId || state.ended) {
                        cleanupMedia()
                        safeDeleteFile(state, file)
                        return@setOnPreparedListener
                    }
                    try {
                        start()
                        if (!state.startedNotified) {
                            state.startedNotified = true
                            state.onStarted()
                        }
                    } catch (error: Exception) {
                        cleanupMedia()
                        safeDeleteFile(state, file)
                        onSegmentFailed(error)
                    }
                }
                setOnCompletionListener {
                    cleanupMedia()
                    safeDeleteFile(state, file)
                    if (state.turnId == activeRequestId && !state.ended) {
                        onSegmentDone()
                    }
                }
                setOnErrorListener { _, what, extra ->
                    cleanupMedia()
                    safeDeleteFile(state, file)
                    if (state.turnId == activeRequestId && !state.ended) {
                        onSegmentFailed(IOException("MediaPlayer error ($what/$extra)"))
                    }
                    true
                }
                prepareAsync()
            }
        } catch (error: Exception) {
            cleanupMedia()
            safeDeleteFile(state, file)
            onSegmentFailed(error)
        }
    }

    private fun failTurn(state: TurnState, error: Throwable) {
        if (state.turnId != activeRequestId || state.ended) return
        Log.w(TAG, "Kokoro playback turn failed", error)
        state.ended = true
        activeRequestId++
        activeTurn = null
        state.queuedIndexes.close()
        state.prefetchJobs.forEach { it.cancel() }
        state.playbackJob?.cancel()
        cleanupMedia()
        cleanupTurnFiles(state)
        state.onFailed(error)
    }

    private fun stopInternal() {
        activeRequestId++
        val current = activeTurn
        activeTurn = null
        if (current != null) {
            current.ended = true
            current.queuedIndexes.close()
            current.prefetchJobs.forEach { it.cancel() }
            current.playbackJob?.cancel()
            cleanupTurnFiles(current)
        }
        cleanupMedia()
    }

    private fun safeDeleteFile(state: TurnState, file: File) {
        state.tempFiles.remove(file)
        file.delete()
    }

    private fun cleanupTurnFiles(state: TurnState) {
        state.tempFiles.forEach { it.delete() }
        state.tempFiles.clear()
    }

    private fun cleanupMedia() {
        try {
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) {
            // Best-effort cleanup
        }
        mediaPlayer = null
        activePlayingFile?.delete()
        activePlayingFile = null
    }

    private fun requireAccessToken(): String =
        accessTokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw SupabaseSessionRequiredException("Entre na sua conta para usar a voz Kokoro.")

    private fun isEndpointConfigured(): Boolean {
        val url = endpointUrl.trim()
        return (url.startsWith("http://") || url.startsWith("https://")) &&
            !url.contains("DEFAULT_VALUE")
    }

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
        private const val WARM_UP_THROTTLE_MS = 5 * 60 * 1000L
    }
}
