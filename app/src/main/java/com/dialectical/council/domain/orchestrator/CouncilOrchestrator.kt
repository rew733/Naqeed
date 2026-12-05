package com.dialectical.council.domain.orchestrator

import com.dialectical.council.data.local.db.dao.CouncilSessionDao
import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.data.local.prefs.SecureSettingsStore
import com.dialectical.council.data.remote.OpenRouterSseClient
import com.dialectical.council.data.remote.SseStreamEvent
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.CouncilPhase
import com.dialectical.council.domain.model.InferenceProviderMode
import com.dialectical.council.domain.model.MessageRole
import com.dialectical.council.domain.rag.LocalContextRetriever
import com.dialectical.council.domain.rag.SessionContextBundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class CouncilRuntimeState(
    val activeSessionId: Long? = null,
    val phase: CouncilPhase = CouncilPhase.IDLE,
    val isRetrievingContext: Boolean = false,
    val isStreaming: Boolean = false,
    val activeStreamingAgent: AgentRole? = null,
    val streamingModelId: String = "",
    val streamingText: String = "",
    val lastContextBundle: SessionContextBundle? = null,
    val errorMessage: String? = null
)

/**
 * محرك التنسيق الجدلي (CouncilOrchestrator).
 * يدير آلة الحالات الكاملة للمختبر الشعري:
 * التفكيك الأولي -> الالتحام والرد المتبادل -> انتظار تدخل الشاعر -> مطرقة القاضي الجدلي
 * مع دعم الاستدعاء المنفرد لوكيل واحد، وتطوير نسخ القصيدة (ن1 -> ن2 -> ن3)، والمقاطعة الفورية SSE.
 */
