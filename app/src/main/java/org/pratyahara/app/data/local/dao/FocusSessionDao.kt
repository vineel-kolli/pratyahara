package org.pratyahara.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import org.pratyahara.app.data.local.entity.FocusSessionEntity

@Dao
interface FocusSessionDao {

    @Query("""
        SELECT * FROM focus_sessions
        WHERE status = 'ACTIVE'
        ORDER BY id DESC
        LIMIT 1
    """)
    fun observeActiveSession(): Flow<FocusSessionEntity?>

    @Query("""
        SELECT * FROM focus_sessions
        WHERE status = 'ACTIVE'
        ORDER BY id DESC
        LIMIT 1
    """)
    suspend fun getActiveSession(): FocusSessionEntity?

    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("""
        UPDATE focus_sessions
        SET status = :status,
            endedAtEpochMillis = :endedAt
        WHERE id = :sessionId
    """)
    suspend fun updateStatus(
        sessionId: Long,
        status: String,
        endedAt: Long
    )

    @Transaction
    suspend fun insertIfNoActiveSession(
        session: FocusSessionEntity
    ): Long {
        val existing = getActiveSession()

        if (existing != null) {
            if (existing.endsAtEpochMillis > session.startedAtEpochMillis) {
                throw IllegalStateException(
                    "A focus session is already active."
                )
            }

            updateStatus(
                sessionId = existing.id,
                status = "COMPLETED",
                endedAt = existing.endsAtEpochMillis
            )
        }

        return insert(session)
    }

    @Query("SELECT * FROM focus_sessions ORDER BY id DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>
}
