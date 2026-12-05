package com.dialectical.council.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dialectical.council.data.local.prefs.SecureSettingsStore
import com.dialectical.council.data.remote.OpenRouterSseClient
import com.dialectical.council.domain.model.AgentModelSettings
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

    val modelSettings: StateFlow<AgentModelSettings> = settingsStore.modelSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgentModelSettings())

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()

    private val _connectionTestSuccess = MutableStateFlow<Boolean?>(null)
    val connectionTestSuccess: StateFlow<Boolean?> = _connectionTestSuccess.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    fun saveApiKey(rawKey: String) {
        viewModelScope.launch {
            settingsStore.saveApiKey(rawKey)
            _connectionTestMessage.value = null
            _connectionTestSuccess.value = null
            val msg = if (rawKey.isBlank()) {
                "تم مسح مفتاح OpenRouter المحلي."
            } else {
                "تم تشفير المفتاح وحفظه محلياً عبر Android Keystore."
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
                _connectionTestMessage.value = err.message ?: "فشل التحقق من المفتاح."
            }
        }
    }

    fun saveModelSettings(updated: AgentModelSettings) {
        viewModelScope.launch {
            settingsStore.saveModelSettings(updated)
            _snackbarEvents.emit("تم حفظ إعدادات النماذج بنجاح.")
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
