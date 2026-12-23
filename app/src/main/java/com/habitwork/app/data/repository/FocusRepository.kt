package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.toFocusSession
import com.habitwork.app.domain.focus.toFocusSessionEntity
import com.habitwork.app.domain.repository.FocusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomFocusRepository(private val db: AppDatabase) : FocusRepository {
    private val dao = db.focusDao()

    override fun observeAllSessions(): Flow<List<FocusSession>> =
        dao.observeAll().map { rows -> rows.map { it.toFocusSession() } }

    override fun observeActiveSession(): Flow<FocusSession?> =
        dao.observeActive().map { it?.toFocusSession() }

    override suspend fun getAllSessionsSnapshot(): List<FocusSession> =
        dao.allSnapshot().map { it.toFocusSession() }

    override suspend fun getActiveSessionSnapshot(): FocusSession? =
        dao.activeSnapshot()?.toFocusSession()

    override suspend fun getSession(id: Long): FocusSession? =
        dao.byId(id)?.toFocusSession()

    override suspend fun insertSession(session: FocusSession): Long =
        dao.insert(session.toFocusSessionEntity())

    override suspend fun updateSession(session: FocusSession) =
        dao.update(session.toFocusSessionEntity())

    override suspend fun deleteSession(id: Long) = dao.delete(id)
}
