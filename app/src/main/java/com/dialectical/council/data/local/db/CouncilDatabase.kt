package com.dialectical.council.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.dialectical.council.data.local.db.dao.BookDao
import com.dialectical.council.data.local.db.dao.CouncilSessionDao
import com.dialectical.council.data.local.db.dao.ProtocolDao
import com.dialectical.council.data.local.db.dao.QuoteDao
import com.dialectical.council.data.local.db.dao.WebSourceDao
import com.dialectical.council.data.local.db.entity.BookChunkEntity
import com.dialectical.council.data.local.db.entity.BookChunkFtsEntity
import com.dialectical.council.data.local.db.entity.BookEntity
import com.dialectical.council.data.local.db.entity.CouncilSessionEntity
import com.dialectical.council.data.local.db.entity.DialecticalMessageEntity
import com.dialectical.council.data.local.db.entity.DraftVersionEntity
import com.dialectical.council.data.local.db.entity.ProtocolEntity
import com.dialectical.council.data.local.db.entity.QuoteEntity
import com.dialectical.council.data.local.db.entity.WebSourceChunkEntity
import com.dialectical.council.data.local.db.entity.WebSourceChunkFtsEntity
import com.dialectical.council.data.local.db.entity.WebSourceEntity

@Database(
    entities = [
        CouncilSessionEntity::class,
        DraftVersionEntity::class,
        DialecticalMessageEntity::class,
        BookEntity::class,
        BookChunkEntity::class,
        BookChunkFtsEntity::class,
        WebSourceEntity::class,
        WebSourceChunkEntity::class,
        WebSourceChunkFtsEntity::class,
        ProtocolEntity::class,
        QuoteEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class CouncilDatabase : RoomDatabase() {

    abstract fun councilSessionDao(): CouncilSessionDao
    abstract fun bookDao(): BookDao
    abstract fun webSourceDao(): WebSourceDao
    abstract fun protocolDao(): ProtocolDao
    abstract fun quoteDao(): QuoteDao

    suspend fun ensureDefaultProtocolsSeeded() {
        val dao = protocolDao()
        if (dao.countProtocols() == 0) {
            dao.insertAll(DefaultProtocolsSeeder.buildSeedProtocols())
        }
    }

    companion object {
        private const val DATABASE_NAME = "dialectical_council_v2.db"

        @Volatile
        private var instance: CouncilDatabase? = null

        fun getInstance(context: Context): CouncilDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CouncilDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
