package com.mediafetch.app.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.mediafetch.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

data class PublishedMedia(
    val contentUri: Uri,
    val localPath: String?,
    val fileSizeBytes: Long,
    val mimeType: String,
    val displayName: String
)

object MediaStoreHelper {
    private const val SUBFOLDER = "VideoDownloader"

    suspend fun publishFile(
        context: Context,
        sourceFile: File,
        desiredTitle: String,
        extension: String,
        isAudio: Boolean
    ): PublishedMedia = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            throw IOException("Downloaded file is missing or empty")
        }

        val cleanExt = extension.lowercase().trimStart('.').ifBlank {
            sourceFile.extension.lowercase().ifBlank { if (isAudio) "mp3" else "mp4" }
        }
        val mimeType = FormatUtils.mimeTypeForExtension(cleanExt, isAudio)
        val safeBaseName = FormatUtils.sanitizeFileName(desiredTitle)
        val displayName = "$safeBaseName.$cleanExt"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isAudio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            val baseDir = if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            val relativePath = "$baseDir/$SUBFOLDER"

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (isAudio) {
                    put(MediaStore.Audio.Media.TITLE, desiredTitle)
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                } else {
                    put(MediaStore.Video.Media.TITLE, desiredTitle)
                }
            }

            val resolver = context.contentResolver
            val insertedUri = resolver.insert(collection, values)
                ?: throw IOException("Failed to create MediaStore entry for $displayName")

            try {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IOException("Failed to open MediaStore output stream")

                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(insertedUri, values, null, null)

                val realPath = queryDataPath(context, insertedUri)
                PublishedMedia(
                    contentUri = insertedUri,
                    localPath = realPath,
                    fileSizeBytes = sourceFile.length(),
                    mimeType = mimeType,
                    displayName = displayName
                )
            } catch (e: Exception) {
                runCatching { resolver.delete(insertedUri, null, null) }
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val rootDir = Environment.getExternalStoragePublicDirectory(
                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            )
            val targetDir = File(rootDir, SUBFOLDER)
            if (!targetDir.exists()) targetDir.mkdirs()

            var targetFile = File(targetDir, displayName)
            var counter = 1
            while (targetFile.exists()) {
                targetFile = File(targetDir, "${safeBaseName}_$counter.$cleanExt")
                counter++
            }

            FileInputStream(sourceFile).use { input ->
                targetFile.outputStream().use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(mimeType),
                null
            )

            PublishedMedia(
                contentUri = Uri.fromFile(targetFile),
                localPath = targetFile.absolutePath,
                fileSizeBytes = targetFile.length(),
                mimeType = mimeType,
                displayName = targetFile.name
            )
        }
    }

    private fun queryDataPath(context: Context, uri: Uri): String? {
        return runCatching {
            @Suppress("DEPRECATION")
            val projection = arrayOf(MediaStore.MediaColumns.DATA)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    suspend fun deleteMedia(
        context: Context,
        contentUriString: String?,
        localPath: String?
    ) = withContext(Dispatchers.IO) {
        if (!contentUriString.isNullOrBlank()) {
            runCatching {
                val uri = Uri.parse(contentUriString)
                if (uri.scheme == "content") {
                    context.contentResolver.delete(uri, null, null)
                } else if (uri.scheme == "file" && uri.path != null) {
                    File(uri.path!!).delete()
                }
            }
        }
        if (!localPath.isNullOrBlank()) {
            runCatching {
                val file = File(localPath)
                if (file.exists()) file.delete()
            }
        }
    }

    fun resolvePlayableUri(contentUriString: String?, localPath: String?): Uri? {
        if (!contentUriString.isNullOrBlank()) {
            val uri = Uri.parse(contentUriString)
            if (uri.scheme == "content") return uri
            if (uri.scheme == "file" && uri.path != null && File(uri.path!!).exists()) {
                return uri
            }
        }
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists()) return Uri.fromFile(file)
        }
        return null
    }
}
