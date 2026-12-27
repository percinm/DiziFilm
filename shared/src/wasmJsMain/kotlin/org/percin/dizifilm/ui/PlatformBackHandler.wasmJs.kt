package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Web/Wasm: sistem/donanım geri tuşu yok, no-op.
}
