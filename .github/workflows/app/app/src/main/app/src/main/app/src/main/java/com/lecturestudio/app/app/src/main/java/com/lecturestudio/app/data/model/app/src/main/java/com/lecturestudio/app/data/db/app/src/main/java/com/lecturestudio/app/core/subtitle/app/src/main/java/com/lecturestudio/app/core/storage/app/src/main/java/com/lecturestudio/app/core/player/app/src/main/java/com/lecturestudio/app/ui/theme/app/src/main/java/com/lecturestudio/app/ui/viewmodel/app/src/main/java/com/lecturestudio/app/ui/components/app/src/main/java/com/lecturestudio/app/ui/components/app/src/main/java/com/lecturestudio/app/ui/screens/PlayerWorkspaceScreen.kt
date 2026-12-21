package com.lecturestudio.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.lecturestudio.app.ui.components.TranscriptPane
import com.lecturestudio.app.ui.components.VideoPlayerSurface
import com.lecturestudio.app.ui.theme.*
import com.lecturestudio.app.ui.viewmodel.PlayerUiState

@Composable
fun PlayerWorkspaceScreen(
    player: Player?,
    state: PlayerUiState,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleCC: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onAdjustFont: (Float) -> Unit,
    onSaveNote: (String, Long) -> Unit,
    onPickMedia: () -> Unit,
    onPickSubtitle: () -> Unit,
    onEnterPip: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var sideBySide by remember(isLandscape) { mutableStateOf(isLandscape) }
    var isFullscreen by remember { mutableStateOf(false) }
    var splitFraction by remember { mutableFloatStateOf(0.48f) }
    var layoutLocked by remember { mutableStateOf(true) }

    if (isFullscreen) {
        VideoPlayerSurface(
            player = player, state = state, isFullscreen = true,
            onTogglePlay = onTogglePlay, onSeekBy = onSeekBy, onSeekTo = onSeekTo,
            onSpeedChange = onSpeedChange, onToggleMute = onToggleMute,
            onToggleCC = onToggleCC, onToggleFullscreen = { isFullscreen = false },
            onEnterPip = onEnterPip, onPickMedia = onPickMedia,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(Bg0)) {
        // Workspace Layout Bar
        Row(
            modifier = Modifier.fillMaxWidth().background(Bg1).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = sideBySide,
                    onClick = { sideBySide = true },
                    label = { Text("Side-by-Side", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = !sideBySide,
                    onClick = { sideBySide = false },
                    label = { Text("Stacked", fontSize = 11.sp) }
                )
            }
            FilterChip(
                selected = !layoutLocked,
                onClick = { layoutLocked = !layoutLocked },
                leadingIcon = {
                    Icon(if (layoutLocked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(14.dp))
                },
                label = { Text(if (layoutLocked) "Resize" else "Lock", fontSize = 11.sp) }
            )
        }

        if (sideBySide) {
            Row(modifier = Modifier.fillMaxSize()) {
                VideoPlayerSurface(
                    player = player, state = state, isFullscreen = false,
                    onTogglePlay = onTogglePlay, onSeekBy = onSeekBy, onSeekTo = onSeekTo,
                    onSpeedChange = onSpeedChange, onToggleMute = onToggleMute,
                    onToggleCC = onToggleCC, onToggleFullscreen = { isFullscreen = true },
                    onEnterPip = onEnterPip, onPickMedia = onPickMedia,
                    modifier = Modifier.weight(splitFraction).fillMaxHeight()
                )
                if (!layoutLocked) {
                    Box(
                        modifier = Modifier
                            .width(12.dp)
                            .fillMaxHeight()
                            .background(AccentOrange.copy(alpha = 0.45f))
                            .pointerInput(Unit) {
                                detectDragGestures { _, dragAmount ->
                                    splitFraction = (splitFraction + dragAmount.x / 1200f).coerceIn(0.25f, 0.75f)
                                }
                            }
                    )
                }
                TranscriptPane(
                    state = state, onSeekTo = onSeekTo, onToggleAutoScroll = onToggleAutoScroll,
                    onAdjustOffset = onAdjustOffset, onAdjustFont = onAdjustFont,
                    onCopyToNote = onSaveNote, onUploadSubtitle = onPickSubtitle,
                    modifier = Modifier.weight(1f - splitFraction).fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                VideoPlayerSurface(
                    player = player, state = state, isFullscreen = false,
                    onTogglePlay = onTogglePlay, onSeekBy = onSeekBy, onSeekTo = onSeekTo,
                    onSpeedChange = onSpeedChange, onToggleMute = onToggleMute,
                    onToggleCC = onToggleCC, onToggleFullscreen = { isFullscreen = true },
                    onEnterPip = onEnterPip, onPickMedia = onPickMedia,
                    modifier = Modifier.weight(splitFraction).fillMaxWidth()
                )
                if (!layoutLocked) {
                    Box(
                        modifier = Modifier
                            .height(12.dp)
                            .fillMaxWidth()
                            .background(AccentOrange.copy(alpha = 0.45f))
                            .pointerInput(Unit) {
                                detectDragGestures { _, dragAmount ->
                                    splitFraction = (splitFraction + dragAmount.y / 1200f).coerceIn(0.25f, 0.72f)
                                }
                            }
                    )
                }
                TranscriptPane(
                    state = state, onSeekTo = onSeekTo, onToggleAutoScroll = onToggleAutoScroll,
                    onAdjustOffset = onAdjustOffset, onAdjustFont = onAdjustFont,
                    onCopyToNote = onSaveNote, onUploadSubtitle = onPickSubtitle,
                    modifier = Modifier.weight(1f - splitFraction).fillMaxWidth()
                )
            }
        }
    }
}
