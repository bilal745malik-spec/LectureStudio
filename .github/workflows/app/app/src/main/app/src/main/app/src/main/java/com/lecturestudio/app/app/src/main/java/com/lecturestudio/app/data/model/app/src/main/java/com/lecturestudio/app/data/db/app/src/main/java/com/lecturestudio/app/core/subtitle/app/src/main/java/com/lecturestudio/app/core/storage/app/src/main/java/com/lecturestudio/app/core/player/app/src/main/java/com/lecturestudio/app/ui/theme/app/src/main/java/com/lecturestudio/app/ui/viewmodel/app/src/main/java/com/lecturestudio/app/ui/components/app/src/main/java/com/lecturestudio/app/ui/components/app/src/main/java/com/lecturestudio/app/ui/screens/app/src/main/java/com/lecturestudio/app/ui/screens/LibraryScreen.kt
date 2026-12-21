package com.lecturestudio.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lecturestudio.app.core.storage.StorageHelper
import com.lecturestudio.app.data.model.MediaItemEntity
import com.lecturestudio.app.ui.components.formatMs
import com.lecturestudio.app.ui.theme.*
import com.lecturestudio.app.ui.viewmodel.MediaFilter
import com.lecturestudio.app.ui.viewmodel.SortField

@Composable
fun LibraryScreen(
    items: List<MediaItemEntity>,
    onImportFiles: () -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit,
    onAttachSub: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MediaFilter.ALL) }
    var sortField by remember { mutableStateOf(SortField.DATE) }
    var isGrid by remember { mutableStateOf(true) }

    val visible = remember(items, query, filter, sortField) {
        items.filter { item ->
            val fOk = when (filter) {
                MediaFilter.ALL -> true
                MediaFilter.VIDEO -> !item.isAudioOnly
                MediaFilter.AUDIO -> item.isAudioOnly
                MediaFilter.WITH_SUBS -> item.subtitleUri != null
            }
            val qOk = query.isBlank() || item.title.contains(query, true) || (item.subtitleName?.contains(query, true) == true)
            fOk && qOk
        }.let { list ->
            when (sortField) {
                SortField.NAME -> list.sortedBy { it.title.lowercase() }
                SortField.DATE -> list.sortedByDescending { it.addedAt }
                SortField.DURATION -> list.sortedByDescending { it.durationMs }
                SortField.TYPE -> list.sortedBy { it.extension }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Bg0).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search lectures...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onImportFiles) { Text("+ Import") }
            IconButton(onClick = { isGrid = !isGrid }) {
                Icon(if (isGrid) Icons.Default.ViewList else Icons.Default.GridView, "Toggle View")
            }
        }

        Row(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MediaFilter.entries.forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.name, fontSize = 11.sp) })
            }
        }

        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No media files found. Tap + Import to add lectures & .srt/.vtt files.", color = TextSecondary)
            }
        } else if (isGrid) {
            LazyVerticalGrid(columns = GridCells.Adaptive(180.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.id }) { item ->
                    MediaCard(item, onOpenMedia, onAttachSub, onRemove)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { item ->
                    MediaCard(item, onOpenMedia, onAttachSub, onRemove)
                }
            }
        }
    }
}

@Composable
private fun MediaCard(
    item: MediaItemEntity,
    onOpen: (MediaItemEntity) -> Unit,
    onAttachSub: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    val ctx = LocalContext.current
    var thumb by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) {
        if (!item.isAudioOnly) thumb = StorageHelper.getThumbnail(ctx, item.uri)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Bg2),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().clickable { onOpen(item) }
    ) {
        Column {
            Box(
                modifier = Modifier.fillMaxWidth().height(105.dp).background(Bg1),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(thumb!!.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(if (item.isAudioOnly) Icons.Default.Audiotrack else Icons.Default.Movie, null, tint = AccentOrange)
                }
                Text(
                    formatMs(item.durationMs),
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(Bg0.copy(0.8f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp)
                )
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                Text("${item.extension.uppercase()} • ${item.sizeBytes / (1024 * 1024)} MB", fontSize = 11.sp, color = TextSecondary)
                if (item.subtitleName != null) {
                    Text("SUB: ${item.subtitleName}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = AccentOrange)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onAttachSub(item.id) }) { Text(if (item.subtitleUri != null) "Swap Sub" else "+ Sub", fontSize = 11.sp) }
                    IconButton(onClick = { onRemove(item.id) }) { Icon(Icons.Default.Delete, "Remove", tint = TextSecondary) }
                }
            }
        }
    }
}
