package com.ruyi.album2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ruyi.album2.data.MediaItem

@Composable
fun Thumb(
    uri: String,
    modifier: Modifier = Modifier,
    scale: ContentScale = ContentScale.Crop,
    radius: Int = 10
) {
    Box(modifier.clip(RoundedCornerShape(radius.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (uri.isNotBlank()) {
            AsyncImage(
                model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(uri).crossfade(true).size(320).build(),
                contentDescription = null,
                contentScale = scale,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (action != null) Text(action, color = MaterialTheme.colorScheme.primary,
            fontSize = 13.sp, modifier = Modifier.clickable { onAction() })
    }
}

@Composable
fun BigAlbumCard(
    title: String,
    count: Int,
    cover: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(modifier.clickable { onClick() }) {
        Box {
            Thumb(cover, Modifier.fillMaxWidth().aspectRatio(1.35f), radius = 14)
            if (count > 0) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("$count", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun SmallAlbumCard(title: String, count: Int, cover: String, onClick: () -> Unit) {
    Column(Modifier.clickable { onClick() }) {
        Box {
            Thumb(cover, Modifier.fillMaxWidth().aspectRatio(1f), radius = 12)
            if (count > 0) Box(
                Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) { Text("$count", color = Color.White, fontSize = 10.sp) }
        }
        Spacer(Modifier.height(4.dp))
        Text(title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun CirclePerson(name: String, cover: String, onClick: () -> Unit) {
    Column(Modifier.width(74.dp).clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Thumb(cover, Modifier.fillMaxSize(), radius = 100)
        }
        Spacer(Modifier.height(4.dp))
        Text(name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun MediaGrid(
    items: List<MediaItem>,
    selected: Set<Long> = emptySet(),
    onToggle: (Long) -> Unit = {},
    onClick: (MediaItem) -> Unit = {},
    columns: Int = 4,
    selectionMode: Boolean = false
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(items, key = { it.id }) { m ->
            Box(Modifier.aspectRatio(1f).clickable {
                if (selectionMode) onToggle(m.id) else onClick(m)
            }) {
                Thumb(m.uri, Modifier.fillMaxSize(), radius = 2)
                if (m.type == 2) Icon(Icons.Default.PlayArrow, null,
                    Modifier.align(Alignment.Center).size(28.dp).background(
                        Color.Black.copy(alpha = 0.4f), CircleShape), tint = Color.White)
                if (selectionMode) {
                    if (m.id in selected) Icon(
                        Icons.Default.CheckCircle, "已选",
                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    ) else Box(
                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyHint(text: String) {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}
