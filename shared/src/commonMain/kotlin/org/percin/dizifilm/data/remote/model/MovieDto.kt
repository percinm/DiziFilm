package org.percin.dizifilm.data.remote.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MovieSearchResponse(
    @SerialName("page")
    val page: Int? = null,
    
    @SerialName("results")
    val results: List<MovieDto> = emptyList(),
    
    @SerialName("total_pages")
    val totalPages: Int? = null,
    
    @SerialName("total_results")
    val totalResults: Int? = null
)

@Serializable
data class MovieDto(
    @SerialName("id")
    val id: Int,
    
    @SerialName("title")
    val title: String,
    
    @SerialName("original_title")
    val originalTitle: String? = null,
    
    @SerialName("overview")
    val overview: String? = null,
    
    @SerialName("poster_path")
    val posterPath: String? = null,
    
    @SerialName("backdrop_path")
    val backdropPath: String? = null,
    
    @SerialName("release_date")
    val releaseDate: String? = null,
    
    @SerialName("genre_ids")
    val genreIds: List<Int> = emptyList(),
    
    @SerialName("original_language")
    val originalLanguage: String? = null,
    
    @SerialName("popularity")
    val popularity: Double? = null,
    
    @SerialName("vote_average")
    val voteAverage: Double? = null,
    
    @SerialName("vote_count")
    val voteCount: Int? = null,
    
    @SerialName("adult")
    val adult: Boolean? = false,
    
    @SerialName("video")
    val video: Boolean? = false,

    @SerialName("alternative_titles")
    val alternativeTitles: MovieAlternativeTitlesDto? = null,

    /** Yalnızca detay yanıtında gelir (listelerde [genreIds] vardır). */
    @SerialName("genres")
    val genres: List<GenreDto> = emptyList(),

    @SerialName("keywords")
    val keywords: KeywordsDto? = null
) {
    fun getFullPosterUrl(): String? = tmdbImageUrl(posterPath, "w500")

    fun getFullBackdropUrl(): String? = tmdbImageUrl(backdropPath, "w780")
}

@Serializable
data class GenreDto(
    @SerialName("id")
    val id: Int
)

/** "keywords" append_to_response sarmalayıcısı: filmde "keywords", dizide "results" anahtarıyla gelir. */
@Serializable
data class KeywordsDto(
    @SerialName("keywords")
    val movieKeywords: List<KeywordDto> = emptyList(),

    @SerialName("results")
    val tvKeywords: List<KeywordDto> = emptyList()
) {
    val ids: List<Int> get() = (movieKeywords + tvKeywords).map { it.id }
}

@Serializable
data class KeywordDto(
    @SerialName("id")
    val id: Int
)

/** TMDB filmler için "alternative_titles" append_to_response sarmalayıcısı — anahtar adı "titles". */
@Serializable
data class MovieAlternativeTitlesDto(
    @SerialName("titles")
    val titles: List<AlternativeTitleDto> = emptyList()
)

/** TMDB diziler için "alternative_titles" append_to_response sarmalayıcısı — anahtar adı "results" (filmden farklı, TMDB API'nin kendi tutarsızlığı). */
@Serializable
data class TvAlternativeTitlesDto(
    @SerialName("results")
    val results: List<AlternativeTitleDto> = emptyList()
)

/** Film ve dizide aynı şekilde kullanılan tek bir alternatif başlık kaydı. */
@Serializable
data class AlternativeTitleDto(
    @SerialName("iso_3166_1")
    val country: String? = null,

    @SerialName("title")
    val title: String? = null,

    @SerialName("type")
    val type: String? = null
)
