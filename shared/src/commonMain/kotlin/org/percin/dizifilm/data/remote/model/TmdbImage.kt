package org.percin.dizifilm.data.remote.model

/** TMDB görsel yolunun tam adresi. [size]: posterde "w185"/"w500", arka planda "w780"/"w1280" gibi. */
internal fun tmdbImageUrl(path: String?, size: String): String? =
    path?.let { "https://image.tmdb.org/t/p/$size$it" }
