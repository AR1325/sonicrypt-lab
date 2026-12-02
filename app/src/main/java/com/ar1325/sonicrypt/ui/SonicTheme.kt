package com.ar1325.sonicrypt.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkFallback = darkColorScheme(
    primary = Color(0xFF9BE7FF),
    onPrimary = Color(0xFF003543),
    secondary = Color(0xFFC7B8FF),
    tertiary = Color(0xFF86E7C1),
    background = Color(0xFF0D1118),
    surface = Color(0xFF131A24),
    surfaceVariant = Color(0xFF202A38),
    outline = Color(0xFF647486)
)

private val LightFallback = lightColorScheme(
    primary = Color(0xFF006781),
    secondary = Color(0xFF5C4C91),
    tertiary = Color(0xFF006B53),
    background = Color(0xFFF5F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8EDF4)
)

@Composable
fun SoniCryptTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        dark -> DarkFallback
        else -> LightFallback
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
