package com.github.korurg.database.entity.tmdb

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

/** One language's name and overview of a [TmdbEpisode]. */
@Entity
@Table(name = "tmdb_episode_translation")
interface TmdbEpisodeTranslation {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Episode. */
    @Key
    @ManyToOne
    @JoinColumn(name = "episode_id")
    val episode: TmdbEpisode

    /** Language. */
    @Key
    val language: Language

    /** Localized name. */
    val name: String?

    /** Overview text. */
    val overview: String?

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
