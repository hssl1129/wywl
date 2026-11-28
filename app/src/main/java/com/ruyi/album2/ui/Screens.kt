package com.ruyi.album2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ruyi.album2.data.MediaItem
import com.ruyi.album2.domain.Classifier

@Composable
fun SearchScreen(vm: AppViewModel, onClose: () -> Unit, onRefresh: () -> Unit, onDetail: (Detail) -> Unit) {
    var q by remember { mutableStateOf("") }
    val results = if (q.isBlank()) emptyList() else vm.search(q)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.Default.ArrowBack, "返回") }
            OutlinedTextField(
                value = q, onValueChange = { q = it },
                placeholder = { Text("搜索照片、人物、地点、来源…") },
                singleLine = true, modifier = Modifier.weight(1f)
            )
        }
        if (q.isBlank()) {
            SectionTitle("搜索历史", if (vm.histories.isNotEmpty()) "清空" else null) {
                vm.clearHistory(); onRefresh()
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.histories.take(8).forEach { h ->
                    Text(h, Modifier.clickable { q = h }.background(
                        MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)
                    ).padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 13.sp)
                }
            }
            SectionTitle("试试搜索")
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("人物", "截图", "视频", "收藏", "相机", "微信", "节日").forEach { h ->
                    Text(h, Modifier.clickable { q = h }.background(
                        MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp)
                    ).padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            Text("找到 ${results.size} 项", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (results.isEmpty()) EmptyHint("没有找到匹配的照片")
            else MediaGrid(results, onClick = { onDetail(Detail("photo", it.id, it.name)) })
        }
    }
}

@Composable
fun DetailScreen(vm: AppViewModel, d: Detail, onBack: () -> Unit, onRefresh: () -> Unit) {
    when (d.kind) {
        "clean" -> CleanScreen(vm, onBack, onRefresh)
        "photo" -> {
            val m = vm.media.firstOrNull { it.id == d.id }
            if (m == null) EmptyHint("照片不存在") else PhotoViewer(vm, m, onBack)
        }
        "newalbum" -> {
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onBack,
                title = { Text("新建相册") },
                text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("相册名称") }) },
                confirmButton = {
                    TextButton(onClick = { if (name.isNotBlank()) { vm.createAlbum(name.trim()); onBack() } }) {
                        Text("创建")
                    }
                },
                dismissButton = { TextButton(onBack) { Text("取消") } }
            )
        }
        else -> GridDetail(vm, d, onBack, onRefresh)
    }
}

@Composable
private fun PhotoViewer(vm: AppViewModel, m: MediaItem, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = m.uri, contentDescription = m.name, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().clickable { onBack() }
        )
        Row(Modifier.align(Alignment.TopStart).padding(8.dp)) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, "返回", tint = Color.White) }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(16.dp).background(
                Color.Black.copy(alpha = 0.55f), RoundedCornerShape(24.dp)
            ).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton({ vm.toggleFavorite(m.id) }) {
                Icon(if (m.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    "收藏", tint = if (m.favorite) Color(0xFFFF6B6F) else Color.White)
            }
            IconButton({ vm.setHidden(listOf(m.id), !m.hidden); onBack() }) {
                Icon(if (m.hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    "隐藏", tint = Color.White)
            }
            IconButton({ vm.trash(listOf(m.id)); onBack() }) {
                Icon(Icons.Default.Delete, "删除", tint = Color.White)
            }
        }
    }
}

