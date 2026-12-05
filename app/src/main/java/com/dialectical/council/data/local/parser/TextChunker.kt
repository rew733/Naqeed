package com.dialectical.council.data.local.parser

import com.dialectical.council.domain.rag.ArabicTextNormalizer

data class TextChunk(
    val chunkIndex: Int,
    val wordCount: Int,
    val originalContent: String,
    val normalizedContent: String
)

/**
 * خوارزمية تقطيع النصوص إلى مقاطع بحجم 500 كلمة مع تداخل 50 كلمة،
 * مع الحفاظ التام على فواصل الأسطر الشعرية والتشكيل العربي الأصلي.
 */
object TextChunker {

    const val DEFAULT_CHUNK_SIZE_WORDS = 500
    const val DEFAULT_OVERLAP_WORDS = 50

    private val whitespaceRegex = Regex("\\s+")

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(whitespaceRegex).count { it.isNotEmpty() }
    }

    fun chunkText(
        rawText: String,
        chunkSizeWords: Int = DEFAULT_CHUNK_SIZE_WORDS,
        overlapWords: Int = DEFAULT_OVERLAP_WORDS
    ): List<TextChunk> {
        val cleaned = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        val safeChunkSize = chunkSizeWords.coerceAtLeast(50)
        val safeOverlap = overlapWords.coerceIn(0, safeChunkSize / 2)

        // تفكيك النص إلى وحدات أسطر مع عدد كلمات كل سطر لتفادي بتر بيت شعري في منتصفه
        val lines = cleaned
            .split('\n')
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) return emptyList()

        // تقسيم أي سطر ضخم جداً يتجاوز حد المقطع حتى لا يتعطل التقطيع
        val atomicUnits = mutableListOf<Pair<String, Int>>()
        for (line in lines) {
            val words = line.trim().split(whitespaceRegex).filter { it.isNotEmpty() }
            if (words.size <= safeChunkSize) {
                atomicUnits.add(line.trim() to words.size)
            } else {
                var start = 0
                val step = (safeChunkSize - safeOverlap).coerceAtLeast(1)
                while (start < words.size) {
                    val end = (start + safeChunkSize).coerceAtMost(words.size)
                    val slice = words.subList(start, end).joinToString(" ")
                    atomicUnits.add(slice to (end - start))
                    if (end == words.size) break
                    start += step
                }
            }
        }

        val chunks = mutableListOf<TextChunk>()
        var unitCursor = 0
        var chunkIndex = 0

        while (unitCursor < atomicUnits.size) {
            val currentLines = mutableListOf<String>()
            var currentWordCount = 0
            var endCursor = unitCursor

            while (endCursor < atomicUnits.size) {
                val (unitText, unitWords) = atomicUnits[endCursor]
                if (currentWordCount > 0 && currentWordCount + unitWords > safeChunkSize) {
                    break
                }
                currentLines.add(unitText)
                currentWordCount += unitWords
                endCursor++
            }

            val originalChunk = currentLines.joinToString("\n").trim()
            if (originalChunk.isNotEmpty()) {
                chunks.add(
                    TextChunk(
                        chunkIndex = chunkIndex++,
                        wordCount = currentWordCount,
                        originalContent = originalChunk,
                        normalizedContent = ArabicTextNormalizer.normalizeForSearch(originalChunk)
                    )
                )
            }

            if (endCursor >= atomicUnits.size) break

            // التراجع بمقدار التداخل المطلوب (50 كلمة تقريباً) مع ضمان التقدم للأمام دائماً
            var overlapAccumulated = 0
            var backtrackCursor = endCursor - 1
            while (backtrackCursor > unitCursor && overlapAccumulated < safeOverlap) {
                overlapAccumulated += atomicUnits[backtrackCursor].second
                backtrackCursor--
            }
            val nextStart = (backtrackCursor + 1).coerceIn(unitCursor + 1, endCursor)
            unitCursor = nextStart
        }

        return chunks
    }
}
