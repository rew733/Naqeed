package com.dialectical.council.domain.rag

import com.dialectical.council.data.local.db.entity.ProtocolEntity

enum class RetrievalSourceType(val arabicLabel: String) {
    BOOK("كتاب/ديوان"),
    WEB("مرجع ويب")
}

data class KnowledgeHit(
    val sourceType: RetrievalSourceType,
    val sourceId: Long,
    val sourceTitle: String,
    val chunkIndex: Int,
    val originalContent: String,
    val relevanceScore: Int
)

data class SessionContextBundle(
    val hits: List<KnowledgeHit>,
    val activeProtocols: List<ProtocolEntity>,
    val isScopedToSelection: Boolean,
    val scopeDescription: String,
    val extractedKeywords: List<String>
)
