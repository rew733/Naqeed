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
    val message: OpenRouterMessageContent? = null,
    @SerialName("finish_reason")
    val finishReason: String? = null
)

@Serializable
data class OpenRouterDelta(
    val content: String? = null
)

@Serializable
data class OpenRouterMessageContent(
    val role: String? = null,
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

@Serializable
data class OpenRouterModelsListResponse(
    val data: List<OpenRouterModelCatalogEntry> = emptyList()
)

@Serializable
data class OpenRouterModelCatalogEntry(
    val id: String = "",
    val name: String? = null,
    @SerialName("context_length")
    val contextLength: Int? = null,
    val pricing: OpenRouterModelPricing? = null
)

@Serializable
data class OpenRouterModelPricing(
    val prompt: String? = null,
    val completion: String? = null
)

@Serializable
data class OpenAiModelsListResponse(
    val data: List<OpenAiModelEntry> = emptyList()
)

@Serializable
data class OpenAiModelEntry(
    val id: String = ""
)

sealed interface SseStreamEvent {
    data class Delta(val text: String, val accumulated: String) : SseStreamEvent
    data class Completed(val fullText: String) : SseStreamEvent
    data class Cancelled(val partialText: String) : SseStreamEvent
    data class Error(val message: String, val partialText: String) : SseStreamEvent
}
