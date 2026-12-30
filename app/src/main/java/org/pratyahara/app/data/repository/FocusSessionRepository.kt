package org.pratyahara.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.pratyahara.app.data.local.dao.FocusSessionDao
import org.pratyahara.app.data.local.entity.FocusSessionEntity

class FocusSessionRepository(
    private val dao: FocusSessionDao
) {

    val activeSession: Flow<FocusSessionEntity?> =
        dao.observeActiveSession().map { session ->
            session?.takeIf {
                it.endsAtEpochMillis > System.currentTimeMillis()
            }
        }

    suspend fun startSession(durationMinutes: Int): Long {
        require(durationMinutes in 1..1440) {
            "Focus duration must be between 1 and 1440 minutes."
        }

        val now = System.currentTimeMillis()
        val endTime = now + durationMinutes * 60_000L

        return dao.insertIfNoActiveSession(
            FocusSessionEntity(
                startedAtEpochMillis = now,
                endsAtEpochMillis = endTime
            )
        )
    }

    suspend fun expireSessionIfNeeded() {
        val session = dao.getActiveSession() ?: return
        val now = System.currentTimeMillis()

        if (session.endsAtEpochMillis <= now) {
            dao.updateStatus(
                sessionId = session.id,
                status = "COMPLETED",
                endedAt = session.endsAtEpochMillis
            )
        }
    }
}
