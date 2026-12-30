package com.mediafetch.app.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mediafetch.app.MainActivity
import com.mediafetch.app.R
import com.mediafetch.app.data.db.AppDatabase
import com.mediafetch.app.data.model.DownloadStatus
import com.mediafetch.app.data.model.MediaKind
import com.mediafetch.app.util.FormatUtils
import kotlinx.coroutines.CancellationException
import java.io.File
import kotlin.math.roundToInt

class DownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val CHANNEL_DOWNLOADS = "mediafetch_downloads"
        const val CHANNEL_COMPLETED = "mediafetch_completed"

        fun ensureNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                val activeChannel = NotificationChannel(
                    CHANNEL_DOWNLOADS,
                    context.getString(R.string.download_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.download_channel_desc)
                    setShowBadge(false)
                }

                val completedChannel = NotificationChannel(
                    CHANNEL_COMPLETED,
                    context.getString(R.string.completed_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.completed_channel_desc)
                }

                manager.createNotificationChannel(activeChannel)
                manager.createNotificationChannel(completedChannel)
            }
        }
    }

    private val dao = AppDatabase.getInstance(appContext).downloadDao()
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override suspend fun doWork(): Result {
        ensureNotificationChannels(applicationContext)

        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return Result.failure()

        val entity = dao.getById(downloadId) ?: return Result.failure()
        val notificationId = (20000 + (downloadId % 10000)).toInt()
        val processId = entity.processId.ifBlank { "dl_$downloadId" }

        val workDir = File(applicationContext.cacheDir, "dl_work/$downloadId")
        if (!workDir.exists()) workDir.mkdirs()

        val baseFileName = FormatUtils.sanitizeFileName(entity.title)

        // Immediately promote to foreground service so downloads survive screen off / app kill
        runCatching {
            setForeground(
                buildForegroundInfo(
                    notificationId = notificationId,
                    title = entity.title,
                    statusText = "Starting download…",
                    progress = 0,
                    indeterminate = true
                )
            )
        }

        dao.updateProgress(
            id = downloadId,
            status = DownloadStatus.DOWNLOADING.name,
            progress = 0f,
            speed = "",
            eta = -1L
        )

        var lastUiUpdateMs = 0L

        val progressCallback: (DownloadProgressUpdate) -> Unit = { update ->
            val now = SystemClock.elapsedRealtime()
            val shouldEmit = update.percent >= 100f || update.isMergingOrConverting || (now - lastUiUpdateMs >= 350L)
            if (shouldEmit && !isStopped) {
                lastUiUpdateMs = now
                val status = if (update.isMergingOrConverting) {
                    DownloadStatus.PROCESSING
                } else {
                    DownloadStatus.DOWNLOADING
                }
                val pctInt = update.percent.roundToInt().coerceIn(0, 100)
                val statusText = buildString {
                    if (status == DownloadStatus.PROCESSING) {
                        append(if (entity.isAudio) "Converting audio…" else "Merging video & audio…")
                    } else {
                        append("$pctInt%")
                        if (update.speedText.isNotBlank()) {
                            append(" • ")
                            append(update.speedText)
                        }
                        if (update.etaSeconds > 0L) {
                            append(" • ETA ")
                            append(FormatUtils.formatEta(update.etaSeconds))
                        }
                    }
                }

                // Update notification live
                runCatching {
                    val info = buildForegroundInfo(
                        notificationId = notificationId,
                        title = entity.title,
                        statusText = statusText,
                        progress = pctInt,
                        indeterminate = status == DownloadStatus.PROCESSING || pctInt == 0
                    )
                    notificationManager.notify(notificationId, info.notification)
                }

                // Fire-and-forget Room update via coroutine-safe non-blocking wrapper
                kotlinx.coroutines.runBlocking {
                    dao.updateProgress(
                        id = downloadId,
                        status = status.name,
                        progress = update.percent,
                        speed = update.speedText,
                        eta = update.etaSeconds
                    )
                }
            }
        }

        return try {
            val downloadedFile = if (entity.kindEnum == MediaKind.AUDIO) {
                YtDlpEngine.downloadAudio(
                    context = applicationContext,
                    url = entity.url,
                    outputDir = workDir,
                    fileBaseName = baseFileName,
                    audioFormat = entity.container,
                    bitrateKbps = entity.audioBitrateKbps,
                    processId = processId,
                    onProgress = progressCallback
                )
            } else {
                YtDlpEngine.downloadVideo(
                    context = applicationContext,
                    url = entity.url,
                    outputDir = workDir,
                    fileBaseName = baseFileName,
                    maxHeight = entity.videoHeight,
                    container = entity.container,
                    processId = processId,
                    onProgress = progressCallback
                )
            }

            if (isStopped) {
                throw CancellationException("Download cancelled")
            }

            dao.updateProgress(
                id = downloadId,
                status = DownloadStatus.PROCESSING.name,
                progress = 99f,
                speed = "",
                eta = -1L
            )

            val published = MediaStoreHelper.publishFile(
                context = applicationContext,
                sourceFile = downloadedFile,
                desiredTitle = entity.title,
                extension = downloadedFile.extension.ifBlank { entity.container },
                isAudio = entity.isAudio
            )

            dao.markCompleted(
                id = downloadId,
                fileSize = published.fileSizeBytes,
                mimeType = published.mimeType,
                contentUri = published.contentUri.toString(),
                localPath = published.localPath
            )

            showCompletedNotification(
                notificationId = notificationId + 15000,
                title = entity.title,
                subtitle = "${if (entity.isAudio) "Audio" else "Video"} saved • ${FormatUtils.formatFileSize(published.fileSizeBytes)}"
            )

            Result.success()
        } catch (e: CancellationException) {
            YtDlpEngine.cancelProcess(processId)
            dao.markFinishedWithStatus(
                id = downloadId,
                status = DownloadStatus.CANCELLED.name,
                error = null
            )
            Result.failure()
        } catch (e: Exception) {
            if (isStopped) {
                YtDlpEngine.cancelProcess(processId)
                dao.markFinishedWithStatus(
                    id = downloadId,
                    status = DownloadStatus.CANCELLED.name,
                    error = null
                )
            } else {
                val friendly = YtDlpEngine.friendlyError(e)
                dao.markFinishedWithStatus(
                    id = downloadId,
                    status = DownloadStatus.FAILED.name,
                    error = friendly
                )
                showCompletedNotification(
                    notificationId = notificationId + 15000,
                    title = "Download failed: ${entity.title}",
                    subtitle = friendly
                )
            }
            Result.failure()
        } finally {
            runCatching { workDir.deleteRecursively() }
        }
    }

    private fun buildForegroundInfo(
        notificationId: Int,
        title: String,
        statusText: String,
        progress: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_LIBRARY, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelPendingIntent = WorkManager.getInstance(applicationContext)
            .createCancelPendingIntent(id)

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun showCompletedNotification(
        notificationId: Int,
        title: String,
        subtitle: String
    ) {
        val openLibraryIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_LIBRARY, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openLibraryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_COMPLETED)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching { notificationManager.notify(notificationId, notification) }
    }
}
