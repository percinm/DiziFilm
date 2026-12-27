package org.percin.dizifilm.data.remote

import org.percin.dizifilm.domain.MediaType

// TMDB film ve dizilerde farklı tür numaraları kullanır (ör. filmde "Aksiyon" 28, dizide
// "Aksiyon & Macera" 10759). Listede olmayan türlerin (ör. müzik, talk show) karşılığı yoktur.
private val sharedGenres = setOf(16, 18, 35, 37, 80, 99, 9648, 10751)

private val movieToTvGenres = mapOf(
    28 to listOf(10759), // aksiyon
    12 to listOf(10759), // macera
    14 to listOf(10765), // fantastik
    878 to listOf(10765), // bilim kurgu
    10752 to listOf(10768), // savaş
    27 to listOf(9648), // korku -> gizem
    53 to listOf(9648), // gerilim -> gizem
    36 to listOf(18), // tarih -> dram
    10749 to listOf(18) // romantik -> dram
)

private val tvToMovieGenres = mapOf(
    10759 to listOf(28, 12), // aksiyon & macera
    10765 to listOf(878, 14), // bilim kurgu & fantastik
    10768 to listOf(10752), // savaş & politika
    10762 to listOf(10751), // çocuk -> aile
    10766 to listOf(18) // pembe dizi -> dram
)

/** [from] türündeki içeriğin tür numaralarının DİĞER içerik türündeki karşılıkları (önemli olan önce). */
internal fun counterpartGenres(genreIds: List<Int>, from: MediaType): List<Int> {
    val mapping = if (from == MediaType.MOVIE) movieToTvGenres else tvToMovieGenres
    return genreIds.flatMap { id -> mapping[id] ?: listOf(id).filter { it in sharedGenres } }.distinct()
}

/** İki listeyi sırayla (biri ondan, biri bundan) birleştirir; biri biterse diğerinin kalanı sona eklenir. */
internal fun <T> interleave(first: List<T>, second: List<T>): List<T> = buildList {
    for (i in 0 until maxOf(first.size, second.size)) {
        first.getOrNull(i)?.let { add(it) }
        second.getOrNull(i)?.let { add(it) }
    }
}
