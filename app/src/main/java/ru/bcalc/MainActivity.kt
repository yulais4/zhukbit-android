package ru.bcalc

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import ru.bcalc.ui.SettingsScreen
import ru.bcalc.ui.theme.BCalcTheme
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
            BCalcTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalStrings provides state.language.strings) {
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
                        if (settings) {
                            SettingsScreen(vm, onBack = { showSettings = false })
                        } else {
                            ConverterScreen(vm, onOpenSettings = { showSettings = true })
                        }
                    }
                }
            }
        }
    }

    private companion object {
        // Те же полупрозрачные подложки панели навигации, что у enableEdgeToEdge() по умолчанию
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
