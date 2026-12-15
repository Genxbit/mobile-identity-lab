package dev.mobileidentitylab

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.mobileidentitylab.presentation.identity.IdentityRoute
import dev.mobileidentitylab.presentation.identity.IdentityViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val identityViewModel: IdentityViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent { IdentityRoute(identityViewModel) }
    }
}
