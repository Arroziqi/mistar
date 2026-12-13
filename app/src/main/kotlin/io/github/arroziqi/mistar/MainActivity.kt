package io.github.arroziqi.mistar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.arroziqi.mistar.core.designsystem.theme.MistarTheme
import io.github.arroziqi.mistar.navigation.MistarNavHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MistarApp).container
        setContent {
            MistarTheme {
                MistarNavHost(container)
            }
        }
    }
}
