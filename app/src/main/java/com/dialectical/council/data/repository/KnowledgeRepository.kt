package com.dialectical.council.data.repository

import android.net.Uri
import com.dialectical.council.data.local.db.dao.BookDao
import com.dialectical.council.data.local.db.dao.CouncilSessionDao
import com.dialectical.council.data.local.db.dao.ProtocolDao
import com.dialectical.council.data.local.db.dao.QuoteDao
import com.dialectical.council.data.local.db.dao.WebSourceDao
import com.dialectical.council.data.local.db.entity.BookChunkEntity
import com.dialectical.council.data.local.db.entity.BookEntity
import com.dialectical.council.data.local.db.entity.CouncilSessionEntity
import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.data.local.db.entity.DraftVersionEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.local.db.entity.QuoteEntity
import com.dialectical.council.data.local.db.entity.WebSourceChunkEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity
import com.dialectical.council.data.local.parser.DocumentParser
import com.dialectical.council.data.remote.WebKnowledgeScraper
import com.dialectical.council.domain.model.ProtocolScope
import com.dialectical.council.domain.model.ProtocolStrictness
import com.dialectical.council.domain.model.QuoteSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * المستودع المركزي للمكتبة المعرفية وجلسات المختبر الشعري وبنك الشذرات وخزينة البروتوكولات.
 */
