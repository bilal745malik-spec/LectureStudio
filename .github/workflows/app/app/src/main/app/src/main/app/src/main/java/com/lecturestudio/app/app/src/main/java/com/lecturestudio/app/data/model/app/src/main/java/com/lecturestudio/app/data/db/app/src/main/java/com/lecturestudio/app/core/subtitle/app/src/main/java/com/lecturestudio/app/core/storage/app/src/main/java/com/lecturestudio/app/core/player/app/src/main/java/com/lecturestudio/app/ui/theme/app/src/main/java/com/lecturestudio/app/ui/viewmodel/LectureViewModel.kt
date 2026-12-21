package com.lecturestudio.app.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lecturestudio.app.core.player.PlaybackService
import com.lecturestudio.app.core.storage.StorageHelper
import com.lecturestudio.app.core.subtitle.SubtitleParser
import com.lecturestudio.app.data.db.AppDatabase
import com.lecturestudio.app.data.model.MediaItemEntity
import com.lecturestudio.app.data.model.NoteEntity
import com.lecturestudio.app.data.model.TranscriptCue
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.guava.await

enum class SortField { NAME, DATE, DURATION, TYPE }
enum class MediaFilter { ALL, VIDEO, AUDIO, WITH_SUBS }

data class PlayerUiState(
    val currentMedia: MediaItemEntity? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val isMuted: Boolean = false,
    val errorMessage: String? = null,
    val cues: List<TranscriptCue> = emptyList(),
    val activeCueIndex: Int = -1,
    val subtitleOffsetMs: Long = 0L,
    val autoScroll: Boolean = true,
    val transcriptFontSp: Float = 16f,
    val showCaptionsOnVideo: Boolean = false
)

class LectureViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val mediaDao = db.mediaDao()
    private val noteDao = db.noteDao()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    val libraryItems: StateFlow<List<MediaItemEntity>> = mediaDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = noteDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private var syncJob: Job? = null
    private var lastSavedPosMs = 0L

    init {
        connectMediaController()
    }

    private fun connectMediaController() {
        viewModelScope.launch {
            val token = SessionToken(getApplication(), ComponentName(getApplication(), PlaybackService::class.java))
            val ctrl = MediaController.Builder(getApplication(), token).buildAsync().await()
            ctrl.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _playerState.update { it.copy(isPlaying = isPlaying) }
                    if (isPlaying) startSyncLoop() else {
                        stopSyncLoop()
                        persistCurrentPosition()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _playerState.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            durationMs = ctrl.duration.coerceAtLeast(0L)
                        )
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _playerState.update {
                        it.copy(errorMessage = "Unsupported or unreadable media: ${error.errorCodeName}")
                    }
                }
            })
            _controller.value = ctrl
        }
    }

    private fun startSyncLoop() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            while (isActive) {
                val ctrl = _controller.value ?: break
                val pos = ctrl.currentPosition.coerceAtLeast(0L)
                val dur = ctrl.duration.coerceAtLeast(0L)
                val st = _playerState.value
                val effectivePos = pos - st.subtitleOffsetMs
                val newIdx = SubtitleParser.findActiveCueIndex(st.cues, effectivePos)

                if (pos != st.positionMs || newIdx != st.activeCueIndex || dur != st.durationMs) {
                    _playerState.update {
                        it.copy(positionMs = pos, durationMs = dur, activeCueIndex = newIdx)
                    }
                }
                if (kotlin.math.abs(pos - lastSavedPosMs) > 5000L) {
                    persistCurrentPosition()
                }
                delay(150L)
            }
        }
    }

    private fun stopSyncLoop() {
        syncJob?.cancel()
        syncJob = null
    }

    private fun persistCurrentPosition() {
        val media = _playerState.value.currentMedia ?: return
        val pos = _controller.value?.currentPosition ?: return
        lastSavedPosMs = pos
        viewModelScope.launch(Dispatchers.IO) {
            mediaDao.updatePosition(media.id, pos)
        }
    }

    fun importUris(uris: List<Uri>) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val mediaUris = mutableListOf<Uri>()
            val subUris = mutableListOf<Uri>()

            for (uri in uris) {
                StorageHelper.persistReadPermission(ctx, uri)
                val name = androidx.documentfile.provider.DocumentFile.fromSingleUri(ctx, uri)?.name ?: ""
                if (StorageHelper.isSubtitle(name)) subUris.add(uri) else mediaUris.add(uri)
            }

            val addedMedia = mutableListOf<MediaItemEntity>()
            for (mUri in mediaUris) {
                val entity = StorageHelper.inspectMediaFile(ctx, mUri) ?: continue
                mediaDao.upsert(entity)
                addedMedia.add(entity)
            }

            // Auto-pair imported subtitles by normalized filename
            val currentLib = libraryItems.value + addedMedia
            for (sUri in subUris) {
                val subName = androidx.documentfile.provider.DocumentFile.fromSingleUri(ctx, sUri)?.name ?: "subtitle.srt"
                val subKey = StorageHelper.stripLangAndExt(subName)
                val match = currentLib.firstOrNull { it.baseKey == subKey }
                    ?: currentLib.firstOrNull { it.baseKey.contains(subKey) || subKey.contains(it.baseKey) }
                if (match != null) {
                    mediaDao.updateSubtitle(match.id, sUri.toString(), subName)
                    if (_playerState.value.currentMedia?.id == match.id) {
                        loadTranscriptFromUri(sUri)
                    }
                } else if (_playerState.value.currentMedia != null) {
                    val cur = _playerState.value.currentMedia!!
                    mediaDao.updateSubtitle(cur.id, sUri.toString(), subName)
                    loadTranscriptFromUri(sUri)
                }
            }

            if (_playerState.value.currentMedia == null && addedMedia.isNotEmpty()) {
                openMedia(addedMedia.first())
            }
        }
    }

    fun attachSubtitleToMedia(mediaId: String, uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            StorageHelper.persistReadPermission(ctx, uri)
            val subName = androidx.documentfile.provider.DocumentFile.fromSingleUri(ctx, uri)?.name ?: "transcript.srt"
            mediaDao.updateSubtitle(mediaId, uri.toString(), subName)
            if (_playerState.value.currentMedia?.id == mediaId) {
                loadTranscriptFromUri(uri)
            }
        }
    }

    fun openMedia(item: MediaItemEntity) {
        val ctrl = _controller.value ?: return
        _playerState.update {
            it.copy(currentMedia = item, errorMessage = null, activeCueIndex = -1)
        }
        ctrl.setMediaItem(MediaItem.fromUri(Uri.parse(item.uri)))
        ctrl.prepare()
        if (item.lastPositionMs > 0L) ctrl.seekTo(item.lastPositionMs)
        ctrl.setPlaybackSpeed(_playerState.value.speed)
        ctrl.play()

        if (!item.subtitleUri.isNullOrBlank()) {
            loadTranscriptFromUri(Uri.parse(item.subtitleUri))
        } else {
            _playerState.update { it.copy(cues = emptyList(), activeCueIndex = -1) }
        }
    }

    fun loadTranscriptFromUri(uri: Uri) {
        viewModelScope.launch {
            val raw = StorageHelper.readTextFromUri(getApplication(), uri)
            val parsed = withContext(Dispatchers.Default) { SubtitleParser.parse(raw) }
            val pos = _controller.value?.currentPosition ?: 0L
            val idx = SubtitleParser.findActiveCueIndex(parsed, pos - _playerState.value.subtitleOffsetMs)
            _playerState.update { it.copy(cues = parsed, activeCueIndex = idx) }
        }
    }

    fun togglePlayPause() {
        val ctrl = _controller.value ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun seekBy(deltaMs: Long) {
        val ctrl = _controller.value ?: return
        val dur = ctrl.duration.coerceAtLeast(0L)
        val target = (ctrl.currentPosition + deltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
        seekTo(target)
    }

    fun seekTo(positionMs: Long) {
        val ctrl = _controller.value ?: return
        ctrl.seekTo(positionMs.coerceAtLeast(0L))
        val st = _playerState.value
        val idx = SubtitleParser.findActiveCueIndex(st.cues, positionMs - st.subtitleOffsetMs)
        _playerState.update { it.copy(positionMs = positionMs, activeCueIndex = idx) }
    }

    fun setSpeed(speed: Float) {
        _controller.value?.setPlaybackSpeed(speed)
        _playerState.update { it.copy(speed = speed) }
    }

    fun toggleMute() {
        val ctrl = _controller.value ?: return
        val muted = !_playerState.value.isMuted
        ctrl.volume = if (muted) 0f else 1f
        _playerState.update { it.copy(isMuted = muted) }
    }

    fun adjustOffset(deltaMs: Long) {
        _playerState.update { st ->
            val nextOffset = st.subtitleOffsetMs + deltaMs
            val idx = SubtitleParser.findActiveCueIndex(st.cues, st.positionMs - nextOffset)
            st.copy(subtitleOffsetMs = nextOffset, activeCueIndex = idx)
        }
    }

    fun toggleAutoScroll() = _playerState.update { it.copy(autoScroll = !it.autoScroll) }
    fun adjustFontSize(delta: Float) = _playerState.update { it.copy(transcriptFontSp = (it.transcriptFontSp + delta).coerceIn(12f, 30f)) }
    fun toggleCaptionsOnVideo() = _playerState.update { it.copy(showCaptionsOnVideo = !it.showCaptionsOnVideo) }

    fun removeMedia(id: String) {
        viewModelScope.launch(Dispatchers.IO) { mediaDao.deleteById(id) }
    }

    fun addNote(content: String, explicitTimestampMs: Long? = null) {
        val mediaId = _playerState.value.currentMedia?.id ?: return
        val ts = explicitTimestampMs ?: _playerState.value.positionMs
        viewModelScope.launch(Dispatchers.IO) {
            noteDao.upsert(NoteEntity(mediaId = mediaId, timestampMs = ts, content = content.trim()))
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch(Dispatchers.IO) { noteDao.deleteById(noteId) }
    }

    override fun onCleared() {
        persistCurrentPosition()
        stopSyncLoop()
        _controller.value?.release()
        super.onCleared()
    }
}
