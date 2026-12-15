package com.github.korurg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import com.github.korurg.feature.recommendation.domain.MonitorSize
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import kotlin.math.roundToInt

/**
 * Resolution of the monitor the window currently sits on, in physical pixels.
 *
 * Unlike the window size, this is independent of how the user sized or maximized the
 * window and follows the monitor when the window is moved to another screen.
 */
@Composable
fun rememberMonitorSize(window: ComposeWindow): MonitorSize? {
    var size by remember(window) { mutableStateOf(monitorSizeOf(window)) }
    DisposableEffect(window) {
        val listener = object : ComponentAdapter() {
            override fun componentMoved(e: ComponentEvent?) {
                size = monitorSizeOf(window)
            }

            override fun componentResized(e: ComponentEvent?) {
                size = monitorSizeOf(window)
            }
        }
        window.addComponentListener(listener)
        onDispose { window.removeComponentListener(listener) }
    }
    return size
}

private fun monitorSizeOf(window: ComposeWindow): MonitorSize? {
    val config = window.graphicsConfiguration ?: return null
    val bounds = config.bounds
    // AWT bounds are in user space; defaultTransform converts to device pixels, so a
    // scaled desktop does not turn a 4K monitor into a 1080p one.
    val transform = config.defaultTransform
    val width = (bounds.width * transform.scaleX).roundToInt()
    val height = (bounds.height * transform.scaleY).roundToInt()
    if (width <= 0 || height <= 0) return null
    return MonitorSize(width, height)
}
