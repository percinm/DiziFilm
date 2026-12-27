package org.percin.dizifilm.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
actual fun rememberFileSaverLauncher(
    suggestedFileName: String,
    json: String,
    onResult: (success: Boolean) -> Unit
): () -> Unit {
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) {
            onResult(false)
            return@rememberLauncherForActivityResult
        }
        CoroutineScope(Dispatchers.IO).launch {
            val success = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("ContentResolver null URI")
            }.isSuccess
            kotlinx.coroutines.withContext(Dispatchers.Main) { onResult(success) }
        }
    }

    return remember(suggestedFileName) { { launcher.launch(suggestedFileName) } }
}

@Composable
actual fun rememberFilePickerLauncher(
    onResult: (content: String?) -> Unit
): () -> Unit {
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) {
            onResult(null)
            return@rememberLauncherForActivityResult
        }
        CoroutineScope(Dispatchers.IO).launch {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8)
                }
            }.getOrNull()
            kotlinx.coroutines.withContext(Dispatchers.Main) { onResult(content) }
        }
    }

    return remember { { launcher.launch(arrayOf("application/json", "text/plain", "*/*")) } }
}
