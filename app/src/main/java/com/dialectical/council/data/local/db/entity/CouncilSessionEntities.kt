package com.dialectical.council.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dialectical.council.domain.model.CouncilPhase

@Entity(tableName = "council_sessions")
data class CouncilSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "original_draft")
    val originalDraft: String,
    @ColumnInfo(name = "current_draft")
    val currentDraft: String,
    @ColumnInfo(name = "current_version_number")
    val currentVersionNumber: Int = 1,
    /** قائمة JSON فارغة "[]" تعني البحث في كامل المكتبة تلقائياً. */
    @ColumnInfo(name = "selected_book_ids_json")
    val selectedBookIdsJson: String = "[]",
    /** قائمة JSON فارغة "[]" تعني البحث في كامل الروابط تلقائياً. */
    @ColumnInfo(name = "selected_web_source_ids_json")
    val selectedWebSourceIdsJson: String = "[]",
    @ColumnInfo(name = "current_phase")
    val currentPhase: String = CouncilPhase.IDLE.storageKey,
    @ColumnInfo(name = "round_count")
    val roundCount: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "draft_versions",
    foreignKeys = [
        ForeignKey(
            entity = CouncilSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["session_id"])]
)
data class DraftVersionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "version_number")
    val versionNumber: Int,
    @ColumnInfo(name = "draft_text")
    val draftText: String,
    @ColumnInfo(name = "note")
    val note: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "dialectical_messages",
    foreignKeys = [
        ForeignKey(
            entity = CouncilSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["session_id"])]
)
data class DialecticalMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "round_index")
    val roundIndex: Int,
    @ColumnInfo(name = "role")
    val role: String,
    @ColumnInfo(name = "model_id")
    val modelId: String = "",
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "referenced_sources_json")
    val referencedSourcesJson: String = "[]",
    @ColumnInfo(name = "applied_protocols_json")
    val appliedProtocolsJson: String = "[]",
    @ColumnInfo(name = "is_partial")
    val isPartial: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
