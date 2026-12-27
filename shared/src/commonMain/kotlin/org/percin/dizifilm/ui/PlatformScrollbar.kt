package org.percin.dizifilm.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Yalnızca masaüstünde (Desktop/JVM) görünen, sürüklenebilir dikey kaydırma çubuğu.
 * Android/iOS/Web'de hiçbir şey çizmez — dokunmatik kaydırma zaten yeterli, fare
 * kullanıcısı için ise pencere küçüldüğünde içeriğin kaydırılabilir olduğunu gösterir.
 */
@Composable
expect fun PlatformVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier
)

/** [PlatformVerticalScrollbar] ile aynı, ama LazyVerticalGrid (poster ızgaraları) için. */
@Composable
expect fun PlatformVerticalScrollbarForGrid(
    gridState: LazyGridState,
    modifier: Modifier = Modifier
)
