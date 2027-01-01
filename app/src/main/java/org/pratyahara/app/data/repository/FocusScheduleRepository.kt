package org.pratyahara.app.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.local.entity.FocusScheduleEntity
import org.pratyahara.app.data.local.entity.FocusScheduleWithApps
import org.pratyahara.app.data.local.entity.ScheduleBlockedAppEntity

class FocusScheduleRepository(
    private val database: PratyaharaDatabase
) {
    private val dao = database.focusScheduleDao()

    val schedules: Flow<List<FocusScheduleWithApps>> =
        dao.observeSchedules()

    /**
     * Creates or updates one schedule and replaces only its app selections.
     * All changes succeed or fail together.
     *
     * An ID of 0 means this is a new schedule.
     */
    suspend fun saveSchedule(
        schedule: FocusScheduleEntity,
        selectedPackageNames: Set<String>
    ): Long {
        require(schedule.name.isNotBlank()) {
            "Schedule name cannot be empty."
        }
        require(schedule.startMinute in 0..1439) {
            "Invalid start time."
        }
        require(schedule.endMinute in 0..1439) {
            "Invalid end time."
        }
        require(schedule.daysOfWeekMask in 1..127) {
            "Select at least one day."
        }

        val packages = selectedPackageNames
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        return database.withTransaction {
            val scheduleId = if (schedule.id == 0L) {
                dao.insertSchedule(schedule.copy(name = schedule.name.trim()))
            } else {
                require(dao.getSchedule(schedule.id) != null) {
                    "Schedule does not exist."
                }

                dao.updateSchedule(
                    schedule.copy(name = schedule.name.trim())
                )
                schedule.id
            }

            dao.clearBlockedApps(scheduleId)

            packages.forEach { packageName ->
                dao.insertBlockedApp(
                    ScheduleBlockedAppEntity(
                        scheduleId = scheduleId,
                        packageName = packageName
                    )
                )
            }

            scheduleId
        }
    }

    suspend fun setEnabled(
        scheduleId: Long,
        enabled: Boolean
    ) {
        val schedule = dao.getSchedule(scheduleId) ?: return
        dao.updateSchedule(schedule.copy(enabled = enabled))
    }

    suspend fun deleteSchedule(scheduleId: Long) {
        dao.deleteSchedule(scheduleId)
    }

    suspend fun getSchedule(
        scheduleId: Long
    ): FocusScheduleEntity? {
        return dao.getSchedule(scheduleId)
    }

    suspend fun getScheduleWithApps(
        scheduleId: Long
    ): FocusScheduleWithApps? {
        return dao.getScheduleWithApps(scheduleId)
    }
}
