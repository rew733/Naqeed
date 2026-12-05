package com.dialectical.council.ui.screens.stage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dialectical.council.data.local.db.entity.BookEntity
import com.dialectical.council.data.local.db.entity.CouncilSessionEntity
import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.data.local.db.entity.DraftVersionEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity
import com.dialectical.council.data.local.prefs.SecureSettingsStore
import com.dialectical.council.data.repository.KnowledgeRepository
import com.dialectical.council.domain.model.AgentRole
import com.dialectical.council.domain.model.InferenceProviderMode
import com.dialectical.council.domain.model.QuoteSourceType
import com.dialectical.council.domain.orchestrator.CouncilOrchestrator
import com.dialectical.council.domain.orchestrator.CouncilRuntimeState
import com.dialectical.council.domain.orchestrator.ExportedMarkdownFile
import com.dialectical.council.domain.orchestrator.SessionMarkdownExporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

sealed interface StageOneShotEvent {
    data class Snackbar(val message: String) : StageOneShotEvent
    data class ShareMarkdown(val exported: ExportedMarkdownFile) : StageOneShotEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class CouncilStageViewModel(
    private val repository: KnowledgeRepository,
    private val orchestrator: CouncilOrchestrator,
    private val exporter: SessionMarkdownExporter,
    private val settingsStore: SecureSettingsStore
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _selectedSessionId = MutableStateFlow<Long?>(null)
    val selectedSessionId: StateFlow<Long?> = _selectedSessionId.asStateFlow()

    val runtimeState: StateFlow<CouncilRuntimeState> = orchestrator.runtimeState

    val activeSession: StateFlow<CouncilSessionEntity?> = _selectedSessionId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeSession(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val messages: StateFlow<List<DialecticalMessageEntity>> = _selectedSessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val draftVersions: StateFlow<List<DraftVersionEntity>> = _selectedSessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeDraftVersions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allProtocols: StateFlow<List<ProtocolEntity>> = repository.observeProtocols()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allBooks: StateFlow<List<BookEntity>> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allWebSources: StateFlow<List<WebSourceEntity>> = repository.observeWebSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // اختيارات المراجع للجلسة الجديدة قبل إنشائها (فارغة = البحث في الكل تلقائياً)
    private val _draftSelectedBookIds = MutableStateFlow<Set<Long>>(emptySet())
    val draftSelectedBookIds: StateFlow<Set<Long>> = _draftSelectedBookIds.asStateFlow()

    private val _draftSelectedWebIds = MutableStateFlow<Set<Long>>(emptySet())
    val draftSelectedWebIds: StateFlow<Set<Long>> = _draftSelectedWebIds.asStateFlow()

    // وضع الإرسال: null = المجلس كاملاً | AgentRole = وكيل منفرد
    private val _targetSingleAgent = MutableStateFlow<AgentRole?>(null)
    val targetSingleAgent: StateFlow<AgentRole?> = _targetSingleAgent.asStateFlow()

    // تبديل فوري لوضع التعمّق المفصّل مقابل الإيجاز الجدلي (120 كلمة)
    private val _forceDeepMode = MutableStateFlow(false)
    val forceDeepMode: StateFlow<Boolean> = _forceDeepMode.asStateFlow()

    val providerMode: StateFlow<InferenceProviderMode> = settingsStore.modelSettingsFlow
        .map { it.providerMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InferenceProviderMode.CLOUD_OPENROUTER)

    val hasOpenRouterKey: StateFlow<Boolean> = settingsStore.hasApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val hasGeminiKey: StateFlow<Boolean> = settingsStore.hasGeminiApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val hasGroqKey: StateFlow<Boolean> = settingsStore.hasGroqApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _isQuickScraping = MutableStateFlow(false)
    val isQuickScraping: StateFlow<Boolean> = _isQuickScraping.asStateFlow()

    private val _events = MutableSharedFlow<StageOneShotEvent>()
    val events = _events.asSharedFlow()

    fun openSession(sessionId: Long) {
        _selectedSessionId.value = sessionId
        orchestrator.bindSession(sessionId)
        viewModelScope.launch {
            val session = activeSession.value
            if (session != null) {
                _draftSelectedBookIds.value = orchestrator.decodeIdList(session.selectedBookIdsJson).toSet()
                _draftSelectedWebIds.value = orchestrator.decodeIdList(session.selectedWebSourceIdsJson).toSet()
            }
        }
    }

    fun startFreshSessionCanvas() {
        orchestrator.abortCurrentStream()
        _selectedSessionId.value = null
        orchestrator.bindSession(null)
    }

    fun setTargetAgent(agent: AgentRole?) {
        _targetSingleAgent.value = agent
    }

    fun toggleDeepMode() {
        _forceDeepMode.update { !it }
    }

    fun setProviderMode(mode: InferenceProviderMode) {
        viewModelScope.launch {
            settingsStore.setProviderMode(mode)
            _events.emit(StageOneShotEvent.Snackbar("تم التبديل إلى: ${mode.arabicLabel}"))
        }
    }

    fun toggleProtocol(protocolId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleProtocol(protocolId, enabled)
        }
    }

    fun toggleBookSelection(bookId: Long) {
        val currentSession = activeSession.value
        if (currentSession == null) {
            _draftSelectedBookIds.update { set -> if (bookId in set) set - bookId else set + bookId }
        } else {
            val currentBooks = orchestrator.decodeIdList(currentSession.selectedBookIdsJson).toMutableSet()
            if (!currentBooks.add(bookId)) currentBooks.remove(bookId)
            val currentWebs = orchestrator.decodeIdList(currentSession.selectedWebSourceIdsJson)
            viewModelScope.launch {
                orchestrator.updateSessionSelectedSources(currentSession.id, currentBooks.toList(), currentWebs)
            }
        }
    }

    fun toggleWebSelection(webId: Long) {
        val currentSession = activeSession.value
        if (currentSession == null) {
            _draftSelectedWebIds.update { set -> if (webId in set) set - webId else set + webId }
        } else {
            val currentWebs = orchestrator.decodeIdList(currentSession.selectedWebSourceIdsJson).toMutableSet()
            if (!currentWebs.add(webId)) currentWebs.remove(webId)
            val currentBooks = orchestrator.decodeIdList(currentSession.selectedBookIdsJson)
            viewModelScope.launch {
                orchestrator.updateSessionSelectedSources(currentSession.id, currentBooks, currentWebs.toList())
            }
        }
    }

    fun clearAllSelectedSourcesToGlobal() {
        val currentSession = activeSession.value
        if (currentSession == null) {
            _draftSelectedBookIds.value = emptySet()
            _draftSelectedWebIds.value = emptySet()
        } else {
            viewModelScope.launch {
                orchestrator.updateSessionSelectedSources(currentSession.id, emptyList(), emptyList())
            }
        }
    }

    fun submitComposerText(text: String, isNewDraftRevision: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        val sessionId = _selectedSessionId.value
        if (sessionId == null) {
            orchestrator.startNewSessionAndDebate(
                poemDraft = clean,
                selectedBookIds = _draftSelectedBookIds.value.toList(),
                selectedWebSourceIds = _draftSelectedWebIds.value.toList(),
                targetSingleAgent = _targetSingleAgent.value,
                forceDeepMode = _forceDeepMode.value,
                onSessionCreated = { newId -> _selectedSessionId.value = newId }
            )
        } else {
            orchestrator.submitPoetIntervention(
                sessionId = sessionId,
                text = clean,
                isUpdatedPoemDraft = isNewDraftRevision,
                targetSingleAgent = _targetSingleAgent.value,
                forceDeepMode = _forceDeepMode.value
            )
        }
    }

    fun triggerAdditionalClashRound() {
        val sessionId = _selectedSessionId.value ?: return
        orchestrator.runAdditionalClashRound(sessionId, forceDeepMode = _forceDeepMode.value)
    }

    fun invokeSynthesizerHammer() {
        val sessionId = _selectedSessionId.value ?: return
        orchestrator.invokeSynthesizerHammer(sessionId, forceDeepMode = _forceDeepMode.value)
    }

    fun abortStreaming() {
        orchestrator.abortCurrentStream()
    }

    fun dismissError() {
        orchestrator.clearError()
    }

    fun quickIngestWebUrl(url: String) {
        if (url.isBlank() || _isQuickScraping.value) return
        viewModelScope.launch {
            _isQuickScraping.value = true
            val result = repository.ingestWebUrl(url)
            _isQuickScraping.value = false
            result.onSuccess { saved ->
                val session = activeSession.value
                if (session != null) {
                    val currentBooks = orchestrator.decodeIdList(session.selectedBookIdsJson)
                    val currentWebs = orchestrator.decodeIdList(session.selectedWebSourceIdsJson).toMutableSet()
                    currentWebs.add(saved.id)
                    orchestrator.updateSessionSelectedSources(session.id, currentBooks, currentWebs.toList())
                } else {
                    _draftSelectedWebIds.update { it + saved.id }
                }
                _events.emit(StageOneShotEvent.Snackbar("تم استخلاص وحقن المرجع: ${saved.title}"))
            }.onFailure { err ->
                _events.emit(StageOneShotEvent.Snackbar(err.message ?: "تعذر استخلاص الرابط."))
            }
        }
    }

    fun saveMessageAsQuote(content: String, agentRole: AgentRole?) {
        val session = activeSession.value
        viewModelScope.launch {
            repository.saveQuote(
                content = content,
                sourceType = if (agentRole != null) QuoteSourceType.AGENT_MESSAGE else QuoteSourceType.POET_LINE,
                sourceTitle = session?.title ?: "جلسة مختبر شعري",
                agentRole = agentRole?.storageKey,
                sessionId = session?.id
            )
            _events.emit(StageOneShotEvent.Snackbar("تم حفظ الشذرة في «بنك الشذرات»."))
        }
    }

    fun exportActiveSessionMarkdown() {
        val sessionId = _selectedSessionId.value ?: return
        viewModelScope.launch {
            exporter.exportSession(sessionId)
                .onSuccess { exported ->
                    _events.emit(StageOneShotEvent.ShareMarkdown(exported))
                }
                .onFailure { err ->
                    _events.emit(StageOneShotEvent.Snackbar(err.message ?: "تعذر تصدير الجلسة."))
                }
        }
    }

    fun decodeStringList(jsonString: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(jsonString) }.getOrDefault(emptyList())

    fun decodeSelectedBookIds(session: CouncilSessionEntity?): Set<Long> =
        if (session == null) _draftSelectedBookIds.value
        else orchestrator.decodeIdList(session.selectedBookIdsJson).toSet()

    fun decodeSelectedWebIds(session: CouncilSessionEntity?): Set<Long> =
        if (session == null) _draftSelectedWebIds.value
        else orchestrator.decodeIdList(session.selectedWebSourceIdsJson).toSet()

    class Factory(
        private val repository: KnowledgeRepository,
        private val orchestrator: CouncilOrchestrator,
        private val exporter: SessionMarkdownExporter,
        private val settingsStore: SecureSettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CouncilStageViewModel(repository, orchestrator, exporter, settingsStore) as T
        }
    }
}
