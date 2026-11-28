package com.ruyi.album.data

import android.content.Context

/**
 * 隐藏相册：把指定的照片/视频从所有浏览视图里移除，只放在「隐藏相册」中。
 * 只存本地 SharedPreferences，不联网、不上传，也不改动源文件。
 */
object HiddenStore {
    private const val PREF = "hidden_album"
    private const val KEY = "ids"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun load(ctx: Context): Set<Long> =
        prefs(ctx).getStringSet(KEY, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()

    fun save(ctx: Context, ids: Set<Long>) {
        prefs(ctx).edit().putStringSet(KEY, ids.map(Long::toString).toSet()).apply()
    }

    fun hide(ctx: Context, ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val cur = load(ctx).toMutableSet()
        cur.addAll(ids)
        save(ctx, cur)
    }

    fun unhide(ctx: Context, ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val cur = load(ctx).toMutableSet()
        cur.removeAll(ids.toSet())
        save(ctx, cur)
    }

    /** 返回切换后是否为隐藏状态 */
    fun toggle(ctx: Context, ids: Collection<Long>): Boolean {
        val cur = load(ctx)
        val allHidden = ids.isNotEmpty() && ids.all { it in cur }
        if (allHidden) unhide(ctx, ids) else hide(ctx, ids)
        return !allHidden
    }
}
