package com.github.korurg.ui.tmdb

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.episodes.domain.CardFact
import com.github.korurg.ui.localizedText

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
    factsTitle: String,
    people: List<PersonRow>,
    peopleTitle: String,
    peopleFooter: List<CardFact> = emptyList(),
    modifier: Modifier = Modifier,
) {
    if (facts.isEmpty() && people.isEmpty()) return
    Row(
        modifier.fillMaxWidth().widthIn(max = CardMaxWidth),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (facts.isNotEmpty()) {
            CardSurface(Modifier.weight(0.75f)) {
                Text(factsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    facts.forEach { FactLine(it) }
                }
            }
        }
        if (people.isNotEmpty()) {
            CardSurface(Modifier.weight(1.25f)) {
                Text(peopleTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    people.forEach { PersonLine(it) }
                }
                if (peopleFooter.isNotEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                            .size(width = 0.dp, height = 1.dp)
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
                .clip(RoundedCornerShape(50))
                .background(person.color()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = person.initials(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF16212A),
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

/** One credited name: actor and role, director with no role. */
data class PersonRow(val name: String, val role: String?) {
    /** First letters of the first two words, as the avatar shows them. */
    fun initials(): String = name.split(' ')
        .filter { it.isNotBlank() }
        .take(2)
        .map { it.first().uppercaseChar() }
        .joinToString("")

    /**
     * Avatar colour, stable for a name: a palette indexed by the name's hash, so the
     * same actor keeps the same circle across sessions and cards.
     */
    fun color(): Color {
        val palette = listOf(
            Color(0xFF8FB3D9),
            Color(0xFFC9A27A),
            Color(0xFF9D8FC4),
            Color(0xFF7FB3A3),
            Color(0xFFC48F8F),
            Color(0xFFB3C9A2),
        )
        return palette[(name.hashCode() and 0x7FFFFFFF) % palette.size]
    }
}
