package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.writeToURL
import platform.Foundation.dataWithBytes
import platform.Foundation.stringWithContentsOfURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText
import platform.darwin.NSObject

/**
 * iOS'ta UIActivityViewController ile "Dosyaları Kaydet" veya AirDrop/paylaşım
 * ekranını açar. Kullanıcı "Dosyalara Kaydet" seçeneğiyle konumu belirler.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberFileSaverLauncher(
    suggestedFileName: String,
    json: String,
    onResult: (success: Boolean) -> Unit
): () -> Unit {
    return remember(suggestedFileName, json) {
        {
            CoroutineScope(Dispatchers.Main).launch {
                val success = runCatching {
                    val tempDir = NSTemporaryDirectory()
                    val filePath = "$tempDir/$suggestedFileName"
                    val fileUrl = NSURL.fileURLWithPath(filePath)
                    val bytes = json.encodeToByteArray()
                    val nsData = bytes.usePinned { pinned ->
                        NSData.dataWithBytes(pinned.addressOf(0), length = bytes.size.toULong())
                    }
                    nsData.writeToURL(fileUrl, atomically = true)

                    val activityVC = UIActivityViewController(
                        activityItems = listOf(fileUrl),
                        applicationActivities = null
                    )
                    val rootVC = UIApplication.sharedApplication.keyWindow?.rootViewController
                    rootVC?.presentViewController(activityVC, animated = true, completion = null)
                    true
                }.getOrElse { false }
                onResult(success)
            }
        }
    }
}

/**
 * iOS'ta UIDocumentPickerViewController ile JSON dosyası seçtirir.
 */
@Composable
actual fun rememberFilePickerLauncher(
    onResult: (content: String?) -> Unit
): () -> Unit {
    return remember {
        {
            CoroutineScope(Dispatchers.Main).launch {
                val rootVC = UIApplication.sharedApplication.keyWindow?.rootViewController
                    ?: run { onResult(null); return@launch }

                val picker = UIDocumentPickerViewController(
                    forOpeningContentTypes = listOf(UTTypeJSON, UTTypePlainText)
                )

                // Delegate retain için global bir referans tutuyoruz
                val delegate = IosDocumentPickerDelegate(onResult)
                retainDelegate(delegate)
                picker.delegate = delegate

                rootVC.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

/**
 * UIDocumentPickerDelegate wrapper.
 * Global set'te tutularak ARC'ın (Kotlin/Native GC) erken serbest bırakması önlenir.
 */
@OptIn(ExperimentalForeignApi::class)
private class IosDocumentPickerDelegate(
    private val onResult: (content: String?) -> Unit
) : NSObject(), UIDocumentPickerDelegateProtocol {

    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>
    ) {
        retainedDelegates.remove(this)
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL ?: run { onResult(null); return }
        CoroutineScope(Dispatchers.IO).launch {
            val content = runCatching {
                url.startAccessingSecurityScopedResource()
                try {
                    NSString.stringWithContentsOfURL(
                        url,
                        encoding = NSUTF8StringEncoding,
                        error = null
                    )
                } finally {
                    url.stopAccessingSecurityScopedResource()
                }
            }.getOrNull()
            withContext(Dispatchers.Main) { onResult(content) }
        }
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        retainedDelegates.remove(this)
        onResult(null)
    }
}

// Delegate'lerin GC tarafından yok edilmemesi için set içinde sakla
private val retainedDelegates = mutableSetOf<IosDocumentPickerDelegate>()

private fun retainDelegate(delegate: IosDocumentPickerDelegate) {
    retainedDelegates.add(delegate)
}
