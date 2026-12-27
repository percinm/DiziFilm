package org.percin.dizifilm

import androidx.compose.ui.window.ComposeUIViewController
import org.percin.dizifilm.data.IosDatabaseDriverFactory
import org.percin.dizifilm.data.SqlDelightMediaRepository
import org.percin.dizifilm.data.installNotificationDelegate

fun MainViewController() = ComposeUIViewController {
    installNotificationDelegate()
    App(SqlDelightMediaRepository(IosDatabaseDriverFactory()))
}