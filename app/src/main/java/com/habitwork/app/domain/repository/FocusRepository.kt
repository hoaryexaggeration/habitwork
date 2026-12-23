package com.habitwork.app.domain.repository

import com.habitwork.app.domain.focus.FocusSession
import kotlinx.coroutines.flow.Flow

interface FocusRepository {
    fun observeAllSessions(): Flow<List<FocusSession>>
    fun observeActiveSession(): Flow<FocusSession?>
    suspend fun getAllSessionsSnapshot(): List<FocusSession>
    suspend fun getActiveSessionSnapshot(): FocusSession?
    suspend fun getSession(id: Long): FocusSession?
    suspend fun insertSession(session: FocusSession): Long
    suspend fun updateSession(session: FocusSession)
    suspend fun deleteSession(id: Long)
}
