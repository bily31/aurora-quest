package com.bily31.auroraquest.data

import android.content.Context
import com.bily31.auroraquest.engine.GameState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** User-facing settings, persisted separately from the game save. */
@Serializable
data class AppSettings(
    val accentIndex: Int = 0,
    val reducedMotion: Boolean = false,
    val textScale: Float = 1.0f
)

/** Pure JSON codec so the round trip can be unit-tested without Android. */
object SaveCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encodeState(state: GameState): String = json.encodeToString(GameState.serializer(), state)

    fun decodeState(text: String): GameState? =
        runCatching { json.decodeFromString(GameState.serializer(), text) }.getOrNull()

    fun encodeSettings(settings: AppSettings): String =
        json.encodeToString(AppSettings.serializer(), settings)

    fun decodeSettings(text: String): AppSettings? =
        runCatching { json.decodeFromString(AppSettings.serializer(), text) }.getOrNull()
}

/** SharedPreferences-backed storage for the save game and the settings. */
class SaveRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("aurora_quest_save", Context.MODE_PRIVATE)

    fun loadState(): GameState? = prefs.getString(KEY_STATE, null)?.let(SaveCodec::decodeState)

    fun saveState(state: GameState) {
        prefs.edit().putString(KEY_STATE, SaveCodec.encodeState(state)).apply()
    }

    fun clearState() {
        prefs.edit().remove(KEY_STATE).apply()
    }

    fun loadSettings(): AppSettings =
        prefs.getString(KEY_SETTINGS, null)?.let(SaveCodec::decodeSettings) ?: AppSettings()

    fun saveSettings(settings: AppSettings) {
        prefs.edit().putString(KEY_SETTINGS, SaveCodec.encodeSettings(settings)).apply()
    }

    private companion object {
        const val KEY_STATE = "state"
        const val KEY_SETTINGS = "settings"
    }
}
