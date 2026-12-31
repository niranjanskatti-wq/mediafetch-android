package com.mediafetch.app.util

import java.util.Locale
import java.util.regex.Pattern

object FormatUtils {
    private val URL_PATTERN: Pattern = Pattern.compile(
        "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
        Pattern.CASE_INSENSITIVE
    )

    fun extractFirstUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val matcher = URL_PATTERN.matcher(rawText.trim())
        return if (matcher.find()) {
            val found = matcher.group(1)?.trimEnd('.', ',', ')', ']', '>', '"', '\'')
            found?.let { cleanTrackingParams(it) }
        } else null
    }

    fun cleanTrackingParams(url: String): String {
        return runCatching {
            val uri = android.net.Uri.parse(url.trim())
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            val trackingKeys = setOf(
                "si", "pp", "feature", "igsh", "igshid", "fbclid",
                "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content"
            )
            val queryNames = uri.queryParameterNames
            if (queryNames.isEmpty() || queryNames.none { it.lowercase(Locale.US) in trackingKeys }) {
                return@runCatching url.trim()
            }
            val builder = uri.buildUpon().clearQuery()
            for (name in queryNames) {
                if (name.lowercase(Locale.US) !in trackingKeys) {
                    uri.getQueryParameters(name).forEach { value ->
                        builder.appendQueryParameter(name, value)
                    }
                }
            }
            // Keep canonical watch URL for youtube.com, keep short youtu.be/ID tidy
            if (host.contains("youtu.be") || host.contains("youtube.com") || host.contains("instagram.com")) {
                builder.build().toString()
            } else {
                url.trim()
            }
        }.getOrDefault(url.trim())
    }

    fun isValidHttpUrl(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0:00"
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun formatDurationMs(ms: Long): String = formatDuration((ms / 1000L).coerceAtLeast(0L))

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatEta(etaSeconds: Long): String {
        if (etaSeconds < 0L) return ""
        return when {
            etaSeconds < 60 -> "${etaSeconds}s"
            etaSeconds < 3600 -> "${etaSeconds / 60}m ${etaSeconds % 60}s"
            else -> "${etaSeconds / 3600}h ${(etaSeconds % 3600) / 60}m"
        }
    }

    fun sanitizeFileName(name: String, maxLen: Int = 80): String {
        val cleaned = name
            .replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]+"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.', ' ')
        if (cleaned.isEmpty()) return "media_${System.currentTimeMillis()}"
        return if (cleaned.length > maxLen) cleaned.substring(0, maxLen).trim() else cleaned
    }

    fun mimeTypeForExtension(ext: String, isAudio: Boolean): String {
        return when (ext.lowercase(Locale.US).trimStart('.')) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> if (isAudio) "audio/webm" else "video/webm"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "wav" -> "audio/wav"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            else -> if (isAudio) "audio/*" else "video/*"
        }
    }

    fun estimateSizeFromBitrate(bitrateKbps: Int, durationSec: Long): Long {
        if (bitrateKbps <= 0 || durationSec <= 0) return 0L
        return (bitrateKbps.toLong() * 1000L / 8L) * durationSec
    }

    fun parseSpeedFromLog(line: String): String? {
        val regex = Regex("at\\s+([0-9.]+\\s*[KMGTP]?i?B/s)", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)
    }
}
