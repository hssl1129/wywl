package com.ruyi.album2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruyi.album2.data.MediaItem
import com.ruyi.album2.domain.Classifier

data class Detail(val kind: String, val id: Long = 0L, val title: String = "")

@Composable
fun MainScreen(
    vm: AppViewModel,
    onRescan: () -> Unit = {},
    permissionGranted: Boolean = true,
    onRequestPermission: () -> Unit = {}
) {
    var tab by remember { mutableIntStateOf(1) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var searching by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val items = listOf(
                    "照片" to Icons.Default.PhotoAlbum,
                    "相册" to Icons.Default.PhotoAlbum,
                    "时刻" to Icons.Default.AutoAwesome,
                    "我的" to Icons.Default.FavoriteBorder
                )
                items.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, null) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> PhotosTab(vm, { searching = true }, { detail = it },
                    onRescan, permissionGranted, onRequestPermission)
                1 -> AlbumsTab(vm, { searching = true }, { detail = it }, onRescan)
                2 -> DiscoverTab(vm, { searching = true }, { detail = it })
                3 -> MineTab(vm, { detail = it })
            }
            if (searching) SearchScreen(
                vm = vm,
                onClose = { searching = false },
                onRefresh = { vm.refresh() },
                onDetail = { detail = it }
            )
            detail?.let { d ->
                DetailScreen(vm, d, onBack = { detail = null }, onRefresh = { vm.refresh() })
            }
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    onSearch: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (onRefresh != null) IconButton(onRefresh) {
            Icon(Icons.Default.Refresh, "重新扫描照片")
        }
        if (onSearch != null) IconButton(onSearch) { Icon(Icons.Default.Search, "搜索") }
    }
}

@Composable
private fun PhotosTab(
    vm: AppViewModel,
    onSearch: () -> Unit,
    onDetail: (Detail) -> Unit,
    onRescan: () -> Unit,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit
) {
    var bucket by remember { mutableStateOf("全部") }
    val buckets = listOf("全部", "今天", "本周", "上月", "更早")
    val all = vm.visible
    val items = when (bucket) {
        "全部" -> all
        else -> all.filter { Classifier.timeBucket(it.dateTaken) == bucket ||
            (bucket == "上月" && Classifier.timeBucket(it.dateTaken) == "上个月") }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("照片", onSearch, onRescan)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            buckets.forEach {
                FilterChip(selected = bucket == it, onClick = { bucket = it }, label = { Text(it) })
            }
        }
        if (items.isEmpty()) {
            EmptyPhotos(vm, permissionGranted, onRescan, onRequestPermission)
        } else {
            MediaGrid(items, onClick = { onDetail(Detail("photo", it.id, it.name)) })
        }
    }
}

/** 空索引时的诊断页：告诉用户是没权限还是没扫到，并提供一键重试。 */
@Composable
private fun EmptyPhotos(
    vm: AppViewModel,
    permissionGranted: Boolean,
    onRescan: () -> Unit,
    onRequestPermission: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.PhotoAlbum, null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Text(
            if (!permissionGranted) "需要访问相册的权限"
            else if (vm.scanning) "正在扫描照片…"
            else "还没有找到照片",
            fontSize = 18.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            vm.scanMessage.ifBlank { "授权后点下方按钮重新扫描" },
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = if (!permissionGranted) onRequestPermission else onRescan,
            enabled = !vm.scanning
        ) {
            Text(
                if (!permissionGranted) "授予权限"
                else if (vm.scanning) "扫描中…"
                else "重新扫描照片"
            )
        }
    }
}

