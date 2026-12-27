package org.percin.dizifilm.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformVerticalScrollbar(listState: LazyListState, modifier: Modifier) {
    // Android'de dokunmatik kaydırma yeterli, ekstra bir çubuk göstermiyoruz.
}

@Composable
actual fun PlatformVerticalScrollbarForGrid(gridState: LazyGridState, modifier: Modifier) {
    // Android'de dokunmatik kaydırma yeterli, ekstra bir çubuk göstermiyoruz.
}
