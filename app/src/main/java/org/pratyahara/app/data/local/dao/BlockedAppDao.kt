package org.pratyahara.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import org.pratyahara.app.data.local.entity.BlockedAppEntity

@Dao
interface BlockedAppDao {

    @Query("SELECT packageName FROM blocked_apps ORDER BY packageName")
    fun observeBlockedPackages(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: BlockedAppEntity)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}
