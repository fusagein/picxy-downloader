package com.picxy.downloader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picxy.downloader.model.Job
import com.picxy.downloader.model.JobState

@Composable
fun JobCard(
    job: Job,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .border(1.dp, if (job.isActive) Stroke else CardStroke, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(SurfaceHi),
                contentAlignment = Alignment.Center
            ) {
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
            }

            Spacer(Modifier.width(11.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = job.title,
                    color = if (job.isFailed) Muted else TextBright,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = job.metaLine,
                    color = if (job.isFailed && !job.error.isNullOrBlank()) Danger else Dim,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = job.qualityLabel,
                color = Dim,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp
            )
        }

        if (job.state == JobState.QUEUED || job.isActive) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PicxyProgress(value = job.progress, height = 3.dp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (job.state == JobState.QUEUED) "Queued"
                    else if (job.state == JobState.POST) "Finishing"
                    else job.percentText,
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (job.canCancel || job.canRetry || !job.isActive) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (job.canCancel) MiniAction(Tabler.playerStop, "Stop", onCancel)
                if (job.canRetry) MiniAction(Tabler.refresh, "Retry", onRetry)
                if (!job.isActive) MiniAction(Tabler.trash, "Remove", onRemove)
            }
        }
    }
}

@Composable
private fun MiniAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceHi)
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = Muted, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
