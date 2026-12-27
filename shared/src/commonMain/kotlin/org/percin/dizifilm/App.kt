package org.percin.dizifilm

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.launch
import org.percin.dizifilm.data.PendingNotificationNavigation
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaRepository
import org.percin.dizifilm.ui.*

@Composable
fun App(repository: MediaRepository) {
    val viewModel: MainViewModel = viewModel { MainViewModel(repository) }

    // TMDB poster resimlerini indirebilmesi için Coil'e Ktor tabanlı ağ motorunu tanıtıyoruz.
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory()) }
            .crossfade(true)
            .build()
    }

    val pagerState = rememberPagerState(initialPage = NavigationTab.BROWSE.ordinal) { NavigationTab.entries.size }
    val coroutineScope = rememberCoroutineScope()
    val currentTab = NavigationTab.entries[pagerState.currentPage]
    // "Takip Ettiklerim" ekranındaki "TMDB'de Ara" butonuyla Ara sekmesine geçerken
    // taşınacak sorgu — SearchScreen açıldığında bir kerelik tüketilir (aşağıda null'lanır).
    var pendingSearchQuery by remember { mutableStateOf<String?>(null) }
    var selectedMedia by remember { mutableStateOf<MediaItem?>(null) }
    // Detay ekranından "Benzer İçerikler"e tıklayarak karttan karta geçişler burada birikir;
    // geri tuşu/gesture'ı bir önceki karta döner, yığın boşsa detay ekranını tamamen kapatır.
    val mediaBackStack = remember { mutableStateListOf<MediaItem>() }
    val openMedia: (MediaItem) -> Unit = {
        mediaBackStack.clear() // ana listelerden taze açılış: önceki drill-down geçmişini sıfırla
        selectedMedia = it
    }
    val drillIntoMedia: (MediaItem) -> Unit = { next ->
        selectedMedia?.let { mediaBackStack.add(it) }
        selectedMedia = next
    }
    // X butonu / kaydırarak kapatma: akışı tamamen kapatır (geçmişi de temizler).
    val closeMediaEntirely: () -> Unit = {
        mediaBackStack.clear()
        selectedMedia = null
    }
    // Sistem geri tuşu/gesture'ı: drill-down geçmişi varsa bir önceki karta döner,
    // yoksa (en baştaysak) detay ekranını kapatır.
    val goBackOrClose: () -> Unit = {
        if (mediaBackStack.isNotEmpty()) {
            selectedMedia = mediaBackStack.removeAt(mediaBackStack.lastIndex)
        } else {
            selectedMedia = null
        }
    }
    var showNotificationPanel by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val alerts by viewModel.alerts.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.startPeriodicEpisodeCheck()
    }

    // Uygulama kapalıyken/arka plandayken gelen bir sistem bildirimine tıklanmışsa
    // (Android intent, iOS bildirim delegate'i, masaüstü tepsi ikonu, web bildirimi),
    // ilgili dizi/film veritabanında (allMedia) belirdiği an detay ekranını otomatik açar.
    val pendingShowId by PendingNotificationNavigation.pendingShowId.collectAsState()
    LaunchedEffect(pendingShowId, allMedia) {
        val showId = pendingShowId ?: return@LaunchedEffect
        val show = allMedia.firstOrNull { it.id == showId }
        if (show != null) {
            selectedMedia = show
            PendingNotificationNavigation.consumed()
        }
        // Henüz allMedia'da yoksa (veri tabanı daha yüklenmediyse) bir sonraki
        // allMedia güncellemesinde bu effect otomatik tekrar dener.
    }

    AppTheme {
        AdaptiveNavigationLayout(
            currentTab = currentTab,
            onTabSelected = { tab ->
                coroutineScope.launch { pagerState.animateScrollToPage(tab.ordinal) }
            },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = currentTab.label,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.2.sp,
                            color = Color.White
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Ayarlar",
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showNotificationPanel = true }) {
                            BadgedBox(
                                badge = {
                                    if (alerts.isNotEmpty()) {
                                        Badge(containerColor = Color.Red) {
                                            Text(
                                                text = alerts.size.toString(),
                                                color = Color.White,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Bildirimler",
                                    tint = Color.White
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DarkSurfaceColor,
                        scrolledContainerColor = Color.Unspecified,
                        navigationIconContentColor = Color.Unspecified,
                        titleContentColor = Color.Unspecified,
                        actionIconContentColor = Color.Unspecified
                    )
                )
            }
        ) { modifier ->
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(DarkBackgroundColor)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (NavigationTab.entries[page]) {
                        NavigationTab.BROWSE -> BrowseScreen(
                            viewModel = viewModel,
                            onMediaClick = openMedia,
                            onNavigateToSearch = { query ->
                                pendingSearchQuery = query
                                coroutineScope.launch { pagerState.animateScrollToPage(NavigationTab.SEARCH.ordinal) }
                            }
                        )
                        NavigationTab.SEARCH -> TmdbSearchScreen(
                            viewModel = viewModel,
                            onMediaClick = openMedia,
                            initialQuery = pendingSearchQuery,
                            onInitialQueryConsumed = { pendingSearchQuery = null }
                        )
                        NavigationTab.UPCOMING -> UpcomingScreen(
                            viewModel = viewModel,
                            onMediaClick = openMedia
                        )
                        NavigationTab.FAVORITES -> FavoritesScreen(
                            viewModel = viewModel,
                            onMediaClick = openMedia
                        )
                    }
                }

                // Sistem geri tuşu/gesture'ı: detay ekranı açıkken drill-down geçmişinde
                // bir önceki karta döner (yalnızca Android'de gerçek bir etkisi var).
                PlatformBackHandler(enabled = selectedMedia != null, onBack = goBackOrClose)

                // Detail sheet overlay
                // NOT: exit animasyonu boyunca gösterilecek içerik için "son gösterilen" öğeyi
                // ayrıca saklıyoruz. selectedMedia null olur olmaz içerik anında kaybolurdu
                // (animasyon hiç oynamadan) — bu yüzden X ile kapatma "aniden" kapanıyordu.
                var lastShownMedia by remember { mutableStateOf<MediaItem?>(null) }
                LaunchedEffect(selectedMedia) {
                    if (selectedMedia != null) lastShownMedia = selectedMedia
                }
                DismissibleOverlay(visible = selectedMedia != null, onDismiss = closeMediaEntirely) {
                    lastShownMedia?.let { media ->
                        DetailSheet(
                            item = media,
                            viewModel = viewModel,
                            onDismiss = closeMediaEntirely,
                            onSimilarItemClick = drillIntoMedia,
                            canGoBack = mediaBackStack.isNotEmpty(),
                            onBack = goBackOrClose
                        )
                    }
                }

                // Notification panel overlay
                DismissibleOverlay(visible = showNotificationPanel, onDismiss = { showNotificationPanel = false }) {
                    NotificationPanel(
                        alerts = alerts,
                        onDismissAlert = { viewModel.dismissAlert(it) },
                        onAlertClick = { alert ->
                            val show = allMedia.firstOrNull { it.id == alert.showId }
                            if (show != null) {
                                openMedia(show)
                                showNotificationPanel = false
                            }
                        },
                        onClose = { showNotificationPanel = false }
                    )
                }

                if (showSettingsDialog) {
                    ApiKeySettingsDialog(viewModel = viewModel, onDismiss = { showSettingsDialog = false })
                }
            }
        }
    }
}

/**
 * Tam ekranı kaplayan, koyu bir scrim üzerinde slayt+solma ile açılıp kapanan overlay iskeleti
 * (detay sayfası ve bildirim paneli aynı davranışı paylaşır). Scrim'e tıklamak [onDismiss]'i
 * tetikler; [visible] false olur olmaz scrim'in tıklamayı tüketmesi durur — aksi hâlde exit
 * animasyonu oynarken (görünmez ama hâlâ orada duran scrim yüzünden) alttaki içerik bir süre
 * tıklanamaz kalırdı.
 */
@Composable
private fun DismissibleOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }),
        exit = fadeOut(animationSpec = tween(180)) + slideOutVertically(
            animationSpec = tween(180),
            targetOffsetY = { it / 4 }
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .then(if (visible) Modifier.clickable(onClick = onDismiss) else Modifier),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(modifier = Modifier.clickable(enabled = false, onClick = {})) {
                content()
            }
        }
    }
}