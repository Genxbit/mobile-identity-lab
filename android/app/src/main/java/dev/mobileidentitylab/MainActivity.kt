package dev.mobileidentitylab

import android.graphics.Color
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import dev.mobileidentitylab.domain.auth.FacebookCredentialProvider
import dev.mobileidentitylab.presentation.identity.IdentityRoute
import dev.mobileidentitylab.presentation.identity.IdentityViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var facebookCredentialProvider: FacebookCredentialProvider
    private val identityViewModel: IdentityViewModel by viewModels()

    @Deprecated("Facebook SDK 18.3 routes its login activity result through this Activity callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        facebookCredentialProvider.onActivityResult(requestCode, resultCode, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent { IdentityRoute(identityViewModel) }
    }
}
