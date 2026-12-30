package com.mediafetch.app.engine

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.mediafetch.app.data.db.DownloadEntity
import com.mediafetch.app.util.FormatUtils
import java.io.File

object ShareHelper {
    private const val WHATSAPP_PACKAGE = "com.whatsapp"
    private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"

    /**
     * Resolves a shareable content:// URI using FileProvider when backed by a local file,
     * falling back to the MediaStore content:// URI so Android always grants read permission safely.
     */
    private fun resolveShareUri(context: Context, entity: DownloadEntity): Uri? {
        // Prefer FileProvider if local file exists & is readable under configured paths
        val localPath = entity.localPath
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists() && file.canRead()) {
                val fpUri = runCatching {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                }.getOrNull()
                if (fpUri != null) return fpUri
            }
        }

        // Fall back to MediaStore content:// URI
        val storedUri = entity.contentUri?.let { Uri.parse(it) }
        if (storedUri != null) {
            if (storedUri.scheme == "content") return storedUri
            if (storedUri.scheme == "file" && storedUri.path != null) {
                val file = File(storedUri.path!!)
                if (file.exists()) {
                    return runCatching {
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                    }.getOrNull()
                }
            }
        }
        return null
    }

    private fun buildSendIntent(
        uri: Uri,
        mimeType: String,
        title: String,
        targetPackage: String? = null
    ): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) {
                setPackage(targetPackage)
            }
        }
    }

    fun shareStandard(context: Context, entity: DownloadEntity) {
        val uri = resolveShareUri(context, entity)
        if (uri == null) {
            Toast.makeText(context, "File not found on device", Toast.LENGTH_SHORT).show()
            return
        }
        val mime = entity.mimeType.ifBlank {
            FormatUtils.mimeTypeForExtension(entity.container, entity.isAudio)
        }
        val sendIntent = buildSendIntent(uri, mime, entity.title)
        val chooser = Intent.createChooser(sendIntent, "Share ${entity.title}").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "No app available to share this file", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * One-tap direct share to WhatsApp (com.whatsapp), falling back to WhatsApp Business
     * (com.whatsapp.w4b), or the standard Android Share Sheet if neither is installed.
     */
    fun shareToWhatsApp(context: Context, entity: DownloadEntity) {
        val uri = resolveShareUri(context, entity)
        if (uri == null) {
            Toast.makeText(context, "File not found on device", Toast.LENGTH_SHORT).show()
            return
        }
        val mime = entity.mimeType.ifBlank {
            FormatUtils.mimeTypeForExtension(entity.container, entity.isAudio)
        }

        val targetPkg = when {
            isPackageInstalled(context, WHATSAPP_PACKAGE) -> WHATSAPP_PACKAGE
            isPackageInstalled(context, WHATSAPP_BUSINESS_PACKAGE) -> WHATSAPP_BUSINESS_PACKAGE
            else -> null
        }

        if (targetPkg == null) {
            Toast.makeText(
                context,
                "WhatsApp not installed — opening Share Sheet",
                Toast.LENGTH_SHORT
            ).show()
            shareStandard(context, entity)
            return
        }

        try {
            val intent = buildSendIntent(uri, mime, entity.title, targetPkg)
            context.grantUriPermission(
                targetPkg,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            shareStandard(context, entity)
        } catch (_: Exception) {
            shareStandard(context, entity)
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
