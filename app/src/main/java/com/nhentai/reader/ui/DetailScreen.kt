package com.nhentai.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nhentai.reader.api.Api
import com.nhentai.reader.api.GalleryDetail
import com.nhentai.reader.api.GallerySummary
import com.nhentai.reader.api.SeriesEntry
import com.nhentai.reader.api.SeriesOutcome
import com.nhentai.reader.api.SeriesRepository
import com.nhentai.reader.api.SeriesResult
import com.nhentai.reader.api.Tag
import com.nhentai.reader.data.FavoritesStore
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    galleryId: Int,
    onBack: () -> Unit,
    onRead: () -> Unit,
    onOpenGallery: (Int) -> Unit,
    onTagClick: (Tag) -> Unit,
) {
    var detail by remember { mutableStateOf<GalleryDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val favStore = remember { FavoritesStore.get(context) }
    val favGalleries by favStore.galleries.collectAsStateWithLifecycle()
    val isFav = detail?.let { d -> favGalleries.any { it.id == d.id } } == true

    LaunchedEffect(galleryId, reloadKey) {
        loading = true
        error = null
        try {
            detail = Api.gallery(galleryId)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("作品详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            detail?.let { d ->
                                favStore.toggleGallery(
                                    GallerySummary(
                                        id = d.id,
                                        englishTitle = d.englishTitle,
                                        japaneseTitle = d.japaneseTitle,
                                        thumbnail = d.thumbnail,
                                        numPages = d.pages.size,
                                        numFavorites = d.numFavorites,
                                        tagIds = d.tags.map { it.id },
                                    )
                                )
                            }
                        },
                        enabled = detail != null
                    ) {
                        Icon(
                            if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFav) "取消收藏" else "收藏",
                            tint = if (isFav) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error != null -> Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { reloadKey++ }) { Text("重试") }
                }
                else -> detail?.let { DetailContent(it, onRead, onOpenGallery, onTagClick) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailContent(
    d: GalleryDetail,
    onRead: () -> Unit,
    onOpenGallery: (Int) -> Unit,
    onTagClick: (Tag) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(Api.thumbUrl(d.thumbnail, d.id))
                .build(),
            contentDescription = d.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.height(16.dp))
        Text(d.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val jp = d.japaneseTitle
        if (!jp.isNullOrBlank() && jp != d.title) {
            Spacer(Modifier.height(6.dp))
            Text(
                jp,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${d.pages.size} 页",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.padding(horizontal = 6.dp))
            Icon(
                Icons.Default.Favorite,
                contentDescription = null,
                modifier = Modifier.padding(end = 4.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${d.numFavorites}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (d.uploadDate > 0) {
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(
                    formatDate(d.uploadDate),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRead,
            enabled = d.pages.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.MenuBook, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text(if (d.pages.isEmpty()) "暂无页面" else "开始阅读（${d.pages.size} 页）")
        }

        // 同系列：按画师自动检索，识别基础标题与集数，列出前后篇与全部集数
        SeriesSection(d, onOpenGallery)

        if (d.tags.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("作品分类", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val grouped = d.tags.groupBy { it.type }
            val orderedTypes = DETAIL_TAG_ORDER.filter { grouped.containsKey(it) } +
                grouped.keys.filter { it !in DETAIL_TAG_ORDER }
            // TAG_TYPES 是 (中文标签, API 类型值)，这里按 API 类型值反查中文分组名
            val labels = TAG_TYPES.associate { (label, value) -> value to label }
            for (type in orderedTypes) {
                val tags = grouped[type].orEmpty()
                if (tags.isEmpty()) continue
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        labels[type] ?: type,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${tags.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tags.forEach { tag ->
                        val shape = RoundedCornerShape(8.dp)
                        Box(
                            Modifier
                                .clip(shape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onTagClick(tag) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "${tag.name} · ${tag.count}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

private fun seriesErrorText(e: Exception): String {
    val m = e.message ?: "加载失败"
    return when {
        m.contains("HTTP 429") || m.contains("Rate limit") -> "站点请求过于频繁（429），请稍后重试"
        m.contains("Unable to resolve host") || m.contains("Failed to connect") ||
            m.contains("timeout", ignoreCase = true) || m.contains("timed out") -> "网络连接失败，无法自动检索同系列作品"
        m.contains("HTTP 403") -> "接口暂时拒绝访问（403），请稍后重试"
        else -> m
    }
}

@Composable
private fun SeriesSection(d: GalleryDetail, onOpenGallery: (Int) -> Unit) {
    var outcome by remember(d.id) { mutableStateOf<SeriesOutcome?>(null) }
    var failure by remember(d.id) { mutableStateOf<String?>(null) }
    var attempt by remember(d.id) { mutableIntStateOf(0) }

    LaunchedEffect(d.id, attempt) {
        outcome = null
        failure = null
        try {
            outcome = SeriesRepository.find(d)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            failure = seriesErrorText(e)
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(18.dp))
        Text("同系列作品", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        val o = outcome
        when {
            failure != null -> {
                Text(
                    "自动检索失败：${failure}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = {
                    SeriesRepository.clearCache()
                    attempt++
                }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                    Text("重新检索")
                }
            }
            o == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "正在自动检索同系列的前后篇…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            o is SeriesOutcome.Unavailable -> Text(
                o.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            o is SeriesOutcome.Empty -> Text(
                o.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            o is SeriesOutcome.Found -> FoundSeries(o.result, onOpenGallery)
        }
    }
}

@Composable
private fun FoundSeries(r: SeriesResult, onOpenGallery: (Int) -> Unit) {
    if (r.entries.size <= 1 && r.compilations.isEmpty()) {
        Text(
            "没有找到其他同系列作品（仅识别到当前这一本）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(Modifier.fillMaxWidth()) {
        Text(
            "系列：${r.baseTitle}" + if (r.artistName.isNotBlank()) " · ${r.artistName}" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val showEntries = r.entries.isNotEmpty() && (r.entries.size > 1 || r.currentIsCompilation || r.compilations.isNotEmpty())
        if (r.entries.size > 1) {
            if (r.currentIsCompilation) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "当前是合集/总集篇，不参与单本的前后篇排序。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val prev = r.previous
                val next = r.next
                OutlinedButton(
                    onClick = { prev?.let { onOpenGallery(it.gallery.id) } },
                    enabled = prev != null,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (prev != null) "← 上一本 · ${prev.episodeLabel}" else "← 上一本 · 无",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
                Button(
                    onClick = { next?.let { onOpenGallery(it.gallery.id) } },
                    enabled = next != null,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (next != null) "下一本 · ${next.episodeLabel} →" else "下一本 · 无 →",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (showEntries) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (r.currentIsCompilation) "同系列单行本" else "全部单行本") + "（${r.entries.size}）",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "共 ${r.matchedReleases} 个发行版本",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            r.entries.forEach { entry ->
                SeriesRow(entry, onOpenGallery)
                Spacer(Modifier.height(6.dp))
            }
        }
        if (r.compilations.isNotEmpty()) {
            if (showEntries) Spacer(Modifier.height(6.dp))
            Text(
                "合集 / 总集篇（不参与前后篇排序）",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            r.compilations.forEach { entry ->
                SeriesRow(entry, onOpenGallery)
                Spacer(Modifier.height(6.dp))
            }
        }
        Text(
            "按标题中的集数自动排序；同一集有多种翻译或扫图时只展示一个版本，可打开其他版本查看。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SeriesRow(entry: SeriesEntry, onOpenGallery: (Int) -> Unit) {
    val g = entry.gallery
    val bg = if (entry.isCurrent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .clickable { onOpenGallery(g.id) }
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(Api.thumbUrl(g.thumbnail, g.id))
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(46.dp)
                    .height(62.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.episodeLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (entry.isCurrent) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "当前",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${g.numPages} 页",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    g.displayTitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    entry.language + if (entry.versions > 1) " · ${entry.versions} 个版本" else " · 1 个版本",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatDate(unixSeconds: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fmt.timeZone = TimeZone.getDefault()
    return fmt.format(Date(unixSeconds * 1000L))
}
