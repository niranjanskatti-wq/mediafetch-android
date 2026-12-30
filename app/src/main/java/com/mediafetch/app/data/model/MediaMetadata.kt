package com.mediafetch.app.data.model

data class MediaMetadata(
    val id: String,
    val url: String,
    val title: String,
    val author: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val platform: PlatformType,
    val isPlaylist: Boolean = false,
    val playlistItems: List<PlaylistEntry> = emptyList(),
    val videoOptions: List<VideoOption> = VideoOption.defaults(durationSec),
    val audioOptions: List<AudioOption> = AudioOption.defaults(durationSec)
)

data class PlaylistEntry(
    val id: String,
    val url: String,
    val title: String,
    val author: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val index: Int
)

enum class VideoContainer(val ext: String, val label: String) {
    MP4("mp4", "MP4"),
    WEBM("webm", "WebM")
}

enum class AudioFormat(val ext: String, val label: String) {
    MP3("mp3", "MP3"),
    M4A("m4a", "M4A"),
    WAV("wav", "WAV")
}

data class VideoOption(
    val height: Int,
    val label: String,
    val container: VideoContainer,
    val estimatedSizeBytes: Long
) {
    companion object {
        val RESOLUTIONS = listOf(
            2160 to "4K (2160p)",
            1440 to "1440p QHD",
            1080 to "1080p HD",
            720 to "720p HD",
            480 to "480p SD",
            360 to "360p"
        )

        fun estimatedBitrateKbps(height: Int, container: VideoContainer): Int {
            val base = when {
                height >= 2160 -> 14000
                height >= 1440 -> 8000
                height >= 1080 -> 4200
                height >= 720 -> 2400
                height >= 480 -> 1100
                else -> 650
            }
            return if (container == VideoContainer.WEBM) (base * 0.85).toInt() else base
        }

        fun defaults(durationSec: Long): List<VideoOption> {
            return RESOLUTIONS.map { (height, label) ->
                val kbps = estimatedBitrateKbps(height, VideoContainer.MP4)
                val est = if (durationSec > 0) (kbps.toLong() * 1000L / 8L) * durationSec else 0L
                VideoOption(height, label, VideoContainer.MP4, est)
            }
        }
    }
}

data class AudioOption(
    val format: AudioFormat,
    val bitrateKbps: Int,
    val estimatedSizeBytes: Long
) {
    companion object {
        val BITRATES = listOf(320, 192, 128)

        fun estimateSize(format: AudioFormat, bitrateKbps: Int, durationSec: Long): Long {
            if (durationSec <= 0) return 0L
            return when (format) {
                AudioFormat.WAV -> 44100L * 2L * 2L * durationSec // 16-bit stereo PCM
                else -> (bitrateKbps.toLong() * 1000L / 8L) * durationSec
            }
        }

        fun defaults(durationSec: Long): List<AudioOption> {
            return BITRATES.map { kbps ->
                AudioOption(AudioFormat.MP3, kbps, estimateSize(AudioFormat.MP3, kbps, durationSec))
            }
        }
    }
}
