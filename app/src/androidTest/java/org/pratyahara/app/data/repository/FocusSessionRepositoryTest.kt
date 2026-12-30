package org.pratyahara.app.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.local.entity.FocusSessionEntity

@RunWith(AndroidJUnit4::class)
class FocusSessionRepositoryTest {

    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        PratyaharaDatabase::class.java
    )
        .allowMainThreadQueries()
        .build()

    private val repository = FocusSessionRepository(
        database.focusSessionDao()
    )

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun startSession_storesCorrectDuration() = runBlocking {
        val beforeStart = System.currentTimeMillis()

        val sessionId = repository.startSession(25)

        val afterStart = System.currentTimeMillis()
        val session = database.focusSessionDao().getActiveSession()

        assertTrue(sessionId > 0)
        assertNotNull(session)
        assertEquals("ACTIVE", session!!.status)
        assertTrue(session.startedAtEpochMillis in beforeStart..afterStart)
        assertEquals(
            25 * 60_000L,
            session.endsAtEpochMillis - session.startedAtEpochMillis
        )
    }

    @Test
    fun startSession_rejectsSecondActiveSession() = runBlocking {
        repository.startSession(25)

        try {
            repository.startSession(30)
            throw AssertionError("A second active session was allowed.")
        } catch (exception: IllegalStateException) {
            assertEquals(
                "A focus session is already active.",
                exception.message
            )
        }
    }

    @Test
    fun expireSessionIfNeeded_completesExpiredSession() = runBlocking {
        val now = System.currentTimeMillis()

        database.focusSessionDao().insert(
            FocusSessionEntity(
                startedAtEpochMillis = now - 120_000L,
                endsAtEpochMillis = now - 60_000L
            )
        )

        repository.expireSessionIfNeeded()

        val activeSession = repository.activeSession.first()
        val allSessions = database.focusSessionDao().observeAllSessions().first()

        assertNull(activeSession)
        assertEquals(1, allSessions.size)
        assertEquals("COMPLETED", allSessions.first().status)
        assertEquals(
            now - 60_000L,
            allSessions.first().endedAtEpochMillis
        )
    }
}
