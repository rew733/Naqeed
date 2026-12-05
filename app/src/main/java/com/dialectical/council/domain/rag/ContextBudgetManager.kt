package com.dialectical.council.domain.rag

import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.MessageRole

data class ManagedDialogueHistory(
    val compressedEarlierSummary: String,
    val recentMessages: List<DialecticalMessageEntity>
)

/**
 * مدير ميزانية السياق (ContextBudgetManager).
 * يضمن بقاء الـ Prompt مركزاً ومتوازناً دون المساس بدستور الشخصية أو البروتوكولات أو مسودة القصيدة.
 */
object ContextBudgetManager {

    private const val MAX_WORDS_PER_KNOWLEDGE_HIT = 380
    private const val LOCAL_SLIM_WORDS_PER_HIT = 150
    private const val FULL_RECENT_ROUNDS_TO_KEEP = 2
    private const val LOCAL_SLIM_RECENT_ROUNDS = 1
    private const val SUMMARY_SNIPPET_WORDS = 36

    private val whitespaceRegex = Regex("\\s+")

    fun trimHitsToBudget(hits: List<KnowledgeHit>, localSlimMode: Boolean = false): List<KnowledgeHit> {
        val cap = if (localSlimMode) LOCAL_SLIM_WORDS_PER_HIT else MAX_WORDS_PER_KNOWLEDGE_HIT
        return hits.map { hit ->
            hit.copy(originalContent = trimWordsPreservingLines(hit.originalContent, cap))
        }
    }

    fun manageHistory(
        messages: List<DialecticalMessageEntity>,
        localSlimMode: Boolean = false
    ): ManagedDialogueHistory {
        if (messages.isEmpty()) {
            return ManagedDialogueHistory(compressedEarlierSummary = "", recentMessages = emptyList())
        }

        val roundsToKeep = if (localSlimMode) LOCAL_SLIM_RECENT_ROUNDS else FULL_RECENT_ROUNDS_TO_KEEP
        val maxRound = messages.maxOf { it.roundIndex }
        val cutoffRound = (maxRound - roundsToKeep + 1).coerceAtLeast(1)

        val olderMessages = messages.filter { it.roundIndex < cutoffRound }
        val recentMessages = messages.filter { it.roundIndex >= cutoffRound }

        if (olderMessages.isEmpty()) {
            return ManagedDialogueHistory(compressedEarlierSummary = "", recentMessages = recentMessages)
        }

        val summaryLines = olderMessages.map { msg ->
            val speakerName = resolveSpeakerArabicName(msg.role)
            val snippet = trimWordsPreservingLines(msg.content.replace('\n', ' '), SUMMARY_SNIPPET_WORDS)
            "- [الجولة ${msg.roundIndex} | $speakerName]: $snippet"
        }

        return ManagedDialogueHistory(
            compressedEarlierSummary = summaryLines.joinToString("\n"),
            recentMessages = recentMessages
        )
    }

    fun trimWordsPreservingLines(text: String, maxWords: Int): String {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return ""
        val words = cleaned.split(whitespaceRegex)
        if (words.size <= maxWords) return cleaned

        val lines = cleaned.lines()
        val result = StringBuilder()
        var wordCounter = 0

        for (line in lines) {
            val lineWords = line.trim().split(whitespaceRegex).filter { it.isNotEmpty() }
            if (lineWords.isEmpty()) continue
            if (wordCounter + lineWords.size > maxWords) {
                val remaining = (maxWords - wordCounter).coerceAtLeast(0)
                if (remaining > 0) {
                    if (result.isNotEmpty()) result.append('\n')
                    result.append(lineWords.take(remaining).joinToString(" "))
                }
                result.append("...")
                break
            }
            if (result.isNotEmpty()) result.append('\n')
            result.append(line.trim())
            wordCounter += lineWords.size
        }

        return result.toString()
    }

    private fun resolveSpeakerArabicName(roleKey: String): String {
        val role = MessageRole.fromKey(roleKey)
        return when (role) {
            MessageRole.USER_POET -> "الشاعر"
            else -> AgentRole.fromKey(role.storageKey)?.arabicName ?: "وكيل"
        }
    }
}
