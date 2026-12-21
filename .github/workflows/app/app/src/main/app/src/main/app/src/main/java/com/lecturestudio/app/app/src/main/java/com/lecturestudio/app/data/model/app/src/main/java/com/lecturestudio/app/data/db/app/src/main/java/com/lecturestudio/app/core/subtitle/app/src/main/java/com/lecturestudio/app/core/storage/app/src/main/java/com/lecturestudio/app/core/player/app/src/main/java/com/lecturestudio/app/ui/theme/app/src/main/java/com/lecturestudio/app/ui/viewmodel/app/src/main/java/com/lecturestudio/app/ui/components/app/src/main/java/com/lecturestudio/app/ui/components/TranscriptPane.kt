package com.lecturestudio.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lecturestudio.app.data.model.TranscriptCue
import com.lecturestudio.app.ui.theme.*

@Composable
fun TranscriptPane(
    state: com.lecturestudio.app.ui.viewmodel.PlayerUiState,
    onSeekTo: (Long) -> Unit,
    onToggleAutoScroll: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onAdjustFont: (Float) -> Unit,
    onCopyToNote: (String, Long) -> Unit,
    onUploadSubtitle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var query by remember { mutableStateOf("") }
    var manualPauseUntil by remember { mutableLongStateOf(0L) }

    // Detect manual scroll to pause auto-scroll for 4 seconds
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            manualPauseUntil = System.currentTimeMillis() + 4000L
        }
    }

    val filteredCues = remember(state.cues, query) {
        if (query.isBlank()) state.cues
        else state.cues.filter { it.text.contains(query, ignoreCase = true) }
    }

    // Smooth auto-scroll to keep active sentence visible
    LaunchedEffect(state.activeCueIndex, state.autoScroll) {
        if (!state.autoScroll || state.activeCueIndex < 0 || query.isNotBlank()) return@LaunchedEffect
        if (System.currentTimeMillis() < manualPauseUntil) return@LaunchedEffect
        val target = (state.activeCueIndex - 2).coerceAtLeast(0)
        listState.animateScrollToItem(target)
    }

    Column(modifier = modifier.background(Bg2)) {
        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth().background(Bg1).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = state.autoScroll,
                onClick = onToggleAutoScroll,
                label = { Text(if (state.autoScroll) "Sync ON" else "Sync OFF", fontSize = 11.sp) }
            )
            TextButton(onClick = { onAdjustOffset(-500L) }, contentPadding = PaddingValues(4.dp)) { Text("-0.5s", fontSize = 11.sp) }
            Text("${state.subtitleOffsetMs / 1000.0}s", fontSize = 11.sp, color = TextSecondary)
            TextButton(onClick = { onAdjustOffset(500L) }, contentPadding = PaddingValues(4.dp)) { Text("+0.5s", fontSize = 11.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onAdjustFont(-2f) }, contentPadding = PaddingValues(4.dp)) { Text("A-", fontSize = 11.sp) }
            TextButton(onClick = { onAdjustFont(2f) }, contentPadding = PaddingValues(4.dp)) { Text("A+", fontSize = 11.sp) }
            IconButton(onClick = onUploadSubtitle, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.UploadFile, "Upload SRT/VTT", tint = AccentOrange)
            }
        }

        // Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search transcript...", fontSize = 12.sp) },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear") }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
        )

        if (state.cues.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No Transcript Loaded", color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onUploadSubtitle) { Text("Import .SRT / .VTT") }
                }
            }
            return
        }

        // Virtualized LazyColumn wrapped in SelectionContainer for multi-line native copy
        SelectionContainer(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(items = filteredCues, key = { it.index }) { cue ->
                    val isActive = cue.index == state.activeCueIndex
                    TranscriptRow(
                        cue = cue,
                        isActive = isActive,
                        fontSp = state.transcriptFontSp,
                        onSeek = { onSeekTo(cue.startMs + state.subtitleOffsetMs) },
                        onCopy = { clipboard.setText(AnnotatedString(cue.text)) },
                        onSaveNote = { onCopyToNote(cue.text, cue.startMs) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TranscriptRow(
    cue: TranscriptCue,
    isActive: Boolean,
    fontSp: Float,
    onSeek: () -> Unit,
    onCopy: () -> Unit,
    onSaveNote: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isActive) AccentOrangeSoft else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onSeek)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (isActive) {
            Box(Modifier.width(3.dp).height(24.dp).background(AccentOrange, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = formatMs(cue.startMs),
            color = AccentOrange,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 3.dp, end = 8.dp)
        )
        Text(
            text = cue.text,
            color = TextPrimary,
            fontSize = fontSp.sp,
            lineHeight = (fontSp * 1.45f).sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.ContentCopy, "Copy line", tint = TextSecondary, modifier = Modifier.size(15.dp))
        }
        IconButton(onClick = onSaveNote, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.BookmarkAdd, "Save to notes", tint = TextSecondary, modifier = Modifier.size(15.dp))
        }
    }
}
