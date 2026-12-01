package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.ChannelEntity
import com.example.data.model.EpgChannelAliasEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.EpgSourceEntity
import com.example.data.model.PlaylistSourceEntity

@Database(
    entities = [
        ChannelEntity::class,
        PlaylistSourceEntity::class,
        EpgSourceEntity::class,
        EpgProgramEntity::class,
        EpgChannelAliasEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class TvDatabase : RoomDatabase() {
    abstract fun tvDao(): TvDao

    companion object {
        @Volatile
        private var INSTANCE: TvDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE channels ADD COLUMN isGeoBlocked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_tvgId ON channels (tvgId)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS epg_sources (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        url TEXT NOT NULL,
                        description TEXT NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        isBuiltIn INTEGER NOT NULL,
                        programCount INTEGER NOT NULL,
                        lastSyncedAt INTEGER NOT NULL,
                        lastError TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS epg_programs (
                        id TEXT NOT NULL PRIMARY KEY,
                        sourceId TEXT NOT NULL,
                        epgChannelId TEXT NOT NULL,
                        channelKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT,
                        description TEXT,
                        category TEXT,
                        iconUrl TEXT,
                        startTimeMs INTEGER NOT NULL,
                        stopTimeMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_epg_programs_sourceId ON epg_programs (sourceId)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_epg_programs_channelKey_startTimeMs_stopTimeMs ON epg_programs (channelKey, startTimeMs, stopTimeMs)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_epg_programs_stopTimeMs ON epg_programs (stopTimeMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS epg_channel_aliases (
                        sourceId TEXT NOT NULL,
                        aliasKey TEXT NOT NULL,
                        channelKey TEXT NOT NULL,
                        PRIMARY KEY (sourceId, aliasKey, channelKey)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_epg_channel_aliases_sourceId ON epg_channel_aliases (sourceId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_epg_channel_aliases_aliasKey ON epg_channel_aliases (aliasKey)")
            }
        }

        fun getInstance(context: Context): TvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TvDatabase::class.java,
                    "libretv_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
