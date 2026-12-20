package com.github.korurg.feature.torrserver.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.StatePreparingColor
import com.github.korurg.ui.theme.SuccessColor

/** Server state line: a dot, a spinner while preparing, and the reason on failure. */
@Composable
fun TorrServerStatusRow(state: TorrServerState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Dot(state)
        when (state) {
            is TorrServerState.Running -> Text(
                text = "TorrServer ${state.version}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            is TorrServerState.Preparing -> {
                CircularProgressIndicator(Modifier.size(11.dp), strokeWidth = 2.dp)
                Text(
                    text = localizedText(state.messageKey),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            is TorrServerState.Failed -> Text(
                text = localizedText(state.messageKey) +
                    state.detail?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            TorrServerState.Idle -> Text(
                text = localizedText("torrServerIdle"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Dot(state: TorrServerState) {
    val color = when (state) {
        is TorrServerState.Running -> SuccessColor
        is TorrServerState.Failed -> MaterialTheme.colorScheme.error
        else -> StatePreparingColor
    }
    Box(Modifier.size(8.dp).background(color, CircleShape))
}
