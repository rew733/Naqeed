package com.dialectical.council.domain.rag

import com.dialectical.council.data.local.db.dao.BookDao
import com.dialectical.council.data.local.db.dao.ProtocolDao
import com.dialectical.council.data.local.db.dao.WebSourceDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * محرك الاسترجاع السياقي المحلي (LocalContextRetriever).
 *
 * قاعدة النطاق الإلزامية:
 * 1. إذا حدد الشاعر كتباً و/أو روابط معينة للجلسة: يبحث المحرك حصراً داخل المصادر المحددة فقط.
 * 2. إذا لم يحدد الشاعر أي مصدر (تحديد فارغ): يبحث تلقائياً في كامل المكتبة المعرفية (الكتب والروابط).
 *
 * يُرجع أعلى 3 فقرات ارتباطاً بالكلمات المفتاحية مدمجة مع كافة البروتوكولات المفعّلة.
 */
class LocalContextRetriever(
    private val bookDao: BookDao,
    private val webSourceDao: WebSourceDao,
    private val protocolDao: ProtocolDao
) {

    companion object {
        const val TOP_K_HITS = 3
        private const val FTS_CANDIDATE_LIMIT = 24
    }

    suspend fun retrieveContext(
        queryText: String,
        selectedBookIds: List<Long> = emptyList(),
        selectedWebSourceIds: List<Long> = emptyList(),
        topK: Int = TOP_K_HITS
    ): SessionContextBundle = withContext(Dispatchers.IO) {
        val activeProtocols = protocolDao.getEnabledProtocols()
        val keywords = ArabicTextNormalizer.extractKeywords(queryText, maxKeywords = 12)

        val isScoped = selectedBookIds.isNotEmpty() || selectedWebSourceIds.isNotEmpty()
        val scopeDescription = buildScopeDescription(selectedBookIds, selectedWebSourceIds)

        if (keywords.isEmpty()) {
            return@withContext SessionContextBundle(
                hits = emptyList(),
                activeProtocols = activeProtocols,
                isScopedToSelection = isScoped,
                scopeDescription = scopeDescription,
                extractedKeywords = emptyList()
            )
        }

        val ftsQuery = ArabicTextNormalizer.buildFtsQuery(keywords, useOr = true)
        if (ftsQuery.isBlank()) {
            return@withContext SessionContextBundle(
                hits = emptyList(),
                activeProtocols = activeProtocols,
                isScopedToSelection = isScoped,
                scopeDescription = scopeDescription,
                extractedKeywords = keywords
            )
        }

        val scoredHits = mutableListOf<KnowledgeHit>()

        // 1. البحث في الكتب والدواوين المحلية
        val shouldSearchBooks = !isScoped || selectedBookIds.isNotEmpty()
        if (shouldSearchBooks) {
            val bookChunks = runCatching {
                if (isScoped) {
                    bookDao.searchBookChunksInBooks(ftsQuery, selectedBookIds, FTS_CANDIDATE_LIMIT)
                } else {
                    bookDao.searchAllBookChunks(ftsQuery, FTS_CANDIDATE_LIMIT)
                }
            }.getOrDefault(emptyList())

            if (bookChunks.isNotEmpty()) {
                val bookIds = bookChunks.map { it.bookId }.distinct()
                val titleByBookId = bookDao.getBooksByIds(bookIds).associate { it.id to it.title }
                for (chunk in bookChunks) {
                    val score = scoreNormalizedContent(chunk.normalizedContent, keywords)
                    if (score > 0) {
                        scoredHits.add(
                            KnowledgeHit(
                                sourceType = RetrievalSourceType.BOOK,
                                sourceId = chunk.bookId,
                                sourceTitle = titleByBookId[chunk.bookId] ?: "كتاب محلي",
                                chunkIndex = chunk.chunkIndex,
                                originalContent = chunk.originalContent,
                                relevanceScore = score
                            )
                        )
                    }
                }
            }
        }

        // 2. البحث في الروابط والمقالات المستخلصة
        val shouldSearchWeb = !isScoped || selectedWebSourceIds.isNotEmpty()
        if (shouldSearchWeb) {
            val webChunks = runCatching {
                if (isScoped) {
                    webSourceDao.searchWebChunksInSources(
                        ftsQuery,
                        selectedWebSourceIds,
                        FTS_CANDIDATE_LIMIT
                    )
                } else {
                    webSourceDao.searchAllWebChunks(ftsQuery, FTS_CANDIDATE_LIMIT)
                }
            }.getOrDefault(emptyList())

            if (webChunks.isNotEmpty()) {
                val sourceIds = webChunks.map { it.webSourceId }.distinct()
                val titleByWebId = webSourceDao.getWebSourcesByIds(sourceIds)
                    .associate { it.id to it.title }
                for (chunk in webChunks) {
                    val score = scoreNormalizedContent(chunk.normalizedContent, keywords)
                    if (score > 0) {
                        scoredHits.add(
                            KnowledgeHit(
                                sourceType = RetrievalSourceType.WEB,
                                sourceId = chunk.webSourceId,
                                sourceTitle = titleByWebId[chunk.webSourceId] ?: "مقال ويب",
                                chunkIndex = chunk.chunkIndex,
                                originalContent = chunk.originalContent,
                                relevanceScore = score
                            )
                        )
                    }
                }
            }
        }

        val topHits = scoredHits
            .sortedByDescending { it.relevanceScore }
            .distinctBy { "${it.sourceType.name}:${it.sourceId}:${it.chunkIndex}" }
            .take(topK)

        SessionContextBundle(
            hits = topHits,
            activeProtocols = activeProtocols,
            isScopedToSelection = isScoped,
            scopeDescription = scopeDescription,
            extractedKeywords = keywords
        )
    }

    /**
     * يحسب درجة الصلة بمزج تغطية الكلمات المفتاحية الفريدة (وزن أعلى) مع تكرارها داخل المقطع.
     */
    private fun scoreNormalizedContent(normalizedContent: String, keywords: List<String>): Int {
        if (normalizedContent.isBlank()) return 0
        val tokens = normalizedContent.split(' ')
        var distinctMatches = 0
        var totalHits = 0

        for (keyword in keywords) {
            var keywordOccurrences = 0
            for (token in tokens) {
                if (token == keyword || (keyword.length >= 3 && token.startsWith(keyword))) {
                    keywordOccurrences++
                }
            }
            if (keywordOccurrences > 0) {
                distinctMatches++
                totalHits += keywordOccurrences.coerceAtMost(6)
            }
        }

        return (distinctMatches * 10) + totalHits
    }

    private fun buildScopeDescription(
        selectedBookIds: List<Long>,
        selectedWebSourceIds: List<Long>
    ): String {
        val booksCount = selectedBookIds.size
        val webCount = selectedWebSourceIds.size
        return when {
            booksCount == 0 && webCount == 0 -> "كامل المكتبة المعرفية (تلقائي)"
            booksCount > 0 && webCount > 0 -> "مصادر محددة ($booksCount كتب/دواوين و $webCount روابط)"
            booksCount > 0 -> "كتب محددة ($booksCount كتب/دواوين)"
            else -> "روابط محددة ($webCount روابط)"
        }
    }
}
