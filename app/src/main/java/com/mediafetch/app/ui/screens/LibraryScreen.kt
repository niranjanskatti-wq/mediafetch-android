package com.mediafetch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mediafetch.app.R
import com.mediafetch.app.data.db.DownloadEntity
import com.mediafetch.app.data.model.DownloadStatus
import com.mediafetch.app.engine.ShareHelper
import com.mediafetch.app.ui.components.PlatformBadge
import com.mediafetch.app.ui.theme.BackgroundDark
import com.mediafetch.app.ui.theme.CyanAccent
import com.mediafetch.app.ui.theme.CyanBright
import com.mediafetch.app.ui.theme.ErrorRed
import com.mediafetch.app.ui.theme.IndigoAccent
import com.mediafetch.app.ui.theme.SuccessGreen
import com.mediafetch.app.ui.theme.SurfaceBorder
import com.mediafetch.app.ui.theme.SurfaceDark
import com.mediafetch.app.ui.theme.SurfaceElevated
import com.mediafetch.app.ui.theme.TextMuted
import com.mediafetch.app.ui.theme.TextPrimary
import com.mediafetch.app.ui.theme.TextSecondary
import com.mediafetch.app.ui.theme.WarningAmber
import com.mediafetch.app.ui.theme.WhatsAppGreen
import com.mediafetch.app.ui.viewmodel.LibraryFilter
import com.mediafetch.app.util.FormatUtils
import kotlin.math.roundToInt

