package com.dialectical.council.data.local.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.dialectical.council.domain.model.BookFileType
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

data class ParsedDocument(
    val title: String,
    val fileType: BookFileType,
    val totalWordCount: Int,
    val chunks: List<TextChunk>
)

/**
 * قارئ الملفات المحلية عبر Storage Access Framework.
 * يدعم PDF (عبر pdfbox-android لاستخراج النصوص العربية فعلياً) و TXT و MD
 * ويقطعها إلى مقاطع 500 كلمة بتداخل 50 كلمة مفهرسة لـ Room FTS4.
 */
class DocumentParser(private val appContext: Context) {

    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val markdownDecorRegex = Regex("[`*_~#>-]{2,}")

    suspend fun parseUri(uri: Uri, customTitle: String? = null): Result<ParsedDocument> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = queryDisplayName(uri) ?: "مستند_غير_معنون.txt"
                val fileType = detectFileType(uri, fileName)
                    ?: throw IllegalArgumentException(
                        "صيغة الملف غير مدعومة. الصيغ المدعومة هي: PDF و TXT و MD فقط."
                    )

                val extractedText = when (fileType) {
                    BookFileType.PDF -> extractPdfText(uri)
                    BookFileType.TXT -> extractPlainText(uri)
                    BookFileType.MD -> cleanMarkdownForIndexing(extractPlainText(uri))
                }.trim()

                if (extractedText.isBlank()) {
                    val hint = if (fileType == BookFileType.PDF) {
                        "لم يُعثر على نص قابل للاستخراج داخل ملف الـ PDF (قد يكون الكتاب مصوّراً بمسح ضوئي دون طبقة نصية)."
                    } else {
                        "الملف المختار فارغ ولا يحتوي على نص."
                    }
                    throw IllegalStateException(hint)
                }

                val chunks = TextChunker.chunkText(extractedText)
                if (chunks.isEmpty()) {
                    throw IllegalStateException("تعذر تقطيع محتوى الملف إلى فقرات مفهرسة.")
                }

                val cleanTitle = customTitle?.trim().takeUnless { it.isNullOrBlank() }
                    ?: fileName.substringBeforeLast('.').ifBlank { fileName }

                ParsedDocument(
                    title = cleanTitle,
                    fileType = fileType,
                    totalWordCount = TextChunker.countWords(extractedText),
                    chunks = chunks
                )
            }
        }

    private fun extractPlainText(uri: Uri): String {
        val stream = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("تعذر فتح الملف من ذاكرة الجهاز.")
        stream.use { input ->
            BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
                return reader.readText()
            }
        }
    }

    private fun extractPdfText(uri: Uri): String {
        val stream = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("تعذر فتح ملف الـ PDF من ذاكرة الجهاز.")
        stream.use { input ->
            PDDocument.load(input).use { document ->
                if (document.isEncrypted) {
                    throw IllegalStateException("ملف الـ PDF محمي بكلمة مرور ولا يمكن استخراج نصه.")
                }
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    lineSeparator = "\n"
                }
                return stripper.getText(document)
            }
        }
    }

    private fun cleanMarkdownForIndexing(markdown: String): String {
        return markdown
            .replace(markdownLinkRegex, "$1")
            .replace(markdownDecorRegex, " ")
            .replace(Regex("(?m)^#{1,6}\\s*"), "")
    }

    private fun queryDisplayName(uri: Uri): String? {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    return cursor.getString(index)
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun detectFileType(uri: Uri, fileName: String): BookFileType? {
        val extension = fileName.substringAfterLast('.', "")
        BookFileType.fromExtension(extension)?.let { return it }

        val mimeType = appContext.contentResolver.getType(uri)?.lowercase() ?: return null
        return when {
            mimeType.contains("pdf") -> BookFileType.PDF
            mimeType.contains("markdown") -> BookFileType.MD
            mimeType.startsWith("text/") -> BookFileType.TXT
            else -> null
        }
    }
}
