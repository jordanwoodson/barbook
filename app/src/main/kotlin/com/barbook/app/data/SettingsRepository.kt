package com.barbook.app.data

import android.content.Context
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AppSettings
import com.barbook.app.model.ProviderConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

class SettingsRepository(
    context: Context,
    private val secretVault: SecretVault
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _providerConfigs = MutableStateFlow(loadAllProviderConfigs())
    val providerConfigs: StateFlow<Map<AiProvider, ProviderConfig>> = _providerConfigs.asStateFlow()

    var hasSeededSamples: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(value) = prefs.edit().putBoolean(KEY_SEEDED, value).apply()

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY_APP_SETTINGS, json.encodeToString(AppSettings.serializer(), next)).apply()
    }

    fun updateProvider(provider: AiProvider, baseUrl: String, model: String, newApiKey: String? = null) {
        val cleanUrl = baseUrl.trim().ifEmpty { provider.defaultBaseUrl }
        val cleanModel = model.trim().ifEmpty { provider.defaultModel }
        prefs.edit()
            .putString(urlKey(provider), cleanUrl)
            .putString(modelKey(provider), cleanModel)
            .apply()
        if (newApiKey != null) {
            secretVault.putSecret(secretKey(provider), newApiKey)
        }
        _providerConfigs.value = loadAllProviderConfigs()
    }

    fun clearApiKey(provider: AiProvider) {
        secretVault.putSecret(secretKey(provider), "")
        _providerConfigs.value = loadAllProviderConfigs()
    }

    fun getApiKey(provider: AiProvider): String = secretVault.getSecret(secretKey(provider))

    fun getProviderConfig(provider: AiProvider): ProviderConfig =
        _providerConfigs.value[provider] ?: ProviderConfig(provider = provider)

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_APP_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString(AppSettings.serializer(), raw) }
            .getOrDefault(AppSettings())
    }

    private fun loadAllProviderConfigs(): Map<AiProvider, ProviderConfig> =
        AiProvider.entries.associateWith { provider ->
            ProviderConfig(
                provider = provider,
                baseUrl = prefs.getString(urlKey(provider), provider.defaultBaseUrl) ?: provider.defaultBaseUrl,
                model = prefs.getString(modelKey(provider), provider.defaultModel) ?: provider.defaultModel,
                hasApiKey = secretVault.hasSecret(secretKey(provider))
            )
        }

    private fun urlKey(provider: AiProvider) = "provider_${provider.name}_url"
    private fun modelKey(provider: AiProvider) = "provider_${provider.name}_model"
    private fun secretKey(provider: AiProvider) = "api_key_${provider.name}"

    companion object {
        private const val PREFS_NAME = "barbook_settings"
        private const val KEY_APP_SETTINGS = "app_settings_json"
        private const val KEY_SEEDED = "has_seeded_samples_v1"
    }
}
