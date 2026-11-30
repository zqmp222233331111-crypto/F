package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ayeshaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ayesha_settings"
)

enum class AccentTheme(val id: String, val labelBn: String) {
    VIOLET_PINK("violet_pink", "ভায়োলেট-পিঙ্ক"),
    TEAL_AURORA("teal_aurora", "টিল অরোরা"),
    AMBER_GLOW("amber_glow", "অ্যাম্বার গোল্ড"),
    ROSE_BERRY("rose_berry", "রোজ বেরি");

    companion object {
        fun fromId(id: String?): AccentTheme =
            entries.firstOrNull { it.id == id } ?: VIOLET_PINK
    }
}

enum class VoiceMood(val id: String, val labelBn: String, val descriptionBn: String) {
    AUTO_BY_MODE("auto", "মোড অনুযায়ী স্বয়ংক্রিয়", "যে মোড বাছবেন সেই অনুযায়ী কণ্ঠ ও আবেগ নিজেই বদলাবে"),
    WARM_SOFT("warm_soft", "কোমল ও ঘনিষ্ঠ", "নরম, আদুরে ও গভীর যত্নশীল কণ্ঠ"),
    PLAYFUL_LIVELY("playful", "উচ্ছ্বসিত ও খুনসুটি", "হাসিখুশি, চঞ্চল ও প্রাণবন্ত টোন"),
    DEEP_EMOTIONAL("emotional", "আবেগঘন ও সংবেদনশীল", "গভীর অনুভূতি, হালকা দীর্ঘশ্বাস ও কোমল বিরতি"),
    CALM_GENTLE("calm", "শান্ত ও ধীরস্থির", "নিরিবিলি, স্নিগ্ধ ও ধীর ছন্দে কথা");

    companion object {
        fun fromId(id: String?): VoiceMood =
            entries.firstOrNull { it.id == id } ?: AUTO_BY_MODE
    }
}

