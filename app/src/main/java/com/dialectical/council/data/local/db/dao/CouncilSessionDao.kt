package com.dialectical.council.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.dialectical.council.data.local.db.entity.CouncilSessionEntity
import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.data.local.db.entity.DraftVersionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CouncilSessionDao {

    @Query("SELECT * FROM council_sessions ORDER BY updated_at DESC")
    fun observeAllSessions(): Flow<List<CouncilSessionEntity>>

    @Query("SELECT * FROM council_sessions WHERE id = :sessionId")
    fun observeSession(sessionId: Long): Flow<CouncilSessionEntity?>

    @Query("SELECT * FROM council_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): CouncilSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: CouncilSessionEntity): Long

    @Update
    suspend fun updateSession(session: CouncilSessionEntity)

    @Query("DELETE FROM council_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query(
        "UPDATE council_sessions SET selected_book_ids_json = :bookIdsJson, " +
            "selected_web_source_ids_json = :webSourceIdsJson, updated_at = :updatedAt WHERE id = :sessionId"
    )
    suspend fun updateSessionSources(
        sessionId: Long,
        bookIdsJson: String,
        webSourceIdsJson: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE council_sessions SET current_phase = :phase, round_count = :roundCount, " +
            "updated_at = :updatedAt WHERE id = :sessionId"
    )
    suspend fun updateSessionProgress(
        sessionId: Long,
        phase: String,
        roundCount: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    // رسائل الجلسة الجدلية
    @Query("SELECT * FROM dialectical_messages WHERE session_id = :sessionId ORDER BY created_at ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<DialecticalMessageEntity>>

    @Query("SELECT * FROM dialectical_messages WHERE session_id = :sessionId ORDER BY created_at ASC, id ASC")
    suspend fun getMessages(sessionId: Long): List<DialecticalMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: DialecticalMessageEntity): Long

    @Update
    suspend fun updateMessage(message: DialecticalMessageEntity)

    // سجل تطور نسخ القصيدة (ن1 -> ن2 -> ن3)
    @Query("SELECT * FROM draft_versions WHERE session_id = :sessionId ORDER BY version_number ASC")
    fun observeDraftVersions(sessionId: Long): Flow<List<DraftVersionEntity>>

    @Query("SELECT * FROM draft_versions WHERE session_id = :sessionId ORDER BY version_number ASC")
    suspend fun getDraftVersions(sessionId: Long): List<DraftVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraftVersion(version: DraftVersionEntity): Long

    @Transaction
    suspend fun createSessionWithInitialDraft(
        title: String,
        initialDraft: String,
        selectedBookIdsJson: String = "[]",
        selectedWebSourceIdsJson: String = "[]"
    ): Long {
        val now = System.currentTimeMillis()
        val sessionId = insertSession(
            CouncilSessionEntity(
                title = title,
                originalDraft = initialDraft,
                currentDraft = initialDraft,
                currentVersionNumber = 1,
                selectedBookIdsJson = selectedBookIdsJson,
                selectedWebSourceIdsJson = selectedWebSourceIdsJson,
                createdAt = now,
                updatedAt = now
            )
        )
        insertDraftVersion(
            DraftVersionEntity(
                sessionId = sessionId,
                versionNumber = 1,
                draftText = initialDraft,
                note = "المسودة الأولى",
                createdAt = now
            )
        )
        return sessionId
    }

    @Transaction
    suspend fun appendDraftVersion(
        sessionId: Long,
        updatedDraft: String,
        note: String = ""
    ): Int {
        val session = getSessionById(sessionId) ?: return 0
        val nextVersion = session.currentVersionNumber + 1
        val now = System.currentTimeMillis()
        insertDraftVersion(
            DraftVersionEntity(
                sessionId = sessionId,
                versionNumber = nextVersion,
                draftText = updatedDraft,
                note = note.ifBlank { "تطوير النسخة $nextVersion" },
                createdAt = now
            )
        )
        updateSession(
            session.copy(
                currentDraft = updatedDraft,
                currentVersionNumber = nextVersion,
                updatedAt = now
            )
        )
        return nextVersion
    }
}
