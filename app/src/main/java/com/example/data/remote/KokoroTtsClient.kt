package com.example.data.remote

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.KokoroVoice
import com.example.data.model.TtsVoiceMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URI
import java.util.Collections
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class KokoroTtsClient(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(4, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) : TextToSpeech.OnInitListener {
    private val defaultEndpoint = "https://seeker-zone-70-lindu.hf.space/v1/audio/speech"
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val requestToken = AtomicInteger(0)

    private val activeCalls: MutableSet<Call> = Collections.synchronizedSet(mutableSetOf())
    @Volatile
    private var activeJob: Job? = null
    @Volatile
    private var keepAliveJob: Job? = null
    private val warmupClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var mediaPlayerPrepared: Boolean = false
    @Volatile
    private var currentDesiredSpeed: Float = com.example.data.model.DEFAULT_VOICE_SPEED
    @Volatile
    private var currentMinSpeechSpeed: Float = com.example.data.model.MIN_VOICE_SPEED
    @Volatile
    private var activeVoiceMode: TtsVoiceMode? = null
    private val neutralAudioCache = object : LinkedHashMap<String, ByteArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean =
            size > MAX_CACHED_SEGMENTS
    }
    private var tempAudioFile: File? = null
    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false

    private var systemTts: TextToSpeech? = null
    @Volatile
    private var systemTtsReady = false
    @Volatile
    private var pendingSystemSpeech: (() -> Unit)? = null

    init {
        cleanupOrphanedTempFiles()
        runCatching {
            systemTts = TextToSpeech(context.applicationContext, this)
        }
    }

    private fun cleanupOrphanedTempFiles() {
        runCatching {
            context.cacheDir.listFiles { _, name ->
                name.startsWith("kokoro_") && name.endsWith(".mp3")
            }?.forEach { file ->
                runCatching { file.delete() }
            }
        }
    }

    override fun onInit(status: Int) {
        systemTtsReady = status == TextToSpeech.SUCCESS
        if (systemTtsReady) {
            val pending = pendingSystemSpeech
            pendingSystemSpeech = null
            mainHandler.post { pending?.invoke() }
        } else {
            Log.w(TAG, "System TextToSpeech init failed with status=$status")
            pendingSystemSpeech = null
        }
    }

    private fun speechEndpoint(): String =
        BuildConfig.KOKORO_FASTAPI_TTS_ENDPOINT.trim()
            .ifEmpty { BuildConfig.CHISPA_TTS_URL.trim() }
            .ifEmpty { defaultEndpoint }

    private fun voicesEndpoint(): String {
        val url = speechEndpoint()
        if (url.endsWith("/v1/audio/speech")) {
            return url.removeSuffix("/v1/audio/speech") + "/v1/audio/voices"
        }
        if (url.endsWith("/api/tts")) return url
        return runCatching {
            val uri = URI(url)
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            "${uri.scheme}://${uri.authority ?: (uri.host + portPart)}/v1/audio/voices"
        }.getOrDefault(url)
    }

    suspend fun fetchKokoroVoices(): List<KokoroVoice> = withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder().url(voicesEndpoint()).get()
        val apiKey = BuildConfig.KOKORO_TTS_API_KEY.trim()
        if (apiKey.isNotEmpty() && !apiKey.uppercase().contains("DEFAULT_VALUE")) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        }
        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Kokoro voice catalog returned HTTP ${resp.code}")
            }
            val raw = resp.body?.string().orEmpty()
            val elem = json.parseToJsonElement(raw)
            val arr: JsonArray = when (elem) {
                is JsonArray -> elem
                is JsonObject -> elem["voices"] as? JsonArray ?: JsonArray(emptyList())
                else -> JsonArray(emptyList())
            }
            val voices = arr.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> {
                        val id = item.contentOrNull?.trim().orEmpty()
                        if (id.isNotEmpty()) KokoroVoice(id, id) else null
                    }
                    is JsonObject -> {
                        val id = (item["id"] ?: item["voice"] ?: item["name"])
                            ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val name = (item["name"] ?: item["label"])
                            ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                            .ifEmpty { id }
                        if (id.isNotEmpty()) KokoroVoice(id, name) else null
                    }
                    else -> null
                }
            }
            if (voices.isEmpty()) {
                throw IllegalStateException("Kokoro returned an empty or invalid voice catalog")
            }
            voices
        }
    }

    /**
     * Ping leve no catálogo de vozes para acordar o servidor Hugging Face
     * e reutilizar a conexão TLS/HTTP no pool antes da primeira fala.
     */
    suspend fun warmupPing() = withContext(Dispatchers.IO) {
        if (activeJob?.isActive == true) return@withContext
        runCatching {
            val reqBuilder = Request.Builder().url(voicesEndpoint()).get()
            val apiKey = BuildConfig.KOKORO_TTS_API_KEY.trim()
            if (apiKey.isNotEmpty() && !apiKey.uppercase().contains("DEFAULT_VALUE")) {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }
            warmupClient.newCall(reqBuilder.build()).execute().use { resp ->
                resp.body?.close()
            }
        }
    }

    /**
     * Mantém o servidor Kokoro aquecido enquanto o modo voz contínuo/overlay
     * estiver ativo. Pula ciclos se já houver síntese/reprodução em andamento.
     */
    fun startKeepAlive(scope: CoroutineScope, intervalMs: Long = DEFAULT_KEEP_ALIVE_MS) {
        keepAliveJob?.cancel()
        keepAliveJob = scope.launch(Dispatchers.IO) {
            warmupPing()
            while (isActive) {
                delay(intervalMs)
                if (!isActive) break
                if (activeJob?.isActive != true) {
                    warmupPing()
                }
            }
        }
    }

    fun stopKeepAlive() {
        keepAliveJob?.cancel()
        keepAliveJob = null
    }

    /**
     * Sessão de fala progressiva produtor-consumidor: permite enviar frases à medida
     * que o streaming da IA fecha cada sentença, pré-carregando a próxima frase em
     * paralelo enquanto a atual toca. Sempre aguarda a síntese Kokoro completa.
     */
    internal data class ProgressiveSegment(
        val text: String,
        val voiceId: String? = null,
        val languageCode: String? = null,
        val speed: Float? = null,
    )

    class ProgressiveSpeechSession internal constructor(
        private val channel: Channel<ProgressiveSegment>,
        private val onCancel: () -> Unit,
    ) {
        @Volatile
        private var closed = false
        private val _enqueuedCount = AtomicInteger(0)

        fun enqueuedCount(): Int = _enqueuedCount.get()

        fun enqueueSegment(rawText: String) {
            enqueueSegment(rawText = rawText, voiceId = null, languageCode = null, speed = null)
        }

        fun enqueueSegment(rawText: String, voiceId: String?, languageCode: String?, speed: Float? = null) {
            if (closed) return
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return
            val normalizedSpeed = speed?.let { com.example.data.model.sanitizeVoiceSpeed(it) }
            if (channel.trySend(
                    ProgressiveSegment(
                        text = trimmed,
                        voiceId = voiceId?.trim()?.takeIf { it.isNotEmpty() },
                        languageCode = languageCode?.trim()?.takeIf { it.isNotEmpty() },
                        speed = normalizedSpeed,
                    ),
                ).isSuccess
            ) {
                _enqueuedCount.incrementAndGet()
            }
        }

        fun markInputComplete() {
            if (closed) return
            closed = true
            channel.close()
        }

        fun cancel() {
            if (!closed) {
                closed = true
                channel.close()
            }
            onCancel()
        }
    }

    fun openProgressiveSession(
        scope: CoroutineScope,
        languageCode: String,
        voiceMode: TtsVoiceMode,
        kokoroVoiceId: String?,
        speechSpeed: Float = com.example.data.model.DEFAULT_VOICE_SPEED,
        onStarted: () -> Unit = {},
        onSegmentStarted: (Int) -> Unit = {},
        onFinished: (segmentCount: Int) -> Unit = {},
        onError: (String) -> Unit = {},
    ): ProgressiveSpeechSession {
        stopAll()
        val myToken = requestToken.get()
        val channel = Channel<ProgressiveSegment>(capacity = Channel.UNLIMITED)
        val session = ProgressiveSpeechSession(
            channel = channel,
            onCancel = {
                if (myToken == requestToken.get()) {
                    stopAll()
                }
            },
        )

        val baseSpeed = com.example.data.model.sanitizeVoiceSpeed(speechSpeed)
        if (voiceMode == TtsVoiceMode.SYSTEM) {
            activeJob = scope.launch(Dispatchers.IO) {
                val collectedTexts = mutableListOf<String>()
                val collectedLangs = mutableListOf<String>()
                val collectedSpeeds = mutableListOf<Float>()
                for (seg in channel) {
                    if (myToken != requestToken.get()) return@launch
                    val cleaned = sanitizeForSpeech(seg.text)
                    if (cleaned.isNotEmpty()) {
                        collectedTexts.add(cleaned)
                        collectedLangs.add(seg.languageCode ?: languageCode)
                        collectedSpeeds.add(seg.speed ?: baseSpeed)
                    }
                }
                if (myToken != requestToken.get()) return@launch
                if (collectedTexts.isEmpty()) {
                    mainHandler.post { if (myToken == requestToken.get()) onFinished(0) }
                    return@launch
                }
                speakSegmentsWithSystemTts(
                    segments = collectedTexts,
                    segmentLanguages = collectedLangs,
                    segmentSpeeds = collectedSpeeds,
                    defaultSpeed = baseSpeed,
                    myToken = myToken,
                    loopSingleSegment = false,
                    onStarted = onStarted,
                    onSegmentStarted = onSegmentStarted,
                    onFinished = { onFinished(collectedTexts.size) },
                    onError = onError,
                )
            }
            return session
        }

        val defaultVoice = kokoroVoiceId?.trim().orEmpty()
        activeJob = scope.launch(Dispatchers.IO) {
            val prefetched = Channel<Deferred<Result<ByteArray>>>(capacity = 2)
            var currentDeferred: Deferred<Result<ByteArray>>? = null
            var playedCount = 0
            var startedNotified = false
            val prefetchJob = launch {
                try {
                    for (seg in channel) {
                        if (myToken != requestToken.get()) break
                        val cleaned = sanitizeForSpeech(seg.text)
                        if (cleaned.isEmpty()) continue
                        val resolvedVoice = seg.voiceId ?: defaultVoice
                        val resolvedSpeed = com.example.data.model.sanitizeVoiceSpeed(seg.speed ?: baseSpeed)
                        if (resolvedVoice.isEmpty()) {
                            prefetched.send(async { Result.failure(IllegalStateException("Nenhuma voz Kokoro configurada para este idioma.")) })
                            break
                        }
                        val deferred = async {
                            try {
                                Result.success(fetchKokoroAudioBytes(cleaned, resolvedVoice, resolvedSpeed))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure(e)
                            }
                        }
                        prefetched.send(deferred)
                    }
                } finally {
                    prefetched.close()
                }
            }
            try {
                while (myToken == requestToken.get()) {
                    val next = prefetched.receiveCatching().getOrNull() ?: break
                    currentDeferred = next
                    val bytes = next.await().getOrThrow()
                    currentDeferred = null
                    if (myToken != requestToken.get()) break

                    val segIndex = playedCount
                    val ok = playMp3AndAwait(bytes, myToken, playbackRate = 1f) { _ ->
                        if (!startedNotified) {
                            startedNotified = true
                            onStarted()
                        }
                        onSegmentStarted(segIndex)
                    }
                    if (!ok || myToken != requestToken.get()) break
                    playedCount++
                }

                if (myToken == requestToken.get()) {
                    val countFinal = playedCount
                    mainHandler.post {
                        if (myToken == requestToken.get()) onFinished(countFinal)
                    }
                }
            } catch (_: CancellationException) {
                currentDeferred?.cancel()
            } catch (e: Exception) {
                currentDeferred?.cancel()
                Log.e(TAG, "Kokoro progressive playback error: ${e.message}", e)
                if (myToken == requestToken.get()) {
                    mainHandler.post {
                        if (myToken == requestToken.get()) {
                            onError(e.message ?: "Kokoro-FastAPI indisponível.")
                        }
                    }
                }
            } finally {
                channel.close()
                prefetchJob.cancel()
                prefetched.close()
                while (true) {
                    val pending = prefetched.tryReceive().getOrNull() ?: break
                    pending.cancel()
                }
            }
        }

        return session
    }

    private fun sanitizeForSpeech(raw: String): String = raw
        .replace('*', ' ')
        .replace(SPEECH_MARKDOWN_REGEX, " ")
        .replace(SPEECH_WHITESPACE_REGEX, " ")
        .trim()

    private fun fetchKokoroAudioBytes(
        text: String,
        voice: String,
        speed: Float = com.example.data.model.DEFAULT_VOICE_SPEED,
        minSpeed: Float = com.example.data.model.MIN_VOICE_SPEED,
    ): ByteArray {
        val model = BuildConfig.KOKORO_TTS_MODEL.trim().ifEmpty { "kokoro" }
        val clampedSpeed = if (speed.isFinite() && speed > 0f) {
            speed.coerceIn(minSpeed, com.example.data.model.MAX_VOICE_SPEED)
        } else {
            com.example.data.model.DEFAULT_VOICE_SPEED
        }
        val payload = buildJsonObject {
            put("model", model)
            put("input", text)
            put("voice", voice)
            put("response_format", "mp3")
            put("speed", clampedSpeed.toDouble())
        }
        val reqBuilder = Request.Builder()
            .url(speechEndpoint())
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
        val apiKey = BuildConfig.KOKORO_TTS_API_KEY.trim()
        val hasApiKey = apiKey.isNotEmpty() && !apiKey.uppercase().contains("DEFAULT_VALUE")
        if (hasApiKey) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        } else {
            Log.w(TAG, "KOKORO_TTS_API_KEY is empty; endpoint may reject with HTTP 401")
        }
        val endpoint = speechEndpoint()
        val call = httpClient.newCall(reqBuilder.build())
        activeCalls.add(call)
        try {
            val bytes = call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    val rawBody = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                    val errMsg = parseKokoroErrorMessage(resp.code, rawBody)
                    Log.e(TAG, "Kokoro speech HTTP ${resp.code} url=$endpoint voice=$voice hasKey=$hasApiKey msg=$errMsg")
                    throw IllegalStateException(errMsg)
                }
                resp.body?.bytes() ?: ByteArray(0)
            }
            if (bytes.size < 100) {
                Log.e(TAG, "Kokoro returned empty/short audio (${bytes.size} bytes) voice=$voice")
                throw IllegalStateException("Kokoro TTS returned an empty or invalid audio response")
            }
            return bytes
        } finally {
            activeCalls.remove(call)
        }
    }

    private fun cacheKey(voice: String, text: String): String = "$voice|$text"

    private fun getCachedNeutralAudio(voice: String, text: String): ByteArray? =
        synchronized(neutralAudioCache) {
            neutralAudioCache[cacheKey(voice, text)]
        }

    private fun fetchOrGetCachedKokoroAudioBytes(
        text: String,
        voice: String,
        minSpeed: Float = com.example.data.model.MIN_VOICE_SPEED,
    ): ByteArray {
        getCachedNeutralAudio(voice, text)?.let { return it }
        val bytes = fetchKokoroAudioBytes(
            text = text,
            voice = voice,
            speed = com.example.data.model.DEFAULT_VOICE_SPEED,
            minSpeed = minSpeed,
        )
        if (bytes.size <= MAX_CACHED_AUDIO_BYTES) {
            synchronized(neutralAudioCache) {
                neutralAudioCache[cacheKey(voice, text)] = bytes
            }
        }
        return bytes
    }

    /**
     * Updates playback speed immediately on the active player without re-requesting Kokoro audio.
     * - When [restartCurrentSegment] is true (block loop mode), seeks back to 0ms at the new speed.
     * - When [restartCurrentSegment] is false (continuous mode), continues from the current position.
     * Returns true when handled live (or queued for an in-flight Kokoro download), false when the
     * caller should restart playback (e.g., offline system TTS).
     */
    fun updateLiveSpeechSpeed(
        newSpeed: Float,
        restartCurrentSegment: Boolean,
        onSpeedApplied: (effectiveDurationMs: Long, effectiveElapsedMs: Long) -> Unit = { _, _ -> },
    ): Boolean {
        val safeRate = if (newSpeed.isFinite() && newSpeed > 0f) {
            newSpeed.coerceIn(currentMinSpeechSpeed, com.example.data.model.MAX_VOICE_SPEED)
        } else {
            com.example.data.model.DEFAULT_VOICE_SPEED
        }
        currentDesiredSpeed = safeRate
        if (activeVoiceMode == TtsVoiceMode.KOKORO_FASTAPI) {
            val mp = mediaPlayer
            if (mp != null && mediaPlayerPrepared) {
                mainHandler.post {
                    if (mediaPlayer !== mp || !mediaPlayerPrepared) return@post
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            mp.playbackParams = mp.playbackParams
                                .setSpeed(safeRate)
                                .setPitch(1.0f)
                        }
                        if (restartCurrentSegment) {
                            mp.seekTo(0)
                        }
                        val rawDurationMs = runCatching { mp.duration.toLong() }.getOrDefault(0L)
                        val rawPositionMs = if (restartCurrentSegment) {
                            0L
                        } else {
                            runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                        }
                        val effectiveDurationMs = if (rawDurationMs > 0L) {
                            (rawDurationMs / safeRate).toLong()
                        } else {
                            0L
                        }
                        val effectiveElapsedMs = if (rawPositionMs > 0L) {
                            (rawPositionMs / safeRate).toLong()
                        } else {
                            0L
                        }
                        onSpeedApplied(effectiveDurationMs, effectiveElapsedMs)
                    }.onFailure { err ->
                        Log.w(TAG, "Unable to update live playbackParams speed=$safeRate", err)
                    }
                }
            }
            return true
        }
        if (activeVoiceMode == TtsVoiceMode.SYSTEM) {
            runCatching { systemTts?.setSpeechRate(safeRate) }
            return false
        }
        return false
    }

    private suspend fun playMp3AndAwait(
        bytes: ByteArray,
        myToken: Int,
        playbackRate: Float = 1f,
        useLiveSpeed: Boolean = false,
        onSegmentReady: (effectiveDurationMs: Long) -> Unit,
    ): Boolean {
        val temp = File(context.cacheDir, "kokoro_${UUID.randomUUID()}.mp3")
        try {
            withContext(Dispatchers.IO) {
                temp.writeBytes(bytes)
            }
        } catch (e: Exception) {
            runCatching { temp.delete() }
            throw e
        }

        val completed = CompletableDeferred<Boolean>()
        var createdPlayer: MediaPlayer? = null
        try {
            withContext(Dispatchers.Main) {
                if (myToken != requestToken.get()) {
                    runCatching { temp.delete() }
                    completed.complete(false)
                    return@withContext
                }
                // Release any stale player before creating a new one on the main thread.
                releasePlayerOnMain()

                val player = MediaPlayer()
                createdPlayer = player
                mediaPlayer = player
                tempAudioFile = temp

                val started = runCatching {
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    player.setVolume(1f, 1f)
                    player.setDataSource(temp.absolutePath)
                    player.setOnPreparedListener { mp ->
                        if (myToken != requestToken.get() || mediaPlayer !== mp) {
                            releaseSpecificPlayerOnMain(mp, temp)
                            if (!completed.isCompleted) completed.complete(false)
                            return@setOnPreparedListener
                        }
                        runCatching {
                            requestPlaybackAudioFocus()
                            val am = audioManager
                            if (am != null) {
                                val vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val muted = am.isStreamMute(AudioManager.STREAM_MUSIC)
                                Log.d(TAG, "Starting Kokoro MP3 playback mode=${am.mode} musicVol=$vol/$maxVol muted=$muted")
                                if (muted) {
                                    Log.w(TAG, "STREAM_MUSIC is muted while playing Kokoro audio")
                                }
                            }
                            val resolvedRate = if (useLiveSpeed) currentDesiredSpeed else playbackRate
                            val safePlaybackRate = resolvedRate.takeIf { it.isFinite() && it > 0f } ?: 1f
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                                kotlin.math.abs(safePlaybackRate - 1.0f) > 0.005f
                            ) {
                                runCatching {
                                    mp.playbackParams = mp.playbackParams
                                        .setSpeed(safePlaybackRate)
                                        .setPitch(1.0f)
                                }.onFailure { err ->
                                    Log.w(TAG, "Unable to apply playbackParams speed=$safePlaybackRate", err)
                                }
                            }
                            mediaPlayerPrepared = true
                            val rawDurationMs = runCatching { mp.duration.toLong() }.getOrDefault(0L)
                            val effectiveDurationMs = if (rawDurationMs > 0L) {
                                (rawDurationMs / safePlaybackRate).toLong()
                            } else {
                                0L
                            }
                            onSegmentReady(effectiveDurationMs)
                            mp.start()
                        }.onFailure { err ->
                            Log.e(TAG, "MediaPlayer start failed", err)
                            releaseSpecificPlayerOnMain(mp, temp)
                            if (!completed.isCompleted) completed.completeExceptionally(err)
                        }
                    }
                    player.setOnCompletionListener { mp ->
                        releaseSpecificPlayerOnMain(mp, temp)
                        if (!completed.isCompleted) {
                            completed.complete(myToken == requestToken.get())
                        }
                    }
                    player.setOnErrorListener { mp, what, extra ->
                        Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                        releaseSpecificPlayerOnMain(mp, temp)
                        if (!completed.isCompleted) {
                            if (myToken == requestToken.get()) {
                                completed.completeExceptionally(
                                    IllegalStateException("Falha ao reproduzir o áudio Kokoro-FastAPI (código $what/$extra)."),
                                )
                            } else {
                                completed.complete(false)
                            }
                        }
                        true
                    }
                    player.prepareAsync()
                }
                if (started.isFailure) {
                    releaseSpecificPlayerOnMain(player, temp)
                    if (!completed.isCompleted) {
                        completed.completeExceptionally(
                            started.exceptionOrNull()
                                ?: IllegalStateException("Falha ao preparar áudio Kokoro-FastAPI."),
                        )
                    }
                }
            }
            return completed.await()
        } catch (e: CancellationException) {
            val mp = createdPlayer
            mainHandler.post {
                if (mp != null) releaseSpecificPlayerOnMain(mp, temp) else runCatching { temp.delete() }
            }
            throw e
        } catch (e: Exception) {
            val mp = createdPlayer
            mainHandler.post {
                if (mp != null) releaseSpecificPlayerOnMain(mp, temp) else runCatching { temp.delete() }
            }
            throw e
        }
    }

    fun speak(
        scope: CoroutineScope,
        text: String,
        languageCode: String,
        voiceMode: TtsVoiceMode,
        kokoroVoiceId: String?,
        speechSpeed: Float = com.example.data.model.DEFAULT_VOICE_SPEED,
        onStarted: () -> Unit = {},
        onFinished: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        speakSegments(
            scope = scope,
            segments = listOf(text),
            languageCode = languageCode,
            voiceMode = voiceMode,
            kokoroVoiceId = kokoroVoiceId,
            speechSpeed = speechSpeed,
            onStarted = onStarted,
            onSegmentStarted = {},
            onFinished = onFinished,
            onError = onError,
        )
    }

    fun speakSegments(
        scope: CoroutineScope,
        segments: List<String>,
        languageCode: String,
        voiceMode: TtsVoiceMode,
        kokoroVoiceId: String?,
        segmentKokoroVoices: List<String?>? = null,
        segmentLanguageCodes: List<String>? = null,
        speechSpeed: Float = com.example.data.model.DEFAULT_VOICE_SPEED,
        segmentSpeeds: List<Float?>? = null,
        minSpeechSpeed: Float = com.example.data.model.MIN_VOICE_SPEED,
        loopSingleSegment: Boolean = false,
        onStarted: () -> Unit = {},
        onSegmentStarted: (Int) -> Unit = {},
        onSegmentDurationMs: (segmentIndex: Int, durationMs: Long) -> Unit = { _, _ -> },
        onLoadingChanged: (Boolean) -> Unit = {},
        onFinished: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        if (segments.isEmpty()) {
            onFinished()
            return
        }

        val effectiveMinSpeed = minSpeechSpeed.coerceIn(0.2f, com.example.data.model.MAX_VOICE_SPEED)
        fun clampSegSpeed(raw: Float, fallback: Float): Float =
            if (raw.isFinite() && raw > 0f) {
                raw.coerceIn(effectiveMinSpeed, com.example.data.model.MAX_VOICE_SPEED)
            } else {
                fallback
            }

        val baseSpeed = clampSegSpeed(
            speechSpeed,
            com.example.data.model.DEFAULT_VOICE_SPEED.coerceIn(effectiveMinSpeed, com.example.data.model.MAX_VOICE_SPEED),
        )

        stopAll()
        val myToken = requestToken.get()
        activeVoiceMode = voiceMode
        currentMinSpeechSpeed = effectiveMinSpeed
        currentDesiredSpeed = baseSpeed

        activeJob = scope.launch(Dispatchers.IO) {
            val indexedClean = segments.mapIndexedNotNull { idx, raw ->
                val cleaned = sanitizeForSpeech(raw)
                if (cleaned.isNotEmpty()) idx to cleaned else null
            }
            val cleanSegments = indexedClean.map { it.second }
            if (myToken != requestToken.get()) return@launch
            if (cleanSegments.isEmpty()) {
                mainHandler.post {
                    if (myToken == requestToken.get()) {
                        onLoadingChanged(false)
                        onFinished()
                    }
                }
                return@launch
            }
            val resolvedLangCodes = indexedClean.map { (origIdx, _) ->
                segmentLanguageCodes?.getOrNull(origIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: languageCode
            }
            val resolvedVoices = indexedClean.map { (origIdx, _) ->
                segmentKokoroVoices?.getOrNull(origIdx)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: kokoroVoiceId?.trim().orEmpty()
            }
            val resolvedSpeeds = indexedClean.map { (origIdx, _) ->
                val custom = segmentSpeeds?.getOrNull(origIdx)
                if (custom != null && custom > 0f && custom.isFinite()) {
                    clampSegSpeed(custom, baseSpeed)
                } else {
                    baseSpeed
                }
            }

            if (voiceMode == TtsVoiceMode.SYSTEM) {
                mainHandler.post { if (myToken == requestToken.get()) onLoadingChanged(false) }
                speakSegmentsWithSystemTts(
                    segments = cleanSegments,
                    segmentLanguages = resolvedLangCodes,
                    segmentSpeeds = resolvedSpeeds,
                    defaultSpeed = baseSpeed,
                    minSpeed = effectiveMinSpeed,
                    myToken = myToken,
                    loopSingleSegment = loopSingleSegment,
                    onStarted = onStarted,
                    onSegmentStarted = onSegmentStarted,
                    onFinished = onFinished,
                    onError = onError,
                )
                return@launch
            }

            if (resolvedVoices.any { it.isEmpty() }) {
                activeVoiceMode = null
                mainHandler.post {
                    if (myToken == requestToken.get()) {
                        onLoadingChanged(false)
                        onError("Nenhuma voz Kokoro configurada para este idioma. Escolha uma voz em Settings ou selecione Voz do sistema.")
                    }
                }
                return@launch
            }

            var nextDeferred: Deferred<Result<ByteArray>>? = null
            fun notifyLoading(loading: Boolean) {
                mainHandler.post {
                    if (myToken == requestToken.get()) onLoadingChanged(loading)
                }
            }
            try {
                val firstCached = getCachedNeutralAudio(resolvedVoices[0], cleanSegments[0]) != null
                if (!firstCached) {
                    notifyLoading(true)
                }
                nextDeferred = async {
                    try {
                        Result.success(
                            fetchOrGetCachedKokoroAudioBytes(
                                text = cleanSegments[0],
                                voice = resolvedVoices[0],
                                minSpeed = effectiveMinSpeed,
                            ),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                var startedNotified = false

                if (loopSingleSegment) {
                    val loopBytes = nextDeferred?.await()?.getOrThrow() ?: return@launch
                    notifyLoading(false)
                    nextDeferred = null
                    while (myToken == requestToken.get()) {
                        val finishedOk = playMp3AndAwait(
                            bytes = loopBytes,
                            myToken = myToken,
                            playbackRate = currentDesiredSpeed,
                            useLiveSpeed = true,
                        ) { durationMs ->
                            if (!startedNotified) {
                                startedNotified = true
                                onStarted()
                            }
                            onSegmentStarted(0)
                            if (durationMs > 0L) onSegmentDurationMs(0, durationMs)
                        }
                        if (!finishedOk || myToken != requestToken.get()) {
                            return@launch
                        }
                        delay(280L)
                    }
                    return@launch
                }

                for (idx in cleanSegments.indices) {
                    val def = nextDeferred ?: break
                    if (!def.isCompleted) {
                        notifyLoading(true)
                    }
                    val currentResult = def.await()
                    notifyLoading(false)
                    val currentBytes = currentResult.getOrThrow()
                    if (myToken != requestToken.get()) return@launch

                    nextDeferred = if (idx + 1 < cleanSegments.size) {
                        async {
                            try {
                                Result.success(
                                    fetchOrGetCachedKokoroAudioBytes(
                                        text = cleanSegments[idx + 1],
                                        voice = resolvedVoices[idx + 1],
                                        minSpeed = effectiveMinSpeed,
                                    ),
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure(e)
                            }
                        }
                    } else {
                        null
                    }

                    val finishedOk = playMp3AndAwait(
                        bytes = currentBytes,
                        myToken = myToken,
                        playbackRate = currentDesiredSpeed,
                        useLiveSpeed = true,
                    ) { durationMs ->
                        if (!startedNotified) {
                            startedNotified = true
                            onStarted()
                        }
                        onSegmentStarted(idx)
                        if (durationMs > 0L) onSegmentDurationMs(idx, durationMs)
                    }
                    if (!finishedOk || myToken != requestToken.get()) {
                        nextDeferred?.cancel()
                        return@launch
                    }
                }

                if (myToken == requestToken.get()) {
                    mainHandler.post {
                        if (myToken == requestToken.get()) {
                            onLoadingChanged(false)
                            onFinished()
                        }
                    }
                }
            } catch (_: CancellationException) {
                nextDeferred?.cancel()
                if (myToken == requestToken.get()) notifyLoading(false)
            } catch (e: Exception) {
                nextDeferred?.cancel()
                Log.e(TAG, "Kokoro playback error: ${e.message}", e)
                if (myToken == requestToken.get()) {
                    mainHandler.post {
                        if (myToken == requestToken.get()) {
                            onLoadingChanged(false)
                            onError("${e.message ?: "Kokoro-FastAPI indisponível."} — selecione Voz do sistema em Settings se quiser usar a voz offline.")
                        }
                    }
                }
            }
        }
    }

    private fun speakSegmentsWithSystemTts(
        segments: List<String>,
        segmentLanguages: List<String>,
        segmentSpeeds: List<Float> = emptyList(),
        defaultSpeed: Float = com.example.data.model.DEFAULT_VOICE_SPEED,
        minSpeed: Float = com.example.data.model.MIN_VOICE_SPEED,
        myToken: Int,
        loopSingleSegment: Boolean,
        onStarted: () -> Unit,
        onSegmentStarted: (Int) -> Unit,
        onFinished: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val runSpeech: () -> Unit = {
            val engine = systemTts
            if (engine == null || !systemTtsReady) {
                mainHandler.post { onError("Voz do sistema não está disponível neste dispositivo.") }
            } else {
                var startedNotified = false
                fun speakAt(idx: Int) {
                    if (myToken != requestToken.get()) return
                    if (idx >= segments.size) {
                        mainHandler.post { onFinished() }
                        return
                    }
                    val langTag = segmentLanguages.getOrNull(idx) ?: segmentLanguages.firstOrNull().orEmpty()
                    if (langTag.isNotBlank()) {
                        runCatching { engine.language = Locale.forLanguageTag(langTag) }
                    }
                    val rawSpeed = segmentSpeeds.getOrNull(idx) ?: defaultSpeed
                    val segSpeed = if (rawSpeed.isFinite() && rawSpeed > 0f) {
                        rawSpeed.coerceIn(minSpeed, com.example.data.model.MAX_VOICE_SPEED)
                    } else {
                        com.example.data.model.DEFAULT_VOICE_SPEED
                    }
                    runCatching { engine.setSpeechRate(segSpeed) }
                    val uttId = "${UUID.randomUUID()}_$idx"
                    runCatching {
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {
                                if (id == uttId && myToken == requestToken.get()) {
                                    mainHandler.post {
                                        if (myToken != requestToken.get()) return@post
                                        if (!startedNotified) {
                                            startedNotified = true
                                            onStarted()
                                        }
                                        onSegmentStarted(idx)
                                    }
                                }
                            }

                            override fun onDone(id: String?) {
                                if (id == uttId && myToken == requestToken.get()) {
                                    if (loopSingleSegment) {
                                        mainHandler.postDelayed({
                                            if (myToken == requestToken.get()) speakAt(0)
                                        }, 280L)
                                    } else {
                                        mainHandler.post {
                                            if (myToken == requestToken.get()) speakAt(idx + 1)
                                        }
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                if (id == uttId && myToken == requestToken.get()) {
                                    mainHandler.post {
                                        if (myToken == requestToken.get()) {
                                            onError("Falha ao reproduzir com a voz do sistema.")
                                        }
                                    }
                                }
                            }
                        })
                        engine.speak(segments[idx], TextToSpeech.QUEUE_FLUSH, null, uttId)
                    }.onFailure {
                        mainHandler.post {
                            if (myToken == requestToken.get()) {
                                onError("Falha ao reproduzir com a voz do sistema.")
                            }
                        }
                    }
                }
                speakAt(0)
            }
        }
        if (systemTtsReady) {
            mainHandler.post { runSpeech() }
        } else {
            pendingSystemSpeech = runSpeech
        }
    }

    private fun releaseSpecificPlayerOnMain(mp: MediaPlayer, file: File?) {
        runCatching { mp.setOnPreparedListener(null) }
        runCatching { mp.setOnCompletionListener(null) }
        runCatching { mp.setOnErrorListener(null) }
        runCatching {
            if (mp.isPlaying) mp.stop()
        }
        runCatching { mp.reset() }
        runCatching { mp.release() }
        if (mediaPlayer === mp) {
            mediaPlayer = null
            mediaPlayerPrepared = false
            abandonPlaybackAudioFocus()
        }
        if (file != null) {
            runCatching { file.delete() }
            if (tempAudioFile === file) {
                tempAudioFile = null
            }
        }
    }

    private fun requestPlaybackAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .build()
                audioFocusRequest = req
                val res = am.requestAudioFocus(req)
                hasAudioFocus = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                val res = am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
                hasAudioFocus = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }
    }

    private fun abandonPlaybackAudioFocus() {
        if (!hasAudioFocus && audioFocusRequest == null) return
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
        hasAudioFocus = false
    }

    private fun releasePlayerOnMain() {
        val current = mediaPlayer
        val file = tempAudioFile
        mediaPlayer = null
        mediaPlayerPrepared = false
        tempAudioFile = null
        if (current != null) {
            releaseSpecificPlayerOnMain(current, file)
        } else if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun stopAll() {
        requestToken.incrementAndGet()
        mediaPlayerPrepared = false
        activeVoiceMode = null
        activeJob?.cancel()
        activeJob = null
        val snapshot = synchronized(activeCalls) {
            val copy = activeCalls.toList()
            activeCalls.clear()
            copy
        }
        snapshot.forEach { call -> runCatching { call.cancel() } }
        pendingSystemSpeech = null
        mainHandler.post {
            releasePlayerOnMain()
            runCatching { systemTts?.setOnUtteranceProgressListener(null) }
            runCatching { systemTts?.stop() }
        }
    }

    fun shutdown() {
        stopKeepAlive()
        stopAll()
        mainHandler.post {
            runCatching { systemTts?.setOnUtteranceProgressListener(null) }
            runCatching { systemTts?.shutdown() }
            systemTts = null
        }
    }

    private fun parseKokoroErrorMessage(httpCode: Int, rawBody: String): String {
        val parsed = runCatching {
            val obj = json.parseToJsonElement(rawBody).jsonObject
            val errorPrim = obj["error"]?.let { it as? JsonPrimitive }?.contentOrNull
            val detailElem = obj["detail"]
            val detailMsg = when (detailElem) {
                is JsonObject -> detailElem["message"]?.jsonPrimitive?.contentOrNull
                    ?: detailElem["error"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> detailElem.contentOrNull
                else -> null
            }
            detailMsg ?: errorPrim
        }.getOrNull()?.trim()
        return when {
            httpCode == 401 -> "Chave da API Kokoro ausente ou inválida (HTTP 401)."
            !parsed.isNullOrEmpty() -> "$parsed (HTTP $httpCode)"
            else -> "Kokoro TTS returned HTTP $httpCode"
        }
    }

    companion object {
        private const val TAG = "KokoroTts"
        private const val MAX_CACHED_SEGMENTS = 16
        private const val MAX_CACHED_AUDIO_BYTES = 2_500_000
        private val SPEECH_MARKDOWN_REGEX = Regex("[_`#~]+")
        private val SPEECH_WHITESPACE_REGEX = Regex("\\s+")
        const val DEFAULT_KEEP_ALIVE_MS = 210_000L // 3,5 min — evita hibernação do Hugging Face Space
    }
}
