package com.github.korurg.database.entity.tmdb

import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * One title as TMDB describes it, independent of the application's [Title].
 *
 * The row is the root of the TMDB domain: localized text lives in
 * [TmdbTitleTranslation], genres, seasons, episodes and credits hang off it through
 * their own tables. It is deduplicated by the pair ([tmdbId], [mediaType]): TMDB
 * numbers films and series in one sequence, so the same numeric id can be two titles.
 */
@Entity
@Table(name = "tmdb_title")
interface TmdbTitle {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB identifier. */
    @Key
    @Column(name = "tmdb_id")
    val tmdbId: Long

    /** Media type. */
    @Key
    @Column(name = "media_type")
    val mediaType: MediaType

    /** Original language code. */
    @Column(name = "original_language")
    val originalLanguage: String?

    /** TMDB poster path. */
    @Column(name = "poster_path")
    val posterPath: String?

    /** TMDB backdrop path. */
    @Column(name = "backdrop_path")
    val backdropPath: String?

    /** Movie release date. */
    @Column(name = "release_date")
    val releaseDate: String?

    /** Series first air date. */
    @Column(name = "first_air_date")
    val firstAirDate: String?

    /** Series last air date. */
    @Column(name = "last_air_date")
    val lastAirDate: String?

    /** Production status. */
    val status: String?

    /** Movie runtime in minutes. */
    @Column(name = "runtime_minutes")
    val runtimeMinutes: Int?

    /** Typical series episode runtime in minutes. */
    @Column(name = "episode_run_time_minutes")
    val episodeRunTimeMinutes: Int?

    /** Number of seasons. */
    @Column(name = "number_of_seasons")
    val numberOfSeasons: Int?

    /** Number of episodes. */
    @Column(name = "number_of_episodes")
    val numberOfEpisodes: Int?

    /** Homepage. */
    val homepage: String?

    /** IMDb identifier. */
    @Column(name = "imdb_id")
    val imdbId: String?

    /** TVDB identifier. */
    @Column(name = "tvdb_id")
    val tvdbId: Long?

    /** Budget. */
    val budget: Long?

    /** Revenue. */
    val revenue: Long?

    /** Average vote. */
    @Column(name = "vote_average")
    val voteAverage: Double?

    /** Number of votes. */
    @Column(name = "vote_count")
    val voteCount: Int?

    /** Popularity score. */
    val popularity: Double?

    /** Adult flag. */
    val adult: Boolean?

    /** When full details were last fetched, or `null` for a summary-only row. */
    @Column(name = "details_fetched_at")
    val detailsFetchedAt: Long?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
