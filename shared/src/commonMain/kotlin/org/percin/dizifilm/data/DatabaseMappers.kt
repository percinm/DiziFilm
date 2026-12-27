package org.percin.dizifilm.data

import org.percin.dizifilm.database.EpisodeTable
import org.percin.dizifilm.database.MediaItemTable
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType

/** SQLite'ta boolean olmadığı için 0/1 olarak saklanan bayraklar. */
internal fun Boolean.toDbFlag(): Long = if (this) 1L else 0L

internal fun MediaItemTable.toMediaItem() = MediaItem(
    id = id,
    title = title,
    type = MediaType.valueOf(type),
    posterUrl = posterUrl,
    overview = overview,
    isFavorite = isFavorite == 1L,
    isTracking = isTracking == 1L,
    muteNotifications = muteNotifications == 1L,
    rating = rating,
    releaseDate = releaseDate,
    movieWatched = movieWatched == 1L
)

internal fun EpisodeTable.toEpisode() = Episode(
    id = id,
    showId = showId,
    season = season.toInt(),
    number = number.toInt(),
    title = title,
    airDate = airDate,
    isWatched = isWatched == 1L
)
