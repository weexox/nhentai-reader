package com.nhentai.reader.api

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** 从标题里识别出的集数信息。仅用于匹配同系列，不修改原作品数据。 */
data class ParsedEpisode(
    val baseTitle: String,
    val baseKey: String,
    val kind: EpKind,
    val number: Double = 0.0,
) {
    val key: EpisodeKey get() = EpisodeKey(kind, if (kind == EpKind.NUMBERED) number else 0.0)
}

enum class EpKind { UNNUMBERED, NUMBERED, FINALE, COMPILATION }

data class EpisodeKey(val kind: EpKind, val value: Double)

data class SeriesEntry(
    val gallery: GallerySummary,
    /** 如“第 4 本”“最终话”“未编号”。 */
    val episodeLabel: String,
    val versions: Int,
    val language: String,
    val isCurrent: Boolean,
    val isCompilation: Boolean,
)

data class SeriesResult(
    val baseTitle: String,
    val artistName: String,
    /** 可排序的单行本/话，按 无编号 → 数字升序 → 最终话 排列。 */
    val entries: List<SeriesEntry>,
    /** 合订本/总集篇，单独列出，不参与上一本/下一本。 */
    val compilations: List<SeriesEntry>,
    val previous: SeriesEntry?,
    val next: SeriesEntry?,
    val currentEntry: SeriesEntry?,
    val currentIsCompilation: Boolean,
    /** 匹配到的发行版本总数（含当前作品与不同翻译/扫图版本）。 */
    val matchedReleases: Int,
)

sealed class SeriesOutcome {
    data class Found(val result: SeriesResult) : SeriesOutcome()
    data class Empty(val message: String) : SeriesOutcome()
    data class Unavailable(val message: String) : SeriesOutcome()
}

/**
 * 纯逻辑的系列识别器：不联网，便于用真实接口数据做离线验证。
 *
 * 思路：先把标题清洗成“基础名 + 集数标记”，基础名规范化后作为系列键；
 * 同一个系列键下按“集数键”归并不同翻译/扫图版本，一个集数只保留一个代表版本。
 */
object SeriesMatcher {
    private const val COMPILATION_TAG_ID = 7584

    private val RANGE_PATTERNS = listOf(
        Regex("""(?i)(?:chapters?|chap|ch)\.?\s*#?\s*\d+\s*[-–—~〜～]\s*\d+"""),
        Regex("""(?i)(?:volumes?|vol)\.?\s*\d+\s*[-–—~〜～]\s*\d+"""),
        Regex("""(?i)(?:parts?|pt)\.?\s*\d+\s*[-–—~〜～]\s*\d+"""),
        Regex("""第\s*\d+\s*[-–—~〜～]\s*\d+\s*[話话回章幕巻卷集部]"""),
        Regex("""(?<![A-Za-z0-9])\d+\s*[-–—~〜～]\s*\d+\s*$"""),
    )

    private val COMPILATION_WORDS = Regex(
        """(?i)(?:compilation|omnibus|anthology|complete\s+collection|daizenshuu|daizenshuushuu|soushuuhen|matome)\s*$|(?:総集編|全集|合集|合订本|合訂本|总集篇)\s*$"""
    )

    private val FINALE = Regex(
        """(?i)(?:saishuuwa|saishuwa|saishūwa|last\s+chapter|final\s+chapter|final\s+episode|finale|最終話|最終回|最終章|完結編|完結話|最後話)\s*[!！。.]*\s*$"""
    )

    private val EXPLICIT_EN = Regex(
        """(?i)(?<![A-Za-z])(?:chapters?|chap|ch|volumes?|vol|books?|parts?|pt|episodes?|ep|season|sono)\s*[.:#]?\s*(?:no\.?\s*)?(\d+(?:\.\d+)?)"""
    )
    private val EXPLICIT_HASH = Regex("""(?:^|\s)#(\d+(?:\.\d+)?)""")
    private val EXPLICIT_JP = Regex("""第\s*([0-9一二三四五六七八九十百]+)\s*[話话回章幕巻卷集部]""")

