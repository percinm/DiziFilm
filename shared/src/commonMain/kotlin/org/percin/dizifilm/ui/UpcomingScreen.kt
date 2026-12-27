package org.percin.dizifilm.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.percin.dizifilm.data.todayIsoDate
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType
import org.percin.dizifilm.util.currentWeek
import org.percin.dizifilm.util.formatDayHeader
import org.percin.dizifilm.util.formatDisplayDate
import org.percin.dizifilm.util.formatRelativeDate
import org.percin.dizifilm.util.hasAired

/** Bir dizinin, izlenmemiş "aktif sezonu" ile olan ilişkisine göre 3 durumdan biri. */
private enum class ShowFilter(val label: String) {
    BINGE_READY("Maratona Hazır"),
    CONTINUING("Devam Ediyor"),
    NOT_STARTED("Başlanmamış")
}


/**
 * Bir dizinin kategorisini belirler:
 * - "Aktif sezon" = sıradaki (henüz izlenmemiş) bölümün ait olduğu sezon.
 * - Aktif sezonda izlenmiş bölüm varsa (yarıda kalmışsan) -> her zaman DEVAM EDİYOR,
 *   sezonun son bölümü yayınlanmış olsa bile (sadece diziyi bitiriyorsun, maraton değil).
 * - Aktif sezona hiç dokunulmamışsa: sezonun tüm bölümleri zaten yayınlanmışsa MARATONA HAZIR,
 *   değilse (sezon hâlâ devam ediyor) BAŞLANMAMIŞ.
 * Bölümleri tamamen izlenmiş diziler ve henüz bölüm verisi yüklenmemiş diziler bu ekranda
 * gösterilmez (null / varsayılan BAŞLANMAMIŞ).
 */
private fun categorize(episodes: List<Episode>, today: String): ShowFilter? {
    if (episodes.isEmpty()) return ShowFilter.NOT_STARTED
    val nextUnwatched = episodes.firstOrNull { !it.isWatched } ?: return null
    val activeSeasonEpisodes = episodes.filter { it.season == nextUnwatched.season }
    val startedActiveSeason = activeSeasonEpisodes.any { it.isWatched }
    return when {
        startedActiveSeason -> ShowFilter.CONTINUING
        activeSeasonEpisodes.all { hasAired(it.airDate, today) } -> ShowFilter.BINGE_READY
        else -> ShowFilter.NOT_STARTED
    }
}

@Composable
fun UpcomingScreen(
    viewModel: MainViewModel,
    onMediaClick: (MediaItem) -> Unit
) {
    val trackedMedia by viewModel.trackedMedia.collectAsState()
    val episodesMap by viewModel.episodesCache.collectAsState()
    val weeklyMovieSuggestions by viewModel.weeklyMovieSuggestions.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    val trackedShows = remember(trackedMedia) {
        trackedMedia.filter { it.type == MediaType.TV_SHOW }
    }

    val categorizedShows = remember(trackedShows, episodesMap) {
        val today = todayIsoDate()
        trackedShows.mapNotNull { show ->
            val category = categorize(episodesMap[show.id].orEmpty(), today)
            category?.let { show to it }
        }
    }

    val thisWeekEpisodes = remember(trackedShows, episodesMap) {
        val week = currentWeek()
        trackedShows.flatMap { show ->
            episodesMap[show.id].orEmpty()
                .filter { it.airDate in week }
                .map { show to it }
        }.sortedBy { it.second.airDate }
    }

    val pagerState = rememberPagerState(pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        SecondaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = DarkSurfaceColor,
            contentColor = DarkPrimaryColor
        ) {
            Tab(
                selected = pagerState.currentPage == 0,
                onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                text = { Text("Bölümlerim (${categorizedShows.size})", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = pagerState.currentPage == 1,
                onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                text = {
                    Text(
                        "Bu Hafta (${thisWeekEpisodes.size + weeklyMovieSuggestions.size})",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            // Aşağı çekince TMDB'den yeni bölüm/tarih kontrolü (Takip Ettiklerim ekranındakiyle aynı yenileme).
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.manualRefresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                if (page == 0) {
                    MyShowsTab(
                        categorizedShows = categorizedShows,
                        episodesMap = episodesMap,
                        viewModel = viewModel,
                        onMediaClick = onMediaClick
                    )
                } else {
                    ThisWeekTab(
                        thisWeekEpisodes = thisWeekEpisodes,
                        weeklyMovieSuggestions = weeklyMovieSuggestions,
                        viewModel = viewModel,
                        onMediaClick = onMediaClick
                    )
                }
            }
        }
    }
}

@Composable
private fun MyShowsTab(
    categorizedShows: List<Pair<MediaItem, ShowFilter>>,
    episodesMap: Map<Long, List<Episode>>,
    viewModel: MainViewModel,
    onMediaClick: (MediaItem) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<ShowFilter?>(null) } // null = Tümü

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("Tümü (${categorizedShows.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = DarkPrimaryColor,
                    selectedLabelColor = Color.White
                )
            )
            ShowFilter.values().forEach { filter ->
                val count = categorizedShows.count { it.second == filter }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text("${filter.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DarkPrimaryColor,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val displayShows = remember(selectedFilter, categorizedShows) {
            categorizedShows.filter { selectedFilter == null || it.second == selectedFilter }
        }

        if (displayShows.isEmpty()) {
            RefreshableEmptyState(
                icon = Icons.Default.PlayArrow,
                title = when (selectedFilter) {
                    null -> "Takip ettiğiniz bir dizi yok"
                    ShowFilter.BINGE_READY -> "Maratona hazır bir diziniz yok"
                    ShowFilter.CONTINUING -> "Devam eden bir diziniz yok"
                    ShowFilter.NOT_STARTED -> "Başlanmamış bir diziniz yok"
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            Box(modifier = Modifier.weight(1f)) {
                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayShows, key = { it.first.id }) { (show, category) ->
                        val episodes = episodesMap[show.id].orEmpty()
                        val watchedCount = episodes.count { it.isWatched }

                        ShowProgressCard(
                            show = show,
                            episodes = episodes,
                            watchedCount = watchedCount,
                            category = category,
                            onClick = { onMediaClick(show) },
                            onMarkWatched = { episodeId -> viewModel.setEpisodeWatched(show, episodeId, true) }
                        )
                    }
                }
                PlatformVerticalScrollbar(
                    listState = listState,
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp, horizontal = 1.dp)
                )
            }
        }
    }
}

