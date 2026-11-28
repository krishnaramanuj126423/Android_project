package com.example.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

data class PdfExtractionResult(
    val fileName: String,
    val pageCount: Int,
    val extractedText: String,
    val mimeType: String = "application/pdf",
    val rawBytes: ByteArray? = null
)

object PdfTextExtractor {
    private const val MAX_CHARS = 12_000
    private const val MAX_MULTIMODAL_BYTES = 16 * 1024 * 1024 // 16 MB

    suspend fun extractText(context: Context, uri: Uri): Result<PdfExtractionResult> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val fileName = resolveFileName(appContext, uri)
                val detectedMime = (appContext.contentResolver.getType(uri) ?: inferMimeFromName(fileName)).lowercase()

                val allBytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(
                        IllegalStateException("Unable to open selected local file.")
                    )

                if (allBytes.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("The selected file is empty.")
                    )
                }

                // 1. PDF files: try PDFBox text extraction first, fall back to multimodal PDF bytes if scanned
                if (detectedMime == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true)) {
                    PDFBoxResourceLoader.init(appContext)
                    val pdfOutcome = runCatching {
                        PDDocument.load(ByteArrayInputStream(allBytes)).use { document ->
                            val pageCount = document.numberOfPages
                            val stripper = PDFTextStripper().apply {
                                startPage = 1
                                endPage = minOf(pageCount, 20)
                            }
                            val rawText = stripper.getText(document)
                                .replace(Regex("\\s+"), " ")
                                .trim()
                            pageCount to rawText
                        }
                    }

                    val (pages, text) = pdfOutcome.getOrElse { 1 to "" }
                    if (text.isNotBlank()) {
                        return@withContext Result.success(
                            PdfExtractionResult(
                                fileName = fileName,
                                pageCount = pages.coerceAtLeast(1),
                                extractedText = text.take(MAX_CHARS),
                                mimeType = "application/pdf",
                                rawBytes = null
                            )
                        )
                    }

                    // Scanned or image-only PDF: pass raw PDF bytes for Gemini multimodal analysis
                    if (allBytes.size <= MAX_MULTIMODAL_BYTES) {
                        return@withContext Result.success(
                            PdfExtractionResult(
                                fileName = fileName,
                                pageCount = pages.coerceAtLeast(1),
                                extractedText = "",
                                mimeType = "application/pdf",
                                rawBytes = allBytes
                            )
                        )
                    } else {
                        return@withContext Result.failure(
                            IllegalStateException("This scanned PDF exceeds 16 MB and has no selectable text.")
                        )
                    }
                }

                // 2. Image files (PNG, JPEG, WEBP, etc.): pass multimodal bytes to Gemini
                if (detectedMime.startsWith("image/")) {
                    if (allBytes.size > MAX_MULTIMODAL_BYTES) {
                        return@withContext Result.failure(
                            IllegalStateException("Image file exceeds 16 MB limit.")
                        )
                    }
                    val safeMime = when {
                        detectedMime.contains("png") -> "image/png"
                        detectedMime.contains("webp") -> "image/webp"
                        else -> "image/jpeg"
                    }
                    return@withContext Result.success(
                        PdfExtractionResult(
                            fileName = fileName,
                            pageCount = 1,
                            extractedText = "",
                            mimeType = safeMime,
                            rawBytes = allBytes
                        )
                    )
                }

                // 3. DOCX / PPTX / ODT Office XML archives
                if (fileName.endsWith(".docx", ignoreCase = true) ||
                    detectedMime.contains("wordprocessingml") ||
                    fileName.endsWith(".pptx", ignoreCase = true) ||
                    detectedMime.contains("presentationml")
                ) {
                    val officeText = extractOfficeZipText(allBytes)
                    if (officeText.isNotBlank()) {
                        return@withContext Result.success(
                            PdfExtractionResult(
                                fileName = fileName,
                                pageCount = 1,
                                extractedText = officeText.take(MAX_CHARS),
                                mimeType = "text/plain",
                                rawBytes = null
                            )
                        )
                    }
                }

                // 4. Plain text, Markdown, CSV, JSON, code, or generic readable documents
                val decodedText = allBytes.toString(Charsets.UTF_8)
                    .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()

                val printableRatio = if (decodedText.isEmpty()) 0.0 else {
                    decodedText.count { !it.isISOControl() }.toDouble() / decodedText.length
                }

                if (decodedText.length >= 20 && printableRatio > 0.85) {
                    return@withContext Result.success(
                        PdfExtractionResult(
                            fileName = fileName,
                            pageCount = 1,
                            extractedText = decodedText.take(MAX_CHARS),
                            mimeType = "text/plain",
                            rawBytes = null
                        )
                    )
                }

                Result.failure(
                    IllegalStateException(
                        "Unsupported or unreadable binary file ($fileName). Try a PDF, TXT, MD, CSV, DOCX, or image file."
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun extractOfficeZipText(bytes: ByteArray): String {
        val builder = StringBuilder()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name.lowercase()
                    if (!entry.isDirectory && (name.endsWith(".xml") && (name.contains("document") || name.contains("slide")))) {
                        val xml = zis.readBytes().toString(Charsets.UTF_8)
                        val stripped = xml.replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (stripped.isNotBlank()) {
                            builder.append(stripped).append(' ')
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        }
        return builder.toString().trim()
    }

    private fun inferMimeFromName(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv") ||
                lower.endsWith(".json") || lower.endsWith(".log") -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(nameIndex)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "local_file"
    }
}
