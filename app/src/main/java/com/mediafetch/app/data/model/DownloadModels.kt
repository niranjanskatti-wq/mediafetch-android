package com.mediafetch.app.data.model

enum class MediaKind {
    VIDEO,
    AUDIO
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PROCESSING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadRequestSpec(
    val url: String,
    val title: String,
    val author: String,
    val thumbnailUrl: String?,
    val platform: PlatformType,
    val durationSec: Long,
    val mediaKind: MediaKind,
    val videoHeight: Int = 1080,
    val container: String = "mp4", // mp4, webm, mp3, m4a, wav
    val audioBitrateKbps: Int = 192
)
