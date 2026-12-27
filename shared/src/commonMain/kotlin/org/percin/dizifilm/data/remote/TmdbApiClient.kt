package org.percin.dizifilm.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.percin.dizifilm.data.remote.model.MovieDto
import org.percin.dizifilm.data.remote.model.MovieSearchResponse
import org.percin.dizifilm.data.remote.model.TvDetailDto
import org.percin.dizifilm.data.remote.model.TvSearchResponse
import org.percin.dizifilm.data.remote.model.TvSeasonDetailDto
import org.percin.dizifilm.data.remote.model.TvShowDto

/** Tür ve konuya göre keşif ölçütleri (bkz. [TmdbApiClient.discoverMoviesByTopic]). */
data class DiscoverTopic(
    val genres: String? = null,
    val keywords: String? = null,
    val originalLanguage: String? = null
)

class TmdbApiClient(
    private val client: HttpClient = createDefaultHttpClient()
) {
    companion object {
        private const val BASE_URL = "https://api.themoviedb.org/3"
        const val DEFAULT_LANGUAGE = "tr-TR"

        fun createDefaultHttpClient(): HttpClient {
            return HttpClient {
                install(HttpCache)

                install(ContentNegotiation) {
                    json(Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        prettyPrint = true
                    })
                }

                install(HttpTimeout) {
                    connectTimeoutMillis = 10_000
                    socketTimeoutMillis = 15_000
                    requestTimeoutMillis = 20_000
                }

                HttpResponseValidator {
                    validateResponse { response: HttpResponse ->
                        when (response.status.value) {
                            401 -> throw InvalidApiKeyException()
                            429 -> throw TmdbRateLimitException()
                            in 400..599 -> throw TmdbApiException(response.status.value, "TMDB İstek Hatası: ${response.status.description}")
                        }
                    }
                }
            }
        }
    }

    /**
     * Verilen API key (Read Access Token) geçerliliğini TMDB sunucularında test eder.
     */
    suspend fun validateApiKey(keyToTest: String): Boolean {
        val sanitizedKey = ApiKeyManager.sanitizeApiKey(keyToTest)
        if (sanitizedKey.isBlank()) return false

        return try {
            val response = client.get("$BASE_URL/authentication") {
                bearerAuth(sanitizedKey)
            }
            response.status == HttpStatusCode.OK
        } catch (e: InvalidApiKeyException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    /** Kayıtlı API key ile GET isteği atar; key yoksa [MissingApiKeyException] fırlatır. */
    private suspend inline fun <reified T> fetch(
        path: String,
        language: String,
        page: Int? = null,
        crossinline parameters: HttpRequestBuilder.() -> Unit = {}
    ): T = client.get("$BASE_URL/$path") {
        parameter("language", language)
        parameter("page", page) // null ise eklenmez
        parameters()
        bearerAuth(ApiKeyManager.requireApiKey())
    }.body()

    /**
     * Belirli bir tarih aralığında vizyona girmiş filmleri popülerliğe göre getirir
     * (arama sekmesi ilk açıldığında "güncel" içerik göstermek için).
     *
     * @param releaseDateGte "YYYY-MM-DD": bu tarihte ya da sonra vizyona girenler
     * @param releaseDateLte "YYYY-MM-DD": bu tarihte ya da önce vizyona girenler
     */
    suspend fun discoverMovies(
        releaseDateGte: String,
        releaseDateLte: String,
        language: String = DEFAULT_LANGUAGE,
        page: Int = 1
    ): List<MovieDto> {
        return fetch<MovieSearchResponse>("discover/movie", language, page) {
            parameter("sort_by", "popularity.desc")
            parameter("include_adult", false)
            parameter("include_video", false)
            parameter("primary_release_date.gte", releaseDateGte)
            parameter("primary_release_date.lte", releaseDateLte)
        }.results
    }

    /**
     * Belirli bir tarih aralığında en az bir bölümü yayınlanmış (yani şu sıralar yayında olan)
     * dizileri popülerliğe göre getirir. Dizinin ilk yayın yılına bakılmaz; yeni sezonu gelen
     * eski diziler de listelenir.
     *
     * @param airDateGte "YYYY-MM-DD": bu tarihte ya da sonra bölümü yayınlananlar
     * @param airDateLte "YYYY-MM-DD": bu tarihte ya da önce bölümü yayınlananlar
     */
    suspend fun discoverTvShows(
        airDateGte: String,
        airDateLte: String,
        language: String = DEFAULT_LANGUAGE,
        page: Int = 1
    ): List<TvShowDto> {
        return fetch<TvSearchResponse>("discover/tv", language, page) {
            parameter("sort_by", "popularity.desc")
            parameter("include_adult", false)
            parameter("air_date.gte", airDateGte)
            parameter("air_date.lte", airDateLte)
        }.results
    }

    /**
     * TMDB üzerinde film arama isteği atar.
     * API key kayıtlı değilse [MissingApiKeyException] fırlatır.
     *
     * @param query Aranacak film adı (örn: "Jack Reacher")
     * @param language Yanıt dili (Varsayılan: "tr-TR")
     * @param page Sayfa numarası (Varsayılan: 1)
     */
    suspend fun searchMovies(
        query: String,
        language: String = DEFAULT_LANGUAGE,
        page: Int = 1
    ): List<MovieDto> {
        return fetch<MovieSearchResponse>("search/movie", language, page) { parameter("query", query) }.results
    }

    /**
     * Film detay bilgisini ID ile çeker.
     */
    suspend fun getMovieDetails(
        movieId: Int,
        language: String = DEFAULT_LANGUAGE
    ): MovieDto {
        return fetch("movie/$movieId", language) { parameter("append_to_response", "alternative_titles,keywords") }
    }

    /**
     * TMDB üzerinde dizi arama isteği atar.
     *
     * @param query Aranacak dizi adı (örn: "Breaking Bad")
     * @param language Yanıt dili (Varsayılan: "tr-TR")
     * @param page Sayfa numarası (Varsayılan: 1)
     */
    suspend fun searchTvShows(
        query: String,
        language: String = DEFAULT_LANGUAGE,
        page: Int = 1
    ): List<TvShowDto> {
        return fetch<TvSearchResponse>("search/tv", language, page) { parameter("query", query) }.results
    }

    /**
     * Dizi detay bilgisini (sezon listesi dahil) ID ile çeker.
     */
    suspend fun getTvDetails(
        tvId: Int,
        language: String = DEFAULT_LANGUAGE
    ): TvDetailDto {
        return fetch("tv/$tvId", language) { parameter("append_to_response", "alternative_titles,keywords") }
    }

    /**
     * Belirli bir sezonun bölüm listesini çeker.
     */
    suspend fun getSeasonEpisodes(
        tvId: Int,
        seasonNumber: Int,
        language: String = DEFAULT_LANGUAGE
    ): TvSeasonDetailDto {
        return fetch("tv/$tvId/season/$seasonNumber", language)
    }

    /**
     * TMDB'nin bu filme benzer/önerdiği filmleri getirir (detay ekranında "Benzer İçerikler").
     */
    suspend fun getSimilarMovies(
        movieId: Int,
        language: String = DEFAULT_LANGUAGE,
        page: Int = 1
    ): List<MovieDto> {
        return fetch<MovieSearchResponse>("movie/$movieId/recommendations", language, page).results
    }

    /**
     * TMDB'nin bu diziye benzer/önerdiği dizileri getirir (detay ekranında "Benzer İçerikler").
     */
    suspend fun getSimilarTvShows(
        tvId: Int,
        language: String = DEFAULT_LANGUAGE,
        page: Int = 1
    ): List<TvShowDto> {
        return fetch<TvSearchResponse>("tv/$tvId/recommendations", language, page).results
    }

    /**
     * Tür/konu ölçütlerine uyan filmleri popülerliğe göre getirir. Değerler TMDB numaralarıdır;
     * "|" ile ayrılanlardan herhangi biri, "," ile ayrılanların hepsi aranır. null ölçüt uygulanmaz.
     */
    suspend fun discoverMoviesByTopic(topic: DiscoverTopic, language: String = DEFAULT_LANGUAGE): List<MovieDto> =
        fetch<MovieSearchResponse>("discover/movie", language) { topicParameters(topic) }.results

    /** [discoverMoviesByTopic] ile aynı, diziler için. */
    suspend fun discoverTvShowsByTopic(topic: DiscoverTopic, language: String = DEFAULT_LANGUAGE): List<TvShowDto> =
        fetch<TvSearchResponse>("discover/tv", language) { topicParameters(topic) }.results

    private fun HttpRequestBuilder.topicParameters(topic: DiscoverTopic) {
        parameter("sort_by", "popularity.desc")
        parameter("include_adult", false)
        parameter("vote_count.gte", 20) // kimsenin izlemediği alakasız kayıtları ele
        parameter("with_genres", topic.genres)
        parameter("with_keywords", topic.keywords)
        parameter("with_original_language", topic.originalLanguage)
    }
}
