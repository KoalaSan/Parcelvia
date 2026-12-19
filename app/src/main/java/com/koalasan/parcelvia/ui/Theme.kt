package com.koalasan.parcelvia.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.datastore.ContrastMode
import com.koalasan.parcelvia.core.datastore.Settings
import com.koalasan.parcelvia.core.datastore.ThemeMode

val SeedColors = listOf(0xFF0E6B5C, 0xFFB3541E, 0xFF3E5C9A, 0xFF7A4E9E, 0xFFA63D63, 0xFF4E7A3A, 0xFF8A6D1F, 0xFF336B87)
    .map { it.toInt() }

/** Estilos de un toque con identidad propia de Parcelvia (0.2.0). */
data class ParcelviaStyle(val id: String, val nameRes: Int, val seed: Int, val tertiary: Int)

val ParcelviaStyles = listOf(
    ParcelviaStyle("koala", R.string.style_koala, 0xFF0E6B5C.toInt(), 0xFFF2A65A.toInt()),
    ParcelviaStyle("valencia", R.string.style_valencia, 0xFFB3541E.toInt(), 0xFF0E6B5C.toInt()),
    ParcelviaStyle("mediterraneo", R.string.style_mediterraneo, 0xFF1D6F8E.toInt(), 0xFFF2A65A.toInt()),
    ParcelviaStyle("grafito", R.string.style_grafito, 0xFF455A64.toInt(), 0xFF90A4AE.toInt()),
    ParcelviaStyle("bosque", R.string.style_bosque, 0xFF2E6B34.toInt(), 0xFFA8C256.toInt()),
    ParcelviaStyle("atardecer", R.string.style_atardecer, 0xFFC2517A.toInt(), 0xFFF2994A.toInt()),
)

@Composable
fun ParcelviaTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val context = LocalContext.current
    val seed = Color(settings.seedColor)
    val style = ParcelviaStyles.firstOrNull { it.id == settings.styleName }
    val tertiary = style?.let { Color(it.tertiary) } ?: Color(0xFFF2A65A)
    var scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = seed, secondary = seed, tertiary = tertiary)
        else -> lightColorScheme(primary = seed, secondary = seed, tertiary = tertiary,
            background = Color(0xFFFFF8F1), surface = Color(0xFFFFF8F1))
    }
    if (settings.theme == ThemeMode.AMOLED) {
        scheme = scheme.copy(background = Color.Black, surface = Color.Black,
            surfaceVariant = Color(0xFF141414), surfaceContainer = Color(0xFF0A0A0A))
    }
    if (settings.contrast == ContrastMode.HIGH) {
        scheme = scheme.copy(
            onSurface = if (dark) Color.White else Color.Black,
            onSurfaceVariant = if (dark) Color(0xFFE8E8E8) else Color(0xFF222222),
            onBackground = if (dark) Color.White else Color.Black,
            outline = if (dark) Color(0xFFCCCCCC) else Color(0xFF444444),
            outlineVariant = if (dark) Color(0xFF888888) else Color(0xFF777777),
        )
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * settings.textScale)
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}
