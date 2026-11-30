package com.github.korurg.database.entity

import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.OneToMany
import org.babyfish.jimmer.sql.Table

/**
 * A TMDB title the user opened and pressed Watch on.
 *
 * Rows appear only on Watch, not on browsing: the table is the user's own library of
 * titles they actually picked, and it is what the home screen's "continue watching"
 * block joins against when the poster is available.
 *
 * The localized name and description live in [TmdbTitleTranslation], one row per
 * language: the app language changes while the library stays, and a title should not
 * be stored again just because the user switched it.
 *
 * [tmdbId] alone is not unique: movie `693134` and series `693134` are different
 * titles, so the business key is `media_type` + `tmdb_id`.
 */
@Entity
@Table(name = "tmdb_title")
interface TmdbTitle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    @Column(name = "media_type")
    val mediaType: MediaType

    @Key
    @Column(name = "tmdb_id")
    val tmdbId: Long

    @Column(name = "poster_path")
    val posterPath: String?

    @Column(name = "backdrop_path")
    val backdropPath: String?

    @Column(name = "release_year")
    val releaseYear: Int?

    @Column(name = "vote_average")
    val voteAverage: Double?

    @Column(name = "created_at")
    val createdAt: Long

    @Column(name = "updated_at")
    val updatedAt: Long

    @OneToMany(mappedBy = "tmdbTitle")
    val translations: List<TmdbTitleTranslation>
}
