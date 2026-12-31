package com.mediafetch.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediafetch.app.MediaFetchApp
import com.mediafetch.app.data.model.AudioFormat
import com.mediafetch.app.data.model.DownloadRequestSpec
import com.mediafetch.app.data.model.MediaKind
import com.mediafetch.app.data.model.MediaMetadata
import com.mediafetch.app.data.model.PlatformType
import com.mediafetch.app.data.model.VideoContainer
import com.mediafetch.app.engine.YtDlpEngine
import com.mediafetch.app.util.FormatUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val urlInput: String = "",
    val detectedPlatform: PlatformType? = null,
    val isFetching: Boolean = false,
    val fetchingStatus: String = "Fetching media info…",
    val isUpdatingEngine: Boolean = false,
    val metadata: MediaMetadata? = null,
    val errorMessage: String? = null,
    val selectedKind: MediaKind = MediaKind.VIDEO,
    val selectedVideoHeight: Int = 1080,
    val selectedVideoContainer: VideoContainer = VideoContainer.MP4,
    val selectedAudioFormat: AudioFormat = AudioFormat.MP3,
    val selectedAudioBitrate: Int = 192,
    val selectedPlaylistIds: Set<String> = emptySet(),
    val isQueueing: Boolean = false
)

sealed class HomeEvent {
    data class ShowMessage(val message: String) : HomeEvent()
    data object NavigateToLibrary : HomeEvent()
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MediaFetchApp
    private val repository = app.repository

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>()
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    private var fetchJob: Job? = null

    init {
        viewModelScope.launch {
            val defaults = repository.preferences.settingsFlow.first()
            _uiState.update {
                it.copy(
                    selectedVideoHeight = defaults.defaultVideoQuality,
                    selectedVideoContainer = if (defaults.defaultVideoContainer.equals("webm", true)) {
                        VideoContainer.WEBM
                    } else {
                        VideoContainer.MP4
                    },
                    selectedAudioFormat = when (defaults.defaultAudioFormat.lowercase()) {
                        "m4a" -> AudioFormat.M4A
                        "wav" -> AudioFormat.WAV
                        else -> AudioFormat.MP3
                    },
                    selectedAudioBitrate = defaults.defaultAudioBitrate
                )
            }
        }
    }

    fun onUrlChanged(text: String) {
        val extracted = FormatUtils.extractFirstUrl(text)
        _uiState.update {
            it.copy(
                urlInput = text,
                detectedPlatform = extracted?.let { u -> PlatformType.detect(u) },
                errorMessage = if (text.isBlank()) null else it.errorMessage
            )
        }
    }

