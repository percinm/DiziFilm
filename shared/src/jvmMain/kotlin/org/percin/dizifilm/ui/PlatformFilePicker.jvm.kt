package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.swing.JFileChooser
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
actual fun rememberFileSaverLauncher(
    suggestedFileName: String,
    json: String,
    onResult: (success: Boolean) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()

    return {
        scope.launch(Dispatchers.IO) {
            val success = runCatching {
                // Swing EDT'de çalıştır
                withContext(Dispatchers.Main) {
                    try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) } catch (_: Exception) {}
                }
                val chooser = JFileChooser().apply {
                    dialogTitle = "Yedeği Kaydet"
                    fileSelectionMode = JFileChooser.FILES_ONLY
                    fileFilter = FileNameExtensionFilter("JSON Dosyası (*.json)", "json")
                    selectedFile = File(suggestedFileName)
                }
                val result = withContext(Dispatchers.Main) { chooser.showSaveDialog(null) }
                if (result != JFileChooser.APPROVE_OPTION) return@runCatching false

                val file = chooser.selectedFile.let {
                    if (it.extension.isBlank() || it.extension.lowercase() != "json") {
                        File(it.absolutePath + ".json")
                    } else it
                }
                file.writeText(json, Charsets.UTF_8)
                true
            }.getOrElse { false }

            withContext(Dispatchers.Main) { onResult(success) }
        }
    }
}

@Composable
actual fun rememberFilePickerLauncher(
    onResult: (content: String?) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()

    return {
        scope.launch(Dispatchers.IO) {
            val content = runCatching {
                withContext(Dispatchers.Main) {
                    try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) } catch (_: Exception) {}
                }
                val chooser = JFileChooser().apply {
                    dialogTitle = "Yedek Dosyası Seç"
                    fileSelectionMode = JFileChooser.FILES_ONLY
                    fileFilter = FileNameExtensionFilter("JSON Dosyası (*.json)", "json")
                }
                val result = withContext(Dispatchers.Main) { chooser.showOpenDialog(null) }
                if (result != JFileChooser.APPROVE_OPTION) return@runCatching null

                chooser.selectedFile.readText(Charsets.UTF_8)
            }.getOrNull()

            withContext(Dispatchers.Main) { onResult(content) }
        }
    }
}
