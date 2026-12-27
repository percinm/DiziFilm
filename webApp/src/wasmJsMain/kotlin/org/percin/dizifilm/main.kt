package org.percin.dizifilm

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

import androidx.compose.runtime.remember
import org.percin.dizifilm.data.WasmJsDatabaseDriverFactory
import org.percin.dizifilm.data.SqlDelightMediaRepository

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport {
        App(remember { SqlDelightMediaRepository(WasmJsDatabaseDriverFactory()) })
    }
}