    fun onPasteOrSharedUrl(rawText: String) {
        val extracted = FormatUtils.extractFirstUrl(rawText)
        if (extracted == null) {
            _uiState.update {
                it.copy(
                    urlInput = rawText.trim(),
                    errorMessage = "No valid HTTP/HTTPS link found in pasted text."
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                urlInput = extracted,
                detectedPlatform = PlatformType.detect(extracted),
                errorMessage = null
            )
        }
        fetchMetadata(extracted)
    }

    fun clearInput() {
        fetchJob?.cancel()
        _uiState.update {
            it.copy(
                urlInput = "",
                detectedPlatform = null,
                isFetching = false,
                metadata = null,
                errorMessage = null,
                selectedPlaylistIds = emptySet()
            )
        }
    }

    fun fetchMetadata(overrideUrl: String? = null) {
        val raw = overrideUrl ?: _uiState.value.urlInput
        val url = FormatUtils.extractFirstUrl(raw)
        if (url == null) {
            _uiState.update {
                it.copy(errorMessage = "Please enter a valid video or audio URL.")
            }
            return
        }

        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val defaults = repository.preferences.settingsFlow.first()
            _uiState.update {
                it.copy(
                    urlInput = url,
                    detectedPlatform = PlatformType.detect(url),
                    isFetching = true,
                    fetchingStatus = "Preparing engine…",
                    metadata = null,
                    errorMessage = null,
                    selectedPlaylistIds = emptySet(),
                    selectedVideoHeight = defaults.defaultVideoQuality
                )
            }

            val result = YtDlpEngine.fetchMetadata(app, url) { status ->
                _uiState.update { it.copy(fetchingStatus = status) }
            }
            YtDlpEngine.getCurrentVersion(app)?.let { ver ->
                runCatching { repository.preferences.setYtDlpVersion(ver) }
            }
            result.fold(
                onSuccess = { meta ->
                    _uiState.update {
                        it.copy(
                            isFetching = false,
                            metadata = meta,
                            detectedPlatform = meta.platform,
                            selectedPlaylistIds = if (meta.isPlaylist) {
                                meta.playlistItems.map { entry -> entry.id }.toSet()
                            } else {
                                emptySet()
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isFetching = false,
                            errorMessage = err.message ?: "Failed to fetch video info."
                        )
                    }
                }
            )
        }
    }

    fun updateYtDlpAndRetry() {
        val currentUrl = _uiState.value.urlInput
        if (_uiState.value.isUpdatingEngine) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingEngine = true,
                    isFetching = true,
                    fetchingStatus = "Updating yt-dlp (Nightly)…",
                    errorMessage = null
                )
            }
            when (val res = YtDlpEngine.updateBinary(app, useNightly = true)) {
                is com.mediafetch.app.engine.UpdateResult.Updated -> {
                    repository.preferences.setYtDlpVersion(res.version)
                    _events.emit(HomeEvent.ShowMessage("Updated yt-dlp to ${res.version}"))
                }
                is com.mediafetch.app.engine.UpdateResult.AlreadyUpToDate -> {
                    YtDlpEngine.getCurrentVersion(app)?.let { repository.preferences.setYtDlpVersion(it) }
                    _events.emit(HomeEvent.ShowMessage("yt-dlp is already up to date"))
                }
                is com.mediafetch.app.engine.UpdateResult.Failed -> {
                    _events.emit(HomeEvent.ShowMessage("Update failed: ${res.message}"))
                }
            }
            _uiState.update { it.copy(isUpdatingEngine = false, isFetching = false) }
            if (currentUrl.isNotBlank()) {
                fetchMetadata(currentUrl)
            }
        }
    }

    fun selectMediaKind(kind: MediaKind) {
        _uiState.update { it.copy(selectedKind = kind) }
    }

    fun selectVideoHeight(height: Int) {
        _uiState.update { it.copy(selectedVideoHeight = height) }
    }

    fun selectVideoContainer(container: VideoContainer) {
        _uiState.update { it.copy(selectedVideoContainer = container) }
    }

    fun selectAudioFormat(format: AudioFormat) {
        _uiState.update { it.copy(selectedAudioFormat = format) }
    }

    fun selectAudioBitrate(kbps: Int) {
        _uiState.update { it.copy(selectedAudioBitrate = kbps) }
    }

    fun togglePlaylistItem(entryId: String) {
        _uiState.update { state ->
            val current = state.selectedPlaylistIds.toMutableSet()
            if (!current.add(entryId)) current.remove(entryId)
            state.copy(selectedPlaylistIds = current)
        }
    }

    fun setAllPlaylistSelected(selectAll: Boolean) {
        _uiState.update { state ->
            val items = state.metadata?.playlistItems.orEmpty()
            state.copy(
                selectedPlaylistIds = if (selectAll) items.map { it.id }.toSet() else emptySet()
            )
        }
    }

    fun startDownload() {
        val state = _uiState.value
        val meta = state.metadata ?: return
        if (state.isQueueing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isQueueing = true) }
            try {
                if (meta.isPlaylist) {
                    val chosen = meta.playlistItems.filter { it.id in state.selectedPlaylistIds }
                    if (chosen.isEmpty()) {
                        _events.emit(HomeEvent.ShowMessage("Select at least one playlist item."))
                        return@launch
                    }
                    val specs = chosen.map { entry ->
                        DownloadRequestSpec(
                            url = entry.url,
                            title = entry.title,
                            author = entry.author,
                            thumbnailUrl = entry.thumbnailUrl,
                            platform = meta.platform,
                            durationSec = entry.durationSec,
                            mediaKind = state.selectedKind,
                            videoHeight = state.selectedVideoHeight,
                            container = if (state.selectedKind == MediaKind.VIDEO) {
                                state.selectedVideoContainer.ext
                            } else {
                                state.selectedAudioFormat.ext
                            },
                            audioBitrateKbps = state.selectedAudioBitrate
                        )
                    }
                    repository.enqueueBatch(specs)
                    _events.emit(
                        HomeEvent.ShowMessage("Queued ${specs.size} playlist items for download")
                    )
                } else {
                    val spec = DownloadRequestSpec(
                        url = meta.url,
                        title = meta.title,
                        author = meta.author,
                        thumbnailUrl = meta.thumbnailUrl,
                        platform = meta.platform,
                        durationSec = meta.durationSec,
                        mediaKind = state.selectedKind,
                        videoHeight = state.selectedVideoHeight,
                        container = if (state.selectedKind == MediaKind.VIDEO) {
                            state.selectedVideoContainer.ext
                        } else {
                            state.selectedAudioFormat.ext
                        },
                        audioBitrateKbps = state.selectedAudioBitrate
                    )
                    repository.enqueueDownload(spec)
                    _events.emit(HomeEvent.ShowMessage("Download started: ${meta.title}"))
                }
                _events.emit(HomeEvent.NavigateToLibrary)
            } finally {
                _uiState.update { it.copy(isQueueing = false) }
            }
        }
    }
}
