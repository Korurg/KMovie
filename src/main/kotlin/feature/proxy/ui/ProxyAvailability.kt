package com.github.korurg.feature.proxy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.proxy.domain.AddressHealth
import com.github.korurg.feature.proxy.domain.ProxyServerUi
import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.ui.i18n.localizedText

@Composable
internal fun AvailabilityRow(row: AddressHealth, servers: List<ProxyServerUi>) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(row.target.label, style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (row.target.local) {
                Text(
                    text = localizedText("proxyDirectLocal"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ReachabilityLabel(localizedText("proxyAvailabilityDirect"), row.direct)
                row.viaProxy.entries.forEach { (id, reachability) ->
                    val name = servers.firstOrNull { it.id == id }?.displayName.orEmpty()
                    ReachabilityLabel(name.ifEmpty { localizedText("proxyAvailabilityProxy") }, reachability)
                }
            }
        }
        if (!row.target.local && row.viaProxy.isEmpty()) {
            Text(
                text = localizedText("proxyLocalNote"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ReachabilityLabel(label: String, reachability: Reachability) {
    val (text, color) = when (reachability) {
        is Reachability.Reachable -> "$label · ${formatLatency(reachability.millis)}" to
            MaterialTheme.colorScheme.primary

        is Reachability.Unreachable -> "$label · ${localizedText("proxyReachableUnreachable")}" to
            MaterialTheme.colorScheme.error

        Reachability.NotConfigured -> "$label · ${localizedText("proxyReachableNotConfigured")}" to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
}
