package com.example.data.model

import kotlinx.serialization.Serializable

/**
 * Perfil de detecção de fim de fala (endpointing STT) para a conversa por voz.
 * Equilibrado (1,2 s) é o padrão; o usuário pode alternar nas configurações.
 */
@Serializable
enum class VoiceSilenceProfile(
    val label: String,
    val subtitle: String,
    val silenceMs: Long,
    val patientMode: Boolean,
    val completeSilenceExtraMs: Long,
    val possiblyCompleteExtraMs: Long,
    val minLengthExtraMs: Long,
) {
    FAST(
        label = "Rápido",
        subtitle = "~0,8 s · comandos diretos",
        silenceMs = 800L,
        patientMode = false,
        completeSilenceExtraMs = 1200L,
        possiblyCompleteExtraMs = 900L,
        minLengthExtraMs = 450L,
    ),
    BALANCED(
        label = "Equilibrado",
        subtitle = "~1,2 s · padrão",
        silenceMs = 1200L,
        patientMode = false,
        completeSilenceExtraMs = 2200L,
        possiblyCompleteExtraMs = 1650L,
        minLengthExtraMs = 950L,
    ),
    PATIENT(
        label = "Paciente",
        subtitle = "~2,2 s · falas pausadas",
        silenceMs = 2200L,
        patientMode = true,
        completeSilenceExtraMs = 5000L,
        possiblyCompleteExtraMs = 4000L,
        minLengthExtraMs = 2000L,
    );

    companion object {
        fun fromName(raw: String?): VoiceSilenceProfile =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BALANCED
    }
}

enum class VoiceTurnRoute(val shortLabel: String) {
    LOCAL_FAST_PATH("Local"),
    AI_STREAM("IA"),
}

data class VoiceTurnMetrics(
    val route: VoiceTurnRoute,
    val sttFinalizeMs: Long? = null,
    val aiFirstTokenMs: Long? = null,
    val kokoroFirstAudioMs: Long? = null,
    val totalLatencyMs: Long = 0L,
    val segmentCount: Int = 0,
    val jsonRetryTriggered: Boolean = false,
) {
    fun toCompactBadge(): String = buildString {
        append(route.shortLabel)
        sttFinalizeMs?.let { append(" · STT ").append(formatMs(it)) }
        aiFirstTokenMs?.let { append(" · TTFT ").append(formatMs(it)) }
        kokoroFirstAudioMs?.let { append(" · TTS ").append(formatMs(it)) }
        append(" · Tot ").append(formatMs(totalLatencyMs))
        if (segmentCount > 1) append(" · ").append(segmentCount).append("fr")
        if (jsonRetryTriggered) append(" · R!")
    }

    private fun formatMs(ms: Long): String =
        if (ms >= 1000L) String.format(java.util.Locale.US, "%.1fs", ms / 1000.0) else "${ms}ms"
}

/**
 * Agrupa texto progressivo (do streaming da IA) e emite frases completas
 * assim que pontuação final (. ! ?) aparece, sem picotar falas curtíssimas.
 */
class SentenceStreamSplitter(
    private val minFirstSentenceChars: Int = 10,
    private val minSentenceChars: Int = 16,
    private val onSentence: (String) -> Unit,
) {
    private val buffer = StringBuilder()
    private var emittedCount = 0

    fun append(chunk: String) {
        if (chunk.isEmpty()) return
        buffer.append(chunk)
        drainReady(forceFlush = false)
    }

    fun finish() {
        drainReady(forceFlush = true)
    }

    private fun drainReady(forceFlush: Boolean) {
        while (true) {
            val text = buffer.toString()
            if (text.isBlank()) {
                buffer.clear()
                return
            }
            if (forceFlush) {
                val cleaned = text.trim()
                buffer.clear()
                if (cleaned.isNotEmpty()) {
                    emittedCount++
                    onSentence(cleaned)
                }
                return
            }

            val minChars = if (emittedCount == 0) minFirstSentenceChars else minSentenceChars
            val splitIdx = findSentenceEndIndex(text, minChars)
            if (splitIdx < 0) return

            val sentence = text.substring(0, splitIdx + 1).trim()
            buffer.delete(0, splitIdx + 1)
            if (sentence.isNotEmpty()) {
                emittedCount++
                onSentence(sentence)
            }
        }
    }

    private fun findSentenceEndIndex(text: String, minChars: Int): Int {
        for (i in 0 until text.length) {
            val c = text[i]
            val isEndPunct = c == '.' || c == '!' || c == '?' || c == '\n'
            if (!isEndPunct) continue
            // Exige um espaço/quebra/fim após pontuação (evita quebrar "1.5" ou "09:30" ou "...")
            val prev = text.getOrNull(i - 1)
            val next = text.getOrNull(i + 1) ?: continue
            if (c == '.' && (prev == '.' || next == '.' || next.isDigit())) continue
            if (!next.isWhitespace()) continue
            val candidateLen = text.substring(0, i + 1).trim().length
            if (candidateLen >= minChars) {
                return i
            }
        }
        return -1
    }
}

