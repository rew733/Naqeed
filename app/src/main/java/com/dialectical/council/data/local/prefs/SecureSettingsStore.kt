package com.dialectical.council.data.local.prefs

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dialectical.council.domain.model.AgentModelSettings
import com.dialectical.council.domain.model.InferenceProviderMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.councilSettingsDataStore by preferencesDataStore(name = "council_secure_settings")

/**
 * مخزن الإعدادات الآمن: يحفظ مفاتيح OpenRouter وGemini وGroq مشفرة عبر Android Keystore (AES-256-GCM)
 * ويخزّن إعدادات المزوّدات المجانية والمحلية والنماذج عبر DataStore Preferences دون أي مفاتيح صريحة.
 */
class SecureSettingsStore(private val appContext: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "dialectical_council_openrouter_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128

        private val KEY_ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_openrouter_api_key")
        private val KEY_ENCRYPTED_GEMINI_API_KEY = stringPreferencesKey("encrypted_gemini_api_key")
        private val KEY_ENCRYPTED_GROQ_API_KEY = stringPreferencesKey("encrypted_groq_api_key")

        private val KEY_PROVIDER_MODE = stringPreferencesKey("inference_provider_mode")
        private val KEY_DEFAULT_MODEL = stringPreferencesKey("default_openrouter_model")
        private val KEY_STRUCTURAL_MODEL = stringPreferencesKey("structural_model_override")
        private val KEY_EXISTENTIAL_MODEL = stringPreferencesKey("existential_model_override")
        private val KEY_PHENOMENOLOGICAL_MODEL = stringPreferencesKey("phenomenological_model_override")
        private val KEY_SYNTHESIZER_MODEL = stringPreferencesKey("synthesizer_model_override")
        private val KEY_GEMINI_MODEL = stringPreferencesKey("gemini_free_model_id")
        private val KEY_GROQ_MODEL = stringPreferencesKey("groq_free_model_id")
        private val KEY_DEEP_MODE_DEFAULT = booleanPreferencesKey("deep_analysis_mode_default")
        private val KEY_LOCAL_SERVER_URL = stringPreferencesKey("local_termux_server_url")
        private val KEY_LOCAL_MODEL_NAME = stringPreferencesKey("local_termux_model_name")
    }

    val hasApiKeyFlow: Flow<Boolean> = appContext.councilSettingsDataStore.data.map { prefs ->
        !prefs[KEY_ENCRYPTED_API_KEY].isNullOrBlank()
    }

    val hasGeminiApiKeyFlow: Flow<Boolean> = appContext.councilSettingsDataStore.data.map { prefs ->
        !prefs[KEY_ENCRYPTED_GEMINI_API_KEY].isNullOrBlank()
    }

    val hasGroqApiKeyFlow: Flow<Boolean> = appContext.councilSettingsDataStore.data.map { prefs ->
        !prefs[KEY_ENCRYPTED_GROQ_API_KEY].isNullOrBlank()
    }

    val modelSettingsFlow: Flow<AgentModelSettings> = appContext.councilSettingsDataStore.data.map { prefs ->
        AgentModelSettings(
            providerMode = InferenceProviderMode.fromKey(prefs[KEY_PROVIDER_MODE]),
            defaultModelId = prefs[KEY_DEFAULT_MODEL]
                ?.takeIf { it.isNotBlank() }
                ?: AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL,
            structuralModelOverride = prefs[KEY_STRUCTURAL_MODEL].orEmpty(),
            existentialModelOverride = prefs[KEY_EXISTENTIAL_MODEL].orEmpty(),
            phenomenologicalModelOverride = prefs[KEY_PHENOMENOLOGICAL_MODEL].orEmpty(),
            synthesizerModelOverride = prefs[KEY_SYNTHESIZER_MODEL].orEmpty(),
            geminiModelId = prefs[KEY_GEMINI_MODEL]
                ?.takeIf { it.isNotBlank() }
                ?: AgentModelSettings.DEFAULT_GEMINI_FREE_MODEL,
            groqModelId = prefs[KEY_GROQ_MODEL]
                ?.takeIf { it.isNotBlank() }
                ?: AgentModelSettings.DEFAULT_GROQ_FREE_MODEL,
            localServerUrl = prefs[KEY_LOCAL_SERVER_URL]
                ?.takeIf { it.isNotBlank() }
                ?: AgentModelSettings.DEFAULT_LOCAL_SERVER_URL,
            localModelName = prefs[KEY_LOCAL_MODEL_NAME]
                ?.takeIf { it.isNotBlank() }
                ?: AgentModelSettings.DEFAULT_LOCAL_MODEL_NAME,
            deepAnalysisModeDefault = prefs[KEY_DEEP_MODE_DEFAULT] ?: false
        )
    }

    // --- مفاتيح OpenRouter ---
    suspend fun saveApiKey(plainApiKey: String) {
        saveEncryptedPreference(KEY_ENCRYPTED_API_KEY, plainApiKey)
    }

    suspend fun getApiKey(): String = getDecryptedPreference(KEY_ENCRYPTED_API_KEY)

    // --- مفاتيح Google Gemini المجاني ---
    suspend fun saveGeminiApiKey(plainApiKey: String) {
        saveEncryptedPreference(KEY_ENCRYPTED_GEMINI_API_KEY, plainApiKey)
    }

    suspend fun getGeminiApiKey(): String = getDecryptedPreference(KEY_ENCRYPTED_GEMINI_API_KEY)

    // --- مفاتيح Groq المجاني ---
    suspend fun saveGroqApiKey(plainApiKey: String) {
        saveEncryptedPreference(KEY_ENCRYPTED_GROQ_API_KEY, plainApiKey)
    }

    suspend fun getGroqApiKey(): String = getDecryptedPreference(KEY_ENCRYPTED_GROQ_API_KEY)

    suspend fun saveModelSettings(settings: AgentModelSettings) {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_PROVIDER_MODE] = settings.providerMode.storageKey
            prefs[KEY_DEFAULT_MODEL] = settings.defaultModelId.trim()
                .ifBlank { AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL }
            prefs[KEY_STRUCTURAL_MODEL] = settings.structuralModelOverride.trim()
            prefs[KEY_EXISTENTIAL_MODEL] = settings.existentialModelOverride.trim()
            prefs[KEY_PHENOMENOLOGICAL_MODEL] = settings.phenomenologicalModelOverride.trim()
            prefs[KEY_SYNTHESIZER_MODEL] = settings.synthesizerModelOverride.trim()
            prefs[KEY_GEMINI_MODEL] = settings.geminiModelId.trim()
                .ifBlank { AgentModelSettings.DEFAULT_GEMINI_FREE_MODEL }
            prefs[KEY_GROQ_MODEL] = settings.groqModelId.trim()
                .ifBlank { AgentModelSettings.DEFAULT_GROQ_FREE_MODEL }
            prefs[KEY_DEEP_MODE_DEFAULT] = settings.deepAnalysisModeDefault
            prefs[KEY_LOCAL_SERVER_URL] = settings.localServerUrl.trim()
                .ifBlank { AgentModelSettings.DEFAULT_LOCAL_SERVER_URL }
            prefs[KEY_LOCAL_MODEL_NAME] = settings.localModelName.trim()
                .ifBlank { AgentModelSettings.DEFAULT_LOCAL_MODEL_NAME }
        }
    }

    suspend fun setProviderMode(mode: InferenceProviderMode) {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_PROVIDER_MODE] = mode.storageKey
        }
    }

    suspend fun saveLocalServerConfig(serverUrl: String, modelName: String) {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_LOCAL_SERVER_URL] = serverUrl.trim()
                .ifBlank { AgentModelSettings.DEFAULT_LOCAL_SERVER_URL }
            prefs[KEY_LOCAL_MODEL_NAME] = modelName.trim()
                .ifBlank { AgentModelSettings.DEFAULT_LOCAL_MODEL_NAME }
        }
    }

    suspend fun saveGeminiModel(modelId: String) {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_GEMINI_MODEL] = modelId.trim()
                .ifBlank { AgentModelSettings.DEFAULT_GEMINI_FREE_MODEL }
        }
    }

    suspend fun saveGroqModel(modelId: String) {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_GROQ_MODEL] = modelId.trim()
                .ifBlank { AgentModelSettings.DEFAULT_GROQ_FREE_MODEL }
        }
    }

    suspend fun resetOpenRouterToAutoFree() {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_MODEL] = AgentModelSettings.DEFAULT_OPENROUTER_FREE_MODEL
            prefs[KEY_STRUCTURAL_MODEL] = ""
            prefs[KEY_EXISTENTIAL_MODEL] = ""
            prefs[KEY_PHENOMENOLOGICAL_MODEL] = ""
            prefs[KEY_SYNTHESIZER_MODEL] = ""
        }
    }

    private suspend fun saveEncryptedPreference(
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
        plainValue: String
    ) {
        val trimmed = plainValue.trim()
        appContext.councilSettingsDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = encryptWithKeystore(trimmed)
            }
        }
    }

    private suspend fun getDecryptedPreference(
        key: androidx.datastore.preferences.core.Preferences.Key<String>
    ): String {
        val encrypted = appContext.councilSettingsDataStore.data.first()[key] ?: return ""
        return runCatching { decryptWithKeystore(encrypted) }.getOrDefault("")
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) return existingKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptWithKeystore(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherText.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherText, 0, combined, 1 + iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptWithKeystore(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size < 2) return ""
        val ivLength = combined[0].toInt() and 0xFF
        if (combined.size <= 1 + ivLength) return ""
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val cipherText = combined.copyOfRange(1 + ivLength, combined.size)

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateSecretKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        )
        val plainBytes = cipher.doFinal(cipherText)
        return String(plainBytes, StandardCharsets.UTF_8)
    }
}
