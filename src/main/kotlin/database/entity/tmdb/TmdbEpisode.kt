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
 * One episode of a TMDB season.
 *
 * Language-independent fields live here; the localized name and overview are stored
 * in [TmdbEpisodeTranslation]. The business key is the season together with the
 * episode number.
 */
@Entity
@Table(name = "tmdb_episode")
interface TmdbEpisode {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Season. */
    @Key
    @ManyToOne
    @JoinColumn(name = "season_id")
    val season: TmdbSeason

    /** Episode number. */
    @Key
    @Column(name = "episode_number")
    val episodeNumber: Int

    /** TMDB episode identifier, when the response carried it. */
    @Column(name = "tmdb_episode_id")
    val tmdbEpisodeId: Long?

    /** Air date. */
    @Column(name = "air_date")
    val airDate: String?

    /** Runtime minutes. */
    @Column(name = "runtime_minutes")
    val runtimeMinutes: Int?

    /** TMDB still path. */
    @Column(name = "still_path")
    val stillPath: String?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
