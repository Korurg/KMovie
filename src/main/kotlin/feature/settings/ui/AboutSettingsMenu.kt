package com.github.korurg.feature.settings.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.localizedText
import io.github.oshai.kotlinlogging.KotlinLogging
import java.awt.Desktop
import java.net.URI

private val logger = KotlinLogging.logger {}

/**
 * About the application.
 *
 * The TMDB part is not decoration: their API terms require the notice that this
 * product uses the TMDB API but is not endorsed or certified by TMDB, and this is
 * where the app states it.
 */
@Composable
fun AboutSettingsMenu() {
    SettingsPage(
        title = localizedText("aboutSettings"),
        description = localizedText("aboutSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("aboutApp")) {
            Text(
                text = localizedText("aboutAppName"),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = localizedText("aboutAppDescription"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        SettingsSection(title = localizedText("aboutTmdb")) {
            Text(
                text = localizedText("aboutTmdbNotice"),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = localizedText("aboutTmdbAttribution"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinkButton("https://www.themoviedb.org/", localizedText("aboutTmdbSite"))
                Spacer(Modifier.width(8.dp))
                LinkButton("https://developer.themoviedb.org/docs", localizedText("aboutTmdbDocs"))
            }
        }

        SettingsSection(title = localizedText("aboutLicenses")) {
            Text(
                text = localizedText("aboutLicensesText"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LinkButton(url: String, label: String) {
    Row {
        TextButton(
            onClick = {
                runCatching { Desktop.getDesktop().browse(URI(url)) }
                    .onFailure { logger.warn(it) { "app: cannot open $url in the browser" } }
            },
        ) {
            Text(label)
        }
    }
}
