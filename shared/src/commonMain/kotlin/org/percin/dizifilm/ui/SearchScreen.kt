package org.percin.dizifilm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.percin.dizifilm.data.remote.RecentSearches
import org.percin.dizifilm.domain.MediaItem
import kotlin.time.Duration.Companion.milliseconds

/**
 * Arama sekmesi: her zaman TMDB üzerinde arama yapar (yerel filtreleme değil).
 * İlk açıldığında veya arama kutusu boşken TMDB'de o an popüler olan içerikleri gösterir.
 */
@Composable
fun TmdbSearchScreen(
    viewModel: MainViewModel,
    onMediaClick: (MediaItem) -> Unit,
    initialQuery: String? = null,
    onInitialQueryConsumed: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    val searchState by viewModel.tmdbSearchState.collectAsState()
    val importingIds by viewModel.importingIds.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var recentSearches by remember { mutableStateOf(RecentSearches.getAll()) }
    val mediaById = remember(allMedia) { allMedia.associateBy { it.id } }
    var pendingUntrack by remember { mutableStateOf<MediaItem?>(null) }

    // Başka bir ekrandan (ör. "Takip Ettiklerim"deki "TMDB'de Ara" butonu) bir sorguyla
    // buraya yönlendirildiysek, arama kutusunu o sorguyla doldurup tüketildiğini bildiririz.
    // Aşağıdaki LaunchedEffect(query) bunu otomatik olarak TMDB'de aratır.
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            query = initialQuery
            onInitialQueryConsumed()
        }
    }

    // İlk açılışta ve kullanıcı yazmayı bıraktığında (debounce) TMDB'de arama/keşif yap
    LaunchedEffect(query) {
        if (query.isBlank()) {
            viewModel.loadTrending()
        } else {
            delay(500.milliseconds)
            viewModel.searchTmdb(query)
            RecentSearches.add(query)
            recentSearches = RecentSearches.getAll()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                })
            }
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("TMDB'de dizi veya film ara...", color = Color.Gray) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.LightGray) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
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

        Spacer(modifier = Modifier.height(12.dp))

        if (query.isBlank() && recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Son Aramalar", fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = {
                    RecentSearches.clear()
                    recentSearches = emptyList()
                }) {
                    Text("Temizle", fontSize = 11.sp, color = Color.Gray)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                recentSearches.forEach { recent ->
                    SuggestionChip(
                        onClick = { query = recent },
                        label = { Text(recent, fontSize = 12.sp) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = DarkSurfaceVariantColor,
                            labelColor = Color.LightGray
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        var mediaTypeFilter by remember { mutableStateOf(MediaFilter.ALL) }

        val sectionTitle = when (val state = searchState) {
            is TmdbSearchState.Success -> if (state.query == null) "Popüler / Yeni" else "\"${state.query}\" için sonuçlar"
            else -> if (query.isBlank()) "Popüler / Yeni" else "\"$query\" için sonuçlar"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sectionTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.Gray
            )

            Row {
                MediaFilterChips(
                    selected = mediaTypeFilter,
                    onSelect = { mediaTypeFilter = it },
                    chipModifier = Modifier.padding(start = 4.dp),
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (val state = searchState) {
            is TmdbSearchState.Idle -> Unit

            is TmdbSearchState.Loading -> {
                ShimmerPosterGrid()
            }

            is TmdbSearchState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariantColor),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.padding(16.dp).fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text("Arama Yapılamadı", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.message, color = DarkTertiaryColor, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Üstteki ⚙️ ayarlar simgesinden TMDB Read Access Token API key'inizi kontrol ediniz.",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    if (query.isBlank()) viewModel.loadTrending() else viewModel.searchTmdb(query)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkPrimaryColor)
                            ) {
                                Text("Tekrar Dene", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            is TmdbSearchState.Success -> {
                val filteredResults = remember(state.results, mediaTypeFilter) {
                    state.results.filter(mediaTypeFilter::matches)
                }

                if (filteredResults.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "Sonuç bulunamadı"
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val gridState = rememberLazyGridState()
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(filteredResults, key = { it.id }) { item ->

                                TmdbPosterCard(
                                    item = item,
                                    localItem = mediaById[item.id],
                                    isImporting = item.id in importingIds,
                                    onAdd = { viewModel.importFromTmdb(item) },
                                    onUntrack = { pendingUntrack = item },
                                    onClick = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        onMediaClick(item)
                                    }
                                )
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

/** [localItem]: aynı içeriğin veritabanındaki hâli; hiç eklenmemişse null. */
@Composable
fun TmdbPosterCard(
    item: MediaItem,
    localItem: MediaItem?,
    isImporting: Boolean,
    onAdd: () -> Unit,
    onUntrack: () -> Unit,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            PosterImage(
                item = item,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(40.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
            )

            // Puan rozeti
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = ratingColor(item.rating), modifier = Modifier.size(10.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "${kotlin.math.round(item.rating * 10) / 10.0}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Takip durumu rozeti
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isImporting -> CircularProgressIndicator(
                        color = DarkPrimaryColor,
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                    localItem?.isTracking == true -> IconButton(onClick = onUntrack, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Takip ediliyor, takibi bırakmak için dokun",
                            tint = DarkPrimaryColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    else -> IconButton(onClick = onAdd, modifier = Modifier.size(28.dp)) {
                        val previouslyTracked = localItem != null
                        Icon(
                            Icons.Default.Add,
                            contentDescription = if (previouslyTracked) "Tekrar takip et" else "Ekle",
                            tint = if (previouslyTracked) Color.LightGray else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 15.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.typeAndYear,
            fontSize = 10.5.sp,
            color = Color.Gray
        )
    }
}
