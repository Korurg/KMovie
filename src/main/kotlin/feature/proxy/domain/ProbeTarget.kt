package com.github.korurg.feature.proxy.domain

/**
 * One address the availability panel checks.
 *
 * Everything here comes from the live config, so a Jackett instance the user just added
 * appears without any registration. [local] marks entries no proxy can reach: they are
 * still checked, so the panel can say "reachable, direct only" instead of hiding the row.
 */
data class ProbeTarget(
    /** Label. */
    val label: String,
    /** Host. */
    val host: String,
    /** URL. */
    val url: String,
    val local: Boolean,
)
