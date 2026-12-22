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
import com.github.korurg.shared.platform.openInBrowser
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection

/**
 * About the application.
 *
 * The TMDB part is not decoration: their API terms require the notice that this
 * product uses the TMDB API but is not endorsed or certified by TMDB, and this is
 * where the app states it.
 */
@Composable
fun AboutSettingsMenu(currentVersion: String) {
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
            Text(
                text = localizedText("aboutVersion", "version" to currentVersion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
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
                openInBrowser(url)
            },
        ) {
            Text(label)
        }
    }
}
