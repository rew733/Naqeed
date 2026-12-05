package com.dialectical.council.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenRouterChatMessage(
    val role: String,
    val content: String
)

@Serializable
data class OpenRouterChatRequest(
    val model: String,
    val messages: List<OpenRouterChatMessage>,
    val stream: Boolean = true,
    val temperature: Double = 0.72,
    @SerialName("max_tokens")
    val maxTokens: Int = 700
)

@Serializable
data class OpenRouterStreamChunk(
    val id: String? = null,
    val model: String? = null,
    val choices: List<OpenRouterChoice> = emptyList(),
    val error: OpenRouterErrorBody? = null
)

@Serializable
data class OpenRouterChoice(
    val delta: OpenRouterDelta? = null,
    @SerialName("finish_reason")
    val finishReason: String? = null
)

@Serializable
data class OpenRouterDelta(
    val content: String? = null
)

@Serializable
data class OpenRouterErrorBody(
    val message: String? = null,
    val code: Int? = null
)

@Serializable
data class OpenRouterAuthKeyResponse(
    val data: OpenRouterAuthKeyData? = null
)

@Serializable
data class OpenRouterAuthKeyData(
    val label: String? = null,
    val usage: Double? = null,
    val limit: Double? = null,
    @SerialName("is_free_tier")
    val isFreeTier: Boolean? = null
)

sealed interface SseStreamEvent {
    data class Delta(val text: String, val accumulated: String) : SseStreamEvent
    data class Completed(val fullText: String) : SseStreamEvent
    data class Cancelled(val partialText: String) : SseStreamEvent
    data class Error(val message: String, val partialText: String) : SseStreamEvent
}
