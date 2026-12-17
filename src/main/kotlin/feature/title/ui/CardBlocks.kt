package com.github.korurg.feature.title.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.episodes.domain.CardFact
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.PersonAvatarInitialColor

private const val FACTS_WEIGHT = 0.75f
private const val PEOPLE_WEIGHT = 1.25f

/**
 * The reference row of the card: "about" and "cast" side by side.
 *
 * One row for both media types, which is what removes the empty column a separate
 * sidebar left behind: a film fills it with facts and cast, a series puts the same row
 * under its episode block.
 *
 * Each block is its own card, as in the mockup, and a block with nothing to show
 * disappears entirely — no border, no gap, no "unknown" placeholders. That is the
 * whole point of making metadata optional.
 */
@Composable
fun ReferenceRow(
    facts: List<CardFact>,
    people: List<PersonRow>,
    peopleFooter: List<CardFact> = emptyList(),
    modifier: Modifier = Modifier,
) {
    if (facts.isEmpty() && people.isEmpty()) return
    Row(
        modifier.fillMaxWidth().widthIn(max = CardMaxWidth),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (facts.isNotEmpty()) {
            CardSurface(Modifier.weight(FACTS_WEIGHT)) {
                Text(
                    localizedText("titleAbout"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    facts.forEach { FactLine(it) }
                }
            }
        }
        if (people.isNotEmpty()) {
            CardSurface(Modifier.weight(PEOPLE_WEIGHT)) {
                Text(
                    localizedText("titleCast"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    people.forEach { PersonLine(it) }
                }
                if (peopleFooter.isNotEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                            .size(width = 0.dp, height = 1.dp),
                    )
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        peopleFooter.forEach { FactLine(it, highlightValue = true) }
                    }
                }
            }
        }
    }
}

/** One labelled fact: the label in muted text, the value right-aligned and bright. */
@Composable
fun FactLine(fact: CardFact, highlightValue: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = localizedText(fact.labelKey),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = fact.value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlightValue) FontWeight.Medium else FontWeight.Normal,
            color = if (highlightValue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

/**
 * A credited person: initials in a coloured circle, the name, and the role under it.
 *
 * The mockup uses avatars; TMDB's cast carries no photo path in our model, so the
 * initials carry the same visual weight without a second image request per actor.
 */
@Composable
fun PersonLine(person: PersonRow) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(person.color()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = person.initials(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = PersonAvatarInitialColor,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = person.name,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            person.role?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
