package com.github.korurg.database.mapper

import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.database.domain.application.EpisodeFileRecord
import com.github.korurg.database.domain.application.EpisodeRecord
import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.StudioAliasRecord
import com.github.korurg.database.domain.application.TitleAudioPreferenceRecord
import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleReleaseLinkRecord
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.domain.application.TorrentRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.database.entity.application.AudioStudio
import com.github.korurg.database.entity.application.Episode
import com.github.korurg.database.entity.application.EpisodeFile
import com.github.korurg.database.entity.application.JackettRelease
import com.github.korurg.database.entity.application.StudioAlias
import com.github.korurg.database.entity.application.TitleAudioPreference
import com.github.korurg.database.entity.application.TitleReleaseLink
import com.github.korurg.database.entity.application.TitleStatusEntity
import com.github.korurg.database.entity.application.TorrServerTorrent
import com.github.korurg.database.entity.application.WatchProgress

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

internal fun TitleStatusEntity.toRecord(): TitleStatusRecord = TitleStatusRecord(
    titleId = titleId,
    status = status,
    favorite = favorite,
    updatedAt = updatedAt,
)

internal fun Episode.toTitleEpisodeRecord(): TitleEpisodeRecord = TitleEpisodeRecord(
    titleId = title.id,
    id = id,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    episodeEndNumber = episodeEndNumber,
)

internal fun TitleReleaseLink.toRecord(): TitleReleaseLinkRecord = TitleReleaseLinkRecord(
    id = id,
    titleId = title.id,
    releaseId = jackettRelease.id,
    createdAt = createdAt,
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
