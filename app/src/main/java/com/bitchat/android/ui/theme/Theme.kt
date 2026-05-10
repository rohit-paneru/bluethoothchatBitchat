package com.bitchat.android.ui.theme

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView

// Simple colors - basic beginner style
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF5722),        // Plain orange-red
    onPrimary = Color.White,
    secondary = Color(0xFF03A9F4),      // Light blue
    onSecondary = Color.White,
    background = Color(0xFF1A1A2E),     // Dark navy
    onBackground = Color(0xFFFFFFFF),   // Plain white
    surface = Color(0xFF16213E),        // Dark blue-grey
    onSurface = Color(0xFFE0E0E0),      // Light grey
    error = Color(0xFFFF0000),          // Pure red
    onError = Color.White,
    tertiary = Color(0xFFFFEB3B),       // Yellow
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2196F3),        // Blue
    onPrimary = Color.White,
    secondary = Color(0xFFFF9800),      // Orange
    onSecondary = Color.White,
    background = Color(0xFFF5F5F5),     // Light grey
    onBackground = Color(0xFF333333),   // Dark grey
    surface = Color(0xFFFFFFFF),        // White
    onSurface = Color(0xFF333333),      // Dark grey
    error = Color(0xFFF44336),          // Red
    onError = Color.White,
    tertiary = Color(0xFF4CAF50)        // Green
)

@Composable
fun BitchatTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit
) {
    // App-level override from ThemePreferenceManager
    val themePref by ThemePreferenceManager.themeFlow.collectAsState(initial = ThemePreference.System)
    val shouldUseDark = when (darkTheme) {
        true -> true
        false -> false
        null -> when (themePref) {
            ThemePreference.Dark -> true
            ThemePreference.Light -> false
            ThemePreference.System -> isSystemInDarkTheme()
        }
    }

    val colorScheme = if (shouldUseDark) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.setSystemBarsAppearance(
                    if (!shouldUseDark) WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS else 0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                )
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = if (!shouldUseDark) {
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                } else 0
            }
            window.navigationBarColor = colorScheme.background.toArgb()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
