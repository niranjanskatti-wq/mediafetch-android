package com.mediafetch.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mediafetch_prefs")

data class UserSettings(
    val defaultVideoQuality: Int = 1080,
    val defaultVideoContainer: String = "mp4",
    val defaultAudioFormat: String = "mp3",
    val defaultAudioBitrate: Int = 192,
    val wifiOnly: Boolean = false,
    val ytDlpVersion: String = "Bundled"
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val DEFAULT_VIDEO_QUALITY = intPreferencesKey("default_video_quality")
        val DEFAULT_VIDEO_CONTAINER = stringPreferencesKey("default_video_container")
        val DEFAULT_AUDIO_FORMAT = stringPreferencesKey("default_audio_format")
        val DEFAULT_AUDIO_BITRATE = intPreferencesKey("default_audio_bitrate")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val YTDLP_VERSION = stringPreferencesKey("ytdlp_version")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            UserSettings(
                defaultVideoQuality = prefs[Keys.DEFAULT_VIDEO_QUALITY] ?: 1080,
                defaultVideoContainer = prefs[Keys.DEFAULT_VIDEO_CONTAINER] ?: "mp4",
                defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT] ?: "mp3",
                defaultAudioBitrate = prefs[Keys.DEFAULT_AUDIO_BITRATE] ?: 192,
                wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
                ytDlpVersion = prefs[Keys.YTDLP_VERSION] ?: "Bundled"
            )
        }

    suspend fun setDefaultVideoQuality(height: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_VIDEO_QUALITY] = height }
    }

    suspend fun setDefaultVideoContainer(container: String) {
        context.dataStore.edit { it[Keys.DEFAULT_VIDEO_CONTAINER] = container }
    }

    suspend fun setDefaultAudioFormat(format: String) {
        context.dataStore.edit { it[Keys.DEFAULT_AUDIO_FORMAT] = format }
    }

    suspend fun setDefaultAudioBitrate(kbps: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_AUDIO_BITRATE] = kbps }
    }

    suspend fun setWifiOnly(wifiOnly: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY] = wifiOnly }
    }

    suspend fun setYtDlpVersion(version: String) {
        context.dataStore.edit { it[Keys.YTDLP_VERSION] = version }
    }
}
