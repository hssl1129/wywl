package com.ruyi.album2.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var vmRef: AppViewModel? = null

    /** 与相册读取相关的必要权限（通知权限不算，拒绝也不影响扫描）。 */
    private fun mediaPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    private fun requestPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) {
            mediaPermissions() + Manifest.permission.POST_NOTIFICATIONS
        } else {
            mediaPermissions()
        }

    private fun hasMediaPermission(): Boolean = mediaPermissions().all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * 关键修复：权限结果回来后必须立即重新扫描。
     * 旧版本这里回调是空的，而 Application 启动时排队的 Worker 在授权前就跑完了，
     * 导致索引一直是空的 —— 表现为「找不到照片」。
     */
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.any { it.value }
        if (granted || hasMediaPermission()) {
            lifecycleScope.launch { vmRef?.sync(this@MainActivity) }
        } else {
            vmRef?.refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!hasMediaPermission()) {
            permissionLauncher.launch(requestPermissions())
        }

        setContent {
            RuyiTheme {
                val vm: AppViewModel = viewModel()
                vmRef = vm
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    if (hasMediaPermission()) vm.sync(this@MainActivity) else vm.refresh()
                }

                MainScreen(
                    vm = vm,
                    onRescan = { scope.launch { vm.sync(this@MainActivity) } },
                    permissionGranted = hasMediaPermission(),
                    onRequestPermission = { permissionLauncher.launch(requestPermissions()) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 用户去系统设置里授权后返回，也能自动同步
        if (hasMediaPermission()) lifecycleScope.launch { vmRef?.sync(this@MainActivity) }
    }
}