@Composable
fun LibraryScreen(
    downloads: List<DownloadEntity>,
    selectedFilter: LibraryFilter,
    onFilterSelected: (LibraryFilter) -> Unit,
    onPlayVideo: (DownloadEntity) -> Unit,
    onPlayAudio: (DownloadEntity) -> Unit,
    onCancel: (DownloadEntity) -> Unit,
    onRetry: (DownloadEntity) -> Unit,
    onDelete: (DownloadEntity) -> Unit,
    onClearFailed: () -> Unit,
    bottomContentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<DownloadEntity?>(null) }

    val filtered = remember(downloads, selectedFilter) {
        when (selectedFilter) {
            LibraryFilter.ALL -> downloads
            LibraryFilter.VIDEOS -> downloads.filter { !it.isAudio && it.statusEnum == DownloadStatus.COMPLETED }
            LibraryFilter.AUDIO -> downloads.filter { it.isAudio && it.statusEnum == DownloadStatus.COMPLETED }
            LibraryFilter.ACTIVE -> downloads.filter {
                it.statusEnum in setOf(
                    DownloadStatus.QUEUED,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.PROCESSING,
                    DownloadStatus.FAILED,
                    DownloadStatus.CANCELLED
                )
            }
        }
    }

    val activeCount = remember(downloads) {
        downloads.count {
            it.statusEnum in setOf(
                DownloadStatus.QUEUED,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.PROCESSING
            )
        }
    }

    val hasInactiveQueue = remember(downloads) {
        downloads.any { it.statusEnum == DownloadStatus.FAILED || it.statusEnum == DownloadStatus.CANCELLED }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 22.sp
                )
                Text(
                    text = buildString {
                        val completed = downloads.count { it.statusEnum == DownloadStatus.COMPLETED }
                        append("$completed saved")
                        if (activeCount > 0) append(" • $activeCount downloading")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (hasInactiveQueue) {
                TextButton(onClick = onClearFailed) {
                    Text(
                        text = "Clear failed",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = filter == selectedFilter
                val label = if (filter == LibraryFilter.ACTIVE && activeCount > 0) {
                    "${filter.label} ($activeCount)"
                } else {
                    filter.label
                }
                Surface(
                    onClick = { onFilterSelected(filter) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CyanAccent.copy(alpha = 0.2f) else SurfaceDark,
                    border = BorderStroke(1.dp, if (selected) CyanAccent else SurfaceBorder)
                ) {
                    Text(
                        text = label,
                        color = if (selected) CyanBright else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomContentPadding.calculateBottomPadding()),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(SurfaceDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_download_done),
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "No downloads here yet",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Paste a link on Home to start downloading",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = bottomContentPadding.calculateBottomPadding() + 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    when (item.statusEnum) {
                        DownloadStatus.QUEUED,
                        DownloadStatus.DOWNLOADING,
                        DownloadStatus.PROCESSING -> ActiveDownloadCard(
                            entity = item,
                            onCancel = { onCancel(item) }
                        )

                        DownloadStatus.FAILED,
                        DownloadStatus.CANCELLED -> FailedDownloadCard(
                            entity = item,
                            onRetry = { onRetry(item) },
                            onDelete = { onDelete(item) }
                        )

                        DownloadStatus.COMPLETED -> CompletedDownloadCard(
                            entity = item,
                            onPlay = {
                                if (item.isAudio) onPlayAudio(item) else onPlayVideo(item)
                            },
                            onWhatsAppShare = { ShareHelper.shareToWhatsApp(context, item) },
                            onShare = { ShareHelper.shareStandard(context, item) },
                            onDeleteClick = { pendingDelete = item }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SurfaceDark,
            title = { Text("Delete file?", color = TextPrimary) },
            text = {
                Text(
                    text = "Remove \"${target.title}\" from your library and device storage?",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target)
                        pendingDelete = null
                    }
                ) {
                    Text("Delete", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ActiveDownloadCard(
    entity: DownloadEntity,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (!entity.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = entity.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Icon(
                            painter = painterResource(if (entity.isAudio) R.drawable.ic_music_note else R.drawable.ic_videocam),
                            contentDescription = null,
                            tint = CyanAccent
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlatformBadge(platform = entity.platformEnum)
                        Text(
                            text = entity.qualityLabel,
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = entity.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel download",
                        tint = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val isIndeterminate = entity.statusEnum == DownloadStatus.QUEUED ||
                entity.statusEnum == DownloadStatus.PROCESSING ||
                entity.progress <= 0f

            if (isIndeterminate) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (entity.statusEnum == DownloadStatus.PROCESSING) IndigoAccent else CyanAccent,
                    trackColor = SurfaceElevated
                )
            } else {
                LinearProgressIndicator(
                    progress = { (entity.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = CyanAccent,
                    trackColor = SurfaceElevated
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val statusLabel = when (entity.statusEnum) {
                    DownloadStatus.QUEUED -> "Queued…"
                    DownloadStatus.PROCESSING -> if (entity.isAudio) "Converting audio…" else "Merging with FFmpeg…"
                    else -> "${entity.progress.roundToInt()}%"
                }
                Text(
                    text = statusLabel,
                    color = if (entity.statusEnum == DownloadStatus.PROCESSING) IndigoAccent else CyanBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                val meta = buildString {
                    if (entity.speedText.isNotBlank()) append(entity.speedText)
                    if (entity.etaSeconds > 0L) {
                        if (isNotEmpty()) append(" • ")
                        append("ETA ${FormatUtils.formatEta(entity.etaSeconds)}")
                    }
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FailedDownloadCard(
    entity: DownloadEntity,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showErrorDialog by remember { mutableStateOf(false) }
    val isFailed = entity.statusEnum == DownloadStatus.FAILED
    val accent = if (isFailed) ErrorRed else WarningAmber
    val errorText = if (isFailed) entity.errorMessage ?: "Download failed" else "Cancelled"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isFailed) { showErrorDialog = true },
        color = SurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = errorText,
                    color = accent,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (isFailed) {
                    Text(
                        text = "Tap for full details • ${entity.qualityLabel}",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
            IconButton(onClick = onRetry) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry",
                    tint = CyanBright
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete_outline),
                    contentDescription = "Remove",
                    tint = TextSecondary
                )
            }
        }
    }

    if (showErrorDialog) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
            containerColor = SurfaceDark,
            title = { Text("Download Error Details", color = TextPrimary, fontSize = 16.sp) },
            text = {
                Text(
                    text = "${entity.title}\n${entity.qualityLabel}\n\n$errorText",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("MediaFetch Error", "${entity.title} (${entity.qualityLabel}): $errorText"))
                        android.widget.Toast.makeText(context, "Error copied!", android.widget.Toast.LENGTH_SHORT).show()
                        showErrorDialog = false
                    }
                ) {
                    Text("Copy", color = CyanBright, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showErrorDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CompletedDownloadCard(
    entity: DownloadEntity,
    onPlay: () -> Unit,
    onWhatsAppShare: () -> Unit,
    onShare: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        color = SurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SurfaceBorder.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Thumbnail with play indicator
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(62.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (!entity.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = entity.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Icon(
                            painter = painterResource(if (entity.isAudio) R.drawable.ic_music_note else R.drawable.ic_videocam),
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (entity.durationSec > 0L) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                        ) {
                            Text(
                                text = FormatUtils.formatDuration(entity.durationSec),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlatformBadge(platform = entity.platformEnum)
                        Text(
                            text = if (entity.isAudio) "AUDIO" else "VIDEO",
                            color = if (entity.isAudio) IndigoAccent else CyanBright,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entity.title,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${entity.qualityLabel} • ${FormatUtils.formatFileSize(entity.fileSizeBytes)}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action row: Play, WhatsApp Share, Standard Share, Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPlay,
                    color = CyanAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = CyanBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Play",
                            color = CyanBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Direct One-Tap WhatsApp Share
                Surface(
                    onClick = onWhatsAppShare,
                    color = WhatsAppGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = "Share to WhatsApp",
                            tint = WhatsAppGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "WhatsApp",
                            color = WhatsAppGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Standard Native Share Sheet
                Surface(
                    onClick = onShare,
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = TextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Delete
                Surface(
                    onClick = onDeleteClick,
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete_outline),
                            contentDescription = "Delete",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
