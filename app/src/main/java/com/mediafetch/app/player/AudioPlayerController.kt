package com.mediafetch.app.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mediafetch.app.data.db.DownloadEntity
import com.mediafetch.app.engine.MediaStoreHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackState(
    val isVisible: Boolean = false,
    val currentTrackId: Long? = null,
    val title: String = "",
    val author: String = "",
    val thumbnailUrl: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val currentEntity: DownloadEntity? = null
)

class AudioPlayerController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var trackMap: Map<String, DownloadEntity> = emptyMap()

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else stopProgressPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromPlayer()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromPlayer()
        }
    }

    private fun ensureController(onReady: (MediaController) -> Unit) {
        val existing = controller
        if (existing != null) {
            onReady(existing)
            return
        }

        val token = SessionToken(appContext, ComponentName(appContext, AudioPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                ctrl.removeListener(playerListener)
                ctrl.addListener(playerListener)
                syncFromPlayer()
                onReady(ctrl)
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun playAudioTrack(selected: DownloadEntity, allAudioTracks: List<DownloadEntity>) {
        val playableList = allAudioTracks.filter {
            MediaStoreHelper.resolvePlayableUri(it.contentUri, it.localPath) != null
        }.ifEmpty { listOf(selected) }

        trackMap = playableList.associateBy { it.id.toString() }
        val startIndex = playableList.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)

        val mediaItems = playableList.mapNotNull { track ->
            val uri = MediaStoreHelper.resolvePlayableUri(track.contentUri, track.localPath)
                ?: return@mapNotNull null
            val meta = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.author)
                .setArtworkUri(track.thumbnailUrl?.let { runCatching { Uri.parse(it) }.getOrNull() })
                .build()
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(uri)
                .setMediaMetadata(meta)
                .build()
        }

        if (mediaItems.isEmpty()) return

        ensureController { ctrl ->
            ctrl.setMediaItems(mediaItems, startIndex.coerceIn(0, mediaItems.lastIndex), 0L)
            ctrl.prepare()
            ctrl.play()
            _state.update {
                it.copy(
                    isVisible = true,
                    currentTrackId = selected.id,
                    title = selected.title,
                    author = selected.author,
                    thumbnailUrl = selected.thumbnailUrl,
                    isPlaying = true,
                    durationMs = selected.durationSec * 1000L,
                    positionMs = 0L,
                    hasNext = ctrl.hasNextMediaItem(),
                    hasPrevious = ctrl.hasPreviousMediaItem(),
                    currentEntity = selected
                )
            }
            startProgressPolling()
        }
    }

    fun togglePlayPause() {
        ensureController { ctrl ->
            if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
        }
    }

    fun pauseIfPlaying() {
        controller?.let { if (it.isPlaying) it.pause() }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekNext() {
        controller?.let {
            if (it.hasNextMediaItem()) it.seekToNextMediaItem()
        }
    }

    fun seekPrevious() {
        controller?.let {
            if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
        }
    }

    fun dismiss() {
        stopProgressPolling()
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        _state.value = AudioPlaybackState(isVisible = false)
    }

    private fun syncFromPlayer() {
        val ctrl = controller ?: return
        val item = ctrl.currentMediaItem
        if (item == null) {
            _state.update { it.copy(isVisible = false, isPlaying = false) }
            return
        }
        val entity = trackMap[item.mediaId]
        val meta = item.mediaMetadata
        val dur = ctrl.duration.takeIf { it > 0L } ?: (entity?.durationSec?.times(1000L) ?: 0L)
        _state.update {
            it.copy(
                isVisible = true,
                currentTrackId = item.mediaId.toLongOrNull() ?: it.currentTrackId,
                title = meta.title?.toString()?.takeIf { t -> t.isNotBlank() } ?: entity?.title ?: it.title,
                author = meta.artist?.toString()?.takeIf { a -> a.isNotBlank() } ?: entity?.author ?: it.author,
                thumbnailUrl = meta.artworkUri?.toString() ?: entity?.thumbnailUrl ?: it.thumbnailUrl,
                isPlaying = ctrl.isPlaying,
                positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                durationMs = dur,
                hasNext = ctrl.hasNextMediaItem(),
                hasPrevious = ctrl.hasPreviousMediaItem(),
                currentEntity = entity ?: it.currentEntity
            )
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null) {
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.update {
                        it.copy(
                            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                            durationMs = dur,
                            isPlaying = ctrl.isPlaying,
                            hasNext = ctrl.hasNextMediaItem(),
                            hasPrevious = ctrl.hasPreviousMediaItem()
                        )
                    }
                }
                delay(400L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        stopProgressPolling()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
    }
}
