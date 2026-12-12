package com.picxy.downloader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val SmoothEase = CubicBezierEasing(0.22f, 0.8f, 0.22f, 1f)

/** Thin, smoothly animated progress track — the Compose twin of the desktop control. */
@Composable
fun PicxyProgress(
    value: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    barColor: Color = TextBright
) {
    val animated by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = tween(280, easing = SmoothEase),
        label = "progress"
    )

    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = Track, cornerRadius = radius, size = size)
        if (animated > 0.001f) {
            drawRoundRect(
                color = barColor,
                cornerRadius = radius,
                size = Size(size.width * animated, size.height)
            )
        }
    }
}

@Composable
fun PillButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) TextBright else Color.Transparent, tween(180), label = "pillBg")
    val fg by animateColorAsState(if (selected) Bg else Muted, tween(180), label = "pillFg")
    val border by animateColorAsState(if (selected) TextBright else Stroke, tween(180), label = "pillBorder")

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(horizontal = 15.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 46.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) TextBright else SurfaceHi)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = if (enabled) Bg else Dim,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                color = if (enabled) Bg else Dim,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun GhostIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    size: Dp = 40.dp,
    tint: Color = Muted,
    iconSize: Dp = 18.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(11.dp))
            .background(SurfaceHi)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Monochrome switch matching the desktop "Switch" control theme. */
@Composable
fun PicxySwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val knob by animateDpAsState(if (checked) 20.dp else 2.dp, tween(220, easing = SmoothEase), label = "knob")
    val track by animateColorAsState(if (checked) TextBright else SurfaceHi, tween(200), label = "switchTrack")

    Box(
        modifier = Modifier
            .width(42.dp)
            .height(24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(track)
            .border(1.dp, if (checked) TextBright else Stroke, RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
    ) {
        Box(
            modifier = Modifier
                .padding(start = knob, top = 3.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(if (checked) Bg else Dim)
        )
    }
}

@Composable
fun Eyebrow(text: String) {
    Text(
        text = text.uppercase(),
        color = Dim,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp
    )
}
