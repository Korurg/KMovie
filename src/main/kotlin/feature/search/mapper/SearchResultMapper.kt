package com.github.korurg.feature.search.mapper

import com.github.korurg.feature.jackett.domain.MediaTrack
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.search.domain.SearchMediaTrack
import com.github.korurg.feature.search.domain.SearchRelease

/** Maps one Jackett result into the search feature model. */
fun SearchResult.toSearchRelease(): SearchRelease = SearchRelease(
    title = title,
    size = size,
    quality = quality,
    categories = categories,
    audio = audio,
    seasons = seasons,
    seeders = seeders,
    peers = peers,
    episodeCount = episodeCount,
    avgEpisodeSeconds = avgEpisodeSeconds,
    totalSeconds = totalSeconds,
    link = link,
    magnetUri = magnetUri,
    tracker = tracker,
    publishDate = publishDate,
    sizeName = sizeName,
    originalName = originalName,
    releaseYear = releaseYear,
    videoCodec = videoCodec,
    resolution = resolution,
    videoTracks = videoTracks.map { it.toDomain() },
    audioTracks = audioTracks.map { it.toDomain() },
)

/** Maps the search feature's release model back to the Jackett integration type. */
fun SearchRelease.toJackettResult(): SearchResult = SearchResult(
    title = title,
    size = size,
    quality = quality,
    categories = categories,
    audio = audio,
    seasons = seasons,
    seeders = seeders,
    peers = peers,
    episodeCount = episodeCount,
    avgEpisodeSeconds = avgEpisodeSeconds,
    totalSeconds = totalSeconds,
    link = link,
    magnetUri = magnetUri,
    tracker = tracker,
    publishDate = publishDate,
    sizeName = sizeName,
    originalName = originalName,
    releaseYear = releaseYear,
    videoCodec = videoCodec,
    resolution = resolution,
    videoTracks = videoTracks.map { it.toJackett() },
    audioTracks = audioTracks.map { it.toJackett() },
)

private fun MediaTrack.toDomain(): SearchMediaTrack = SearchMediaTrack(
    kind = kind,
    codec = codec,
    language = language,
    title = title,
    width = width,
    height = height,
    channels = channels,
    durationSeconds = durationSeconds,
)

private fun SearchMediaTrack.toJackett(): MediaTrack = MediaTrack(
    kind = kind,
    codec = codec,
    language = language,
    title = title,
    width = width,
    height = height,
    channels = channels,
    durationSeconds = durationSeconds,
)
