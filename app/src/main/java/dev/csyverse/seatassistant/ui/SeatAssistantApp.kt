package dev.csyverse.seatassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.csyverse.seatassistant.monitor.MonitorController
import dev.csyverse.seatassistant.ui.browser.SeatWebScreen
import dev.csyverse.seatassistant.ui.monitor.MonitorScreen

@Composable
internal fun SeatAssistantApp() {
    val context = LocalContext.current
    val controller = remember { MonitorController.getInstance(context.applicationContext) }
    var showMonitor by rememberSaveable { mutableStateOf(false) }
    val monitorStateHolder = rememberSaveableStateHolder()

    Box(modifier = Modifier.fillMaxSize()) {
        SeatWebScreen(
            modifier = Modifier.fillMaxSize(),
            backEnabled = !showMonitor,
            webViewActive = !showMonitor,
        )

        if (!showMonitor) {
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 12.dp, bottom = 96.dp)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { showMonitor = true }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "监控",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (showMonitor) {
            monitorStateHolder.SaveableStateProvider("monitor-draft") {
                MonitorScreen(
                    controller = controller,
                    onClose = { showMonitor = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f),
                )
            }
        }
    }
}
