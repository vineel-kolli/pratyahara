package org.pratyahara.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.pratyahara.app.data.local.dao.BlockedAppDao
import org.pratyahara.app.data.local.dao.BlockerSettingsDao
import org.pratyahara.app.data.local.dao.FocusSessionDao
import org.pratyahara.app.data.local.entity.BlockedAppEntity
import org.pratyahara.app.data.local.entity.BlockerSettingsEntity
import org.pratyahara.app.data.local.entity.FocusSessionEntity

@Database(
    entities = [
        BlockedAppEntity::class,
        FocusSessionEntity::class,
        BlockerSettingsEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PratyaharaDatabase : RoomDatabase() {

    abstract fun blockedAppDao(): BlockedAppDao

    abstract fun focusSessionDao(): FocusSessionDao

    abstract fun blockerSettingsDao(): BlockerSettingsDao

    companion object {

        @Volatile
        private var INSTANCE: PratyaharaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS focus_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        startedAtEpochMillis INTEGER NOT NULL,
                        endsAtEpochMillis INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        endedAtEpochMillis INTEGER
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_focus_sessions_status
                    ON focus_sessions(status)
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS blocker_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        instagramReelsEnabled INTEGER NOT NULL,
                        youtubeShortsEnabled INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO blocker_settings
                    (id, instagramReelsEnabled, youtubeShortsEnabled)
                    VALUES (1, 0, 0)
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PratyaharaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PratyaharaDatabase::class.java,
                    "pratyahara.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}