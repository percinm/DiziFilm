package org.percin.dizifilm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import org.percin.dizifilm.domain.MediaItem

/**
 * TMDB poster resmini gösterir (item.posterUrl). Poster adresi boşsa, yüklenirken
 * veya yüklenemezse (ağ hatası, 404 vb.) başlığın ilk harfini içeren gradyan bir
 * kutuya otomatik olarak düşer — yani asla boş/kırık görsel görünmez.
 *
 * [thumbnail] true ise küçük önizlemeler (≈40–50 dp'lik kapaklar) için TMDB'nin w185
 * boyutu indirilir; varsayılan w500'e göre çok daha az veri ve bellek kullanır.
 */
@Composable
fun PosterImage(
    item: MediaItem,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    thumbnail: Boolean = false
) {
    if (item.posterUrl.isBlank()) {
        PosterFallback(item = item, modifier = modifier.clip(shape))
    } else {
        // Dıştaki Box boyutunu SADECE çağıranın verdiği `modifier` (ör. bir üstteki
        // aspectRatio Box'ı) belirler — SubcomposeAsyncImage'ın kendisi matchParentSize()
        // ile bu boyuta ZORLANIYOR, yani resmin yükleme/başarı/hata durumu bu boyutu
        // hiçbir şekilde etkileyemiyor. Önceki sürümde modifier doğrudan
        // SubcomposeAsyncImage'a veriliyordu; Coil'in kendi iç subcomposition ölçümü
        // durumdan duruma ufak farklar üretip kartın konumunun oynamasına yol açabiliyordu.
        Box(modifier = modifier.clip(shape)) {
            SubcomposeAsyncImage(
                model = if (thumbnail) thumbnailPosterUrl(item.posterUrl) else item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { PosterFallback(item = item, modifier = Modifier.matchParentSize()) },
                error = { PosterFallback(item = item, modifier = Modifier.matchParentSize()) },
                success = { SubcomposeAsyncImageContent(modifier = Modifier.matchParentSize()) }
            )
        }
    }
}

/** TMDB poster adresindeki "/w500/" boyut segmentini küçük önizleme için "/w185/" ile değiştirir. */
private fun thumbnailPosterUrl(url: String): String =
    if ("/t/p/w500/" in url) url.replace("/t/p/w500/", "/t/p/w185/") else url

@Composable
private fun PosterFallback(item: MediaItem, modifier: Modifier) {
    val gradientColors = when (item.id % 4L) {
        0L -> listOf(Color(0xFF8A2387), Color(0xFFE94057), Color(0xFFF27121))
        1L -> listOf(Color(0xFF11998e), Color(0xFF38ef7d))
        2L -> listOf(Color(0xFF4776E6), Color(0xFF8E54E9))
        else -> listOf(Color(0xFFF12711), Color(0xFFF5AF19))
    }
    Box(
        modifier = modifier.background(Brush.linearGradient(gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text = item.title.firstOrNull()?.toString() ?: "",
            color = Color.White.copy(alpha = 0.9f),
            fontWeight = FontWeight.Black,
            fontSize = 44.sp
        )
    }
}

/**
 * Detay ekranının üstünde gösterilen geniş TMDB backdrop görseli, altında koyu arka
 * plana yumuşak geçiş yapan bir gradyan var. Resim yüklenirken Shimmer gösterir ve
 * alan her zaman sabit tutulur, böylece ekrandaki kartlar resim yüklendiğinde kaymaz.
 */
@Composable
fun BackdropImage(
    backdropUrl: String?,
    isLoading: Boolean = false,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        if (!backdropUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { ShimmerBox(modifier = Modifier.matchParentSize()) },
                error = { },
                success = { SubcomposeAsyncImageContent(modifier = Modifier.matchParentSize()) }
            )
        } else if (isLoading) {
            ShimmerBox(modifier = Modifier.matchParentSize())
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, backgroundColor)))
        )
    }
}
