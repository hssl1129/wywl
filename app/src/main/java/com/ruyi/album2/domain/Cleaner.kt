package com.ruyi.album2.domain

import com.ruyi.album2.data.DupGroup
import com.ruyi.album2.data.MediaItem
import com.ruyi.album2.data.Store

/** 清理分析：精确重复 + 感知相似 + 废片。只生成建议，绝不自动删除。 */
object Cleaner {

    private fun bestOf(list: List<MediaItem>): MediaItem = list.maxWith(
        compareBy<MediaItem> { it.score }
            .thenBy { it.width.toLong() * it.height }
            .thenBy { it.size }
    )

    fun build(store: Store): List<DupGroup> {
        val all = store.media("deletedAt=0")
        val groups = ArrayList<DupGroup>()

        // 1. 精确重复（MD5 完全一致）
        all.filter { it.md5.isNotBlank() && !it.md5.endsWith("-p") }
            .groupBy { it.md5 }
            .filter { it.value.size > 1 }
            .forEach { (_, items) ->
                val best = bestOf(items)
                groups += DupGroup(
                    hash = items.first().md5,
                    bestMediaId = best.id,
                    memberCount = items.size - 1,
                    kind = "exact",
                    freedBytes = items.filter { it.id != best.id }.sumOf { it.size },
                    reason = "完全相同的 ${items.size} 张，建议保留最清晰的 1 张"
                )
            }

        // 2. 感知相似（dHash 汉明距离 ≤ 5），贪心分组
        val images = all.filter { it.type == 1 && it.dhash.isNotBlank() }
        val used = HashSet<Long>()
        for (seed in images.sortedByDescending { it.score }) {
            if (seed.id in used) continue
            val members = images.filter { it.id !in used && Hasher.hamming(seed.dhash, it.dhash) <= 5 }
            if (members.size > 1 && !members.any { it.md5.isNotBlank() && groups.any { g -> g.hash == it.md5 } }) {
                val best = bestOf(members)
                val toClean = members.filter { it.id != best.id }
                groups += DupGroup(
                    hash = seed.dhash,
                    bestMediaId = best.id,
                    memberCount = toClean.size,
                    kind = "similar",
                    freedBytes = toClean.sumOf { it.size },
                    reason = "构图相似的 ${members.size} 张，建议保留评分最高的 1 张"
                )
            }
            used += members.map { it.id }
        }

        // 3. 废片（清晰度/曝光评分过低）
        val bad = all.filter { it.type == 1 && it.score in 1f..34f }
        if (bad.isNotEmpty()) {
            groups += DupGroup(
                hash = "bad",
                bestMediaId = 0,
                memberCount = bad.size,
                kind = "bad",
                freedBytes = bad.sumOf { it.size },
                reason = "模糊、过暗或过曝的 ${bad.size} 张，建议确认后清理"
            )
        }

        val result = groups.sortedByDescending { it.freedBytes }
        store.saveDupGroups(result)
        return result
    }

    /** 取某组的成员（排除建议保留的最佳图）。 */
    fun members(store: Store, g: DupGroup): List<MediaItem> {
        val all = store.media("deletedAt=0")
        return when (g.kind) {
            "exact" -> all.filter { it.md5 == g.hash }
            "bad" -> all.filter { it.type == 1 && it.score in 1f..34f }
            else -> all.filter { it.type == 1 && it.dhash.isNotBlank() && Hasher.hamming(it.dhash, g.hash) <= 5 }
        }
    }
}