    private val BEFORE_AFTER = listOf(
        Regex("""(?:前編|前篇|前编|上編|上篇|上编|前後編|前後篇|上巻|上卷)\s*$""") to 1.0,
        Regex("""(?:中編|中篇|中编|中巻|中卷)\s*$""") to 2.0,
        Regex("""(?:後編|後篇|后编|后篇|下編|下篇|下编|下巻|下卷)\s*$""") to 3.0,
        Regex("""(?i)(?<![a-z])(?:zenpen|kouhen|kōhen|chuuhen|chuhen|jouhen|gehen)\s*$""") to 1.0,
    )

    private val BARE_NUMBER = Regex("""^(.+)\s+(?:[-–—]\s*)?(\d{1,3}(?:\.\d+)?)\s*[!！。.?？]*$""")
    private val CATALOG_CODE = Regex("""\s+[A-Z]{2,8}[-–][A-Z]{0,3}\d{1,5}\s*$""")
    private val TRAILING_SEPARATORS = Regex("""[\s\-–—:：,，、;；~〜～.…・]+$""")
    private val LEADING_SEPARATORS = Regex("""^[\s\-–—:：,，、;；~〜～・]+""")

    private val META_EXACT = setOf(
        "english", "chinese", "japanese", "korean", "digital", "decensored", "uncensored", "censored",
        "ongoing", "completed", "raw", "translated", "textless", "spanish", "french", "german", "italian",
        "portuguese", "russian", "vietnamese", "thai", "polish", "turkish", "indonesian", "official", "color",
        "colored", "coloured", "full color", "full colour", "web", "dl版",
    )
    private val META_PARTS = listOf(
        "english", "chinese", "japanese", "digital", "decensor", "uncensor", "ongoing", "translat", "korean",
        "spanish", "french", "german", "italian", "portuguese", "russian", "vietnamese", "indonesi", "汉化", "漢化",
        "中文", "中国翻訳", "英訳", "翻訳", "翻译", "dl版", "進行中", "进行中", "無修正", "无修正", "雑誌", "杂志",
        "magazine", "color", "有色", "全彩", "彩色", "team", "scan", "clean",
    )

    /** 取当前作品的主解析结果：优先 pretty/主标题，其次英文标题、日文标题。 */
    fun parseDetail(detail: GalleryDetail): ParsedEpisode? = parseAll(
        listOf(detail.title, detail.englishTitle, detail.japaneseTitle.orEmpty()),
        detail.tags.any { it.id == COMPILATION_TAG_ID },
    ).firstOrNull()

    /**
     * 把系列基础名转换成普通关键词查询（用于接口没有画师标签的作品）。
     *
     * 日文/中文标题里夹着拉丁字母时（如“異世界H英雄伝”），整段无空格查询会被接口
     * 错误地放宽成宽泛匹配；在拉丁字母与其它文字的交界处补空格，并去掉标点后，
     * 查询才会稳定命中同一标题的各卷。不要给这种混合标题加引号：接口的短语查询
     * 对它们同样不可靠。这里只生成查询词，是否为同系列仍由 [build] 精确校验基础名。
     */
    fun searchTerms(rawTitle: String): String {
        val out = StringBuilder()
        var previousWasLatin: Boolean? = null
        for (ch in nfkc(rawTitle)) {
            if (!ch.isLetterOrDigit()) {
                out.append(' ')
                previousWasLatin = null
                continue
            }
            val latin = isLatinOrDigit(ch)
            if (previousWasLatin != null && previousWasLatin != latin) out.append(' ')
            out.append(ch)
            previousWasLatin = latin
        }
        return collapse(out.toString())
    }

    private fun isLatinOrDigit(ch: Char): Boolean {
        if (ch in '0'..'9' || ch in 'A'..'Z' || ch in 'a'..'z') return true
        return Character.isLetter(ch) &&
            Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.LATIN
    }

