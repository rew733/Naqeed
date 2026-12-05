package com.dialectical.council.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "web_sources",
    indices = [Index(value = ["url"], unique = true)]
)
data class WebSourceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "domain")
    val domain: String,
    @ColumnInfo(name = "raw_clean_text")
    val rawCleanText: String,
    @ColumnInfo(name = "word_count")
    val wordCount: Int,
    @ColumnInfo(name = "chunk_count")
    val chunkCount: Int,
    @ColumnInfo(name = "fetched_at")
    val fetchedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "web_source_chunks",
    foreignKeys = [
        ForeignKey(
            entity = WebSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["web_source_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["web_source_id"])]
)
data class WebSourceChunkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "web_source_id")
    val webSourceId: Long,
    @ColumnInfo(name = "chunk_index")
    val chunkIndex: Int,
    @ColumnInfo(name = "word_count")
    val wordCount: Int,
    @ColumnInfo(name = "original_content")
    val originalContent: String,
    @ColumnInfo(name = "normalized_content")
    val normalizedContent: String
)

@Fts4(contentEntity = WebSourceChunkEntity::class)
@Entity(tableName = "web_source_chunks_fts")
data class WebSourceChunkFtsEntity(
    @ColumnInfo(name = "normalized_content")
    val normalizedContent: String
)
