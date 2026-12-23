package com.example.data.reader

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderSegment
import com.example.data.model.ReaderSourceKind
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.coroutineContext

data class LoadedPdfResult(
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val segments: List<ReaderSegment>,
    val totalChars: Int,
    val isLongContent: Boolean,
)

data class LoadedAudioResult(
    val fileName: String,
    val fileSizeBytes: Long,
    val tempAudioFile: File,
)

object ReaderDocumentProcessor {
    const val MAX_PDF_BYTES: Long = 25L * 1024L * 1024L
    const val MAX_AUDIO_BYTES: Long = 40L * 1024L * 1024L
    const val MAX_PDF_PAGES: Int = 120
    const val LONG_CONTENT_CHAR_THRESHOLD: Int = 2_000
    private const val MIN_EXTRACTABLE_PDF_CHARS = 20

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBoxInitialized(context: Context) {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    fun cleanupOrphanedTempFiles(context: Context) {
        runCatching {
            context.cacheDir.listFiles { _, name ->
                name.startsWith("reader_tmp_") || name.startsWith("reader_audio_")
            }?.forEach { file ->
                runCatching { file.delete() }
            }
        }
    }

    fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = "documento"
        var size = -1L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() }?.let { name = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    fun detectSourceKind(context: Context, uri: Uri, fileName: String): ReaderSourceKind? {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val lowName = fileName.lowercase()
        return when {
            mime == "application/pdf" || lowName.endsWith(".pdf") -> ReaderSourceKind.PDF
            mime.startsWith("audio/") ||
                lowName.endsWith(".mp3") ||
                lowName.endsWith(".m4a") ||
                lowName.endsWith(".wav") ||
                lowName.endsWith(".ogg") ||
                lowName.endsWith(".aac") ||
                lowName.endsWith(".flac") ||
                lowName.endsWith(".opus") -> ReaderSourceKind.AUDIO
            else -> null
        }
    }

    suspend fun extractPdf(
        context: Context,
        uri: Uri,
        onProgress: (label: String, fraction: Float?) -> Unit,
    ): Result<LoadedPdfResult> = withContext(Dispatchers.IO) {
        val (fileName, reportedSize) = queryDisplayNameAndSize(context, uri)
        if (reportedSize > MAX_PDF_BYTES) {
            return@withContext Result.failure(
                IllegalArgumentException("Este PDF excede o limite de 25 MB para processamento temporário."),
            )
        }

        val tempFile = File(context.cacheDir, "reader_tmp_${UUID.randomUUID()}.pdf")
        try {
            onProgress("Lendo arquivo PDF…", null)
            val copiedBytes = copyUriToTempFile(context, uri, tempFile, MAX_PDF_BYTES)
            coroutineContext.ensureActive()

            ensurePdfBoxInitialized(context)
            onProgress("Extraindo texto do PDF…", 0.05f)

            val segments = mutableListOf<ReaderSegment>()
            var totalChars = 0
            var pageCount = 0

            val doc = try {
                PDDocument.load(tempFile)
            } catch (_: InvalidPasswordException) {
                return@withContext Result.failure(
                    IllegalStateException("Este PDF está protegido por senha. Remova a senha antes de importar."),
                )
            } catch (e: Exception) {
                return@withContext Result.failure(
                    IllegalStateException("Não foi possível abrir o PDF: ${e.message ?: "arquivo inválido ou corrompido."}"),
                )
            }

            doc.use { pdf ->
                pageCount = pdf.numberOfPages
                if (pageCount <= 0) {
                    return@withContext Result.failure(
                        IllegalStateException("O arquivo PDF não possui páginas."),
                    )
                }
                val pagesToRead = pageCount.coerceAtMost(MAX_PDF_PAGES)
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                var globalIdx = 0
                for (page in 1..pagesToRead) {
                    coroutineContext.ensureActive()
                    onProgress("Extraindo página $page de $pagesToRead…", page.toFloat() / pagesToRead.toFloat())
                    stripper.startPage = page
                    stripper.endPage = page
                    val rawPageText = runCatching { stripper.getText(pdf) }.getOrDefault("")
                    val pageLines = splitIntoReadableSegments(rawPageText)
                    for (line in pageLines) {
                        segments.add(
                            ReaderSegment(
                                globalIndex = globalIdx++,
                                text = line,
                                pageNumber = page,
                            ),
                        )
                        totalChars += line.length
                    }
                }
            }

            if (totalChars < MIN_EXTRACTABLE_PDF_CHARS || segments.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Este PDF parece escaneado ou não contém texto extraível. OCR não é suportado nesta versão.",
                    ),
                )
            }

            Result.success(
                LoadedPdfResult(
                    fileName = fileName,
                    fileSizeBytes = copiedBytes,
                    pageCount = pageCount,
                    segments = segments,
                    totalChars = totalChars,
                    isLongContent = totalChars >= LONG_CONTENT_CHAR_THRESHOLD,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Erro ao processar o arquivo PDF."),
            )
        } finally {
            // Always discard temporary PDF immediately after extraction.
            runCatching { tempFile.delete() }
        }
    }

