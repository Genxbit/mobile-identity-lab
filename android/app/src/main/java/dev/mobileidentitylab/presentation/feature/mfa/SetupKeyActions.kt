package dev.mobileidentitylab.presentation.feature.mfa

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.google.zxing.BarcodeFormat
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.SecondaryDemoButton
import java.net.URI
import java.net.URISyntaxException
import java.util.UUID
import kotlinx.coroutines.delay

@Composable
internal fun SetupKeyActions(secret: String, uri: String?, enabled: Boolean) {
    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    var clipId by remember(secret) { mutableStateOf<String?>(null) }
    var showQr by remember(secret) { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    var leftApp by remember(secret) { mutableStateOf(false) }

    // Only clear our own clip. Android restricts clipboard access while another app has focus.
    fun clearKey() {
        val id = clipId ?: return
        if (clipboard.primaryClipDescription?.label == id) clipboard.clearPrimaryClip()
        clipId = null
    }
    LaunchedEffect(clipId, focused) {
        if (clipId == null) return@LaunchedEffect
        if (!focused) {
            leftApp = true
        } else {
            if (!leftApp) delay(60_000)
            clearKey()
        }
    }
    DisposableEffect(secret) { onDispose { clearKey() } }

    SecondaryDemoButton(
        label = stringResource(R.string.copy_setup_key),
        enabled = enabled,
        onClick = {
            val id = UUID.randomUUID().toString()
            val clip = ClipData.newPlainText(id, secret)
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
            clipboard.setPrimaryClip(clip)
            leftApp = false
            clipId = id
            Toast.makeText(context, R.string.setup_key_copied, Toast.LENGTH_SHORT).show()
        },
    )
    if (uri != null && remember(uri, secret) { validSetupUri(uri, secret) }) {
        TextButton(onClick = { showQr = true }, enabled = enabled) {
            Text(stringResource(R.string.show_setup_qr))
        }
        if (showQr) SetupQrDialog(uri) { showQr = false }
    }
}

internal fun validSetupUri(value: String, secret: String): Boolean {
    val uri = try {
        URI(value)
    } catch (_: URISyntaxException) {
        return false
    }
    if (uri.scheme != "otpauth" || uri.host != "totp" || uri.path.isNullOrBlank()) return false
    return uri.rawQuery?.split('&')?.singleOrNull { it.startsWith("secret=") } == "secret=$secret"
}

@Composable
private fun SetupQrDialog(uri: String, onClose: () -> Unit) {
    val matrix = remember(uri) {
        try {
            QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, 0, 0)
        } catch (_: WriterException) {
            null
        }
    }
    AlertDialog(
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.scan_setup_qr)) },
        text = {
            if (matrix == null) {
                Text(stringResource(R.string.setup_qr_unavailable))
            } else {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                    drawRect(Color.White)
                    val scale = (size.width / matrix.width).toInt().toFloat()
                    val inset = ((size.width - matrix.width * scale) / 2).toInt()
                    for (y in 0 until matrix.height) {
                        for (x in 0 until matrix.width) {
                            if (matrix[x, y]) {
                                drawRect(Color.Black, Offset(inset + x * scale, inset + y * scale), Size(scale, scale))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.setup_qr_done)) } },
    )
}
