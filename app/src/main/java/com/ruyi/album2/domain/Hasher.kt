package com.ruyi.album2.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.sqrt

/** 端侧图像指纹与质量评估：dHash / pHash / MD5 / 清晰度 / 曝光。 */
object Hasher {

    private fun decode(path: String, target: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val minSide = minOf(bounds.outWidth, bounds.outHeight)
            if (minSide <= 0) return null
            val sample = maxOf(1, minSide / target)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Throwable) { null }
    }

    private fun gray(b: Bitmap, w: Int, h: Int): IntArray {
        val small = if (b.width == w && b.height == h) b
                    else Bitmap.createScaledBitmap(b, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        return IntArray(w * h) { i ->
            val p = px[i]
            (77 * (p shr 16 and 255) + 150 * (p shr 8 and 255) + 29 * (p and 255)) shr 8
        }
    }

    /** 差值哈希：9×8 缩略图相邻像素比较，得到 64 bit。 */
    fun dhash(path: String): String {
        val b = decode(path, 72) ?: return ""
        val g = gray(b, 9, 8)
        var hi = 0L; var lo = 0L
        for (y in 0 until 8) for (x in 0 until 8) {
            val bit = if (g[y * 9 + x] > g[y * 9 + x + 1]) 1 else 0
            val idx = y * 8 + x
            if (idx < 64) {
                if (bit == 1) {
                    if (idx < 32) lo = lo or (1L shl idx) else hi = hi or (1L shl (idx - 32))
                }
            }
        }
        return "%08x%08x".format(hi, lo)
    }

    /** 感知哈希：32×32 DCT 低频 8×8。 */
    fun phash(path: String): String {
        val b = decode(path, 256) ?: return ""
        val g = gray(b, 32, 32).map { it.toDouble() }.toDoubleArray()
        val dct = DoubleArray(1024)
        for (v in 0 until 32) for (u in 0 until 32) {
            var sum = 0.0
            for (y in 0 until 32) for (x in 0 until 32) {
                sum += g[y * 32 + x] * Math.cos((x + 0.5) * u * Math.PI / 32.0) *
                    Math.cos((y + 0.5) * v * Math.PI / 32.0)
            }
            dct[v * 32 + u] = sum
        }
        val low = DoubleArray(64) { dct[(it / 8) * 32 + (it % 8)] }
        val avg = low.copyOf().sorted()[32]
        var hi = 0L; var lo = 0L
        for (i in 0 until 64) if (low[i] > avg) {
            if (i < 32) lo = lo or (1L shl i) else hi = hi or (1L shl (i - 32))
        }
        return "%08x%08x".format(hi, lo)
    }

    fun hamming(a: String, b: String): Int {
        if (a.length != 16 || b.length != 16) return 99
        return try {
            java.lang.Long.bitCount(java.lang.Long.parseUnsignedLong(a.substring(0, 8), 16) xor
                java.lang.Long.parseUnsignedLong(b.substring(0, 8), 16)) +
            java.lang.Long.bitCount(java.lang.Long.parseUnsignedLong(a.substring(8), 16) xor
                java.lang.Long.parseUnsignedLong(b.substring(8), 16))
        } catch (_: Exception) { 99 }
    }

    fun md5(path: String): String = try {
        val f = File(path)
        val md = MessageDigest.getInstance("MD5")
        if (!f.exists()) ""
        else if (f.length() <= 120L * 1024 * 1024) {
            f.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } else {
            // 超大视频：头尾各 4MB + 文件大小，避免长耗时
            f.inputStream().use { input ->
                val buf = ByteArray(64 * 1024); var left = 4 * 1024 * 1024
                while (left > 0) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n); left -= n }
            }
            md.update(f.length().toString().toByteArray())
            md.digest().joinToString("") { "%02x".format(it) } + "-p"
        }
    } catch (_: Throwable) { "" }

    data class Quality(val sharpness: Float, val brightness: Float, val score: Float)

    /** 清晰度用拉普拉斯近似（相邻像素差绝对值均值），曝光用灰度均值。 */
    fun quality(path: String): Quality {
        val b = decode(path, 320) ?: return Quality(0f, 0f, 0f)
        val g = gray(b, 64, 64).map { it.toFloat() }.toFloatArray()
        var diff = 0f
        for (y in 0 until 63) for (x in 0 until 63) {
            val i = y * 64 + x
            diff += abs(g[i] - g[i + 1]) + abs(g[i] - g[i + 64])
        }
        val sharp = diff / (63 * 63 * 2)
        val bright = g.average().toFloat()
        // 清晰度越高越好；曝光越接近 128 越好
        val sharpScore = (sharp / 18f).coerceIn(0f, 1f) * 60f
        val exposeScore = (1f - abs(bright - 128f) / 128f).coerceIn(0f, 1f) * 40f
        return Quality(sharp, bright, sharpScore + exposeScore)
    }
}
