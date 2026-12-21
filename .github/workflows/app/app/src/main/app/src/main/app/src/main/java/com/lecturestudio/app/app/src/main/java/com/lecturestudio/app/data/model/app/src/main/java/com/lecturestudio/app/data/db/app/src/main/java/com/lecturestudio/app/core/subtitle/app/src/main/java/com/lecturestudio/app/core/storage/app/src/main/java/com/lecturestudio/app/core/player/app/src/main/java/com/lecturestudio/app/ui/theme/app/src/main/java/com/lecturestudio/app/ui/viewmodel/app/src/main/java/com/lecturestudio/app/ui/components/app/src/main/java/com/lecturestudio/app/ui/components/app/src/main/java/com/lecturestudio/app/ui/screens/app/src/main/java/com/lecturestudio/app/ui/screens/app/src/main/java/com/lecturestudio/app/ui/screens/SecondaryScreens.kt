package com.lecturestudio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lecturestudio.app.data.model.MediaItemEntity
import com.lecturestudio.app.data.model.NoteEntity
import com.lecturestudio.app.ui.components.formatMs
import com.lecturestudio.app.ui.theme.*

@Composable
fun HomeScreen(
    recent: List<MediaItemEntity>,
    onResume: (MediaItemEntity) -> Unit,
    onImport: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Bg0).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Lecture Studio", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        Text("100% Offline Lecture Player & Synchronized Transcript Engine", color = TextSecondary, fontSize = 13.sp)
        Button(onClick = onImport) { Text("+ Import Lectures & Subtitles") }
        Text("Recent Lectures", color = AccentOrange, fontSize = 14.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(recent.take(10), key = { it.id }) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = Bg2), modifier = Modifier.fillMaxWidth().clickable { onResume(item) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.title, maxLines = 1)
                        Text("Resume at ${formatMs(item.lastPositionMs)} / ${formatMs(item.durationMs)}", fontSize = 12.sp, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun NotesScreen(
    notes: List<NoteEntity>,
    currentTimestampMs: Long,
    onAddNote: (String) -> Unit,
    onJumpTo: (Long) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().background(Bg0).padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it },
                placeholder = { Text("Note at ${formatMs(currentTimestampMs)}...") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { if (draft.isNotBlank()) { onAddNote(draft); draft = "" } }) { Text("Save") }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(notes, key = { it.id }) { note ->
                Card(colors = CardDefaults.cardColors(containerColor = Bg2), modifier = Modifier.fillMaxWidth().clickable { onJumpTo(note.timestampMs) }) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(formatMs(note.timestampMs), color = AccentOrange, fontSize = 12.sp)
                            Text(note.content, color = TextPrimary, fontSize = 14.sp)
                        }
                        IconButton(onClick = { onDeleteNote(note.id) }) { Icon(Icons.Default.Delete, "Delete", tint = TextSecondary) }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    fontSp: Float,
    showCC: Boolean,
    onFontChange: (Float) -> Unit,
    onToggleCC: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Bg0).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Show Active Line on Video (CC)")
            Switch(checked = showCC, onCheckedChange = { onToggleCC() })
        }
        Text("Transcript Font Size: ${fontSp.toInt()} sp")
        Slider(value = fontSp, onValueChange = { onFontChange(it - fontSp) }, valueRange = 12f..30f)
        Text("Privacy: 100% offline. No internet permission requested.", color = TextSecondary, fontSize = 12.sp)
    }
}
