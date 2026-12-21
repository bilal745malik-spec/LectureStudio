package com.lecturestudio.app.data.model

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
data class TranscriptCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Immutable
@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey val id: String,
    val uri: String,
    val title: String,
    val baseKey: String,
    val mimeType: String,
    val extension: String,
    val isAudioOnly: Boolean,
    val sizeBytes: Long,
    val durationMs: Long,
    val lastPositionMs: Long = 0L,
    val subtitleUri: String? = null,
    val subtitleName: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "lecture_notes",
    foreignKeys = [
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mediaId")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: String,
    val timestampMs: Long,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)
