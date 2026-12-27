package ru.bcalc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.bcalc.domain.Converter
import ru.bcalc.domain.RateSource
import ru.bcalc.ui.theme.AppTheme
import ru.bcalc.ui.theme.UiStyle
import ru.bcalc.ui.theme.label

/** Настройки: язык, тема и источник курса. Изменения применяются сразу и сохраняются. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: ConverterViewModel, onBack: () -> Unit, scroll: ScrollState = rememberScrollState()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.settings) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                // Свой фон у прокручиваемого содержимого: длинный снимок экрана (scroll capture) захватывает
                // только его, без фона Scaffold, — иначе промежутки между карточками выходят чёрными (как на экране конвертера)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup(s.language, null, Icons.Default.Language) {
                AppLanguage.entries.forEach { language ->
                    ChoiceRow(language.label(s), null, state.language == language) { vm.setLanguage(language) }
                }
            }
            SettingsGroup(s.theme, null, Icons.Default.Palette) {
                listOf(
                    AppTheme.SYSTEM to s.themeSystem,
                    AppTheme.LIGHT to s.themeLight,
                    AppTheme.DARK to s.themeDark,
                ).forEach { (theme, label) ->
                    ChoiceRow(label, null, state.theme == theme) { vm.setTheme(theme) }
                }
            }
            SettingsGroup(s.uiStyle, s.uiStyleHint, Icons.Default.Style) {
                UiStyle.entries.forEach { style ->
                    ChoiceRow(style.label(s), null, state.style == style) { vm.setStyle(style) }
                }
            }
            SettingsGroup(s.refreshInterval, s.refreshIntervalHint, Icons.Default.Schedule) {
                ChipChoices(
                    options = ConverterViewModel.REFRESH_INTERVALS,
                    selected = state.refreshSeconds,
                    label = s.interval,
                    onSelect = vm::setRefreshInterval,
                )
            }
            SettingsGroup(s.feeStep, s.feeStepHint, Icons.Default.Percent) {
                ChipChoices(
                    options = Converter.FEE_STEPS,
                    selected = state.feeStep,
                    label = { "${ConverterViewModel.formatFee(it)} %" },
                    onSelect = vm::setFeeStep,
                )
            }
            SettingsGroup(s.sliderMax, s.sliderMaxHint, Icons.Default.LinearScale) {
                SliderMaxField(state.sliderMax, vm::setSliderMax)
            }
            SettingsGroup(s.rateSource, s.rateSourceHint, Icons.Default.CurrencyExchange) {
                RateSource.entries.forEach { source ->
                    val title = if (source == RateSource.COINBASE) "${source.title} · ${s.byDefault}" else source.title
                    ChoiceRow(title, s.sourceNote(source), state.source == source) { vm.setSource(source) }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    hint: String?,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
            Row(
                Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
            }
            if (hint != null) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp, end = 8.dp, bottom = 4.dp),
                )
            }
            Column(Modifier.selectableGroup()) { content() }
        }
    }
}

/** Короткие варианты (интервал, шаг) — чипы в несколько строк, выбранный отмечен галочкой. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipChoices(
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    FlowRow(
        Modifier.padding(start = 40.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                leadingIcon = if (isSelected) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else {
                    null
                },
            )
        }
    }
}

/** Строка выбора одного варианта: вся строка нажимается, слева радиокнопка. */
/**
 * Ручной ввод верхней границы ползунка — целое число процентов. Значение применяется по «Готово» на клавиатуре
 * или при уходе из поля; 0 становится 1 %, пустое поле — откатывается.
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

    OutlinedTextField(
        value = text,
        // Только цифры; восьми хватает с запасом (технический предел — 10 000 000 %)
        onValueChange = { t -> text = t.filter { it.isDigit() }.take(8) },
        suffix = { Text("%") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        supportingText = { Text(s.sliderMaxRange) },
        modifier = Modifier
            .padding(start = 40.dp, end = 8.dp)
            .width(140.dp)
            .onFocusChanged {
                // Первый вызов приходит без фокуса при показе экрана — применяем только при уходе из поля
                if (focused && !it.isFocused) commit()
                focused = it.isFocused
            },
    )
}

@Composable
private fun ChoiceRow(title: String, description: String?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
