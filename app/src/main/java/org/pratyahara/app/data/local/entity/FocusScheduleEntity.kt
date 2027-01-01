package org.pratyahara.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,

    // Minutes after midnight: 0..1439
    val startMinute: Int,
    val endMinute: Int,

    // Monday = bit 0, Tuesday = bit 1, ... Sunday = bit 6
    val daysOfWeekMask: Int,

    val enabled: Boolean = true,

    val instagramReelsEnabled: Boolean = false,
    val youtubeShortsEnabled: Boolean = false
)
