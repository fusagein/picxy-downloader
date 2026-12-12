package com.picxy.downloader.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picxy.downloader.model.Job
import com.picxy.downloader.model.JobState
import com.picxy.downloader.model.MediaInfo
import com.picxy.downloader.model.QualityPreset
import com.picxy.downloader.vm.UiState

@Composable
fun DownloadScreen(state: UiState, vm: com.picxy.downloader.vm.MainViewModel) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Header(state) }

        item {
            UrlField(
                state = state,
                onUrl = vm::setUrl,
                onFetch = vm::fetch,
                onClear = { vm.setUrl("") },
                onPaste = {
                    val text = readClipboard(context)
                    if (text.isNullOrBlank()) {
                        vm.toast("Clipboard is empty.", true)
                    } else {
                        vm.setUrl(text)
                        vm.fetch()
                    }
                }
            )
        }

        if (!state.engineReady) {
            item { EngineBanner(state) }
        }

        if (state.analyzing) {
            item { AnalyzingCard() }
        }

        state.media?.let { media ->
            item {
                MediaCard(
                    media = media,
                    thumbnail = state.thumbnail?.let { it.asImageBitmap() },
                    qualityId = state.qualityId,
                    onQuality = vm::setQuality,
                    onDownload = vm::enqueue
                )
            }
        }

        item {
            QueueHeader(
                active = state.activeCount,
                total = state.jobs.size,
                onClear = vm::clearFinished
            )
        }

        if (state.jobs.isEmpty()) {
            item { EmptyQueue() }
        }

        items(state.jobs, key = { it.id }) { job ->
            JobCard(
                job = job,
                onCancel = { vm.cancel(job.id) },
                onRetry = { vm.retry(job.id) },
                onRemove = { vm.remove(job.id) }
            )
        }
    }
}

private fun readClipboard(context: Context): String? {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = manager.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
}

// --------------------------------------------------------------------- header

@Composable
private fun Header(state: UiState) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PICXY",
                color = Dim,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.6.sp
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .height(1.dp)
                    .weight(1f)
                    .background(StrokeSoft)
            )
            Spacer(Modifier.width(10.dp))
            EngineChip(state)
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Downloader",
            color = TextBright,
            fontFamily = InterDisplay,
            fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Anything on the internet — video, audio, whatever the link holds.",
            color = Muted,
            fontSize = 12.5.sp
        )
    }
}

@Composable
private fun EngineChip(state: UiState) {
    val dot = when {
        state.engineBusy -> Dim
        state.engineReady -> TextBright
        else -> Danger
    }
    val label = when {
        state.engineBusy -> "STARTING"
        state.engineReady -> "READY"
        else -> "OFFLINE"
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Surface1)
            .border(1.dp, StrokeSoft, RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (state.engineReady) Muted else Dim,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
    }
}

// --------------------------------------------------------------------- url bar

