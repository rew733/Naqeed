package com.dialectical.council.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * عميل OkHttp + Server-Sent Events (SSE) للتدفق اللحظي عبر OpenRouter API.
 * يدعم تخصيص نموذج مختلف لكل وكيل والمقاطعة الفورية (Instant Abort) مع حفظ ما وُلِّد جزئياً.
 */
class OpenRouterSseClient {

    companion object {
        private const val CHAT_COMPLETIONS_URL = "https://openrouter.ai/api/v1/chat/completions"
        private const val AUTH_KEY_URL = "https://openrouter.ai/api/v1/auth/key"
        private const val APP_REFERER = "https://dialectical-council.local"
        private const val APP_TITLE = "Dialectical Council Poetic Lab"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // بدون مهلة قراءة ثابتة لدعم البث الطويل SSE
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val eventSourceFactory: EventSource.Factory = EventSources.createFactory(okHttpClient)
    private val activeEventSource = AtomicReference<EventSource?>(null)
    private val manualCancelRequested = AtomicBoolean(false)

    fun cancelActiveStream() {
        manualCancelRequested.set(true)
        activeEventSource.getAndSet(null)?.cancel()
    }

    fun streamCompletion(
        apiKey: String,
        modelId: String,
        messages: List<OpenRouterChatMessage>,
        temperature: Double = 0.72,
        maxTokens: Int = 700
    ): Flow<SseStreamEvent> = callbackFlow {
        val cleanApiKey = apiKey.trim()
        if (cleanApiKey.isEmpty()) {
            trySend(
                SseStreamEvent.Error(
                    message = "لم يتم إدخال مفتاح OpenRouter API بعد. أضفه من تبويب «المحرك».",
                    partialText = ""
                )
            )
            close()
            return@callbackFlow
        }

        manualCancelRequested.set(false)
        val completedOrFailed = AtomicBoolean(false)
        val accumulated = StringBuilder()

        val payload = OpenRouterChatRequest(
            model = modelId.trim(),
            messages = messages,
            stream = true,
            temperature = temperature,
            maxTokens = maxTokens
        )

        val request = Request.Builder()
            .url(CHAT_COMPLETIONS_URL)
            .addHeader("Authorization", "Bearer $cleanApiKey")
            .addHeader("HTTP-Referer", APP_REFERER)
            .addHeader("X-Title", APP_TITLE)
            .addHeader("Accept", "text/event-stream")
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val listener = object : EventSourceListener() {
            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String
            ) {
                val trimmed = data.trim()
                if (trimmed.isEmpty()) return

                if (trimmed == "[DONE]") {
                    if (completedOrFailed.compareAndSet(false, true)) {
                        activeEventSource.compareAndSet(eventSource, null)
                        trySend(SseStreamEvent.Completed(accumulated.toString().trim()))
                        close()
                    }
                    return
                }

                val chunk = runCatching {
                    json.decodeFromString<OpenRouterStreamChunk>(trimmed)
                }.getOrNull() ?: return

                val apiError = chunk.error?.message
                if (!apiError.isNullOrBlank()) {
                    if (completedOrFailed.compareAndSet(false, true)) {
                        activeEventSource.compareAndSet(eventSource, null)
                        trySend(
                            SseStreamEvent.Error(
                                message = "خطأ من OpenRouter: $apiError",
                                partialText = accumulated.toString().trim()
                            )
                        )
                        close()
                    }
                    return
                }

                val deltaText = chunk.choices.firstOrNull()?.delta?.content
                if (!deltaText.isNullOrEmpty()) {
                    accumulated.append(deltaText)
                    trySend(SseStreamEvent.Delta(deltaText, accumulated.toString()))
                }
            }

            override fun onClosed(eventSource: EventSource) {
                activeEventSource.compareAndSet(eventSource, null)
                if (completedOrFailed.compareAndSet(false, true)) {
                    val text = accumulated.toString().trim()
                    if (manualCancelRequested.get()) {
                        trySend(SseStreamEvent.Cancelled(text))
                    } else if (text.isNotEmpty()) {
                        trySend(SseStreamEvent.Completed(text))
                    } else {
                        trySend(
                            SseStreamEvent.Error(
                                message = "أُغلق البث قبل استلام ردّ من النموذج.",
                                partialText = ""
                            )
                        )
                    }
                    close()
                }
            }

            override fun onFailure(
                eventSource: EventSource,
                t: Throwable?,
                response: Response?
            ) {
                activeEventSource.compareAndSet(eventSource, null)
                if (completedOrFailed.compareAndSet(false, true)) {
                    val partial = accumulated.toString().trim()
                    if (manualCancelRequested.get()) {
                        trySend(SseStreamEvent.Cancelled(partial))
                    } else {
                        val arabicError = mapFailureToArabicMessage(response, t, modelId)
                        trySend(SseStreamEvent.Error(message = arabicError, partialText = partial))
                    }
                    close()
                }
            }
        }

        val eventSource = eventSourceFactory.newEventSource(request, listener)
        activeEventSource.set(eventSource)

        awaitClose {
            activeEventSource.compareAndSet(eventSource, null)
            eventSource.cancel()
        }
    }.flowOn(Dispatchers.IO)

    /**
     * اختبار صلاحية مفتاح OpenRouter API الفعلي من تبويب الإعدادات.
     */
    suspend fun testConnection(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalArgumentException("يرجى إدخال مفتاح OpenRouter أولاً.")
            }

            val testClient = okHttpClient.newBuilder()
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(AUTH_KEY_URL)
                .addHeader("Authorization", "Bearer $cleanKey")
                .addHeader("HTTP-Referer", APP_REFERER)
                .addHeader("X-Title", APP_TITLE)
                .get()
                .build()

            testClient.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        when (response.code) {
                            401, 403 -> "مفتاح OpenRouter غير صالح أو منتهي الصلاحية (${response.code})."
                            429 -> "تم تجاوز حد الطلبات مؤقتاً (429)."
                            else -> "تعذر التحقق من المفتاح (رمز HTTP ${response.code})."
                        }
                    )
                }

                val parsed = runCatching {
                    json.decodeFromString<OpenRouterAuthKeyResponse>(bodyString)
                }.getOrNull()

                val label = parsed?.data?.label?.takeIf { it.isNotBlank() } ?: "مفتاح فعّال"
                "الاتصال ناجح — المفتاح صالح ($label)."
            }
        }
    }

    private fun mapFailureToArabicMessage(
        response: Response?,
        throwable: Throwable?,
        modelId: String
    ): String {
        val code = response?.code
        val serverBody = runCatching { response?.body?.string().orEmpty() }.getOrDefault("")
        val parsedServerError = runCatching {
            json.decodeFromString<OpenRouterStreamChunk>(serverBody).error?.message
        }.getOrNull()

        return when (code) {
            401 -> "مفتاح OpenRouter غير صالح أو غير مصرح به (401)."
            402 -> "الرصيد غير كافٍ في حساب OpenRouter لهذا النموذج (402)."
            404 -> "معرّف النموذج غير موجود في OpenRouter: $modelId (404)."
            429 -> "تم تجاوز معدل الطلبات المسموح على OpenRouter (429)؛ حاول بعد لحظات."
            in 500..599 -> "عطل مؤقت في خادم OpenRouter ($code)؛ أعد المحاولة."
            else -> parsedServerError
                ?: throwable?.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "تعذر إكمال البث الحي مع OpenRouter؛ تحقق من الاتصال بالإنترنت."
        }
    }
}
