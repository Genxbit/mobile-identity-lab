package dev.mobileidentitylab.domain.session

import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.repository.SessionRepository
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal class ProactiveSessionRefresh @Inject constructor(
    private val sessions: SessionManager,
    private val repository: SessionRepository,
) {
    suspend fun observe(
        strategy: Flow<RefreshStrategy>,
        rotate: () -> Boolean,
        onFailure: () -> Unit,
    ) {
        combine(sessions.state, strategy) { session, selected ->
            session.expiresAt.takeIf { session.authenticated && selected == RefreshStrategy.PROACTIVE }
        }.distinctUntilChanged().collectLatest { expiry ->
            if (expiry == null) return@collectLatest
            delay((-expiry.elapsedNow() - 30.seconds).coerceAtLeast(1.seconds))
            try {
                repository.refreshSession(rotate(), expectedExpiry = expiry)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                onFailure()
            }
        }
    }
}
