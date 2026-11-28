package com.ruyi.album2.data

import android.content.Context
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.ruyi.album2.domain.Classifier
import com.ruyi.album2.domain.Hasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** MediaStore 扫描：快扫只取元数据（首屏秒开），重分析放后台。 */
object Scanner {

    private fun query(ctx: Context, video: Boolean): List<MediaItem> {
        val cr = ctx.contentResolver
        val root = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                   else MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        // 基础列：所有 Android 10+ 设备都必须支持
        val base = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DATE_TAKEN,
            if (video) MediaStore.Video.Media.DURATION else MediaStore.MediaColumns.DATE_TAKEN
        )
        // 扩展列：DATA / OWNER_PACKAGE_NAME 在部分厂商 ROM 上会让整条查询失败，
        // 所以先试完整版，失败或为空再退回基础版。
        val full = base + arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.IS_FAVORITE,
            MediaStore.MediaColumns.OWNER_PACKAGE_NAME
        )

        for (proj in listOf(full, base)) {
            val out = ArrayList<MediaItem>()
            try {
                cr.query(root, proj, null, null,
                    MediaStore.MediaColumns.DATE_MODIFIED + " DESC")?.use { c ->
                    val iId = c.getColumnIndex(MediaStore.MediaColumns._ID)
                    val iName = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val iDate = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                    val iMod = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val iW = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                    val iH = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                    val iSize = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val iRel = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    val iData = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val iFav = c.getColumnIndex(MediaStore.MediaColumns.IS_FAVORITE)
                    val iOwner = c.getColumnIndex(MediaStore.MediaColumns.OWNER_PACKAGE_NAME)
                    val iTaken = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
                    val iDur = c.getColumnIndex(
                        if (video) MediaStore.Video.Media.DURATION else MediaStore.MediaColumns.DATE_TAKEN
                    )
                    while (c.moveToNext()) {
                        val id = if (iId >= 0) c.getLong(iId) else continue
                        val name = if (iName >= 0) c.getString(iName) ?: "" else ""
                        val rel = if (iRel >= 0) c.getString(iRel) ?: "" else ""
                        val data = if (iData >= 0) {
                            try { c.getString(iData) ?: "" } catch (_: Exception) { "" }
                        } else ""
                        // DATA 列被隐藏时用 RELATIVE_PATH 兜底，注意补前导斜杠
                        val path = data.ifBlank {
                            if (rel.isNotBlank()) "/storage/emulated/0/$rel/$name" else ""
                        }
                        val owner = if (iOwner >= 0) {
                            try { c.getString(iOwner) } catch (_: Exception) { null }
                        } else null
                        val taken = if (iTaken >= 0) c.getLong(iTaken) / 1000L else 0L
                        val date = if (taken > 0) taken else if (iDate >= 0) c.getLong(iDate) else 0L
                        val modified = if (iMod >= 0) c.getLong(iMod) else date
                        out += MediaItem(
                            id = id,
                            uri = root.buildUpon().appendPath(id.toString()).build().toString(),
                            path = path,
                            name = name,
                            type = if (video) 2 else 1,
                            dateTaken = date,
                            dateModified = modified,
                            width = if (iW >= 0) c.getInt(iW) else 0,
                            height = if (iH >= 0) c.getInt(iH) else 0,
                            size = if (iSize >= 0) c.getLong(iSize) else 0L,
                            duration = if (video && iDur >= 0) c.getLong(iDur) else 0L,
                            source = Classifier.source(rel.ifBlank { path }, owner),
                            screenshot = Classifier.isScreenshot(rel.ifBlank { path }, name),
                            favorite = if (iFav >= 0) {
                                try { c.getInt(iFav) == 1 } catch (_: Exception) { false }
                            } else false,
                            tags = Classifier.festival(date)
                        )
                    }
                }
            } catch (_: Throwable) {
                // 当前 projection 在这台设备上不可用，继续尝试精简版
            }
            if (out.isNotEmpty() || proj.contentEquals(base)) return out
        }
        return emptyList()
    }

    /** 快扫：元数据结构化，不计算指纹。保留用户已设的收藏/隐藏/相册状态。 */
    fun scanFast(ctx: Context, store: Store) {
        val old = store.media().associateBy { it.id }
        val fresh = query(ctx, false) + query(ctx, true)
        val merged = fresh.map { m ->
            val prev = old[m.id]
            if (prev == null) m
            else m.copy(
                favorite = prev.favorite || m.favorite,
                hidden = prev.hidden,
                city = prev.city, province = prev.province,
                lat = prev.lat, lng = prev.lng,
                tags = prev.tags, faces = prev.faces, score = prev.score,
                dhash = prev.dhash, phash = prev.phash, md5 = prev.md5,
                deletedAt = prev.deletedAt
            )
        }
        store.upsertMedia(merged)
    }

    /** 后台重分析：GPS + 指纹 + 质量。分批，避免长事务。 */
    suspend fun analyze(ctx: Context, store: Store, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }) = withContext(Dispatchers.IO) {
        val pending = store.media("dhash='' AND type=1 AND deletedAt=0", limit = 400)
        pending.forEachIndexed { idx, m ->
            val file = m.path
            var lat = 0.0; var lng = 0.0
            try {
                val exif = ExifInterface(file)
                val ll = exif.latLong
                if (ll != null) { lat = ll[0]; lng = ll[1] }
            } catch (_: Throwable) { }
            val (city, province) = Classifier.locate(lat, lng)
            val dh = Hasher.dhash(file)
            val q = Hasher.quality(file)
            store.patchMedia(
                m.id,
                "lat" to lat, "lng" to lng, "city" to city, "province" to province,
                "dhash" to dh, "score" to q.score,
                "tags" to listOf(m.tags, Classifier.festival(m.dateTaken))
                    .filter { it.isNotBlank() }.distinct().joinToString(",")
            )
            onProgress(idx + 1, pending.size)
        }
        pending.size
    }

    /** MD5 单独跑（最耗时），用于精确重复检测。 */
    suspend fun analyzeMd5(store: Store, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }) = withContext(Dispatchers.IO) {
        val pending = store.media("md5='' AND type=1 AND deletedAt=0", limit = 300)
        pending.forEachIndexed { idx, m ->
            store.patchMedia(m.id, "md5" to Hasher.md5(m.path))
            onProgress(idx + 1, pending.size)
        }
        pending.size
    }
}
