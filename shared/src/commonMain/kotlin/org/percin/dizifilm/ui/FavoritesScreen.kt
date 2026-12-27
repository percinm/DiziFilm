package org.percin.dizifilm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.percin.dizifilm.domain.MediaItem

@Composable
fun FavoritesScreen(
    viewModel: MainViewModel,
    onMediaClick: (MediaItem) -> Unit
) {
    val favorites by viewModel.favorites.collectAsState()
    val episodesMap by viewModel.episodesCache.collectAsState()
    var pendingUntrack by remember { mutableStateOf<MediaItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if (favorites.isEmpty()) {
            EmptyState(
                icon = Icons.Default.FavoriteBorder,
                title = "Henüz favorilerinize eklediğiniz bir içerik yok",
                subtitle = "Bir dizi veya filmin detayından ♥ ikonuna basarak ekleyebilirsiniz."
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(160.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favorites, key = { it.id }) { item ->
                        MediaCard(
                            item = item,
                            episodes = episodesMap[item.id] ?: emptyList(),
                            onClick = { onMediaClick(item) },
                            onFavoriteClick = { viewModel.toggleFavorite(item.id) },
                            onTrackingClick = {
                                if (item.isTracking) pendingUntrack = item else viewModel.toggleTracking(item.id)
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

    pendingUntrack?.let { item ->
        UntrackConfirmDialog(item, viewModel, onClose = { pendingUntrack = null })
    }
}
