package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.session.SessionSnapshot
import kotlin.time.TimeMark

interface SessionRepository {
    suspend fun getSession(): SessionResponse
    suspend fun restoreSession(rotate: Boolean)
    /** A scheduled refresh supplies its deadline so a newer or cleared session is skipped. */
    suspend fun refreshSession(rotate: Boolean, expectedExpiry: TimeMark? = null): SessionSnapshot
    suspend fun signOut()
    suspend fun clearCredentials()

    /** Serializes cross-feature session changes with restore, refresh and sign-out. */
    suspend fun <T> withSessionAccess(action: suspend () -> T): T
}

internal class StoredCredentialsUnavailableException(cause: Exception) : IllegalStateException(cause)
