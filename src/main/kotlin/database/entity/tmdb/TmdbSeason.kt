package com.github.korurg.database.entity.tmdb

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
 * One season of a TMDB series.
 *
 * The business key is the title together with the season number: a season refresh
 * updates the row in place, so episodes and their translations keep pointing at it.
 * Localized name and overview live in [TmdbSeasonTranslation].
 */
@Entity
@Table(name = "tmdb_season")
interface TmdbSeason {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    /** Season number. */
    @Key
    @Column(name = "season_number")
    val seasonNumber: Int

    /** TMDB season identifier, when the response carried it. */
    @Column(name = "tmdb_season_id")
    val tmdbSeasonId: Long?

    /** Episode count. */
    @Column(name = "episode_count")
    val episodeCount: Int

    /** Air date. */
    @Column(name = "air_date")
    val airDate: String?

    /** TMDB poster path. */
    @Column(name = "poster_path")
    val posterPath: String?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
