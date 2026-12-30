package org.pratyahara.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocker_settings")
data class BlockerSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val instagramReelsEnabled: Boolean = false,
    val youtubeShortsEnabled: Boolean = false
)
