package org.percin.dizifilm.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType

@Composable
fun BrowseScreen(
    viewModel: MainViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onNavigateToSearch: (String) -> Unit
) {
    val trackedMedia by viewModel.trackedMedia.collectAsState()
    val episodesMap by viewModel.episodesCache.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(MediaFilter.ALL) }

    val filteredList = remember(trackedMedia, searchQuery, selectedFilter) {
        trackedMedia.filter { item ->
            selectedFilter.matches(item) && item.title.contains(searchQuery, ignoreCase = true)
        }
    }

    // Dizi, en az bir bölümü izlendiyse "izlenenler"e girer.
    val (watchedList, unwatchedList) = remember(filteredList, episodesMap) {
        filteredList.partition { item ->
            if (item.type == MediaType.MOVIE) item.movieWatched else episodesMap[item.id].orEmpty().any { it.isWatched }
        }
    }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var pendingUntrack by remember { mutableStateOf<MediaItem?>(null) }

    // Devam Et: en az bir bölümü izlenmiş ama tamamlanmamış diziler
    val continueWatching = remember(trackedMedia, episodesMap) {
        trackedMedia.filter { item ->
            if (item.type != MediaType.TV_SHOW) return@filter false
            val episodes = episodesMap[item.id] ?: emptyList()
            val watched = episodes.count { it.isWatched }
            watched > 0 && watched < episodes.size
        }
    }

    val pagerState = rememberPagerState(pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()

    // Izgara durumları burada tutulur: hem "Devam Et" daralmasının hangi listeye bakacağını
    // bilmesi hem de sayfalar arası geçişte kaydırma konumunun korunması için.
    val unwatchedGridState = rememberLazyGridState()
    val watchedGridState = rememberLazyGridState()
    val activeGridState = if (pagerState.currentPage == 0) unwatchedGridState else watchedGridState
    val currentActiveGridState by rememberUpdatedState(activeGridState)

    // "Devam Et" bölümü: liste aşağı kaydırılınca daralır (yukarı kaydırınca ya da başlığa
    // dokununca açılır). Konuma değil kaydırma YÖNÜNE/mesafesine bakılır; böylece bölüm
    // daralıp liste alanı büyüyünce konumun kayıp tekrar açılması gibi bir geri besleme oluşmaz.
    var continueCollapsed by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val collapseDistancePx = with(density) { 48.dp.toPx() }
    val expandDistancePx = with(density) { 24.dp.toPx() }
    val collapseConnection = remember(collapseDistancePx, expandDistancePx) {
        object : NestedScrollConnection {
            private var accumulated = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy == 0f) return Offset.Zero
                // Yön değiştiyse biriktirmeyi sıfırla.
                if (accumulated != 0f && (dy > 0f) != (accumulated > 0f)) accumulated = 0f
                accumulated += dy
                if (accumulated < -collapseDistancePx) {
                    // Sadece liste gerçekten aşağı kaydırılabiliyorsa daralt.
                    if (currentActiveGridState.canScrollForward) continueCollapsed = true
                    accumulated = 0f
                } else if (accumulated > expandDistancePx) {
                    continueCollapsed = false
                    accumulated = 0f
                }
                return Offset.Zero
            }
        }
    }

    // Sayfa değişince, yeni sayfa en üstteyse bölüm tekrar açılsın.
    LaunchedEffect(pagerState.currentPage) {
        val state = if (pagerState.currentPage == 0) unwatchedGridState else watchedGridState
        if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) {
            continueCollapsed = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(collapseConnection)
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                })
            }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Takip ettiklerimde ara...", color = Color.Gray) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.LightGray) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Temizle", tint = Color.LightGray)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DarkPrimaryColor,
                unfocusedBorderColor = DarkSurfaceVariantColor,
                focusedContainerColor = DarkSurfaceVariantColor,
                unfocusedContainerColor = DarkSurfaceVariantColor,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp)
        )

        // Aradığın şey takip listende yoksa doğrudan TMDB'de aratabilmen için kısayol. Klavye açıkken
        // görünür kalsın diye listenin en altında değil, arama kutusunun hemen altında durur.
        AnimatedVisibility(visible = searchQuery.isNotBlank()) {
            TmdbSearchShortcut(
                query = searchQuery,
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onNavigateToSearch(searchQuery)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedVisibility(visible = continueWatching.isNotEmpty() && searchQuery.isBlank()) {
            Column(modifier = Modifier.animateContentSize()) {
                if (continueCollapsed) {
                    // Daraltılmış hâl: ince bir başlık satırı, dokununca açılır.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { continueCollapsed = false }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DEVAM ET (${continueWatching.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = Color.LightGray
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = "Devam Et bölümünü aç",
                            tint = Color.LightGray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Text(
                        text = "DEVAM ET",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(continueWatching, key = { it.id }) { item ->
                            val episodes = episodesMap[item.id].orEmpty()
                            val nextEpisode = remember(episodes) { episodes.firstOrNull { !it.isWatched } }
                            val watched = remember(episodes) { episodes.count { it.isWatched } }
                            val progress = if (episodes.isNotEmpty()) watched.toFloat() / episodes.size.toFloat() else 0f

                            ContinueWatchingCard(
                                item = item,
                                nextEpisode = nextEpisode,
                                progress = progress,
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onMediaClick(item)
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            MediaFilterChips(
                selected = selectedFilter,
                onSelect = { selectedFilter = it },
                chipModifier = Modifier.padding(end = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (trackedMedia.isEmpty()) {
            EmptyState(
                icon = Icons.AutoMirrored.Filled.List,
                title = "Henüz takip ettiğiniz bir dizi veya film yok",
                subtitle = "Ara sekmesinden içerik ekleyebilirsiniz.",
                actionLabel = "Ara'ya Git",
                onAction = { onNavigateToSearch("") },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            SecondaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = DarkSurfaceColor,
                contentColor = DarkPrimaryColor
            ) {
                Tab(
                    selected = pagerState.currentPage == 0,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                    text = { Text("İzlenmeyenler (${unwatchedList.size})", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = pagerState.currentPage == 1,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                    text = { Text("İzlenenler (${watchedList.size})", fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val currentList = if (page == 0) unwatchedList else watchedList

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.manualRefresh() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val gridState = if (page == 0) unwatchedGridState else watchedGridState
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(160.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (currentList.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    EmptyState(
                                        icon = Icons.Default.Search,
                                        title = "Burada gösterilecek içerik bulunamadı",
                                        modifier = Modifier.fillMaxWidth().height(280.dp)
                                    )
                                }
                            } else {
                                items(currentList, key = { it.id }) { item ->
                                    MediaCard(
                                        item = item,
                                        episodes = episodesMap[item.id] ?: emptyList(),
                                        onClick = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onMediaClick(item)
                                        },
                                        onFavoriteClick = { viewModel.toggleFavorite(item.id) },
                                        onTrackingClick = {
                                            if (item.isTracking) pendingUntrack = item else viewModel.toggleTracking(item.id)
                                        }
                                    )
                                }
                            }
                        }
                        PlatformVerticalScrollbarForGrid(
                            gridState = gridState,
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp, horizontal = 1.dp)
                        )
                    }
                }
            }
        }
    }

    pendingUntrack?.let { item ->
        UntrackConfirmDialog(item, viewModel, onClose = { pendingUntrack = null })
    }
}

/** "Takip Ettiklerim"de arama kutusunun altında gösterilen, TMDB'de aramaya devam etme kısayolu. */
@Composable
private fun TmdbSearchShortcut(
    query: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        border = BorderStroke(1.dp, DarkPrimaryColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPrimaryColor)
    ) {
        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("\"$query\" için TMDB'de Ara", fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
