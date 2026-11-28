package com.ruyi.album.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ruyi.album.MainActivity
import com.ruyi.album.core.Place
import com.ruyi.album.core.SearchHit
import com.ruyi.album.data.MediaItem
import com.ruyi.album.util.Fmt

/* ============================================================
 * 通用网格：新页面（时间线/来源/地点/搜索/隐藏）共用
 * ============================================================ */

/** 只读浏览网格：点一下看大图，长按进入多选 */
@Composable
private fun BrowseGrid(
    items: List<MediaItem>,
    onOpen: (List<MediaItem>, Int) -> Unit,
    onHide: ((List<MediaItem>) -> Unit)? = null,
    subtitleOf: (MediaItem) -> String = { Fmt.dateTime(it.timeMs) },
) {
    val selected = remember { mutableStateListOf<Long>() }
    var selecting by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(items, key = { it.id }) { m ->
                PhotoCell(
                    item = m,
                    selected = m.id in selected,
                    onToggle = {
                        if (selecting) {
                            if (m.id in selected) selected.remove(m.id) else selected.add(m.id)
                        } else {
                            onOpen(items, items.indexOf(m))
                        }
                    },
                    onOpen = {
                        selecting = true
                        if (m.id in selected) selected.remove(m.id) else selected.add(m.id)
                    },
                    selectable = selecting,
                    footer = subtitleOf(m),
                )
            }
        }
        if (selecting) {
            Box(Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
                Button(onClick = {
                    if (selected.isNotEmpty()) onHide?.invoke(items.filter { it.id in selected })
                    selected.clear()
                    selecting = false
                }) {
                    Text(if (selected.isEmpty()) "退出多选" else "隐藏 ${selected.size} 项")
                }
            }
        }
    }
}

/** 看图：复用通用 Viewer（新页面只做浏览组织，不提供删除） */
@Composable
private fun browseViewer(
    items: List<MediaItem>,
    index: Int,
    onHide: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    Viewer(
        entries = items.map { ViewerEntry(it, Fmt.dateTime(it.timeMs) + " · " + Fmt.bytes(it.size)) },
        start = index,
        isMarked = { null },
        onToggle = {},
        onDismiss = { onDismiss() },
        actions = buildList {
            onHide?.let { hide -> add(ViewerAction(Icons.Rounded.HideImage, { "隐藏" }) { hide(it) }) }
        },
    )
}

/* ============================================================
 * 1. 时间线
 * ============================================================ */

