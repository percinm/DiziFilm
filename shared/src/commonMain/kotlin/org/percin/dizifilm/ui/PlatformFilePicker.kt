package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable

/**
 * Dosya kaydetme (dışa aktarma) için platform-specific launcher oluşturur.
 * Dönen lambda çağrıldığında platform dosya kaydetme diyalogu açılır,
 * kullanıcı konum seçer ve [json] içeriği seçilen dosyaya yazılır.
 *
 * @param suggestedFileName Önerilen dosya adı (ör. "dizifilm_backup_2024-01-01.json")
 * @param json Dosyaya yazılacak JSON içeriği
 * @param onResult Kaydetme başarılıysa true, iptal/hata durumunda false döner
 */
@Composable
expect fun rememberFileSaverLauncher(
    suggestedFileName: String,
    json: String,
    onResult: (success: Boolean) -> Unit
): () -> Unit

/**
 * Dosya açma (içe aktarma) için platform-specific launcher oluşturur.
 * Dönen lambda çağrıldığında platform dosya seçim diyalogu açılır,
 * kullanıcı bir .json dosyası seçer ve içeriği [onResult] ile döner.
 *
 * @param onResult Seçilen dosyanın içeriğini String olarak döner;
 *                 iptal veya hata durumunda null döner.
 */
@Composable
expect fun rememberFilePickerLauncher(
    onResult: (content: String?) -> Unit
): () -> Unit
