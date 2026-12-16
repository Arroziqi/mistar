package io.github.arroziqi.mistar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import io.github.arroziqi.mistar.core.designsystem.theme.MistarTheme
import io.github.arroziqi.mistar.navigation.MistarNavHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setOnExitAnimationListener(::playSplashExit)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MistarApp).container
        setContent {
            MistarTheme {
                MistarNavHost(container)
            }
        }
    }

    /** The tape grows and fades into the camera screen instead of the splash cutting away. */
    private fun playSplashExit(splash: SplashScreenViewProvider) {
        val icon = splash.iconView
        icon.animate()
            .scaleX(SPLASH_EXIT_SCALE)
            .scaleY(SPLASH_EXIT_SCALE)
            .setDuration(SPLASH_EXIT_MS)
            .start()
        splash.view.animate()
            .alpha(0f)
            .setDuration(SPLASH_EXIT_MS)
            .withEndAction(splash::remove)
            .start()
    }

    private companion object {
        const val SPLASH_EXIT_MS = 300L
        const val SPLASH_EXIT_SCALE = 1.6f
    }
}
