package com.lecturestudio.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.lecturestudio.app.ui.theme.AccentOrange
import com.lecturestudio.app.ui.theme.Bg1
import com.lecturestudio.app.ui.viewmodel.PlayerUiState
import kotlinx.coroutines.delay

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun VideoPlayerSurface(
    player: Player?,
    state: PlayerUiState,
    isFullscreen: Boolean,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleCC: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onPickMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showControls by remember { mutableStateOf(true) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var flashText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showControls, state.isPlaying, speedMenuOpen) {
        if (showControls && state.isPlaying && !speedMenuOpen) {
            delay(2500L)
            showControls = false
        }
    }

    LaunchedEffect(flashText) {
        if (flashText != null) {
            delay(500L)
            flashText = null
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        if (state.currentMedia == null) {
            Column(
                modifier = Modifier.fillMaxSize().background(Bg1).padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.PlayCircleOutline, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(8.dp))
                Text("No Lecture Loaded", color = Color.White)
                Spacer(Modifier.height(10.dp))
                Button(onClick = onPickMedia) { Text("Load Video / Audio") }
            }
            return
        }

        if (!state.currentMedia.isAudioOnly) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().background(Bg1),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(8.dp))
                Text(state.currentMedia.title, color = Color.White, maxLines = 1)
            }
        }

        // 40% | 20% | 40% Interactive Gesture Zones
        Row(modifier = Modifier.fillMaxSize().padding(bottom = 58.dp)) {
            Box(
                modifier = Modifier.weight(0.4f).fillMaxHeight().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showControls = !showControls },
                        onDoubleTap = {
                            onSeekBy(-5000L)
                            flashText = "-5s"
                        }
                    )
                }
            )
            Box(
                modifier = Modifier.weight(0.2f).fillMaxHeight().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            onTogglePlay()
                            flashText = if (state.isPlaying) "Pause" else "Play"
                        }
                    )
                }
            )
            Box(
                modifier = Modifier.weight(0.4f).fillMaxHeight().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showControls = !showControls },
                        onDoubleTap = {
                            onSeekBy(5000L)
                            flashText = "+5s"
                        }
                    )
                }
            )
        }

        // Flash Indicator
        flashText?.let { msg ->
            Surface(
                color = AccentOrange.copy(alpha = 0.9f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(msg, color = Color.Black, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }

        // Optional CC Overlay on Video
        if (state.showCaptionsOnVideo && state.activeCueIndex in state.cues.indices) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showControls) 66.dp else 16.dp, start = 16.dp, end = 16.dp)
            ) {
                Text(
                    text = state.cues[state.activeCueIndex].text,
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (state.isBuffering) {
            CircularProgressIndicator(color = AccentOrange, modifier = Modifier.align(Alignment.Center))
        }

        state.errorMessage?.let { err ->
            Surface(color = Color(0xCC991B1B), modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)) {
                Text(err, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
            }
        }

        // Bottom Control Bar
        if (showControls || !state.isPlaying) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                val dur = state.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac -> onSeekTo((frac * dur).toLong()) },
                    colors = SliderDefaults.colors(thumbColor = AccentOrange, activeTrackColor = AccentOrange),
                    modifier = Modifier.height(26.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onSeekBy(-5000L) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Replay5, "Rewind 5s", tint = Color.White)
                        }
                        IconButton(onClick = onTogglePlay, modifier = Modifier.size(34.dp)) {
                            Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/Pause", tint = AccentOrange)
                        }
                        IconButton(onClick = { onSeekBy(5000L) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Forward5, "Forward 5s", tint = Color.White)
                        }
                        IconButton(onClick = onToggleMute, modifier = Modifier.size(34.dp)) {
                            Icon(if (state.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, "Mute", tint = Color.White)
                        }
                        Text("${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}", color = Color.White, fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            TextButton(onClick = { speedMenuOpen = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("${state.speed}x", color = AccentOrange, fontSize = 12.sp)
                            }
                            DropdownMenu(expanded = speedMenuOpen, onDismissRequest = { speedMenuOpen = false }) {
                                listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { sp ->
                                    DropdownMenuItem(
                                        text = { Text("${sp}x") },
                                        onClick = { onSpeedChange(sp); speedMenuOpen = false }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onToggleCC, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ClosedCaption, "CC", tint = if (state.showCaptionsOnVideo) AccentOrange else Color.White)
                        }
                        IconButton(onClick = onEnterPip, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.PictureInPictureAlt, "PiP", tint = Color.White)
                        }
                        IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(32.dp)) {
                            Icon(if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, "Fullscreen", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
