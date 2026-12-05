package com.dialectical.council.domain.orchestrator

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.dialectical.council.data.local.db.dao.BookDao
import com.dialectical.council.data.local.db.dao.CouncilSessionDao
import com.dialectical.council.data.local.db.dao.ProtocolDao
import com.dialectical.council.data.local.db.dao.QuoteDao
import com.dialectical.council.data.local.db.dao.WebSourceDao
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.MessageRole
import com.dialectical.council.domain.model.ProtocolScope
import com.dialectical.council.domain.model.ProtocolStrictness
import com.dialectical.council.domain.model.QuoteSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportedMarkdownFile(
    val fileName: String,
    val markdownContent: String,
    val shareUri: Uri
)

/**
 * مصدّر الجلسات الشعرية بصيغة Markdown المنسّقة وفق معيار SKILL.md (القسم 3.3).
 * يحفظ الملف في cacheDir/exports ويوفّر Uri آمناً عبر FileProvider للمشاركة أو الحفظ.
 */
class SessionMarkdownExporter(
    private val appContext: Context,
    private val sessionDao: CouncilSessionDao,
    private val bookDao: BookDao,
    private val webSourceDao: WebSourceDao,
    private val protocolDao: ProtocolDao,
    private val quoteDao: QuoteDao
) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun exportSession(sessionId: Long): Result<ExportedMarkdownFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = sessionDao.getSessionById(sessionId)
                    ?: throw IllegalArgumentException("تعذر العثور على الجلسة المطلوبة للتصدير.")

                val messages = sessionDao.getMessages(sessionId)
                val draftVersions = sessionDao.getDraftVersions(sessionId)
                val quotes = quoteDao.getQuotesBySession(sessionId)
                val activeProtocols = protocolDao.getEnabledProtocols()

                val selectedBookIds = decodeIds(session.selectedBookIdsJson)
                val selectedWebIds = decodeIds(session.selectedWebSourceIdsJson)
                val selectedBooks = if (selectedBookIds.isNotEmpty()) {
                    bookDao.getBooksByIds(selectedBookIds)
                } else {
                    emptyList()
                }
                val selectedWebs = if (selectedWebIds.isNotEmpty()) {
                    webSourceDao.getWebSourcesByIds(selectedWebIds)
                } else {
                    emptyList()
                }

                val scopeDescription = when {
                    selectedBookIds.isEmpty() && selectedWebIds.isEmpty() ->
                        "كامل المكتبة المعرفية (تلقائي عند عدم التحديد)"
                    else ->
                        "مصادر محددة (${selectedBooks.size} كتب/دواوين، ${selectedWebs.size} روابط)"
                }

                val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                val formattedDate = dateFormatter.format(Date(session.createdAt))

                val citedSources = messages
                    .flatMap { decodeStrings(it.referencedSourcesJson) }
                    .distinct()

                val synthesizerMessages = messages.filter {
                    MessageRole.fromKey(it.role) == MessageRole.DIALECTICAL_SYNTHESIZER
                }
                val dialogueMessages = messages.filter {
                    MessageRole.fromKey(it.role) != MessageRole.DIALECTICAL_SYNTHESIZER
                }

                val markdown = buildString {
                    appendLine("# غرفة الصدى الفلسفي — سجل جلسة مختبر شعري")
                    appendLine("**عنوان الجلسة:** ${session.title}")
                    appendLine("**التاريخ:** $formattedDate")
                    appendLine("**نطاق البحث المعرفي:** $scopeDescription")
                    appendLine()
                    appendLine("---")
                    appendLine()
                    appendLine("## 1. مسودة القصيدة / الأبيات وتطورها")
                    appendLine("### النسخة الأولية (ن1)")
                    appendLine(asBlockQuote(session.originalDraft))
                    appendLine()

                    if (draftVersions.size > 1) {
                        draftVersions.drop(1).forEach { version ->
                            appendLine("### النسخة المطوَّرة (ن${version.versionNumber}) — ${version.note}")
                            appendLine(asBlockQuote(version.draftText))
                            appendLine()
                        }
                    } else if (session.currentDraft.trim() != session.originalDraft.trim()) {
                        appendLine("### أحدث نسخة مطوَّرة (ن${session.currentVersionNumber})")
                        appendLine(asBlockQuote(session.currentDraft))
                        appendLine()
                    }

                    appendLine("---")
                    appendLine()
                    appendLine("## 2. الإطار المعرفي والبروتوكولات المفعّلة")
                    appendLine("### البروتوكولات النقدية النشطة")
                    if (activeProtocols.isEmpty()) {
                        appendLine("- لا توجد بروتوكولات إضافية مفعّلة.")
                    } else {
                        activeProtocols.forEach { protocol ->
                            val scopeLabel = ProtocolScope.fromKey(protocol.targetAgentScope).arabicLabel
                            val strictLabel = ProtocolStrictness.fromKey(protocol.strictness).arabicLabel
                            appendLine("- **${protocol.title}** ($scopeLabel — $strictLabel)")
                        }
                    }
                    appendLine()

                    appendLine("### المراجع المستشهد بها في الجلسة")
                    if (citedSources.isEmpty() && selectedBooks.isEmpty() && selectedWebs.isEmpty()) {
                        appendLine("- لا توجد مراجع خارجية محقونة في هذه الجلسة.")
                    } else {
                        citedSources.forEach { source ->
                            appendLine("- **[مرجع مسترجع]** $source")
                        }
                        selectedBooks.forEach { book ->
                            if (book.title !in citedSources) {
                                appendLine("- **[ديوان/كتاب محدد]** ${book.title}")
                            }
                        }
                        selectedWebs.forEach { web ->
                            if (web.title !in citedSources) {
                                appendLine("- **[مرجع ويب محدد]** ${web.title} (${web.url})")
                            }
                        }
                    }

                    appendLine()
                    appendLine("---")
                    appendLine()
                    appendLine("## 3. وقائع الحوار الجدلي")
                    val groupedByRound = dialogueMessages.groupBy { it.roundIndex }.toSortedMap()
                    if (groupedByRound.isEmpty()) {
                        appendLine("_لم تبدأ جولات الحوار بعد._")
                    } else {
                        for ((roundNumber, roundMsgs) in groupedByRound) {
                            val roundLabel = when (roundNumber) {
                                1 -> "التفكيك الأولي"
                                else -> "الالتحام والرد المتبادل"
                            }
                            appendLine()
                            appendLine("### الجولة $roundNumber — $roundLabel")
                            roundMsgs.forEach { msg ->
                                val msgRole = MessageRole.fromKey(msg.role)
                                val speakerTitle = if (msgRole == MessageRole.USER_POET) {
                                    "الشاعر"
                                } else {
                                    val agent = msgRole.toAgentRoleOrNull()
                                    val modelSuffix = msg.modelId.takeIf { it.isNotBlank() }?.let { " (`$it`)" }.orEmpty()
                                    "${agent?.arabicName ?: "وكيل"}$modelSuffix"
                                }
                                val partialTag = if (msg.isPartial) " _(مقطوع عند المقاطعة)_" else ""
                                appendLine()
                                appendLine("#### $speakerTitle$partialTag")
                                appendLine(msg.content.trim())
                            }
                        }
                    }

                    appendLine()
                    appendLine("---")
                    appendLine()
                    appendLine("## 4. مطرقة القاضي الجدلي (الخلاصة الثالثة — Synthesis)")
                    if (synthesizerMessages.isEmpty()) {
                        appendLine("_لم يُستدعَ القاضي الجدلي في هذه الجلسة بعد._")
                    } else {
                        synthesizerMessages.forEachIndexed { idx, synth ->
                            if (synthesizerMessages.size > 1) {
                                appendLine("### الخلاصة #${idx + 1} (`${synth.modelId}`)")
                            }
                            appendLine(synth.content.trim())
                            appendLine()
                        }
                    }

                    appendLine("---")
                    appendLine()
                    appendLine("## 5. بنك الشذرات والأبيات المقتبسة من هذه الجلسة")
                    if (quotes.isEmpty()) {
                        appendLine("- لا توجد شذرات مقتبسة مسجلة لهذه الجلسة.")
                    } else {
                        quotes.forEach { quote ->
                            val sourceTypeLabel = QuoteSourceType.fromKey(quote.sourceType).arabicLabel
                            val agentLabel = AgentRole.fromKey(quote.agentRole)?.arabicName
                            val attribution = listOfNotNull(sourceTypeLabel, agentLabel, quote.sourceTitle.takeIf { it.isNotBlank() })
                                .joinToString(" • ")
                            appendLine("- > ${quote.content.replace("\n", "\n  > ")}")
                            appendLine("  *($attribution)*")
                        }
                    }
                }.trim()

                val exportsDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                val safeSlug = session.title
                    .replace(Regex("[^\\u0600-\\u06FFa-zA-Z0-9_-]+"), "_")
                    .trim('_')
                    .take(32)
                    .ifBlank { "session" }
                val fileName = "echo_council_${session.id}_$safeSlug.md"
                val outFile = File(exportsDir, fileName)
                outFile.writeText(markdown, Charsets.UTF_8)

                val shareUri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    outFile
                )

                ExportedMarkdownFile(
                    fileName = fileName,
                    markdownContent = markdown,
                    shareUri = shareUri
                )
            }
        }

    private fun asBlockQuote(text: String): String =
        text.trim().lines().joinToString("\n") { line -> "> $line" }

    private fun decodeIds(jsonString: String): List<Long> =
        runCatching { json.decodeFromString<List<Long>>(jsonString) }.getOrDefault(emptyList())

    private fun decodeStrings(jsonString: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(jsonString) }.getOrDefault(emptyList())
}
