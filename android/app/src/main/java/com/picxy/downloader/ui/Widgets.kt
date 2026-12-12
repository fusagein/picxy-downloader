package com.picxy.downloader.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SoftEase = CubicBezierEasing(0.22f, 0.8f, 0.22f, 1f)

/** The white tile with the PICXY glyph — sits at the top of every screen. */
@Composable
fun AppLogo(size: Dp = 34.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.4f))
            .background(TextBright),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Tabler.arrowDown,
            contentDescription = null,
            tint = Bg,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

/** "Dashboard · 14 live projects" style strip above the content. */
@Composable
fun ScreenHeader(icon: ImageVector, title: String, meta: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(9.dp))
        Text(
            text = title,
            color = TextBright,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium
        )
        if (meta.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(meta, color = Dim, fontSize = 11.5.sp)
        }
    }
}

/** Card shell used by every panel: 16 dp radius, hairline border, soft top light. */
@Composable
fun PicxyCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x0DFFFFFF), Color.Transparent),
                    startY = 0f,
                    endY = 220f
                )
            )
            .border(1.dp, CardStroke, RoundedCornerShape(16.dp))
    ) {
        Box(Modifier.padding(padding)) { content() }
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    delta: String,
    modifier: Modifier = Modifier,
    negative: Boolean = false,
    hint: String = "vs last week"
) {
    PicxyCard(modifier = modifier, padding = 15.dp) {
        Column {
            Text(label, color = Muted, fontSize = 11.5.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                color = TextBright,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                lineHeight = 32.sp
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = delta,
                    color = if (negative) Danger else TextBright,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(5.dp))
                Text(hint, color = Dim, fontSize = 10.5.sp)
            }
        }
    }
}

/** Seven rounded bars, today highlighted — the graph from the reference design. */
@Composable
fun WeeklyChart(
    values: List<Pair<String, Int>>,
    modifier: Modifier = Modifier,
    highlightLast: Boolean = true
) {
    val peak = (values.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)

    Column(modifier) {
        if (values.isEmpty()) {
            Text("No downloads yet — your first file starts the graph.", color = Dim, fontSize = 11.5.sp)
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEachIndexed { index, entry ->
                val target = entry.second.toFloat() / peak.toFloat()
                val grown by animateFloatAsState(
                    targetValue = if (entry.second == 0) 0.04f else target.coerceIn(0.12f, 1f),
                    animationSpec = tween(520, delayMillis = index * 45, easing = SoftEase),
                    label = "bar$index"
                )
                val isLast = highlightLast && index == values.lastIndex
                val fill = when {
                    isLast -> TextBright
                    entry.second == 0 -> CardStroke
                    else -> SurfaceHi
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((96 * grown).dp)
                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(fill)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = entry.first,
                        color = if (isLast) Muted else Dim,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/** Small labelled row used inside cards (Settings, engine info). */
@Composable
fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Dim, fontSize = 11.5.sp)
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            color = Muted,
            fontSize = 11.5.sp,
            maxLines = 2,
            textAlign = TextAlign.End,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(CardStroke)
    )
}

/** Empty-state block. */
@Composable
fun EmptyBlock(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, CardStroke, RoundedCornerShape(16.dp))
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(CardBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Stroke, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, color = Muted, fontSize = 12.5.sp)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun FillBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize())
}
