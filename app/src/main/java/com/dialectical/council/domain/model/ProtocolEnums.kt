package com.dialectical.council.domain.model

enum class ProtocolScope(val storageKey: String, val arabicLabel: String) {
    ALL("ALL", "جميع الوكلاء"),
    STRUCTURAL_DISSECTOR("STRUCTURAL_DISSECTOR", "المُشرِّح البنيوي"),
    EXISTENTIAL_REBEL("EXISTENTIAL_REBEL", "المتمرد الوجودي"),
    PHENOMENOLOGICAL_GUARDIAN("PHENOMENOLOGICAL_GUARDIAN", "الحارس الحسي"),
    DIALECTICAL_SYNTHESIZER("DIALECTICAL_SYNTHESIZER", "القاضي الجدلي");

    fun appliesTo(agentRole: AgentRole): Boolean =
        this == ALL || this.storageKey == agentRole.storageKey

    companion object {
        fun fromKey(key: String): ProtocolScope =
            entries.firstOrNull { it.storageKey == key } ?: ALL
    }
}

enum class ProtocolStrictness(val storageKey: String, val arabicLabel: String) {
    MANDATORY("MANDATORY", "إلزامي"),
    ADVISORY("ADVISORY", "إرشادي");

    companion object {
        fun fromKey(key: String): ProtocolStrictness =
            entries.firstOrNull { it.storageKey == key } ?: MANDATORY
    }
}

enum class BookFileType(val storageKey: String) {
    PDF("PDF"),
    TXT("TXT"),
    MD("MD");

    companion object {
        fun fromExtension(extension: String): BookFileType? = when (extension.lowercase().trim()) {
            "pdf" -> PDF
            "txt" -> TXT
            "md", "markdown" -> MD
            else -> null
        }

        fun fromKey(key: String): BookFileType =
            entries.firstOrNull { it.storageKey == key } ?: TXT
    }
}

enum class QuoteSourceType(val storageKey: String, val arabicLabel: String) {
    AGENT_MESSAGE("AGENT_MESSAGE", "ردّ فيلسوف"),
    BOOK_EXCERPT("BOOK_EXCERPT", "مقتطف ديوان/كتاب"),
    WEB_SOURCE("WEB_SOURCE", "مرجع ويب"),
    POET_LINE("POET_LINE", "بيت شعري");

    companion object {
        fun fromKey(key: String): QuoteSourceType =
            entries.firstOrNull { it.storageKey == key } ?: POET_LINE
    }
}

enum class CouncilPhase(val storageKey: String, val arabicLabel: String) {
    IDLE("IDLE", "جاهز للمختبر"),
    DISSECTION("DISSECTION", "التفكيك الأولي"),
    CLASH("CLASH", "الالتحام والرد المتبادل"),
    AWAITING_POET("AWAITING_POET", "بانتظار تدخل الشاعر"),
    SYNTHESIS("SYNTHESIS", "مطرقة القاضي الجدلي"),
    COMPLETED("COMPLETED", "مكتملة");

    companion object {
        fun fromKey(key: String): CouncilPhase =
            entries.firstOrNull { it.storageKey == key } ?: IDLE
    }
}
