package org.percin.dizifilm.ui

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
actual fun PlatformVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier
) {
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(listState),
        modifier = modifier,
        style = LocalScrollbarStyle.current.copy(
            unhoverColor = Color.White.copy(alpha = 0.22f),
            hoverColor = Color.White.copy(alpha = 0.5f)
        )
    )
}

@Composable
actual fun PlatformVerticalScrollbarForGrid(
    gridState: LazyGridState,
    modifier: Modifier
) {
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(gridState),
        modifier = modifier,
        style = LocalScrollbarStyle.current.copy(
            unhoverColor = Color.White.copy(alpha = 0.22f),
            hoverColor = Color.White.copy(alpha = 0.5f)
        )
    )
}
