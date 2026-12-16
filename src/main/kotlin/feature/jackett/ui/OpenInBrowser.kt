package com.github.korurg.feature.jackett.ui

import java.awt.Desktop
import java.net.URI

/**
 * Opens an address in the system browser; returns whether a launcher was started.
 *
 * `Desktop.browse` is reported unsupported on some Linux desktops, so the
 * platform opener (`xdg-open`/`gio`, `open`, `rundll32`) is used as a fallback.
 */
fun openInBrowser(url: String): Boolean {
    val trimmed = url.trim()
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    if (uri.scheme != "http" && uri.scheme != "https") return false
    val viaDesktop = runCatching {
        val desktop = Desktop.getDesktop()
        if (desktop.isSupported(Desktop.Action.BROWSE)) {
            desktop.browse(uri)
            true
        } else {
            false
        }
    }.getOrDefault(false)
    if (viaDesktop) return true
    return launchPlatformOpener(trimmed)
}

private fun launchPlatformOpener(url: String): Boolean {
    val os = System.getProperty("os.name").lowercase()
    val candidates = when {
        os.contains("mac") -> listOf(listOf("open", url))
        os.contains("win") -> listOf(listOf("rundll32", "url.dll,FileProtocolHandler", url))
        else -> listOf(listOf("xdg-open", url), listOf("gio", "open", url))
    }
    return candidates.any { command ->
        runCatching {
            ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            true
        }.getOrDefault(false)
    }
}
