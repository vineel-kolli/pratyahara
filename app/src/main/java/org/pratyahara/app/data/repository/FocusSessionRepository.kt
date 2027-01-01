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

    suspend fun startSession(durationSeconds: Int): Long {
        require(durationSeconds in 1..86399) {
            "Focus duration must be between 1 second and 23 hours, 59 minutes, 59 seconds."
        }

        val now = System.currentTimeMillis()
        val endTime = now + durationSeconds * 1000L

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
