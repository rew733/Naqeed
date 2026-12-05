package com.dialectical.council.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dialectical.council.data.local.prefs.SecureSettingsStore
import com.dialectical.council.data.remote.OpenRouterSseClient
import com.dialectical.council.domain.model.AgentModelSettings
import com.dialectical.council.domain.model.FreeRemoteModelInfo
import com.dialectical.council.domain.model.InferenceProviderMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsStore: SecureSettingsStore,
    private val sseClient: OpenRouterSseClient
) : ViewModel() {

    val hasApiKey: StateFlow<Boolean> = settingsStore.hasApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val hasGeminiApiKey: StateFlow<Boolean> = settingsStore.hasGeminiApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val hasGroqApiKey: StateFlow<Boolean> = settingsStore.hasGroqApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val modelSettings: StateFlow<AgentModelSettings> = settingsStore.modelSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgentModelSettings())

    // --- OpenRouter test & live free catalog ---
    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()

    private val _connectionTestSuccess = MutableStateFlow<Boolean?>(null)
    val connectionTestSuccess: StateFlow<Boolean?> = _connectionTestSuccess.asStateFlow()

    private val _isFetchingFreeModels = MutableStateFlow(false)
    val isFetchingFreeModels: StateFlow<Boolean> = _isFetchingFreeModels.asStateFlow()

    private val _liveFreeOpenRouterModels = MutableStateFlow<List<FreeRemoteModelInfo>>(
        listOf(
            FreeRemoteModelInfo(
                id = AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL,
                displayName = "التلقائي المجاني (openrouter/free)"
            )
        )
    )
    val liveFreeOpenRouterModels: StateFlow<List<FreeRemoteModelInfo>> = _liveFreeOpenRouterModels.asStateFlow()

    // --- Gemini Free test ---
    private val _isTestingGemini = MutableStateFlow(false)
    val isTestingGemini: StateFlow<Boolean> = _isTestingGemini.asStateFlow()

    private val _geminiTestMessage = MutableStateFlow<String?>(null)
    val geminiTestMessage: StateFlow<String?> = _geminiTestMessage.asStateFlow()

    private val _geminiTestSuccess = MutableStateFlow<Boolean?>(null)
    val geminiTestSuccess: StateFlow<Boolean?> = _geminiTestSuccess.asStateFlow()

    // --- Groq Free test ---
    private val _isTestingGroq = MutableStateFlow(false)
    val isTestingGroq: StateFlow<Boolean> = _isTestingGroq.asStateFlow()

    private val _groqTestMessage = MutableStateFlow<String?>(null)
    val groqTestMessage: StateFlow<String?> = _groqTestMessage.asStateFlow()

    private val _groqTestSuccess = MutableStateFlow<Boolean?>(null)
    val groqTestSuccess: StateFlow<Boolean?> = _groqTestSuccess.asStateFlow()

    // --- Local Termux test ---
    private val _isTestingLocal = MutableStateFlow(false)
    val isTestingLocal: StateFlow<Boolean> = _isTestingLocal.asStateFlow()

    private val _localTestMessage = MutableStateFlow<String?>(null)
    val localTestMessage: StateFlow<String?> = _localTestMessage.asStateFlow()

    private val _localTestSuccess = MutableStateFlow<Boolean?>(null)
    val localTestSuccess: StateFlow<Boolean?> = _localTestSuccess.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    fun setProviderMode(mode: InferenceProviderMode) {
        viewModelScope.launch {
            settingsStore.setProviderMode(mode)
            _snackbarEvents.emit("تم التبديل إلى: ${mode.arabicLabel}")
        }
    }

    // --- OpenRouter ---
    fun saveApiKey(rawKey: String) {
        viewModelScope.launch {
            settingsStore.saveApiKey(rawKey)
            _connectionTestMessage.value = null
            _connectionTestSuccess.value = null
            val msg = if (rawKey.isBlank()) {
                "تم مسح مفتاح OpenRouter المحلي."
            } else {
                "تم تشفير مفتاح OpenRouter وحفظه محلياً عبر Android Keystore."
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun testApiKey(candidateKey: String) {
        if (_isTestingConnection.value) return
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestMessage.value = null
            val effectiveKey = candidateKey.trim().ifBlank { settingsStore.getApiKey() }
            val result = sseClient.testConnection(effectiveKey)
            _isTestingConnection.value = false
            result.onSuccess { successMsg ->
                _connectionTestSuccess.value = true
                _connectionTestMessage.value = successMsg
            }.onFailure { err ->
                _connectionTestSuccess.value = false
                _connectionTestMessage.value = err.message ?: "فشل التحقق من مفتاح OpenRouter."
            }
        }
    }

    fun fetchLiveOpenRouterFreeModels() {
        if (_isFetchingFreeModels.value) return
        viewModelScope.launch {
            _isFetchingFreeModels.value = true
            val result = sseClient.fetchOpenRouterFreeModels()
            _isFetchingFreeModels.value = false
            result.onSuccess { models ->
                _liveFreeOpenRouterModels.value = models
                _snackbarEvents.emit("تم جلب ${models.size} نموذجاً مجانياً 100% من OpenRouter.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.message ?: "تعذر جلب قائمة النماذج المجانية.")
            }
        }
    }

    fun switchOpenRouterToAutoFree() {
        viewModelScope.launch {
            settingsStore.resetOpenRouterToAutoFree()
            _snackbarEvents.emit("تم التبديل إلى الموجّه المجاني التلقائي (openrouter/free).")
        }
    }

    // --- Google Gemini المجاني ---
    fun saveGeminiApiKey(rawKey: String) {
        viewModelScope.launch {
            settingsStore.saveGeminiApiKey(rawKey)
            _geminiTestMessage.value = null
            _geminiTestSuccess.value = null
            val msg = if (rawKey.isBlank()) {
                "تم مسح مفتاح Google Gemini المحلي."
            } else {
                "تم تشفير مفتاح Google Gemini وحفظه محلياً عبر Android Keystore."
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun testGeminiApiKey(candidateKey: String) {
        if (_isTestingGemini.value) return
        viewModelScope.launch {
            _isTestingGemini.value = true
            _geminiTestMessage.value = null
            val effectiveKey = candidateKey.trim().ifBlank { settingsStore.getGeminiApiKey() }
            val result = sseClient.testGeminiConnection(effectiveKey)
            _isTestingGemini.value = false
            result.onSuccess { msg ->
                _geminiTestSuccess.value = true
                _geminiTestMessage.value = msg
            }.onFailure { err ->
                _geminiTestSuccess.value = false
                _geminiTestMessage.value = err.message ?: "فشل التحقق من مفتاح Gemini."
            }
        }
    }

    fun saveGeminiModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.saveGeminiModel(modelId)
            _snackbarEvents.emit("تم حفظ نموذج Google Gemini المجاني.")
        }
    }

    // --- Groq المجاني ---
    fun saveGroqApiKey(rawKey: String) {
        viewModelScope.launch {
            settingsStore.saveGroqApiKey(rawKey)
            _groqTestMessage.value = null
            _groqTestSuccess.value = null
            val msg = if (rawKey.isBlank()) {
                "تم مسح مفتاح Groq المحلي."
            } else {
                "تم تشفير مفتاح Groq وحفظه محلياً عبر Android Keystore."
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun testGroqApiKey(candidateKey: String) {
        if (_isTestingGroq.value) return
        viewModelScope.launch {
            _isTestingGroq.value = true
            _groqTestMessage.value = null
            val effectiveKey = candidateKey.trim().ifBlank { settingsStore.getGroqApiKey() }
            val result = sseClient.testGroqConnection(effectiveKey)
            _isTestingGroq.value = false
            result.onSuccess { msg ->
                _groqTestSuccess.value = true
                _groqTestMessage.value = msg
            }.onFailure { err ->
                _groqTestSuccess.value = false
                _groqTestMessage.value = err.message ?: "فشل التحقق من مفتاح Groq."
            }
        }
    }

    fun saveGroqModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.saveGroqModel(modelId)
            _snackbarEvents.emit("تم حفظ نموذج Groq المجاني.")
        }
    }

    // --- Local Termux ---
    fun saveLocalServerConfig(serverUrl: String, modelName: String) {
        viewModelScope.launch {
            settingsStore.saveLocalServerConfig(serverUrl, modelName)
            _localTestMessage.value = null
            _localTestSuccess.value = null
            _snackbarEvents.emit("تم حفظ عنوان الخادم المحلي وإعدادات النموذج.")
        }
    }

    fun testLocalServer(candidateUrl: String) {
        if (_isTestingLocal.value) return
        viewModelScope.launch {
            _isTestingLocal.value = true
            _localTestMessage.value = null
            val effectiveUrl = candidateUrl.trim().ifBlank { modelSettings.value.resolvedLocalEndpointUrl() }
            val result = sseClient.testLocalServerConnection(effectiveUrl)
            _isTestingLocal.value = false
            result.onSuccess { msg ->
                _localTestSuccess.value = true
                _localTestMessage.value = msg
            }.onFailure { err ->
                _localTestSuccess.value = false
                _localTestMessage.value = err.message ?: "تعذر الاتصال بالخادم المحلي."
            }
        }
    }

    fun saveModelSettings(updated: AgentModelSettings) {
        viewModelScope.launch {
            settingsStore.saveModelSettings(updated)
            _snackbarEvents.emit("تم حفظ إعدادات المحرك بنجاح.")
        }
    }

    class Factory(
        private val settingsStore: SecureSettingsStore,
        private val sseClient: OpenRouterSseClient
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsStore, sseClient) as T
        }
    }
}
