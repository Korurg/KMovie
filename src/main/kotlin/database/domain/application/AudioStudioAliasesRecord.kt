package com.github.korurg.database.domain.application

/** A studio together with every spelling it is known by, for the settings page. */
data class AudioStudioAliasesRecord(
    /** Studio row. */
    val studio: AudioStudioRecord,
    /** Every spelling of its name, including the canonical name. */
    val aliases: List<StudioAliasRecord>,
)
