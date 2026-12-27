package ru.bcalc.ui.fluent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.theme.token.FluentIcon
import com.microsoft.fluentui.theme.token.Icon
import com.microsoft.fluentui.tokenized.controls.RadioButton
import com.microsoft.fluentui.tokenized.segmentedcontrols.PillButton
import com.microsoft.fluentui.tokenized.segmentedcontrols.PillMetaData
import ru.bcalc.domain.Converter
import ru.bcalc.domain.RateSource
import ru.bcalc.ui.AppLanguage
import ru.bcalc.ui.ConverterViewModel
import ru.bcalc.ui.LocalStrings
import ru.bcalc.ui.theme.AppTheme
import ru.bcalc.ui.theme.UiStyle
import ru.bcalc.ui.theme.label

/** Настройки в стиле Fluent 2 — те же пункты, что у Material-версии; изменения применяются сразу. */
@Composable
fun FluentSettingsScreen(vm: ConverterViewModel, onBack: () -> Unit, scroll: ScrollState = rememberScrollState()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().background(Fl.canvas)) {
        FlTopBar(
            title = s.settings,
            navigationIcon = FluentIcon(FluentIcons.Back, contentDescription = s.back, flipOnRtl = true, onClick = onBack),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scroll)
                .background(Fl.canvas)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup(s.language, null, FluentIcons.Language) {
                AppLanguage.entries.forEach { language ->
                    ChoiceRow(language.label(s), null, state.language == language) { vm.setLanguage(language) }
                }
            }
            SettingsGroup(s.theme, null, FluentIcons.DarkTheme) {
                listOf(
                    AppTheme.SYSTEM to s.themeSystem,
                    AppTheme.LIGHT to s.themeLight,
                    AppTheme.DARK to s.themeDark,
                ).forEach { (theme, label) ->
                    ChoiceRow(label, null, state.theme == theme) { vm.setTheme(theme) }
                }
            }
            SettingsGroup(s.uiStyle, s.uiStyleHint, FluentIcons.Style) {
                UiStyle.entries.forEach { style ->
                    ChoiceRow(style.label(s), null, state.style == style) { vm.setStyle(style) }
                }
            }
            SettingsGroup(s.refreshInterval, s.refreshIntervalHint, FluentIcons.Clock) {
                PillChoices(ConverterViewModel.REFRESH_INTERVALS, state.refreshSeconds, s.interval, vm::setRefreshInterval)
            }
            SettingsGroup(s.feeStep, s.feeStepHint, FluentIcons.Percent) {
                PillChoices(Converter.FEE_STEPS, state.feeStep, { "${ConverterViewModel.formatFee(it)} %" }, vm::setFeeStep)
            }
            SettingsGroup(s.sliderMax, s.sliderMaxHint, FluentIcons.Options) {
                SliderMaxField(state.sliderMax, vm::setSliderMax)
            }
            SettingsGroup(s.rateSource, s.rateSourceHint, FluentIcons.Currency) {
                RateSource.entries.forEach { source ->
                    val title = if (source == RateSource.COINBASE) "${source.title} · ${s.byDefault}" else source.title
                    ChoiceRow(title, s.sourceNote(source), state.source == source) { vm.setSource(source) }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, hint: String?, icon: ImageVector, content: @Composable () -> Unit) {
    FlCard(padding = PaddingValues(vertical = 12.dp, horizontal = 8.dp), spacing = 0.dp) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Fl.brand)
            FlText(title, TypographyTokens.Body1Strong, Modifier.padding(start = 12.dp))
        }
        if (hint != null) {
            FlText(hint, TypographyTokens.Caption1, Modifier.padding(start = 40.dp, end = 8.dp, bottom = 6.dp), color = Fl.fg2)
        }
        Column(Modifier.selectableGroup()) { content() }
    }
}

/** Строка выбора одного варианта: нажимается вся строка, слева радиокнопка Fluent UI. */
@Composable
private fun ChoiceRow(title: String, description: String?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(6.dp))
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Сама радиокнопка — только картинка: выбор и озвучивание делает строка
        RadioButton(
            onClick = onSelect,
            selected = selected,
            modifier = Modifier.padding(horizontal = 8.dp).clearAndSetSemantics { },
        )
        Column(Modifier.padding(start = 4.dp)) {
            FlText(title, TypographyTokens.Body1)
            if (description != null) FlText(description, TypographyTokens.Caption1, color = Fl.fg2)
        }
    }
}

/** Короткие варианты (интервал, шаг) — «пилюли» Fluent UI в несколько строк, выбранная — цвета бренда. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PillChoices(options: List<Int>, selected: Int, label: (Int) -> String, onSelect: (Int) -> Unit) {
    FlowRow(
        Modifier.padding(start = 40.dp, end = 8.dp, top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            PillButton(PillMetaData(text = label(option), onClick = { onSelect(option) }, selected = option == selected))
        }
    }
}

/**
 * Верхняя граница ползунка — целое число процентов, как в Material-версии: применяется по «Готово» или при уходе
 * из поля; 0 становится 1 %, пустое поле откатывается.
 */
@Composable
private fun SliderMaxField(current: Int, onCommit: (Int) -> Unit) {
    val s = LocalStrings.current
    val focusManager = LocalFocusManager.current
    var text by remember(current) { mutableStateOf(Converter.limitText(current)) }
    var focused by remember { mutableStateOf(false) }

    fun commit() {
        val parsed = Converter.parseAmount(text)
        if (parsed == null) {
            text = Converter.limitText(current)
            return
        }
        val value = Converter.clampSliderMax(Converter.percentToHundredths(parsed))
        text = Converter.limitText(value)
        onCommit(value)
    }

    FlTextField(
        value = text,
        onValueChange = { t -> text = t.filter { it.isDigit() }.take(8) },
        suffix = "%",
        assistiveText = s.sliderMaxRange,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier
            .padding(start = 40.dp, end = 8.dp)
            .width(160.dp)
            .onFocusChanged {
                if (focused && !it.hasFocus) commit()
                focused = it.hasFocus
            },
    )
}
