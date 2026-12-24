package com.example.data.reader

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.ReaderChunkPart
import com.example.data.model.ReaderPreferences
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
import java.io.BufferedOutputStream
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
    private const val COPY_BUFFER_BYTES = 64 * 1024
    private const val PROGRESS_THROTTLE_MS = 120L

    private val horizontalWhitespaceRegex = Regex("[ \t]+")
    private val blankLinesRegex = Regex("\n{2,}")
    private val hyphenLineBreakRegex = Regex("-\\s*\n\\s*")
    private val singleLineBreakRegex = Regex("\\s*\n\\s*")
    private val sentenceBoundaryRegex = Regex("(?<=[.!?…])\\s+")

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

            var metadataTitle: String? = null
            doc.use { pdf ->
                pageCount = pdf.numberOfPages
                if (pageCount <= 0) {
                    return@withContext Result.failure(
                        IllegalStateException("O arquivo PDF não possui páginas."),
                    )
                }
                metadataTitle = runCatching { pdf.documentInformation?.title?.trim() }.getOrNull()
                val pagesToRead = pageCount.coerceAtMost(MAX_PDF_PAGES)
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                var globalIdx = 0
                var lastProgressMs = 0L
                for (page in 1..pagesToRead) {
                    coroutineContext.ensureActive()
                    val nowMs = System.currentTimeMillis()
                    if (page == 1 || page == pagesToRead || nowMs - lastProgressMs >= PROGRESS_THROTTLE_MS) {
                        lastProgressMs = nowMs
                        onProgress("Extraindo página $page de $pagesToRead…", page.toFloat() / pagesToRead.toFloat())
                    }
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

            val finalSegments = prependTitleIfMissing(
                segments = segments,
                metadataTitle = metadataTitle,
                fileName = fileName,
            )
            val finalTotalChars = finalSegments.sumOf { it.text.length }

            if (finalTotalChars < MIN_EXTRACTABLE_PDF_CHARS || finalSegments.isEmpty()) {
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
                    segments = finalSegments,
                    totalChars = finalTotalChars,
                    isLongContent = finalTotalChars >= LONG_CONTENT_CHAR_THRESHOLD,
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
            BufferedOutputStream(FileOutputStream(destination), COPY_BUFFER_BYTES).use { out ->
                val buffer = ByteArray(COPY_BUFFER_BYTES)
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
            .replace(horizontalWhitespaceRegex, " ")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.split(blankLinesRegex)
        val output = mutableListOf<String>()
        for (block in blocks) {
            // Re-join hyphenated line breaks and single wraps inside the same paragraph.
            val joined = block
                .replace(hyphenLineBreakRegex, "")
                .replace(singleLineBreakRegex, " ")
                .trim()
            if (joined.isEmpty()) continue

            if (joined.length <= 220) {
                output.add(joined)
            } else {
                // Split long paragraphs on sentence boundaries.
                val sentences = joined.split(sentenceBoundaryRegex)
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

    private val ignoredTitlePrefixes = listOf(
        "microsoft word",
        "microsoft powerpoint",
        "google docs",
        "acrobat",
        "untitled",
        "sem título",
        "document",
        "documento",
    )

    internal fun cleanDocumentTitle(fileName: String): String {
        val withoutExt = fileName.trim().replace(Regex("\\.[pP][dD][fF]$"), "")
        return withoutExt
            .replace(Regex("[_]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    internal fun extractMeaningfulPdfTitle(
        metadataTitle: String?,
        fileName: String,
    ): String? {
        val meta = metadataTitle?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (meta.length in 2..160 && !isGenericTitle(meta)) {
            return meta
        }
        val cleanedName = cleanDocumentTitle(fileName)
        if (cleanedName.length in 2..160 && !isGenericTitle(cleanedName) && !cleanedName.all { it.isDigit() || it == '-' || it == ' ' }) {
            return cleanedName
        }
        return null
    }

    private fun isGenericTitle(candidate: String): Boolean {
        val low = candidate.trim().lowercase()
        if (low.isBlank()) return true
        return ignoredTitlePrefixes.any { prefix ->
            low == prefix || low.startsWith("$prefix -") || low.startsWith("${prefix}_") ||
                (low.startsWith("document") && low.removePrefix("document").trim().all { it.isDigit() })
        }
    }

    private fun normalizeForTitleMatch(text: String): String =
        text.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    /**
     * Ensures the PDF title is included as the first translatable segment (`globalIndex = 0`)
     * when it is not already present at the start of the extracted body text.
     */
    internal fun prependTitleIfMissing(
        segments: List<ReaderSegment>,
        metadataTitle: String?,
        fileName: String,
    ): List<ReaderSegment> {
        val title = extractMeaningfulPdfTitle(metadataTitle, fileName) ?: return segments
        val normalizedTitle = normalizeForTitleMatch(title)
        if (normalizedTitle.isBlank()) return segments

        val firstTextNormalized = segments.take(2)
            .joinToString(" ") { it.text }
            .let(::normalizeForTitleMatch)
        if (firstTextNormalized.startsWith(normalizedTitle) || firstTextNormalized.contains(normalizedTitle)) {
            return segments
        }

        val withTitle = mutableListOf(
            ReaderSegment(
                globalIndex = 0,
                text = title,
                pageNumber = 1,
            ),
        )
        segments.forEachIndexed { idx, seg ->
            withTitle.add(seg.copy(globalIndex = idx + 1))
        }
        return withTitle
    }

    /**
     * Divides ordered segments proportionally into balanced parts based on [maxCharsPerPart]
     * WITHOUT cutting sentences/segments.
     */
    fun splitIntoPartsByCharLimit(
        segments: List<ReaderSegment>,
        maxCharsPerPart: Int,
    ): List<ReaderChunkPart> {
        if (segments.isEmpty()) return emptyList()
        val safeLimit = maxCharsPerPart.coerceIn(
            ReaderPreferences.MIN_CHARS_PER_PART_LIMIT,
            ReaderPreferences.MAX_CHARS_PER_PART_LIMIT,
        )
        val totalChars = segments.sumOf { it.text.length }.coerceAtLeast(1)
        val partCount = ((totalChars + safeLimit - 1) / safeLimit).coerceIn(1, segments.size)
        return splitIntoParts(segments, partCount)
    }

    /**
     * Splits ordered segments into balanced parts WITHOUT cutting sentences/segments.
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
