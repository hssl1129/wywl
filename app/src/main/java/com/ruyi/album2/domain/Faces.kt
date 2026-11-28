package com.ruyi.album2.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.ruyi.album2.data.FaceCluster
import com.ruyi.album2.data.MediaItem
import com.ruyi.album2.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** 端侧人脸检测 → 64bit 签名 → 汉明距离聚类。提供手动重命名/合并入口。 */
object Faces {

    private fun detector() = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setMinFaceSize(0.12f)
            .enableTracking()
            .build()
    )

    /** 从人脸框裁剪出缩略图并生成感知签名（9×8 dHash）。 */
    private fun signature(ctx: Context, uri: Uri, box: Rect): Pair<String, Bitmap?> {
        return try {
            val fd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: return "" to null
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val full = fd.use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, opts) }
                ?: return "" to null
            val scale = 1f / 4f
            val l = max(0, (box.left * scale).toInt())
            val t = max(0, (box.top * scale).toInt())
            val r = minOf(full.width, (box.right * scale).toInt())
            val b = minOf(full.height, (box.bottom * scale).toInt())
            if (r - l < 8 || b - t < 8) return "" to null
            val faceBmp = Bitmap.createBitmap(full, l, t, r - l, b - t)
            val small = Bitmap.createScaledBitmap(faceBmp, 9, 8, true)
            val px = IntArray(72)
            small.getPixels(px, 0, 9, 0, 0, 9, 8)
            val g = IntArray(72) { i ->
                val p = px[i]
                (77 * (p shr 16 and 255) + 150 * (p shr 8 and 255) + 29 * (p and 255)) shr 8
            }
            var hi = 0L; var lo = 0L
            for (y in 0 until 8) for (x in 0 until 8) {
                val idx = y * 8 + x
                if (g[y * 9 + x] > g[y * 9 + x + 1]) {
                    if (idx < 32) lo = lo or (1L shl idx) else hi = hi or (1L shl (idx - 32))
                }
            }
            "%08x%08x".format(hi, lo) to faceBmp
        } catch (_: Throwable) { "" to null }
    }

    private fun dist(a: String, b: String): Int = Hasher.hamming(a, b)

    suspend fun analyze(ctx: Context, store: Store, onProgress: (Int, Int) -> Unit = { _, _ -> }) = withContext(Dispatchers.IO) {
        val pending = store.media("faces=0 AND type=1 AND deletedAt=0", limit = 150)
        val det = detector()
        val clusters = store.faces().toMutableList()
        var handled = 0
        try {
            for (m: MediaItem in pending) {
                val facesFound: List<Face> = try {
                    Tasks.await(det.process(InputImage.fromFilePath(ctx, Uri.parse(m.uri))))
                } catch (_: Throwable) { emptyList() }

                facesFound.forEachIndexed { fi, face ->
                    val (sig, thumb) = signature(ctx, Uri.parse(m.uri), face.boundingBox)
                    if (sig.isBlank()) return@forEachIndexed
                    val matched = clusters.minByOrNull { dist(sig, it.signature) }
                    val target: FaceCluster = if (matched != null && dist(sig, matched.signature) <= 13) {
                        matched
                    } else {
                        val name = "人物 ${clusters.size + 1}"
                        val id = store.createFace(name = name, thumbUri = m.uri, signature = sig)
                        val created = FaceCluster(id, name, m.uri, 0, sig)
                        clusters += created
                        created
                    }
                    store.addMediaFace(m.id, target.id, face.boundingBox.toString())
                }
                store.patchMedia(m.id, "faces" to facesFound.size)
                handled++
                onProgress(handled, pending.size)
            }
        } finally { det.close() }
        handled
    }
}