    fun parse(title: String, compilationHint: Boolean = false): ParsedEpisode? {
        val cleaned = cleanTitle(title)
        if (cleaned.isBlank()) return null

        // 1. 合集/总集篇：不参与单本前后篇排序
        var compilationStart = -1
        for (re in RANGE_PATTERNS) {
            val m = re.find(cleaned)
            if (m != null) { compilationStart = m.range.first; break }
        }
        val compWord = COMPILATION_WORDS.find(cleaned)
        if (compilationStart >= 0) {
            return buildParsed(cleaned.substring(0, compilationStart), EpKind.COMPILATION, 0.0)
        }
        if (compWord != null) {
            return buildParsed(cleaned.substring(0, compWord.range.first), EpKind.COMPILATION, 0.0)
        }
        if (compilationHint) {
            return buildParsed(cleaned, EpKind.COMPILATION, 0.0)
        }

        // 2. 最终话（排在所有数字话之后）
        val finale = FINALE.find(cleaned)
        if (finale != null && finale.range.first > 0) {
            return buildParsed(cleaned.substring(0, finale.range.first), EpKind.FINALE, 0.0)
        }

        // 3. 显式集数标记：Ch. 8 / 第9話 / Vol.2 / Part 3 …
        val markers = ArrayList<MatchResult>()
        EXPLICIT_EN.findAll(cleaned).forEach { markers += it }
        EXPLICIT_HASH.findAll(cleaned).forEach { markers += it }
        EXPLICIT_JP.findAll(cleaned).forEach { markers += it }
        val best = markers.filter { it.range.first > 0 }.maxByOrNull { it.range.first }
        if (best != null) {
            val raw = best.groupValues[1]
            val num = if (best.groups[1]?.value?.any { it.isDigit() } == true) raw.toDoubleOrNull() else parseKanji(raw)
            if (num != null && num > 0.0) {
                return buildParsed(cleaned.substring(0, best.range.first), EpKind.NUMBERED, num)
            }
        }

        // 4. 文字标记前后篇：前編=1、中編=2、後編=3
        for ((re, num) in BEFORE_AFTER) {
            val m = re.find(cleaned)
            if (m != null && m.range.first > 0) {
                return buildParsed(cleaned.substring(0, m.range.first), EpKind.NUMBERED, num)
            }
        }

        // 5. 标题末尾的裸数字：Title 5 / Mother-Bation 2 / Haramaseya 3.5
        val bare = BARE_NUMBER.matchEntire(cleaned)
        if (bare != null) {
            val num = bare.groupValues[2].toDoubleOrNull()
            if (num != null && num > 0.0) {
                return buildParsed(bare.groupValues[1], EpKind.NUMBERED, num)
            }
        }

        // 6. 无任何集数标记（一般是第 1 本，或独立番外）
        return buildParsed(cleaned, EpKind.UNNUMBERED, 0.0)
    }

