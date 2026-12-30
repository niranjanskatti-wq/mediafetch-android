package com.mediafetch.app

import android.app.Application
import com.mediafetch.app.data.repository.DownloadRepository
import com.mediafetch.app.engine.DownloadWorker
import com.mediafetch.app.engine.YtDlpEngine
import com.mediafetch.app.player.AudioPlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MediaFetchApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: DownloadRepository
        private set

    lateinit var audioController: AudioPlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        repository = DownloadRepository(this)
        audioController = AudioPlayerController(this)
        DownloadWorker.ensureNotificationChannels(this)

        // Warm up yt-dlp & FFmpeg binaries off the main thread for snappy cold start
        applicationScope.launch {
            runCatching {
                YtDlpEngine.ensureInitialized(this@MediaFetchApp)
                YtDlpEngine.getCurrentVersion(this@MediaFetchApp)?.let { ver ->
                    repository.preferences.setYtDlpVersion(ver)
                }
            }
        }
    }
}
