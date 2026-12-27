package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop: sistem/donanım geri tuşu yok, no-op.
}
