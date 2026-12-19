package com.koalasan.parcelvia.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.koalasan.parcelvia.core.datastore.Settings
import com.koalasan.parcelvia.core.datastore.ThemeMode

val SeedColors = listOf(0xFF0E6B5C, 0xFFB3541E, 0xFF3E5C9A, 0xFF7A4E9E, 0xFFA63D63, 0xFF4E7A3A, 0xFF8A6D1F, 0xFF336B87)
    .map { it.toInt() }

@Composable
fun ParcelviaTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val context = LocalContext.current
    val seed = Color(settings.seedColor)
    var scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = seed, secondary = seed, tertiary = Color(0xFFF2A65A))
        else -> lightColorScheme(primary = seed, secondary = seed, tertiary = Color(0xFFB3541E),
            background = Color(0xFFFFF8F1), surface = Color(0xFFFFF8F1))
    }
    if (settings.theme == ThemeMode.AMOLED) {
        scheme = scheme.copy(background = Color.Black, surface = Color.Black,
            surfaceVariant = Color(0xFF141414), surfaceContainer = Color(0xFF0A0A0A))
    }
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}
