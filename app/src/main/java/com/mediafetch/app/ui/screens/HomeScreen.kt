package com.mediafetch.app.ui.screens

import com.mediafetch.app.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mediafetch.app.data.model.AudioFormat
import com.mediafetch.app.data.model.AudioOption
import com.mediafetch.app.data.model.MediaKind
import com.mediafetch.app.data.model.MediaMetadata
import com.mediafetch.app.data.model.PlatformType
import com.mediafetch.app.data.model.PlaylistEntry
import com.mediafetch.app.data.model.VideoContainer
import com.mediafetch.app.data.model.VideoOption
import com.mediafetch.app.ui.components.MetadataShimmerCard
import com.mediafetch.app.ui.components.PlatformBadge
import com.mediafetch.app.ui.theme.BackgroundDark
import com.mediafetch.app.ui.theme.CyanAccent
import com.mediafetch.app.ui.theme.CyanBright
import com.mediafetch.app.ui.theme.ErrorRed
import com.mediafetch.app.ui.theme.IndigoAccent
import com.mediafetch.app.ui.theme.SurfaceBorder
import com.mediafetch.app.ui.theme.SurfaceDark
import com.mediafetch.app.ui.theme.SurfaceElevated
import com.mediafetch.app.ui.theme.TextMuted
import com.mediafetch.app.ui.theme.TextPrimary
import com.mediafetch.app.ui.theme.TextSecondary
import com.mediafetch.app.ui.viewmodel.HomeUiState
import com.mediafetch.app.util.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onUrlChanged: (String) -> Unit,
    onPasteUrl: (String) -> Unit,
    onClearUrl: () -> Unit,
    onFetch: () -> Unit,
    onSelectKind: (MediaKind) -> Unit,
    onSelectVideoHeight: (Int) -> Unit,
    onSelectVideoContainer: (VideoContainer) -> Unit,
    onSelectAudioFormat: (AudioFormat) -> Unit,
    onSelectAudioBitrate: (Int) -> Unit,
    onTogglePlaylistItem: (String) -> Unit,
    onSelectAllPlaylist: (Boolean) -> Unit,
    onStartDownload: () -> Unit,
    onUpdateAndRetry: () -> Unit = {},
    bottomContentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Branded Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Brush.linearGradient(listOf(CyanAccent, IndigoAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MediaFetch",
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = 22.sp
                    )
                    Text(
                        text = "Video & Audio Downloader • On-Device",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                uiState.detectedPlatform?.let { platform ->
                    PlatformBadge(platform = platform)
                }
            }
        }

        // URL Input Card with One-Tap Paste
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceDark,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.urlInput,
                        onValueChange = onUrlChanged,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Paste YouTube, Instagram, X, TikTok link…",
                                color = TextMuted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_link),
                                contentDescription = null,
                                tint = CyanAccent
                            )
                        },
                        trailingIcon = {
                            if (uiState.urlInput.isNotEmpty()) {
                                IconButton(onClick = onClearUrl) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear URL",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = SurfaceBorder,
                            focusedContainerColor = BackgroundDark.copy(alpha = 0.7f),
                            unfocusedContainerColor = BackgroundDark.copy(alpha = 0.7f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = CyanAccent
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                onFetch()
                            }
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = {
                                focusManager.clearFocus()
                                val clipText = clipboard.getText()?.text.orEmpty()
                                onPasteUrl(clipText)
                            },
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_paste),
                                    contentDescription = null,
                                    tint = CyanBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Paste",
                                    color = CyanBright,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onFetch()
                            },
                            enabled = uiState.urlInput.isNotBlank() && !uiState.isFetching,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanAccent,
                                contentColor = BackgroundDark,
                                disabledContainerColor = SurfaceElevated,
                                disabledContentColor = TextMuted
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            if (uiState.isFetching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = BackgroundDark,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Fetching…", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Fetch", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Loading Shimmer + Live Status
        if (uiState.isFetching) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = CyanBright,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = uiState.fetchingStatus,
                            color = CyanBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    MetadataShimmerCard()
                }
            }
        }

        // Error Banner with Retry & Update yt-dlp action
        if (!uiState.isFetching && uiState.errorMessage != null) {
            item {
                Surface(
                    color = ErrorRed.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_error_outline),
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = uiState.errorMessage,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.urlInput.isNotBlank()) {
                                IconButton(onClick = onFetch) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Retry",
                                        tint = CyanBright
                                    )
                                }
                            }
                        }
                        if (uiState.urlInput.isNotBlank() &&
                            (uiState.errorMessage.contains("yt-dlp", ignoreCase = true) ||
                                uiState.errorMessage.contains("reload", ignoreCase = true) ||
                                uiState.errorMessage.contains("blocked", ignoreCase = true))
                        ) {
                            Surface(
                                onClick = onUpdateAndRetry,
                                color = IndigoAccent.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, IndigoAccent.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_system_update),
                                        contentDescription = null,
                                        tint = CyanBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Update yt-dlp & Retry",
                                        color = CyanBright,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fetched Metadata Preview + Format Selector + Playlist Support
        val meta = uiState.metadata
        if (!uiState.isFetching && meta != null) {
            item {
                MetadataPreviewCard(
                    meta = meta,
                    uiState = uiState,
                    onSelectKind = onSelectKind,
                    onSelectVideoHeight = onSelectVideoHeight,
                    onSelectVideoContainer = onSelectVideoContainer,
                    onSelectAudioFormat = onSelectAudioFormat,
                    onSelectAudioBitrate = onSelectAudioBitrate,
                    onTogglePlaylistItem = onTogglePlaylistItem,
                    onSelectAllPlaylist = onSelectAllPlaylist,
                    onStartDownload = onStartDownload
                )
            }
        }

        // Idle Supported Platforms Section
        if (!uiState.isFetching && uiState.metadata == null) {
            item {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, SurfaceBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Supported Platforms",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                PlatformType.YOUTUBE,
                                PlatformType.YOUTUBE_SHORTS,
                                PlatformType.INSTAGRAM,
                                PlatformType.TWITTER,
                                PlatformType.FACEBOOK,
                                PlatformType.VIMEO,
                                PlatformType.REDDIT,
                                PlatformType.TIKTOK
                            ).forEach { platform ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfaceElevated)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(platform.badgeColor)
                                    )
                                    Text(
                                        text = platform.displayName,
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Tip: Tap \"Share\" inside YouTube, Instagram, or your browser and choose MediaFetch to fetch instantly.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataPreviewCard(
    meta: MediaMetadata,
    uiState: HomeUiState,
    onSelectKind: (MediaKind) -> Unit,
    onSelectVideoHeight: (Int) -> Unit,
    onSelectVideoContainer: (VideoContainer) -> Unit,
    onSelectAudioFormat: (AudioFormat) -> Unit,
    onSelectAudioBitrate: (Int) -> Unit,
    onTogglePlaylistItem: (String) -> Unit,
    onSelectAllPlaylist: (Boolean) -> Unit,
    onStartDownload: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceDark,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Thumbnail with duration overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
            ) {
                if (!meta.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = meta.thumbnailUrl,
                        contentDescription = meta.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }

                if (meta.isPlaylist) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_playlist_play),
                                contentDescription = null,
                                tint = CyanBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${meta.playlistItems.size} videos",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (meta.durationSec > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(meta.durationSec),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Title + Auto-detected Platform Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlatformBadge(
                    platform = meta.platform,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.title,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = meta.author,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Video / Audio-Only Tab Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BackgroundDark.copy(alpha = 0.8f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MediaKindTab(
                    label = "Video",
                    iconRes = R.drawable.ic_videocam,
                    selected = uiState.selectedKind == MediaKind.VIDEO,
                    onClick = { onSelectKind(MediaKind.VIDEO) },
                    modifier = Modifier.weight(1f)
                )
                MediaKindTab(
                    label = "Audio Only",
                    iconRes = R.drawable.ic_music_note,
                    selected = uiState.selectedKind == MediaKind.AUDIO,
                    onClick = { onSelectKind(MediaKind.AUDIO) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Format & Quality Options
            AnimatedVisibility(
                visible = uiState.selectedKind == MediaKind.VIDEO,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Resolution",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VideoContainer.entries.forEach { container ->
                                val selected = uiState.selectedVideoContainer == container
                                SmallPillChip(
                                    label = container.label,
                                    selected = selected,
                                    onClick = { onSelectVideoContainer(container) }
                                )
                            }
                        }
                    }

                    // 2-column resolution grid
                    val options = meta.videoOptions
                    options.chunked(2).forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowOptions.forEach { opt ->
                                val selected = uiState.selectedVideoHeight == opt.height
                                val sizeEst = if (opt.estimatedSizeBytes > 0L) {
                                    if (uiState.selectedVideoContainer == VideoContainer.WEBM) {
                                        (opt.estimatedSizeBytes * 0.88).toLong()
                                    } else {
                                        opt.estimatedSizeBytes
                                    }
                                } else {
                                    FormatUtils.estimateSizeFromBitrate(
                                        VideoOption.estimatedBitrateKbps(opt.height, uiState.selectedVideoContainer),
                                        meta.durationSec
                                    )
                                }
                                SelectableOptionCard(
                                    title = if (opt.height >= 2160) "4K" else "${opt.height}p",
                                    subtitle = if (meta.isPlaylist) uiState.selectedVideoContainer.label
                                    else if (sizeEst > 0L) "~${FormatUtils.formatFileSize(sizeEst)}"
                                    else uiState.selectedVideoContainer.label,
                                    selected = selected,
                                    onClick = { onSelectVideoHeight(opt.height) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowOptions.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Text(
                        text = "High-res streams (1080p/4K) auto-merge video & audio locally via FFmpeg.",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.selectedKind == MediaKind.AUDIO,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Format",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AudioFormat.entries.forEach { fmt ->
                                SmallPillChip(
                                    label = fmt.label,
                                    selected = uiState.selectedAudioFormat == fmt,
                                    onClick = { onSelectAudioFormat(fmt) }
                                )
                            }
                        }
                    }

                    if (uiState.selectedAudioFormat != AudioFormat.WAV) {
                        Text(
                            text = "Bitrate",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AudioOption.BITRATES.forEach { kbps ->
                                val est = AudioOption.estimateSize(
                                    uiState.selectedAudioFormat,
                                    kbps,
                                    meta.durationSec
                                )
                                SelectableOptionCard(
                                    title = "${kbps}kbps",
                                    subtitle = if (meta.isPlaylist || est <= 0L) uiState.selectedAudioFormat.label
                                    else "~${FormatUtils.formatFileSize(est)}",
                                    selected = uiState.selectedAudioBitrate == kbps,
                                    onClick = { onSelectAudioBitrate(kbps) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        val est = AudioOption.estimateSize(AudioFormat.WAV, 1411, meta.durationSec)
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Uncompressed PCM WAV" + if (est > 0L && !meta.isPlaylist) " • ~${FormatUtils.formatFileSize(est)}" else "",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Playlist Checklist when YouTube playlist detected
            if (meta.isPlaylist && meta.playlistItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = SurfaceBorder)
                Spacer(modifier = Modifier.height(10.dp))

                val allSelected = uiState.selectedPlaylistIds.size == meta.playlistItems.size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Playlist (${uiState.selectedPlaylistIds.size}/${meta.playlistItems.size} selected)",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = { onSelectAllPlaylist(!allSelected) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (allSelected) "Clear All" else "Select All",
                            color = CyanBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    meta.playlistItems.forEach { entry ->
                        PlaylistRow(
                            entry = entry,
                            checked = entry.id in uiState.selectedPlaylistIds,
                            onToggle = { onTogglePlaylistItem(entry.id) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Download CTA
            val buttonLabel = if (meta.isPlaylist) {
                val count = uiState.selectedPlaylistIds.size
                if (count == 0) "Select Videos to Download" else "Download $count Selected"
            } else if (uiState.selectedKind == MediaKind.VIDEO) {
                val res = if (uiState.selectedVideoHeight >= 2160) "4K" else "${uiState.selectedVideoHeight}p"
                "Download $res ${uiState.selectedVideoContainer.label}"
            } else {
                val fmt = uiState.selectedAudioFormat.label
                if (uiState.selectedAudioFormat == AudioFormat.WAV) "Extract $fmt Audio"
                else "Extract $fmt (${uiState.selectedAudioBitrate}kbps)"
            }

            val canDownload = !uiState.isQueueing && (!meta.isPlaylist || uiState.selectedPlaylistIds.isNotEmpty())
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        if (canDownload) Brush.linearGradient(listOf(CyanAccent, IndigoAccent))
                        else Brush.linearGradient(listOf(SurfaceElevated, SurfaceElevated))
                    )
                    .clickable(enabled = canDownload, onClick = onStartDownload),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isQueueing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Queueing…",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_download),
                            contentDescription = null,
                            tint = if (canDownload) Color.White else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buttonLabel,
                            color = if (canDownload) Color.White else TextMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaKindTab(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) SurfaceElevated else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)) else null
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) CyanBright else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = if (selected) TextPrimary else TextSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun SmallPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) CyanAccent.copy(alpha = 0.2f) else SurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CyanAccent else SurfaceBorder
        )
    ) {
        Text(
            text = label,
            color = if (selected) CyanBright else TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CyanAccent.copy(alpha = 0.14f) else BackgroundDark.copy(alpha = 0.65f))
            .border(
                width = 1.dp,
                color = if (selected) CyanAccent else SurfaceBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = title,
                color = if (selected) CyanBright else TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = CyanAccent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    entry: PlaylistEntry,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (checked) CyanAccent.copy(alpha = 0.08f) else BackgroundDark.copy(alpha = 0.5f))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = CyanAccent,
                uncheckedColor = TextMuted,
                checkmarkColor = BackgroundDark
            ),
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AsyncImage(
            model = entry.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(56.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(SurfaceElevated)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.durationSec > 0L) "${entry.author} • ${FormatUtils.formatDuration(entry.durationSec)}"
                else entry.author,
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
