package com.nhentai.reader.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nhentai.reader.api.Api
import com.nhentai.reader.api.GallerySummary
import com.nhentai.reader.api.SearchResult
import com.nhentai.reader.api.Tag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val input: String = "",
    /** 正面条件：结果必须包含这些标签。 */
    val tags: List<Tag> = emptyList(),
    /** 负面条件：结果不得包含这些标签。 */
    val excludedTags: List<Tag> = emptyList(),
    val sort: String = "date",
    val items: List<GallerySummary> = emptyList(),
    val page: Int = 0,
    val numPages: Int = 0,
    val total: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
)

class SearchViewModel(initialTag: Tag? = null) : ViewModel() {
    constructor() : this(null)

    private val _state = MutableStateFlow(
        if (initialTag == null) SearchUiState() else SearchUiState(tags = listOf(initialTag))
    )
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        // 独立标签结果页自带一个初始正面标签；根搜索页则从最新画廊开始。
        refresh()
    }

    fun setInput(text: String) {
        _state.update { it.copy(input = text) }
    }

    fun submit() {
        refresh()
    }

    /** 加入正面条件；同一标签若原本在负面条件中，会移到正面条件。 */
    fun addTag(tag: Tag) {
        val st = _state.value
        if (st.tags.any { it.id == tag.id } && st.excludedTags.none { it.id == tag.id }) return
        _state.update {
            it.copy(
                tags = if (it.tags.any { t -> t.id == tag.id }) it.tags else it.tags + tag,
                excludedTags = it.excludedTags.filterNot { t -> t.id == tag.id },
            )
        }
        refresh()
    }

    fun removeTag(tag: Tag) {
        if (_state.value.tags.none { it.id == tag.id }) return
        _state.update { it.copy(tags = it.tags.filterNot { t -> t.id == tag.id }) }
        refresh()
    }

    /** 加入负面条件（查询时加 - 前缀）；同一标签若原本在正面条件中，会移到负面条件。 */
    fun excludeTag(tag: Tag) {
        val st = _state.value
        if (st.excludedTags.any { it.id == tag.id } && st.tags.none { it.id == tag.id }) return
        _state.update {
            it.copy(
                tags = it.tags.filterNot { t -> t.id == tag.id },
                excludedTags = if (it.excludedTags.any { t -> t.id == tag.id }) it.excludedTags else it.excludedTags + tag,
            )
        }
        refresh()
    }

    fun removeExcludedTag(tag: Tag) {
        if (_state.value.excludedTags.none { it.id == tag.id }) return
        _state.update { it.copy(excludedTags = it.excludedTags.filterNot { t -> t.id == tag.id }) }
        refresh()
    }

    fun toggleTag(tag: Tag) {
        if (_state.value.tags.any { it.id == tag.id }) removeTag(tag) else addTag(tag)
    }

    fun toggleExcludedTag(tag: Tag) {
        if (_state.value.excludedTags.any { it.id == tag.id }) removeExcludedTag(tag) else excludeTag(tag)
    }

    fun setSort(sort: String) {
        if (_state.value.sort == sort) return
        _state.update { it.copy(sort = sort) }
        refresh()
    }

    fun refresh() {
        job?.cancel()
        val st = _state.value
        val q = buildQuery(st.input, st.tags, st.excludedTags)
        _state.update {
            it.copy(
                loading = true, loadingMore = false, error = null,
                items = emptyList(), page = 0, numPages = 0, total = 0
            )
        }
        job = viewModelScope.launch {
            try {
                val r = fetchPage(q, st.sort, 1)
                _state.update {
                    it.copy(loading = false, items = r.items, page = 1, numPages = r.numPages, total = r.total)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = friendly(e)) }
            }
        }
    }

    fun loadMore() {
        val st = _state.value
        if (st.loading || st.loadingMore || st.page == 0 || st.page >= st.numPages) return
        val next = st.page + 1
        val q = buildQuery(st.input, st.tags, st.excludedTags)
        _state.update { it.copy(loadingMore = true) }
        job = viewModelScope.launch {
            try {
                val r = fetchPage(q, st.sort, next)
                _state.update {
                    it.copy(
                        loadingMore = false, items = it.items + r.items,
                        page = next, numPages = r.numPages, total = r.total
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                _state.update { it.copy(loadingMore = false, error = friendly(e)) }
            }
        }
    }

    private suspend fun fetchPage(query: String, sort: String, page: Int): SearchResult =
        if (query.isBlank()) {
            // 无搜索条件时：/galleries 只支持最新排序，热门排序需走 /search 的通配查询
            if (sort == "date") Api.latest(page) else Api.search("*", sort, page)
        } else {
            Api.search(query, sort, page)
        }

    private fun buildQuery(text: String, tags: List<Tag>, excludedTags: List<Tag> = emptyList()): String =
        buildSearchQuery(text, tags, excludedTags)

    private fun friendly(e: Exception): String {
        val m = e.message ?: "加载失败"
        return when {
            m.contains("HTTP 403") -> "接口拒绝访问（403）：可能触发了站点防护，请稍后重试"
            m.contains("HTTP 404") -> "内容不存在或已下架（404）"
            m.contains("Unable to resolve host") || m.contains("Failed to connect") ||
                m.contains("timeout", ignoreCase = true) || m.contains("timed out") -> "网络连接失败，请检查网络后重试"
            else -> m
        }
    }
}

/**
 * 拼接 v2 搜索接口的 query。
 * 正面标签使用 `type:slug`；负面标签使用 `-type:slug`，多条件以空格分隔（AND）。
 * 纯函数便于离线回归。
 */
internal fun buildSearchQuery(
    text: String,
    tags: List<Tag>,
    excludedTags: List<Tag> = emptyList(),
): String {
    val parts = ArrayList<String>()
    val t = text.trim()
    if (t.isNotEmpty()) parts += t
    for (tag in tags) parts += "${searchTagPrefix(tag.type)}:${tag.slug}"
    for (tag in excludedTags) parts += "-${searchTagPrefix(tag.type)}:${tag.slug}"
    return parts.joinToString(" ")
}

private fun searchTagPrefix(type: String): String = when (type) {
    "tag", "language", "artist", "parody", "character", "group", "category" -> type
    else -> "tag"
}
