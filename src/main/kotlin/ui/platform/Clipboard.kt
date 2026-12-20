package com.github.korurg.ui.platform

import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/**
 * Puts text on the system clipboard.
 *
 * Compose Desktop has no clipboard API of its own before 1.7 that is stable across
 * the platforms this app runs on, and the AWT clipboard is what every desktop app
 * uses anyway: a magnet copied here pastes into a torrent client, a browser or a
 * chat window.
 */
fun copyToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}
