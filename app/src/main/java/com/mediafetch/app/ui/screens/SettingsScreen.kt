package com.mediafetch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediafetch.app.data.model.AudioFormat
import com.mediafetch.app.data.model.AudioOption
import com.mediafetch.app.data.model.VideoContainer
import com.mediafetch.app.data.prefs.UserSettings
import com.mediafetch.app.ui.theme.BackgroundDark
import com.mediafetch.app.ui.theme.CyanAccent
import com.mediafetch.app.ui.theme.CyanBright
import com.mediafetch.app.ui.theme.IndigoAccent
import com.mediafetch.app.ui.theme.SurfaceBorder
import com.mediafetch.app.ui.theme.SurfaceDark
import com.mediafetch.app.ui.theme.SurfaceElevated
import com.mediafetch.app.ui.theme.TextMuted
import com.mediafetch.app.ui.theme.TextPrimary
import com.mediafetch.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    isUpdatingYtDlp: Boolean,
    updateMessage: String?,
    onSetDefaultVideoQuality: (Int) -> Unit,
    onSetDefaultVideoContainer: (String) -> Unit,
    onSetDefaultAudioFormat: (String) -> Unit,
    onSetDefaultAudioBitrate: (Int) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onUpdateYtDlp: () -> Unit,
    bottomContentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val videoHeights = listOf(2160, 1440, 1080, 720, 480, 360)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 22.sp
                )
                Text(
                    text = "Download defaults & engine management",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Default Video Quality
        item {
            SettingsCard(
                icon = Icons.Rounded.Videocam,
                title = "Default Video Quality",
                subtitle = "Pre-selected resolution & container on Home"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    videoHeights.forEach { h ->
                        ChoiceChip(
                            label = if (h >= 2160) "4K" else "${h}p",
                            selected = settings.defaultVideoQuality == h,
                            onClick = { onSetDefaultVideoQuality(h) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoContainer.entries.forEach { container ->
                        ChoiceChip(
                            label = container.label,
                            selected = settings.defaultVideoContainer.equals(container.ext, true),
                            onClick = { onSetDefaultVideoContainer(container.ext) }
                        )
                    }
                }
            }
        }

        // Default Audio Quality
        item {
            SettingsCard(
                icon = Icons.Rounded.Audiotrack,
                title = "Default Audio Settings",
                subtitle = "Format & bitrate for Audio-Only downloads"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioFormat.entries.forEach { fmt ->
                        ChoiceChip(
                            label = fmt.label,
                            selected = settings.defaultAudioFormat.equals(fmt.ext, true),
                            onClick = { onSetDefaultAudioFormat(fmt.ext) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioOption.BITRATES.forEach { kbps ->
                        ChoiceChip(
                            label = "${kbps}kbps",
                            selected = settings.defaultAudioBitrate == kbps,
                            onClick = { onSetDefaultAudioBitrate(kbps) }
                        )
                    }
                }
            }
        }

        // Wi-Fi Only Toggle
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceDark,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wi-Fi Only Downloads",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Wait for an unmetered Wi-Fi network before downloading",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = settings.wifiOnly,
                        onCheckedChange = onSetWifiOnly,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BackgroundDark,
                            checkedTrackColor = CyanAccent,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = SurfaceElevated
                        )
                    )
                }
            }
        }

        // yt-dlp Binary Updater
        item {
            SettingsCard(
                icon = Icons.Rounded.SystemUpdate,
                title = "yt-dlp Engine",
                subtitle = "Version: ${settings.ytDlpVersion} • Runs locally with bundled FFmpeg"
            ) {
                Button(
                    onClick = onUpdateYtDlp,
                    enabled = !isUpdatingYtDlp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoAccent,
                        contentColor = TextPrimary,
                        disabledContainerColor = SurfaceElevated
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isUpdatingYtDlp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = CyanBright,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Updating yt-dlp…", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Update yt-dlp Binary", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (!updateMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = updateMessage,
                        color = CyanBright,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Storage Location Info
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceDark,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = IndigoAccent,
                        modifier = Modifier
                            .size(22.dp)
                            .padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Save Locations (MediaStore)",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Videos: Movies/VideoDownloader\nAudio: Music/VideoDownloader",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                        Text(
                            text = "Files appear automatically in your Gallery & Music apps.",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceDark,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CyanAccent.copy(alpha = 0.2f) else BackgroundDark.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, if (selected) CyanAccent else SurfaceBorder)
    ) {
        Text(
            text = label,
            color = if (selected) CyanBright else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
