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
 * One spelling of a studio's name.
 *
 * Aliases are learned from wherever the name was seen: the tracker's `voices`,
 * a probe track title or a VLC stream description. Matching is done on
 * [normalizedKey], so case and punctuation never fork the same studio.
 */
@Entity
@Table(name = "studio_alias")
interface StudioAlias {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Studio. */
    @Key
    @ManyToOne
    @JoinColumn(name = "studio_id")
    val studio: AudioStudio

    /** The alias exactly as it was seen. */
    @Column(name = "alias")
    val alias: String

    /** The match key: normalized form of [alias]. */
    @Key
    @Column(name = "normalized_key")
    val normalizedKey: String
}
