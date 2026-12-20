package com.github.korurg.ui.widgets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.platform.copyToClipboard
import kotlinx.coroutines.delay

/**
 * Copies a magnet link, then shows a check instead of the copy icon.
 *
 * The switch back is what tells the user the click did something: the clipboard is
 * invisible, and a magnet pasted into the wrong window is a hard mistake to notice.
 * The same control is used by the torrents list and by the title card, so the two
 * screens behave alike.
 */
@Composable
fun MagnetCopyButton(magnet: String, modifier: Modifier = Modifier, iconSize: Dp = 16.dp, showLabel: Boolean = false) {
    var copied by remember(magnet) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_HINT_MS)
            copied = false
        }
    }
    if (showLabel) {
        TextButton(
            onClick = {
                copyToClipboard(magnet)
                copied = true
            },
            modifier = modifier,
        ) {
            CopyIcon(copied, iconSize)
            Spacer(Modifier.width(5.dp))
            Text(
                text = localizedText(if (copied) "copiedMagnet" else "copyMagnet"),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    } else {
        IconButton(
            onClick = {
                copyToClipboard(magnet)
                copied = true
            },
            modifier = modifier,
        ) {
            CopyIcon(copied, iconSize)
        }
    }
}

@Composable
private fun CopyIcon(copied: Boolean, size: Dp) {
    Icon(
        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
        contentDescription = localizedText(if (copied) "copiedMagnet" else "copyMagnet"),
        modifier = Modifier.size(size),
        tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** How long the check stays on screen after a copy. */
private const val COPIED_HINT_MS = 1_500L
