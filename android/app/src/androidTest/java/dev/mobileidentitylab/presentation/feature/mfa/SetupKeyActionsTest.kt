package dev.mobileidentitylab.presentation.feature.mfa

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.mobileidentitylab.MainActivity
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupKeyActionsTest {
    @Test
    fun qrDialogOpensAndReturnsToSameDeviceSetup() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    IdentityLabTheme {
                        Column(Modifier.safeDrawingPadding()) {
                            SetupKeyActions("SAMPLE", "otpauth://totp/Lab:test?secret=SAMPLE", enabled = true)
                        }
                    }
                }
            }
            awaitLabel(R.string.show_setup_qr).clickParent()
            awaitLabel(R.string.scan_setup_qr)
            awaitLabel(R.string.setup_qr_done).clickParent()
            awaitLabel(R.string.copy_setup_key)
        }
    }

    private fun awaitLabel(resource: Int): AccessibilityNodeInfo {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val label = instrumentation.targetContext.getString(resource)
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.uiAutomation.rootInActiveWindow?.findLabel(label)?.let { return it }
            SystemClock.sleep(50)
        }
        error("Missing setup control $label")
    }

    private fun AccessibilityNodeInfo.findLabel(label: String): AccessibilityNodeInfo? {
        if (text?.toString() == label) return this
        repeat(childCount) { index -> getChild(index)?.findLabel(label)?.let { return it } }
        return null
    }

    private fun AccessibilityNodeInfo.clickParent() {
        var node = this
        while (!node.isClickable) node = checkNotNull(node.parent)
        check(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
}
