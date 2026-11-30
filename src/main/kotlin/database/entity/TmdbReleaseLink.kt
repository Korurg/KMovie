package com.github.korurg.database.entity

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
 * Links a TMDB title to a Jackett release found while looking for it.
 *
 * The relation is content-keyed: one title has many releases (every quality and
 * voice-over anyone offers), and one release belongs to at most one title, which the
 * unique index on [jackettRelease] enforces. Both sides are real associations, so the
 * home screen can fetch a release's title without joining ids by hand.
 *
 * The link is written when the user presses Watch on a release of a TMDB title, so a
 * later visit to the title offers the same releases without searching Jackett again.
 */
@Entity
@Table(name = "tmdb_release")
interface TmdbReleaseLink {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    @Key
    @ManyToOne
    @JoinColumn(name = "jackett_release_id")
    val jackettRelease: JackettRelease

    @Column(name = "created_at")
    val createdAt: Long
}
