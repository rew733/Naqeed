package com.dialectical.council.domain.model

enum class AgentRole(
    val storageKey: String,
    val arabicName: String,
    val subtitle: String,
    val accentHex: Long
) {
    STRUCTURAL_DISSECTOR(
        storageKey = "STRUCTURAL_DISSECTOR",
        arabicName = "المُشرِّح البنيوي",
        subtitle = "النظم والسبك والبنية",
        accentHex = 0xFF5B9BD5
    ),
    EXISTENTIAL_REBEL(
        storageKey = "EXISTENTIAL_REBEL",
        arabicName = "المتمرد الوجودي",
        subtitle = "الانزياح وهدم المألوف",
        accentHex = 0xFFE05A47
    ),
    PHENOMENOLOGICAL_GUARDIAN(
        storageKey = "PHENOMENOLOGICAL_GUARDIAN",
        arabicName = "الحارس الحسي",
        subtitle = "الجسد والمكان والنبض",
        accentHex = 0xFF4EA885
    ),
    DIALECTICAL_SYNTHESIZER(
        storageKey = "DIALECTICAL_SYNTHESIZER",
        arabicName = "القاضي الجدلي",
        subtitle = "الخلاصة الثالثة والتركيب",
        accentHex = 0xFFD4AF37
    );

    companion object {
        val debatingTriad: List<AgentRole> = listOf(
            STRUCTURAL_DISSECTOR,
            EXISTENTIAL_REBEL,
            PHENOMENOLOGICAL_GUARDIAN
        )

        fun fromKey(key: String?): AgentRole? = entries.firstOrNull { it.storageKey == key }
    }
}

enum class MessageRole(val storageKey: String) {
    USER_POET("USER_POET"),
    STRUCTURAL_DISSECTOR("STRUCTURAL_DISSECTOR"),
    EXISTENTIAL_REBEL("EXISTENTIAL_REBEL"),
    PHENOMENOLOGICAL_GUARDIAN("PHENOMENOLOGICAL_GUARDIAN"),
    DIALECTICAL_SYNTHESIZER("DIALECTICAL_SYNTHESIZER");

    fun toAgentRoleOrNull(): AgentRole? = AgentRole.fromKey(storageKey)

    companion object {
        fun fromAgentRole(role: AgentRole): MessageRole = when (role) {
            AgentRole.STRUCTURAL_DISSECTOR -> STRUCTURAL_DISSECTOR
            AgentRole.EXISTENTIAL_REBEL -> EXISTENTIAL_REBEL
            AgentRole.PHENOMENOLOGICAL_GUARDIAN -> PHENOMENOLOGICAL_GUARDIAN
            AgentRole.DIALECTICAL_SYNTHESIZER -> DIALECTICAL_SYNTHESIZER
        }

        fun fromKey(key: String): MessageRole =
            entries.firstOrNull { it.storageKey == key } ?: USER_POET
    }
}
