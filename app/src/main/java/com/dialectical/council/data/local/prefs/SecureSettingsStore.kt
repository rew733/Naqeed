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
 * مخزن الإعدادات الآمن: يحفظ مفتاح OpenRouter API مشفراً عبر Android Keystore (AES-256-GCM)
 * ويخزّن إعدادات النماذج المخصصة لكل وكيل عبر DataStore Preferences دون أي مفاتيح صريحة.
 */
class SecureSettingsStore(private val appContext: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "dialectical_council_openrouter_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128

        private val KEY_ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_openrouter_api_key")
        private val KEY_DEFAULT_MODEL = stringPreferencesKey("default_openrouter_model")
        private val KEY_STRUCTURAL_MODEL = stringPreferencesKey("structural_model_override")
        private val KEY_EXISTENTIAL_MODEL = stringPreferencesKey("existential_model_override")
        private val KEY_PHENOMENOLOGICAL_MODEL = stringPreferencesKey("phenomenological_model_override")
        private val KEY_SYNTHESIZER_MODEL = stringPreferencesKey("synthesizer_model_override")
        private val KEY_DEEP_MODE_DEFAULT = booleanPreferencesKey("deep_analysis_mode_default")
    }

    val hasApiKeyFlow: Flow<Boolean> = appContext.councilSettingsDataStore.data.map { prefs ->
        !prefs[KEY_ENCRYPTED_API_KEY].isNullOrBlank()
    }

    val modelSettingsFlow: Flow<AgentModelSettings> = appContext.councilSettingsDataStore.data.map { prefs ->
        AgentModelSettings(
            defaultModelId = prefs[KEY_DEFAULT_MODEL]
                ?.takeIf { it.isNotBlank() }
                ?: AgentModelSettings.DEFAULT_OPENROUTER_MODEL,
            structuralModelOverride = prefs[KEY_STRUCTURAL_MODEL].orEmpty(),
            existentialModelOverride = prefs[KEY_EXISTENTIAL_MODEL].orEmpty(),
            phenomenologicalModelOverride = prefs[KEY_PHENOMENOLOGICAL_MODEL].orEmpty(),
            synthesizerModelOverride = prefs[KEY_SYNTHESIZER_MODEL].orEmpty(),
            deepAnalysisModeDefault = prefs[KEY_DEEP_MODE_DEFAULT] ?: false
        )
    }

    suspend fun saveApiKey(plainApiKey: String) {
        val trimmed = plainApiKey.trim()
        appContext.councilSettingsDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(KEY_ENCRYPTED_API_KEY)
            } else {
                prefs[KEY_ENCRYPTED_API_KEY] = encryptWithKeystore(trimmed)
            }
        }
    }

    suspend fun getApiKey(): String {
        val encrypted = appContext.councilSettingsDataStore.data.first()[KEY_ENCRYPTED_API_KEY]
            ?: return ""
        return runCatching { decryptWithKeystore(encrypted) }.getOrDefault("")
    }

    suspend fun saveModelSettings(settings: AgentModelSettings) {
        appContext.councilSettingsDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_MODEL] = settings.defaultModelId.trim()
                .ifBlank { AgentModelSettings.DEFAULT_OPENROUTER_MODEL }
            prefs[KEY_STRUCTURAL_MODEL] = settings.structuralModelOverride.trim()
            prefs[KEY_EXISTENTIAL_MODEL] = settings.existentialModelOverride.trim()
            prefs[KEY_PHENOMENOLOGICAL_MODEL] = settings.phenomenologicalModelOverride.trim()
            prefs[KEY_SYNTHESIZER_MODEL] = settings.synthesizerModelOverride.trim()
            prefs[KEY_DEEP_MODE_DEFAULT] = settings.deepAnalysisModeDefault
        }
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
