package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable

/**
 * Sistem geri tuşu/gesture'ını dinler (yalnızca Android'de gerçek bir karşılığı var —
 * donanım/gesture geri tuşu). Diğer platformlarda (iOS, Desktop, Web) no-op'tur; onlarda
 * kullanıcı zaten ekrandaki X butonuyla veya kaydırarak kapatıyor.
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
