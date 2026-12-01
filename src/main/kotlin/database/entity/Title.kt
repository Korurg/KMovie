package com.github.korurg.database.entity

import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Table

/**
 * How a title came into the library.
 *
 * It is not a checkbox on the title but its honest history: [TMDB] means the user
 * picked it from a TMDB suggestion, [RELEASE] means it was built from a Jackett
 * release before any metadata existed. Both are first-class: a title from a release
 * is shown without posters and overview until, and if, TMDB answers for it.
 */
enum class TitleOrigin {
    TMDB,
    RELEASE,
}

/**
 * An abstract title: a film or a series, not bound to TMDB and not bound to a torrent.
 *
 * Everything that identifies a film lives here or in [TitleTranslation] and
 * [TitleExternalId]; a release is one way to watch it, never its definition. That is
 * what lets the card open for a Jackett result with no TMDB key configured at all.
 *
 * [nameKey] is the merge key for a title that has no external id yet: a normalized
 * name plus the year. A release-born title later gains a TMDB id in
 * [TitleExternalId] instead of being replaced, so its links and progress survive.
 */
@Entity
@Table(name = "title")
interface Title {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Column(name = "media_type")
    val mediaType: MediaType

    val origin: TitleOrigin

    @Column(name = "name_key")
    val nameKey: String?

    @Column(name = "release_year")
    val releaseYear: Int?

    @Column(name = "poster_path")
    val posterPath: String?

    @Column(name = "backdrop_path")
    val backdropPath: String?

    @Column(name = "vote_average")
    val voteAverage: Double?

    @Column(name = "created_at")
    val createdAt: Long

    @Column(name = "updated_at")
    val updatedAt: Long
}