    /** 同系列作品：给出当前详情 + 搜索得到的候选列表，返回有序集数与前后篇。 */
    fun build(detail: GalleryDetail, candidates: List<GallerySummary>): SeriesResult? {
        val hint = detail.tags.any { it.id == COMPILATION_TAG_ID }
        val detailTitle = detail.title
        val english = detail.englishTitle
        val japanese = detail.japaneseTitle.orEmpty()
        val currentParses = parseAll(listOf(detailTitle, english, japanese), hint)
        val primary = currentParses.firstOrNull() ?: return null
        val keys = currentParses.map { it.baseKey }.toSet()
        val artists = detail.tags.filter { it.type == "artist" && it.slug.isNotBlank() }
        val artistIds = artists.map { it.id }.toSet()
        val current = GallerySummary(
            id = detail.id,
            englishTitle = detailTitle.ifBlank { english },
            japaneseTitle = detail.japaneseTitle,
            thumbnail = detail.thumbnail,
            numPages = detail.pages.size,
            numFavorites = detail.numFavorites,
            tagIds = detail.tags.map { it.id },
        )

        val groups = LinkedHashMap<EpisodeKey, MutableList<Pair<GallerySummary, ParsedEpisode>>>()
        groups.getOrPut(primary.key) { ArrayList() }.add(current to primary)

        val unique = candidates.filter { it.id != detail.id }.distinctBy { it.id }
        for (c in unique) {
            if (c.id <= 0) continue
            if (c.tagIds.isNotEmpty() && artistIds.isNotEmpty() && c.tagIds.none { it in artistIds }) continue
            val parses = parseAll(listOf(c.englishTitle, c.japaneseTitle.orEmpty()), c.tagIds.contains(COMPILATION_TAG_ID))
            val match = parses.firstOrNull { it.baseKey in keys } ?: continue
            groups.getOrPut(match.key) { ArrayList() }.add(c to match)
        }

        val currentLangIds = detail.tags.filter { it.type == "language" && it.slug != "translated" }.map { it.id }.toSet()
        fun entryFor(key: EpisodeKey, members: List<Pair<GallerySummary, ParsedEpisode>>): SeriesEntry {
            val member = if (key == primary.key) {
                members.firstOrNull { it.first.id == detail.id } ?: (current to primary)
            } else {
                members.sortedWith(
                    compareByDescending<Pair<GallerySummary, ParsedEpisode>> { m ->
                        currentLangIds.isNotEmpty() && m.first.tagIds.any { it in currentLangIds }
                    }.thenByDescending { it.first.numPages }.thenByDescending { it.first.numFavorites }
                ).first()
            }
            val isCurrent = member.first.id == detail.id
            val lang = languageLabel(if (isCurrent) current.tagIds else member.first.tagIds)
            return SeriesEntry(
                gallery = member.first,
                episodeLabel = labelFor(key),
                versions = members.size,
                language = lang,
                isCurrent = isCurrent,
                isCompilation = key.kind == EpKind.COMPILATION,
            )
        }

        val entries = groups.filterKeys { it.kind != EpKind.COMPILATION }
            .toSortedMap(compareBy<EpisodeKey> { rank(it) }.thenBy { it.value }.thenBy { it.kind.ordinal })
            .map { (key, members) -> entryFor(key, members) }
        val compilations = groups.filterKeys { it.kind == EpKind.COMPILATION }.map { (key, members) -> entryFor(key, members) }
        val currentIndex = entries.indexOfFirst { it.isCurrent }
        val prev = if (currentIndex > 0) entries[currentIndex - 1] else null
        val next = if (currentIndex >= 0 && currentIndex < entries.size - 1) entries[currentIndex + 1] else null
        val compCurrent = primary.kind == EpKind.COMPILATION
        return SeriesResult(
            baseTitle = primary.baseTitle,
            artistName = artists.joinToString(" / ") { it.name },
            entries = entries,
            compilations = compilations,
            previous = prev,
            next = next,
            currentEntry = if (compCurrent) compilations.firstOrNull { it.isCurrent } else entries.getOrNull(currentIndex),
            currentIsCompilation = compCurrent,
            matchedReleases = groups.values.sumOf { it.size },
        )
    }

    private fun parseAll(titles: List<String>, hint: Boolean): List<ParsedEpisode> {
        val out = ArrayList<ParsedEpisode>()
        val seen = HashSet<String>()
        for (t in titles) {
            if (t.isBlank()) continue
            val p = parse(t, hint) ?: continue
            val sig = p.baseKey + "|" + p.kind + "|" + p.number
            if (seen.add(sig)) out += p
        }
        return out
    }

    private fun buildParsed(rawBase: String, kind: EpKind, number: Double): ParsedEpisode? {
        val base = cleanBase(rawBase)
        val key = normalizeKey(base)
        if (key.isBlank()) return null
        return ParsedEpisode(base, key, kind, number)
    }

    private fun rank(key: EpisodeKey): Int = when (key.kind) {
        EpKind.UNNUMBERED -> 0
        EpKind.NUMBERED -> 1
        EpKind.FINALE -> 2
        EpKind.COMPILATION -> 3
    }

    private fun labelFor(key: EpisodeKey): String = when (key.kind) {
        EpKind.UNNUMBERED -> "未编号"
        EpKind.FINALE -> "最终话"
        EpKind.COMPILATION -> "合集"
        EpKind.NUMBERED -> {
            val n = key.value
            if (n == Math.floor(n) && !n.isInfinite()) "第 ${n.toLong()} 本" else "第 $n 本"
        }
    }

