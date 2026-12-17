package com.github.korurg.feature.title.ui

import androidx.compose.ui.graphics.Color
import com.github.korurg.ui.theme.PersonAvatarColors

private const val HASH_MASK = 0x7FFFFFFF

/** One credited name: actor and role, director with no role. */
data class PersonRow(
    /** Name. */
    val name: String,
    /** Role. */
    val role: String?,
) {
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
    fun color(): Color = PersonAvatarColors[(name.hashCode() and HASH_MASK) % PersonAvatarColors.size]
}
