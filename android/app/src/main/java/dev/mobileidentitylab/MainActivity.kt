package dev.mobileidentitylab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.mobileidentitylab.presentation.identity.IdentityScreen
import dev.mobileidentitylab.presentation.identity.IdentityViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val identityViewModel: IdentityViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { IdentityScreen(identityViewModel) }
    }
}