    private fun parseKanji(raw: String): Double? {
        raw.toDoubleOrNull()?.let { return it }
        val digits = mapOf('一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
        var total = 0
        var current = 0
        for (ch in raw) {
            when (val d = digits[ch]) {
                null -> when (ch) {
                    '十' -> { total += (if (current == 0) 1 else current) * 10; current = 0 }
                    '百' -> { total += (if (current == 0) 1 else current) * 100; current = 0 }
                    else -> return null
                }
                else -> current = d
            }
        }
        val result = total + current
        return if (result > 0) result.toDouble() else null
    }

    // ---------- 标题清洗 ----------

    private fun nfkc(s: String): String =
        Normalizer.normalize(s.replace('\u00A0', ' '), Normalizer.Form.NFKC).trim()

    private fun collapse(s: String): String = s.replace(Regex("""\s+"""), " ").trim()

    /** 去掉开头的 [作者/社团]、(C105) 等前缀，截取 " | " 之前的主标题，再去尾部元数据与目录号。 */
    private fun cleanTitle(raw: String): String {
        var s = nfkc(raw)
        if (s.isBlank()) return ""
        val pipe = s.indexOf('|')
        if (pipe > 0 && s.substring(0, pipe).isNotBlank()) s = s.substring(0, pipe)
        s = stripLeadingGroups(s)
        while (true) {
            val before = s
            s = stripTrailingMetadata(s)
            s = stripTrailingCatalog(s)
            if (s == before) break
        }
        return collapse(s)
    }

    private fun cleanBase(raw: String): String {
        var s = collapse(raw)
        while (true) {
            val before = s
            s = stripTrailingMetadata(s)
            s = stripTrailingCatalog(s)
            s = s.trim()
            s = TRAILING_SEPARATORS.replace(s, "")
            s = LEADING_SEPARATORS.replace(s, "")
            if (s == before) break
        }
        return collapse(s)
    }

    private fun stripLeadingGroups(input: String): String {
        var s = input.trim()
        while (s.isNotEmpty()) {
            val open = s[0]
            val close = when (open) { '[' -> ']'; '(' -> ')'; '【' -> '】'; '（' -> '）'; else -> break }
            var depth = 0
            var end = -1
            for (i in s.indices) {
                if (s[i] == open) depth++
                else if (s[i] == close) { depth--; if (depth == 0) { end = i; break } }
            }
            if (end < 0) break
            val rest = s.substring(end + 1).trim()
            if (rest.isEmpty()) break
            s = rest
        }
        return s
    }

    private fun stripTrailingMetadata(input: String): String {
        var s = input.trim()
        while (s.isNotEmpty()) {
            val last = s.last()
            if (last == ']' || last == '】') {
                val open = if (last == ']') '[' else '【'
                var depth = 0
                var start = -1
                for (i in s.indices.reversed()) {
                    if (s[i] == last) depth++
                    else if (s[i] == open) { depth--; if (depth == 0) { start = i; break } }
                }
                if (start <= 0) break
                s = s.substring(0, start).trim()
            } else if (last == ')') {
                var depth = 0
                var start = -1
                for (i in s.indices.reversed()) {
                    if (s[i] == ')') depth++
                    else if (s[i] == '(') { depth--; if (depth == 0) { start = i; break } }
                }
                if (start <= 0) break
                val content = s.substring(start + 1, s.length - 1)
                if (!isMetaParen(content)) break
                s = s.substring(0, start).trim()
            } else break
        }
        return s
    }

    private fun isMetaParen(content: String): Boolean {
        val c = content.trim()
        if (c.isEmpty()) return false
        val l = c.lowercase(Locale.ROOT)
        if (l in META_EXACT) return true
        if (META_PARTS.any { l.contains(it) }) return true
        if (Regex("""(?:19|20)\d{2}""").containsMatchIn(c)) return true
        if (Regex("""^[A-Za-z]{1,3}[- ]?\d{2,4}$""").matches(c)) return true
        if (Regex("""^\d{1,2}[-/.]\d{1,2}""").containsMatchIn(c)) return true
        return false
    }

    private fun stripTrailingCatalog(input: String): String {
        var s = input
        while (true) {
            val m = CATALOG_CODE.find(s) ?: break
            if (m.range.first == 0) break
            s = s.substring(0, m.range.first).trimEnd()
        }
        return s
    }

    /** 小写 + 仅保留 Unicode 字母与数字，标点/空格统一为空格。 */
    fun normalizeKey(base: String): String {
        val n = nfkc(base).lowercase(Locale.ROOT)
        val sb = StringBuilder()
        var lastSpace = true
        for (ch in n) {
            if (ch.isLetterOrDigit()) {
                sb.append(ch)
                lastSpace = false
            } else if (!lastSpace) {
                sb.append(' ')
                lastSpace = true
            }
        }
        return sb.toString().trim()
    }

    private fun languageLabel(tagIds: List<Int>): String = when {
        29963 in tagIds -> "中文"
        12227 in tagIds -> "英文"
        6346 in tagIds -> "日文"
        165194 in tagIds -> "无字"
        else -> "其他语言"
    }
}

/** 联网的系列检索：按画师 + 清洗后的系列名搜索，带缓存、节流和 429 退避（退避在 Api.execute 中）。 */
object SeriesRepository {
    private const val MAX_PAGES_PER_QUERY = 5
    private const val PAGE_INTERVAL_MS = 2000L
    private val cache = ConcurrentHashMap<Int, SeriesOutcome>()
    private val mutex = Mutex()

