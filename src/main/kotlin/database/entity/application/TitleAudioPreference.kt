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
 * The studio the user prefers for one title.
 *
 * The preference outlives a torrent: a new release of the same film inherits it,
 * while the per-file choice in `watch_progress` is only for that one file. One
 * row per title — a new choice replaces the old one.
 */
@Entity
@Table(name = "title_audio_preference")
interface TitleAudioPreference {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val title: Title

    /** Studio. */
    @ManyToOne
    @JoinColumn(name = "studio_id")
    val studio: AudioStudio

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
