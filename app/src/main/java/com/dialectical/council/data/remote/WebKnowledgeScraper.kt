package com.dialectical.council.data.remote

import com.dialectical.council.data.local.parser.TextChunk
import com.dialectical.council.data.local.parser.TextChunker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.HttpStatusException
import org.jsoup.Jsoup
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException

data class ScrapedWebArticle(
    val normalizedUrl: String,
    val title: String,
    val domain: String,
    val cleanText: String,
    val wordCount: Int,
    val chunks: List<TextChunk>
)

/**
 * وحدة استخلاص الويب المبنية على Jsoup.
 * تجلب المقالات النقدية والقصائد من الروابط وتنظّف شجرة HTML من الشوائب
 * مع الحفاظ على فواصل الأسطر الشعرية وتقطيعها إلى فقرات مفهرسة لـ FTS4.
 */
class WebKnowledgeScraper {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val MAX_BODY_SIZE_BYTES = 4 * 1024 * 1024 // 4 MB
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private const val NOISE_SELECTORS =
            "script, style, nav, footer, header, aside, iframe, noscript, form, button, svg, " +
                ".ads, .advertisement, .ad-container, .sidebar, .comments, #comments, .cookie-banner, .social-share"

        private const val LINE_SENTINEL = " __POETIC_NL__ "
    }

    suspend fun scrapeUrl(rawUrl: String): Result<ScrapedWebArticle> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = normalizeAndValidateUrl(rawUrl)
            val uri = URI(normalizedUrl)
            val domain = uri.host?.removePrefix("www.") ?: normalizedUrl

            val document = try {
                Jsoup.connect(normalizedUrl)
                    .userAgent(USER_AGENT)
                    .header("Accept-Language", "ar,en;q=0.8")
                    .timeout(CONNECT_TIMEOUT_MS)
                    .maxBodySize(MAX_BODY_SIZE_BYTES)
                    .followRedirects(true)
                    .ignoreContentType(false)
                    .get()
            } catch (e: HttpStatusException) {
                throw IllegalStateException("تعذر جلب الرابط (رمز الاستجابة HTTP ${e.statusCode}).")
            } catch (e: SocketTimeoutException) {
                throw IllegalStateException("انتهت مهلة الاتصال بالموقع؛ يرجى المحاولة مرة أخرى.")
            } catch (e: UnknownHostException) {
                throw IllegalStateException("تعذر الوصول إلى النطاق؛ تأكد من اتصال الإنترنت وصحة الرابط.")
            }

            val pageTitle = document.title().trim().ifBlank { domain }

            val contentRoot = document.selectFirst("article")
                ?: document.selectFirst("main")
                ?: document.selectFirst("[role=main]")
                ?: document.body()
                ?: throw IllegalStateException("لم يُعثر على محتوى نصي صالح داخل الصفحة.")

            contentRoot.select(NOISE_SELECTORS).remove()
            contentRoot.select("br").append(LINE_SENTINEL)
            contentRoot.select("p, div, li, h1, h2, h3, h4, blockquote, pre, tr").prepend(LINE_SENTINEL)

            val rawText = contentRoot.text()
                .replace(LINE_SENTINEL.trim(), "\n")

            val cleanText = rawText
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
                .trim()

            if (cleanText.length < 25) {
                throw IllegalStateException(
                    "المحتوى النصي المستخلص ضئيل جداً (قد تعتمد الصفحة على JavaScript أو تكون محمية ضد القراءة الآلية)."
                )
            }

            val chunks = TextChunker.chunkText(cleanText)
            if (chunks.isEmpty()) {
                throw IllegalStateException("تعذر تقطيع محتوى المقال إلى فقرات مفهرسة.")
            }

            ScrapedWebArticle(
                normalizedUrl = normalizedUrl,
                title = pageTitle,
                domain = domain,
                cleanText = cleanText,
                wordCount = TextChunker.countWords(cleanText),
                chunks = chunks
            )
        }
    }

    private fun normalizeAndValidateUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("يرجى إدخال رابط ويب صالح.")
        }
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val parsed = runCatching { URI(withScheme) }.getOrNull()
            ?: throw IllegalArgumentException("صيغة الرابط غير صالحة.")

        val scheme = parsed.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            throw IllegalArgumentException("يُسمح بروابط HTTP/HTTPS فقط.")
        }
        if (parsed.host.isNullOrBlank()) {
            throw IllegalArgumentException("الرابط لا يحتوي على اسم نطاق صالح.")
        }
        return withScheme
    }
}
