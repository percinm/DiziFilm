package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS: sistem/donanım geri tuşu yok, no-op.
}
