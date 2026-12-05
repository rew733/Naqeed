package com.dialectical.council.ui.screens.vault

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dialectical.council.data.local.db.entity.BookEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity
import com.dialectical.council.data.repository.KnowledgeRepository
import com.dialectical.council.domain.model.ProtocolScope
import com.dialectical.council.domain.model.ProtocolStrictness
import com.dialectical.council.domain.rag.KnowledgeHit
import com.dialectical.council.domain.rag.LocalContextRetriever
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KnowledgeVaultViewModel(
    private val repository: KnowledgeRepository,
    private val contextRetriever: LocalContextRetriever
) : ViewModel() {

    val books: StateFlow<List<BookEntity>> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val webSources: StateFlow<List<WebSourceEntity>> = repository.observeWebSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val protocols: StateFlow<List<ProtocolEntity>> = repository.observeProtocols()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isImportingBook = MutableStateFlow(false)
    val isImportingBook: StateFlow<Boolean> = _isImportingBook.asStateFlow()

    private val _isScrapingWeb = MutableStateFlow(false)
    val isScrapingWeb: StateFlow<Boolean> = _isScrapingWeb.asStateFlow()

    private val _ftsSearchResults = MutableStateFlow<List<KnowledgeHit>>(emptyList())
    val ftsSearchResults: StateFlow<List<KnowledgeHit>> = _ftsSearchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    fun importBook(uri: Uri) {
        if (_isImportingBook.value) return
        viewModelScope.launch {
            _isImportingBook.value = true
            val result = repository.importLocalBook(uri)
            _isImportingBook.value = false
            result.onSuccess { book ->
                _snackbarEvents.emit("تمت فهرسة «${book.title}» (${book.chunkCount} فقرة / ${book.totalWordCount} كلمة).")
            }.onFailure { err ->
                _snackbarEvents.emit(err.message ?: "تعذر استيراد الكتاب.")
            }
        }
    }

    fun deleteBook(bookId: Long) {
        viewModelScope.launch {
            repository.deleteBook(bookId)
            _snackbarEvents.emit("تم حذف الكتاب وفهارسه.")
        }
    }

    fun ingestWebUrl(url: String) {
        if (url.isBlank() || _isScrapingWeb.value) return
        viewModelScope.launch {
            _isScrapingWeb.value = true
            val result = repository.ingestWebUrl(url)
            _isScrapingWeb.value = false
            result.onSuccess { web ->
                _snackbarEvents.emit("تم استخلاص «${web.title}» (${web.chunkCount} فقرة).")
            }.onFailure { err ->
                _snackbarEvents.emit(err.message ?: "تعذر استخلاص الرابط.")
            }
        }
    }

    fun deleteWebSource(sourceId: Long) {
        viewModelScope.launch {
            repository.deleteWebSource(sourceId)
            _snackbarEvents.emit("تم حذف الرابط المعرفي.")
        }
    }

    fun runFtsSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _ftsSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isSearching.value = true
            val bundle = contextRetriever.retrieveContext(
                queryText = trimmed,
                topK = 8
            )
            _ftsSearchResults.value = bundle.hits
            _isSearching.value = false
        }
    }

    fun clearFtsSearch() {
        _ftsSearchResults.value = emptyList()
    }

    fun toggleProtocol(protocolId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleProtocol(protocolId, enabled)
        }
    }

    fun saveProtocol(
        id: Long = 0L,
        title: String,
        description: String,
        rulesContent: String,
        scope: ProtocolScope,
        strictness: ProtocolStrictness,
        isEnabled: Boolean,
        isBuiltIn: Boolean,
        isDeepModeOverride: Boolean
    ) {
        if (title.isBlank() || rulesContent.isBlank()) return
        viewModelScope.launch {
            repository.saveCustomProtocol(
                id = id,
                title = title,
                description = description,
                rulesContent = rulesContent,
                scope = scope,
                strictness = strictness,
                isEnabled = isEnabled,
                isBuiltIn = isBuiltIn,
                isDeepModeOverride = isDeepModeOverride
            )
            _snackbarEvents.emit(if (id == 0L) "تمت إضافة البروتوكول إلى الخزينة." else "تم تحديث البروتوكول بنجاح.")
        }
    }

    fun deleteProtocol(protocolId: Long) {
        viewModelScope.launch {
            repository.deleteProtocol(protocolId)
            _snackbarEvents.emit("تم حذف البروتوكول من الخزينة.")
        }
    }

    class Factory(
        private val repository: KnowledgeRepository,
        private val contextRetriever: LocalContextRetriever
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KnowledgeVaultViewModel(repository, contextRetriever) as T
        }
    }
}