@Composable
private fun GridDetail(vm: AppViewModel, d: Detail, onBack: () -> Unit, onRefresh: () -> Unit) {
    val all = vm.media
    val items: List<MediaItem> = when (d.kind) {
        "all" -> vm.visible
        "camera" -> vm.visible.filter { it.source == "相机" }
        "video" -> vm.visible.filter { it.type == 2 }
        "favorite" -> vm.visible.filter { it.favorite }
        "screenshot" -> vm.visible.filter { it.screenshot }
        "person" -> if (d.id > 0) vm.faceMedia(d.id) else vm.visible.filter { it.faces > 0 }
        "album" -> vm.albumMedia(d.id)
        "city" -> vm.visible.filter { it.city == d.title }
        "festival" -> vm.visible.filter { it.tags.contains(d.title) }
        "bucket" -> vm.visible.filter {
            Classifier.timeBucket(it.dateTaken) == d.title || it.tags.startsWith(d.title)
        }
        "source" -> vm.visible.filter { it.source == d.title }
        "search" -> vm.search(d.title)
        "hidden" -> vm.hiddenList
        "trash" -> vm.trashed
        else -> vm.visible
    }

    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<MediaItem?>(null) }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, "返回") }
            Column(Modifier.weight(1f)) {
                Text(d.title.ifBlank { "照片" }, fontWeight = FontWeight.SemiBold)
                Text("${items.size} 项", fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (d.kind != "hidden" && d.kind != "trash") {
                IconButton({ selectMode = !selectMode; selected = emptySet() }) {
                    Text("选", color = MaterialTheme.colorScheme.primary)
                }
            }
            if (d.kind == "trash") {
                IconButton({ vm.emptyTrash(); onRefresh() }) { Icon(Icons.Default.Delete, "清空") }
            }
        }

        if (selectMode) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton({ selected.forEach { vm.toggleFavorite(it) }; selected = emptySet() }) {
                    Icon(Icons.Default.FavoriteBorder, "收藏")
                }
                IconButton({ vm.setHidden(selected.toList(), true); selected = emptySet(); selectMode = false }) {
                    Icon(Icons.Default.VisibilityOff, "隐藏")
                }
                IconButton({ showAddDialog = true }) { Icon(Icons.Default.Add, "加入相册") }
                IconButton({ vm.trash(selected.toList()); selected = emptySet(); selectMode = false }) {
                    Icon(Icons.Default.Delete, "移入回收站")
                }
            }
        }

        if (d.kind == "hidden") {
            Text("长按照片可取消隐藏", Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (items.isEmpty()) EmptyHint("这里还没有照片")
        else MediaGrid(
            items = items,
            selected = selected,
            selectionMode = selectMode,
            onToggle = { id -> selected = if (id in selected) selected - id else selected + id },
            onClick = { m ->
                if (d.kind == "hidden") { vm.setHidden(listOf(m.id), false); onRefresh() }
                else if (d.kind == "trash") { vm.restore(listOf(m.id)); onRefresh() }
                else viewing = m
            }
        )
    }
    viewing?.let { m -> PhotoViewer(vm, m, onBack = { viewing = null }) }
    }

    if (showAddDialog) {
        var albumName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("加入相册") },
            text = {
                Column {
                    vm.albums.forEach { a ->
                        Text(a.name, Modifier.clickable {
                            vm.addToAlbum(a.id, selected.toList())
                            selected = emptySet(); selectMode = false; showAddDialog = false
                        }.padding(vertical = 10.dp))
                    }
                    OutlinedTextField(value = albumName, onValueChange = { albumName = it },
                        label = { Text("或新建相册") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (albumName.isNotBlank()) {
                        val id = vm.createAlbum(albumName.trim())
                        vm.addToAlbum(id, selected.toList())
                        selected = emptySet(); selectMode = false; showAddDialog = false
                    }
                }) { Text("新建并加入") }
            },
            dismissButton = { TextButton({ showAddDialog = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun CleanScreen(vm: AppViewModel, onBack: () -> Unit, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Default.ArrowBack, "返回") }
            Text("清理报告", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            TextButton({ vm.rebuildClean(); onRefresh() }) { Text("重新分析") }
        }
        val totalMb = vm.groups.sumOf { it.freedBytes } / 1048576.0
        Text("预计可整理 ${"%.1f".format(totalMb)} MB", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontSize = 22.sp, fontWeight = FontWeight.Bold, color = RuyiRed)
        Text("AI 只给建议，确认后进入 30 天回收站，不会直接删除", Modifier.padding(horizontal = 16.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (vm.groups.isEmpty()) {
            EmptyHint("暂时没有需要清理的照片，真干净！")
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                items(vm.groups.size) { i ->
                    val g = vm.groups[i]
                    val members = vm.cleanMembers(g)
                    val toClean = members.filter { it.id != g.bestMediaId }.take(12)
                    val kindLabel = when (g.kind) {
                        "exact" -> "完全重复"
                        "bad" -> "疑似废片"
                        else -> "相似照片"
                    }
                    androidx.compose.material3.Card(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(kindLabel, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text("${"%.1f".format(g.freedBytes / 1048576.0)} MB",
                                    color = RuyiRed, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(g.reason, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (g.bestMediaId > 0) {
                                    vm.media.firstOrNull { it.id == g.bestMediaId }?.let { best ->
                                        Column {
                                            Thumb(best.uri, Modifier.size(58.dp), radius = 8)
                                            Text("保留", fontSize = 10.sp, color = KeepGreen)
                                        }
                                    }
                                }
                                toClean.take(5).forEach { m ->
                                    Column {
                                        Thumb(m.uri, Modifier.size(58.dp), radius = 8)
                                        Text("清理", fontSize = 10.sp, color = DeleteRed)
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val ids = members.filter { it.id != g.bestMediaId }.map { it.id }
                                    vm.trash(ids); vm.rebuildClean(); onRefresh()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("确认清理 ${g.memberCount} 张（进回收站）") }
                        }
                    }
                }
            }
        }
    }
}
