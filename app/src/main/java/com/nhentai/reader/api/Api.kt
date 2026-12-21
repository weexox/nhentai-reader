package com.nhentai.reader.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object Api {
    private const val BASE = "https://nhentai.net"
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                .header("Referer", "https://nhentai.net/")
                .build()
            chain.proceed(req)
        }
        .build()

    @Volatile
    private var imageServers: List<String> =
        listOf("https://i1.nhentai.net", "https://i2.nhentai.net", "https://i3.nhentai.net", "https://i4.nhentai.net")

    @Volatile
    private var thumbServers: List<String> =
        listOf("https://t1.nhentai.net", "https://t2.nhentai.net", "https://t3.nhentai.net", "https://t4.nhentai.net")

    @Volatile
    private var cdnLoaded = false

    /** 站点对同一 IP 限流（HTTP 429），没有 Retry-After 头，这里统一做有限次退避重试。 */
    private suspend fun execute(request: Request): String {
        var attempt = 0
        while (true) {
            val resp = withContext(Dispatchers.IO) {
                client.newCall(request).execute().use { r -> r.code to r.body?.string().orEmpty() }
            }
            if (resp.first in 200..299) return resp.second
            if (resp.first == 429 && attempt < 3) {
                attempt++
                kotlinx.coroutines.delay(2500L * attempt)
                continue
            }
            throw IOException("请求失败 HTTP ${resp.first}: ${resp.second.take(160)}")
        }
    }

    private suspend fun ensureCdn() {
        if (cdnLoaded) return
        try {
            val json = JSONObject(execute(Request.Builder().url("$BASE/api/v2/cdn").build()))
            json.optJSONArray("image_servers")?.let { arr ->
                if (arr.length() > 0) imageServers = (0 until arr.length()).map { arr.getString(it) }
            }
            json.optJSONArray("thumb_servers")?.let { arr ->
                if (arr.length() > 0) thumbServers = (0 until arr.length()).map { arr.getString(it) }
            }
            cdnLoaded = true
        } catch (_: Exception) {
            // 使用默认 CDN 列表
        }
    }

    fun imageUrl(path: String, seed: Int = 0): String {
        val servers = imageServers
        return "${servers[Math.floorMod(seed, servers.size)]}/$path"
    }

    fun thumbUrl(path: String, seed: Int = 0): String {
        val servers = thumbServers
        return "${servers[Math.floorMod(seed, servers.size)]}/$path"
    }

    private fun parseTag(o: JSONObject): Tag = Tag(
        id = o.optInt("id"),
        type = o.optString("type"),
        name = o.optString("name"),
        slug = o.optString("slug"),
        count = o.optInt("count"),
    )

    private fun parseTags(arr: JSONArray?): List<Tag> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { parseTag(arr.getJSONObject(it)) }
    }

    private fun parseSummary(o: JSONObject): GallerySummary = GallerySummary(
        id = o.optInt("id"),
        englishTitle = o.optString("english_title"),
        japaneseTitle = o.optString("japanese_title").ifBlank { null },
        thumbnail = o.optString("thumbnail"),
        numPages = o.optInt("num_pages"),
        numFavorites = o.optInt("num_favorites"),
        tagIds = o.optJSONArray("tag_ids")?.let { arr ->
            (0 until arr.length()).map { arr.optInt(it) }
        }.orEmpty(),
    )

    suspend fun search(query: String, sort: String, page: Int): SearchResult {
        ensureCdn()
        val url = "$BASE/api/v2/search".toHttpUrl().newBuilder()
            .addQueryParameter("query", query)
            .addQueryParameter("sort", sort)
            .addQueryParameter("page", page.toString())
            .build()
        val obj = JSONObject(execute(Request.Builder().url(url).build()))
        val arr = obj.optJSONArray("result") ?: JSONArray()
        val items = (0 until arr.length()).map { parseSummary(arr.getJSONObject(it)) }
        return SearchResult(items, page, obj.optInt("num_pages", page), obj.optInt("total", 0))
    }

    suspend fun latest(page: Int): SearchResult {
        ensureCdn()
        val url = "$BASE/api/v2/galleries".toHttpUrl().newBuilder()
            .addQueryParameter("page", page.toString())
            .build()
        val obj = JSONObject(execute(Request.Builder().url(url).build()))
        val arr = obj.optJSONArray("result") ?: JSONArray()
        val items = (0 until arr.length()).map { parseSummary(arr.getJSONObject(it)) }
        return SearchResult(items, page, obj.optInt("num_pages", page), obj.optInt("total", 0))
    }

    suspend fun gallery(id: Int): GalleryDetail {
        ensureCdn()
        val obj = JSONObject(execute(Request.Builder().url("$BASE/api/v2/galleries/$id").build()))
        val titleObj = obj.optJSONObject("title")
        val english = titleObj?.optString("english").orEmpty()
        val japanese = titleObj?.optString("japanese").orEmpty()
        val pretty = titleObj?.optString("pretty").orEmpty()
        val displayTitle = pretty.ifBlank { english.ifBlank { japanese } }
        val tags = parseTags(obj.optJSONArray("tags"))
        val pagesArr = obj.optJSONArray("pages") ?: JSONArray()
        val pages = (0 until pagesArr.length()).map { i ->
            val p = pagesArr.getJSONObject(i)
            PageInfo(
                number = p.optInt("number", i + 1),
                path = p.optString("path"),
                width = p.optInt("width"),
                height = p.optInt("height"),
            )
        }
        return GalleryDetail(
            id = obj.optInt("id", id),
            title = displayTitle,
            englishTitle = english,
            japaneseTitle = japanese.ifBlank { null },
            cover = obj.optJSONObject("cover")?.optString("path").orEmpty(),
            thumbnail = obj.optJSONObject("thumbnail")?.optString("path").orEmpty(),
            tags = tags,
            pages = pages,
            uploadDate = obj.optLong("upload_date", 0),
            numFavorites = obj.optInt("num_favorites", 0),
        )
    }

    suspend fun autocompleteTags(query: String, type: String? = null): List<Tag> {
        val body = JSONObject().apply {
            if (query.isNotBlank()) put("query", query)
            if (type != null) put("type", type)
            put("limit", 20)
        }.toString()
        val text = execute(
            Request.Builder().url("$BASE/api/v2/tags/search")
                .post(body.toRequestBody(jsonMedia)).build()
        )
        return parseTags(JSONArray(text))
    }

    suspend fun tagsByType(type: String, sort: String = "popular", page: Int = 1, perPage: Int = 40): List<Tag> {
        val url = "$BASE/api/v2/tags/$type".toHttpUrl().newBuilder()
            .addQueryParameter("sort", sort)
            .addQueryParameter("page", page.toString())
            .addQueryParameter("per_page", perPage.toString())
            .build()
        val obj = JSONObject(execute(Request.Builder().url(url).build()))
        return parseTags(obj.optJSONArray("result"))
    }
}
