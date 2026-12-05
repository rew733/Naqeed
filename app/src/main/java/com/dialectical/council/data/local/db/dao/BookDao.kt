package com.dialectical.council.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dialectical.council.data.local.db.entity.BookChunkEntity
import com.dialectical.council.data.local.db.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Query("SELECT * FROM books ORDER BY created_at DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY created_at DESC")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id IN (:bookIds)")
    suspend fun getBooksByIds(bookIds: List<Long>): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<BookChunkEntity>)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("SELECT * FROM book_chunks WHERE book_id = :bookId ORDER BY chunk_index ASC")
    suspend fun getChunksForBook(bookId: Long): List<BookChunkEntity>

    /**
     * بحث FTS4 فائق السرعة في كامل المكتبة المحلية (عند عدم تحديد كتب معينة).
     */
    @Query(
        """
        SELECT book_chunks.* FROM book_chunks
        JOIN book_chunks_fts ON book_chunks.id = book_chunks_fts.rowid
        WHERE book_chunks_fts MATCH :ftsQuery
        LIMIT :limit
        """
    )
    suspend fun searchAllBookChunks(ftsQuery: String, limit: Int = 20): List<BookChunkEntity>

    /**
     * بحث FTS4 محصور حصراً في الكتب/الدواوين التي حددها الشاعر للجلسة.
     */
    @Query(
        """
        SELECT book_chunks.* FROM book_chunks
        JOIN book_chunks_fts ON book_chunks.id = book_chunks_fts.rowid
        WHERE book_chunks_fts MATCH :ftsQuery
          AND book_chunks.book_id IN (:bookIds)
        LIMIT :limit
        """
    )
    suspend fun searchBookChunksInBooks(
        ftsQuery: String,
        bookIds: List<Long>,
        limit: Int = 20
    ): List<BookChunkEntity>

    @Transaction
    suspend fun insertBookWithChunks(
        book: BookEntity,
        chunks: List<BookChunkEntity>
    ): Long {
        val bookId = insertBook(book)
        val boundChunks = chunks.map { it.copy(bookId = bookId) }
        insertChunks(boundChunks)
        return bookId
    }
}
