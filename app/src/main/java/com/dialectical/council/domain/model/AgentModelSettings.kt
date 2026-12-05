package com.dialectical.council.domain.model

data class AgentModelSettings(
    val defaultModelId: String = DEFAULT_OPENROUTER_MODEL,
    val structuralModelOverride: String = "",
    val existentialModelOverride: String = "",
    val phenomenologicalModelOverride: String = "",
    val synthesizerModelOverride: String = "",
    val deepAnalysisModeDefault: Boolean = false
) {
    fun resolveModelFor(role: AgentRole): String {
        val override = when (role) {
            AgentRole.STRUCTURAL_DISSECTOR -> structuralModelOverride
            AgentRole.EXISTENTIAL_REBEL -> existentialModelOverride
            AgentRole.PHENOMENOLOGICAL_GUARDIAN -> phenomenologicalModelOverride
            AgentRole.DIALECTICAL_SYNTHESIZER -> synthesizerModelOverride
        }.trim()
        return override.ifBlank { defaultModelId.trim().ifBlank { DEFAULT_OPENROUTER_MODEL } }
    }

    companion object {
        const val DEFAULT_OPENROUTER_MODEL = "anthropic/claude-3.7-sonnet"
    }
}