/**
 * Boş durum ekranı. Aşağı çekerek yenilemenin boş ekranda da çalışması için, içerik (boş)
 * kaydırılabilir bir listenin tek öğesi olarak gösterilir.
 */
@Composable
private fun RefreshableEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            EmptyState(
                icon = icon,
                title = title,
                subtitle = subtitle,
                modifier = Modifier.fillParentMaxSize()
            )
        }
    }
}

@Composable
private fun ShowProgressCard(
    show: MediaItem,
    episodes: List<Episode>,
    watchedCount: Int,
    category: ShowFilter,
    onClick: () -> Unit,
    onMarkWatched: (Long) -> Unit
) {
    val totalCount = episodes.size
    val progress = if (totalCount > 0) watchedCount.toFloat() / totalCount.toFloat() else 0f

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariantColor)
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            PosterImage(
                item = show,
                modifier = Modifier.width(48.dp).aspectRatio(2f / 3f),
                shape = RoundedCornerShape(8.dp),
                thumbnail = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
            if (category == ShowFilter.BINGE_READY) {
                Text(
                    text = "🍿 Maratona Hazır",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BingeReadyColor
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = show.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$watchedCount / $totalCount Bölüm",
                    fontSize = 12.sp,
                    color = DarkSecondaryColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = if (category == ShowFilter.BINGE_READY) BingeReadyColor else DarkPrimaryColor,
                trackColor = DarkSurfaceColor
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Sıradaki bölüm = dizideki ilk izlenmemiş bölüm. (Eskiden "Başlanmamış" kartı dizinin
            // en baştaki bölümünü — S1E1'i — gösteriyordu; önceki sezonları izlenmiş, yeni sezonu
            // henüz yayınlanmamış dizilerde bu yanlış bölüm ve "İzlemeye Başla" çıkıyordu.)
            val nextEpisode = episodes.firstOrNull { !it.isWatched }
            if (nextEpisode != null) {
                // Yayınlanmamış (ya da tarihi henüz belli olmayan) bölüm izlendi olarak işaretlenemez.
                val aired = hasAired(nextEpisode.airDate)
                val nothingWatchedYet = watchedCount == 0
                EpisodeActionRow(
                    label = when (category) {
                        ShowFilter.CONTINUING -> "Sıradaki Bölüm:"
                        ShowFilter.BINGE_READY -> "İlk Bölüm:"
                        ShowFilter.NOT_STARTED -> if (nothingWatchedYet) "İlk Bölüm:" else "Sıradaki Bölüm:"
                    },
                    episode = nextEpisode,
                    buttonText = when {
                        !aired -> "Yayınlanmadı"
                        category == ShowFilter.NOT_STARTED && nothingWatchedYet -> "İzlemeye Başla"
                        else -> "İzledim"
                    },
                    buttonColor = when (category) {
                        ShowFilter.BINGE_READY -> BingeReadyColor
                        ShowFilter.CONTINUING -> DarkPrimaryColor
                        ShowFilter.NOT_STARTED -> if (nothingWatchedYet) DarkSecondaryColor else DarkPrimaryColor
                    },
                    onMarkWatched = onMarkWatched,
                    enabled = aired,
                    airInfo = if (aired) null else unairedInfo(nextEpisode)
                )
            }
            }
        }
    }
}

/** Yayınlanmamış bölüm için gösterilecek bilgi: tarih belliyse "24-05-2027 · 175 gün sonra". */
private fun unairedInfo(episode: Episode): String =
    if (episode.airDate.isBlank()) {
        "Yayın tarihi henüz belli değil"
    } else {
        "${formatDisplayDate(episode.airDate)} · ${formatRelativeDate(episode.airDate)}"
    }