@Composable
private fun UrlField(
    state: UiState,
    onUrl: (String) -> Unit,
    onFetch: () -> Unit,
    onClear: () -> Unit,
    onPaste: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = state.url,
            onValueChange = onUrl,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            textStyle = TextStyle(fontSize = 13.5.sp, fontFamily = Inter, color = TextBright),
            placeholder = {
                Text(
                    text = "Paste a link — YouTube, Instagram, X, TikTok…",
                    color = Dim,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(Tabler.link, contentDescription = null, tint = Dim, modifier = Modifier.size(17.dp))
            },
            trailingIcon = {
                if (state.url.isNotBlank()) {
                    Icon(
                        imageVector = Tabler.x,
                        contentDescription = "Clear",
                        tint = Dim,
                        modifier = Modifier
                            .size(17.dp)
                            .clickable { onClear() }
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
            keyboardActions = KeyboardActions(onGo = { onFetch() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Stroke,
                unfocusedBorderColor = StrokeSoft,
                focusedContainerColor = Surface1,
                unfocusedContainerColor = Surface1,
                cursorColor = TextBright,
                focusedTextColor = TextBright,
                unfocusedTextColor = TextBright
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GhostIconButton(icon = Tabler.clipboard, onClick = onPaste, size = 46.dp, iconSize = 18.dp)

            PrimaryButton(
                text = if (state.analyzing) "Reading link…" else "Fetch",
                icon = Tabler.search,
                onClick = onFetch,
                enabled = !state.analyzing && state.url.isNotBlank(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// --------------------------------------------------------------------- engine banner

@Composable
private fun EngineBanner(state: UiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Surface1)
            .border(1.dp, StrokeSoft, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Tabler.bolt, contentDescription = null, tint = if (state.engineBusy) Muted else Danger, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = if (state.engineBusy) "Preparing the engine" else "Engine unavailable",
                color = TextBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = state.engineStatus,
                color = Muted,
                fontSize = 11.5.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnalyzingCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Surface1)
            .border(1.dp, StrokeSoft, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            color = Muted,
            strokeWidth = 1.6.dp
        )
        Spacer(Modifier.width(12.dp))
        Text("Asking the site what it has…", color = Muted, fontSize = 12.5.sp)
    }
}

// --------------------------------------------------------------------- media card

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaCard(
    media: MediaInfo,
    thumbnail: androidx.compose.ui.graphics.ImageBitmap?,
    qualityId: String,
    onQuality: (String) -> Unit,
    onDownload: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, StrokeSoft, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(width = 92.dp, height = 62.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(SurfaceHi),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Tabler.photo, contentDescription = null, tint = Dim, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    color = TextBright,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = media.metaLine.ifBlank { media.site },
                    color = Dim,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QualityPreset.ALL.forEach { preset ->
                PillButton(
                    label = preset.label,
                    selected = preset.id == qualityId,
                    onClick = { onQuality(preset.id) }
                )
            }
        }

        PrimaryButton(
            text = "Download · ${QualityPreset.byId(qualityId).label}",
            icon = Tabler.download,
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp
        )
    }
}

// --------------------------------------------------------------------- queue

@Composable
private fun QueueHeader(active: Int, total: Int, onClear: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Eyebrow("Queue")
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (total == 0) "" else "· $total",
            color = Dim,
            fontSize = 11.sp
        )
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(visible = total > 0, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onClear() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Tabler.trash, contentDescription = null, tint = Dim, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text("Clear finished", color = Dim, fontSize = 11.sp)
            }
        }
        if (active > 0) {
            Text(
                text = "$active running",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun EmptyQueue() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, StrokeSoft, RoundedCornerShape(14.dp))
            .padding(vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Tabler.arrowDown, contentDescription = null, tint = Stroke, modifier = Modifier.size(26.dp))
        Text("Nothing queued yet.", color = Muted, fontSize = 12.5.sp)
        Text("Paste a link above to start.", color = Dim, fontSize = 11.5.sp)
    }
}

@Composable
private fun JobCard(job: Job, onCancel: () -> Unit, onRetry: () -> Unit, onRemove: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(Surface1)
            .border(1.dp, if (job.isActive) Stroke else StrokeSoft, RoundedCornerShape(13.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = when (job.state) {
                    JobState.DONE -> Tabler.check
                    JobState.FAILED, JobState.CANCELED -> Tabler.alertCircle
                    JobState.POST -> Tabler.bolt
                    else -> Tabler.arrowDown
                },
                contentDescription = null,
                tint = when (job.state) {
                    JobState.DONE -> TextBright
                    JobState.FAILED, JobState.CANCELED -> Danger
                    else -> Muted
                },
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = job.title,
                color = if (job.isFailed) Muted else TextBright,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = job.qualityLabel,
                color = Dim,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
        }

        if (job.state == JobState.QUEUED || job.isActive) {
            PicxyProgress(value = job.progress, height = 3.dp)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = job.metaLine,
                color = if (job.isFailed && !job.error.isNullOrBlank()) Danger else Dim,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (job.isActive || job.state == JobState.QUEUED) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (job.state == JobState.QUEUED) "Queued" else if (job.state == JobState.POST) "Finishing" else job.percentText,
                    color = Muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.width(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (job.canCancel) {
                    MiniAction(Tabler.playerStop, onCancel)
                }
                if (job.canRetry) {
                    MiniAction(Tabler.refresh, onRetry)
                }
                if (!job.isActive) {
                    MiniAction(Tabler.trash, onRemove)
                }
            }
        }
    }
}

@Composable
private fun MiniAction(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(SurfaceHi)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(13.dp))
    }
}
