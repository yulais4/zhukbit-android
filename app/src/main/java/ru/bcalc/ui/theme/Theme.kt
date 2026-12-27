package ru.bcalc.ui.theme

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

// Запасная палитра (Android < 12) — «биткоин-оранжевый» как seed
private val LightColors = lightColorScheme(
    primary = Color(0xFF8B5000),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCBE),
    onPrimaryContainer = Color(0xFF2C1600),
    secondary = Color(0xFF725A42),
    secondaryContainer = Color(0xFFFFDCBE),
    tertiary = Color(0xFF58633A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB870),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF693C00),
    onPrimaryContainer = Color(0xFFFFDCBE),
    secondary = Color(0xFFE1C1A4),
    secondaryContainer = Color(0xFF59422C),
    tertiary = Color(0xFFC0CC9A),
)

/** Тема оформления из настроек. */
enum class AppTheme { SYSTEM, LIGHT, DARK }

/** Стиль интерфейса из настроек: Material 3 (по умолчанию) или Fluent 2 (библиотека Microsoft Fluent UI). */
enum class UiStyle(val title: String) { MATERIAL("Material 3"), FLUENT("Fluent 2") }

/** Подпись в настройках: у стиля по умолчанию — пометка «по умолчанию». */
fun UiStyle.label(s: ru.bcalc.ui.Strings): String = if (this == UiStyle.MATERIAL) "$title · ${s.byDefault}" else title

/** Тёмная ли тема с учётом настройки: SYSTEM — как в системе. */
@Composable
fun AppTheme.isDark(): Boolean = when (this) {
    AppTheme.SYSTEM -> isSystemInDarkTheme()
    AppTheme.LIGHT -> false
    AppTheme.DARK -> true
}

@Composable
fun BCalcTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