@Composable
private fun EpisodeActionRow(
    label: String,
    episode: Episode,
    buttonText: String,
    buttonColor: Color,
    onMarkWatched: (Long) -> Unit,
    enabled: Boolean = true,
    airInfo: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, color = Color.Gray)
            Text(
                "Sezon ${episode.season} Bölüm ${episode.number}: ${episode.title}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            if (airInfo != null) {
                Text(airInfo, fontSize = 12.sp, color = Color.Gray)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onClick = { onMarkWatched(episode.id) },
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = buttonColor,
                contentColor = Color.White,
                disabledContainerColor = DarkSurfaceColor,
                disabledContentColor = Color.Gray
            )
        ) {
            Text(buttonText, fontSize = 12.sp)
        }
    }
}

/** "Bu Hafta" sekmesindeki tek bir satırın türü — film önerisi başlığı/kartı, tarih başlığı ya da bölüm kartı. */
private sealed interface WeekRow {
    data class MovieSuggestionsHeader(val count: Int) : WeekRow
    data class MovieSuggestionCard(val movie: MediaItem) : WeekRow
    data class DateHeader(val date: String) : WeekRow
    data class EpisodeCard(val show: MediaItem, val episode: Episode) : WeekRow
}

@Composable
private fun ThisWeekTab(
    thisWeekEpisodes: List<Pair<MediaItem, Episode>>,
    weeklyMovieSuggestions: List<MediaItem>,
    viewModel: MainViewModel,
    onMediaClick: (MediaItem) -> Unit
) {
    val rows = remember(thisWeekEpisodes, weeklyMovieSuggestions) {
        buildList {
            if (weeklyMovieSuggestions.isNotEmpty()) {
                add(WeekRow.MovieSuggestionsHeader(weeklyMovieSuggestions.size))
                weeklyMovieSuggestions.forEach { add(WeekRow.MovieSuggestionCard(it)) }
            }
            thisWeekEpisodes
                .groupBy { it.second.airDate }
                .toList()
                .sortedBy { it.first } // toSortedMap() sadece JVM'de var; ortak kodda sıralı liste kullan
                .forEach { (date, entries) ->
                    add(WeekRow.DateHeader(date))
                    entries.forEach { (show, episode) -> add(WeekRow.EpisodeCard(show, episode)) }
                }
        }
    }

    if (rows.isEmpty()) {
        RefreshableEmptyState(
            icon = Icons.Default.CalendarMonth,
            title = "Bu hafta yayınlanacak bölüm yok",
            subtitle = "Takip ettiğiniz dizilerden bu hafta yeni bölüm çıkarsa burada listelenecek."
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rows) { row ->
                    when (row) {
                        is WeekRow.MovieSuggestionsHeader -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocalMovies, contentDescription = null, tint = DarkSecondaryColor, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Bu Hafta Çıkanlar (Favorilerine Göre)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkSecondaryColor
                                )
                            }
                        }
                        is WeekRow.MovieSuggestionCard -> {
                            MovieSuggestionCard(movie = row.movie, onClick = { onMediaClick(row.movie) })
                        }
                        is WeekRow.DateHeader -> {
                            Text(
                                text = formatDayHeader(row.date),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkPrimaryColor,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        is WeekRow.EpisodeCard -> {
                            WeekEpisodeCard(
                                show = row.show,
                                episode = row.episode,
                                onClick = { onMediaClick(row.show) },
                                onMarkWatched = { episodeId -> viewModel.setEpisodeWatched(row.show, episodeId, true) }
                            )
                        }
                    }
                }
            }
            PlatformVerticalScrollbar(
                listState = listState,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp, horizontal = 1.dp)
            )
        }
    }
}

@Composable
private fun WeekEpisodeCard(
    show: MediaItem,
    episode: Episode,
    onClick: () -> Unit,
    onMarkWatched: (Long) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariantColor)
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            PosterImage(
                item = show,
                modifier = Modifier.width(48.dp).aspectRatio(2f / 3f),
                shape = RoundedCornerShape(8.dp),
                thumbnail = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Henüz yayınlanmamış bir bölüm izlendi olarak işaretlenemez.
                val aired = hasAired(episode.airDate)
                EpisodeActionRow(
                    label = "Bölüm:",
                    episode = episode,
                    buttonText = when {
                        !aired -> "Yayınlanmadı"
                        episode.isWatched -> "İzlendi"
                        else -> "İzledim"
                    },
                    buttonColor = if (episode.isWatched) DarkSecondaryColor else DarkPrimaryColor,
                    onMarkWatched = onMarkWatched,
                    enabled = aired
                )
            }
        }
    }
}

@Composable
private fun MovieSuggestionCard(
    movie: MediaItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariantColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PosterImage(
                item = movie,
                modifier = Modifier.width(40.dp).aspectRatio(2f / 3f),
                shape = RoundedCornerShape(8.dp),
                thumbnail = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = movie.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Favorilerine göre önerildi",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatRelativeDate(movie.releaseDate),
                fontSize = 12.sp,
                color = DarkSecondaryColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
