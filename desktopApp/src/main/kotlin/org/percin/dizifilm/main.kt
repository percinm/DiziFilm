package org.percin.dizifilm

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

import androidx.compose.runtime.remember
import org.percin.dizifilm.data.DesktopWindowHolder
import org.percin.dizifilm.data.JvmDatabaseDriverFactory
import org.percin.dizifilm.data.SqlDelightMediaRepository


fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "DiziFilm",
    ) {
        // Bildirim (tepsi ikonu) tıklamasında pencereyi öne getirebilmek için referansı sakla.
        DesktopWindowHolder.window = this.window

        val repository = remember {
            SqlDelightMediaRepository(JvmDatabaseDriverFactory())
        }
        App(repository)
    }
}