class CouncilOrchestrator(
    private val sessionDao: CouncilSessionDao,
    private val contextRetriever: LocalContextRetriever,
    private val sseClient: OpenRouterSseClient,
    private val settingsStore: SecureSettingsStore
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _runtimeState = MutableStateFlow(CouncilRuntimeState())
    val runtimeState: StateFlow<CouncilRuntimeState> = _runtimeState.asStateFlow()

    private var activeJob: Job? = null

    fun clearError() {
        _runtimeState.update { it.copy(errorMessage = null) }
    }

    fun bindSession(sessionId: Long?) {
        _runtimeState.update {
            if (it.activeSessionId == sessionId) it
            else it.copy(
                activeSessionId = sessionId,
                errorMessage = null,
                lastContextBundle = null
            )
        }
    }

    /**
     * مقاطعة فورية لأي بث SSE جارٍ مع حفظ النص المولَّد حتى لحظة التوقف.
     */
    fun abortCurrentStream() {
        sseClient.cancelActiveStream()
        activeJob?.cancel()
        activeJob = null
        _runtimeState.update {
            it.copy(
                isRetrievingContext = false,
                isStreaming = false,
                activeStreamingAgent = null,
                streamingText = "",
                phase = if (it.activeSessionId != null) CouncilPhase.AWAITING_POET else CouncilPhase.IDLE
            )
        }
    }

    /**
     * يبدأ جلسة مختبر شعري جديدة وينطلق فوراً إما بالمجلس الكامل (تفكيك + التحام) أو بوكيل محدد.
     */
    fun startNewSessionAndDebate(
        poemDraft: String,
        customTitle: String = "",
        selectedBookIds: List<Long> = emptyList(),
        selectedWebSourceIds: List<Long> = emptyList(),
        targetSingleAgent: AgentRole? = null,
        forceDeepMode: Boolean = false,
        onSessionCreated: (Long) -> Unit = {}
    ) {
        val cleanDraft = poemDraft.trim()
        if (cleanDraft.isEmpty()) {
            _runtimeState.update { it.copy(errorMessage = "اكتب بيتاً أو مسودة شعرية لبدء المختبر.") }
            return
        }

        abortCurrentStream()
        activeJob = scope.launch {
            val title = customTitle.trim().ifBlank { deriveTitleFromPoem(cleanDraft) }
            val sessionId = sessionDao.createSessionWithInitialDraft(
                title = title,
                initialDraft = cleanDraft,
                selectedBookIdsJson = json.encodeToString(selectedBookIds),
                selectedWebSourceIdsJson = json.encodeToString(selectedWebSourceIds)
            )
            _runtimeState.update { it.copy(activeSessionId = sessionId, errorMessage = null) }
            onSessionCreated(sessionId)

            // تسجيل رسالة الشاعر الافتتاحية (الجولة 1)
            sessionDao.insertMessage(
                DialecticalMessageEntity(
                    sessionId = sessionId,
                    roundIndex = 1,
                    role = MessageRole.USER_POET.storageKey,
                    content = cleanDraft
                )
            )

            if (targetSingleAgent != null) {
                executeAgentsTurn(
                    sessionId = sessionId,
                    agents = listOf(targetSingleAgent),
                    roundIndex = 1,
                    phase = CouncilPhase.DISSECTION,
                    directiveType = RoundDirectiveType.SINGLE_AGENT_CRITIQUE,
                    queryForRag = cleanDraft,
                    latestPoetNote = "",
                    forceDeepMode = forceDeepMode
                )
            } else {
                // المرحلة 1: التفكيك الأولي (الأقطاب الثلاثة)
                val dissectionOk = executeAgentsTurn(
                    sessionId = sessionId,
                    agents = AgentRole.debatingTriad,
                    roundIndex = 1,
                    phase = CouncilPhase.DISSECTION,
                    directiveType = RoundDirectiveType.DISSECTION,
                    queryForRag = cleanDraft,
                    latestPoetNote = "",
                    forceDeepMode = forceDeepMode
                )
                if (!dissectionOk) return@launch

                // في الأوضاع السحابية نواصل مباشرة لجولة الالتحام؛ وفي الوضع المحلي نوقف هنا لتخفيف الحمل على معالج الهاتف مع إتاحة «جولة التحام» بضغطة زر
                val currentMode = settingsStore.modelSettingsFlow.first().providerMode
                if (currentMode != InferenceProviderMode.LOCAL_TERMUX) {
                    executeAgentsTurn(
                        sessionId = sessionId,
                        agents = AgentRole.debatingTriad,
                        roundIndex = 2,
                        phase = CouncilPhase.CLASH,
                        directiveType = RoundDirectiveType.CLASH,
                        queryForRag = cleanDraft,
                        latestPoetNote = "",
                        forceDeepMode = forceDeepMode
                    )
                }
            }

            finalizeToAwaitingPoet(sessionId)
        }
    }

    /**
     * تدخّل الشاعر في جلسة قائمة: إما تعديل الأبيات (نسخة ن2/ن3...) أو طرح سؤال/اعتراض،
     * ثم إطلاق جولة ردّ من المجلس كاملاً أو من وكيل محدد.
     */
    fun submitPoetIntervention(
        sessionId: Long,
        text: String,
        isUpdatedPoemDraft: Boolean,
        draftNote: String = "",
        targetSingleAgent: AgentRole? = null,
        forceDeepMode: Boolean = false
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        abortCurrentStream()
        activeJob = scope.launch {
            val session = sessionDao.getSessionById(sessionId) ?: run {
                _runtimeState.update { it.copy(errorMessage = "تعذر العثور على الجلسة المطلوبة.") }
                return@launch
            }

            val nextRound = (session.roundCount + 1).coerceAtLeast(2)
            if (isUpdatedPoemDraft) {
                val versionNumber = sessionDao.appendDraftVersion(
                    sessionId = sessionId,
                    updatedDraft = cleanText,
                    note = draftNote.ifBlank { "تعديل الشاعر — الجولة $nextRound" }
                )
                sessionDao.insertMessage(
                    DialecticalMessageEntity(
                        sessionId = sessionId,
                        roundIndex = nextRound,
                        role = MessageRole.USER_POET.storageKey,
                        content = "【تحديث القصيدة — النسخة ن$versionNumber】\n$cleanText"
                    )
                )
            } else {
                sessionDao.insertMessage(
                    DialecticalMessageEntity(
                        sessionId = sessionId,
                        roundIndex = nextRound,
                        role = MessageRole.USER_POET.storageKey,
                        content = cleanText
                    )
                )
            }

            val agents = if (targetSingleAgent != null) listOf(targetSingleAgent) else AgentRole.debatingTriad
            val directive = if (targetSingleAgent != null) {
                RoundDirectiveType.SINGLE_AGENT_CRITIQUE
            } else {
                RoundDirectiveType.POET_INTERVENTION
            }

            executeAgentsTurn(
                sessionId = sessionId,
                agents = agents,
                roundIndex = nextRound,
                phase = CouncilPhase.CLASH,
                directiveType = directive,
                queryForRag = "${session.currentDraft}\n$cleanText",
                latestPoetNote = cleanText,
                forceDeepMode = forceDeepMode
            )

            finalizeToAwaitingPoet(sessionId)
        }
    }

    /**
     * إطلاق جولة التحام إضافية بين الأقطاب الثلاثة دون مداخلة جديدة من الشاعر.
     */
    fun runAdditionalClashRound(
        sessionId: Long,
        forceDeepMode: Boolean = false
    ) {
        abortCurrentStream()
        activeJob = scope.launch {
            val session = sessionDao.getSessionById(sessionId) ?: return@launch
            val nextRound = (session.roundCount + 1).coerceAtLeast(2)
            executeAgentsTurn(
                sessionId = sessionId,
                agents = AgentRole.debatingTriad,
                roundIndex = nextRound,
                phase = CouncilPhase.CLASH,
                directiveType = RoundDirectiveType.CLASH,
                queryForRag = session.currentDraft,
                latestPoetNote = "",
                forceDeepMode = forceDeepMode
            )
            finalizeToAwaitingPoet(sessionId)
        }
    }

    /**
     * مطرقة القاضي الجدلي: استخراج الخلاصة الثالثة (Synthesis) والصياغة المطوّرة المقترحة.
     */
    fun invokeSynthesizerHammer(
        sessionId: Long,
        forceDeepMode: Boolean = false
    ) {
        abortCurrentStream()
        activeJob = scope.launch {
            val session = sessionDao.getSessionById(sessionId) ?: return@launch
            val nextRound = (session.roundCount + 1).coerceAtLeast(1)

            val ok = executeAgentsTurn(
                sessionId = sessionId,
                agents = listOf(AgentRole.DIALECTICAL_SYNTHESIZER),
                roundIndex = nextRound,
                phase = CouncilPhase.SYNTHESIS,
                directiveType = RoundDirectiveType.SYNTHESIS,
                queryForRag = session.currentDraft,
                latestPoetNote = "",
                forceDeepMode = forceDeepMode
            )
            if (ok) {
                sessionDao.updateSessionProgress(sessionId, CouncilPhase.AWAITING_POET.storageKey, nextRound)
                _runtimeState.update {
                    it.copy(
                        phase = CouncilPhase.AWAITING_POET,
                        isStreaming = false,
                        activeStreamingAgent = null,
                        streamingText = ""
                    )
                }
            }
        }
    }

    suspend fun updateSessionSelectedSources(
        sessionId: Long,
        selectedBookIds: List<Long>,
        selectedWebSourceIds: List<Long>
    ) {
        sessionDao.updateSessionSources(
            sessionId = sessionId,
            bookIdsJson = json.encodeToString(selectedBookIds),
            webSourceIdsJson = json.encodeToString(selectedWebSourceIds)
        )
    }

    fun decodeIdList(jsonString: String): List<Long> {
        return runCatching { json.decodeFromString<List<Long>>(jsonString) }.getOrDefault(emptyList())
    }

    private suspend fun executeAgentsTurn(
        sessionId: Long,
        agents: List<AgentRole>,
        roundIndex: Int,
        phase: CouncilPhase,
        directiveType: RoundDirectiveType,
        queryForRag: String,
        latestPoetNote: String,
        forceDeepMode: Boolean
    ): Boolean {
        val session = sessionDao.getSessionById(sessionId) ?: return false
        val modelSettings = settingsStore.modelSettingsFlow.first()
        val providerMode = modelSettings.providerMode
        val isLocalMode = providerMode == InferenceProviderMode.LOCAL_TERMUX

        val activeApiKey = when (providerMode) {
            InferenceProviderMode.CLOUD_OPENROUTER -> settingsStore.getApiKey()
            InferenceProviderMode.CLOUD_GEMINI_FREE -> settingsStore.getGeminiApiKey()
            InferenceProviderMode.CLOUD_GROQ_FREE -> settingsStore.getGroqApiKey()
            InferenceProviderMode.LOCAL_TERMUX -> ""
        }

        if (!isLocalMode && activeApiKey.isBlank()) {
            val missingKeyMessage = when (providerMode) {
                InferenceProviderMode.CLOUD_OPENROUTER ->
                    "مفتاح OpenRouter غير مُعدّ. أضفه من تبويب «المحرك» أو بدّل إلى Gemini / Groq / Termux المحلي."
                InferenceProviderMode.CLOUD_GEMINI_FREE ->
                    "مفتاح Google Gemini المجاني غير مُعدّ. احصل عليه مجاناً من Google AI Studio وأضفه من «المحرك»."
                InferenceProviderMode.CLOUD_GROQ_FREE ->
                    "مفتاح Groq المجاني غير مُعدّ. احصل عليه مجاناً من console.groq.com وأضفه من «المحرك»."
                InferenceProviderMode.LOCAL_TERMUX -> ""
            }
            _runtimeState.update {
                it.copy(
                    isRetrievingContext = false,
                    isStreaming = false,
                    activeStreamingAgent = null,
                    errorMessage = missingKeyMessage
                )
            }
            return false
        }

        val effectiveDeepMode = forceDeepMode || modelSettings.deepAnalysisModeDefault

        val selectedBookIds = decodeIdList(session.selectedBookIdsJson)
        val selectedWebIds = decodeIdList(session.selectedWebSourceIdsJson)

        _runtimeState.update {
            it.copy(
                activeSessionId = sessionId,
                phase = phase,
                isRetrievingContext = true,
                errorMessage = null
            )
        }
        sessionDao.updateSessionProgress(sessionId, phase.storageKey, roundIndex)

        val contextBundle = contextRetriever.retrieveContext(
            queryText = queryForRag,
            selectedBookIds = selectedBookIds,
            selectedWebSourceIds = selectedWebIds,
            topK = if (isLocalMode) 2 else LocalContextRetriever.TOP_K_HITS
        )
        _runtimeState.update {
            it.copy(
                isRetrievingContext = false,
                lastContextBundle = contextBundle
            )
        }

        val draftVersions = sessionDao.getDraftVersions(sessionId)
        val previousDraft = if (draftVersions.size >= 2) {
            draftVersions[draftVersions.size - 2].draftText
        } else {
            null
        }

        for (agent in agents) {
            val latestSession = sessionDao.getSessionById(sessionId) ?: return false
            val historyMessages = sessionDao.getMessages(sessionId)
            val modelId = modelSettings.resolveModelFor(agent)
            val displayModelBadge = when (providerMode) {
                InferenceProviderMode.LOCAL_TERMUX -> "محلي/$modelId"
                InferenceProviderMode.CLOUD_GEMINI_FREE -> "Gemini/$modelId"
                InferenceProviderMode.CLOUD_GROQ_FREE -> "Groq/$modelId"
                InferenceProviderMode.CLOUD_OPENROUTER -> modelId
            }

            val assembled = PromptAssembler.assemblePrompt(
                agentRole = agent,
                directiveType = directiveType,
                currentDraft = latestSession.currentDraft,
                draftVersionNumber = latestSession.currentVersionNumber,
                previousDraft = previousDraft,
                contextBundle = contextBundle,
                historyMessages = historyMessages,
                latestPoetNote = latestPoetNote,
                forceDeepMode = effectiveDeepMode,
                isLocalSlimMode = isLocalMode
            )

            _runtimeState.update {
                it.copy(
                    isStreaming = true,
                    activeStreamingAgent = agent,
                    streamingModelId = displayModelBadge,
                    streamingText = ""
                )
            }

            var turnSucceeded = false
            var latestPartial = ""
            var alreadyPersisted = false

            val streamFlow = when (providerMode) {
                InferenceProviderMode.LOCAL_TERMUX -> sseClient.streamLocalCompletion(
                    endpointUrl = modelSettings.resolvedLocalEndpointUrl(),
                    modelName = modelId,
                    messages = assembled.messages,
                    temperature = assembled.temperature,
                    maxTokens = if (assembled.deepModeActive) 1200 else 500
                )

                InferenceProviderMode.CLOUD_GEMINI_FREE -> sseClient.streamGeminiFreeCompletion(
                    apiKey = activeApiKey,
                    modelId = modelId,
                    messages = assembled.messages,
                    temperature = assembled.temperature,
                    maxTokens = assembled.maxTokens
                )

                InferenceProviderMode.CLOUD_GROQ_FREE -> sseClient.streamGroqFreeCompletion(
                    apiKey = activeApiKey,
                    modelId = modelId,
                    messages = assembled.messages,
                    temperature = assembled.temperature,
                    maxTokens = assembled.maxTokens
                )

                InferenceProviderMode.CLOUD_OPENROUTER -> sseClient.streamCompletion(
                    apiKey = activeApiKey,
                    modelId = modelId,
                    messages = assembled.messages,
                    temperature = assembled.temperature,
                    maxTokens = assembled.maxTokens
                )
            }

            try {
                streamFlow.collect { event ->
                    when (event) {
                        is SseStreamEvent.Delta -> {
                            latestPartial = event.accumulated
                            _runtimeState.update { it.copy(streamingText = event.accumulated) }
                        }

                        is SseStreamEvent.Completed -> {
                            persistAgentMessage(
                                sessionId = sessionId,
                                roundIndex = roundIndex,
                                agent = agent,
                                modelId = displayModelBadge,
                                content = event.fullText,
                                isPartial = false,
                                fallbackSources = assembled.retrievedSourceTitles,
                                fallbackProtocols = assembled.appliedProtocolTitles
                            )
                            alreadyPersisted = true
                            turnSucceeded = true
                        }

                        is SseStreamEvent.Cancelled -> {
                            if (!alreadyPersisted && event.partialText.isNotBlank()) {
                                withContext(NonCancellable) {
                                    persistAgentMessage(
                                        sessionId = sessionId,
                                        roundIndex = roundIndex,
                                        agent = agent,
                                        modelId = displayModelBadge,
                                        content = event.partialText,
                                        isPartial = true,
                                        fallbackSources = assembled.retrievedSourceTitles,
                                        fallbackProtocols = assembled.appliedProtocolTitles
                                    )
                                }
                                alreadyPersisted = true
                            }
                            turnSucceeded = false
                        }

                        is SseStreamEvent.Error -> {
                            if (!alreadyPersisted && event.partialText.isNotBlank()) {
                                persistAgentMessage(
                                    sessionId = sessionId,
                                    roundIndex = roundIndex,
                                    agent = agent,
                                    modelId = displayModelBadge,
                                    content = event.partialText,
                                    isPartial = true,
                                    fallbackSources = assembled.retrievedSourceTitles,
                                    fallbackProtocols = assembled.appliedProtocolTitles
                                )
                                alreadyPersisted = true
                            }
                            _runtimeState.update {
                                it.copy(
                                    isStreaming = false,
                                    activeStreamingAgent = null,
                                    streamingText = "",
                                    errorMessage = event.message
                                )
                            }
                            turnSucceeded = false
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                if (!alreadyPersisted && latestPartial.isNotBlank()) {
                    withContext(NonCancellable) {
                        persistAgentMessage(
                            sessionId = sessionId,
                            roundIndex = roundIndex,
                            agent = agent,
                            modelId = displayModelBadge,
                            content = latestPartial.trim(),
                            isPartial = true,
                            fallbackSources = assembled.retrievedSourceTitles,
                            fallbackProtocols = assembled.appliedProtocolTitles
                        )
                    }
                }
                throw cancelled
            }

            _runtimeState.update {
                it.copy(
                    isStreaming = false,
                    activeStreamingAgent = null,
                    streamingText = ""
                )
            }

            if (!turnSucceeded) {
                return false
            }
        }

        return true
    }

    private suspend fun persistAgentMessage(
        sessionId: Long,
        roundIndex: Int,
        agent: AgentRole,
        modelId: String,
        content: String,
        isPartial: Boolean,
        fallbackSources: List<String>,
        fallbackProtocols: List<String>
    ) {
        val citations = PromptAssembler.extractCitations(
            responseText = content,
            fallbackSources = fallbackSources,
            fallbackProtocols = fallbackProtocols
        )
        sessionDao.insertMessage(
            DialecticalMessageEntity(
                sessionId = sessionId,
                roundIndex = roundIndex,
                role = MessageRole.fromAgentRole(agent).storageKey,
                modelId = modelId,
                content = content.trim(),
                referencedSourcesJson = json.encodeToString(citations.referencedSources),
                appliedProtocolsJson = json.encodeToString(citations.appliedProtocols),
                isPartial = isPartial
            )
        )
    }

    private suspend fun finalizeToAwaitingPoet(sessionId: Long) {
        val current = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.updateSessionProgress(sessionId, CouncilPhase.AWAITING_POET.storageKey, current.roundCount)
        _runtimeState.update {
            it.copy(
                phase = CouncilPhase.AWAITING_POET,
                isRetrievingContext = false,
                isStreaming = false,
                activeStreamingAgent = null,
                streamingText = ""
            )
        }
    }

    private fun deriveTitleFromPoem(draft: String): String {
        val firstLine = draft.lines().firstOrNull { it.isNotBlank() }?.trim() ?: "جلسة شعرية"
        return if (firstLine.length > 42) "${firstLine.take(42)}…" else firstLine
    }
}
