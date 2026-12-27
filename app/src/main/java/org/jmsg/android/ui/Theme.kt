package org.jmsg.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.jmsg.android.data.ThemeMode

private val JmsgDarkColors = darkColorScheme(
    primary = Color(0xFFB7C8FF),
    onPrimary = Color(0xFF142D60),
    primaryContainer = Color(0xFF253D70),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Color(0xFFC0C6DC),
    onSecondary = Color(0xFF292E41),
    secondaryContainer = Color(0xFF3F455A),
    onSecondaryContainer = Color(0xFFDCE1F9),
    background = Color.Black,
    onBackground = Color(0xFFE5E1E9),
    surface = Color.Black,
    onSurface = Color(0xFFE5E1E9),
    surfaceVariant = Color(0xFF1D1B20),
    onSurfaceVariant = Color(0xFFC8C5D0),
    outline = Color(0xFF48454F),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF690005),
    onError = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val JmsgLightColors = lightColorScheme(
    primary = Color(0xFF345A9C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE2FF),
    onPrimaryContainer = Color(0xFF102B5D),
    secondary = Color(0xFF545D73),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8DFFA),
    onSecondaryContainer = Color(0xFF171E30),
    background = Color(0xFFF8F7FC),
    onBackground = Color(0xFF1A1B20),
    surface = Color(0xFFF8F7FC),
    onSurface = Color(0xFF1A1B20),
    surfaceVariant = Color(0xFFE8E6EF),
    onSurfaceVariant = Color(0xFF45464F),
    outline = Color(0xFF777780),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onError = Color.White,
    onErrorContainer = Color(0xFF410002)
)

@Composable
fun JmsgTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val useDarkColors = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (useDarkColors) JmsgDarkColors else JmsgLightColors,
        content = content
    )
}
