package dev.mobileidentitylab.presentation.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel

@Composable
internal inline fun <reified VM : ViewModel> activityViewModel(): VM {
    val activity = checkNotNull(LocalActivity.current as? ComponentActivity)
    return hiltViewModel(viewModelStoreOwner = activity)
}
