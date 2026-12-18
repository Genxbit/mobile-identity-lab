package dev.mobileidentitylab.presentation.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun IdentityErrorDialog(message: UiText?, onClose: () -> Unit) {
    if (message == null) return

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.error_dialog_title)) },
        text = { Text(message.resolve()) },
        confirmButton = {
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.close))
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
internal fun IdentityErrorDialogPreview() = IdentityLabTheme {
    IdentityErrorDialog(message = UiText.Resource(R.string.couldn_t_reach_the_demo_backend), onClose = {})
}
