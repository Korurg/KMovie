package com.github.korurg.feature.library.domain

import com.github.korurg.shared.audio.AudioOption

/**
 * Which dubbing a watch should start with, before the player is touched.
 *
 * The order is the point: the choice remembered for this exact file, then the
 * season-wide choice, then the title-wide one, then a fresh pick. An explicit
 * choice by the viewer has no rule here: it arrives as [playbackRequest] fields
 * and wins before this decision.
 */
sealed interface AudioStart {
    /** Play with the remembered studio and, when the file's own row knows it, its track. */
    data class Remembered(
        /** Studio ID. */
        val studioId: Long,
        /** Track index. */
        val trackIndex: Int?,
    ) : AudioStart

    /** A season-wide choice: no track index belongs to this file, so it is applied after launch. */
    data class SeasonWide(
        /** Studio ID. */
        val studioId: Long,
    ) : AudioStart

    /** A title-wide choice: no track index belongs to this file, so it is applied after launch. */
    data class TitleWide(
        /** Studio ID. */
        val studioId: Long,
    ) : AudioStart

    /** No remembered choice: none, a single track, or the picker's answer. */
    data class Options(
        /** Options. */
        val options: List<AudioOption>,
    ) : AudioStart

    companion object {
        fun decide(
            rememberedStudioId: Long?,
            rememberedTrackIndex: Int?,
            seasonStudioId: Long?,
            titleStudioId: Long?,
            options: List<AudioOption>,
        ): AudioStart = when {
            rememberedStudioId != null -> Remembered(rememberedStudioId, rememberedTrackIndex)
            seasonStudioId != null -> SeasonWide(seasonStudioId)
            titleStudioId != null -> TitleWide(titleStudioId)
            else -> Options(options)
        }
    }
}
