package org.percin.dizifilm.ui

import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType

/** Listelerdeki film/dizi süzgeci. [type] null ise hepsi gösterilir. */
enum class MediaFilter(val label: String, private val type: MediaType?) {
    ALL("Hepsi", null),
    SHOWS("Dizi", MediaType.TV_SHOW),
    MOVIES("Film", MediaType.MOVIE);

    fun matches(item: MediaItem): Boolean = type == null || item.type == type
}

/** Takip ve arama ekranlarının ortak süzgeç düğmeleri; [chipModifier] düğmeler arası boşluğu belirler. */
@Composable
fun MediaFilterChips(
    selected: MediaFilter,
    onSelect: (MediaFilter) -> Unit,
    chipModifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified
) {
    MediaFilter.entries.forEach { filter ->
        FilterChip(
            selected = selected == filter,
            onClick = { onSelect(filter) },
            label = { Text(filter.label, fontSize = fontSize) },
            modifier = chipModifier,
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = DarkPrimaryColor,
                selectedLabelColor = Color.White,
                containerColor = DarkSurfaceColor,
                labelColor = Color.LightGray
            ),
            border = FilterChipDefaults.filterChipBorder(
                borderColor = DarkSurfaceVariantColor,
                selectedBorderColor = DarkPrimaryColor,
                enabled = true,
                selected = selected == filter
            )
        )
    }
}

val MediaType.label: String
    get() = if (this == MediaType.MOVIE) "Film" else "Dizi"

/** Kart altı bilgisi: "Film · 1999"; yıl bilinmiyorsa yalnızca tür. */
val MediaItem.typeAndYear: String
    get() = if (releaseDate.length >= 4) "${type.label} · ${releaseDate.take(4)}" else type.label
