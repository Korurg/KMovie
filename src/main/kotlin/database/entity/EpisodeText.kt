package com.github.korurg.database.entity

import com.github.korurg.shared.language.Language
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
 * What an [Episode] is called, in one language, and when it aired.
 *
 * Metadata only: a release-born episode has no row here until TMDB describes it, and
 * the episode list still works without one (the number is the label).
 */
@Entity
@Table(name = "episode_translation")
interface EpisodeText {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Episode. */
    @Key
    @ManyToOne
    @JoinColumn(name = "episode_id")
    val episode: Episode

    /** Language. */
    @Key
    val language: Language

    /** Name. */
    val name: String?

    /** Overview text. */
    val overview: String?

    /** Air date. */
    @Column(name = "air_date")
    val airDate: String?

    /** Runtime minutes. */
    @Column(name = "runtime_minutes")
    val runtimeMinutes: Int?

    /** TMDB still of the episode, shown as its thumbnail in the series block. */
    @Column(name = "still_path")
    val stillPath: String?

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