    suspend fun stageTempAudioForPlayback(
        context: Context,
        uri: Uri,
        onProgress: (label: String, fraction: Float?) -> Unit,
    ): Result<LoadedAudioResult> = withContext(Dispatchers.IO) {
        val (fileName, reportedSize) = queryDisplayNameAndSize(context, uri)
        if (reportedSize > MAX_AUDIO_BYTES) {
            return@withContext Result.failure(
                IllegalArgumentException("Este áudio excede o limite de 40 MB para reprodução temporária."),
            )
        }

        val ext = fileName.substringAfterLast('.', "").lowercase()
            .takeIf { it.matches(Regex("[a-z0-9]{2,5}")) } ?: "mp3"
        val tempFile = File(context.cacheDir, "reader_audio_${UUID.randomUUID()}.$ext")
        try {
            onProgress("Preparando áudio temporário…", null)
            val copiedBytes = copyUriToTempFile(context, uri, tempFile, MAX_AUDIO_BYTES)
            coroutineContext.ensureActive()
            Result.success(
                LoadedAudioResult(
                    fileName = fileName,
                    fileSizeBytes = copiedBytes,
                    tempAudioFile = tempFile,
                ),
            )
        } catch (e: CancellationException) {
            runCatching { tempFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(
                IllegalStateException(e.message ?: "Erro ao carregar o arquivo de áudio."),
            )
        }
    }

    private suspend fun copyUriToTempFile(
        context: Context,
        uri: Uri,
        destination: File,
        maxBytes: Long,
    ): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")
        var total = 0L
        input.use { src ->
            FileOutputStream(destination).use { out ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = src.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        val mb = maxBytes / (1024L * 1024L)
                        throw IllegalArgumentException("Arquivo excede o limite máximo de $mb MB.")
                    }
                    out.write(buffer, 0, read)
                }
                out.flush()
            }
        }
        return total
    }

    /**
     * Breaks extracted page text into clean readable sentences/lines without cutting words
     * and keeping paragraphs readable on both paged and continuous screens.
     */
    internal fun splitIntoReadableSegments(rawText: String): List<String> {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \t]+"), " ")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.split(Regex("\n{2,}"))
        val output = mutableListOf<String>()
        for (block in blocks) {
            // Re-join hyphenated line breaks and single wraps inside the same paragraph.
            val joined = block
                .replace(Regex("-\\s*\n\\s*"), "")
                .replace(Regex("\\s*\n\\s*"), " ")
                .trim()
            if (joined.isEmpty()) continue

            if (joined.length <= 220) {
                output.add(joined)
            } else {
                // Split long paragraphs on sentence boundaries.
                val sentences = joined.split(Regex("(?<=[.!?…])\\s+"))
                var current = StringBuilder()
                for (sentence in sentences) {
                    val s = sentence.trim()
                    if (s.isEmpty()) continue
                    if (current.isEmpty()) {
                        current.append(s)
                    } else if (current.length + s.length + 1 <= 220) {
                        current.append(' ').append(s)
                    } else {
                        output.add(current.toString())
                        current = StringBuilder(s)
                    }
                }
                if (current.isNotEmpty()) {
                    val remaining = current.toString()
                    if (remaining.length <= 320) {
                        output.add(remaining)
                    } else {
                        // Very long run-on sentence without punctuation: split cleanly on spaces.
                        var chunk = StringBuilder()
                        remaining.split(" ").forEach { word ->
                            if (word.isEmpty()) return@forEach
                            if (chunk.length + word.length + 1 > 220 && chunk.isNotEmpty()) {
                                output.add(chunk.toString())
                                chunk = StringBuilder(word)
                            } else {
                                if (chunk.isNotEmpty()) chunk.append(' ')
                                chunk.append(word)
                            }
                        }
                        if (chunk.isNotEmpty()) output.add(chunk.toString())
                    }
                }
            }
        }
        return output
    }

    /**
     * Splits ordered segments into 1, 3, or 5 balanced parts WITHOUT cutting sentences/segments.
     */
    fun splitIntoParts(
        segments: List<ReaderSegment>,
        requestedParts: Int,
    ): List<ReaderChunkPart> {
        if (segments.isEmpty()) return emptyList()
        val safeParts = requestedParts.coerceIn(1, segments.size)
        if (safeParts == 1) {
            return listOf(
                ReaderChunkPart(
                    partIndex = 0,
                    totalParts = 1,
                    segments = segments,
                    startMs = segments.firstOrNull()?.startMs,
                    endMs = segments.lastOrNull()?.endMs,
                ),
            )
        }

        val totalChars = segments.sumOf { it.text.length }.coerceAtLeast(1)
        val result = mutableListOf<ReaderChunkPart>()
        var startIdx = 0
        var accumulatedChars = 0

        for (part in 0 until safeParts) {
            val isLast = part == safeParts - 1
            if (isLast || startIdx >= segments.size) {
                val slice = segments.subList(startIdx, segments.size)
                if (slice.isNotEmpty()) {
                    result.add(
                        ReaderChunkPart(
                            partIndex = result.size,
                            totalParts = safeParts,
                            segments = slice.toList(),
                            startMs = slice.firstOrNull()?.startMs,
                            endMs = slice.lastOrNull()?.endMs,
                        ),
                    )
                }
                break
            }
            val remainingParts = safeParts - part
            val maxEndIdx = segments.size - (remainingParts - 1)
            val targetCharMark = ((part + 1).toLong() * totalChars.toLong()) / safeParts.toLong()
            var endIdx = startIdx
            while (endIdx < maxEndIdx) {
                val segLen = segments[endIdx].text.length
                val nextTotal = accumulatedChars + segLen
                val reachedTarget = nextTotal >= targetCharMark && endIdx > startIdx
                accumulatedChars = nextTotal
                endIdx += 1
                if (reachedTarget) break
            }
            val slice = segments.subList(startIdx, endIdx)
            result.add(
                ReaderChunkPart(
                    partIndex = result.size,
                    totalParts = safeParts,
                    segments = slice.toList(),
                    startMs = slice.firstOrNull()?.startMs,
                    endMs = slice.lastOrNull()?.endMs,
                ),
            )
            startIdx = endIdx
        }

        val actualTotal = result.size
        return result.mapIndexed { idx, part ->
            part.copy(partIndex = idx, totalParts = actualTotal)
        }
    }
}