/**
 * Extrai incrementalmente o texto legível do campo "reply" de um JSON em streaming.
 * Se a resposta não começar com '{', encaminha o texto puro diretamente.
 */
class JsonReplyStreamExtractor(
    private val onReplyDelta: (String) -> Unit,
) {
    private val raw = StringBuilder()
    private var decidedMode: Mode = Mode.UNDECIDED
    private var inReplyValue = false
    private var replyFinished = false
    private var cursor = 0
    private var escapeNext = false
    private var unicodePending = false
    private val unicodeBuf = StringBuilder(4)
    private val emittedPlainCount = StringBuilder()

    private enum class Mode { UNDECIDED, JSON_OBJECT, PLAIN_TEXT }

    fun feed(delta: String) {
        if (delta.isEmpty()) return
        raw.append(delta)
        process()
    }

    fun fullRaw(): String = raw.toString()

    fun finish(): String {
        process()
        return raw.toString()
    }

    fun extractedReplySoFar(): String = emittedPlainCount.toString()

    private fun process() {
        val s = raw.toString()
        if (decidedMode == Mode.UNDECIDED) {
            val firstNonWs = s.firstOrNull { !it.isWhitespace() } ?: return
            decidedMode = if (firstNonWs == '{' || firstNonWs == '`') Mode.JSON_OBJECT else Mode.PLAIN_TEXT
        }

        if (decidedMode == Mode.PLAIN_TEXT) {
            if (cursor < s.length) {
                val chunk = s.substring(cursor)
                cursor = s.length
                val cleaned = chunk.replace("*", "")
                if (cleaned.isNotEmpty()) {
                    emittedPlainCount.append(cleaned)
                    onReplyDelta(cleaned)
                }
            }
            return
        }

        if (replyFinished) return

        if (!inReplyValue) {
            val keyMatch = REPLY_KEY_REGEX.find(s, startIndex = 0) ?: return
            cursor = keyMatch.range.last + 1
            inReplyValue = true
        }

        val out = StringBuilder()
        while (cursor < s.length) {
            val ch = s[cursor++]
            if (unicodePending) {
                unicodeBuf.append(ch)
                if (unicodeBuf.length == 4) {
                    val code = unicodeBuf.toString().toIntOrNull(16)
                    if (code != null) out.append(code.toChar())
                    unicodeBuf.clear()
                    unicodePending = false
                }
                continue
            }
            if (escapeNext) {
                escapeNext = false
                when (ch) {
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    '/' -> out.append('/')
                    'n' -> out.append(' ')
                    'r' -> out.append(' ')
                    't' -> out.append(' ')
                    'u' -> unicodePending = true
                    else -> out.append(ch)
                }
                continue
            }
            if (ch == '\\') {
                escapeNext = true
                continue
            }
            if (ch == '"') {
                replyFinished = true
                break
            }
            if (ch != '*') {
                out.append(ch)
            }
        }
        if (out.isNotEmpty()) {
            val str = out.toString()
            emittedPlainCount.append(str)
            onReplyDelta(str)
        }
    }

    companion object {
        private val REPLY_KEY_REGEX = Regex(""""reply"\s*:\s*"""")
    }
}
