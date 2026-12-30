package org.pratyahara.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import org.pratyahara.app.data.local.entity.BlockerSettingsEntity

@Dao
interface BlockerSettingsDao {

    @Query("SELECT * FROM blocker_settings WHERE id = 1")
    fun observeSettings(): Flow<BlockerSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefault(settings: BlockerSettingsEntity)

    @Query("""
        UPDATE blocker_settings
        SET instagramReelsEnabled = :enabled
        WHERE id = 1
    """)
    suspend fun setInstagramReelsEnabled(enabled: Boolean)

    @Query("""
        UPDATE blocker_settings
        SET youtubeShortsEnabled = :enabled
        WHERE id = 1
    """)
    suspend fun setYoutubeShortsEnabled(enabled: Boolean)
}