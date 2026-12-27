package ru.bcalc

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.bcalc.ui.ConverterScreen
import ru.bcalc.ui.ConverterViewModel
import ru.bcalc.ui.LocalStrings
import ru.bcalc.ui.Strings
import ru.bcalc.ui.SettingsScreen
import ru.bcalc.ui.theme.BCalcTheme
import ru.bcalc.ui.fluent.FluentConverterScreen
import ru.bcalc.ui.fluent.FluentSettingsScreen
import ru.bcalc.ui.fluent.ZbFluentTheme
import ru.bcalc.ui.theme.UiStyle
import ru.bcalc.ui.theme.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ConverterViewModel = viewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val dark = state.theme.isDark()

            // Значки строки состояния и панели навигации — под тему приложения, а не системы
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }

            var showSettings by rememberSaveable { mutableStateOf(false) }
            // Прокрутка настроек — снаружи растворения: после смены темы, стиля или языка экран остаётся на месте
            val settingsScroll = rememberScrollState()
            // Смена стиля, темы (светлая/тёмная) или языка — плавное растворение старого вида в новый.
            // Экраны и тема у каждого стиля свои, логика (ViewModel) общая
            val look = Look(state.style, dark, state.language.strings)
            Crossfade(targetState = look, animationSpec = tween(400), label = "look") { (style, isDark, strings) ->
                val screens: @Composable () -> Unit = {
                    CompositionLocalProvider(LocalStrings provides strings) {
                        // Переход между конвертером и настройками: сдвиг + растворение
                        AnimatedContent(
                            targetState = showSettings,
                            transitionSpec = {
                                val sign = if (targetState) 1 else -1
                                (slideInHorizontally(tween(300)) { sign * it / 4 } + fadeIn(tween(300))) togetherWith
                                    (slideOutHorizontally(tween(300)) { -sign * it / 4 } + fadeOut(tween(200)))
                            },
                            label = "settings",
                        ) { settings ->
                            when {
                                style == UiStyle.FLUENT && settings ->
                                    FluentSettingsScreen(vm, onBack = { showSettings = false }, scroll = settingsScroll)
                                style == UiStyle.FLUENT -> FluentConverterScreen(vm, onOpenSettings = { showSettings = true })
                                settings -> SettingsScreen(vm, onBack = { showSettings = false }, scroll = settingsScroll)
                                else -> ConverterScreen(vm, onOpenSettings = { showSettings = true })
                            }
                        }
                    }
                }
                if (style == UiStyle.FLUENT) ZbFluentTheme(isDark, screens) else BCalcTheme(darkTheme = isDark, content = screens)
            }
        }
    }

    /** Внешний вид: всё, что меняет оформление целиком. */
    private data class Look(val style: UiStyle, val dark: Boolean, val strings: Strings)

    private companion object {
        // Те же полупрозрачные подложки панели навигации, что у enableEdgeToEdge() по умолчанию
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
