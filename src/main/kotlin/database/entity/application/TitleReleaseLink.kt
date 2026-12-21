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
 * Links a [Title] to a Jackett release found while looking for it.
 *
 * The relation is content-keyed: one title has many releases (every quality and
 * voice-over anyone offers), and one release belongs to at most one title, which the
 * unique index on [jackettRelease] enforces. Both sides are real associations, so the
 * home screen can fetch a release's title without joining ids by hand.
 *
 * The link is written when the user presses Watch on a release of a title, so a later
 * visit offers the same releases without searching Jackett again.
 */
@Entity
@Table(name = "title_release")
interface TitleReleaseLink {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val title: Title

    @Key
    @ManyToOne
    @JoinColumn(name = "jackett_release_id")
    val jackettRelease: JackettRelease

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long
}
