package com.github.korurg.feature.audio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.ui.AudioSettingsActions
import com.github.korurg.feature.audio.ui.AudioStudioSettingsItem
import com.github.korurg.shared.audio.AUDIO_RATING_MAX
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.DangerColor
import com.github.korurg.ui.theme.RatingColor
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage

private const val PLURAL_TEN = 10
private const val PLURAL_HUNDRED = 100
private const val PLURAL_ONE = 1
private const val PLURAL_ELEVEN = 11
private const val PLURAL_FEW_FROM = 2
private const val PLURAL_FEW_TO = 4
private const val PLURAL_FEW_TEEN_FROM = 12
private const val PLURAL_FEW_TEEN_TO = 14

/** One collapsible studio row with its name, rating, aliases and delete action. */
@Composable
fun AudioStudioAccordion(
    studio: AudioStudioSettingsItem,
    messageKey: MessageKey?,
    actions: AudioSettingsActions,
    onDeleteRequested: () -> Unit,
) {
    var expanded by rememberSaveable(studio.id) { mutableStateOf(false) }
    val expandedText = localizedText(if (expanded) "audioSettingsExpanded" else "audioSettingsCollapsed")
    val toggleLabel = localizedText(
        if (expanded) "audioSettingsCollapse" else "audioSettingsExpand",
        "name" to studio.name,
    )
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { stateDescription = expandedText }
                .clickable(role = Role.Button, onClickLabel = toggleLabel) { expanded = !expanded }
                .padding(vertical = 2.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = studio.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = aliasCountText(studio.aliases.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StudioStars(studio, onRatingChanged = { actions.onRatingChanged(studio.id, it) })
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (expanded) "▾" else "▸",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        if (expanded) {
            StudioDetails(studio, messageKey, actions, onDeleteRequested)
        }
    }
}

@Composable
private fun StudioDetails(
    studio: AudioStudioSettingsItem,
    messageKey: MessageKey?,
    actions: AudioSettingsActions,
    onDeleteRequested: () -> Unit,
) {
    var draft by remember(studio.id) { mutableStateOf("") }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        SettingsErrorMessage(messageKey)
        AudioStudioAliasChips(
            aliases = studio.aliases,
            onAliasRemoved = { normalizedKey -> actions.onAliasRemoved(studio.id, normalizedKey) },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            CompactTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = localizedText("audioSettingsAliasPlaceholder"),
                modifier = Modifier.weight(1f),
            )
            CompactAliasButton(
                enabled = draft.isNotBlank(),
                text = "+ ${localizedText("audioSettingsAdd")}",
                color = MaterialTheme.colorScheme.primary,
                onClick = {
                    if (actions.onAliasAdded(studio.id, draft.trim())) {
                        draft = ""
                    }
                },
            )
            CompactAliasButton(
                enabled = true,
                text = localizedText("audioSettingsDelete"),
                color = DangerColor,
                onClick = onDeleteRequested,
            )
        }
    }
}

@Composable
private fun CompactAliasButton(enabled: Boolean, text: String, color: Color, onClick: () -> Unit) {
    val buttonColor = if (enabled) color else color.copy(alpha = 0.4f)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, buttonColor.copy(alpha = 0.8f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = buttonColor),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier.height(32.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StudioStars(studio: AudioStudioSettingsItem, onRatingChanged: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (star in 1..AUDIO_RATING_MAX) {
            val description = localizedText(
                "audioChoiceSetRating",
                "rating" to star,
                "name" to studio.name,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { onRatingChanged(star) })
                    .semantics { contentDescription = description },
            ) {
                Text(
                    text = if (star <= studio.rating) "★" else "☆",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (star <= studio.rating) RatingColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun aliasCountText(count: Int): String {
    val key = when {
        count % PLURAL_TEN == PLURAL_ONE && count % PLURAL_HUNDRED != PLURAL_ELEVEN ->
            "audioSettingsAliasCountOne"

        count % PLURAL_TEN in PLURAL_FEW_FROM..PLURAL_FEW_TO &&
            count % PLURAL_HUNDRED !in PLURAL_FEW_TEEN_FROM..PLURAL_FEW_TEEN_TO ->
            "audioSettingsAliasCountFew"

        else -> "audioSettingsAliasCountMany"
    }
    return localizedText(key, "count" to count)
}
