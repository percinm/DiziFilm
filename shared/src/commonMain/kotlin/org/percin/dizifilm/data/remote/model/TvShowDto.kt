package org.percin.dizifilm.data.remote.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TvSearchResponse(
    @SerialName("page")
    val page: Int? = null,

    @SerialName("results")
    val results: List<TvShowDto> = emptyList(),

    @SerialName("total_pages")
    val totalPages: Int? = null,

    @SerialName("total_results")
    val totalResults: Int? = null
)

@Serializable
data class TvShowDto(
    @SerialName("id")
    val id: Int,

    @SerialName("name")
    val name: String,

    @SerialName("original_name")
    val originalName: String? = null,

    @SerialName("overview")
    val overview: String? = null,

    @SerialName("poster_path")
    val posterPath: String? = null,

    @SerialName("backdrop_path")
    val backdropPath: String? = null,

    @SerialName("first_air_date")
    val firstAirDate: String? = null,

    @SerialName("vote_average")
    val voteAverage: Double? = null,

    @SerialName("vote_count")
    val voteCount: Int? = null,

    @SerialName("popularity")
    val popularity: Double? = null,

    @SerialName("original_language")
    val originalLanguage: String? = null,

    @SerialName("genre_ids")
    val genreIds: List<Int> = emptyList()
) {
    fun getFullPosterUrl(): String? = tmdbImageUrl(posterPath, "w500")
}

@Serializable
data class TvDetailDto(
    @SerialName("id")
    val id: Int,

    @SerialName("name")
    val name: String,

    @SerialName("original_name")
    val originalName: String? = null,

    @SerialName("overview")
    val overview: String? = null,

    @SerialName("poster_path")
    val posterPath: String? = null,

    @SerialName("backdrop_path")
    val backdropPath: String? = null,

    @SerialName("first_air_date")
    val firstAirDate: String? = null,

    @SerialName("vote_average")
    val voteAverage: Double? = null,

    /** "Returning Series", "Ended", "Canceled", "In Production" gibi TMDB durum metni. */
    @SerialName("status")
    val status: String? = null,

    @SerialName("number_of_seasons")
    val numberOfSeasons: Int? = null,

    @SerialName("number_of_episodes")
    val numberOfEpisodes: Int? = null,

    @SerialName("seasons")
    val seasons: List<TvSeasonSummaryDto> = emptyList(),

    @SerialName("alternative_titles")
    val alternativeTitles: TvAlternativeTitlesDto? = null,

    @SerialName("original_language")
    val originalLanguage: String? = null,

    @SerialName("genres")
    val genres: List<GenreDto> = emptyList(),

    @SerialName("keywords")
    val keywords: KeywordsDto? = null
) {
    fun getFullBackdropUrl(): String? = tmdbImageUrl(backdropPath, "w780")
}

@Serializable
data class TvSeasonSummaryDto(
    @SerialName("season_number")
    val seasonNumber: Int,

    @SerialName("episode_count")
    val episodeCount: Int? = null,

    @SerialName("name")
    val name: String? = null
)

@Serializable
data class TvSeasonDetailDto(
    @SerialName("season_number")
    val seasonNumber: Int? = null,

    @SerialName("episodes")
    val episodes: List<TvEpisodeDto> = emptyList()
)

@Serializable
data class TvEpisodeDto(
    @SerialName("id")
    val id: Int,

    @SerialName("season_number")
    val seasonNumber: Int,

    @SerialName("episode_number")
    val episodeNumber: Int,

    @SerialName("name")
    val name: String? = null,

    @SerialName("air_date")
    val airDate: String? = null
)
