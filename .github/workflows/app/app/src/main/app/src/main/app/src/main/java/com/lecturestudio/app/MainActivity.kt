package com.lecturestudio.app

import android.app.PictureInPictureParams
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lecturestudio.app.ui.screens.*
import com.lecturestudio.app.ui.theme.LectureStudioTheme
import com.lecturestudio.app.ui.viewmodel.LectureViewModel

private enum class AppTab(val label: String) {
    HOME("Home"), LIBRARY("Library"), PLAYER("Player"), NOTES("Notes"), SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    private val vm: LectureViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LectureStudioTheme {
                var tab by remember { mutableStateOf(AppTab.PLAYER) }
                var pendingSubMediaId by remember { mutableStateOf<String?>(null) }

                val playerState by vm.playerState.collectAsStateWithLifecycle()
                val controller by vm.controller.collectAsStateWithLifecycle()
                val library by vm.libraryItems.collectAsStateWithLifecycle()
                val notes by vm.allNotes.collectAsStateWithLifecycle()

                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenMultipleDocuments()
                ) { uris -> if (uris.isNotEmpty()) vm.importUris(uris) }

                val subLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        val targetId = pendingSubMediaId ?: playerState.currentMedia?.id
                        if (targetId != null) vm.attachSubtitleToMedia(targetId, uri)
                        else vm.loadTranscriptFromUri(uri)
                    }
                    pendingSubMediaId = null
                }

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            AppTab.entries.forEach { t ->
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t },
                                    icon = {
                                        val icon = when (t) {
                                            AppTab.HOME -> Icons.Default.Home
                                            AppTab.LIBRARY -> Icons.Default.VideoLibrary
                                            AppTab.PLAYER -> Icons.Default.PlayCircle
                                            AppTab.NOTES -> Icons.Default.EditNote
                                            AppTab.SETTINGS -> Icons.Default.Settings
                                        }
                                        Icon(icon, t.label)
                                    },
                                    label = { Text(t.label) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                recent = library,
                                onResume = { vm.openMedia(it); tab = AppTab.PLAYER },
                                onImport = { importLauncher.launch(arrayOf("*/*")) }
                            )
                            AppTab.LIBRARY -> LibraryScreen(
                                items = library,
                                onImportFiles = { importLauncher.launch(arrayOf("*/*")) },
                                onOpenMedia = { vm.openMedia(it); tab = AppTab.PLAYER },
                                onAttachSub = { id -> pendingSubMediaId = id; subLauncher.launch(arrayOf("*/*")) },
                                onRemove = { vm.removeMedia(it) }
                            )
                            AppTab.PLAYER -> PlayerWorkspaceScreen(
                                player = controller,
                                state = playerState,
                                onTogglePlay = vm::togglePlayPause,
                                onSeekBy = vm::seekBy,
                                onSeekTo = vm::seekTo,
                                onSpeedChange = vm::setSpeed,
                                onToggleMute = vm::toggleMute,
                                onToggleCC = vm::toggleCaptionsOnVideo,
                                onToggleAutoScroll = vm::toggleAutoScroll,
                                onAdjustOffset = vm::adjustOffset,
                                onAdjustFont = vm::adjustFontSize,
                                onSaveNote = { text, ts -> vm.addNote(text, ts) },
                                onPickMedia = { importLauncher.launch(arrayOf("video/*", "audio/*")) },
                                onPickSubtitle = { subLauncher.launch(arrayOf("*/*")) },
                                onEnterPip = { enterPipMode() }
                            )
                            AppTab.NOTES -> NotesScreen(
                                notes = notes,
                                currentTimestampMs = playerState.positionMs,
                                onAddNote = { vm.addNote(it) },
                                onJumpTo = { ts -> vm.seekTo(ts); tab = AppTab.PLAYER },
                                onDeleteNote = vm::deleteNote
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                fontSp = playerState.transcriptFontSp,
                                showCC = playerState.showCaptionsOnVideo,
                                onFontChange = vm::adjustFontSize,
                                onToggleCC = vm::toggleCaptionsOnVideo
                            )
                        }
                    }
                }
            }
        }
    }

    private fun enterPipMode() {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .build()
        enterPictureInPictureMode(params)
    }

    // External keyboard shortcuts (Space, Left/Right arrows, M)
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> { vm.togglePlayPause(); true }
            KeyEvent.KEYCODE_DPAD_LEFT -> { vm.seekBy(-5000L); true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.seekBy(5000L); true }
            KeyEvent.KEYCODE_M -> { vm.toggleMute(); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}
