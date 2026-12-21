package com.github.korurg.database.entity.application

import com.github.korurg.database.entity.tmdb.TmdbTitle
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/**
 * An abstract title: a film or a series, not bound to TMDB and not bound to a torrent.
 *
 * Everything that identifies a film lives here or in the linked TMDB title; a release
 * is one way to watch it, never its definition. That is what lets the card open for a
 * Jackett result with no TMDB key configured at all.
 *
 * [nameKey] is the merge key for a title that has no TMDB title yet: a normalized
 * name plus the year. A release-born title later gains a TMDB title id in [tmdbTitle]
 * instead of being replaced, so its links and progress survive.
 */
@Entity
@Table(name = "title")
interface Title {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Media type. */
    @Column(name = "media_type")
    val mediaType: MediaType

    /** Origin. */
    val origin: TitleOrigin

    @Column(name = "name_key")
    val nameKey: String?

    /** Linked TMDB title, or `null` for a release-born title TMDB has not matched. */
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle?

    /** Name parsed from a release, shown while no TMDB translation is stored. */
    @Column(name = "fallback_name")
    val fallbackName: String?

    /** Release year used while the title is unmatched or has no TMDB date. */
    @Column(name = "release_year")
    val releaseYear: Int?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
