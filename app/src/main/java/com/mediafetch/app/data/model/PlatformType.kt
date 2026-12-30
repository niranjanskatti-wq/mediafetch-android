package com.mediafetch.app.data.model

import androidx.compose.ui.graphics.Color
import java.net.URI
import java.util.Locale

enum class PlatformType(
    val displayName: String,
    val shortLabel: String,
    val badgeColor: Color
) {
    YOUTUBE("YouTube", "YT", Color(0xFFFF0033)),
    YOUTUBE_SHORTS("YouTube Shorts", "Shorts", Color(0xFFFF0033)),
    INSTAGRAM("Instagram", "IG", Color(0xFFE1306C)),
    TWITTER("X / Twitter", "X", Color(0xFF94A3B8)),
    FACEBOOK("Facebook", "FB", Color(0xFF1877F2)),
    VIMEO("Vimeo", "VM", Color(0xFF1AB7EA)),
    REDDIT("Reddit", "RD", Color(0xFFFF4500)),
    TIKTOK("TikTok", "TT", Color(0xFF25F4EE)),
    GENERIC("Web", "WEB", Color(0xFF6366F1));

    companion object {
        fun detect(url: String): PlatformType {
            val lower = url.lowercase(Locale.US)
            val host = runCatching {
                URI(url.trim()).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
            }.getOrDefault("")

            return when {
                host.contains("youtube.com") || host.contains("youtu.be") -> {
                    if (lower.contains("/shorts/")) YOUTUBE_SHORTS else YOUTUBE
                }
                host.contains("instagram.com") || host.contains("instagr.am") -> INSTAGRAM
                host.contains("twitter.com") || host == "x.com" || host.endsWith(".x.com") || host.contains("t.co") -> TWITTER
                host.contains("facebook.com") || host.contains("fb.watch") || host.contains("fb.com") -> FACEBOOK
                host.contains("vimeo.com") -> VIMEO
                host.contains("reddit.com") || host.contains("redd.it") -> REDDIT
                host.contains("tiktok.com") || host.contains("vm.tiktok.com") -> TIKTOK
                else -> GENERIC
            }
        }

        fun isLikelyYouTubePlaylist(url: String): Boolean {
            val lower = url.lowercase(Locale.US)
            val isYt = lower.contains("youtube.com") || lower.contains("youtu.be")
            return isYt && (lower.contains("/playlist?") || (lower.contains("list=") && !lower.contains("list=rd")))
        }
    }
}
