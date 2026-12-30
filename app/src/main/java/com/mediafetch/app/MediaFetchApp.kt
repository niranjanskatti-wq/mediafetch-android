package com.mediafetch.app

import android.app.Application
import android.content.Intent
import com.mediafetch.app.data.repository.DownloadRepository
import com.mediafetch.app.engine.DownloadWorker
import com.mediafetch.app.player.AudioPlayerController
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class MediaFetchApp : Application() {
    lateinit var repository: DownloadRepository
        private set

    lateinit var audioController: AudioPlayerController
        private set

    override fun onCreate() {
        installCrashHandler()
        super.onCreate()
        repository = DownloadRepository(this)
        audioController = AudioPlayerController(this)
        runCatching { DownloadWorker.ensureNotificationChannels(this) }
        // Note: YtDlpEngine (Python + FFmpeg) initializes lazily on first Fetch/Download/Update
        // so cold launch is instantaneous and uses zero startup disk/memory spike.
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
                val report = buildString {
                    append(CrashActivity.buildDeviceHeader())
                    appendLine("Thread: ${thread.name}")
                    appendLine()
                    append(sw.toString())
                }

                runCatching {
                    File(filesDir, "last_crash.txt").writeText(report)
                }

                val intent = Intent(this, CrashActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra(CrashActivity.EXTRA_TRACE, report.take(24_000))
                }
                startActivity(intent)
                Thread.sleep(300)
                exitProcess(1)
            } catch (_: Throwable) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
