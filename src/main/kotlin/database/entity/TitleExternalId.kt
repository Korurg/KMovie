package com.github.korurg.database.entity

import com.github.korurg.shared.media.MediaType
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
 * Where a [Title] is known, as its own row: TMDB today, IMDb or a local file later.
 *
 * One title may carry several ids, and a Jackett-born title gains its TMDB id when
 * the two are matched. The id is unique per source *and* media type: TMDB numbers a
 * film and a series in the same sequence, so movie `693134` and series `693134` are
 * different titles and both must be storable.
 */
@Entity
@Table(name = "title_external_id")
interface TitleExternalId {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val title: Title

    /** Source. */
    @Key
    val source: String

    /** Media type. */
    @Key
    @Column(name = "media_type")
    val mediaType: MediaType

    /** Kept as text: TMDB ids are numbers, IMDb ids are not. */
    @Column(name = "external_id")
    val externalId: String

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long
}
