package com.mediafetch.app.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.mediafetch.app.data.db.AppDatabase
import com.mediafetch.app.data.db.DownloadEntity
import com.mediafetch.app.data.model.DownloadRequestSpec
import com.mediafetch.app.data.model.DownloadStatus
import com.mediafetch.app.data.model.MediaKind
import com.mediafetch.app.data.prefs.UserPreferences
import com.mediafetch.app.engine.DownloadWorker
import com.mediafetch.app.engine.MediaStoreHelper
import com.mediafetch.app.engine.YtDlpEngine
import com.mediafetch.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

class DownloadRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val dao by lazy { AppDatabase.getInstance(appContext).downloadDao() }
    private val workManager by lazy { WorkManager.getInstance(appContext) }
    val preferences by lazy { UserPreferences(appContext) }

    val allDownloads: Flow<List<DownloadEntity>> by lazy { dao.observeAll() }
    val activeDownloads: Flow<List<DownloadEntity>> by lazy { dao.observeActive() }
    val completedDownloads: Flow<List<DownloadEntity>> by lazy { dao.observeCompleted() }
    val completedAudio: Flow<List<DownloadEntity>> by lazy { dao.observeCompletedAudio() }

    fun observeDownloadById(id: Long): Flow<DownloadEntity?> = dao.observeById(id)

    suspend fun getById(id: Long): DownloadEntity? = dao.getById(id)

    suspend fun enqueueDownload(spec: DownloadRequestSpec): Long = withContext(Dispatchers.IO) {
        val processId = "mf_${UUID.randomUUID().toString().take(8)}"
        val qualityLabel = if (spec.mediaKind == MediaKind.AUDIO) {
            if (spec.container.equals("wav", ignoreCase = true)) {
                "Lossless • WAV"
            } else {
                "${spec.audioBitrateKbps}kbps • ${spec.container.uppercase()}"
            }
        } else {
            val res = if (spec.videoHeight >= 2160) "4K" else "${spec.videoHeight}p"
            "$res • ${spec.container.uppercase()}"
        }

        val entity = DownloadEntity(
            url = spec.url,
            title = spec.title.ifBlank { "Untitled Media" },
            author = spec.author.ifBlank { spec.platform.displayName },
            thumbnailUrl = spec.thumbnailUrl,
            platformName = spec.platform.name,
            durationSec = spec.durationSec,
            mediaKind = spec.mediaKind.name,
            qualityLabel = qualityLabel,
            videoHeight = spec.videoHeight,
            container = spec.container.lowercase(),
            audioBitrateKbps = spec.audioBitrateKbps,
            status = DownloadStatus.QUEUED.name,
            mimeType = FormatUtils.mimeTypeForExtension(
                spec.container,
                spec.mediaKind == MediaKind.AUDIO
            ),
            processId = processId
        )

        val id = dao.insert(entity)
        scheduleWorker(id)
        id
    }

    suspend fun enqueueBatch(specs: List<DownloadRequestSpec>): Int {
        for (spec in specs) {
            enqueueDownload(spec)
        }
        return specs.size
    }

    private suspend fun scheduleWorker(downloadId: Long) {
        val settings = preferences.settingsFlow.first()
        val networkType = if (settings.wifiOnly) {
            NetworkType.UNMETERED
        } else {
            NetworkType.CONNECTED
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .build()

        val input = Data.Builder()
            .putLong(DownloadWorker.KEY_DOWNLOAD_ID, downloadId)
            .build()

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .addTag("download_$downloadId")
            .build()

        dao.updateWorkId(downloadId, request.id.toString())

        workManager.enqueueUniqueWork(
            "mediafetch_download_$downloadId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    suspend fun cancelDownload(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        YtDlpEngine.cancelProcess(entity.processId)
        entity.workId?.let { idStr ->
            runCatching { workManager.cancelWorkById(UUID.fromString(idStr)) }
        }
        runCatching { workManager.cancelUniqueWork("mediafetch_download_${entity.id}") }
        dao.markFinishedWithStatus(entity.id, DownloadStatus.CANCELLED.name, null)
    }

    suspend fun retryDownload(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        dao.updateProgress(
            id = entity.id,
            status = DownloadStatus.QUEUED.name,
            progress = 0f,
            speed = "",
            eta = -1L
        )
        scheduleWorker(entity.id)
    }

    suspend fun deleteDownload(entity: DownloadEntity, deleteFile: Boolean = true) =
        withContext(Dispatchers.IO) {
            if (entity.statusEnum in setOf(
                    DownloadStatus.QUEUED,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.PROCESSING
                )
            ) {
                cancelDownload(entity)
            }
            if (deleteFile) {
                MediaStoreHelper.deleteMedia(appContext, entity.contentUri, entity.localPath)
            }
            dao.deleteById(entity.id)
        }

    suspend fun clearInactiveQueueItems() = withContext(Dispatchers.IO) {
        dao.clearFailedAndCancelled()
    }
}
