package io.github.murtazanasir.speakr.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.murtazanasir.speakr.ui.look.LookStyle
import io.github.murtazanasir.speakr.ui.look.SpeakrColorScheme
import io.github.murtazanasir.speakr.ui.look.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.speakrPrefs by preferencesDataStore("speakr_prefs")

enum class RecordingQuality(val id: String, val label: String, val bitrate: Int, val sampleRate: Int) {
    VOICE("voice", "Voice (64 kbps)", 64_000, 24_000),
    STANDARD("standard", "Standard (128 kbps)", 128_000, 44_100),
    STUDIO("studio", "High (192 kbps)", 192_000, 48_000);

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

data class UserPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorScheme: SpeakrColorScheme = SpeakrColorScheme.BLUE,
    val lookStyle: LookStyle = LookStyle.CLASSIC,
    val dynamicColor: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val recordingQuality: RecordingQuality = RecordingQuality.STANDARD,
    val wifiOnlyUpload: Boolean = false,
    val keepScreenOnRecording: Boolean = true,
    val silenceWarningEnabled: Boolean = true,
    val defaultFolderId: Long? = null,
    val defaultTranscriptionModel: String = "",
)

class AppPrefs(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_SCHEME = stringPreferencesKey("color_scheme")
        val LOOK_STYLE = stringPreferencesKey("look_style")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val RECORDING_QUALITY = stringPreferencesKey("recording_quality")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_upload")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on_recording")
        val SILENCE_WARNING = booleanPreferencesKey("silence_warning_enabled")
        val DEFAULT_FOLDER_ID = longPreferencesKey("default_folder_id")
        val DEFAULT_MODEL = stringPreferencesKey("default_transcription_model")
    }

    val prefs: Flow<UserPrefs> = context.speakrPrefs.data.map { p ->
        UserPrefs(
            themeMode = ThemeMode.fromId(p[Keys.THEME_MODE]),
            colorScheme = SpeakrColorScheme.fromId(p[Keys.COLOR_SCHEME]),
            lookStyle = LookStyle.fromId(p[Keys.LOOK_STYLE]),
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            playbackSpeed = p[Keys.PLAYBACK_SPEED] ?: 1.0f,
            recordingQuality = RecordingQuality.fromId(p[Keys.RECORDING_QUALITY]),
            wifiOnlyUpload = p[Keys.WIFI_ONLY] ?: false,
            keepScreenOnRecording = p[Keys.KEEP_SCREEN_ON] ?: true,
            silenceWarningEnabled = p[Keys.SILENCE_WARNING] ?: true,
            defaultFolderId = p[Keys.DEFAULT_FOLDER_ID],
            defaultTranscriptionModel = p[Keys.DEFAULT_MODEL] ?: "",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.speakrPrefs.edit { it[Keys.THEME_MODE] = mode.id }
    suspend fun setColorScheme(scheme: SpeakrColorScheme) = context.speakrPrefs.edit { it[Keys.COLOR_SCHEME] = scheme.id }
    suspend fun setLookStyle(style: LookStyle) = context.speakrPrefs.edit { it[Keys.LOOK_STYLE] = style.id }
    suspend fun setDynamicColor(enabled: Boolean) = context.speakrPrefs.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun setPlaybackSpeed(speed: Float) = context.speakrPrefs.edit { it[Keys.PLAYBACK_SPEED] = speed }
    suspend fun setRecordingQuality(q: RecordingQuality) = context.speakrPrefs.edit { it[Keys.RECORDING_QUALITY] = q.id }
    suspend fun setWifiOnlyUpload(enabled: Boolean) = context.speakrPrefs.edit { it[Keys.WIFI_ONLY] = enabled }
    suspend fun setKeepScreenOnRecording(enabled: Boolean) = context.speakrPrefs.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    suspend fun setSilenceWarning(enabled: Boolean) = context.speakrPrefs.edit { it[Keys.SILENCE_WARNING] = enabled }
    suspend fun setDefaultFolderId(id: Long?) = context.speakrPrefs.edit {
        if (id == null) it.remove(Keys.DEFAULT_FOLDER_ID) else it[Keys.DEFAULT_FOLDER_ID] = id
    }
    suspend fun setDefaultModel(model: String) = context.speakrPrefs.edit { it[Keys.DEFAULT_MODEL] = model }
}
