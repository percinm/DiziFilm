package org.percin.dizifilm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.percin.dizifilm.data.todayIsoDate
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType
import org.percin.dizifilm.util.hasAired
import kotlin.math.roundToInt

/**
 * Bir durum (ör. favori/takip açık-kapalı) her değiştiğinde (ilk gösterimde değil) kısa bir
 * "zıplama" (1f → 1.3f → 1f) ölçek animasyonu üretir. Favori ve takip ikonlarında aynı davranış
 * tekrarlanmasın diye tek yerden yönetiliyor.
 */
@Composable
private fun rememberBounceScale(state: Boolean): Float {
    val scale = remember { Animatable(1f) }
    var isFirst by remember { mutableStateOf(true) }
    LaunchedEffect(state) {
        if (isFirst) {
            isFirst = false
        } else {
            scale.animateTo(1.3f, tween(100))
            scale.animateTo(1f, tween(100))
        }
    }
    return scale.value
}

@Composable
fun MediaCard(
    item: MediaItem,
    episodes: List<Episode>,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onTrackingClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = "cardScale")

    val watchedCount = remember(episodes) { episodes.count { it.isWatched } }
    val totalCount = episodes.size
    val hasNewEpisode = remember(episodes) {
        val today = todayIsoDate()
        item.type == MediaType.TV_SHOW && episodes.any { !it.isWatched && hasAired(it.airDate, today) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            PosterImage(
                item = item,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp)
            )

            // Rozetlerin poster üzerinde okunaklı kalması için alt/üst gradyanlar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .height(52.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)))
            )

            if (hasNewEpisode) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(DarkTertiaryColor)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("YENİ", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                }
            }

            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val favoriteScale = rememberBounceScale(item.isFavorite)
                IconButton(
                    onClick = onFavoriteClick,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { scaleX = favoriteScale; scaleY = favoriteScale }
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (item.isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                        tint = if (item.isFavorite) Color.Red else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }

                val trackingScale = rememberBounceScale(item.isTracking)
                IconButton(
                    onClick = onTrackingClick,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { scaleX = trackingScale; scaleY = trackingScale }
                ) {
                    Icon(
                        imageVector = if (item.isTracking) Icons.Default.CheckCircle else Icons.Default.Add,
                        contentDescription = if (item.isTracking) "Takibi bırak" else "Takip et",
                        tint = if (item.isTracking) DarkPrimaryColor else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            val showRing = (item.type == MediaType.TV_SHOW && totalCount > 0) ||
                (item.type == MediaType.MOVIE && item.movieWatched)
            if (showRing) {
                val progress = when {
                    item.type == MediaType.MOVIE -> 1f
                    totalCount > 0 -> watchedCount.toFloat() / totalCount.toFloat()
                    else -> 0f
                }
                val label = when {
                    item.type == MediaType.MOVIE -> "✓"
                    watchedCount == totalCount && totalCount > 0 -> "✓"
                    else -> "${((watchedCount.toFloat() / totalCount.toFloat()) * 100).roundToInt()}%"
                }
                ProgressRing(
                    progress = progress,
                    label = label,
                    ringSize = 36.dp,
                    labelFontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.offset(x = 2.dp)) {
            Text(
                text = item.title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.typeAndYear,
                color = Color.Gray,
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None
                    )
                )
            )
        }
    }
}

/** Ana ekranın en üstünde gösterilen, kaldığı yerden devam etme kartı. */
@Composable
fun ContinueWatchingCard(
    item: MediaItem,
    nextEpisode: Episode?,
    progress: Float,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurfaceVariantColor)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
            PosterImage(
                item = item,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
            )
            if (nextEpisode != null) {
                Text(
                    text = "S${nextEpisode.season} · B${nextEpisode.number}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = item.title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(7.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = DarkSecondaryColor,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
        }
    }
}
