package org.percin.dizifilm.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Shimmer (parıltı) animasyonu için tekrar eden bir alpha değeri döner. */
@Composable
private fun rememberShimmerAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    return alpha
}

@Composable
fun ShimmerBox(modifier: Modifier) {
    val alpha = rememberShimmerAlpha()
    Box(modifier = modifier.background(DarkSurfaceVariantColor.copy(alpha = alpha)))
}

/** Arama sonucu poster kartı yüklenirken gösterilen iskelet (TmdbPosterCard ile aynı oranlarda). */
@Composable
fun ShimmerPosterCard(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.height(6.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.85f).height(11.dp).clip(RoundedCornerShape(4.dp)))
        Spacer(modifier = Modifier.height(5.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(9.dp).clip(RoundedCornerShape(4.dp)))
    }
}

/** 3 sütunlu poster ızgarasının yüklenme iskeleti (LazyVerticalGrid'e ihtiyaç duymadan, sabit satır sayısıyla). */
@Composable
fun ShimmerPosterGrid(rows: Int = 3, columns: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(columns) {
                    ShimmerPosterCard(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
