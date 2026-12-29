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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nhentai.reader.api.Api
import com.nhentai.reader.api.GallerySummary
import com.nhentai.reader.api.Tag
import com.nhentai.reader.data.FavoritesStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale

val SORTS: List<Pair<String, String>> = listOf(
    "最新" to "date",
    "最热" to "popular",
    "今日热门" to "popular-today",
    "本周热门" to "popular-week",
    "本月热门" to "popular-month",
)

/** 与 nhentai 原站一致的七类标签，供搜索筛选与详情页分类共用。 */
val TAG_TYPES: List<Pair<String, String>> = listOf(
    "标签" to "tag",
    "语言" to "language",
    "作者" to "artist",
    "原作" to "parody",
    "人物" to "character",
    "社团" to "group",
    "分类" to "category",
)

/** 详情页展示顺序：作者、社团、原作、人物、语言、分类、标签。 */
val DETAIL_TAG_ORDER: List<String> = listOf("artist", "group", "parody", "character", "language", "category", "tag")

fun sortLabel(value: String): String = SORTS.firstOrNull { it.second == value }?.first ?: value

fun tagTypeLabel(type: String): String = TAG_TYPES.firstOrNull { it.second == type }?.first ?: type

private fun formatCount(n: Int): String = if (n >= 10000) {
    String.format(Locale.US, "%.1fw", n / 10000f)
} else n.toString()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onOpenGallery: (Int) -> Unit,
    vm: SearchViewModel = viewModel(),
    onBack: (() -> Unit)? = null,
    pageTitle: String? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var showPicker by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        if (onBack != null) {
            // 标签结果页有自己的返回栈入口和标题，不覆盖原搜索页的列表与滚动位置。
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回上一页")
                }
                Text(
                    pageTitle ?: "标签检索",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.input,
                onValueChange = vm::setInput,
                modifier = Modifier.weight(1f),
                placeholder = { Text("搜索标题、标签，或 tag:...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.input.isNotEmpty()) {
                        IconButton(onClick = { vm.setInput("") }) {
                            Icon(Icons.Default.Close, contentDescription = "清空")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    vm.submit()
                })
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = { showPicker = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                Text("分类筛选")
            }
            Spacer(Modifier.width(8.dp))
            Box {
                OutlinedButton(onClick = { showSort = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("排序：${sortLabel(state.sort)}")
                }
                DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                    SORTS.forEach { (label, value) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                showSort = false
                                vm.setSort(value)
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (state.total > 0) "共 ${state.total} 部" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state.tags.isNotEmpty() || state.excludedTags.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.tags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { vm.removeTag(tag) },
                        label = { Text(tag.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            Icon(Icons.Default.Close, contentDescription = "移除", Modifier.size(16.dp))
                        }
                    )
                }
                state.excludedTags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { vm.removeExcludedTag(tag) },
                        label = { Text("排除 · ${tag.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            Icon(Icons.Default.Close, contentDescription = "移除排除标签 ${tag.name}", Modifier.size(16.dp))
                        },
                        colors = InputChipDefaults.inputChipColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            labelColor = MaterialTheme.colorScheme.onErrorContainer,
                            trailingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            when {
                state.loading && state.items.isEmpty() ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.error != null && state.items.isEmpty() ->
                    Column(
                        Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(state.error ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = vm::refresh) { Text("重试") }
                    }
                state.items.isEmpty() ->
                    Text(
                        "没有找到相关作品",
                        Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(state.items, key = { _, g -> g.id }) { index, g ->
                        GalleryCard(g, index, onClick = { onOpenGallery(g.id) })
                    }
                    if (state.error != null) {
                        item(span = { GridItemSpan(2) }) {
                            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        state.error ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    TextButton(onClick = vm::loadMore) { Text("重试加载") }
                                }
                            }
                        }
                    } else if (state.page < state.numPages) {
                        item(span = { GridItemSpan(2) }) {
                            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                if (state.loadingMore) {
                                    CircularProgressIndicator(Modifier.size(28.dp))
                                } else {
                                    TextButton(onClick = vm::loadMore) { Text("加载更多") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        TagPickerSheet(
            selected = state.tags,
            excluded = state.excludedTags,
            onToggle = vm::toggleTag,
            onToggleExcluded = vm::toggleExcludedTag,
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
fun GalleryCard(g: GallerySummary, seed: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(Api.thumbUrl(g.thumbnail, seed))
                    
                    .build(),
                contentDescription = g.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Column(Modifier.padding(8.dp)) {
                Text(
                    g.displayTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${g.numPages} 页",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        formatCount(g.numFavorites),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagPickerSheet(
    selected: List<Tag>,
    excluded: List<Tag>,
    onToggle: (Tag) -> Unit,
    onToggleExcluded: (Tag) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val favStore = remember { FavoritesStore.get(context) }
    val favTags by favStore.tags.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        var query by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("tag") }
        var tags by remember { mutableStateOf<List<Tag>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(query, type) {
            error = null
            if (type == "favorites") {
                loading = false
                tags = emptyList()
                return@LaunchedEffect
            }
            loading = true
            try {
                tags = if (query.isBlank()) {
                    Api.tagsByType(type, "popular", 1, 40)
                } else {
                    delay(250)
                    Api.autocompleteTags(query, type)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                error = e.message ?: "加载失败"
                tags = emptyList()
            }
            loading = false
        }

        val shownTags = if (type == "favorites") {
            val q = query.trim()
            favTags.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
        } else {
            tags
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("按分类筛选", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "点条目或复选框加入正面标签；点“排除”则不要这类作品。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索标签、作者、人物等") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = type == "favorites",
                        onClick = { type = "favorites" },
                        label = { Text("我的收藏") },
                        leadingIcon = {
                            Icon(Icons.Default.Star, contentDescription = null, Modifier.size(16.dp))
                        }
                    )
                }
                items(TAG_TYPES) { (label, value) ->
                    FilterChip(selected = type == value, onClick = { type = value }, label = { Text(label) })
                }
            }
            Spacer(Modifier.height(8.dp))
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
            if (loading && shownTags.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            if (!loading && error == null && shownTags.isEmpty()) {
                Text(
                    if (type == "favorites") "还没有收藏的标签，点击标签右侧的 ☆ 即可收藏"
                    else "没有找到相关标签",
                    Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(shownTags, key = { it.id }) { tag ->
                    val isSel = selected.any { it.id == tag.id }
                    val isExcluded = excluded.any { it.id == tag.id }
                    val isFav = favTags.any { it.id == tag.id }
                    Row(
                        Modifier.fillMaxWidth().clickable { onToggle(tag) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = isSel, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tag.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${tagTypeLabel(tag.type)} · ${formatCount(tag.count)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { favStore.toggleTag(tag) }) {
                            Icon(
                                if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (isFav) "取消收藏标签" else "收藏标签",
                                tint = if (isFav) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterChip(
                            selected = isExcluded,
                            onClick = { onToggleExcluded(tag) },
                            label = { Text(if (isExcluded) "已排除" else "排除") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

