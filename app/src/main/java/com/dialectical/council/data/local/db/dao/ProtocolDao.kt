package com.dialectical.council.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProtocolDao {

    @Query("SELECT * FROM protocols ORDER BY is_enabled DESC, is_built_in DESC, id ASC")
    fun observeAllProtocols(): Flow<List<ProtocolEntity>>

    @Query("SELECT * FROM protocols WHERE is_enabled = 1 ORDER BY id ASC")
    fun observeEnabledProtocols(): Flow<List<ProtocolEntity>>

    @Query("SELECT * FROM protocols WHERE is_enabled = 1 ORDER BY id ASC")
    suspend fun getEnabledProtocols(): List<ProtocolEntity>

    @Query("SELECT * FROM protocols WHERE id = :protocolId")
    suspend fun getProtocolById(protocolId: Long): ProtocolEntity?

    @Query("SELECT COUNT(*) FROM protocols")
    suspend fun countProtocols(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProtocol(protocol: ProtocolEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(protocols: List<ProtocolEntity>)

    @Update
    suspend fun updateProtocol(protocol: ProtocolEntity)

    @Query("UPDATE protocols SET is_enabled = :enabled, updated_at = :updatedAt WHERE id = :protocolId")
    suspend fun setProtocolEnabled(
        protocolId: Long,
        enabled: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM protocols WHERE id = :protocolId")
    suspend fun deleteProtocolById(protocolId: Long)
}
