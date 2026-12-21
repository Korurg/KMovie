package com.github.korurg.database.entity.application

import com.github.korurg.database.entity.tmdb.TmdbEpisode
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
 * An abstract episode: season and number identify it, nothing else does.
 *
 * The row exists as soon as the episode is known, from either side. TMDB fills the
 * name, the air date and the runtime through [TmdbEpisode]; a torrent file fills
 * [EpisodeFile]. Keeping the two apart is what lets
 * a release-born series list its episodes before any metadata is fetched, and lets a
 * re-parse of file names re-point a file without losing what was watched.
 *
 * [episodeNumber] is null for a season pack: a single file that holds the whole
 * season, or a TMDB season reported without an episode list. [episodeEndNumber]
 * covers a file that holds a range, such as `S02E01-E02.mkv`.
 */
@Entity
@Table(name = "episode")
interface Episode {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val title: Title

    /** Season number. */
    @Key
    @Column(name = "season_number")
    val seasonNumber: Int

    @Key
    @Column(name = "episode_number")
    val episodeNumber: Int?

    @Key
    @Column(name = "episode_end_number")
    val episodeEndNumber: Int?

    /** Linked TMDB episode, or `null` for a release-born episode TMDB has not matched. */
    @ManyToOne
    @JoinColumn(name = "tmdb_episode_id")
    val tmdbEpisode: TmdbEpisode?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
