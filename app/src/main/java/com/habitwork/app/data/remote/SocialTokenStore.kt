package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Stores the signed-in session. */
interface TokenStore {
    val session: StateFlow<SocialSession?>
    fun save(session: SocialSession)
    fun clear()
}

/** In-memory store for tests and for devices where the keystore is unavailable. */
class InMemoryTokenStore(initial: SocialSession? = null) : TokenStore {
    private val _session = MutableStateFlow(initial)
    override val session: StateFlow<SocialSession?> = _session

    override fun save(session: SocialSession) {
        _session.value = session
    }

    override fun clear() {
        _session.value = null
    }
}
