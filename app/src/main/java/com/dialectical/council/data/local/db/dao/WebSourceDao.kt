package com.dialectical.council.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.dialectical.council.data.local.db.entity.WebSourceChunkEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WebSourceDao {

    @Query("SELECT * FROM web_sources ORDER BY fetched_at DESC")
    fun observeAllWebSources(): Flow<List<WebSourceEntity>>

    @Query("SELECT * FROM web_sources ORDER BY fetched_at DESC")
    suspend fun getAllWebSources(): List<WebSourceEntity>

    @Query("SELECT * FROM web_sources WHERE id IN (:sourceIds)")
    suspend fun getWebSourcesByIds(sourceIds: List<Long>): List<WebSourceEntity>

    @Query("SELECT * FROM web_sources WHERE id = :sourceId")
    suspend fun getWebSourceById(sourceId: Long): WebSourceEntity?

    @Query("SELECT * FROM web_sources WHERE url = :url LIMIT 1")
    suspend fun getWebSourceByUrl(url: String): WebSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWebSource(webSource: WebSourceEntity): Long

    @Update
    suspend fun updateWebSource(webSource: WebSourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<WebSourceChunkEntity>)

    @Query("DELETE FROM web_source_chunks WHERE web_source_id = :webSourceId")
    suspend fun deleteChunksForWebSource(webSourceId: Long)

    @Query("DELETE FROM web_sources WHERE id = :sourceId")
    suspend fun deleteWebSourceById(sourceId: Long)

    /**
     * بحث FTS4 فائق السرعة في جميع الروابط المستخلصة (عند عدم تحديد مصادر بعينها).
     */
    @Query(
        """
        SELECT web_source_chunks.* FROM web_source_chunks
        JOIN web_source_chunks_fts ON web_source_chunks.id = web_source_chunks_fts.rowid
        WHERE web_source_chunks_fts MATCH :ftsQuery
        LIMIT :limit
        """
    )
    suspend fun searchAllWebChunks(ftsQuery: String, limit: Int = 20): List<WebSourceChunkEntity>

    /**
     * بحث FTS4 محصور حصراً في الروابط التي حددها الشاعر للجلسة.
     */
    @Query(
        """
        SELECT web_source_chunks.* FROM web_source_chunks
        JOIN web_source_chunks_fts ON web_source_chunks.id = web_source_chunks_fts.rowid
        WHERE web_source_chunks_fts MATCH :ftsQuery
          AND web_source_chunks.web_source_id IN (:sourceIds)
        LIMIT :limit
        """
    )
    suspend fun searchWebChunksInSources(
        ftsQuery: String,
        sourceIds: List<Long>,
        limit: Int = 20
    ): List<WebSourceChunkEntity>

    @Transaction
    suspend fun upsertWebSourceWithChunks(
        webSource: WebSourceEntity,
        chunks: List<WebSourceChunkEntity>
    ): Long {
        val existing = getWebSourceByUrl(webSource.url)
        val sourceId = if (existing != null) {
            deleteChunksForWebSource(existing.id)
            updateWebSource(webSource.copy(id = existing.id))
            existing.id
        } else {
            insertWebSource(webSource)
        }
        val boundChunks = chunks.map { it.copy(webSourceId = sourceId) }
        insertChunks(boundChunks)
        return sourceId
    }
}
