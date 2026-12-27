package org.percin.dizifilm.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformVerticalScrollbar(listState: LazyListState, modifier: Modifier) {
    // Web'de tarayıcının kendi kaydırma çubuğu/tekerlek desteği yeterli.
}

@Composable
actual fun PlatformVerticalScrollbarForGrid(gridState: LazyGridState, modifier: Modifier) {
    // Web'de tarayıcının kendi kaydırma çubuğu/tekerlek desteği yeterli.
}
