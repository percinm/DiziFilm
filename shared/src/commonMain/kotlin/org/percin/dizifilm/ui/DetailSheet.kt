package org.percin.dizifilm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.percin.dizifilm.domain.AlternativeTitlesInfo
import org.percin.dizifilm.domain.DetailExtras
import org.percin.dizifilm.util.daysUntil
import org.percin.dizifilm.util.formatDisplayDate
import org.percin.dizifilm.util.formatRelativeDate
import org.percin.dizifilm.domain.Episode
import org.percin.dizifilm.domain.MediaItem
import org.percin.dizifilm.domain.MediaType
import org.percin.dizifilm.domain.isUpcomingMovie
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/** "Önceki izlenmemiş bölümleri de işaretle mi?" onay diyaloğu için bekleyen aksiyon. */
private data class PendingWatchConfirmation(
    val message: String,
    val onMarkAllPrevious: () -> Unit,
    val onMarkOnlyThis: () -> Unit
)

/** Takibi bırakmadan önce kullanıcıdan onay almak için kullanılan paylaşılan diyalog. */
@Composable
fun UntrackConfirmDialog(
    item: MediaItem,
    viewModel: MainViewModel,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = DarkSurfaceColor,
        title = { Text("Takibi Bırak", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "\"${item.title}\" takibini bırakmak istediğinize emin misiniz? İzleme ilerlemeniz saklanacak ama artık yeni bölüm bildirimleri almayacaksınız.",
                color = Color.LightGray,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(onClick = {
                viewModel.toggleTracking(item.id)
                onClose()
            }) {
                Text("Takibi Bırak", color = DarkTertiaryColor, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) {
                Text("Vazgeç", color = Color.Gray)
            }
        }
    )
}


/** Bir içeriğin orijinal adını ve tüm alternatif adlarını satır satır listeleyen diyalog. */
@Composable
private fun AllTitlesDialog(
    info: AlternativeTitlesInfo,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurfaceColor,
        title = { Text("Tüm Adlar", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                info.originalTitle?.let { original ->
                    item {
                        Column(modifier = Modifier.padding(bottom = 10.dp)) {
                            Text("Orijinal ad", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                original,
                                fontSize = 14.sp,
                                fontStyle = FontStyle.Italic,
                                color = Color.White
                            )
                        }
                        HorizontalDivider(color = DarkSurfaceVariantColor)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
                items(info.alternativeTitles) { title ->
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        color = Color.LightGray,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat", color = DarkPrimaryColor, fontWeight = FontWeight.Bold)
            }
        }
    )
}


@Composable
private fun SimilarSectionTitle(text: String) {
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.sp,
        color = Color.LightGray
    )
    Spacer(modifier = Modifier.height(10.dp))
}

/** Başlığıyla birlikte benzer içerik satırı; [items] boşsa hiçbir şey göstermez. */
@Composable
private fun SimilarItemsRow(
    title: String,
    items: List<MediaItem>,
    mediaById: Map<Long, MediaItem>,
    importingIds: Set<Long>,
    onAdd: (MediaItem) -> Unit,
    onUntrack: (MediaItem) -> Unit,
    onClick: (MediaItem) -> Unit
) {
    if (items.isEmpty()) return
    SimilarSectionTitle(title)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { similar ->

            Box(modifier = Modifier.width(110.dp)) {
                TmdbPosterCard(
                    item = similar,
                    localItem = mediaById[similar.id],
                    isImporting = similar.id in importingIds,
                    onAdd = { onAdd(similar) },
                    onUntrack = { onUntrack(similar) },
                    onClick = { onClick(similar) }
                )
            }
        }
    }
}

@Composable
fun DetailSheet(
    item: MediaItem,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onSimilarItemClick: (MediaItem) -> Unit = {},
    canGoBack: Boolean = false,
    onBack: () -> Unit = {}
) {
    val episodesMap by viewModel.episodesCache.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    val importingIds by viewModel.importingIds.collectAsState()

    val mediaById = remember(allMedia) { allMedia.associateBy { it.id } }
    val currentItem = mediaById[item.id] ?: item
    val isImported = item.id in mediaById
    val isImporting = currentItem.id in importingIds

    // Arka plan görseli ile orijinal/alternatif adlar tek istekle gelir ve kaydedilmez. Yüklenirken
    // iskelet, veri yoksa boşluk gösterilir; ayrılan alan hep aynı kaldığı için içerik kaymaz.
    var extras by remember(currentItem.id) { mutableStateOf(DetailExtras()) }
    var isLoadingExtras by remember(currentItem.id) { mutableStateOf(true) }
    LaunchedEffect(currentItem.id) {
        isLoadingExtras = true
        extras = viewModel.fetchDetailExtras(currentItem)
        isLoadingExtras = false
    }
    val alternativeTitles = extras.titles

    // "Benzer İçerikler" — TMDB'nin önerisi, kaydedilmez. isLoadingSimilar sayesinde veri
    // gelene kadar bir iskelet (shimmer) gösterip aynı yüksekliği baştan ayırıyoruz — aksi
    // hâlde bölüm birden ekrana "zıplayıp" alttaki içeriği kaydırıyordu. Veri yoksa da
    // tamamen kaybolmak yerine küçük bir boşluk bırakıyoruz, ani bir sıçrama olmasın diye.
    var similarItems by remember(currentItem.id) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var isLoadingSimilar by remember(currentItem.id) { mutableStateOf(true) }
    LaunchedEffect(currentItem.id) {
        isLoadingSimilar = true
        similarItems = viewModel.fetchSimilar(currentItem)
        isLoadingSimilar = false
    }
    var pendingUntrackSimilar by remember(currentItem.id) { mutableStateOf<MediaItem?>(null) }
    // Benzerleri "listende olmayanlar" / "listende olanlar" diye ayır (takip edilenler = listede).
    val (ownedSimilarItems, newSimilarItems) = remember(similarItems, mediaById) {
        similarItems.partition { mediaById[it.id]?.isTracking == true }
    }

    var showAllTitlesDialog by remember(currentItem.id) { mutableStateOf(false) }

    if (showAllTitlesDialog) {
        AllTitlesDialog(info = alternativeTitles, onDismiss = { showAllTitlesDialog = false })
    }

    // Dizi henüz takip listesinde değilse bölümlerini kaydetmeden TMDB'den önizle
    var previewEpisodes by remember(currentItem.id) { mutableStateOf<List<Episode>>(emptyList()) }
    var isLoadingPreview by remember(currentItem.id) { mutableStateOf(false) }

    LaunchedEffect(currentItem.id, isImported) {
        if (!isImported && currentItem.type == MediaType.TV_SHOW) {
            isLoadingPreview = true
            previewEpisodes = viewModel.fetchPreviewEpisodes(currentItem)
            isLoadingPreview = false
        }
    }

    // Takip listesine yeni eklenmiş bir dizinin bölümleri veritabanına henüz yansımamış
    // olabilir (kısa bir an); bu durumda boş göstermek yerine zaten elimizdeki önizlemeye düş.
    val episodes = if (isImported) {
        episodesMap[currentItem.id]?.takeIf { it.isNotEmpty() } ?: previewEpisodes
    } else {
        previewEpisodes
    }

    // Önizleme zaten başarıyla çekilmişse, takibe eklerken TMDB'ye tekrar gitmemek için kullanılır.
    val knownEpisodesForImport: List<Episode>? =
        if (currentItem.type == MediaType.TV_SHOW && !isLoadingPreview && previewEpisodes.isNotEmpty()) {
            previewEpisodes
        } else {
            null
        }

    // Sezon listesi ve sezona göre gruplama, her recompose'da yeniden hesaplanmasın diye önbelleğe alınır.
    val seasons = remember(episodes) { episodes.map { it.season }.distinct().sorted() }
    val episodesBySeason = remember(episodes) { episodes.groupBy { it.season } }

    // "Devam Et" CTA'sı için sıradaki (izlenmemiş) ilk bölüm.
    val nextEpisodeToWatch = remember(episodes, currentItem.type) {
        if (currentItem.type == MediaType.TV_SHOW) {
            episodes.firstOrNull { !it.isWatched }
        } else {
            null
        }
    }

    // Bölüm listesinde sadece izlenmemişleri gösterme filtresi
    var showOnlyUnwatched by remember(currentItem.id) { mutableStateOf(false) }

    // İlk açılışta "kaldığım yer"i içeren sezonu otomatik genişlet
    var expandedSeasons by remember(currentItem.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var hasAutoExpanded by remember(currentItem.id) { mutableStateOf(false) }

    LaunchedEffect(episodes) {
        if (!hasAutoExpanded && episodes.isNotEmpty()) {
            // Son izlenenin bir sonraki bölümü; hiç izlenmediyse ilk, hepsi izlendiyse son bölüm.
            val resumeIndex = (episodes.indexOfLast { it.isWatched } + 1).coerceAtMost(episodes.lastIndex)
            expandedSeasons = setOf(episodes[resumeIndex].season)
            hasAutoExpanded = true
        }
    }

    // "Önceki izlenmemiş bölümleri de işaretle mi?" onay diyaloğu için bekleyen aksiyon
    var pendingConfirmation by remember(currentItem.id) { mutableStateOf<PendingWatchConfirmation?>(null) }

    // Takibi bırakma onayı bekleniyor mu?
    var showUntrackConfirm by remember(currentItem.id) { mutableStateOf(false) }

    fun setWatched(target: List<Episode>, watched: Boolean) {
        viewModel.setEpisodesWatched(currentItem, target.map { it.id }, watched, knownEpisodesForImport)
        pendingConfirmation = null
    }

    /** [target] izlendi yapılırken öncesinde izlenmemiş bölüm ([prior]) kaldıysa önce kullanıcıya sorar. */
    fun markWatched(target: List<Episode>, prior: List<Episode>, targetName: String) {
        if (prior.isEmpty()) {
            setWatched(target, true)
        } else {
            pendingConfirmation = PendingWatchConfirmation(
                message = "Bu $targetName önce izlenmemiş ${prior.size} bölüm var. Onlar da izlendi olarak işaretlensin mi?",
                onMarkAllPrevious = { setWatched(prior + target, true) },
                onMarkOnlyThis = { setWatched(target, true) }
            )
        }
    }

    fun onEpisodeCheckedChange(ep: Episode, checked: Boolean) {
        if (checked) {
            markWatched(listOf(ep), episodes.takeWhile { it.id != ep.id }.filter { !it.isWatched }, "bölümden")
        } else {
            setWatched(listOf(ep), false)
        }
    }

    fun onSeasonCheckedChange(season: Int, seasonEpisodes: List<Episode>, checked: Boolean) {
        if (checked) {
            markWatched(seasonEpisodes, episodes.filter { it.season < season && !it.isWatched }, "sezondan")
        } else {
            setWatched(seasonEpisodes, false)
        }
    }

    // Liste en üstteyken aşağı kaydırmaya/sürüklemeye devam edilirse sheet'i kapatmak için.
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val sheetOffsetY = remember { Animatable(0f) }
    val density = LocalDensity.current
    // Parmak bırakıldığında sheet'in kapanması için gereken minimum sürükleme mesafesi.
    val dismissThresholdPx = with(density) { 100.dp.toPx() }
    // Liste fling'i en üste ulaştığında artakalan aşağı yönlü hız bunu aşarsa sheet hemen kapanır.
    val flingDismissVelocityPx = with(density) { 600.dp.toPx() }

    val nestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Sadece gerçek kullanıcı girdisi (parmak/tekerlek) sheet'i sürükler. Listenin kendi
                // fling animasyonunun (SideEffect) kareleri sheet'i çekerse, fling sınırda durmaz,
                // tüm doğal yavaşlaması boyunca (1-2 sn) sürer; bu sürede sheet ekran dışına kayıp
                // "kapanmış" görünür ama kapanma kararı (isScrollInProgress) gecikir ve görünmez
                // scrim dokunuşları yutar. Fling artığı onPostFling'de tek seferde ele alınıyor.
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (available.y > 0f && atTop) {
                    // Üst sınır yok: kullanıcı parmağını/tekerleği ne kadar aşağı çekerse sheet de o
                    // kadar takip etsin; kapanma kararı aşağıdaki LaunchedEffect'te, kaydırma tamamen
                    // durduğunda ulaşılan mesafeye bakılarak veriliyor.
                    coroutineScope.launch {
                        sheetOffsetY.snapTo((sheetOffsetY.value + available.y).coerceAtLeast(0f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    coroutineScope.launch {
                        sheetOffsetY.snapTo((sheetOffsetY.value + available.y).coerceAtLeast(0f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                // Sheet zaten aşağı çekilmişse (dokunmatik sürükleme parmak kalkarken fling'e
                // dönüşmüşse), bu hızı tamamen tüketip listenin KENDİ fling animasyonunu
                // (doğal yavaşlaması 1-2 saniye sürebilir) çalıştırmasını engelliyoruz. Aksi hâlde
                // isScrollInProgress fling boyunca true kalır, kapanma kararı gecikir ve o süre
                // boyunca görünmez scrim kartlara giden dokunuşları yutmaya devam eder.
                // Kapanma kararını da burada, parmak kalkar kalkmaz anında veriyoruz.
                if (sheetOffsetY.value > 0f) {
                    if (sheetOffsetY.value >= dismissThresholdPx || available.y > 0f) {
                        onDismiss()
                    } else {
                        sheetOffsetY.animateTo(0f, animationSpec = tween(200))
                    }
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // Hızlı bir fling listeyi en üste kadar getirip hâlâ aşağı yönlü hız artırdıysa
                // ("momentle kapanma"), sheet'i beklemeden, anında kapat.
                if (available.y > flingDismissVelocityPx) {
                    onDismiss()
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // Dokunmatikte sürükleme "fling" ile biter, masaüstünde fare tekerleğiyle kaydırmada ise
    // fling üretilmez — kısa, ardı ardına gelen tekerlek hareketleri olur. Kapanma kararını tek bir
    // yerden, kaydırma tamamen durduğunda (isScrollInProgress false olduğunda) veriyoruz; böylece hem
    // dokunmatik sürükleme hem de fare tekerleği aynı şekilde kapatabiliyor. collectLatest + kısa bir
    // gecikme sayesinde art arda gelen tekerlek hareketleri arasında sheet erken geri sıçramıyor.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collectLatest { inProgress ->
                if (!inProgress && sheetOffsetY.value > 0f) {
                    delay(150.milliseconds)
                    if (sheetOffsetY.value >= dismissThresholdPx) {
                        onDismiss()
                    } else {
                        sheetOffsetY.animateTo(0f, animationSpec = tween(200))
                    }
                }
            }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .offset { IntOffset(0, sheetOffsetY.value.roundToInt()) }
            .nestedScroll(nestedScrollConnection)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        color = DarkSurfaceColor
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BackdropImage(
                backdropUrl = extras.backdropUrl,
                isLoading = isLoadingExtras,
                backgroundColor = DarkSurfaceColor,
                modifier = Modifier.fillMaxWidth().height(210.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp)
            ) {
                item { Spacer(modifier = Modifier.height(100.dp)) }

                item {
                    // Poster geniş backdrop'un alt kenarına biner (poster-öncelikli, "afiş" hissi),
                    // metin bloğu ise alt hizalı olduğu için okunaklı, koyu zeminde kalır.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PosterImage(
                            item = currentItem,
                            modifier = Modifier.width(100.dp).height(150.dp)
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentItem.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            // Orijinal ad yüklenirken veya yoksa da aynı yükseklik ayrılsın diye
                            // (veri varsa görünsün, yoksa "biraz boşluk" kalsın) her durumda
                            // aynı toplam alan kaplanıyor.
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (isLoadingExtras) {
                                    ShimmerBox(
                                        modifier = Modifier
                                            .fillMaxWidth(0.5f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                } else if (alternativeTitles.originalTitle != null) {
                                    Text(
                                        text = alternativeTitles.originalTitle,
                                        fontSize = 13.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = Color.LightGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = currentItem.type.label,
                                    color = if (currentItem.type == MediaType.MOVIE) DarkSecondaryColor else DarkPrimaryColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(Icons.Default.Star, contentDescription = null, tint = ratingColor(currentItem.rating), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "${currentItem.rating} / 10", color = ratingColor(currentItem.rating), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = formatDisplayDate(currentItem.releaseDate), color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                }

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .height(24.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        when {
                            isLoadingExtras -> {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                            alternativeTitles.alternativeTitles.isNotEmpty() -> {
                                // Adlar Latin harfliler başta olacak şekilde zaten sıralı geliyor
                                // (bkz. sortLatinFirst); satır tek satırda kesilir, tamamı ⋯ ile açılır.
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showAllTitlesDialog = true },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Diğer adları: " + alternativeTitles.alternativeTitles.take(5).joinToString(" · "),
                                        fontSize = 11.sp,
                                        color = Color.Gray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        Icons.Default.MoreHoriz,
                                        contentDescription = "Tüm adları göster",
                                        tint = Color.Gray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

            if (currentItem.type == MediaType.TV_SHOW && episodes.isNotEmpty()) {
                item {
                    val watchedTotal = episodes.count { it.isWatched }
                    val percent = (watchedTotal * 100) / episodes.size
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Genel İlerleme", fontSize = 12.sp, color = Color.Gray)
                        Text("$watchedTotal/${episodes.size} bölüm (%$percent)", fontSize = 12.sp, color = Color.LightGray, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { watchedTotal.toFloat() / episodes.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = DarkPrimaryColor,
                        trackColor = DarkSurfaceVariantColor
                    )
                }
            }

            if (isImported && nextEpisodeToWatch != null) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(DarkPrimaryColor.copy(alpha = 0.14f))
                            .border(1.dp, DarkPrimaryColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .clickable { onEpisodeCheckedChange(nextEpisodeToWatch, true) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(DarkPrimaryColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkSurfaceColor, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("DEVAM ET", color = DarkPrimaryColor, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Sezon ${nextEpisodeToWatch.season} · Bölüm ${nextEpisodeToWatch.number} — ${nextEpisodeToWatch.title}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isImported) {
                        Button(
                            onClick = { viewModel.toggleFavorite(currentItem.id) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (currentItem.isFavorite) Color.Red.copy(alpha = 0.2f) else DarkSurfaceVariantColor
                            )
                        ) {
                            Icon(
                                imageVector = if (currentItem.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                tint = if (currentItem.isFavorite) Color.Red else Color.LightGray
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (currentItem.isFavorite) "Favorilerde" else "Favoriye Ekle",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = {
                                if (currentItem.isTracking) showUntrackConfirm = true else viewModel.toggleTracking(currentItem.id)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (currentItem.isTracking) DarkPrimaryColor.copy(alpha = 0.2f) else DarkSurfaceVariantColor
                            )
                        ) {
                            Icon(
                                imageVector = if (currentItem.isTracking) Icons.Default.CheckCircle else Icons.Default.Add,
                                contentDescription = null,
                                tint = if (currentItem.isTracking) DarkPrimaryColor else Color.LightGray
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (currentItem.isTracking) "Takip Ediliyor" else "Takip Et",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }

                        // Çıkmış filmlerde bildirilecek bir şey kalmadığı için çan gösterilmez.
                        if (currentItem.type == MediaType.TV_SHOW || currentItem.isUpcomingMovie()) {
                            IconButton(
                                onClick = { viewModel.toggleNotifications(currentItem.id) },
                                modifier = Modifier.background(DarkSurfaceVariantColor, CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (currentItem.muteNotifications) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                                    contentDescription = if (currentItem.muteNotifications) "Bildirimleri aç" else "Bildirimleri sessize al",
                                    tint = if (currentItem.muteNotifications) Color.Gray else DarkPrimaryColor
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { viewModel.importFromTmdb(currentItem, knownEpisodesForImport) },
                            enabled = !isImporting,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkPrimaryColor)
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ekleniyor...", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Takip Listeme Ekle", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Özet", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = currentItem.overview.ifBlank { "Bu içerik için özet bilgisi bulunmuyor." },
                    fontSize = 14.sp,
                    color = Color.LightGray,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
            }

            if (currentItem.type == MediaType.MOVIE) {
                item {
                    Text("İzleme Durumu", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkSurfaceVariantColor)
                            .clickable(enabled = !isImporting) {
                                viewModel.setMovieWatched(currentItem, !currentItem.movieWatched)
                            }
                            .padding(12.dp)
                    ) {
                        Checkbox(
                            checked = currentItem.movieWatched,
                            onCheckedChange = null,
                            enabled = !isImporting,
                            colors = CheckboxDefaults.colors(checkedColor = DarkSecondaryColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Bu filmi izledim", color = Color.White, fontWeight = FontWeight.SemiBold)
                        if (isImporting) {
                            Spacer(modifier = Modifier.width(8.dp))
                            CircularProgressIndicator(color = DarkPrimaryColor, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                    }
                    if (!isImported) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "İşaretlediğinizde otomatik olarak takip listenize eklenir.",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bölümler (${episodes.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.toggleable(
                                value = showOnlyUnwatched,
                                onValueChange = { showOnlyUnwatched = it }
                            )
                        ) {
                            Text("Sadece izlenmemiş", color = Color.Gray, fontSize = 11.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = showOnlyUnwatched,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = DarkPrimaryColor
                                )
                            )
                        }
                    }
                }

                if (isLoadingPreview) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = DarkPrimaryColor, modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (episodes.isEmpty()) {
                    item {
                        Text("Bölüm bilgisi bulunmuyor.", color = Color.Gray, fontSize = 14.sp)
                    }
                } else {
                    if (!isImported) {
                        item {
                            Text(
                                "Bir bölümü izlediğinizi işaretlediğinizde otomatik olarak takip listenize eklenir.",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    seasons.forEach { season ->
                        val seasonEpisodes = episodesBySeason[season] ?: emptyList()
                        val isExpanded = season in expandedSeasons
                        val watchedCount = seasonEpisodes.count { it.isWatched }
                        val seasonFullyWatched = seasonEpisodes.isNotEmpty() && watchedCount == seasonEpisodes.size

                        // Sezonun son bölümü henüz yayınlanmamışsa (tarih bugün veya ileri bir
                        // tarihse), başlıkta "Son bölüm: X gün sonra" bilgisini göstermek için.
                        val lastEpisodeAirDate = seasonEpisodes.maxByOrNull { it.number }?.airDate.orEmpty()
                        val daysUntilLastEpisode = daysUntil(lastEpisodeAirDate)
                        val lastEpisodeNotAiredYet = daysUntilLastEpisode != null && daysUntilLastEpisode >= 0

                        item(key = "season-$season", contentType = "season_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DarkSurfaceVariantColor)
                                    .clickable {
                                        expandedSeasons = if (isExpanded) {
                                            expandedSeasons - season
                                        } else {
                                            expandedSeasons + season
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val chevronRotation by animateFloatAsState(
                                    targetValue = if (isExpanded) 90f else 0f,
                                    label = "chevronRotation"
                                )
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = if (isExpanded) "Daralt" else "Genişlet",
                                    tint = Color.LightGray,
                                    modifier = Modifier.rotate(chevronRotation)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$season. Sezon",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DarkPrimaryColor
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "($watchedCount/${seasonEpisodes.size})",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )

                                Spacer(modifier = Modifier.weight(1f))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.toggleable(
                                        value = seasonFullyWatched,
                                        enabled = !isImporting,
                                        onValueChange = { onSeasonCheckedChange(season, seasonEpisodes, it) }
                                    )
                                ) {
                                    Checkbox(
                                        checked = seasonFullyWatched,
                                        onCheckedChange = null, // Row'daki toggleable yönetiyor, çift tetiklemeyi önler
                                        enabled = !isImporting,
                                        colors = CheckboxDefaults.colors(checkedColor = DarkPrimaryColor)
                                    )
                                    Text("Tüm Sezon", color = Color.LightGray, fontSize = 11.sp)
                                }
                            }

                            if (lastEpisodeNotAiredYet) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Son bölüm: ${formatRelativeDate(lastEpisodeAirDate)}",
                                    fontSize = 11.sp,
                                    color = DarkSecondaryColor,
                                    modifier = Modifier.padding(start = 28.dp)
                                )
                            }
                            }
                        }

                        if (isExpanded) {
                            val visibleEpisodes = if (showOnlyUnwatched) {
                                seasonEpisodes.filter { !it.isWatched }
                            } else {
                                seasonEpisodes
                            }

                            if (visibleEpisodes.isEmpty()) {
                                item(key = "season-$season-empty") {
                                    Text(
                                        text = "Bu sezonda izlenmemiş bölüm yok.",
                                        color = Color.Gray,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(start = 16.dp, top = 6.dp)
                                    )
                                }
                            } else {
                                items(visibleEpisodes, key = { "ep-${it.id}" }, contentType = { "episode" }) { ep ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, start = 16.dp)
                                        .background(DarkSurfaceColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = ep.isWatched,
                                        onCheckedChange = { onEpisodeCheckedChange(ep, it) },
                                        enabled = !isImporting,
                                        colors = CheckboxDefaults.colors(checkedColor = DarkPrimaryColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Bölüm ${ep.number}: ${ep.title}",
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Text(text = formatRelativeDate(ep.airDate), color = Color.Gray, fontSize = 11.sp)
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }

            item {
                // Yüklenirken bir iskelet (aynı yüksekliği baştan ayırır — birden ekrana
                // "zıplayıp" alttaki içeriği kaydırmasın diye), veri yoksa küçük bir boşluk.
                // Benzer içerikler iki bölüme ayrılır: önce listende OLMAYANLAR (keşfetmek için),
                // altında listende OLANLAR. "Listende" = takip edilenler (kartın ✓/+ durumuyla aynı).
                when {
                    isLoadingSimilar -> {
                        SimilarSectionTitle("BENZER İÇERİKLER")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(3) {
                                ShimmerPosterCard(modifier = Modifier.width(110.dp))
                            }
                        }
                    }
                    else -> {
                        listOf(
                            "BENZER İÇERİKLER" to newSimilarItems,
                            "LİSTENDEKİ BENZER İÇERİKLER" to ownedSimilarItems
                        ).forEach { (title, items) ->
                            SimilarItemsRow(
                                title = title,
                                items = items,
                                mediaById = mediaById,
                                importingIds = importingIds,
                                onAdd = { viewModel.importFromTmdb(it) },
                                onUntrack = { pendingUntrackSimilar = it },
                                onClick = onSimilarItemClick
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }

            // Sürükleme tutamacı, kaydırma çubuğu ve kapat butonu LazyColumn'dan SONRA
            // eklenir; Box içinde sonradan eklenen öğe önde durur, böylece bunlar listenin
            // üzerine biner ve liste onların dokunma alanını "çalmaz" (masaüstünde X'in
            // tıklanamaması buydu). Kaydırma çubuğu X'ten ÖNCE eklenir ki X hep en üstte kalsın.
            }

            PlatformVerticalScrollbar(
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp, horizontal = 2.dp)
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.4f))
            )

            // "Benzer İçerikler"den karttan karta geçildiyse, geri dönmek için sol üstte bir
            // ok butonu — tüm platformlarda çalışır (Android'de ayrıca sistem geri tuşu/gesture'ı
            // da aynı işi yapar, ama diğer platformlarda bu buton olmadan geri gitme yolu yoktu).
            if (canGoBack) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 14.dp, start = 10.dp)
                        .size(32.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 10.dp)
                    .size(32.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }

    pendingConfirmation?.let { confirmation ->
        AlertDialog(
            onDismissRequest = { pendingConfirmation = null },
            containerColor = DarkSurfaceColor,
            title = { Text("Önceki Bölümler", color = Color.White, fontSize = 18.sp) },
            text = { Text(confirmation.message, color = Color.LightGray, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = confirmation.onMarkAllPrevious) {
                    Text("Hepsini İşaretle", color = DarkPrimaryColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = confirmation.onMarkOnlyThis) {
                    Text("Sadece Bunu", color = Color.Gray)
                }
            }
        )
    }

    if (showUntrackConfirm) {
        UntrackConfirmDialog(currentItem, viewModel, onClose = { showUntrackConfirm = false })
    }

    pendingUntrackSimilar?.let { similar ->
        UntrackConfirmDialog(similar, viewModel, onClose = { pendingUntrackSimilar = null })
    }
}
