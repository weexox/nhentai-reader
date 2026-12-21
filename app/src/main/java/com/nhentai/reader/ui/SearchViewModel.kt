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
    val tags: List<Tag> = emptyList(),
    val sort: String = "date",
    val items: List<GallerySummary> = emptyList(),
    val page: Int = 0,
    val numPages: Int = 0,
    val total: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
)

class SearchViewModel : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        refresh()
    }

    fun setInput(text: String) {
        _state.update { it.copy(input = text) }
    }

    fun submit() {
        refresh()
    }

    fun addTag(tag: Tag) {
        if (_state.value.tags.any { it.id == tag.id }) return
        _state.update { it.copy(tags = it.tags + tag) }
        refresh()
    }

    fun removeTag(tag: Tag) {
        _state.update { it.copy(tags = it.tags.filterNot { it.id == tag.id }) }
        refresh()
    }

    /** 从作品详情点按某个作者/人物/标签等：清空关键词与旧条件，只按这一个分类标签检索。 */
    fun applyTagFilter(tag: Tag) {
        _state.update { it.copy(input = "", tags = listOf(tag)) }
        refresh()
    }

    fun setSort(sort: String) {
        if (_state.value.sort == sort) return
        _state.update { it.copy(sort = sort) }
        refresh()
    }

    fun refresh() {
        job?.cancel()
        val st = _state.value
        val q = buildQuery(st.input, st.tags)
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
        val q = buildQuery(st.input, st.tags)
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

    private fun buildQuery(text: String, tags: List<Tag>): String {
        val parts = ArrayList<String>()
        val t = text.trim()
        if (t.isNotEmpty()) parts += t
        for (tag in tags) {
            val prefix = when (tag.type) {
                "tag", "language", "artist", "parody", "character", "group", "category" -> tag.type
                else -> "tag"
            }
            parts += "$prefix:${tag.slug}"
        }
        return parts.joinToString(" ")
    }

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
