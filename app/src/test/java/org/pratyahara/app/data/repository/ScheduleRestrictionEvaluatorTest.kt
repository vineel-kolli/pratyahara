package org.pratyahara.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pratyahara.app.data.local.entity.FocusScheduleEntity
import org.pratyahara.app.data.local.entity.FocusScheduleWithApps
import org.pratyahara.app.data.local.entity.ScheduleBlockedAppEntity
import java.time.LocalDateTime

class ScheduleRestrictionEvaluatorTest {

    private fun schedule(
        daysMask: Int,
        start: Int,
        end: Int,
        enabled: Boolean = true,
        reels: Boolean = false,
        shorts: Boolean = false,
        packages: List<String> = emptyList()
    ) = FocusScheduleWithApps(
        schedule = FocusScheduleEntity(
            id = 1,
            name = "Test",
            startMinute = start,
            endMinute = end,
            daysOfWeekMask = daysMask,
            enabled = enabled,
            instagramReelsEnabled = reels,
            youtubeShortsEnabled = shorts
        ),
        blockedApps = packages.map {
            ScheduleBlockedAppEntity(1, it)
        }
    )

    @Test
    fun sameDayScheduleIsActiveInsideItsTimeRange() {
        val monday = 1 shl 0
        val item = schedule(monday, 9 * 60, 17 * 60)

        assertTrue(
            ScheduleRestrictionEvaluator.isActive(
                item,
                LocalDateTime.of(2026, 12, 28, 12, 0)
            )
        )
    }

    @Test
    fun sameDayScheduleIsInactiveAtEndTime() {
        val monday = 1 shl 0
        val item = schedule(monday, 9 * 60, 17 * 60)

        assertFalse(
            ScheduleRestrictionEvaluator.isActive(
                item,
                LocalDateTime.of(2026, 12, 28, 17, 0)
            )
        )
    }

    @Test
    fun overnightScheduleUsesItsStartDayAfterMidnight() {
        val monday = 1 shl 0
        val item = schedule(monday, 22 * 60, 6 * 60)

        // Tuesday at 02:00, but the schedule started on Monday.
        assertTrue(
            ScheduleRestrictionEvaluator.isActive(
                item,
                LocalDateTime.of(2026, 12, 29, 2, 0)
            )
        )
    }

    @Test
    fun overnightScheduleDoesNotContinueIfPreviousDayWasNotSelected() {
        val tuesday = 1 shl 1
        val item = schedule(tuesday, 22 * 60, 6 * 60)

        // Wednesday at 02:00; Tuesday was selected, so this is active.
        assertTrue(
            ScheduleRestrictionEvaluator.isActive(
                item,
                LocalDateTime.of(2026, 12, 30, 2, 0)
            )
        )

        // Tuesday at 02:00; Monday was not selected.
        assertFalse(
            ScheduleRestrictionEvaluator.isActive(
                item,
                LocalDateTime.of(2026, 12, 29, 2, 0)
            )
        )
    }

    @Test
    fun disabledScheduleDoesNotContributeRestrictions() {
        val item = schedule(
            daysMask = 127,
            start = 0,
            end = 1439,
            enabled = false,
            reels = true,
            packages = listOf("com.instagram.android")
        )

        val result = ScheduleRestrictionEvaluator.evaluate(
            listOf(item),
            LocalDateTime.of(2026, 12, 28, 12, 0)
        )

        assertTrue(result.blockedPackages.isEmpty())
        assertFalse(result.instagramReelsEnabled)
    }

    @Test
    fun overlappingSchedulesCombineTheirRestrictions() {
        val monday = 1 shl 0

        val first = schedule(
            daysMask = monday,
            start = 9 * 60,
            end = 13 * 60,
            reels = true,
            packages = listOf("com.instagram.android")
        )

        val second = schedule(
            daysMask = monday,
            start = 11 * 60,
            end = 15 * 60,
            shorts = true,
            packages = listOf("com.google.android.youtube")
        ).copy(
            schedule = schedule(
                daysMask = monday,
                start = 11 * 60,
                end = 15 * 60,
                shorts = true
            ).schedule.copy(id = 2),
            blockedApps = listOf(
                ScheduleBlockedAppEntity(2, "com.google.android.youtube")
            )
        )

        val result = ScheduleRestrictionEvaluator.evaluate(
            listOf(first, second),
            LocalDateTime.of(2026, 12, 28, 12, 0)
        )

        assertEquals(
            setOf(
                "com.instagram.android",
                "com.google.android.youtube"
            ),
            result.blockedPackages
        )
        assertTrue(result.instagramReelsEnabled)
        assertTrue(result.youtubeShortsEnabled)
    }
}
