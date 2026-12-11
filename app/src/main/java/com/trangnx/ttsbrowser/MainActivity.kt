package com.trangnx.ttsbrowser

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.data.settings.AppTheme
import com.trangnx.ttsbrowser.ui.navigation.AppNavHost
import com.trangnx.ttsbrowser.ui.theme.TtsBrowserTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = (application as TtsBrowserApp).container.settingsRepository
        setContent {
            val appTheme by settings.appTheme.collectAsStateWithLifecycle(initialValue = AppTheme.System)
            val dark = when (appTheme) {
                AppTheme.System -> isSystemInDarkTheme()
                AppTheme.Light -> false
                AppTheme.Dark -> true
            }
            // Status and navigation bar icons follow the app's choice, not only the system's.
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            TtsBrowserTheme(darkTheme = dark) {
                AppNavHost()
            }
        }
    }
}
