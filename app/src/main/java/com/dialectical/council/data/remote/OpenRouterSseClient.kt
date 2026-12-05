package com.dialectical.council.data.remote

import com.dialectical.council.domain.model.AgentModelSettings
import com.dialectical.council.domain.model.FreeRemoteModelInfo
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
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * عميل OkHttp + Server-Sent Events (SSE) الموحد للتدفق اللحظي عبر:
 * 1. OpenRouter (النماذج المجانية :free و openrouter/free + المخصصة)
 * 2. Google Gemini API المجاني (عبر نقطة OpenAI-compatible الرسمية)
 * 3. Groq API المجاني فائق السرعة
 * 4. الخادم المحلي (Termux llama-server / Ollama) بدون مفتاح API
 */
class OpenRouterSseClient {

    companion object {
        private const val OPENROUTER_CHAT_URL = "https://openrouter.ai/api/v1/chat/completions"
        private const val OPENROUTER_AUTH_KEY_URL = "https://openrouter.ai/api/v1/auth/key"
        private const val OPENROUTER_MODELS_URL = "https://openrouter.ai/api/v1/models"

        private const val GEMINI_OPENAI_CHAT_URL =
            "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
        private const val GEMINI_OPENAI_MODELS_URL =
            "https://generativelanguage.googleapis.com/v1beta/openai/models"

        private const val GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
        private const val GROQ_MODELS_URL = "https://api.groq.com/openai/v1/models"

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
    ): Flow<SseStreamEvent> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return immediateErrorFlow(
                "لم يتم إدخال مفتاح OpenRouter API بعد. أضفه من تبويب «المحرك» أو اختر مزوّداً آخر."
            )
        }
        return streamOpenAiCompatible(
            endpointUrl = OPENROUTER_CHAT_URL,
            providerLabel = "OpenRouter",
            modelId = modelId.trim().ifBlank { AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL },
            messages = messages,
            temperature = temperature,
            maxTokens = maxTokens,
            headers = mapOf(
                "Authorization" to "Bearer $cleanKey",
                "HTTP-Referer" to APP_REFERER,
                "X-Title" to APP_TITLE
            ),
            isLocalServer = false
        )
    }

    fun streamGeminiFreeCompletion(
        apiKey: String,
        modelId: String,
        messages: List<OpenRouterChatMessage>,
        temperature: Double = 0.72,
        maxTokens: Int = 700
    ): Flow<SseStreamEvent> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return immediateErrorFlow(
                "لم يتم إدخال مفتاح Google Gemini المجاني بعد. احصل عليه مجاناً من Google AI Studio وأضفه في تبويب «المحرك»."
            )
        }
        return streamOpenAiCompatible(
            endpointUrl = GEMINI_OPENAI_CHAT_URL,
            providerLabel = "Google Gemini",
            modelId = modelId.trim().ifBlank { AgentModelSettings.DEFAULT_GEMINI_FREE_MODEL },
            messages = messages,
            temperature = temperature,
            maxTokens = maxTokens,
            headers = mapOf("Authorization" to "Bearer $cleanKey"),
            isLocalServer = false
        )
    }

    fun streamGroqFreeCompletion(
        apiKey: String,
        modelId: String,
        messages: List<OpenRouterChatMessage>,
        temperature: Double = 0.72,
        maxTokens: Int = 700
    ): Flow<SseStreamEvent> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return immediateErrorFlow(
                "لم يتم إدخال مفتاح Groq المجاني بعد. احصل عليه مجاناً من console.groq.com وأضفه في تبويب «المحرك»."
            )
        }
        return streamOpenAiCompatible(
            endpointUrl = GROQ_CHAT_URL,
            providerLabel = "Groq",
            modelId = modelId.trim().ifBlank { AgentModelSettings.DEFAULT_GROQ_FREE_MODEL },
            messages = messages,
            temperature = temperature,
            maxTokens = maxTokens,
            headers = mapOf("Authorization" to "Bearer $cleanKey"),
            isLocalServer = false
        )
    }

    /**
     * بث حي متوافق مع OpenAI للخادم المحلي (مثل llama-server في Termux على 127.0.0.1:8080).
     * لا يُرسل أي ترويسة Authorization، ويدعم البث SSE مع احتياطي تلقائي لردود JSON العادية.
     */
    fun streamLocalCompletion(
        endpointUrl: String,
        modelName: String,
        messages: List<OpenRouterChatMessage>,
        temperature: Double = 0.7,
        maxTokens: Int = 550
    ): Flow<SseStreamEvent> {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.isEmpty() ||
            (!cleanUrl.startsWith("http://", ignoreCase = true) &&
                !cleanUrl.startsWith("https://", ignoreCase = true))
        ) {
            return immediateErrorFlow(
                "عنوان الخادم المحلي غير صالح. تأكد من إدخال رابط يبدأ بـ http:// في تبويب «المحرك»."
            )
        }
        return streamOpenAiCompatible(
            endpointUrl = cleanUrl,
            providerLabel = "الخادم المحلي",
            modelId = modelName.trim().ifBlank { AgentModelSettings.DEFAULT_LOCAL_MODEL_NAME },
            messages = messages,
            temperature = temperature,
            maxTokens = maxTokens,
            headers = emptyMap(),
            isLocalServer = true
        )
    }

    private fun immediateErrorFlow(message: String): Flow<SseStreamEvent> = callbackFlow {
        trySend(SseStreamEvent.Error(message = message, partialText = ""))
        close()
        awaitClose { }
    }

    private fun streamOpenAiCompatible(
        endpointUrl: String,
        providerLabel: String,
        modelId: String,
        messages: List<OpenRouterChatMessage>,
        temperature: Double,
        maxTokens: Int,
        headers: Map<String, String>,
        isLocalServer: Boolean
    ): Flow<SseStreamEvent> = callbackFlow {
        manualCancelRequested.set(false)
        val completedOrFailed = AtomicBoolean(false)
        val accumulated = StringBuilder()

        val payload = OpenRouterChatRequest(
            model = modelId,
            messages = messages,
            stream = true,
            temperature = temperature,
            maxTokens = maxTokens
        )

        val requestBuilder = Request.Builder()
            .url(endpointUrl)
            .addHeader("Accept", "text/event-stream, application/json")
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))

        headers.forEach { (k, v) -> requestBuilder.addHeader(k, v) }
        val request = requestBuilder.build()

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
                                message = "خطأ من $providerLabel: $apiError",
                                partialText = accumulated.toString().trim()
                            )
                        )
                        close()
                    }
                    return
                }

                val deltaText = chunk.choices.firstOrNull()?.delta?.content
                    ?: chunk.choices.firstOrNull()?.message?.content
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
                                message = "أُغلق الاتصال مع $providerLabel قبل استلام رد.",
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
                        close()
                        return
                    }

                    // احتياطي تلقائي: إذا أعاد الخادم 200 OK بصيغة JSON عادية غير متدفقة بدلاً من SSE
                    if (response != null && response.isSuccessful) {
                        val bodyString = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                        val nonStreamContent = runCatching {
                            json.decodeFromString<OpenRouterStreamChunk>(bodyString)
                                .choices.firstOrNull()?.message?.content
                        }.getOrNull()
                        if (!nonStreamContent.isNullOrBlank()) {
                            trySend(SseStreamEvent.Completed(nonStreamContent.trim()))
                            close()
                            return
                        }
                    }

                    val errorMessage = if (isLocalServer) {
                        mapLocalFailureToArabicMessage(response, endpointUrl)
                    } else {
                        mapCloudFailureToArabicMessage(response, t, providerLabel, modelId)
                    }
                    trySend(SseStreamEvent.Error(message = errorMessage, partialText = partial))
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
     * جلب قائمة النماذج المجانية 100% الحية مباشرة من كتالوج OpenRouter (لا يحتاج رصيداً أو مفتاحاً).
     */
    suspend fun fetchOpenRouterFreeModels(): Result<List<FreeRemoteModelInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val client = okHttpClient.newBuilder()
                .readTimeout(20, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(OPENROUTER_MODELS_URL)
                .addHeader("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("تعذر جلب كتالوج النماذج المجانية (HTTP ${response.code}).")
                }

                val catalog = json.decodeFromString<OpenRouterModelsListResponse>(body)
                val freeList = catalog.data
                    .filter { entry ->
                        val id = entry.id.trim()
                        if (id.isEmpty()) return@filter false
                        val promptZero = entry.pricing?.prompt?.toDoubleOrNull() == 0.0
                        val completionZero = entry.pricing?.completion?.toDoubleOrNull() == 0.0
                        id == AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL ||
                            id.endsWith(":free", ignoreCase = true) ||
                            (promptZero && completionZero)
                    }
                    .map { entry ->
                        FreeRemoteModelInfo(
                            id = entry.id.trim(),
                            displayName = entry.name?.trim()?.takeIf { it.isNotEmpty() } ?: entry.id.trim(),
                            contextLength = entry.contextLength
                        )
                    }
                    .distinctBy { it.id }
                    .sortedWith(
                        compareByDescending<FreeRemoteModelInfo> {
                            it.id == AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL
                        }.thenByDescending {
                            val lower = it.id.lowercase()
                            lower.contains("qwen") || lower.contains("deepseek") ||
                                lower.contains("gemma") || lower.contains("llama") ||
                                lower.contains("gemini")
                        }.thenByDescending { it.contextLength ?: 0 }
                    )

                val withAutoRouter = if (freeList.any { it.id == AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL }) {
                    freeList
                } else {
                    listOf(
                        FreeRemoteModelInfo(
                            id = AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL,
                            displayName = "الموجّه المجاني التلقائي (openrouter/free)"
                        )
                    ) + freeList
                }

                withAutoRouter.take(35)
            }
        }
    }

    /**
     * فحص جاهزية الخادم المحلي (Termux llama-server أو أي خادم OpenAI-compatible).
     */
    suspend fun testLocalServerConnection(endpointUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawUrl = endpointUrl.trim()
            if (rawUrl.isEmpty()) {
                throw IllegalArgumentException("يرجى إدخال عنوان الخادم المحلي أولاً.")
            }
            val cleanUrl = if (rawUrl.startsWith("http://", ignoreCase = true) ||
                rawUrl.startsWith("https://", ignoreCase = true)
            ) {
                rawUrl
            } else {
                "http://$rawUrl"
            }
            val parsedUri = URI(cleanUrl)
            val scheme = parsedUri.scheme ?: "http"
            val host = parsedUri.host
                ?: throw IllegalArgumentException("عنوان الخادم غير صالح.")
            val portPart = if (parsedUri.port > 0) ":${parsedUri.port}" else ""
            val baseUrl = "$scheme://$host$portPart"

            val probeClient = okHttpClient.newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()

            val probeUrls = listOf("$baseUrl/health", "$baseUrl/v1/models")
            var lastCode: Int? = null

            for (probe in probeUrls) {
                val req = Request.Builder().url(probe).get().build()
                val reached = runCatching {
                    probeClient.newCall(req).execute().use { res ->
                        lastCode = res.code
                        res.isSuccessful
                    }
                }.getOrDefault(false)
                if (reached) {
                    return@runCatching "الخادم المحلي متصل وجاهز للعمل ($baseUrl)."
                }
            }

            if (lastCode != null) {
                throw IllegalStateException("تم الوصول إلى الخادم لكنه أعاد الرمز HTTP $lastCode؛ تحقق من جاهزية النموذج.")
            } else {
                throw IllegalStateException(
                    "تعذر الوصول إلى الخادم المحلي ($baseUrl). تأكد من تشغيل llama-server داخل Termux في الخلفية."
                )
            }
        }
    }

    /**
     * اختبار صلاحية مفتاح Google Gemini المجاني (AI Studio).
     */
    suspend fun testGeminiConnection(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalArgumentException("يرجى إدخال مفتاح Google Gemini المجاني أولاً.")
            }

            val testClient = okHttpClient.newBuilder()
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(GEMINI_OPENAI_MODELS_URL)
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()

            testClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        when (response.code) {
                            400, 401, 403 -> "مفتاح Google Gemini غير صالح أو غير مفعّل (${response.code})."
                            429 -> "تم تجاوز الحد المجاني المؤقت لـ Gemini (429)."
                            else -> "تعذر التحقق من مفتاح Gemini (HTTP ${response.code})."
                        }
                    )
                }
                val parsed = runCatching { json.decodeFromString<OpenAiModelsListResponse>(body) }.getOrNull()
                val count = parsed?.data?.size ?: 0
                "الاتصال ناجح — مفتاح Google Gemini المجاني فعّال ($count نموذج متاح)."
            }
        }
    }

    /**
     * اختبار صلاحية مفتاح Groq المجاني.
     */
    suspend fun testGroqConnection(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalArgumentException("يرجى إدخال مفتاح Groq المجاني أولاً.")
            }

            val testClient = okHttpClient.newBuilder()
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(GROQ_MODELS_URL)
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()

            testClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        when (response.code) {
                            401, 403 -> "مفتاح Groq غير صالح أو منتهي الصلاحية (${response.code})."
                            429 -> "تم تجاوز الحد المجاني المؤقت لـ Groq (429)."
                            else -> "تعذر التحقق من مفتاح Groq (HTTP ${response.code})."
                        }
                    )
                }
                val parsed = runCatching { json.decodeFromString<OpenAiModelsListResponse>(body) }.getOrNull()
                val count = parsed?.data?.size ?: 0
                "الاتصال ناجح — مفتاح Groq المجاني فعّال ($count نموذج متاح)."
            }
        }
    }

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
                .url(OPENROUTER_AUTH_KEY_URL)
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

                val tierNote = if (parsed?.data?.isFreeTier == true) "حساب مجاني — استخدم openrouter/free أو :free" else "مفتاح فعّال"
                val label = parsed?.data?.label?.takeIf { it.isNotBlank() } ?: tierNote
                "الاتصال ناجح — المفتاح صالح ($label)."
            }
        }
    }

    private fun mapLocalFailureToArabicMessage(response: Response?, cleanUrl: String): String {
        return when {
            response != null && response.code == 400 ->
                "رفض الخادم المحلي الطلب (400) — قد يكون حجم السياق تجاوز حد النموذج المحلي."
            response != null && response.code == 404 ->
                "المسار غير موجود على الخادم المحلي (404) — تحقق من الرابط: $cleanUrl"
            response != null ->
                "استجاب الخادم المحلي برمز خطأ (HTTP ${response.code})."
            else ->
                "تعذر الاتصال بالخادم المحلي ($cleanUrl). تأكد من تشغيل llama-server في Termux بالخلفية وصحة المنفذ."
        }
    }

    private fun mapCloudFailureToArabicMessage(
        response: Response?,
        throwable: Throwable?,
        providerLabel: String,
        modelId: String
    ): String {
        val code = response?.code
        val serverBody = runCatching { response?.body?.string().orEmpty() }.getOrDefault("")
        val parsedServerError = runCatching {
            json.decodeFromString<OpenRouterStreamChunk>(serverBody).error?.message
        }.getOrNull()

        return when (code) {
            401, 403 -> "مفتاح $providerLabel غير صالح أو غير مصرح به ($code)."
            402 -> "النموذج ($modelId) مدفوع ويحتاج رصيداً (402). اختر openrouter/free أو نموذجاً ينتهي بـ :free من تبويب «المحرك»."
            404 -> "معرّف النموذج غير موجود حالياً في $providerLabel: $modelId (404). حدّث قائمة النماذج المجانية من «المحرك»."
            429 -> "تم بلوغ حد الطلبات المجاني المؤقت في $providerLabel (429)؛ انتظر قليلاً أو بدّل إلى مزوّد مجاني آخر من الشريط العلوي."
            in 500..599 -> "عطل مؤقت في خادم $providerLabel ($code)؛ أعد المحاولة."
            else -> parsedServerError
                ?: throwable?.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "تعذر إكمال البث الحي مع $providerLabel؛ تحقق من الاتصال بالإنترنت."
        }
    }
}
