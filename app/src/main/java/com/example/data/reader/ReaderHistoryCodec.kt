package com.example.data.reader

import com.example.data.local.ReaderDocumentHistoryEntity
import com.example.data.local.ReaderDocumentHistorySummary
import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderHistoryItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

object ReaderHistoryCodec {
    /** Keep inline SQLite text safely below Android CursorWindow's 2 MB row limit. */
    const val INLINE_JSON_MAX_CHARS = 250_000
    const val FILE_POINTER_PREFIX = "file:"

    private val safeKeyRegex = Regex("[^a-zA-Z0-9_-]")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun newDocumentKey(): String = UUID.randomUUID().toString()

    fun encodeParts(parts: List<ReaderChunkPart>): String =
        json.encodeToString(parts)

    fun decodeParts(raw: String): List<ReaderChunkPart> {
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ReaderChunkPart>>(raw) }
            .getOrDefault(emptyList())
    }

    fun storePartsPayload(
        historyDir: File?,
        documentKey: String,
        parts: List<ReaderChunkPart>,
    ): String {
        val encoded = encodeParts(parts)
        return storeRawPayload(historyDir, documentKey, encoded)
    }

    fun storeRawPayload(
        historyDir: File?,
        documentKey: String,
        rawJson: String,
    ): String {
        if (rawJson.length <= INLINE_JSON_MAX_CHARS || historyDir == null) {
            // Clean up any previous overflow file if the payload shrank (e.g., cleared translations).
            deleteExternalPayloadIfAny(historyDir, documentKey)
            return rawJson
        }
        return runCatching {
            if (!historyDir.exists()) historyDir.mkdirs()
            val fileName = "${sanitizeKey(documentKey)}.json"
            val target = File(historyDir, fileName)
            val tmp = File(historyDir, "$fileName.tmp")
            tmp.writeText(rawJson, Charsets.UTF_8)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            "$FILE_POINTER_PREFIX$fileName"
        }.getOrElse {
            rawJson
        }
    }

    fun resolvePartsJson(historyDir: File?, rawOrPointer: String): String {
        if (!rawOrPointer.startsWith(FILE_POINTER_PREFIX)) return rawOrPointer
        if (historyDir == null) return "[]"
        val fileName = rawOrPointer.removePrefix(FILE_POINTER_PREFIX).substringAfterLast('/').substringAfterLast('\\')
        if (fileName.isBlank()) return "[]"
        val file = File(historyDir, fileName)
        return runCatching {
            if (file.exists()) file.readText(Charsets.UTF_8) else "[]"
        }.getOrDefault("[]")
    }

    fun decodeParts(historyDir: File?, rawOrPointer: String): List<ReaderChunkPart> =
        decodeParts(resolvePartsJson(historyDir, rawOrPointer))

    fun deleteExternalPayloadIfAny(historyDir: File?, documentKey: String) {
        if (historyDir == null) return
        runCatching {
            val fileName = "${sanitizeKey(documentKey)}.json"
            File(historyDir, fileName).takeIf { it.exists() }?.delete()
            File(historyDir, "$fileName.tmp").takeIf { it.exists() }?.delete()
        }
    }

    fun sanitizeKey(documentKey: String): String =
        documentKey.replace(safeKeyRegex, "_").take(120).ifBlank { "doc" }

    fun clearTranslations(parts: List<ReaderChunkPart>): List<ReaderChunkPart> =
        parts.map { part ->
            part.copy(
                translatedSegments = null,
                translatedWordAlignments = null,
                targetLanguageCode = "",
            )
        }

    fun clearTranslationsInJson(raw: String): String =
        encodeParts(clearTranslations(decodeParts(raw)))

    fun toHistoryItem(entity: ReaderDocumentHistoryEntity): ReaderHistoryItem =
        ReaderHistoryItem(
            documentKey = entity.documentKey,
            fileName = entity.fileName,
            fileSizeBytes = entity.fileSizeBytes,
            pdfPageCount = entity.pdfPageCount,
            totalSourceChars = entity.totalSourceChars,
            charsPerPartLimit = entity.charsPerPartLimit,
            targetLanguageCode = entity.targetLanguageCode,
            translatedPartCount = entity.translatedPartCount,
            totalPartCount = entity.totalPartCount,
            activeLineIndex = entity.activeLineIndex,
            currentPageIndex = entity.currentPageIndex,
            isBackedUp = entity.isBackedUp,
            lastBackedUpAtMs = entity.lastBackedUpAtMs,
            createdAtMs = entity.createdAtMs,
            updatedAtMs = entity.updatedAtMs,
        )

    fun toHistoryItem(summary: ReaderDocumentHistorySummary): ReaderHistoryItem =
        ReaderHistoryItem(
            documentKey = summary.documentKey,
            fileName = summary.fileName,
            fileSizeBytes = summary.fileSizeBytes,
            pdfPageCount = summary.pdfPageCount,
            totalSourceChars = summary.totalSourceChars,
            charsPerPartLimit = summary.charsPerPartLimit,
            targetLanguageCode = summary.targetLanguageCode,
            translatedPartCount = summary.translatedPartCount,
            totalPartCount = summary.totalPartCount,
            activeLineIndex = summary.activeLineIndex,
            currentPageIndex = summary.currentPageIndex,
            isBackedUp = summary.isBackedUp,
            lastBackedUpAtMs = summary.lastBackedUpAtMs,
            createdAtMs = summary.createdAtMs,
            updatedAtMs = summary.updatedAtMs,
        )
}
