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
import org.pratyahara.app.data.local.dao.FocusScheduleDao
import org.pratyahara.app.data.local.entity.BlockedAppEntity
import org.pratyahara.app.data.local.entity.BlockerSettingsEntity
import org.pratyahara.app.data.local.entity.FocusSessionEntity
import org.pratyahara.app.data.local.entity.FocusScheduleEntity
import org.pratyahara.app.data.local.entity.ScheduleBlockedAppEntity

@Database(
    entities = [
        BlockedAppEntity::class,
        FocusSessionEntity::class,
        BlockerSettingsEntity::class,
        FocusScheduleEntity::class,
        ScheduleBlockedAppEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class PratyaharaDatabase : RoomDatabase() {

    abstract fun blockedAppDao(): BlockedAppDao

    abstract fun focusSessionDao(): FocusSessionDao

    abstract fun blockerSettingsDao(): BlockerSettingsDao

    abstract fun focusScheduleDao(): FocusScheduleDao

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


        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS focus_schedules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        startMinute INTEGER NOT NULL,
                        endMinute INTEGER NOT NULL,
                        daysOfWeekMask INTEGER NOT NULL,
                        enabled INTEGER NOT NULL,
                        instagramReelsEnabled INTEGER NOT NULL,
                        youtubeShortsEnabled INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS schedule_blocked_apps (
                        scheduleId INTEGER NOT NULL,
                        packageName TEXT NOT NULL,
                        PRIMARY KEY(scheduleId, packageName),
                        FOREIGN KEY(scheduleId)
                            REFERENCES focus_schedules(id)
                            ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    index_schedule_blocked_apps_scheduleId
                    ON schedule_blocked_apps(scheduleId)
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}