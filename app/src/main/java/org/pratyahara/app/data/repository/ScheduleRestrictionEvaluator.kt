package org.pratyahara.app.data.repository

import org.pratyahara.app.data.local.entity.FocusScheduleWithApps
import java.time.LocalDateTime

data class ScheduleRestrictions(
    val blockedPackages: Set<String> = emptySet(),
    val instagramReelsEnabled: Boolean = false,
    val youtubeShortsEnabled: Boolean = false
)

object ScheduleRestrictionEvaluator {

    fun evaluate(
        schedules: List<FocusScheduleWithApps>,
        now: LocalDateTime = LocalDateTime.now()
    ): ScheduleRestrictions {
        val activeSchedules = schedules.filter { item ->
            item.schedule.enabled && isActive(item, now)
        }

        return ScheduleRestrictions(
            blockedPackages = activeSchedules
                .flatMap { item ->
                    item.blockedApps.map { it.packageName }
                }
                .toSet(),

            instagramReelsEnabled = activeSchedules.any {
                it.schedule.instagramReelsEnabled
            },

            youtubeShortsEnabled = activeSchedules.any {
                it.schedule.youtubeShortsEnabled
            }
        )
    }

    fun isActive(
        item: FocusScheduleWithApps,
        now: LocalDateTime
    ): Boolean {
        val schedule = item.schedule
        val currentMinute = now.hour * 60 + now.minute

        val start = schedule.startMinute
        val end = schedule.endMinute

        if (start == end) return false

        val currentDaySelected = isDaySelected(
            schedule.daysOfWeekMask,
            now.dayOfWeek.value
        )

        return if (start < end) {
            // Same-day schedule.
            currentDaySelected &&
                currentMinute >= start &&
                currentMinute < end
        } else {
            // Overnight schedule: the selected day is its start day.
            if (currentMinute >= start) {
                currentDaySelected
            } else if (currentMinute < end) {
                val previousDay = if (now.dayOfWeek.value == 1) {
                    7
                } else {
                    now.dayOfWeek.value - 1
                }

                isDaySelected(
                    schedule.daysOfWeekMask,
                    previousDay
                )
            } else {
                false
            }
        }
    }

    private fun isDaySelected(
        mask: Int,
        dayOfWeek: Int
    ): Boolean {
        // java.time: Monday = 1, Sunday = 7.
        val bit = 1 shl (dayOfWeek - 1)
        return mask and bit != 0
    }
}
