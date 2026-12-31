package com.mediafetch.app

import android.app.Application
import android.content.Intent
import androidx.work.Configuration
import com.mediafetch.app.data.repository.DownloadRepository
import com.mediafetch.app.player.AudioPlayerController
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class MediaFetchApp : Application(), Configuration.Provider {
    val repository: DownloadRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DownloadRepository(this)
    }

    val audioController: AudioPlayerController by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AudioPlayerController(this)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.WARN)
            .build()

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        // Intentionally zero blocking I/O, DB, WorkManager, DataStore, or native unzip work
        // during Application.onCreate() so cold start renders Frame 1 instantaneously.
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val report = buildCrashReport(thread, throwable)
            runCatching {
                File(filesDir, LAST_CRASH_FILE).writeText(report)
            }
            val startedCrashUi = runCatching {
                val intent = Intent(this, CrashActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                    putExtra(CrashActivity.EXTRA_TRACE, report.take(24_000))
                }
                startActivity(intent)
            }.isSuccess

            if (startedCrashUi) {
                // Give AMS a brief window without sleeping on the crashing main thread
                if (thread != mainLooper.thread) {
                    runCatching { Thread.sleep(150) }
                }
                exitProcess(1)
            } else {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    companion object {
        const val LAST_CRASH_FILE = "last_crash.txt"

        fun buildCrashReport(thread: Thread?, throwable: Throwable): String {
            val sw = StringWriter()
            PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
            return buildString {
                append(CrashActivity.buildDeviceHeader())
                if (thread != null) appendLine("Thread: ${thread.name}")
                appendLine()
                append(sw.toString())
            }
        }
    }
}
