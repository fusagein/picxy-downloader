package com.picxy.downloader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picxy.downloader.BuildConfig
import com.picxy.downloader.data.Settings
import com.picxy.downloader.vm.UiState

@Composable
fun SettingsScreen(
    state: UiState,
    update: ((Settings) -> Settings) -> Unit,
    onResetFolder: () -> Unit
) {
    val settings = state.settings

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "PREFERENCES",
                    color = Dim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.6.sp
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Settings",
                    color = TextBright,
                    fontFamily = InterDisplay,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            Section("Output") {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Tabler.folder, contentDescription = null, tint = Muted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Save downloads to",
                            color = TextBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = settings.outputFolder.ifBlank { "Not set" },
                        color = Muted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(12.dp))
                    GhostAction(text = "Reset to default folder", icon = Tabler.refresh, onClick = onResetFolder)
                }
            }
        }

        item {
            Section("Queue") {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        text = "Simultaneous downloads",
                        color = TextBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "How many files the engine fetches at the same time.",
                        color = Dim,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..4).forEach { count ->
                            PillButton(
                                label = "$count",
                                selected = settings.maxConcurrent == count,
                                onClick = { update { s -> s.copy(maxConcurrent = count) } }
                            )
                        }
                    }
                }
            }
        }

        item {
            Section("Format & metadata") {
                Column {
                    SettingSwitch(
                        title = "Prefer MP4",
                        subtitle = "Merge video and audio into an MP4 container when possible.",
                        checked = settings.preferMp4,
                        onChange = { value -> update { it.copy(preferMp4 = value) } }
                    )
                    Divider()
                    SettingSwitch(
                        title = "Embed metadata",
                        subtitle = "Write title, channel and date into the file.",
                        checked = settings.embedMetadata,
                        onChange = { value -> update { it.copy(embedMetadata = value) } }
                    )
                    Divider()
                    SettingSwitch(
                        title = "Embed thumbnail",
                        subtitle = "Attach the cover image to video files.",
                        checked = settings.embedThumbnail,
                        onChange = { value -> update { it.copy(embedThumbnail = value) } }
                    )
                    Divider()
                    SettingSwitch(
                        title = "Subtitles",
                        subtitle = "Fetch and embed English / Persian subtitles when offered.",
                        checked = settings.embedSubtitles,
                        onChange = { value -> update { it.copy(embedSubtitles = value) } }
                    )
                    Divider()
                    SettingSwitch(
                        title = "Skip sponsor segments",
                        subtitle = "Cut sponsor and self-promo blocks out of videos.",
                        checked = settings.sponsorBlock,
                        onChange = { value -> update { it.copy(sponsorBlock = value) } }
                    )
                }
            }
        }

        item {
            Section("Engine") {
                Column(Modifier.padding(14.dp)) {
                    InfoRow(label = "Status", value = state.engineStatus)
                    Divider()
                    InfoRow(label = "Version", value = state.engineVersion.ifBlank { "yt-dlp" })
                    Divider()
                    InfoRow(label = "Bundled", value = "yt-dlp + ffmpeg, on device")
                    Divider()
                    InfoRow(label = "Presets", value = "Best up to 2160p, MP3 audio")
                }
            }
        }

        item {
            Section("About") {
                Column(Modifier.padding(14.dp)) {
                    InfoRow(label = "App", value = "PICXY Downloader ${BuildConfig.VERSION_NAME}")
                    Divider()
                    InfoRow(label = "Engine", value = "youtubedl-android · GPL-3.0")
                    Divider()
                    InfoRow(label = "Interface", value = "Inter · Tabler Icons (MIT)")
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Eyebrow(title)
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Surface1)
                .border(1.dp, StrokeSoft, RoundedCornerShape(14.dp)),
            content = content
        )
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(StrokeSoft)
    )
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextBright, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Dim, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(14.dp))
        PicxySwitch(checked = checked, onChange = onChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Dim, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            color = Muted,
            fontSize = 11.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GhostAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(SurfaceHi)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}
