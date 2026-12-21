package com.nhentai.reader.api

data class Tag(
    val id: Int,
    val type: String,
    val name: String,
    val slug: String,
    val count: Int,
)

data class GallerySummary(
    val id: Int,
    val englishTitle: String,
    val japaneseTitle: String?,
    val thumbnail: String,
    val numPages: Int,
    val numFavorites: Int,
    /** 列表接口返回的 tag id；旧收藏数据里没有该字段，默认为空。 */
    val tagIds: List<Int> = emptyList(),
) {
    val displayTitle: String get() = englishTitle.ifBlank { japaneseTitle.orEmpty() }
}

data class PageInfo(
    val number: Int,
    val path: String,
    val width: Int,
    val height: Int,
)

data class GalleryDetail(
    val id: Int,
    val title: String,
    val englishTitle: String,
    val japaneseTitle: String?,
    val cover: String,
    val thumbnail: String,
    val tags: List<Tag>,
    val pages: List<PageInfo>,
    val uploadDate: Long,
    val numFavorites: Int,
)

data class SearchResult(
    val items: List<GallerySummary>,
    val page: Int,
    val numPages: Int,
    val total: Int,
)
