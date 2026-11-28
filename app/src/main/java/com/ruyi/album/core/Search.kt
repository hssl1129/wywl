package com.ruyi.album.core

import com.ruyi.album.data.Library
import com.ruyi.album.data.MediaItem

/** 一条搜索结果：[kind] 表示为什么命中，便于界面上显示标签 */
data class SearchHit(
    val item: MediaItem,
    val kind: String,
    val matched: String = ""
)

/**
 * 统一搜索：不建索引、纯内存过滤，数据来自已经分析好的 Library。
 * 可搜：文件名 / 路径 / 来源 APP / 拍摄城市 / 截图里的文字 / 节日标签 / 收藏 / 截图 / 视频 / 日期。
 */
object Search {

    private val DATE_PATTERNS = listOf(
        Regex("(\\d{4})[-年/.]?(\\d{1,2})[-月/.]?(\\d{1,2})?日?"),
        Regex("(\\d{1,2})月(\\d{1,2})?日?"),
    )

    fun query(lib: Library, raw: String): List<SearchHit> {
        val q = raw.trim()
        if (q.isEmpty()) return emptyList()
        val lower = q.lowercase()
        val out = ArrayList<SearchHit>()

        // 特殊关键词：布尔/类别筛选（命中即返回该类全部）
        when (lower) {
            "收藏", "favorite" -> return lib.allVisible.filter { it.favorite }.map { SearchHit(it, "收藏") }
            "截图", "截屏", "screenshot" -> return lib.allVisible.filter { it.isScreenshot }.map { SearchHit(it, "截图") }
            "视频", "video" -> return lib.allVisible.filter { it.isVideo }.map { SearchHit(it, "视频") }
            "照片", "图片", "photo" -> return lib.allVisible.filter { !it.isVideo }.map { SearchHit(it, "照片") }
            "节日" -> return lib.allVisible.filter { isFestival(it.timeMs) }
                .map { SearchHit(it, "节日") }
        }

        // 日期搜索：按年月日过滤
        val dateParts = parseDate(q)
        if (dateParts != null) {
            val (year, month, day) = dateParts
            return lib.allVisible.filter { m ->
                val c = java.util.Calendar.getInstance()
                c.timeInMillis = m.timeMs
                (year == null || c.get(java.util.Calendar.YEAR) == year) &&
                    (month == null || c.get(java.util.Calendar.MONTH) + 1 == month) &&
                    (day == null || c.get(java.util.Calendar.DAY_OF_MONTH) == day)
            }.map { SearchHit(it, "日期") }
        }

        // 地点：命中城市/省份名的，直接返回该地点的照片
        val placeHits = lib.placeAlbums.filter { it.city.contains(q) || it.province.contains(q) }
        if (placeHits.isNotEmpty()) {
            return placeHits.flatMap { p -> p.items.map { SearchHit(it, "地点", p.city) } }
        }

        for (m in lib.allVisible) {
            if (m.name.lowercase().contains(lower)) {
                out += SearchHit(m, "文件名"); continue
            }
            if (m.bucket.lowercase().contains(lower) || m.relPath.lowercase().contains(lower)) {
                out += SearchHit(m, "路径"); continue
            }
            if (m.source.lowercase().contains(lower)) {
                out += SearchHit(m, "来源", m.source); continue
            }
            val text = lib.shotTexts[m.id]
            if (text != null && text.lowercase().contains(lower)) {
                val idx = text.lowercase().indexOf(lower)
                val snippet = text.substring(maxOf(0, idx - 12), minOf(text.length, idx + lower.length + 20))
                    .replace('\n', ' ')
                out += SearchHit(m, "文字", snippet); continue
            }
            val city = lib.locations[m.id]?.let { Places.nearest(it.first, it.second) }
            if (city != null && (city.city.contains(q) || city.province.contains(q))) {
                out += SearchHit(m, "地点", city.city); continue
            }
        }
        return out.distinctBy { it.item.id }
    }

    /** 公历主要节日（月-日），用于「节日」筛选 */
    private val FESTIVALS = setOf("1-1", "2-14", "3-8", "5-1", "6-1", "10-1", "10-2", "10-3", "12-25")

    fun isFestival(timeMs: Long): Boolean {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = timeMs
        return "${c.get(java.util.Calendar.MONTH) + 1}-${c.get(java.util.Calendar.DAY_OF_MONTH)}" in FESTIVALS
    }

    /** 搜历史词（仅在搜索框获得焦点时展示，来自 ViewModel 的 histories） */
    fun suggestions(): List<String> = emptyList()

    private fun parseDate(q: String): Triple<Int?, Int?, Int?>? {
        val m1 = DATE_PATTERNS[0].matchEntire(q) ?: return null
        val y = m1.groupValues[1].toIntOrNull() ?: return null
        val mo = m1.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 }
        val d = m1.groupValues[3].toIntOrNull()?.takeIf { it in 1..31 }
        return Triple(y, mo, d)
    }
}
