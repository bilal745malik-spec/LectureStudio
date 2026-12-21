package com.lecturestudio.app.core.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.documentfile.provider.DocumentFile
import com.lecturestudio.app.data.model.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

object StorageHelper {
    private val thumbCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val LANG_SUFFIX_REGEX =
        Regex("""\.(?:[a-z]{2,3}(?:-[a-z0-9]{2,6})?(?:-orig)?|orig|auto)$""", RegexOption.IGNORE_CASE)

    fun persistReadPermission(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some providers do not support persistable grants; session access still works.
        }
    }

    fun stripLangAndExt(filename: String): String {
        val noExt = filename.substringBeforeLast('.', filename)
        return LANG_SUFFIX_REGEX.replace(noExt, "").trim().lowercase()
    }

    fun isSubtitle(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext == "srt" || ext == "vtt"
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
    }

    suspend fun inspectMediaFile(context: Context, uri: Uri): MediaItemEntity? = withContext(Dispatchers.IO) {
        val doc = DocumentFile.fromSingleUri(context, uri) ?: return@withContext null
        val name = doc.name ?: "Lecture"
        val mime = doc.type ?: context.contentResolver.getType(uri) ?: "video/*"
        val ext = name.substringAfterLast('.', "mp4").lowercase()
        val isAudio = mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "wav", "ogg", "opus", "aac", "flac")
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }

        MediaItemEntity(
            id = UUID.randomUUID().toString(),
            uri = uri.toString(),
            title = name,
            baseKey = stripLangAndExt(name),
            mimeType = mime,
            extension = ext,
            isAudioOnly = isAudio,
            sizeBytes = doc.length(),
            durationMs = durationMs
        )
    }

    suspend fun getThumbnail(context: Context, uriString: String): Bitmap? {
        thumbCache.get(uriString)?.let { return it }
        return withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uriString))
                val frame = retriever.getFrameAtTime(3_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val scaled = Bitmap.createScaledBitmap(frame, 320, 180, true)
                    if (scaled != frame) frame.recycle()
                    thumbCache.put(uriString, scaled)
                    scaled
                } else null
            } catch (_: Exception) {
                null
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }
        }
    }
}
