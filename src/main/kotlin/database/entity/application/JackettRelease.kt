package com.github.korurg.database.entity.application

import com.github.korurg.shared.video.VideoQuality
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * A release as Jackett returned it.
 *
 * [releaseKey] is the deduplication key: the magnet or the .torrent link of the
 * result. Jackett's `guid` is not stable across indexers and is not always present,
 * so the link is used instead. It is marked `@Key` so Jimmer upserts by content
 * instead of demanding an id: a new release must get a generated id, and the key
 * must not be written into the row with id 0.
 */
@Entity
@Table(name = "jackett_release")
interface JackettRelease {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    val releaseKey: String

    /** Title. */
    val title: String

    /** Tracker. */
    val tracker: String?

    /** Category. */
    val category: String?

    /** Size bytes. */
    val sizeBytes: Long?

    /** Quality. */
    val quality: VideoQuality?

    /** Seeders. */
    val seeders: Int?

    /** Peers. */
    val peers: Int?

    /** Publication date as reported by the tracker, kept as text: formats differ. */
    val publishedAt: String?

    /** Magnet or .torrent URL the release was added from. */
    val releaseLink: String?

    /** Created at. */
    val createdAt: Long
}
