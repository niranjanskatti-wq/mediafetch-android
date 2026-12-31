package com.mediafetch.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediafetch.app.MediaFetchApp
import com.mediafetch.app.data.prefs.UserSettings
import com.mediafetch.app.engine.UpdateResult
import com.mediafetch.app.engine.YtDlpEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MediaFetchApp
    private val prefs = app.repository.preferences

    val settings: StateFlow<UserSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserSettings()
    )

    private val _isUpdatingYtDlp = MutableStateFlow(false)
    val isUpdatingYtDlp: StateFlow<Boolean> = _isUpdatingYtDlp.asStateFlow()

    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()

    fun setDefaultVideoQuality(height: Int) {
        viewModelScope.launch { prefs.setDefaultVideoQuality(height) }
    }

    fun setDefaultVideoContainer(container: String) {
        viewModelScope.launch { prefs.setDefaultVideoContainer(container) }
    }

    fun setDefaultAudioFormat(format: String) {
        viewModelScope.launch { prefs.setDefaultAudioFormat(format) }
    }

    fun setDefaultAudioBitrate(kbps: Int) {
        viewModelScope.launch { prefs.setDefaultAudioBitrate(kbps) }
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch { prefs.setWifiOnly(wifiOnly) }
    }

    fun updateYtDlp() {
        if (_isUpdatingYtDlp.value) return
        viewModelScope.launch {
            _isUpdatingYtDlp.value = true
            _updateMessage.value = "Updating yt-dlp (Nightly)…"
            when (val result = YtDlpEngine.updateBinary(app, useNightly = true)) {
                is UpdateResult.Updated -> {
                    prefs.setYtDlpVersion(result.version)
                    _updateMessage.value = "Updated yt-dlp to ${result.version}"
                }
                is UpdateResult.AlreadyUpToDate -> {
                    val current = YtDlpEngine.getCurrentVersion(app) ?: settings.value.ytDlpVersion
                    prefs.setYtDlpVersion(current)
                    _updateMessage.value = "yt-dlp is already up to date ($current)"
                }
                is UpdateResult.Failed -> {
                    _updateMessage.value = "Update failed: ${result.message}"
                }
            }
            _isUpdatingYtDlp.value = false
        }
    }

    fun clearUpdateMessage() {
        _updateMessage.value = null
    }
}
