package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Entity(tableName = "downloaded_materials")
data class DownloadedMaterialEntity(
    @PrimaryKey val contentId: String,
    val title: String,
    val subjectCode: String,
    val branchCode: String,
    val curriculumCode: String,
    val semester: Int,
    val contentType: String,
    val localFilePath: String,
    val sourceUrl: String?,
    val fileSizeBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val extractionStatus: String,
    val pageCount: Int,
    val errorMessage: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_index_chunks")
data class SearchIndexChunkEntity(
    @PrimaryKey val chunkId: String,
    val contentId: String,
    val subjectCode: String,
    val branchCode: String,
    val curriculumCode: String,
    val semester: Int,
    val contentType: String,
    val title: String,
    val unitTitle: String,
    val topicTitle: String,
    val pageNumber: Int, // 0 if not page-scoped
    val timestampMs: Long, // -1 if not video-timestamp-scoped
    val text: String,
    val isTranscript: Boolean,
    val extractionStatus: String,
)

@Entity(tableName = "notification_items")
data class NotificationItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val branchCode: String,
    val curriculumCode: String,
    val category: String,
    val createdAtMillis: Long,
    val isRead: Boolean = false,
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long,
    val sourceLabel: String? = null,
    val attachmentNames: String? = null,
)

@Dao
interface DownloadedMaterialDao {
    @Query("SELECT * FROM downloaded_materials ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<DownloadedMaterialEntity>>

    @Query("SELECT * FROM downloaded_materials WHERE contentId = :contentId LIMIT 1")
    suspend fun getById(contentId: String): DownloadedMaterialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedMaterialEntity)

    @Query("DELETE FROM downloaded_materials WHERE contentId = :contentId")
    suspend fun deleteById(contentId: String)
}

@Dao
interface SearchIndexDao {
    @Query("SELECT * FROM search_index_chunks")
    fun observeAllChunks(): Flow<List<SearchIndexChunkEntity>>

    @Query("SELECT * FROM search_index_chunks")
    suspend fun getAllChunksOnce(): List<SearchIndexChunkEntity>

    @Query("SELECT * FROM search_index_chunks WHERE contentId = :contentId ORDER BY pageNumber ASC, timestampMs ASC")
    suspend fun getChunksForContent(contentId: String): List<SearchIndexChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<SearchIndexChunkEntity>)

    @Query("DELETE FROM search_index_chunks WHERE contentId = :contentId")
    suspend fun deleteForContent(contentId: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notification_items ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<NotificationItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<NotificationItemEntity>)

    @Query("UPDATE notification_items SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE notification_items SET isRead = 1")
    suspend fun markAllRead()
}

@Dao
interface AiChatDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestampMillis ASC")
    suspend fun getAllMessages(): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: AiChatMessageEntity)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}

@Database(
    entities = [
        DownloadedMaterialEntity::class,
        SearchIndexChunkEntity::class,
        NotificationItemEntity::class,
        AiChatMessageEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ITLearnDatabase : RoomDatabase() {
    abstract fun downloadedMaterialDao(): DownloadedMaterialDao
    abstract fun searchIndexDao(): SearchIndexDao
    abstract fun notificationDao(): NotificationDao
    abstract fun aiChatDao(): AiChatDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `id` TEXT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `sourceLabel` TEXT,
                        `attachmentNames` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: ITLearnDatabase? = null

        fun getInstance(context: Context): ITLearnDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ITLearnDatabase::class.java,
                    "it_learn_local.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
