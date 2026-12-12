package com.picxy.downloader.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.picxy.downloader.R

// ---- graphite palette, identical to the Windows build -----------------------
val Bg = Color(0xFF0A0A0B)
val Rail = Color(0xFF08080A)
val Surface1 = Color(0xFF111113)
val CardBg = Color(0xFF0E0E10)
val CardStroke = Color(0xFF1E1E22)
val SurfaceHi = Color(0xFF17171A)
val Stroke = Color(0xFF232327)
val StrokeSoft = Color(0xFF1A1A1D)
val TextBright = Color(0xFFF5F5F7)
val Muted = Color(0xFF94949C)
val Dim = Color(0xFF5E5E68)
val Danger = Color(0xFFF87171)
val Track = Color(0xFF1D1D21)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

val InterDisplay = FontFamily(
    Font(R.font.inter_display_semibold, FontWeight.SemiBold)
)

private val scheme = darkColorScheme(
    primary = TextBright,
    onPrimary = Bg,
    secondary = Muted,
    onSecondary = Bg,
    background = Bg,
    onBackground = TextBright,
    surface = Surface1,
    onSurface = TextBright,
    surfaceVariant = SurfaceHi,
    onSurfaceVariant = Muted,
    outline = Stroke,
    error = Danger
)

@Composable
fun PicxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme) {
        val base = LocalTextStyle.current
        CompositionLocalProvider(
            LocalTextStyle provides base.copy(fontFamily = Inter)
        ) {
            content()
        }
    }
}
