package com.dialectical.council.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dialectical.council.data.local.db.entity.QuoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuoteDao {

    @Query("SELECT * FROM quotes ORDER BY created_at DESC")
    fun observeAllQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes WHERE session_id = :sessionId ORDER BY created_at DESC")
    fun observeQuotesBySession(sessionId: Long): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes WHERE session_id = :sessionId ORDER BY created_at ASC")
    suspend fun getQuotesBySession(sessionId: Long): List<QuoteEntity>

    @Query(
        "SELECT * FROM quotes WHERE content LIKE '%' || :query || '%' " +
            "OR source_title LIKE '%' || :query || '%' " +
            "OR tags LIKE '%' || :query || '%' ORDER BY created_at DESC"
    )
    fun searchQuotes(query: String): Flow<List<QuoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuote(quote: QuoteEntity): Long

    @Query("DELETE FROM quotes WHERE id = :quoteId")
    suspend fun deleteQuoteById(quoteId: Long)
}
