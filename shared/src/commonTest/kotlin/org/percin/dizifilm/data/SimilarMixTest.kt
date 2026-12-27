package org.percin.dizifilm.data

import kotlinx.serialization.json.Json
import org.percin.dizifilm.data.remote.counterpartGenres
import org.percin.dizifilm.data.remote.interleave
import org.percin.dizifilm.data.remote.model.MovieDto
import org.percin.dizifilm.data.remote.model.TvDetailDto
import org.percin.dizifilm.domain.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals

class SimilarMixTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun interleavesAndKeepsRemainder() {
        assertEquals(listOf(1, 10, 2, 20, 3), interleave(listOf(1, 2, 3), listOf(10, 20)))
        assertEquals(listOf(10), interleave(emptyList(), listOf(10)))
    }

    @Test
    fun mapsGenresToOtherType() {
        assertEquals(listOf(10759, 10765, 18), counterpartGenres(listOf(28, 12, 878, 18, 10402), MediaType.MOVIE))
        assertEquals(listOf(878, 14, 35), counterpartGenres(listOf(10765, 35, 10767), MediaType.TV_SHOW))
    }

    @Test
    fun readsKeywordsOfBothTypes() {
        val movie = json.decodeFromString<MovieDto>(
            """{"id":1,"title":"F","genres":[{"id":28,"name":"x"}],"keywords":{"keywords":[{"id":7,"name":"y"}]}}"""
        )
        val show = json.decodeFromString<TvDetailDto>("""{"id":1,"name":"D","keywords":{"results":[{"id":8,"name":"y"}]}}""")
        assertEquals(listOf(28), movie.genres.map { it.id })
        assertEquals(listOf(7), movie.keywords?.ids)
        assertEquals(listOf(8), show.keywords?.ids)
    }
}
