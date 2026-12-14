package com.github.korurg.feature.title.ui

import androidx.compose.ui.graphics.Color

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
