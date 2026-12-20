package com.nhentai.reader.data

import android.content.Context
import android.content.SharedPreferences
import com.nhentai.reader.api.GallerySummary
import com.nhentai.reader.api.Tag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 本地收藏存储：收藏的漫画（GallerySummary）与收藏的标签（Tag）。
 * 使用 SharedPreferences 持久化，并通过 StateFlow 通知界面刷新。
 */
class FavoritesStore private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("nreader", Context.MODE_PRIVATE)

    private val _galleries = MutableStateFlow(loadGalleries())
    val galleries: StateFlow<List<GallerySummary>> = _galleries.asStateFlow()

    private val _tags = MutableStateFlow(loadTags())
    val tags: StateFlow<List<Tag>> = _tags.asStateFlow()

    @Synchronized
    fun toggleGallery(g: GallerySummary) {
        val cur = _galleries.value
        val next = if (cur.any { it.id == g.id }) cur.filterNot { it.id == g.id } else listOf(g) + cur
        _galleries.value = next
        prefs.edit().putString(KEY_GALLERIES, encodeGalleries(next)).apply()
    }

    @Synchronized
    fun removeGallery(id: Int) {
        val next = _galleries.value.filterNot { it.id == id }
        _galleries.value = next
        prefs.edit().putString(KEY_GALLERIES, encodeGalleries(next)).apply()
    }

    @Synchronized
    fun toggleTag(tag: Tag) {
        val cur = _tags.value
        val next = if (cur.any { it.id == tag.id }) cur.filterNot { it.id == tag.id } else listOf(tag) + cur
        _tags.value = next
        prefs.edit().putString(KEY_TAGS, encodeTags(next)).apply()
    }

    private fun loadGalleries(): List<GallerySummary> {
        val raw = prefs.getString(KEY_GALLERIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                GallerySummary(
                    id = o.optInt("id"),
                    englishTitle = o.optString("englishTitle"),
                    japaneseTitle = o.optString("japaneseTitle").ifBlank { null },
                    thumbnail = o.optString("thumbnail"),
                    numPages = o.optInt("numPages"),
                    numFavorites = o.optInt("numFavorites"),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadTags(): List<Tag> {
        val raw = prefs.getString(KEY_TAGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Tag(
                    id = o.optInt("id"),
                    type = o.optString("type"),
                    name = o.optString("name"),
                    slug = o.optString("slug"),
                    count = o.optInt("count"),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeGalleries(list: List<GallerySummary>): String {
        val arr = JSONArray()
        list.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("englishTitle", g.englishTitle)
                put("japaneseTitle", g.japaneseTitle ?: "")
                put("thumbnail", g.thumbnail)
                put("numPages", g.numPages)
                put("numFavorites", g.numFavorites)
            })
        }
        return arr.toString()
    }

    private fun encodeTags(list: List<Tag>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("type", t.type)
                put("name", t.name)
                put("slug", t.slug)
                put("count", t.count)
            })
        }
        return arr.toString()
    }

    companion object {
        private const val KEY_GALLERIES = "fav_galleries"
        private const val KEY_TAGS = "fav_tags"

        @Volatile
        private var instance: FavoritesStore? = null

        fun get(context: Context): FavoritesStore =
            instance ?: synchronized(this) {
                instance ?: FavoritesStore(context).also { instance = it }
            }
    }
}
