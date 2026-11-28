package com.ruyi.album2

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ruyi.album2.data.Store
import com.ruyi.album2.worker.AnalyzerWorker
import java.util.concurrent.TimeUnit

class RuyiApp : Application() {

    lateinit var store: Store
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = Store(this)
        schedule()
    }

    /** 首次安装/打开立刻做一次快扫+分析；之后充电+空闲时增量分析。 */
    private fun schedule() {
        val wm = WorkManager.getInstance(this)

        wm.enqueueUniqueWork(
            "ruyi_first_scan",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<AnalyzerWorker>().build()
        )

        val constraints = Constraints.Builder()
            .setRequiresCharging(true)
            .setRequiresDeviceIdle(true)
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()
        wm.enqueueUniquePeriodicWork(
            "ruyi_daily_analyze",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AnalyzerWorker>(1, TimeUnit.DAYS)
                .setConstraints(constraints).build()
        )
    }

    companion object {
        lateinit var instance: RuyiApp
            private set
        val store: Store get() = instance.store
    }
}
