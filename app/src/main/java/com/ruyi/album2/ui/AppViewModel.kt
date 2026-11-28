package com.ruyi.album2.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.ruyi.album2.RuyiApp
import com.ruyi.album2.data.Album
import com.ruyi.album2.data.MediaItem
import com.ruyi.album2.data.Scanner
import com.ruyi.album2.domain.Cleaner

class AppViewModel : ViewModel() {

    private val store get() = RuyiApp.store

    var media by mutableStateOf<List<MediaItem>>(emptyList()); private set
    var albums by mutableStateOf<List<Album>>(emptyList()); private set
    var faces by mutableStateOf<List<com.ruyi.album2.data.FaceCluster>>(emptyList()); private set
    var groups by mutableStateOf<List<com.ruyi.album2.data.DupGroup>>(emptyList()); private set
    var histories by mutableStateOf<List<String>>(emptyList()); private set

    // 扫描状态：用于空页面诊断与手动重试
    var scanning by mutableStateOf(false); private set
    var scanMessage by mutableStateOf(""); private set
    var scanCount by mutableStateOf(0); private set

    val visible get() = media.filter { !it.hidden && it.deletedAt == 0L }
    val trashed get() = media.filter { it.deletedAt > 0 }
    val hiddenList get() = media.filter { it.hidden && it.deletedAt == 0L }

    /** 只从本地索引读取，不访问 MediaStore。 */
    fun refresh() {
        media = store.media()
        albums = store.albums()
        faces = store.faces()
        groups = store.dupGroups()
        histories = store.histories()
    }

    /**
     * 真正去 MediaStore 扫描并刷新界面。
     * 权限授予、页面回到前台、用户点「重新扫描」时都会调用。
     */
    suspend fun sync(ctx: Context) {
        if (scanning) return
        scanning = true
        scanMessage = "正在扫描照片…"
        try {
            Scanner.scanFast(ctx, store)
            refresh()
            scanCount = media.size
            scanMessage = if (scanCount == 0) {
                "没有扫描到照片，请确认已允许访问全部照片"
            } else {
                "已同步 $scanCount 项"
            }
        } catch (e: SecurityException) {
            scanMessage = "没有相册权限，请在系统设置中授予"
        } catch (e: Exception) {
            scanMessage = "扫描失败：${e.message ?: "未知错误"}"
        } finally {
            scanning = false
        }
    }

    fun toggleFavorite(id: Long) {
        val m = store.mediaById(id) ?: return
        store.patchMedia(id, "favorite" to !m.favorite)
        refresh()
    }

    fun setHidden(ids: List<Long>, hidden: Boolean) {
        ids.forEach { store.patchMedia(it, "hidden" to hidden) }
        refresh()
    }

    /** 移入 30 天回收站（仅索引层，不直接删除系统文件）。 */
    fun trash(ids: List<Long>) {
        val now = System.currentTimeMillis() / 1000
        ids.forEach { store.patchMedia(it, "deletedAt" to now) }
        refresh()
    }

    fun restore(ids: List<Long>) {
        ids.forEach { store.patchMedia(it, "deletedAt" to 0L) }
        refresh()
    }

    /** 彻底移出索引。系统文件仍保留，可随时通过文件管理器找到。 */
    fun purge(ids: List<Long>) { store.deleteMedia(ids); refresh() }

    fun emptyTrash() {
        purge(trashed.map { it.id })
    }

    fun createAlbum(name: String): Long {
        val id = store.createAlbum(name)
        refresh()
        return id
    }

    fun renameAlbum(id: Long, name: String) { store.renameAlbum(id, name); refresh() }
    fun deleteAlbum(id: Long) { store.deleteAlbum(id); refresh() }
    fun addToAlbum(albumId: Long, ids: List<Long>) { store.addToAlbum(albumId, ids); refresh() }
    fun albumMedia(id: Long) = store.albumMedia(id)

    fun renameFace(id: Long, name: String) { store.renameFace(id, name); refresh() }
    fun deleteFace(id: Long) { store.deleteFace(id); refresh() }
    fun faceMedia(id: Long) = store.mediaByIds(store.faceMediaIds(id))

    fun rebuildClean() { groups = Cleaner.build(store) }
    fun cleanMembers(g: com.ruyi.album2.data.DupGroup) = Cleaner.members(store, g)

    fun search(q: String): List<MediaItem> {
        if (q.isBlank()) return emptyList()
        if (q.length >= 2) store.addHistory(q.trim())
        val key = q.trim().lowercase()
        return visible.filter {
            it.name.lowercase().contains(key) || it.path.lowercase().contains(key) ||
            it.source.lowercase().contains(key) || it.city.contains(key) ||
            it.province.contains(key) || it.tags.lowercase().contains(key) ||
            (key == "收藏" && it.favorite) || (key == "截图" && it.screenshot) ||
            (key == "视频" && it.type == 2) || (key == "人物" && it.faces > 0) ||
            (key == "节日" && it.tags.isNotBlank())
        }
    }

    fun clearHistory() { store.clearHistory(); refresh() }
}
