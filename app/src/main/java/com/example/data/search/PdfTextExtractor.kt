package com.example.data.search

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.model.ExtractionStatus
import java.io.File
import java.util.zip.Inflater

data class ExtractedPdfResult(
    val pageCount: Int,
    val pageTexts: Map<Int, String>,
    val status: ExtractionStatus,
    val statusMessage: String,
)

object PdfTextExtractor {

    /**
     * Extracts text per page from a PDF file using native PdfRenderer for page validation
     * and pure-Kotlin stream/BT-ET text operator parsing (including FlateDecode streams).
     * Reports SCANNED_UNAVAILABLE honestly if pages exist but no embedded text is found.
     */
    fun extract(file: File): ExtractedPdfResult {
        if (!file.exists() || file.length() == 0L) {
            return ExtractedPdfResult(
                pageCount = 0,
                pageTexts = emptyMap(),
                status = ExtractionStatus.NOT_APPLICABLE,
                statusMessage = "PDF file is missing or empty.",
            )
        }

        val pageCount = try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } catch (e: Exception) {
            return ExtractedPdfResult(
                pageCount = 0,
                pageTexts = emptyMap(),
                status = ExtractionStatus.NOT_APPLICABLE,
                statusMessage = "Unable to open PDF: ${e.localizedMessage ?: "Invalid PDF format"}",
            )
        }

        val bytes = try {
            file.readBytes()
        } catch (e: Exception) {
            return ExtractedPdfResult(
                pageCount = pageCount,
                pageTexts = emptyMap(),
                status = ExtractionStatus.SCANNED_UNAVAILABLE,
                statusMessage = "Could not read PDF bytes for text extraction.",
            )
        }

        val extractedStreams = extractAllTextBlocks(bytes)
        if (extractedStreams.isEmpty()) {
            return ExtractedPdfResult(
                pageCount = pageCount,
                pageTexts = emptyMap(),
                status = ExtractionStatus.SCANNED_UNAVAILABLE,
                statusMessage = "Text extraction unavailable for scanned PDFs (requires server-side OCR).",
            )
        }

        // Map extracted text streams sequentially across pages (bounded to pageCount)
        val pageTexts = linkedMapOf<Int, String>()
        if (extractedStreams.size == pageCount) {
            extractedStreams.forEachIndexed { idx, text ->
                if (text.isNotBlank()) pageTexts[idx + 1] = text
            }
        } else {
            val combined = extractedStreams.joinToString("\n")
            val chunkLen = (combined.length / pageCount.coerceAtLeast(1)).coerceAtLeast(1)
            for (p in 1..pageCount) {
                val start = (p - 1) * chunkLen
                val end = if (p == pageCount) combined.length else (p * chunkLen).coerceAtMost(combined.length)
                if (start < combined.length) {
                    val slice = combined.substring(start, end).trim()
                    if (slice.isNotBlank()) pageTexts[p] = slice
                }
            }
        }

        return if (pageTexts.values.any { it.isNotBlank() }) {
            ExtractedPdfResult(
                pageCount = pageCount,
                pageTexts = pageTexts,
                status = ExtractionStatus.INDEXED,
                statusMessage = "Indexed ${pageTexts.size} of $pageCount pages.",
            )
        } else {
            ExtractedPdfResult(
                pageCount = pageCount,
                pageTexts = emptyMap(),
                status = ExtractionStatus.SCANNED_UNAVAILABLE,
                statusMessage = "Text extraction unavailable for scanned PDFs (requires server-side OCR).",
            )
        }
    }

    internal fun extractAllTextBlocks(pdfBytes: ByteArray): List<String> {
        val rawLatin = String(pdfBytes, Charsets.ISO_8859_1)
        val results = mutableListOf<String>()

        // 1. Parse uncompressed BT ... ET blocks directly
        val directText = parseBtEtOperators(rawLatin)
        if (directText.isNotBlank()) {
            results += directText
        }

        // 2. Locate stream ... endstream sections and inflate FlateDecode payloads
        var searchFrom = 0
        while (true) {
            val streamIdx = rawLatin.indexOf("stream", searchFrom)
            if (streamIdx < 0) break
            var dataStart = streamIdx + 6
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\r') dataStart++
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\n') dataStart++
            val endIdx = rawLatin.indexOf("endstream", dataStart)
            if (endIdx < 0) break

            val sliceLen = (endIdx - dataStart).coerceAtLeast(0)
            if (sliceLen in 4..4_000_000) {
                val slice = pdfBytes.copyOfRange(dataStart, endIdx)
                val inflated = tryInflate(slice)
                val candidate = if (inflated != null) {
                    String(inflated, Charsets.ISO_8859_1)
                } else {
                    String(slice, Charsets.ISO_8859_1)
                }
                val parsed = parseBtEtOperators(candidate)
                if (parsed.isNotBlank()) {
                    results += parsed
                }
            }
            searchFrom = endIdx + 9
        }
        return results
    }

    private fun tryInflate(input: ByteArray): ByteArray? {
        return try {
            val inflater = Inflater()
            inflater.setInput(input)
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buffer, 0, count)
                }
                if (out.size() > 8_000_000) break
            }
            inflater.end()
            val result = out.toByteArray()
            if (result.isNotEmpty()) result else null
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseBtEtOperators(contentStream: String): String {
        val sb = StringBuilder()
        var idx = 0
        while (idx < contentStream.length) {
            val bt = contentStream.indexOf("BT", idx)
            if (bt < 0) break
            val et = contentStream.indexOf("ET", bt + 2)
            val blockEnd = if (et >= 0) et else contentStream.length
            val block = contentStream.substring(bt + 2, blockEnd)

            // Extract literal PDF strings (...) inside Tj / TJ / ' operators
            var i = 0
            while (i < block.length) {
                if (block[i] == '(') {
                    val str = StringBuilder()
                    var depth = 1
                    i++
                    while (i < block.length && depth > 0) {
                        val c = block[i]
                        when {
                            c == '\\' && i + 1 < block.length -> {
                                i++
                                when (val esc = block[i]) {
                                    'n' -> str.append('\n')
                                    'r' -> str.append(' ')
                                    't' -> str.append(' ')
                                    '(', ')', '\\' -> str.append(esc)
                                    else -> str.append(esc)
                                }
                            }
                            c == '(' -> {
                                depth++
                                str.append(c)
                            }
                            c == ')' -> {
                                depth--
                                if (depth > 0) str.append(c)
                            }
                            else -> str.append(c)
                        }
                        i++
                    }
                    val cleaned = str.toString()
                    if (cleaned.isNotEmpty()) {
                        sb.append(cleaned)
                    }
                } else {
                    if (block.startsWith("T*", i) || block.startsWith("Td", i) || block.startsWith("TD", i)) {
                        if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n') {
                            sb.append(' ')
                        }
                    }
                    i++
                }
            }
            if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
            idx = blockEnd + 2
        }
        return sb.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
