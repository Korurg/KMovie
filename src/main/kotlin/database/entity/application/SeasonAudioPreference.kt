package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/**
 * The studio the user prefers for one season of a series.
 *
 * A season is the viewing unit of a series: picking a dubbing for one episode can be
 * remembered for the whole season, and then every file of that season starts with it.
 * One row per title and season — a new choice replaces the old one.
 */
@Entity
@Table(name = "season_audio_preference")
interface SeasonAudioPreference {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val title: Title

    /** Season number. */
    @Key
    @Column(name = "season_number")
    val seasonNumber: Int

    /** Studio. */
    @ManyToOne
    @JoinColumn(name = "studio_id")
    val studio: AudioStudio

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
