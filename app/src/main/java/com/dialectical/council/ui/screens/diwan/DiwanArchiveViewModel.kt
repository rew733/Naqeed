package com.dialectical.council.ui.screens.diwan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dialectical.council.data.local.db.entity.CouncilSessionEntity
import com.dialectical.council.data.local.db.entity.QuoteEntity
import com.dialectical.council.data.repository.KnowledgeRepository
import com.dialectical.council.domain.model.QuoteSourceType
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DiwanOneShotEvent {
    data class Snackbar(val message: String) : DiwanOneShotEvent
    data class ShareMarkdown(val exported: ExportedMarkdownFile) : DiwanOneShotEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class DiwanArchiveViewModel(
    private val repository: KnowledgeRepository,
    private val exporter: SessionMarkdownExporter
) : ViewModel() {

    val sessions: StateFlow<List<CouncilSessionEntity>> = repository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _quoteSearchQuery = MutableStateFlow("")
    val quoteSearchQuery: StateFlow<String> = _quoteSearchQuery.asStateFlow()

    val quotes: StateFlow<List<QuoteEntity>> = _quoteSearchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) repository.observeQuotes()
            else repository.searchQuotes(query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = MutableSharedFlow<DiwanOneShotEvent>()
    val events = _events.asSharedFlow()

    fun updateQuoteSearch(query: String) {
        _quoteSearchQuery.value = query
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            _events.emit(DiwanOneShotEvent.Snackbar("تم حذف الجلسة من الأرشيف."))
        }
    }

    fun exportSessionMarkdown(sessionId: Long) {
        viewModelScope.launch {
            exporter.exportSession(sessionId)
                .onSuccess { exported ->
                    _events.emit(DiwanOneShotEvent.ShareMarkdown(exported))
                }
                .onFailure { err ->
                    _events.emit(DiwanOneShotEvent.Snackbar(err.message ?: "تعذر تصدير الجلسة."))
                }
        }
    }

    fun addManualQuote(content: String, sourceTitle: String, tags: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.saveQuote(
                content = content,
                sourceType = QuoteSourceType.POET_LINE,
                sourceTitle = sourceTitle.ifBlank { "دفتر الشاعر" },
                tags = tags
            )
            _events.emit(DiwanOneShotEvent.Snackbar("تمت إضافة الشذرة إلى بنك الشذرات."))
        }
    }

    fun deleteQuote(quoteId: Long) {
        viewModelScope.launch {
            repository.deleteQuote(quoteId)
            _events.emit(DiwanOneShotEvent.Snackbar("تم حذف الشذرة."))
        }
    }

    class Factory(
        private val repository: KnowledgeRepository,
        private val exporter: SessionMarkdownExporter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiwanArchiveViewModel(repository, exporter) as T
        }
    }
}