class KnowledgeRepository(
    private val sessionDao: CouncilSessionDao,
    private val bookDao: BookDao,
    private val webSourceDao: WebSourceDao,
    private val protocolDao: ProtocolDao,
    private val quoteDao: QuoteDao,
    private val documentParser: DocumentParser,
    private val webScraper: WebKnowledgeScraper
) {

    // 1. الكتب والدواوين المحلية (PDF / TXT / MD)
    fun observeBooks(): Flow<List<BookEntity>> = bookDao.observeAllBooks()

    suspend fun importLocalBook(
        uri: Uri,
        customTitle: String? = null,
        author: String = ""
    ): Result<BookEntity> = withContext(Dispatchers.IO) {
        documentParser.parseUri(uri, customTitle).mapCatching { parsed ->
            val bookEntity = BookEntity(
                title = parsed.title,
                author = author.trim(),
                fileType = parsed.fileType.storageKey,
                sourceUri = uri.toString(),
                totalWordCount = parsed.totalWordCount,
                chunkCount = parsed.chunks.size
            )
            val chunkEntities = parsed.chunks.map { chunk ->
                BookChunkEntity(
                    bookId = 0L,
                    chunkIndex = chunk.chunkIndex,
                    wordCount = chunk.wordCount,
                    originalContent = chunk.originalContent,
                    normalizedContent = chunk.normalizedContent
                )
            }
            val savedId = bookDao.insertBookWithChunks(bookEntity, chunkEntities)
            bookEntity.copy(id = savedId)
        }
    }

    suspend fun deleteBook(bookId: Long) = withContext(Dispatchers.IO) {
        bookDao.deleteBookById(bookId)
    }

    // 2. الروابط والمقالات المستخلصة عبر Jsoup
    fun observeWebSources(): Flow<List<WebSourceEntity>> = webSourceDao.observeAllWebSources()

    suspend fun ingestWebUrl(url: String): Result<WebSourceEntity> = withContext(Dispatchers.IO) {
        webScraper.scrapeUrl(url).mapCatching { scraped ->
            val entity = WebSourceEntity(
                url = scraped.normalizedUrl,
                title = scraped.title,
                domain = scraped.domain,
                rawCleanText = scraped.cleanText,
                wordCount = scraped.wordCount,
                chunkCount = scraped.chunks.size,
                fetchedAt = System.currentTimeMillis()
            )
            val chunks = scraped.chunks.map { chunk ->
                WebSourceChunkEntity(
                    webSourceId = 0L,
                    chunkIndex = chunk.chunkIndex,
                    wordCount = chunk.wordCount,
                    originalContent = chunk.originalContent,
                    normalizedContent = chunk.normalizedContent
                )
            }
            val savedId = webSourceDao.upsertWebSourceWithChunks(entity, chunks)
            entity.copy(id = savedId)
        }
    }

    suspend fun deleteWebSource(sourceId: Long) = withContext(Dispatchers.IO) {
        webSourceDao.deleteWebSourceById(sourceId)
    }

    // 3. خزينة البروتوكولات النقدية والشعرية
    fun observeProtocols(): Flow<List<ProtocolEntity>> = protocolDao.observeAllProtocols()

    fun observeEnabledProtocols(): Flow<List<ProtocolEntity>> = protocolDao.observeEnabledProtocols()

    suspend fun getEnabledProtocols(): List<ProtocolEntity> = withContext(Dispatchers.IO) {
        protocolDao.getEnabledProtocols()
    }

    suspend fun toggleProtocol(protocolId: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        protocolDao.setProtocolEnabled(protocolId, enabled)
    }

    suspend fun saveCustomProtocol(
        id: Long = 0L,
        title: String,
        description: String,
        rulesContent: String,
        scope: ProtocolScope,
        strictness: ProtocolStrictness,
        isEnabled: Boolean = true,
        isBuiltIn: Boolean = false,
        isDeepModeOverride: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = ProtocolEntity(
            id = id,
            title = title.trim(),
            description = description.trim(),
            rulesContent = rulesContent.trim(),
            targetAgentScope = scope.storageKey,
            strictness = strictness.storageKey,
            isEnabled = isEnabled,
            isBuiltIn = isBuiltIn,
            isDeepModeOverride = isDeepModeOverride,
            createdAt = now,
            updatedAt = now
        )
        if (id == 0L) {
            protocolDao.insertProtocol(entity)
        } else {
            protocolDao.updateProtocol(entity)
            id
        }
    }

    suspend fun deleteProtocol(protocolId: Long) = withContext(Dispatchers.IO) {
        protocolDao.deleteProtocolById(protocolId)
    }

    // 4. بنك الشذرات والأبيات المقتبسة
    fun observeQuotes(): Flow<List<QuoteEntity>> = quoteDao.observeAllQuotes()

    fun searchQuotes(query: String): Flow<List<QuoteEntity>> = quoteDao.searchQuotes(query)

    suspend fun saveQuote(
        content: String,
        sourceType: QuoteSourceType,
        sourceTitle: String,
        agentRole: String? = null,
        sessionId: Long? = null,
        tags: String = ""
    ): Long = withContext(Dispatchers.IO) {
        quoteDao.insertQuote(
            QuoteEntity(
                content = content.trim(),
                sourceType = sourceType.storageKey,
                sourceTitle = sourceTitle.trim(),
                agentRole = agentRole,
                sessionId = sessionId,
                tags = tags.trim()
            )
        )
    }

    suspend fun deleteQuote(quoteId: Long) = withContext(Dispatchers.IO) {
        quoteDao.deleteQuoteById(quoteId)
    }

    // 5. الجلسات الشعرية ومسودات الأبيات
    fun observeSessions(): Flow<List<CouncilSessionEntity>> = sessionDao.observeAllSessions()

    fun observeSession(sessionId: Long): Flow<CouncilSessionEntity?> = sessionDao.observeSession(sessionId)

    fun observeMessages(sessionId: Long): Flow<List<DialecticalMessageEntity>> =
        sessionDao.observeMessages(sessionId)

    fun observeDraftVersions(sessionId: Long): Flow<List<DraftVersionEntity>> =
        sessionDao.observeDraftVersions(sessionId)

    suspend fun createSession(
        title: String,
        initialDraft: String,
        selectedBookIdsJson: String = "[]",
        selectedWebSourceIdsJson: String = "[]"
    ): Long = withContext(Dispatchers.IO) {
        sessionDao.createSessionWithInitialDraft(
            title = title.trim(),
            initialDraft = initialDraft.trim(),
            selectedBookIdsJson = selectedBookIdsJson,
            selectedWebSourceIdsJson = selectedWebSourceIdsJson
        )
    }

    suspend fun saveDraftRevision(sessionId: Long, updatedDraft: String, note: String = ""): Int =
        withContext(Dispatchers.IO) {
            sessionDao.appendDraftVersion(sessionId, updatedDraft.trim(), note.trim())
        }

    suspend fun deleteSession(sessionId: Long) = withContext(Dispatchers.IO) {
        sessionDao.deleteSessionById(sessionId)
    }
}
