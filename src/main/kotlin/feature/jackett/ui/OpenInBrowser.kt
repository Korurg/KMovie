package com.github.korurg.feature.jackett.ui

import io.github.oshai.kotlinlogging.KotlinLogging
import java.awt.Desktop
import java.net.URI

private val logger = KotlinLogging.logger {}

/**
 * Opens an address in the system browser; returns whether a launcher was started.
 *
 * `Desktop.browse` is reported unsupported on some Linux desktops, so the
 * platform opener (`xdg-open`/`gio`, `open`, `rundll32`) is used as a fallback.
 */
fun openInBrowser(url: String): Boolean {
    val trimmed = url.trim()
    val uri = runCatching { URI(trimmed) }
        .onFailure { logger.warn(it) { "app: invalid URL for the browser" } }
        .getOrNull() ?: return false
    if (uri.scheme != "http" && uri.scheme != "https") {
        logger.warn { "app: unsupported URL scheme for the browser" }
        return false
    }
    val viaDesktop = runCatching {
        val desktop = Desktop.getDesktop()
        if (desktop.isSupported(Desktop.Action.BROWSE)) {
            desktop.browse(uri)
            true
        } else {
            false
        }
    }.onFailure { logger.debug(it) { "app: desktop browser API failed, trying a platform opener" } }
        .getOrDefault(false)
    if (viaDesktop) return true
    val opened = launchPlatformOpener(trimmed)
    if (!opened) logger.warn { "app: cannot open the URL in the browser" }
    return opened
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
        }.onFailure { logger.debug(it) { "app: platform opener ${command.firstOrNull()} failed" } }
            .getOrDefault(false)
    }
}
