package com.picxy.downloader.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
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
import com.picxy.downloader.model.MediaInfo
import com.picxy.downloader.model.QualityPreset
import com.picxy.downloader.vm.MainViewModel
import com.picxy.downloader.vm.UiState
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(state: UiState, vm: MainViewModel) {
    val context = LocalContext.current

    val week = remember(state.daily) {
        val today = LocalDate.now()
        val formatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
        (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            day.format(formatter) to (state.daily[day.toString()] ?: 0)
        }
    }
    val weekTotal = week.sumOf { it.second }
    val todayCount = week.lastOrNull()?.second ?: 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { TopBar(state) }

        item { Greeting(state, todayCount) }

        item {
            LinkBlock(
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

        if (!state.engineReady) item { EngineBanner(state) }
        if (state.analyzing) item { AnalyzingCard() }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label = "Active",
                    value = state.activeCount.toString().padStart(2, '0'),
                    delta = "${state.jobs.count { it.state == com.picxy.downloader.model.JobState.QUEUED }}",
                    hint = "waiting",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    label = "Today",
                    value = todayCount.toString().padStart(2, '0'),
                    delta = "$weekTotal",
                    hint = "this week",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            PicxyCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Downloads", color = Muted, fontSize = 11.5.sp)
                        Spacer(Modifier.weight(1f))
                        Text("last 7 days", color = Dim, fontSize = 10.5.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = weekTotal.toString().padStart(2, '0'),
                        color = TextBright,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(Modifier.height(16.dp))
                    WeeklyChart(values = week, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Eyebrow("Recent")
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { vm.setPage(1) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Open queue", color = Dim, fontSize = 10.5.sp)
                    Spacer(Modifier.width(5.dp))
                    Icon(Tabler.chevronDown, contentDescription = null, tint = Dim, modifier = Modifier.size(11.dp))
                }
            }
        }

        val recent = state.jobs.takeLast(3).reversed()
        if (recent.isEmpty()) {
            item {
                EmptyBlock(
                    icon = Tabler.arrowDown,
                    title = "Nothing downloaded yet",
                    subtitle = "Paste a link above — the engine does the rest."
                )
            }
        } else {
            recent.forEach { job ->
                item(key = job.id) {
                    JobCard(
                        job = job,
                        onCancel = { vm.cancel(job.id) },
                        onRetry = { vm.retry(job.id) },
                        onRemove = { vm.remove(job.id) }
                    )
                }
            }
        }
    }
}

private fun readClipboard(context: Context): String? {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = manager.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
}

// ----------------------------------------------------------------- top bar

@Composable
private fun TopBar(state: UiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppLogo()
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                text = "PICXY",
                color = TextBright,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp
            )
            Text("Downloader", color = Dim, fontSize = 9.5.sp, letterSpacing = 0.4.sp)
        }
        Spacer(Modifier.weight(1f))
        EngineChip(state)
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
            .clip(RoundedCornerShape(9.dp))
            .background(CardBg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (state.engineReady) Muted else Dim,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
    }
}

// ----------------------------------------------------------------- greeting

@Composable
private fun Greeting(state: UiState, todayCount: Int) {
    val hour = remember { LocalTime.now().hour }
    val greeting = when {
        hour < 5 -> "Good night"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
    val subtitle = when {
        state.activeCount > 0 -> "${state.activeCount} downloading · $todayCount done today"
        todayCount > 0 -> "$todayCount saved today. Ready for more."
        else -> "Paste a link and the engine takes it from there."
    }

    Column {
        Text(
            text = greeting,
            color = TextBright,
            fontFamily = InterDisplay,
            fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.6).sp
        )
        Spacer(Modifier.height(5.dp))
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

// ----------------------------------------------------------------- link block

@Composable
private fun LinkBlock(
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
            shape = RoundedCornerShape(14.dp),
            textStyle = TextStyle(fontSize = 13.5.sp, fontFamily = Inter, color = TextBright),
            placeholder = {
                Text(
                    text = "Paste a link — YouTube, Instagram, X, TikTok…",
                    color = Dim,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(Tabler.search, contentDescription = null, tint = Dim, modifier = Modifier.size(17.dp))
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
                unfocusedBorderColor = CardStroke,
                focusedContainerColor = CardBg,
                unfocusedContainerColor = CardBg,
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

@Composable
private fun EngineBanner(state: UiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardBg)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Tabler.bolt,
            contentDescription = null,
            tint = if (state.engineBusy) Muted else Danger,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = if (state.engineBusy) "Preparing the engine" else "Engine unavailable",
                color = TextBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(state.engineStatus, color = Muted, fontSize = 11.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AnalyzingCard() {
    PicxyCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Muted, strokeWidth = 1.6.dp)
            Spacer(Modifier.width(12.dp))
            Text("Asking the site what it has…", color = Muted, fontSize = 12.5.sp)
        }
    }
}

// ----------------------------------------------------------------- media

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaCard(
    media: MediaInfo,
    thumbnail: androidx.compose.ui.graphics.ImageBitmap?,
    qualityId: String,
    onQuality: (String) -> Unit,
    onDownload: () -> Unit
) {
    PicxyCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 62.dp)
                        .clip(RoundedCornerShape(10.dp))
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
}
