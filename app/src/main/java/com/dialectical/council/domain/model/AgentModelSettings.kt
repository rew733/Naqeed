package com.dialectical.council.domain.model

enum class InferenceProviderMode(
    val storageKey: String,
    val arabicLabel: String,
    val shortStageLabel: String,
    val badgeText: String
) {
    CLOUD_OPENROUTER(
        storageKey = "CLOUD_OPENROUTER",
        arabicLabel = "OpenRouter مجاني",
        shortStageLabel = "OpenRouter مجاني",
        badgeText = "تلقائي :free"
    ),
    CLOUD_GEMINI_FREE(
        storageKey = "CLOUD_GEMINI_FREE",
        arabicLabel = "Gemini مجاني",
        shortStageLabel = "Gemini مجاني",
        badgeText = "AI Studio مجاني"
    ),
    CLOUD_GROQ_FREE(
        storageKey = "CLOUD_GROQ_FREE",
        arabicLabel = "Groq مجاني",
        shortStageLabel = "Groq مجاني",
        badgeText = "سريع 70B مجاني"
    ),
    LOCAL_TERMUX(
        storageKey = "LOCAL_TERMUX",
        arabicLabel = "محلي (Termux)",
        shortStageLabel = "محلي: Termux",
        badgeText = "بدون إنترنت"
    );

    companion object {
        fun fromKey(key: String?): InferenceProviderMode =
            entries.firstOrNull { it.storageKey == key } ?: CLOUD_OPENROUTER
    }
}

data class FreeRemoteModelInfo(
    val id: String,
    val displayName: String,
    val contextLength: Int? = null
)

data class AgentModelSettings(
    val providerMode: InferenceProviderMode = InferenceProviderMode.CLOUD_OPENROUTER,
    // إعدادات OpenRouter (تُحفظ كما هي مع افتراضي مجاني تلقائي openrouter/free)
    val defaultModelId: String = DEFAULT_OPENROUTER_FREE_MODEL,
    val structuralModelOverride: String = "",
    val existentialModelOverride: String = "",
    val phenomenologicalModelOverride: String = "",
    val synthesizerModelOverride: String = "",
    // إعدادات Google Gemini المجاني (AI Studio)
    val geminiModelId: String = DEFAULT_GEMINI_FREE_MODEL,
    // إعدادات Groq المجاني
    val groqModelId: String = DEFAULT_GROQ_FREE_MODEL,
    // إعدادات الخادم المحلي (Termux / OpenAI-compatible)
    val localServerUrl: String = DEFAULT_LOCAL_SERVER_URL,
    val localModelName: String = DEFAULT_LOCAL_MODEL_NAME,
    // وضع التعمّق الافتراضي
    val deepAnalysisModeDefault: Boolean = false
) {
    fun resolveModelFor(role: AgentRole): String {
        return when (providerMode) {
            InferenceProviderMode.LOCAL_TERMUX ->
                localModelName.trim().ifBlank { DEFAULT_LOCAL_MODEL_NAME }

            InferenceProviderMode.CLOUD_GEMINI_FREE ->
                geminiModelId.trim().ifBlank { DEFAULT_GEMINI_FREE_MODEL }

            InferenceProviderMode.CLOUD_GROQ_FREE ->
                groqModelId.trim().ifBlank { DEFAULT_GROQ_FREE_MODEL }

            InferenceProviderMode.CLOUD_OPENROUTER -> {
                val override = when (role) {
                    AgentRole.STRUCTURAL_DISSECTOR -> structuralModelOverride
                    AgentRole.EXISTENTIAL_REBEL -> existentialModelOverride
                    AgentRole.PHENOMENOLOGICAL_GUARDIAN -> phenomenologicalModelOverride
                    AgentRole.DIALECTICAL_SYNTHESIZER -> synthesizerModelOverride
                }.trim()
                override.ifBlank { defaultModelId.trim().ifBlank { DEFAULT_OPENROUTER_FREE_MODEL } }
            }
        }
    }

    fun resolvedLocalEndpointUrl(): String {
        val raw = localServerUrl.trim().ifBlank { DEFAULT_LOCAL_SERVER_URL }
        return if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        ) {
            raw
        } else {
            "http://$raw"
        }
    }

    fun isLikelyPaidOpenRouterModel(modelId: String = defaultModelId): Boolean {
        val trimmed = modelId.trim()
        if (trimmed.isEmpty()) return false
        return trimmed != DEFAULT_OPENROUTER_FREE_MODEL && !trimmed.endsWith(":free", ignoreCase = true)
    }

    companion object {
        const val DEFAULT_OPENROUTER_FREE_MODEL = "openrouter/free"
        const val DEFAULT_OPENROUTER_MODEL = DEFAULT_OPENROUTER_FREE_MODEL
        const val DEFAULT_GEMINI_FREE_MODEL = "gemini-2.5-flash"
        const val DEFAULT_GROQ_FREE_MODEL = "llama-3.3-70b-versatile"
        const val DEFAULT_LOCAL_SERVER_URL = "http://127.0.0.1:8080/v1/chat/completions"
        const val DEFAULT_LOCAL_MODEL_NAME = "local"
    }
}
