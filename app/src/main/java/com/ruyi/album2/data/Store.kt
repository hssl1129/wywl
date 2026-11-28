package com.ruyi.album2.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** 媒体主索引。一条记录对应 MediaStore 里的一个 image/video。 */
data class MediaItem(
    val id: Long = 0,
    val uri: String = "",
    val path: String = "",
    val name: String = "",
    val type: Int = 1,                 // 1=图片 2=视频
    val dateTaken: Long = 0,           // 秒
    val dateModified: Long = 0,        // 秒
    val width: Int = 0,
    val height: Int = 0,
    val size: Long = 0,
    val duration: Long = 0,            // 毫秒
    val source: String = "",           // 来源 APP / 相机 / 未知
    val screenshot: Boolean = false,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val city: String = "",
    val province: String = "",
    val tags: String = "",             // 逗号分隔的场景标签
    val faces: Int = 0,
    val score: Float = 0f,             // 美感/清晰度综合分 0..100
    val dhash: String = "",
    val phash: String = "",
    val md5: String = "",
    val deletedAt: Long = 0            // >0 = 在 30 天回收站中
)

data class Album(
    val id: Long = 0,
    val name: String = "",
    val type: String = "manual",       // manual / smart / hidden
    val coverUri: String = "",
    val createdAt: Long = 0,
    val pinned: Boolean = false
)

data class FaceCluster(
    val id: Long = 0,
    val name: String = "",
    val thumbUri: String = "",
    val sampleCount: Int = 0,
    val signature: String = ""
)

data class DupGroup(
    val id: Long = 0,
    val hash: String = "",
    val bestMediaId: Long = 0,
    val memberCount: Int = 0,
    val kind: String = "similar",      // exact / similar / bad
    val freedBytes: Long = 0,
    val reason: String = ""
)

