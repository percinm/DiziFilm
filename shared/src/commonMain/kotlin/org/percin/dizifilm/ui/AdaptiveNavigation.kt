package org.percin.dizifilm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class NavigationTab(val label: String, val icon: ImageVector) {
    BROWSE("Takiplerim", Icons.AutoMirrored.Filled.List),
    SEARCH("Ara", Icons.Default.Search),
    UPCOMING("Bu Hafta", Icons.Default.PlayArrow),
    FAVORITES("Favoriler", Icons.Default.Favorite)
}

/** Dar ekranda ya da büyük yazı boyutunda ikinci satıra taşmasın. */
@Composable
private fun TabLabel(tab: NavigationTab) {
    Text(tab.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

@Composable
fun AdaptiveNavigationLayout(
    currentTab: NavigationTab,
    onTabSelected: (NavigationTab) -> Unit,
    topBar: @Composable () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = DarkSurfaceColor,
                    contentColor = DarkPrimaryColor
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    NavigationTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = currentTab == tab,
                            onClick = { onTabSelected(tab) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { TabLabel(tab) }
                        )
                    }
                }
                Scaffold(
                    topBar = topBar,
                    containerColor = DarkBackgroundColor
                ) { padding ->
                    content(Modifier.padding(padding))
                }
            }
        } else {
            Scaffold(
                topBar = topBar,
                bottomBar = {
                    NavigationBar(
                        containerColor = DarkSurfaceColor,
                        contentColor = DarkPrimaryColor
                    ) {
                        NavigationTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { onTabSelected(tab) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { TabLabel(tab) }
                            )
                        }
                    }
                },
                containerColor = DarkBackgroundColor
            ) { padding ->
                content(Modifier.padding(padding))
            }
        }
    }
}
