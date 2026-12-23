package com.github.korurg.feature.audio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.ui.AudioStudioAliasItem
import com.github.korurg.ui.i18n.localizedText

/** Aliases of a studio as compact chips; the canonical name has no remove button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioStudioAliasChips(aliases: List<AudioStudioAliasItem>, onAliasRemoved: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        aliases.forEach { alias ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 8.dp, end = if (alias.removable) 2.dp else 8.dp),
            ) {
                Text(text = alias.alias, style = MaterialTheme.typography.bodySmall)
                if (alias.removable) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable { onAliasRemoved(alias.normalizedKey) },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = localizedText(
                                "audioSettingsAliasRemoveName",
                                "alias" to alias.alias,
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}