@Composable
fun TimelineScreen(vm: MainViewModel) {
    val lib = vm.library ?: return
    BackHandler { vm.back() }
    var viewer by remember { mutableStateOf<Pair<List<MediaItem>, Int>?>(null) }

    IosPage(navBar = { IosNavBar("时间线", onBack = { vm.back() }) }) {
        if (lib.timeline.isEmpty()) {
            EmptyHint("还没有照片", "拍几张照片，或等相册扫描完成后再来")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                lib.timeline.forEach { bucket ->
                    item(key = "head_" + bucket.title) {
                        Text(
                            "${bucket.title}  ·  ${bucket.items.size}",
                            modifier = Modifier.fillMaxWidth().background(ios.bg)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            style = IosType.headline, color = ios.label,
                        )
                    }
                    item(key = "cover_" + bucket.title) {
                        val cover = bucket.cover
                        if (cover != null) {
                            AsyncImage(
                                model = cover.uri, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(170.dp)
                                    .padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        }
                        Text(
                            "查看这个月的 ${bucket.items.size} 张 ›",
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                                .iosPress { viewer = bucket.items to 0 },
                            style = IosType.body, color = ios.accent, textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
    viewer?.let { (items, idx) -> browseViewer(items, idx) { viewer = null } }
}

/* ============================================================
 * 2. 来源 APP 相册
 * ============================================================ */

@Composable
fun SourceAppsScreen(vm: MainViewModel) {
    val lib = vm.library ?: return
    BackHandler { vm.back() }
    var viewer by remember { mutableStateOf<Pair<List<MediaItem>, Int>?>(null) }
    var selectedSource by remember { mutableStateOf<String?>(null) }

    if (selectedSource != null) {
        val items = lib.sourceAlbums.firstOrNull { it.first == selectedSource }?.second ?: emptyList()
        IosPage(navBar = { IosNavBar(selectedSource!!, onBack = { selectedSource = null }) }) {
            BrowseGrid(items, onOpen = { list, i -> viewer = list to i })
        }
    } else {
        IosPage(navBar = { IosNavBar("来源相册", onBack = { vm.back() }) }) {
            LazyColumn(Modifier.fillMaxSize()) {
                item { SectionLabel("照片都来自哪里") }
                items(lib.sourceAlbums.size) { i ->
                    val (source, list) = lib.sourceAlbums[i]
                    Row(
                        Modifier.fillMaxWidth().iosPress { selectedSource = source }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = list.firstOrNull()?.uri, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(source, style = IosType.headline, color = ios.label)
                            Text("${list.size} 张 · ${Fmt.bytes(list.sumOf { it.size })}",
                                style = IosType.footnote, color = ios.secondary)
                        }
                        Text("›", style = IosType.title3, color = ios.secondary)
                    }
                }
                item { Footnote("按照片的存储路径自动识别来源，全部在本机完成") }
            }
        }
    }
    viewer?.let { (items, idx) -> browseViewer(items, idx) { viewer = null } }
}

/* ============================================================
 * 3. 地点相册
 * ============================================================ */

@Composable
fun PlacesScreen(vm: MainViewModel) {
    val lib = vm.library ?: return
    BackHandler { vm.back() }
    var viewer by remember { mutableStateOf<Pair<List<MediaItem>, Int>?>(null) }
    var selectedPlace by remember { mutableStateOf<Place?>(null) }

    if (selectedPlace != null) {
        val items = selectedPlace!!.items
        IosPage(navBar = {
            IosNavBar("${selectedPlace!!.province} · ${selectedPlace!!.city}", onBack = { selectedPlace = null })
        }) {
            BrowseGrid(items, onOpen = { list, i -> viewer = list to i },
                subtitleOf = { Fmt.date(it.timeMs) })
        }
    } else {
        IosPage(navBar = { IosNavBar("地点相册", onBack = { vm.back() }) }) {
            if (lib.placeAlbums.isEmpty()) {
                EmptyHint(
                    "还没有拍摄地点信息",
                    "充电空闲时会自动读取照片里的 GPS，读完再来这里看城市相册"
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    item { SectionLabel("去过的城市") }
                    items(lib.placeAlbums.size) { i ->
                        val p = lib.placeAlbums[i]
                        Row(
                            Modifier.fillMaxWidth().iosPress { selectedPlace = p }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = p.items.firstOrNull()?.uri, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text("${p.city} · ${p.province}", style = IosType.headline, color = ios.label)
                                Text("${p.count} 张照片", style = IosType.footnote, color = ios.secondary)
                            }
                            Text("›", style = IosType.title3, color = ios.secondary)
                        }
                    }
                    item { Footnote("根据照片里的 GPS 自动归类，完全离线，不上传位置") }
                }
            }
        }
    }
    viewer?.let { (items, idx) -> browseViewer(items, idx) { viewer = null } }
}

/* ============================================================
 * 4. 统一搜索
 * ============================================================ */

@Composable
fun SearchScreen(vm: MainViewModel) {
    val lib = vm.library ?: return
    BackHandler { vm.back() }
    var query by remember { mutableStateOf("") }
    var viewer by remember { mutableStateOf<Pair<List<MediaItem>, Int>?>(null) }
    val hits: List<SearchHit> = remember(query, lib) {
        if (query.isBlank()) emptyList() else com.ruyi.album.core.Search.query(lib, query)
    }

    IosPage(navBar = { IosNavBar("搜索", onBack = { vm.back() }) }) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            singleLine = true,
            placeholder = { Text("搜文件名、地点、APP、截图里的文字…") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
        )
        if (query.isBlank()) {
            LazyColumn(Modifier.fillMaxSize()) {
                item { SectionLabel("试试这样搜") }
                items(listOf("收藏", "截图", "视频", "微信", "北京", "节日")) { word ->
                    Text(word, modifier = Modifier.fillMaxWidth().iosPress { query = word }.padding(16.dp),
                        style = IosType.body, color = ios.accent)
                }
                if (vm.histories.isNotEmpty()) {
                    item { SectionLabel("最近搜索") }
                    items(vm.histories.size) { i ->
                        Text(vm.histories[i],
                            modifier = Modifier.fillMaxWidth().iosPress { query = vm.histories[i] }.padding(16.dp),
                            style = IosType.body, color = ios.label)
                    }
                    item {
                        Text("清空搜索记录",
                            modifier = Modifier.fillMaxWidth().iosPress { vm.clearSearchHistory() }.padding(16.dp),
                            style = IosType.body, color = ios.secondary)
                    }
                }
            }
        } else if (hits.isEmpty()) {
            EmptyHint("没有找到相关照片", "换个关键词试试，比如地点、APP 名称或截图里的字")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                item { SectionLabel("找到 ${hits.size} 项") }
                items(hits.size) { i ->
                    val hit = hits[i]
                    Row(
                        Modifier.fillMaxWidth().iosPress {
                            vm.addSearchHistory(query)
                            viewer = hits.map { it.item } to i
                        }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = hit.item.uri, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(hit.item.name, style = IosType.subhead, color = ios.label, maxLines = 1)
                            Text(
                                "${hit.kind}${if (hit.matched.isNotBlank()) " · ${hit.matched.take(30)}" else ""} · ${Fmt.dateTime(hit.item.timeMs)}",
                                style = IosType.footnote, color = ios.secondary, maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
    viewer?.let { (items, idx) -> browseViewer(items, idx) { viewer = null } }
}

/* ============================================================
 * 5. 隐藏相册（系统锁屏凭据解锁）
 * ============================================================ */

@Composable
fun HiddenScreen(vm: MainViewModel) {
    val lib = vm.library ?: return
    val context = LocalContext.current
    val activity = context as? MainActivity
    BackHandler { vm.back() }

    // 离开页面后重新上锁
    DisposableEffectSafe { vm.hiddenUnlocked = false }

    var viewer by remember { mutableStateOf<Pair<List<MediaItem>, Int>?>(null) }

    IosPage(navBar = { IosNavBar("隐藏相册", onBack = { vm.back() }) }) {
        if (!vm.hiddenUnlocked) {
            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Visibility, null, Modifier.size(56.dp), tint = ios.secondary)
                Text("需要解锁", style = IosType.title3, color = ios.label, modifier = Modifier.padding(top = 16.dp))
                Text("用锁屏密码、指纹或人脸查看隐藏的照片",
                    style = IosType.footnote, color = ios.secondary, modifier = Modifier.padding(top = 6.dp))
                Button(onClick = { activity?.requestHiddenUnlock() }, modifier = Modifier.padding(top = 20.dp)) {
                    Text("解锁")
                }
            }
        } else if (lib.hiddenItems.isEmpty()) {
            EmptyHint("隐藏相册是空的", "看大图时点「隐藏」，照片就会收到这里，不会出现在时间线和其他相册里")
        } else {
            BrowseGrid(
                lib.hiddenItems,
                onOpen = { list, i -> viewer = list to i },
                onHide = { vm.unhideItems(it) },
                subtitleOf = { Fmt.dateTime(it.timeMs) },
            )
        }
    }
    viewer?.let { (items, idx) ->
        Viewer(
            entries = items.map { ViewerEntry(it, Fmt.dateTime(it.timeMs)) },
            start = idx,
            isMarked = { null }, onToggle = {}, onDismiss = { viewer = null },
            actions = listOf(ViewerAction(Icons.Rounded.Visibility, { "取消隐藏" }) { id ->
                items.firstOrNull { it.id == id }?.let { vm.unhideItems(listOf(it)) }
            }),
        )
    }
}

/** 页面卸载时执行（用 DisposableEffect 实现，避免额外依赖） */
@Composable
private fun DisposableEffectSafe(onDispose: () -> Unit) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onDispose() }
    }
}

@Composable
private fun EmptyHint(title: String, message: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.HideImage, null, Modifier.size(48.dp), tint = ios.secondary)
        Text(title, style = IosType.title3, color = ios.label, modifier = Modifier.padding(top = 12.dp))
        Text(message, style = IosType.footnote, color = ios.secondary,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}
