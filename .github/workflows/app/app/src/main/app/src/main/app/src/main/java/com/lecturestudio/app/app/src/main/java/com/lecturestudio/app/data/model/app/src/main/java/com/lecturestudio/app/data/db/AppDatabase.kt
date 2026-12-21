package com.lecturestudio.app.data.db

import android.content.Context
import androidx.room.*
import com.lecturestudio.app.data.model.MediaItemEntity
import com.lecturestudio.app.data.model.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity)

    @Query("UPDATE media_items SET lastPositionMs = :posMs WHERE id = :id")
    suspend fun updatePosition(id: String, posMs: Long)

    @Query("UPDATE media_items SET subtitleUri = :subUri, subtitleName = :subName WHERE id = :id")
    suspend fun updateSubtitle(id: String, subUri: String?, subName: String?)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM lecture_notes WHERE mediaId = :mediaId ORDER BY timestampMs ASC")
    fun observeForMedia(mediaId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM lecture_notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity)

    @Query("DELETE FROM lecture_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [MediaItemEntity::class, NoteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lecture_studio.db"
                ).build().also { INSTANCE = it }
            }
    }
}
