package com.github.korurg.feature.torrserver.domain

/** Byte size of one gibibyte, the unit the settings fields are typed in. */
internal const val GIB = 1024.0 * 1024.0 * 1024.0

/** Parses a Gibibyte field, accepting a comma as the decimal separator. */
internal fun String.toGibBytes(): Long? =
    replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { (it * GIB).toLong() }
