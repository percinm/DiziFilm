package org.percin.dizifilm.ui

import androidx.compose.ui.graphics.Color

/**
 * TMDB puanına (0-10) göre bir renk döner — yüksek puan yeşil, orta sarı, düşük gri tonda.
 * Kartlarda ve detay ekranında tutarlı bir görsel dil sağlamak için kullanılır.
 */
fun ratingColor(rating: Double): Color = when {
    rating >= 7.0 -> Color(0xFF4CAF50) // yeşil
    rating >= 5.0 -> Color(0xFFFFC107) // sarı
    rating > 0.0 -> Color(0xFFBDBDBD)  // gri
    else -> Color(0xFFBDBDBD)
}