@Composable
private fun AlbumsTab(
    vm: AppViewModel,
    onSearch: () -> Unit,
    onDetail: (Detail) -> Unit,
    onRescan: () -> Unit
) {
    val v = vm.visible
    val camera = v.filter { it.source == "相机" }
    val videos = v.filter { it.type == 2 }
    val fav = v.filter { it.favorite }
    val shots = v.filter { it.screenshot }
    val personCount = v.count { it.faces > 0 }
    val cities = v.filter { it.city.isNotBlank() }.groupBy { it.city }
    val festivals = v.filter { it.tags.isNotBlank() }

    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar("相册", onSearch, onRescan) }

        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { BigAlbumCard("相机", camera.size, camera.firstOrNull()?.uri ?: "") { onDetail(Detail("camera")) } }
                Box(Modifier.weight(1f)) { BigAlbumCard("所有照片", v.size, v.firstOrNull()?.uri ?: "") { onDetail(Detail("all")) } }
                Box(Modifier.weight(1f)) { BigAlbumCard("视频", videos.size, videos.firstOrNull()?.uri ?: "") { onDetail(Detail("video")) } }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { BigAlbumCard("我的收藏", fav.size, fav.firstOrNull()?.uri ?: "") { onDetail(Detail("favorite")) } }
                Box(Modifier.weight(1f)) { BigAlbumCard("截屏录屏", shots.size, shots.firstOrNull()?.uri ?: "") { onDetail(Detail("screenshot")) } }
                Box(Modifier.weight(1f)) { BigAlbumCard("人物", personCount, v.firstOrNull { it.faces > 0 }?.uri ?: "") { onDetail(Detail("person")) } }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
        item {
            val pending = vm.groups.sumOf { it.memberCount }
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(RuyiRed, RuyiRedDark)))
                    .clickable { vm.rebuildClean(); onDetail(Detail("clean")) }
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, null, tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("一键整理", color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(if (pending > 0) "发现 $pending 张可整理照片" else "智能分类 · 清理建议 · 自动成册",
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                }
            }
        }

        if (cities.isNotEmpty()) {
            item { SectionTitle("地点相册") }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cities.toList().sortedByDescending { it.second.size }.take(12).forEach { (city, list) ->
                        Box(Modifier.width(104.dp)) {
                            SmallAlbumCard(city, list.size, list.first().uri) {
                                onDetail(Detail("city", title = city))
                            }
                        }
                    }
                }
            }
        }

        if (festivals.isNotEmpty()) {
            item { SectionTitle("节日时刻") }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    festivals.groupBy { it.tags.split(",").first() }.toList().take(12).forEach { (tag, list) ->
                        Box(Modifier.width(104.dp)) {
                            SmallAlbumCard(tag, list.size, list.first().uri) {
                                onDetail(Detail("festival", title = tag))
                            }
                        }
                    }
                }
            }
        }

        item { SectionTitle("更多相册") }
        item {
            LazyColumn(Modifier.height(240.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) { SmallAlbumCard("最近删除", vm.trashed.size, vm.trashed.firstOrNull()?.uri ?: "") { onDetail(Detail("trash")) } }
                        Box(Modifier.weight(1f)) { SmallAlbumCard("隐藏相册", vm.hiddenList.size, "") { onDetail(Detail("hidden")) } }
                        Box(Modifier.weight(1f)) { SmallAlbumCard("新建相册", 0, "") { onDetail(Detail("newalbum")) } }
                        Box(Modifier.weight(1f)) { SmallAlbumCard("清理报告", vm.groups.size, "") { onDetail(Detail("clean")) } }
                    }
                }
            }
        }

        if (vm.albums.isNotEmpty()) {
            item { SectionTitle("我的相册") }
            item {
                LazyColumn(Modifier.height(220.dp)) {
                    items(vm.albums.size) { i ->
                        val a = vm.albums[i]
                        Row(Modifier.fillMaxWidth().clickable { onDetail(Detail("album", a.id, a.name)) }
                            .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Thumb(a.coverUri, Modifier.size(56.dp), radius = 10)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, fontWeight = FontWeight.Medium)
                                Text("${vm.albumMedia(a.id).size} 张", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DiscoverTab(vm: AppViewModel, onSearch: () -> Unit, onDetail: (Detail) -> Unit) {
    val v = vm.visible
    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar("时刻", onSearch) }
        if (vm.histories.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.histories.forEach { h ->
                        FilterChip(selected = false, onClick = { onDetail(Detail("search", title = h)) },
                            label = { Text(h) })
                    }
                }
            }
        }
        item { SectionTitle("时间") }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val tags = v.map { it.tags.split(",").first() }.filter { it.isNotBlank() }.distinct().take(10)
                listOf("今天", "昨天", "上周", "上个月").plus(tags).forEach { tag ->
                    Box(Modifier.width(104.dp)) {
                        SmallAlbumCard(tag, v.count {
                            Classifier.timeBucket(it.dateTaken) == tag || it.tags.startsWith(tag)
                        }, v.firstOrNull { Classifier.timeBucket(it.dateTaken) == tag || it.tags.startsWith(tag) }?.uri ?: "") {
                            onDetail(Detail("bucket", title = tag))
                        }
                    }
                }
            }
        }
        item { SectionTitle("人像") }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (vm.faces.isEmpty()) {
                    Text("后台分析中，稍后自动出现人物相册", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp, modifier = Modifier.padding(vertical = 20.dp))
                }
                vm.faces.forEach { f ->
                    CirclePerson(f.name, f.thumbUri) { onDetail(Detail("person", f.id, f.name)) }
                }
            }
        }
        item { SectionTitle("地点") }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                v.filter { it.city.isNotBlank() }.groupBy { it.city }.toList()
                    .sortedByDescending { it.second.size }.take(12).forEach { (city, list) ->
                        Box(Modifier.width(104.dp)) {
                            SmallAlbumCard(city, list.size, list.first().uri) {
                                onDetail(Detail("city", title = city))
                            }
                        }
                    }
            }
        }
        item { SectionTitle("事物 · 来源") }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                v.groupBy { it.source }.toList().sortedByDescending { it.second.size }.take(10).forEach { (src, list) ->
                    Box(Modifier.width(104.dp)) {
                        SmallAlbumCard(src, list.size, list.first().uri) {
                            onDetail(Detail("source", title = src))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun MineTab(vm: AppViewModel, onDetail: (Detail) -> Unit) {
    val v = vm.visible
    val totalMb = v.sumOf { it.size } / 1048576.0
    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar("我的") }
        item {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(RuyiRed, RuyiRedDark)))
                .clickable { vm.rebuildClean(); onDetail(Detail("clean")) }.padding(20.dp)) {
                Column {
                    Text("清理报告", color = androidx.compose.ui.graphics.Color.White, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("${vm.groups.sumOf { it.memberCount }} 张可整理 · 约 ${"%.1f".format(vm.groups.sumOf { it.freedBytes } / 1048576.0)} MB",
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f), fontSize = 14.sp)
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
        item {
            val rows = listOf(
                "隐藏相册" to Icons.Default.VisibilityOff to "hidden",
                "最近删除（30 天）" to Icons.Default.DeleteOutline to "trash",
                "人物与命名" to Icons.Default.FavoriteBorder to "person",
                "我的相册" to Icons.Default.PhotoAlbum to "all"
            )
            Column(Modifier.padding(horizontal = 16.dp)) {
                rows.forEach { entry ->
                    val (label, icon) = entry.first
                    val kind = entry.second
                    Row(Modifier.fillMaxWidth().clickable { onDetail(Detail(kind)) }
                        .padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(14.dp))
                        Text(label, Modifier.weight(1f))
                        Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
        item {
            Text("共 ${v.count { it.type == 1 }} 张照片 · ${v.count { it.type == 2 }} 个视频 · ${"%.1f".format(totalMb)} MB",
                Modifier.padding(horizontal = 16.dp), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Text("如意相册 2.0 · 端侧 AI，照片永不上传", Modifier.padding(16.dp),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
