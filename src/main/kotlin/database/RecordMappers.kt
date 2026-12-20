package com.github.korurg.database

import com.github.korurg.database.domain.AudioStudioRecord
import com.github.korurg.database.domain.EpisodeFileRecord
import com.github.korurg.database.domain.EpisodeRecord
import com.github.korurg.database.domain.EpisodeTextRecord
import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.StudioAliasRecord
import com.github.korurg.database.domain.TitleAudioPreferenceRecord
import com.github.korurg.database.domain.TitleReleaseLinkRecord
import com.github.korurg.database.domain.TorrentRecord
import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.database.entity.AudioStudio
import com.github.korurg.database.entity.Episode
import com.github.korurg.database.entity.EpisodeFile
import com.github.korurg.database.entity.EpisodeText
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.StudioAlias
import com.github.korurg.database.entity.TitleAudioPreference
import com.github.korurg.database.entity.TitleReleaseLink
import com.github.korurg.database.entity.TorrServerTorrent
import com.github.korurg.database.entity.WatchProgress

/**
 * Entity-to-record mappers for the remaining library tables.
 *
 * Every public repository method hands out a record, so an entity (and its generated
 * drafts) never leaves `database`, and a schema change does not ripple into features.
 */
internal fun WatchProgress.toRecord(): WatchProgressRecord = WatchProgressRecord(
    torrentHash = torrentHash,
    filePath = filePath,
    fileIndex = fileIndex,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    finished = finished,
    watchCount = watchCount,
    firstWatchedAt = firstWatchedAt,
    lastWatchedAt = lastWatchedAt,
    episodeId = episodeId,
    audioStudioId = audioStudioId,
    audioTrackIndex = audioTrackIndex,
)

internal fun Episode.toRecord(): EpisodeRecord = EpisodeRecord(
    id = id,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    episodeEndNumber = episodeEndNumber,
)

internal fun EpisodeFile.toRecord(): EpisodeFileRecord = EpisodeFileRecord(
    torrentHash = torrentHash,
    filePath = filePath,
    fileIndex = fileIndex,
    episodeId = episode.id,
    resolverVersion = resolverVersion,
)

internal fun AudioStudio.toRecord(): AudioStudioRecord = AudioStudioRecord(
    id = id,
    canonicalName = canonicalName,
    rating = rating,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun StudioAlias.toRecord(): StudioAliasRecord = StudioAliasRecord(
    studioId = studio.id,
    alias = alias,
    normalizedKey = normalizedKey,
)

internal fun TitleAudioPreference.toRecord(): TitleAudioPreferenceRecord = TitleAudioPreferenceRecord(
    id = id,
    titleId = title.id,
    studioId = studio.id,
    updatedAt = updatedAt,
)

internal fun TitleReleaseLink.toRecord(): TitleReleaseLinkRecord = TitleReleaseLinkRecord(
    id = id,
    titleId = title.id,
    releaseId = jackettRelease.id,
    createdAt = createdAt,
)

/** One language's name and air date of an episode. */
internal fun EpisodeText.toEpisodeTextRecord(): EpisodeTextRecord = EpisodeTextRecord(
    name = name,
    overview = overview,
    airDate = airDate,
    runtimeMinutes = runtimeMinutes,
    stillPath = stillPath,
)

internal fun JackettRelease.toRecord(): ReleaseRecord = ReleaseRecord(
    id = id,
    releaseKey = releaseKey,
    title = title,
    tracker = tracker,
    category = category,
    sizeBytes = sizeBytes,
    quality = quality,
    seeders = seeders,
    peers = peers,
    publishedAt = publishedAt,
    releaseLink = releaseLink,
    createdAt = createdAt,
)

internal fun TorrServerTorrent.toRecord(): TorrentRecord = TorrentRecord(
    id = id,
    hash = hash,
    title = title,
    category = category,
    sizeBytes = sizeBytes,
    poster = poster,
    addedAt = addedAt,
    createdAt = createdAt,
)
