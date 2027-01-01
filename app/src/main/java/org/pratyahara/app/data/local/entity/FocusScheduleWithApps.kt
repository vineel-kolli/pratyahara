package org.pratyahara.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class FocusScheduleWithApps(
    @Embedded
    val schedule: FocusScheduleEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "scheduleId"
    )
    val blockedApps: List<ScheduleBlockedAppEntity>
)
