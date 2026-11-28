package com.ruyi.album2.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ruyi.album2.RuyiApp
import com.ruyi.album2.data.Scanner
import com.ruyi.album2.domain.Cleaner
import com.ruyi.album2.domain.Faces

/** 后台增量分析：扫描 → GPS/指纹 → MD5 → 人脸 → 清理报告。全端侧，无网络。 */
class AnalyzerWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = try {
        val app = applicationContext as RuyiApp
        val store = app.store
        Scanner.scanFast(app, store)
        Scanner.analyze(app, store)
        Scanner.analyzeMd5(store)
        Faces.analyze(app, store)
        Cleaner.build(store)
        Result.success()
    } catch (_: Throwable) {
        Result.retry()
    }
}
