package com.picxy.downloader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.picxy.downloader.vm.MainViewModel
import kotlinx.coroutines.delay

private data class NavItem(val label: String, val icon: ImageVector, val page: Int)

private val navItems = mapOf(
    0 to NavItem("Download", Tabler.download, 0),
    1 to NavItem("Settings", Tabler.settings, 1)
)

@Composable
fun PicxyRoot(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()

    PicxyTheme {
        val wide = LocalConfiguration.current.screenWidthDp >= 600

        Box(Modifier.fillMaxSize().background(Bg)) {

            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Rail(state.page) { vm.setPage(it) }
                    Box(Modifier.weight(1f)) {
                        Page(state, vm)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        Page(state, vm)
                    }
                    BottomBar(state.page) { vm.setPage(it) }
                }
            }

            ToastHost(state) { vm.dismissToast() }
        }
    }
}

@Composable
private fun Page(state: com.picxy.downloader.vm.UiState, vm: MainViewModel) {
    Crossfade(targetState = state.page, animationSpec = tween(200), label = "page") { page ->
        when (page) {
            1 -> SettingsScreen(
                state = state,
                update = vm::updateSettings,
                onResetFolder = vm::resetOutputFolderToDefault
            )

            else -> DownloadScreen(state = state, vm = vm)
        }
    }
}

// --------------------------------------------------------------------- chrome

@Composable
private fun BottomBar(current: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Rail)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(StrokeSoft))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            navItems.values.forEach { item ->
                NavTab(item = item, selected = current == item.page, onClick = { onSelect(item.page) })
            }
        }
    }
}

@Composable
private fun Rail(current: Int, onSelect: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .fillMaxSize()
            .background(Rail)
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "PICXY",
            color = Dim,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(14.dp))
        navItems.values.forEach { item ->
            NavTab(item = item, selected = current == item.page, onClick = { onSelect(item.page) })
        }
    }
}

@Composable
private fun NavTab(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (selected) TextBright else Dim,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = item.label,
            color = if (selected) TextBright else Dim,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun ToastHost(state: com.picxy.downloader.vm.UiState, onDismiss: () -> Unit) {
    val message = state.toast

    LaunchedEffect(message) {
        if (message != null) {
            delay(3400)
            onDismiss()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, bottom = 96.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = message != null,
            enter = slideInVertically(tween(240)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceHi)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (state.toastError) Tabler.alertCircle else Tabler.check,
                    contentDescription = null,
                    tint = if (state.toastError) Danger else TextBright,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = message ?: "",
                    color = if (state.toastError) Color(0xFFFCA5A5) else TextBright,
                    fontSize = 11.5.sp,
                    maxLines = 3
                )
            }
        }
    }
}