data class UserSettings(
    val age18Confirmed: Boolean = false,
    val welcomeCompleted: Boolean = false,
    val permissionsStepCompleted: Boolean = false,
    val apiKeyVerified: Boolean = false,
    val selectedModeId: String = "girlfriend",
    val selectedCustomCharacterId: String? = null,
    val selectedVoice: String = "Sulafat",
    val preferredLanguage: String = "বাংলাদেশি বাংলা",
    val emotionLevel: Float = 0.85f,
    val voiceMood: VoiceMood = VoiceMood.AUTO_BY_MODE,
    val turnPauseMs: Int = 850,
    val relationshipNoticeShown: Boolean = false,
    val memoryEnabled: Boolean = true,
    val accentTheme: AccentTheme = AccentTheme.VIOLET_PINK,
    val dailyGreetingEnabled: Boolean = false,
    val voicePitch: Float = 1.0f,
    val voiceSpeed: Float = 1.0f,
    val bondPoints: Int = 0,
    val selectedDateScenarioId: String = "cozy_room",
    val selectedOutfitId: String = "white_floral"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AGE_18_CONFIRMED = booleanPreferencesKey("age_18_confirmed")
        val WELCOME_COMPLETED = booleanPreferencesKey("welcome_completed")
        val PERMISSIONS_COMPLETED = booleanPreferencesKey("permissions_completed")
        val API_KEY_VERIFIED = booleanPreferencesKey("api_key_verified")
        val SELECTED_MODE_ID = stringPreferencesKey("selected_mode_id")
        val SELECTED_CUSTOM_CHAR_ID = stringPreferencesKey("selected_custom_char_id")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val EMOTION_LEVEL = floatPreferencesKey("emotion_level")
        val VOICE_MOOD = stringPreferencesKey("voice_mood")
        val TURN_PAUSE_MS = intPreferencesKey("turn_pause_ms")
        val RELATIONSHIP_NOTICE_SHOWN = booleanPreferencesKey("relationship_notice_shown")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val DAILY_GREETING_ENABLED = booleanPreferencesKey("daily_greeting_enabled")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val BOND_POINTS = intPreferencesKey("bond_points")
        val SELECTED_DATE_SCENARIO_ID = stringPreferencesKey("selected_date_scenario_id")
        val SELECTED_OUTFIT_ID = stringPreferencesKey("selected_outfit_id")
    }

    val settings: Flow<UserSettings> = context.ayeshaDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.SELECTED_MODE_ID]
        val normalizedMode = when (rawMode) {
            "girlfriend", "wife", "custom" -> rawMode
            else -> "girlfriend"
        }
        UserSettings(
            age18Confirmed = prefs[Keys.AGE_18_CONFIRMED] ?: false,
            welcomeCompleted = prefs[Keys.WELCOME_COMPLETED] ?: false,
            permissionsStepCompleted = prefs[Keys.PERMISSIONS_COMPLETED] ?: false,
            apiKeyVerified = prefs[Keys.API_KEY_VERIFIED] ?: false,
            selectedModeId = normalizedMode,
            selectedCustomCharacterId = prefs[Keys.SELECTED_CUSTOM_CHAR_ID],
            selectedVoice = prefs[Keys.SELECTED_VOICE] ?: "Sulafat",
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "বাংলাদেশি বাংলা",
            emotionLevel = prefs[Keys.EMOTION_LEVEL] ?: 0.85f,
            voiceMood = VoiceMood.fromId(prefs[Keys.VOICE_MOOD]),
            turnPauseMs = (prefs[Keys.TURN_PAUSE_MS] ?: 850).coerceIn(500, 2000),
            relationshipNoticeShown = prefs[Keys.RELATIONSHIP_NOTICE_SHOWN] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            accentTheme = AccentTheme.fromId(prefs[Keys.ACCENT_THEME]),
            dailyGreetingEnabled = prefs[Keys.DAILY_GREETING_ENABLED] ?: false,
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.85f, 1.18f),
            voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.88f, 1.15f),
            bondPoints = (prefs[Keys.BOND_POINTS] ?: 0).coerceAtLeast(0),
            selectedDateScenarioId = prefs[Keys.SELECTED_DATE_SCENARIO_ID] ?: "cozy_room",
            selectedOutfitId = prefs[Keys.SELECTED_OUTFIT_ID] ?: "white_floral"
        )
    }

    suspend fun setWelcomeCompleted(age18Confirmed: Boolean) {
        context.ayeshaDataStore.edit { prefs ->
            prefs[Keys.AGE_18_CONFIRMED] = age18Confirmed
            prefs[Keys.WELCOME_COMPLETED] = true
        }
    }

    suspend fun setPermissionsStepCompleted(completed: Boolean) {
        context.ayeshaDataStore.edit { it[Keys.PERMISSIONS_COMPLETED] = completed }
    }

    suspend fun setApiKeyVerified(verified: Boolean) {
        context.ayeshaDataStore.edit { it[Keys.API_KEY_VERIFIED] = verified }
    }

    suspend fun setSelectedMode(modeId: String, customCharacterId: String? = null) {
        context.ayeshaDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MODE_ID] = when (modeId) {
                "girlfriend", "wife", "custom" -> modeId
                else -> "girlfriend"
            }
            if (customCharacterId != null) {
                prefs[Keys.SELECTED_CUSTOM_CHAR_ID] = customCharacterId
            }
        }
    }

    suspend fun setSelectedVoice(voice: String) {
        context.ayeshaDataStore.edit { it[Keys.SELECTED_VOICE] = voice }
    }

    suspend fun setPreferredLanguage(language: String) {
        context.ayeshaDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language }
    }

    suspend fun setEmotionLevel(level: Float) {
        context.ayeshaDataStore.edit { it[Keys.EMOTION_LEVEL] = level.coerceIn(0f, 1f) }
    }

    suspend fun setVoiceMood(mood: VoiceMood) {
        context.ayeshaDataStore.edit { it[Keys.VOICE_MOOD] = mood.id }
    }

    suspend fun setTurnPauseMs(ms: Int) {
        context.ayeshaDataStore.edit { it[Keys.TURN_PAUSE_MS] = ms.coerceIn(500, 2000) }
    }

    suspend fun markRelationshipNoticeShown() {
        context.ayeshaDataStore.edit { it[Keys.RELATIONSHIP_NOTICE_SHOWN] = true }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.ayeshaDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.ayeshaDataStore.edit { it[Keys.ACCENT_THEME] = theme.id }
    }

    suspend fun setDailyGreetingEnabled(enabled: Boolean) {
        context.ayeshaDataStore.edit { it[Keys.DAILY_GREETING_ENABLED] = enabled }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.ayeshaDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.85f, 1.18f) }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.ayeshaDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.88f, 1.15f) }
    }

    suspend fun addBondPoints(delta: Int) {
        if (delta <= 0) return
        context.ayeshaDataStore.edit { prefs ->
            val current = (prefs[Keys.BOND_POINTS] ?: 0).coerceAtLeast(0)
            prefs[Keys.BOND_POINTS] = (current + delta).coerceAtMost(9999)
        }
    }

    suspend fun setSelectedDateScenario(scenarioId: String) {
        context.ayeshaDataStore.edit { it[Keys.SELECTED_DATE_SCENARIO_ID] = scenarioId }
    }

    suspend fun setSelectedOutfitId(outfitId: String) {
        context.ayeshaDataStore.edit { it[Keys.SELECTED_OUTFIT_ID] = outfitId }
    }

    suspend fun resetAll() {
        context.ayeshaDataStore.edit { it.clear() }
    }
}