    fun clearCache() {
        cache.clear()
    }

    suspend fun find(detail: GalleryDetail): SeriesOutcome {
        cache[detail.id]?.let { return it }
        return mutex.withLock {
            cache[detail.id]?.let { return@withLock it }
            val outcome = compute(detail)
            cache[detail.id] = outcome
            outcome
        }
    }

    private suspend fun compute(detail: GalleryDetail): SeriesOutcome {
        val artists = detail.tags.filter { it.type == "artist" && it.slug.isNotBlank() }
        val primary = SeriesMatcher.parseDetail(detail)
            ?: return SeriesOutcome.Empty("这部作品的标题比较特殊，暂时无法识别系列")
        val phrase = primary.baseTitle.replace("\"", " ").replace(Regex("""\s+"""), " ").trim()
        if (phrase.isBlank()) return SeriesOutcome.Empty("这部作品的标题比较特殊，暂时无法识别系列")

        val found = LinkedHashMap<Int, GallerySummary>()
        var requested = 0
        suspend fun collect(query: String) {
            var page = 1
            var numPages = 1
            while (page <= numPages && page <= MAX_PAGES_PER_QUERY) {
                if (requested > 0) delay(PAGE_INTERVAL_MS)
                val res = Api.search(query, "date", page)
                requested++
                for (item in res.items) if (item.id > 0) found.putIfAbsent(item.id, item)
                numPages = res.numPages.coerceAtMost(MAX_PAGES_PER_QUERY)
                page++
            }
        }

        if (artists.isNotEmpty()) {
            for (artist in artists) collect("artist:${artist.slug} \"${phrase}\"")
        } else {
            // 部分作品（包括同系列的所有译本）完全没有画师标签，不能因此放弃系列检索。
            // 改用按字种分词的标题关键词搜索，再由 build 严格核对基础名、归并集数。
            // 一次查询最多 5 页，候选全部先在本地过滤，不直接把搜索结果当作同系列。
            val terms = SeriesMatcher.searchTerms(primary.baseTitle)
            if (terms.isBlank()) return SeriesOutcome.Empty("这部作品的标题比较特殊，暂时无法识别系列")
            collect(terms)
        }
        val result = SeriesMatcher.build(detail, found.values.toList())
            ?: return SeriesOutcome.Empty("这部作品的标题比较特殊，暂时无法识别系列")
        return SeriesOutcome.Found(result)
    }
}