class Store(ctx: Context) : SQLiteOpenHelper(ctx, "ruyi_album2.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE media (
                id INTEGER PRIMARY KEY, uri TEXT, path TEXT, name TEXT,
                type INTEGER, dateTaken INTEGER, dateModified INTEGER,
                width INTEGER, height INTEGER, size INTEGER, duration INTEGER,
                source TEXT, screenshot INTEGER, favorite INTEGER, hidden INTEGER,
                lat REAL, lng REAL, city TEXT, province TEXT, tags TEXT,
                faces INTEGER, score REAL, dhash TEXT, phash TEXT, md5 TEXT,
                deletedAt INTEGER
            )"""
        )
        db.execSQL("CREATE INDEX idx_media_time ON media(dateTaken DESC)")
        db.execSQL("CREATE INDEX idx_media_hash ON media(dhash)")
        db.execSQL("CREATE INDEX idx_media_md5 ON media(md5)")
        db.execSQL("CREATE INDEX idx_media_city ON media(city)")
        db.execSQL("CREATE INDEX idx_media_src ON media(source)")

        db.execSQL(
            """CREATE TABLE album (
                id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, type TEXT,
                coverUri TEXT, createdAt INTEGER, pinned INTEGER
            )"""
        )
        db.execSQL(
            """CREATE TABLE album_media (
                albumId INTEGER, mediaId INTEGER, addedAt INTEGER,
                PRIMARY KEY (albumId, mediaId)
            )"""
        )
        db.execSQL(
            """CREATE TABLE face (
                id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, thumbUri TEXT,
                sampleCount INTEGER, signature TEXT
            )"""
        )
        db.execSQL(
            """CREATE TABLE media_face (
                mediaId INTEGER, faceId INTEGER, bbox TEXT,
                PRIMARY KEY (mediaId, faceId)
            )"""
        )
        db.execSQL(
            """CREATE TABLE location (
                mediaId INTEGER PRIMARY KEY, lat REAL, lng REAL,
                city TEXT, province TEXT
            )"""
        )
        db.execSQL(
            """CREATE TABLE dup_group (
                id INTEGER PRIMARY KEY AUTOINCREMENT, hash TEXT, bestMediaId INTEGER,
                memberCount INTEGER, kind TEXT, freedBytes INTEGER, reason TEXT
            )"""
        )
        db.execSQL(
            """CREATE TABLE clean_task (
                id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT, createdAt INTEGER,
                status TEXT, freedBytes INTEGER
            )"""
        )
        db.execSQL(
            """CREATE TABLE search_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT, keyword TEXT, createdAt INTEGER
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        db.execSQL("DROP TABLE IF EXISTS media")
        db.execSQL("DROP TABLE IF EXISTS album")
        db.execSQL("DROP TABLE IF EXISTS album_media")
        db.execSQL("DROP TABLE IF EXISTS face")
        db.execSQL("DROP TABLE IF EXISTS media_face")
        db.execSQL("DROP TABLE IF EXISTS location")
        db.execSQL("DROP TABLE IF EXISTS dup_group")
        db.execSQL("DROP TABLE IF EXISTS clean_task")
        db.execSQL("DROP TABLE IF EXISTS search_history")
        onCreate(db)
    }

    // ---------- media ----------

    private fun MediaItem.values() = ContentValues().apply {
        put("id", id); put("uri", uri); put("path", path); put("name", name)
        put("type", type); put("dateTaken", dateTaken); put("dateModified", dateModified)
        put("width", width); put("height", height); put("size", size); put("duration", duration)
        put("source", source); put("screenshot", if (screenshot) 1 else 0)
        put("favorite", if (favorite) 1 else 0); put("hidden", if (hidden) 1 else 0)
        put("lat", lat); put("lng", lng); put("city", city); put("province", province)
        put("tags", tags); put("faces", faces); put("score", score)
        put("dhash", dhash); put("phash", phash); put("md5", md5); put("deletedAt", deletedAt)
    }

    fun upsertMedia(items: List<MediaItem>) {
        writableDatabase.beginTransaction()
        try {
            items.forEach { writableDatabase.insertWithOnConflict(
                "media", null, it.values(), SQLiteDatabase.CONFLICT_REPLACE
            ) }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

    fun countMedia(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM media", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }

    /** 条件查询。where 不含 WHERE 关键字。 */
    fun media(
        where: String = "1=1",
        args: Array<String> = emptyArray(),
        order: String = "dateTaken DESC",
        limit: Int = 0
    ): List<MediaItem> {
        val sql = "SELECT * FROM media WHERE $where ORDER BY $order" +
            (if (limit > 0) " LIMIT $limit" else "")
        return readableDatabase.rawQuery(sql, args).use { it.toMedia() }
    }

    fun mediaById(id: Long): MediaItem? =
        readableDatabase.rawQuery("SELECT * FROM media WHERE id=?", arrayOf(id.toString())).use {
            it.toMedia().firstOrNull()
        }

    fun mediaByIds(ids: List<Long>): List<MediaItem> {
        if (ids.isEmpty()) return emptyList()
        val marks = ids.joinToString(",") { "?" }
        return readableDatabase.rawQuery(
            "SELECT * FROM media WHERE id IN ($marks)", ids.map { it.toString() }.toTypedArray()
        ).use { it.toMedia() }
    }

    fun patchMedia(id: Long, vararg pairs: Pair<String, Any>) {
        if (pairs.isEmpty()) return
        val cv = ContentValues()
        pairs.forEach { (k, v) -> when (v) {
            is String -> cv.put(k, v); is Int -> cv.put(k, v); is Long -> cv.put(k, v)
            is Float -> cv.put(k, v); is Double -> cv.put(k, v); is Boolean -> cv.put(k, if (v) 1 else 0)
        } }
        writableDatabase.update("media", cv, "id=?", arrayOf(id.toString()))
    }

    fun deleteMedia(ids: List<Long>) {
        if (ids.isEmpty()) return
        val marks = ids.joinToString(",") { "?" }
        writableDatabase.delete("media", "id IN ($marks)", ids.map { it.toString() }.toTypedArray())
        writableDatabase.delete("album_media", "mediaId IN ($marks)", ids.map { it.toString() }.toTypedArray())
        writableDatabase.delete("media_face", "mediaId IN ($marks)", ids.map { it.toString() }.toTypedArray())
    }

    private fun Cursor.toMedia(): List<MediaItem> {
        val out = ArrayList<MediaItem>()
        while (moveToNext()) {
            out += MediaItem(
                id = getLong(getColumnIndexOrThrow("id")),
                uri = getString(getColumnIndexOrThrow("uri")) ?: "",
                path = getString(getColumnIndexOrThrow("path")) ?: "",
                name = getString(getColumnIndexOrThrow("name")) ?: "",
                type = getInt(getColumnIndexOrThrow("type")),
                dateTaken = getLong(getColumnIndexOrThrow("dateTaken")),
                dateModified = getLong(getColumnIndexOrThrow("dateModified")),
                width = getInt(getColumnIndexOrThrow("width")),
                height = getInt(getColumnIndexOrThrow("height")),
                size = getLong(getColumnIndexOrThrow("size")),
                duration = getLong(getColumnIndexOrThrow("duration")),
                source = getString(getColumnIndexOrThrow("source")) ?: "",
                screenshot = getInt(getColumnIndexOrThrow("screenshot")) == 1,
                favorite = getInt(getColumnIndexOrThrow("favorite")) == 1,
                hidden = getInt(getColumnIndexOrThrow("hidden")) == 1,
                lat = getDouble(getColumnIndexOrThrow("lat")),
                lng = getDouble(getColumnIndexOrThrow("lng")),
                city = getString(getColumnIndexOrThrow("city")) ?: "",
                province = getString(getColumnIndexOrThrow("province")) ?: "",
                tags = getString(getColumnIndexOrThrow("tags")) ?: "",
                faces = getInt(getColumnIndexOrThrow("faces")),
                score = getFloat(getColumnIndexOrThrow("score")),
                dhash = getString(getColumnIndexOrThrow("dhash")) ?: "",
                phash = getString(getColumnIndexOrThrow("phash")) ?: "",
                md5 = getString(getColumnIndexOrThrow("md5")) ?: "",
                deletedAt = getLong(getColumnIndexOrThrow("deletedAt"))
            )
        }
        return out
    }

    // ---------- album ----------

    fun albums(): List<Album> = readableDatabase.rawQuery(
        "SELECT * FROM album ORDER BY pinned DESC, createdAt DESC", null
    ).use { c ->
        val out = ArrayList<Album>()
        while (c.moveToNext()) out += Album(
            c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "manual",
            c.getString(3) ?: "", c.getLong(4), c.getInt(5) == 1
        )
        out
    }

    fun createAlbum(name: String, type: String = "manual"): Long {
        writableDatabase.insert("album", null, ContentValues().apply {
            put("name", name); put("type", type); put("createdAt", System.currentTimeMillis() / 1000)
        })
        return readableDatabase.rawQuery("SELECT last_insert_rowid()", null).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }
    }

    fun renameAlbum(id: Long, name: String) {
        writableDatabase.update("album", ContentValues().apply { put("name", name) },
            "id=?", arrayOf(id.toString()))
    }

    fun deleteAlbum(id: Long) {
        writableDatabase.delete("album", "id=?", arrayOf(id.toString()))
        writableDatabase.delete("album_media", "albumId=?", arrayOf(id.toString()))
    }

    fun addToAlbum(albumId: Long, mediaIds: List<Long>) {
        writableDatabase.beginTransaction()
        try {
            mediaIds.forEach {
                writableDatabase.insertWithOnConflict("album_media", null, ContentValues().apply {
                    put("albumId", albumId); put("mediaId", it)
                    put("addedAt", System.currentTimeMillis() / 1000)
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

    fun removeFromAlbum(albumId: Long, mediaId: Long) {
        writableDatabase.delete("album_media", "albumId=? AND mediaId=?",
            arrayOf(albumId.toString(), mediaId.toString()))
    }

    fun albumMediaIds(albumId: Long): List<Long> =
        readableDatabase.rawQuery(
            "SELECT mediaId FROM album_media WHERE albumId=? ORDER BY addedAt DESC",
            arrayOf(albumId.toString())
        ).use { c ->
            val out = ArrayList<Long>()
            while (c.moveToNext()) out += c.getLong(0)
            out
        }

    fun albumMedia(albumId: Long): List<MediaItem> = mediaByIds(albumMediaIds(albumId))

    fun setAlbumCover(albumId: Long, uri: String) {
        writableDatabase.update("album", ContentValues().apply { put("coverUri", uri) },
            "id=?", arrayOf(albumId.toString()))
    }

    // ---------- face ----------

    fun faces(): List<FaceCluster> = readableDatabase.rawQuery(
        "SELECT * FROM face ORDER BY sampleCount DESC", null
    ).use { c ->
        val out = ArrayList<FaceCluster>()
        while (c.moveToNext()) out += FaceCluster(
            c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3), c.getString(4) ?: ""
        )
        out
    }

    fun createFace(name: String, thumbUri: String, signature: String): Long {
        writableDatabase.insert("face", null, ContentValues().apply {
            put("name", name); put("thumbUri", thumbUri); put("sampleCount", 1); put("signature", signature)
        })
        return readableDatabase.rawQuery("SELECT last_insert_rowid()", null).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }
    }

    fun renameFace(id: Long, name: String) {
        writableDatabase.update("face", ContentValues().apply { put("name", name) },
            "id=?", arrayOf(id.toString()))
    }

    fun deleteFace(id: Long) {
        writableDatabase.delete("face", "id=?", arrayOf(id.toString()))
        writableDatabase.delete("media_face", "faceId=?", arrayOf(id.toString()))
    }

    fun addMediaFace(mediaId: Long, faceId: Long, bbox: String) {
        writableDatabase.insertWithOnConflict("media_face", null, ContentValues().apply {
            put("mediaId", mediaId); put("faceId", faceId); put("bbox", bbox)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        writableDatabase.execSQL(
            "UPDATE face SET sampleCount=sampleCount+1 WHERE id=?", arrayOf(faceId.toString())
        )
    }

    fun faceMediaIds(faceId: Long): List<Long> =
        readableDatabase.rawQuery(
            "SELECT mediaId FROM media_face WHERE faceId=?", arrayOf(faceId.toString())
        ).use { c ->
            val out = ArrayList<Long>()
            while (c.moveToNext()) out += c.getLong(0)
            out
        }

    // ---------- dup / clean / history ----------

    fun saveDupGroups(groups: List<DupGroup>) {
        writableDatabase.delete("dup_group", null, null)
        writableDatabase.beginTransaction()
        try {
            groups.forEach {
                writableDatabase.insert("dup_group", null, ContentValues().apply {
                    put("hash", it.hash); put("bestMediaId", it.bestMediaId)
                    put("memberCount", it.memberCount); put("kind", it.kind)
                    put("freedBytes", it.freedBytes); put("reason", it.reason)
                })
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

    fun dupGroups(): List<DupGroup> = readableDatabase.rawQuery(
        "SELECT * FROM dup_group ORDER BY freedBytes DESC", null
    ).use { c ->
        val out = ArrayList<DupGroup>()
        while (c.moveToNext()) out += DupGroup(
            c.getLong(0), c.getString(1) ?: "", c.getLong(2), c.getInt(3),
            c.getString(4) ?: "similar", c.getLong(5), c.getString(6) ?: ""
        )
        out
    }

    fun clearDupGroups() { writableDatabase.delete("dup_group", null, null) }

    fun addHistory(keyword: String) {
        writableDatabase.delete("search_history", "keyword=?", arrayOf(keyword))
        writableDatabase.insert("search_history", null, ContentValues().apply {
            put("keyword", keyword); put("createdAt", System.currentTimeMillis() / 1000)
        })
    }

    fun histories(): List<String> = readableDatabase.rawQuery(
        "SELECT keyword FROM search_history ORDER BY createdAt DESC LIMIT 12", null
    ).use { c ->
        val out = ArrayList<String>()
        while (c.moveToNext()) out += c.getString(0) ?: ""
        out
    }

    fun clearHistory() { writableDatabase.delete("search_history", null, null) }
}
