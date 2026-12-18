package dev.mobileidentitylab.domain.session

import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.SessionRepository
import java.lang.reflect.Proxy
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProactiveSessionRefreshTest {
    private val sessions = InMemorySessionManager(object : TokenStorage {
        override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) = Unit
        override suspend fun selectMode(mode: TokenStorageMode) = Unit
        override suspend fun selectedMode() = TokenStorageMode.IN_MEMORY
        override suspend fun clear() = Unit
        override suspend fun restore() = null
        override fun accessToken() = null
        override fun refreshToken() = null
    })
    private val strategy = MutableStateFlow(RefreshStrategy.MANUAL)
    private val requests = mutableListOf<Pair<Boolean, TimeMark>>()
    private val repository = Proxy.newProxyInstance(
        SessionRepository::class.java.classLoader,
        arrayOf(SessionRepository::class.java),
    ) { _, method, args ->
        check(method.name == "refreshSession")
        requests += (args[0] as Boolean) to (args[1] as TimeMark)
        sessions.state.value
    } as SessionRepository

    private suspend fun publish(expiry: TimeMark) = sessions.acceptSession(
        SessionResponse(authenticated = true, sessionStatus = "authenticated"),
        TokenStorageMode.IN_MEMORY,
        expiresAt = expiry,
    )

    private fun TestScope.observe(rotate: () -> Boolean = { true }) {
        backgroundScope.launch {
            ProactiveSessionRefresh(sessions, repository).observe(strategy, rotate) { error("Unexpected refresh failure") }
        }
        runCurrent()
    }

    private fun TestScope.elapse(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    @Test
    fun `enabling proactive refresh uses the original deadline and latest rotate choice`() = runTest {
        val deadline = testScheduler.timeSource.markNow() + 120.seconds
        publish(deadline)
        var rotate = true
        observe { rotate }
        elapse(60.seconds)

        strategy.value = RefreshStrategy.PROACTIVE
        runCurrent()
        elapse(29.seconds)
        assertTrue(requests.isEmpty())

        rotate = false
        elapse(1.seconds)
        assertEquals(listOf(false to deadline), requests)
    }

    @Test
    fun `a renewed deadline replaces the previous timer and clearing the session cancels the next timer`() = runTest {
        publish(testScheduler.timeSource.markNow() + 60.seconds)
        strategy.value = RefreshStrategy.PROACTIVE
        observe()

        elapse(10.seconds)
        val renewedDeadline = testScheduler.timeSource.markNow() + 60.seconds
        publish(renewedDeadline)
        runCurrent()
        elapse(20.seconds)
        assertTrue(requests.isEmpty())

        elapse(10.seconds)
        assertEquals(listOf(true to renewedDeadline), requests)

        publish(testScheduler.timeSource.markNow() + 60.seconds)
        runCurrent()
        sessions.clear()
        runCurrent()
        elapse(60.seconds)
        assertEquals(listOf(true to renewedDeadline), requests)
    }
}
