package com.example.data.remote

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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

    private var activeCall: Call? = null
    private var activeJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tempAudioFile: File? = null

    private var systemTts: TextToSpeech? = null
    private var systemTtsReady = false
    private var pendingSystemSpeech: (() -> Unit)? = null

    init {
        systemTts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        systemTtsReady = status == TextToSpeech.SUCCESS
        if (systemTtsReady) {
            pendingSystemSpeech?.invoke()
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

    private fun sanitizeForSpeech(raw: String): String = raw
        .replace("*", " ")
        .replace(Regex("[_`#~]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun fetchKokoroAudioBytes(text: String, voice: String): ByteArray {
        val model = BuildConfig.KOKORO_TTS_MODEL.trim().ifEmpty { "kokoro" }
        val payload = buildJsonObject {
            put("model", model)
            put("input", text)
            put("voice", voice)
            put("response_format", "mp3")
        }
        val reqBuilder = Request.Builder()
            .url(speechEndpoint())
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
        val apiKey = BuildConfig.KOKORO_TTS_API_KEY.trim()
        if (apiKey.isNotEmpty() && !apiKey.uppercase().contains("DEFAULT_VALUE")) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        }
        val call = httpClient.newCall(reqBuilder.build())
        activeCall = call
        val bytes = call.execute().use { resp ->
            if (!resp.isSuccessful) {
                val errMsg = runCatching {
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    obj["error"]?.jsonPrimitive?.contentOrNull
                }.getOrNull() ?: "Kokoro TTS returned HTTP ${resp.code}"
                throw IllegalStateException(errMsg)
            }
            resp.body?.bytes() ?: ByteArray(0)
        }
        if (bytes.size < 100) {
            throw IllegalStateException("Kokoro TTS returned an empty or invalid audio response")
        }
        return bytes
    }

    private suspend fun playMp3AndAwait(
        bytes: ByteArray,
        myToken: Int,
        onSegmentReady: () -> Unit,
    ): Boolean {
        val temp = File(context.cacheDir, "kokoro_${UUID.randomUUID()}.mp3")
        temp.writeBytes(bytes)
        tempAudioFile?.delete()
        tempAudioFile = temp

        val completed = CompletableDeferred<Boolean>()
        withContext(Dispatchers.Main) {
            if (myToken != requestToken.get()) {
                temp.delete()
                completed.complete(false)
                return@withContext
            }
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(temp.absolutePath)
                setOnPreparedListener { mp ->
                    if (myToken != requestToken.get()) {
                        releasePlayer()
                        completed.complete(false)
                        return@setOnPreparedListener
                    }
                    onSegmentReady()
                    mp.start()
                }
                setOnCompletionListener {
                    if (myToken == requestToken.get()) {
                        releasePlayer()
                        completed.complete(true)
                    } else {
                        completed.complete(false)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (myToken == requestToken.get()) {
                        releasePlayer()
                        completed.completeExceptionally(
                            IllegalStateException("Falha ao reproduzir o áudio Kokoro-FastAPI."),
                        )
                    } else {
                        completed.complete(false)
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        }
        return completed.await()
    }

    fun speak(
        scope: CoroutineScope,
        text: String,
        languageCode: String,
        voiceMode: TtsVoiceMode,
        kokoroVoiceId: String?,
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
        onStarted: () -> Unit = {},
        onSegmentStarted: (Int) -> Unit = {},
        onFinished: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        val cleanSegments = segments.map { sanitizeForSpeech(it) }.filter { it.isNotEmpty() }
        if (cleanSegments.isEmpty()) {
            onFinished()
            return
        }

        stopAll()
        val myToken = requestToken.get()

        if (voiceMode == TtsVoiceMode.SYSTEM) {
            speakSegmentsWithSystemTts(
                segments = cleanSegments,
                languageCode = languageCode,
                myToken = myToken,
                onStarted = onStarted,
                onSegmentStarted = onSegmentStarted,
                onFinished = onFinished,
                onError = onError,
            )
            return
        }

        val voice = kokoroVoiceId?.trim().orEmpty()
        if (voice.isEmpty()) {
            onError("Nenhuma voz Kokoro configurada para este idioma. Escolha uma voz em Settings ou selecione Voz do sistema.")
            return
        }

        activeJob = scope.launch(Dispatchers.IO) {
            try {
                // Start synthesizing segment 0 immediately, then prefetch the next segment
                // while the current one is playing for faster time-to-first-audio and gapless flow.
                var nextDeferred: Deferred<ByteArray>? = async {
                    fetchKokoroAudioBytes(cleanSegments[0], voice)
                }
                var startedNotified = false

                for (idx in cleanSegments.indices) {
                    val currentBytes = nextDeferred?.await() ?: break
                    if (myToken != requestToken.get()) return@launch

                    // Immediately start downloading the next audio chunk in parallel while this one plays
                    nextDeferred = if (idx + 1 < cleanSegments.size) {
                        async {
                            fetchKokoroAudioBytes(cleanSegments[idx + 1], voice)
                        }
                    } else {
                        null
                    }

                    val finishedOk = playMp3AndAwait(currentBytes, myToken) {
                        if (!startedNotified) {
                            startedNotified = true
                            onStarted()
                        }
                        onSegmentStarted(idx)
                    }
                    if (!finishedOk || myToken != requestToken.get()) {
                        nextDeferred?.cancel()
                        return@launch
                    }
                }

                if (myToken == requestToken.get()) {
                    mainHandler.post { onFinished() }
                }
            } catch (_: CancellationException) {
                // Interrupted intentionally
            } catch (e: Exception) {
                if (myToken == requestToken.get()) {
                    mainHandler.post {
                        onError("${e.message ?: "Kokoro-FastAPI indisponível."} — selecione Voz do sistema em Settings se quiser usar a voz offline.")
                    }
                }
            } finally {
                if (myToken == requestToken.get()) {
                    activeCall = null
                }
            }
        }
    }

    private fun speakSegmentsWithSystemTts(
        segments: List<String>,
        languageCode: String,
        myToken: Int,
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
                val locale = Locale.forLanguageTag(languageCode)
                engine.language = locale
                val utteranceIndex = java.util.concurrent.ConcurrentHashMap<String, Int>()
                val ids = segments.mapIndexed { idx, _ ->
                    val id = "${UUID.randomUUID()}_$idx"
                    utteranceIndex[id] = idx
                    id
                }
                val lastId = ids.last()
                var startedNotified = false
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {
                        if (id != null && myToken == requestToken.get()) {
                            val idx = utteranceIndex[id] ?: return
                            mainHandler.post {
                                if (!startedNotified) {
                                    startedNotified = true
                                    onStarted()
                                }
                                onSegmentStarted(idx)
                            }
                        }
                    }

                    override fun onDone(id: String?) {
                        if (id == lastId && myToken == requestToken.get()) {
                            mainHandler.post { onFinished() }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id != null && utteranceIndex.containsKey(id) && myToken == requestToken.get()) {
                            mainHandler.post { onError("Falha ao reproduzir com a voz do sistema.") }
                        }
                    }
                })
                segments.forEachIndexed { idx, seg ->
                    val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    engine.speak(seg, queueMode, null, ids[idx])
                }
            }
        }
        if (systemTtsReady) {
            runSpeech()
        } else {
            pendingSystemSpeech = runSpeech
        }
    }

    private fun releasePlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        tempAudioFile?.delete()
        tempAudioFile = null
    }

    fun stopAll() {
        requestToken.incrementAndGet()
        activeJob?.cancel()
        activeJob = null
        activeCall?.cancel()
        activeCall = null
        pendingSystemSpeech = null
        mainHandler.post {
            releasePlayer()
            runCatching { systemTts?.stop() }
        }
    }

    fun shutdown() {
        stopAll()
        runCatching { systemTts?.shutdown() }
        systemTts = null
    }
}
