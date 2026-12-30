package com.mediafetch.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediafetch.app.MediaFetchApp
import com.mediafetch.app.data.db.DownloadEntity
import com.mediafetch.app.data.model.DownloadStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    ACTIVE("Queue")
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MediaFetchApp
    private val repository = app.repository

    val allDownloads: StateFlow<List<DownloadEntity>> = repository.allDownloads.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val completedAudio: StateFlow<List<DownloadEntity>> = repository.completedAudio.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    fun setFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun cancel(entity: DownloadEntity) {
        viewModelScope.launch { repository.cancelDownload(entity) }
    }

    fun retry(entity: DownloadEntity) {
        viewModelScope.launch { repository.retryDownload(entity) }
    }

    fun delete(entity: DownloadEntity) {
        viewModelScope.launch {
            if (app.audioController.state.value.currentTrackId == entity.id) {
                app.audioController.dismiss()
            }
            repository.deleteDownload(entity, deleteFile = true)
        }
    }

    fun clearFailed() {
        viewModelScope.launch { repository.clearInactiveQueueItems() }
    }

    fun playAudio(entity: DownloadEntity) {
        val list = completedAudio.value.ifEmpty { listOf(entity) }
        app.audioController.playAudioTrack(entity, list)
    }

    fun isActive(entity: DownloadEntity): Boolean {
        return entity.statusEnum in setOf(
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PROCESSING
        )
    }
}
