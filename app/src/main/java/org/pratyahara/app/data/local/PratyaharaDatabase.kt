package org.pratyahara.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.pratyahara.app.data.local.dao.BlockedAppDao
import org.pratyahara.app.data.local.dao.FocusSessionDao
import org.pratyahara.app.data.local.entity.BlockedAppEntity
import org.pratyahara.app.data.local.entity.FocusSessionEntity

@Database(
    entities = [
        BlockedAppEntity::class,
        FocusSessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PratyaharaDatabase : RoomDatabase() {

    abstract fun blockedAppDao(): BlockedAppDao

    abstract fun focusSessionDao(): FocusSessionDao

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

        fun getInstance(context: Context): PratyaharaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PratyaharaDatabase::class.java,
                    "pratyahara.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
