package com.mediafetch.app.engine

import android.content.Context
import com.mediafetch.app.data.model.AudioFormat
import com.mediafetch.app.data.model.AudioOption
import com.mediafetch.app.data.model.MediaMetadata
import com.mediafetch.app.data.model.PlatformType
import com.mediafetch.app.data.model.PlaylistEntry
import com.mediafetch.app.data.model.VideoContainer
import com.mediafetch.app.data.model.VideoOption
import com.mediafetch.app.util.FormatUtils
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class DownloadProgressUpdate(
    val percent: Float,
    val etaSeconds: Long,
    val speedText: String,
    val isMergingOrConverting: Boolean
)

sealed class UpdateResult {
    data class Updated(val version: String) : UpdateResult()
    data object AlreadyUpToDate : UpdateResult()
    data class Failed(val message: String) : UpdateResult()
}

object YtDlpEngine {
    private val initMutex = Mutex()
    @Volatile
    private var isInitialized = false

    suspend fun ensureInitialized(context: Context) {
        if (isInitialized) return
        initMutex.withLock {
            if (isInitialized) return
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                // Safeguard against youtubedl-android ffmpeg missing libc++_shared.so
                runCatching {
                    val pkgRoot = File(appContext.noBackupFilesDir, "youtubedl-android/packages")
                    val pyCpp = File(pkgRoot, "python/usr/lib/libc++_shared.so")
                    val ffCpp = File(pkgRoot, "ffmpeg/usr/lib/libc++_shared.so")
                    if (pyCpp.exists() && (!ffCpp.exists() || ffCpp.length() != pyCpp.length())) {
                        ffCpp.parentFile?.mkdirs()
                        pyCpp.copyTo(ffCpp, overwrite = true)
                    }
                }
                isInitialized = true
            }
        }
    }

    fun getCurrentVersion(context: Context): String? {
        return runCatching {
            YoutubeDL.getInstance().version(context.applicationContext)
        }.getOrNull()
    }

    suspend fun updateBinary(context: Context): UpdateResult = withContext(Dispatchers.IO) {
        try {
            ensureInitialized(context)
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context.applicationContext,
                YoutubeDL.UpdateChannel.STABLE
            )
            val ver = getCurrentVersion(context) ?: "Latest"
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> UpdateResult.Updated(ver)
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> UpdateResult.AlreadyUpToDate
                else -> UpdateResult.Updated(ver)
            }
        } catch (e: Exception) {
            UpdateResult.Failed(friendlyError(e))
        }
    }

    suspend fun fetchMetadata(context: Context, rawUrl: String): Result<MediaMetadata> =
        withContext(Dispatchers.IO) {
            val url = FormatUtils.extractFirstUrl(rawUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Please enter a valid video or audio URL."))

            try {
                ensureInitialized(context)
                val platform = PlatformType.detect(url)

                if (PlatformType.isLikelyYouTubePlaylist(url)) {
                    val playlistResult = runCatching { fetchPlaylistMetadata(url, platform) }.getOrNull()
                    if (playlistResult != null && playlistResult.playlistItems.isNotEmpty()) {
                        return@withContext Result.success(playlistResult)
                    }
                }

                val request = YoutubeDLRequest(url).apply {
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addOption("--socket-timeout", "15")
                }

                val info = YoutubeDL.getInstance().getInfo(request)
                val durationSec = info.duration.toLong().coerceAtLeast(0L)
                val formats = info.formats.orEmpty()

                val videoOptions = buildVideoOptions(formats, durationSec)
                val audioOptions = buildAudioOptions(durationSec)

                val metadata = MediaMetadata(
                    id = info.id ?: url.hashCode().toString(),
                    url = url,
                    title = info.title?.takeIf { it.isNotBlank() } ?: "Untitled Media",
                    author = info.uploader?.takeIf { it.isNotBlank() }
                        ?: info.extractor ?: platform.displayName,
                    durationSec = durationSec,
                    thumbnailUrl = info.thumbnail,
                    platform = platform,
                    isPlaylist = false,
                    videoOptions = videoOptions,
                    audioOptions = audioOptions
                )
                Result.success(metadata)
            } catch (e: Exception) {
                Result.failure(Exception(friendlyError(e)))
            }
        }

    private fun fetchPlaylistMetadata(url: String, platform: PlatformType): MediaMetadata? {
        val request = YoutubeDLRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--playlist-end", "100")
            addOption("--socket-timeout", "15")
        }
        val response = YoutubeDL.getInstance().execute(request)
        val out = response.out
        if (out.isBlank()) return null

        val json = JSONObject(out)
        val entriesJson = json.optJSONArray("entries") ?: return null
        if (entriesJson.length() == 0) return null

        val entries = mutableListOf<PlaylistEntry>()
        for (i in 0 until entriesJson.length()) {
            val item = entriesJson.optJSONObject(i) ?: continue
            val itemId = item.optString("id")
            if (itemId.isBlank()) continue
            val rawItemUrl = item.optString("url")
            val itemUrl = if (rawItemUrl.startsWith("http")) {
                rawItemUrl
            } else {
                "https://www.youtube.com/watch?v=$itemId"
            }
            val thumb = item.optString("thumbnail").takeIf { it.isNotBlank() }
                ?: item.optJSONArray("thumbnails")?.let { arr ->
                    if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
                }
                ?: "https://i.ytimg.com/vi/$itemId/mqdefault.jpg"

            val title = item.optString("title").takeIf { it.isNotBlank() && it != "[Private video]" }
                ?: "Video ${i + 1}"
            val uploader = item.optString("uploader").takeIf { it.isNotBlank() }
                ?: item.optString("channel").takeIf { it.isNotBlank() }
                ?: json.optString("uploader").ifBlank { "YouTube" }
            val dur = item.optDouble("duration", 0.0).toLong().coerceAtLeast(0L)

            entries.add(
                PlaylistEntry(
                    id = itemId,
                    url = itemUrl,
                    title = title,
                    author = uploader,
                    durationSec = dur,
                    thumbnailUrl = thumb,
                    index = i + 1
                )
            )
        }

        if (entries.isEmpty()) return null

        val playlistTitle = json.optString("title").takeIf { it.isNotBlank() } ?: "YouTube Playlist"
        val playlistAuthor = json.optString("uploader").takeIf { it.isNotBlank() }
            ?: json.optString("channel").ifBlank { "YouTube" }

        return MediaMetadata(
            id = json.optString("id").ifBlank { url.hashCode().toString() },
            url = url,
            title = playlistTitle,
            author = playlistAuthor,
            durationSec = entries.sumOf { it.durationSec },
            thumbnailUrl = entries.firstOrNull()?.thumbnailUrl,
            platform = platform,
            isPlaylist = true,
            playlistItems = entries
        )
    }

    private fun buildVideoOptions(formats: List<VideoFormat>, durationSec: Long): List<VideoOption> {
        val availableHeights = formats
            .filter { it.vcodec != null && it.vcodec != "none" && it.height > 0 }
            .map { it.height }
            .toSet()

        val bestAudioSize = formats
            .filter { (it.vcodec == null || it.vcodec == "none") && it.acodec != null && it.acodec != "none" }
            .maxOfOrNull { it.fileSize.takeIf { s -> s > 0 } ?: it.fileSizeApproximate }
            ?: FormatUtils.estimateSizeFromBitrate(128, durationSec)

        return VideoOption.RESOLUTIONS.map { (targetHeight, label) ->
            // Match exact or closest lower resolution for realistic size estimate
            val bestVideo = formats
                .filter { it.vcodec != null && it.vcodec != "none" && it.height in 1..targetHeight }
                .maxWithOrNull(compareBy({ it.height }, { it.tbr }))

            val rawSize = if (bestVideo != null) {
                val vSize = when {
                    bestVideo.fileSize > 0 -> bestVideo.fileSize
                    bestVideo.fileSizeApproximate > 0 -> bestVideo.fileSizeApproximate
                    bestVideo.tbr > 0 && durationSec > 0 -> FormatUtils.estimateSizeFromBitrate(bestVideo.tbr.toInt(), durationSec)
                    else -> 0L
                }
                val needsAudio = bestVideo.acodec == null || bestVideo.acodec == "none"
                if (vSize > 0) vSize + if (needsAudio) bestAudioSize else 0L else 0L
            } else {
                0L
            }

            val finalEstimate = if (rawSize > 0L) {
                rawSize
            } else {
                FormatUtils.estimateSizeFromBitrate(
                    VideoOption.estimatedBitrateKbps(targetHeight, VideoContainer.MP4),
                    durationSec
                )
            }

            val displayLabel = if (availableHeights.isNotEmpty() && targetHeight > (availableHeights.maxOrNull() ?: 0)) {
                "$label (Max available)"
            } else {
                label
            }

            VideoOption(
                height = targetHeight,
                label = displayLabel,
                container = VideoContainer.MP4,
                estimatedSizeBytes = finalEstimate
            )
        }
    }

    private fun buildAudioOptions(durationSec: Long): List<AudioOption> {
        return AudioOption.BITRATES.map { kbps ->
            AudioOption(
                format = AudioFormat.MP3,
                bitrateKbps = kbps,
                estimatedSizeBytes = AudioOption.estimateSize(AudioFormat.MP3, kbps, durationSec)
            )
        }
    }

    suspend fun downloadVideo(
        context: Context,
        url: String,
        outputDir: File,
        fileBaseName: String,
        maxHeight: Int,
        container: String,
        processId: String,
        onProgress: (DownloadProgressUpdate) -> Unit
    ): File = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        if (!outputDir.exists()) outputDir.mkdirs()

        val ext = container.lowercase().let { if (it == "webm") "webm" else "mp4" }
        val outputTemplate = File(outputDir, "$fileBaseName.%(ext)s").absolutePath

        val formatSelector = if (ext == "mp4") {
            "bestvideo[height<=$maxHeight][ext=mp4]+bestaudio[ext=m4a]/" +
                "bestvideo[height<=$maxHeight]+bestaudio/" +
                "best[height<=$maxHeight][ext=mp4]/" +
                "best[height<=$maxHeight]/best"
        } else {
            "bestvideo[height<=$maxHeight][ext=webm]+bestaudio[ext=webm]/" +
                "bestvideo[height<=$maxHeight]+bestaudio/" +
                "best[height<=$maxHeight]/best"
        }

        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--no-warnings")
            addOption("--newline")
            addOption("--retries", "6")
            addOption("--fragment-retries", "6")
            addOption("--socket-timeout", "20")
            addOption("-f", formatSelector)
            addOption("--merge-output-format", ext)
            addOption("-o", outputTemplate)
        }

        var lastSpeed = ""
        YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
            val speed = FormatUtils.parseSpeedFromLog(line)
            if (speed != null) lastSpeed = speed
            val merging = line.contains("[Merger]", ignoreCase = true) ||
                line.contains("[Fixup", ignoreCase = true) ||
                line.contains("Merging formats", ignoreCase = true) ||
                line.contains("[VideoConvertor]", ignoreCase = true)
            onProgress(
                DownloadProgressUpdate(
                    percent = progress.coerceIn(0f, 100f),
                    etaSeconds = etaInSeconds,
                    speedText = lastSpeed,
                    isMergingOrConverting = merging
                )
            )
        }

        findOutputFile(outputDir, fileBaseName, ext)
            ?: throw IllegalStateException("Download completed but output file could not be located.")
    }

    suspend fun downloadAudio(
        context: Context,
        url: String,
        outputDir: File,
        fileBaseName: String,
        audioFormat: String,
        bitrateKbps: Int,
        processId: String,
        onProgress: (DownloadProgressUpdate) -> Unit
    ): File = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        if (!outputDir.exists()) outputDir.mkdirs()

        val ext = when (audioFormat.lowercase()) {
            "m4a" -> "m4a"
            "wav" -> "wav"
            else -> "mp3"
        }
        val outputTemplate = File(outputDir, "$fileBaseName.%(ext)s").absolutePath

        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--no-warnings")
            addOption("--newline")
            addOption("--retries", "6")
            addOption("--fragment-retries", "6")
            addOption("--socket-timeout", "20")
            addOption("-f", "bestaudio/best")
            addOption("-x")
            addOption("--audio-format", ext)
            if (ext != "wav") {
                addOption("--audio-quality", "${bitrateKbps}K")
            }
            addOption("--embed-metadata")
            addOption("-o", outputTemplate)
        }

        var lastSpeed = ""
        YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
            val speed = FormatUtils.parseSpeedFromLog(line)
            if (speed != null) lastSpeed = speed
            val converting = line.contains("[ExtractAudio]", ignoreCase = true) ||
                line.contains("[Metadata]", ignoreCase = true) ||
                line.contains("[FFmpeg", ignoreCase = true) ||
                line.contains("Destination:", ignoreCase = true) && progress >= 99f
            onProgress(
                DownloadProgressUpdate(
                    percent = progress.coerceIn(0f, 100f),
                    etaSeconds = etaInSeconds,
                    speedText = lastSpeed,
                    isMergingOrConverting = converting
                )
            )
        }

        findOutputFile(outputDir, fileBaseName, ext)
            ?: throw IllegalStateException("Audio extraction completed but output file could not be located.")
    }

    fun cancelProcess(processId: String) {
        if (processId.isNotBlank()) {
            runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
        }
    }

    private fun findOutputFile(dir: File, baseName: String, preferredExt: String): File? {
        val exact = File(dir, "$baseName.$preferredExt")
        if (exact.exists() && exact.length() > 0L) return exact
        return dir.listFiles()
            ?.filter {
                it.isFile &&
                    it.length() > 0L &&
                    it.name.startsWith(baseName) &&
                    !it.name.endsWith(".part") &&
                    !it.name.endsWith(".ytdl") &&
                    !it.name.endsWith(".temp")
            }
            ?.maxByOrNull { it.lastModified() }
    }

    fun friendlyError(e: Throwable): String {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        return when {
            lower.contains("private video") || lower.contains("sign in to confirm") || lower.contains("login required") ->
                "This video is private or requires sign-in."
            lower.contains("video unavailable") || lower.contains("not available") || lower.contains("has been removed") ->
                "This video is unavailable or has been removed."
            lower.contains("unsupported url") || lower.contains("no suitable extractor") ->
                "This URL is not supported."
            lower.contains("network") || lower.contains("unable to resolve") || lower.contains("timed out") || lower.contains("connection") ->
                "Network error. Check your internet connection and try again."
            lower.contains("geo") || lower.contains("country") ->
                "This media is restricted in your region."
            e is YoutubeDLException ->
                msg.lineSequence().firstOrNull { it.contains("ERROR:", ignoreCase = true) }
                    ?.substringAfter("ERROR:", "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Failed to process this link. Try updating yt-dlp in Settings."
            msg.isNotBlank() -> msg.take(180)
            else -> "An unexpected error occurred."
        }
    }
}
