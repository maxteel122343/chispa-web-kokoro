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

enum class TutorSpeechSection {
    ROAST,
    CORRECAO,
    DESAFIO,
}

/**
 * Extrai incrementalmente seções faláveis ([ROAST], [CORREÇÃO], [DESAFIO])
 * e metadados ([HUMOR], [ERRADO], [CERTO]) do streaming do tutor (tela do foguinho).
 * Mantém tags fechadas ou divididas entre chunks fora da fala e ignora valores "none".
 */
class TutorReplyStreamExtractor(
    private val minFirstSentenceChars: Int = 10,
    private val minSentenceChars: Int = 16,
    private val onMetadata: (moodTag: String?, wrongPhrase: String, suggestedPhrase: String) -> Unit = { _, _, _ -> },
    private val onSentence: (section: TutorSpeechSection, sentence: String) -> Unit,
) {
    private enum class SectionTag { NONE, HUMOR, ERRADO, CERTO, ROAST, CORRECAO, DESAFIO }

    private val raw = StringBuilder()
    private var cursor = 0
    private var currentTag = SectionTag.NONE
    private var decidedPlainText = false
    private var metadataEmitted = false
    private var emittedAnySentence = false

    private val metaBuf = StringBuilder()
    private var moodTag: String? = null
    private var wrongPhrase: String = ""
    private var suggestedPhrase: String = ""

    private val spokenHoldBuf = StringBuilder()
    private var spokenConfirmedNotNone = false
    private var activeSplitter: SentenceStreamSplitter? = null

    fun feed(delta: String) {
        if (delta.isEmpty()) return
        raw.append(delta)
        process(isFinal = false)
    }

    fun finish(): String {
        process(isFinal = true)
        flushCurrentSection(isFinalStream = true)
        if (!metadataEmitted) {
            metadataEmitted = true
            onMetadata(moodTag, wrongPhrase, suggestedPhrase)
        }
        return raw.toString()
    }

    fun hasEmittedSentence(): Boolean = emittedAnySentence

    private fun process(isFinal: Boolean) {
        while (cursor < raw.length) {
            if (currentTag == SectionTag.NONE && !decidedPlainText) {
                while (cursor < raw.length && raw[cursor].isWhitespace()) cursor++
                if (cursor >= raw.length) return
                if (raw[cursor] != '[') {
                    decidedPlainText = true
                    startSpokenSection(SectionTag.CORRECAO)
                }
            }

            if (!decidedPlainText) {
                val bracketIdx = raw.indexOf("[", cursor)
                if (bracketIdx >= 0) {
                    if (bracketIdx > cursor) {
                        val before = raw.substring(cursor, bracketIdx)
                        appendToCurrentSection(before, isFinal = false)
                        cursor = bracketIdx
                    }
                    val closeIdx = raw.indexOf("]", bracketIdx + 1)
                    if (closeIdx < 0) {
                        // Aguarda mais texto se pode ser uma tag dividida entre chunks
                        val remaining = raw.length - bracketIdx
                        if (!isFinal && remaining <= MAX_TAG_LOOKAHEAD) {
                            return
                        }
                        appendToCurrentSection(raw.substring(bracketIdx, bracketIdx + 1), isFinal = false)
                        cursor = bracketIdx + 1
                        continue
                    }
                    val inside = raw.substring(bracketIdx + 1, closeIdx)
                    val matched = matchTag(inside)
                    if (matched != null) {
                        flushCurrentSection(isFinalStream = false)
                        if (matched.isSpoken() && !metadataEmitted) {
                            metadataEmitted = true
                            onMetadata(moodTag, wrongPhrase, suggestedPhrase)
                        }
                        cursor = closeIdx + 1
                        // Consome ':' e espaços logo após a tag
                        while (cursor < raw.length && (raw[cursor] == ':' || raw[cursor] == ' ' || raw[cursor] == '\t')) {
                            cursor++
                        }
                        currentTag = matched
                        if (matched.isSpoken()) {
                            startSpokenSection(matched)
                        } else {
                            metaBuf.clear()
                        }
                        continue
                    } else {
                        appendToCurrentSection(raw.substring(bracketIdx, closeIdx + 1), isFinal = false)
                        cursor = closeIdx + 1
                        continue
                    }
                }
            }

            val tail = raw.substring(cursor)
            appendToCurrentSection(tail, isFinal = isFinal)
            cursor = raw.length
        }
    }

    private fun startSpokenSection(tag: SectionTag) {
        currentTag = tag
        val section = tag.toSpeechSection() ?: return
        spokenHoldBuf.clear()
        spokenConfirmedNotNone = false
        activeSplitter = SentenceStreamSplitter(
            minFirstSentenceChars = minFirstSentenceChars,
            minSentenceChars = minSentenceChars,
            onSentence = { sent ->
                val cleaned = sent.trim()
                if (cleaned.isNotEmpty() && !isSkipToken(cleaned)) {
                    emittedAnySentence = true
                    onSentence(section, cleaned)
                }
            },
        )
    }

    private fun appendToCurrentSection(chunk: String, isFinal: Boolean) {
        if (chunk.isEmpty()) return
        when (currentTag) {
            SectionTag.NONE -> Unit
            SectionTag.HUMOR, SectionTag.ERRADO, SectionTag.CERTO -> metaBuf.append(chunk)
            SectionTag.ROAST, SectionTag.CORRECAO, SectionTag.DESAFIO -> {
                if (!spokenConfirmedNotNone) {
                    spokenHoldBuf.append(chunk)
                    val trimmed = spokenHoldBuf.toString().trim()
                    if (trimmed.isEmpty()) return
                    val canStillBeSkip = SKIP_TOKENS.any { token ->
                        token.startsWith(trimmed.lowercase()) && trimmed.length <= token.length
                    }
                    if (!canStillBeSkip || isFinal || trimmed.length > MAX_SKIP_LEN) {
                        spokenConfirmedNotNone = true
                        if (!isSkipToken(trimmed)) {
                            activeSplitter?.append(spokenHoldBuf.toString())
                        }
                        spokenHoldBuf.clear()
                    }
                } else {
                    activeSplitter?.append(chunk)
                }
            }
        }
    }

    private fun flushCurrentSection(isFinalStream: Boolean) {
        when (currentTag) {
            SectionTag.HUMOR -> {
                val value = metaBuf.toString().trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                if (value.isNotEmpty()) moodTag = value
                metaBuf.clear()
            }
            SectionTag.ERRADO -> {
                val value = metaBuf.toString().trim().trim('"', '\'', '“', '”')
                if (value.isNotEmpty() && !isSkipToken(value)) wrongPhrase = value
                metaBuf.clear()
            }
            SectionTag.CERTO -> {
                val value = metaBuf.toString().trim().trim('"', '\'', '“', '”')
                if (value.isNotEmpty() && !isSkipToken(value)) suggestedPhrase = value
                metaBuf.clear()
            }
            SectionTag.ROAST, SectionTag.CORRECAO, SectionTag.DESAFIO -> {
                if (!spokenConfirmedNotNone && spokenHoldBuf.isNotEmpty()) {
                    val trimmed = spokenHoldBuf.toString().trim()
                    if (trimmed.isNotEmpty() && !isSkipToken(trimmed)) {
                        activeSplitter?.append(spokenHoldBuf.toString())
                    }
                    spokenHoldBuf.clear()
                }
                activeSplitter?.finish()
                activeSplitter = null
                spokenConfirmedNotNone = false
            }
            SectionTag.NONE -> Unit
        }
        if (isFinalStream) {
            currentTag = SectionTag.NONE
        }
    }

    private fun SectionTag.isSpoken(): Boolean =
        this == SectionTag.ROAST || this == SectionTag.CORRECAO || this == SectionTag.DESAFIO

    private fun SectionTag.toSpeechSection(): TutorSpeechSection? = when (this) {
        SectionTag.ROAST -> TutorSpeechSection.ROAST
        SectionTag.CORRECAO -> TutorSpeechSection.CORRECAO
        SectionTag.DESAFIO -> TutorSpeechSection.DESAFIO
        else -> null
    }

    private fun matchTag(rawInside: String): SectionTag? {
        val key = rawInside.trim().uppercase()
        return when (key) {
            "HUMOR", "MOOD" -> SectionTag.HUMOR
            "ERRADO", "WRONG" -> SectionTag.ERRADO
            "CERTO", "CORRECT" -> SectionTag.CERTO
            "ROAST" -> SectionTag.ROAST
            "CORREÇÃO", "CORRECAO", "CORRECTION" -> SectionTag.CORRECAO
            "DESAFIO", "CHALLENGE" -> SectionTag.DESAFIO
            else -> null
        }
    }

    private fun isSkipToken(text: String): Boolean {
        val norm = text.trim().lowercase().trimEnd('.', '!', '?', ',', ';', ':')
        return norm in SKIP_TOKENS
    }

    companion object {
        private const val MAX_TAG_LOOKAHEAD = 16
        private const val MAX_SKIP_LEN = 8
        private val SKIP_TOKENS = setOf("none", "nenhum", "nenhuma", "-")
    }
}

