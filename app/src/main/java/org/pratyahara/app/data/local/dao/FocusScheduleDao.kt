package org.pratyahara.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import org.pratyahara.app.data.local.entity.FocusScheduleEntity
import org.pratyahara.app.data.local.entity.FocusScheduleWithApps
import org.pratyahara.app.data.local.entity.ScheduleBlockedAppEntity

@Dao
interface FocusScheduleDao {

    @Transaction
    @Query("SELECT * FROM focus_schedules ORDER BY startMinute, id")
    fun observeSchedules(): Flow<List<FocusScheduleWithApps>>

    @Query("SELECT * FROM focus_schedules WHERE id = :scheduleId")
    suspend fun getSchedule(scheduleId: Long): FocusScheduleEntity?

    @Transaction
    @Query("SELECT * FROM focus_schedules WHERE id = :scheduleId")
    suspend fun getScheduleWithApps(
        scheduleId: Long
    ): FocusScheduleWithApps?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSchedule(schedule: FocusScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: FocusScheduleEntity)

    @Query("DELETE FROM focus_schedules WHERE id = :scheduleId")
    suspend fun deleteSchedule(scheduleId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlockedApp(app: ScheduleBlockedAppEntity)

    @Query(
        """
        DELETE FROM schedule_blocked_apps
        WHERE scheduleId = :scheduleId AND packageName = :packageName
        """
    )
    suspend fun deleteBlockedApp(scheduleId: Long, packageName: String)

    @Query("DELETE FROM schedule_blocked_apps WHERE scheduleId = :scheduleId")
    suspend fun clearBlockedApps(scheduleId: Long)
}
