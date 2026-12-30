package org.pratyahara.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "focus_sessions",
    indices = [Index(value = ["status"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val startedAtEpochMillis: Long,

    val endsAtEpochMillis: Long,

    val status: String = "ACTIVE",

    val endedAtEpochMillis: Long? = null
)
