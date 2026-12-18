package dev.mobileidentitylab.presentation.feature.session

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.mobileidentitylab.MainActivity
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.feature.session.components.SessionExperiments
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionExperimentsTest {
    @Test
    fun expiredSessionOffersSignInWithoutRefresh() =
        checkInactiveAction(SessionSnapshot(status = "expired"), R.string.sign_in_again)

    @Test
    fun signedOutSessionStartsDemo() =
        checkInactiveAction(SessionSnapshot(), R.string.start_a_demo)

    @Test
    fun pendingEmailOffersVerification() =
        checkInactiveAction(SessionSnapshot(status = "email_verification_required"), R.string.continue_verification)

    @Test
    fun signedInSessionOffersProfileRefreshAndLogout() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val actions = mutableListOf<String>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    IdentityLabTheme {
                        SessionContent(
                            session = SessionSnapshot(authenticated = true, simulated = false, email = "learner@example.test"),
                            loadingOperation = null,
                            onRefreshSession = { actions.add("refresh") },
                            onLogout = { actions.add("logout") },
                            busy = false,
                            onStartDemo = { error("Unexpected sign-in") },
                            onOpenProfile = { actions.add("profile") },
                        )
                    }
                }
            }
            click(context.getString(R.string.open_protected_profile))
            click(context.getString(R.string.refresh_session))
            click(context.getString(R.string.sign_out))
            instrumentation.waitForIdleSync()
            assertEquals(listOf("profile", "refresh", "logout"), actions)
            val root = checkNotNull(instrumentation.uiAutomation.rootInActiveWindow)
            assertFalse(descendants(root).any { it.text?.toString() == context.getString(R.string.simulated_session) })
        }
    }

    private fun checkInactiveAction(session: SessionSnapshot, action: Int) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val started = AtomicBoolean()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    IdentityLabTheme {
                        SessionContent(
                            session = session,
                            loadingOperation = null,
                            onRefreshSession = {},
                            onLogout = {},
                            busy = false,
                            onStartDemo = { started.set(true) },
                            onOpenProfile = {},
                        )
                    }
                }
            }
            click(context.getString(action))
            instrumentation.waitForIdleSync()
            assertEquals(true, started.get())
            val root = checkNotNull(instrumentation.uiAutomation.rootInActiveWindow)
            assertFalse(descendants(root).any { it.text?.toString() == context.getString(R.string.refresh_session) })
        }
    }

    @Test
    fun changingRefreshStrategyAndRotationEmitsTheSelectedValues() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val refresh = AtomicReference(RefreshStrategy.MANUAL)
        val rotation = AtomicBoolean(true)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setShowWhenLocked(true)
                activity.setTurnScreenOn(true)
                activity.setContent {
                    IdentityLabTheme {
                        var strategy by remember { mutableStateOf(RefreshStrategy.MANUAL) }
                        var rotate by remember { mutableStateOf(true) }
                        SessionExperiments(
                            refreshStrategy = strategy,
                            storage = TokenStorageMode.IN_MEMORY,
                            rotateRefreshToken = rotate,
                            onSelectStorage = {},
                            onSelectRefreshStrategy = {
                                strategy = it
                                refresh.set(it)
                            },
                            onSetRotateRefreshToken = {
                                rotate = it
                                rotation.set(it)
                            },
                            onExpireSession = {},
                            onRevokeSession = {},
                            onClearCredentials = {},
                            enabled = true,
                        )
                    }
                }
            }

            click(context.getString(R.string.session_experiments))
            click(context.getString(R.string.manual))
            click(context.getString(R.string.reactive))
            click(context.getString(R.string.rotate_refresh_token))
            instrumentation.waitForIdleSync()

            assertEquals(RefreshStrategy.REACTIVE, refresh.get())
            assertFalse(rotation.get())
        }
    }

    private fun click(label: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < deadline) {
            val root = automation.rootInActiveWindow
            val match = root?.let(::descendants)?.firstOrNull {
                it.text?.toString() == label || it.contentDescription?.toString() == label
            }
            var node = match
            while (node != null && !node.isClickable) node = node.parent
            if (node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return
            SystemClock.sleep(50)
        }
        val labels = automation.rootInActiveWindow?.let(::descendants)?.mapNotNull { it.text }?.toList()
        error("Could not click Session control: $label. Visible labels: $labels")
    }

    private fun descendants(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)
        repeat(node.childCount) { index ->
            node.getChild(index)?.let { yieldAll(descendants(it)) }
        }
    }
}
