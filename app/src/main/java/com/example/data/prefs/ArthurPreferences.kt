package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.arthurDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "arthur_settings"
)

enum class PerformanceProfile(val displayName: String, val shortLabel: String) {
    BATTERY_SAVER("Battery Saver", "Saver"),
    BALANCED("Balanced", "Balanced"),
    GAMING("Gaming Mode", "Gaming")
}

enum class AssistantLanguage(
    val displayName: String,
    val nativeLabel: String,
    val bcp47: String,
    val shortCode: String
) {
    AUTO("Auto", "Auto", "en-IN", "AUTO"),
    ENGLISH("English", "English", "en-IN", "EN"),
    HINDI("Hindi", "हिन्दी", "hi-IN", "HI"),
    ASSAMESE("Assamese", "অসমীয়া", "as-IN", "AS")
}

enum class RoutingMode(val displayName: String) {
    AUTO_HYBRID("Auto Hybrid"),
    CLOUD_ONLY("Online Cloud"),
    OFFLINE_ONLY("Offline Local")
}

data class VoiceTuning(
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f
)

data class ArthurSettings(
    val profile: PerformanceProfile = PerformanceProfile.BALANCED,
    val language: AssistantLanguage = AssistantLanguage.AUTO,
    val routingMode: RoutingMode = RoutingMode.AUTO_HYBRID,
    val backgroundSyncHint: Boolean = true,
    val readNotificationsOnDemand: Boolean = false,
    val voiceTuningByLang: Map<AssistantLanguage, VoiceTuning> = mapOf(
        AssistantLanguage.ENGLISH to VoiceTuning(1.0f, 1.02f),
        AssistantLanguage.HINDI to VoiceTuning(1.0f, 0.96f),
        AssistantLanguage.ASSAMESE to VoiceTuning(1.02f, 0.95f)
    )
)

class ArthurPreferencesRepository(private val context: Context) {

    private object Keys {
        val PROFILE = stringPreferencesKey("performance_profile")
        val LANGUAGE = stringPreferencesKey("assistant_language")
        val ROUTING_MODE = stringPreferencesKey("routing_mode")
        val BACKGROUND_SYNC_HINT = booleanPreferencesKey("background_sync_hint")
        val READ_NOTIFICATIONS = booleanPreferencesKey("read_notifications_on_demand")
        fun pitchKey(lang: AssistantLanguage) = floatPreferencesKey("tts_pitch_${lang.name}")
        fun speedKey(lang: AssistantLanguage) = floatPreferencesKey("tts_speed_${lang.name}")
    }

    val settingsFlow: Flow<ArthurSettings> = context.arthurDataStore.data.map { prefs ->
        val profile = prefs[Keys.PROFILE]?.let { name ->
            PerformanceProfile.entries.firstOrNull { it.name == name }
        } ?: PerformanceProfile.BALANCED

        val language = prefs[Keys.LANGUAGE]?.let { name ->
            AssistantLanguage.entries.firstOrNull { it.name == name }
        } ?: AssistantLanguage.AUTO

        val routingMode = prefs[Keys.ROUTING_MODE]?.let { name ->
            RoutingMode.entries.firstOrNull { it.name == name }
        } ?: RoutingMode.AUTO_HYBRID

        val voiceMap = mapOf(
            AssistantLanguage.ENGLISH to VoiceTuning(
                pitch = prefs[Keys.pitchKey(AssistantLanguage.ENGLISH)] ?: 1.0f,
                speed = prefs[Keys.speedKey(AssistantLanguage.ENGLISH)] ?: 1.02f
            ),
            AssistantLanguage.HINDI to VoiceTuning(
                pitch = prefs[Keys.pitchKey(AssistantLanguage.HINDI)] ?: 1.0f,
                speed = prefs[Keys.speedKey(AssistantLanguage.HINDI)] ?: 0.96f
            ),
            AssistantLanguage.ASSAMESE to VoiceTuning(
                pitch = prefs[Keys.pitchKey(AssistantLanguage.ASSAMESE)] ?: 1.02f,
                speed = prefs[Keys.speedKey(AssistantLanguage.ASSAMESE)] ?: 0.95f
            )
        )

        ArthurSettings(
            profile = profile,
            language = language,
            routingMode = routingMode,
            backgroundSyncHint = prefs[Keys.BACKGROUND_SYNC_HINT] ?: true,
            readNotificationsOnDemand = prefs[Keys.READ_NOTIFICATIONS] ?: false,
            voiceTuningByLang = voiceMap
        )
    }

    suspend fun setProfile(profile: PerformanceProfile) {
        context.arthurDataStore.edit { it[Keys.PROFILE] = profile.name }
    }

    suspend fun cycleProfile(): PerformanceProfile {
        var next = PerformanceProfile.BALANCED
        context.arthurDataStore.edit { prefs ->
            val current = prefs[Keys.PROFILE]?.let { name ->
                PerformanceProfile.entries.firstOrNull { it.name == name }
            } ?: PerformanceProfile.BALANCED
            val entries = PerformanceProfile.entries
            next = entries[(entries.indexOf(current) + 1) % entries.size]
            prefs[Keys.PROFILE] = next.name
        }
        return next
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.arthurDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setRoutingMode(mode: RoutingMode) {
        context.arthurDataStore.edit { it[Keys.ROUTING_MODE] = mode.name }
    }

    suspend fun setBackgroundSyncHint(enabled: Boolean) {
        context.arthurDataStore.edit { it[Keys.BACKGROUND_SYNC_HINT] = enabled }
    }

    suspend fun setReadNotificationsOnDemand(enabled: Boolean) {
        context.arthurDataStore.edit { it[Keys.READ_NOTIFICATIONS] = enabled }
    }

    suspend fun setVoiceTuning(language: AssistantLanguage, pitch: Float, speed: Float) {
        val target = if (language == AssistantLanguage.AUTO) AssistantLanguage.ENGLISH else language
        context.arthurDataStore.edit {
            it[Keys.pitchKey(target)] = pitch.coerceIn(0.6f, 1.5f)
            it[Keys.speedKey(target)] = speed.coerceIn(0.6f, 1.6f)
        }
    }
}
