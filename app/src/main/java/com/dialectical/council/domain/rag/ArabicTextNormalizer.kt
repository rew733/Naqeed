package com.dialectical.council.domain.rag

/**
 * مُطبّع النص العربي المخصص لفهرسة وبحث FTS4 بدقة عالية،
 * مع الإبقاء التام على النص الأصلي المشكول في حقول العرض والحقن الشعري.
 */
object ArabicTextNormalizer {

    private val diacriticsAndTatweelRegex = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val nonWordRegex = Regex("[^\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FFa-zA-Z0-9\\s]+")
    private val multiWhitespaceRegex = Regex("\\s+")

    private val stopWords: Set<String> = setOf(
        // كلمات توقف عربية شائعة (بصيغتها المطبّعة)
        "في", "من", "الي", "علي", "عن", "مع", "ان", "انا", "انت", "انتي", "انتم",
        "هو", "هي", "هم", "هن", "نحن", "هذا", "هذه", "هؤلاء", "ذلك", "تلك", "التي",
        "الذي", "الذين", "اللواتي", "ما", "لا", "لم", "لن", "قد", "لقد", "كان", "كانت",
        "يكون", "تكون", "ليس", "ليست", "او", "ام", "ثم", "بل", "لكن", "ولكن", "كما",
        "مثل", "كل", "بعض", "غير", "سوي", "بين", "عند", "منذ", "حتي", "حيث", "اذا",
        "لو", "لولا", "كي", "لكي", "فقط", "ايضا", "جدا", "هنا", "هناك", "الان", "بعد",
        "قبل", "فوق", "تحت", "امام", "خلف", "حول", "دون", "بدون", "نحو", "ضد", "عبر",
        "خلال", "ضمن", "لدي", "لديه", "بها", "به", "بهم", "فيها", "فيه", "منها", "منه",
        "عليها", "عليه", "اليها", "اليه", "انها", "انه", "انهم", "اننا", "التي", "الذي",
        // English common stop words
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
        "have", "has", "had", "not", "but", "you", "your", "into", "about", "their"
    )

    fun normalizeForSearch(input: String): String {
        if (input.isBlank()) return ""

        val stripped = diacriticsAndTatweelRegex.replace(input, "")
        val unified = buildString(stripped.length) {
            for (ch in stripped) {
                append(
                    when (ch) {
                        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                        'ة' -> 'ه'
                        'ى' -> 'ي'
                        'ؤ' -> 'و'
                        'ئ' -> 'ي'
                        else -> ch.lowercaseChar()
                    }
                )
            }
        }

        return nonWordRegex.replace(unified, " ")
            .replace(multiWhitespaceRegex, " ")
            .trim()
    }

    fun extractKeywords(input: String, maxKeywords: Int = 12): List<String> {
        val normalized = normalizeForSearch(input)
        if (normalized.isBlank()) return emptyList()

        val frequencies = LinkedHashMap<String, Int>()
        for (rawToken in normalized.split(' ')) {
            val token = rawToken.trim()
            if (token.length < 2) continue
            if (token in stopWords) continue

            // إزالة أل التعريف عند الاستخراج لتوسيع التطابق الدلالي إن بقي الجذر كافياً
            val canonical = if (token.startsWith("ال") && token.length >= 5) {
                token.removePrefix("ال")
            } else {
                token
            }
            if (canonical in stopWords) continue

            frequencies[canonical] = (frequencies[canonical] ?: 0) + 1
            if (canonical != token) {
                frequencies[token] = (frequencies[token] ?: 0) + 1
            }
        }

        return frequencies.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .distinct()
            .take(maxKeywords)
    }

    /**
     * يبني استعلام SQLite FTS4 آمن من الرموز المطبّعة.
     */
    fun buildFtsQuery(keywords: List<String>, useOr: Boolean = true): String {
        val sanitized = keywords
            .map { token -> nonWordRegex.replace(token, "").trim() }
            .filter { it.length >= 2 }
            .distinct()
            .map { token -> if (token.length >= 3) "$token*" else token }

        if (sanitized.isEmpty()) return ""
        val separator = if (useOr) " OR " else " "
        return sanitized.joinToString(separator)
    }
}
