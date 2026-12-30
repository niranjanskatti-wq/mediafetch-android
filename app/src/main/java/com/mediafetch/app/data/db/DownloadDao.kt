package com.mediafetch.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING', 'PROCESSING') ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY completedAt DESC, createdAt DESC")
    fun observeCompleted(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' AND mediaKind = 'AUDIO' ORDER BY completedAt DESC, createdAt DESC")
    fun observeCompletedAudio(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<DownloadEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEntity): Long

    @Update
    suspend fun update(entity: DownloadEntity)

    @Delete
    suspend fun delete(entity: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        "UPDATE downloads SET status = :status, progress = :progress, speedText = :speed, etaSeconds = :eta WHERE id = :id"
    )
    suspend fun updateProgress(
        id: Long,
        status: String,
        progress: Float,
        speed: String,
        eta: Long
    )

    @Query(
        "UPDATE downloads SET status = 'COMPLETED', progress = 100, speedText = '', etaSeconds = -1, " +
            "fileSizeBytes = :fileSize, mimeType = :mimeType, contentUri = :contentUri, localPath = :localPath, " +
            "errorMessage = NULL, completedAt = :completedAt WHERE id = :id"
    )
    suspend fun markCompleted(
        id: Long,
        fileSize: Long,
        mimeType: String,
        contentUri: String?,
        localPath: String?,
        completedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE downloads SET status = :status, speedText = '', etaSeconds = -1, errorMessage = :error WHERE id = :id"
    )
    suspend fun markFinishedWithStatus(
        id: Long,
        status: String,
        error: String?
    )

    @Query("UPDATE downloads SET workId = :workId WHERE id = :id")
    suspend fun updateWorkId(id: Long, workId: String)

    @Query("DELETE FROM downloads WHERE status IN ('FAILED', 'CANCELLED')")
    suspend fun clearFailedAndCancelled()
}
