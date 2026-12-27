package org.percin.dizifilm.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberFileSaverLauncher(
    suggestedFileName: String,
    json: String,
    onResult: (success: Boolean) -> Unit
): () -> Unit {
    return remember(suggestedFileName, json) {
        {
            val success = jsSaveFile(suggestedFileName, json)
            onResult(success)
        }
    }
}

@Composable
actual fun rememberFilePickerLauncher(
    onResult: (content: String?) -> Unit
): () -> Unit {
    return remember {
        {
            jsPickFile(onResult)
        }
    }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("""
(fileName, json) => {
    try {
        const blob = new Blob([json], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = fileName;
        a.style.display = 'none';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        return true;
    } catch(e) {
        return false;
    }
}
""")
private external fun jsSaveFile(fileName: String, json: String): Boolean

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("""
(onResult) => {
    try {
        const input = document.createElement('input');
        input.type = 'file';
        input.accept = '.json,application/json,text/plain';
        input.style.display = 'none';
        document.body.appendChild(input);
        input.onchange = function() {
            const file = input.files && input.files[0];
            if (!file) {
                if (input.parentNode) input.parentNode.removeChild(input);
                onResult(null);
                return;
            }
            const reader = new FileReader();
            reader.onload = function(e) {
                if (input.parentNode) input.parentNode.removeChild(input);
                const text = (e.target && e.target.result) ? String(e.target.result) : null;
                onResult(text);
            };
            reader.onerror = function() {
                if (input.parentNode) input.parentNode.removeChild(input);
                onResult(null);
            };
            reader.readAsText(file, 'UTF-8');
        };
        input.click();
    } catch (e) {
        onResult(null);
    }
}
""")
private external fun jsPickFile(onResult: (String?) -> Unit)
