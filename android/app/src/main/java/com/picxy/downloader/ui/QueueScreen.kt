package com.picxy.downloader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picxy.downloader.model.JobState
import com.picxy.downloader.vm.MainViewModel
import com.picxy.downloader.vm.UiState

@Composable
fun QueueScreen(state: UiState, vm: MainViewModel) {
    val running = state.jobs.count { it.isActive }
    val queued = state.jobs.count { it.state == JobState.QUEUED }
    val done = state.jobs.count { it.state == JobState.DONE }
    val failed = state.jobs.count { it.isFailed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ScreenHeader(
                    icon = Tabler.list,
                    title = "Queue",
                    meta = if (state.jobs.isEmpty()) "empty" else "${state.jobs.size} items"
                )
                Spacer(Modifier.weight(1f))
                if (state.jobs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardBg)
                            .clickable { vm.clearFinished() }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Tabler.trash, contentDescription = null, tint = Dim, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear", color = Dim, fontSize = 10.5.sp)
                    }
                }
            }
        }

        item {
            PicxyCard(modifier = Modifier.fillMaxWidth(), padding = 15.dp) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    QueueStat("Running", running, Modifier.weight(1f))
                    QueueStat("Queued", queued, Modifier.weight(1f))
                    QueueStat("Done", done, Modifier.weight(1f))
                    QueueStat("Failed", failed, Modifier.weight(1f))
                }
            }
        }

        if (state.jobs.isEmpty()) {
            item {
                EmptyBlock(
                    icon = Tabler.list,
                    title = "The queue is empty",
                    subtitle = "Everything you download shows up here with live progress."
                )
            }
        }

        items(state.jobs.reversed(), key = { it.id }) { job ->
            JobCard(
                job = job,
                onCancel = { vm.cancel(job.id) },
                onRetry = { vm.retry(job.id) },
                onRemove = { vm.remove(job.id) }
            )
        }

        if (state.jobs.isNotEmpty()) {
            item {
                Column {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Downloads run ${state.settings.maxConcurrent} at a time — change it in Settings.",
                        color = Dim,
                        fontSize = 10.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueStat(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString().padStart(2, '0'),
            color = if (value == 0) Dim else TextBright,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.3).sp
        )
        Spacer(Modifier.height(4.dp))
        Text(label, color = Dim, fontSize = 9.5.sp)
    }
}
