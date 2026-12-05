package com.dialectical.council

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dialectical.council.ui.navigation.CouncilAppRoot
import com.dialectical.council.ui.theme.DialecticalCouncilTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkScrim = 0xFF0D0E12.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkScrim),
            navigationBarStyle = SystemBarStyle.dark(darkScrim)
        )
        val container = (application as CouncilApplication).container
        setContent {
            DialecticalCouncilTheme {
                CouncilAppRoot(container = container)
            }
        }
    }
}
