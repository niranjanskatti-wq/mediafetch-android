package com.mediafetch.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mediafetch.app.data.model.DownloadStatus
import com.mediafetch.app.data.model.MediaKind
import com.mediafetch.app.data.model.PlatformType

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val author: String,
    val thumbnailUrl: String?,
    val platformName: String,
    val durationSec: Long,
    val mediaKind: String, // VIDEO or AUDIO
    val qualityLabel: String, // e.g., "1080p • MP4" or "320kbps • MP3"
    val videoHeight: Int,
    val container: String, // mp4, webm, mp3, m4a, wav
    val audioBitrateKbps: Int,
    val status: String, // QUEUED, DOWNLOADING, PROCESSING, COMPLETED, FAILED, CANCELLED
    val progress: Float = 0f, // 0..100
    val speedText: String = "",
    val etaSeconds: Long = -1L,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val contentUri: String? = null, // MediaStore content:// URI for playback/sharing
    val localPath: String? = null, // Absolute path fallback when available
    val errorMessage: String? = null,
    val workId: String? = null,
    val processId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    val platformEnum: PlatformType
        get() = runCatching { PlatformType.valueOf(platformName) }.getOrDefault(PlatformType.GENERIC)

    val kindEnum: MediaKind
        get() = runCatching { MediaKind.valueOf(mediaKind) }.getOrDefault(MediaKind.VIDEO)

    val statusEnum: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED)

    val isAudio: Boolean
        get() = kindEnum == MediaKind.AUDIO
}
