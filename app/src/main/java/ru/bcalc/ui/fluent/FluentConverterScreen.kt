package ru.bcalc.ui.fluent

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.theme.token.controlTokens.ButtonStyle
import com.microsoft.fluentui.tokenized.controls.Button
import com.microsoft.fluentui.tokenized.divider.Divider
import com.microsoft.fluentui.tokenized.progress.CircularProgressIndicator
import ru.bcalc.domain.Conversion
import ru.bcalc.domain.Converter
import ru.bcalc.domain.CurrencyPair
import ru.bcalc.domain.FeeMode
import ru.bcalc.domain.RateSource
import ru.bcalc.domain.Rates
import ru.bcalc.ui.AnimatedMessage
import ru.bcalc.ui.ConverterViewModel
import ru.bcalc.ui.ExpandIn
import ru.bcalc.ui.FeeValue
import ru.bcalc.ui.IconSwap
import ru.bcalc.ui.MOTION_MS
import ru.bcalc.ui.Rolling
import ru.bcalc.ui.ShrinkOut
import ru.bcalc.ui.feeRise
import ru.bcalc.ui.priceRise
import ru.bcalc.ui.slideOnChange
import ru.bcalc.ui.slideVertically
import ru.bcalc.ui.transitionKey
import ru.bcalc.ui.LocalStrings
import ru.bcalc.ui.UiState
import ru.bcalc.ui.formatMoney
import ru.bcalc.ui.formatTime
import ru.bcalc.ui.plain
import ru.bcalc.ui.rememberCopyState
import java.math.BigDecimal
import kotlin.math.roundToInt

/** Экран конвертера в стиле Fluent 2 — те же блоки и та же логика, что у Material-версии. */
@Composable
fun FluentConverterScreen(vm: ConverterViewModel, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = LocalStrings.current

    Column(Modifier.fillMaxSize().background(Fl.canvas)) {
        FlTopBar(
            title = "ZhukBit",
            actions = {
                IconSwap(state.loading) { loading ->
                    if (loading) {
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else {
                        FlIconButton(FluentIcons.Refresh, s.refreshRates, vm::refresh, tint = Fl.fg1)
                    }
                }
                FlIconButton(FluentIcons.Settings, s.settings, onOpenSettings, tint = Fl.fg1)
                Spacer(Modifier.width(8.dp))
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                // Свой фон у прокручиваемого содержимого — для длинного снимка экрана (как в Material-версии)
                .background(Fl.canvas)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Ошибка и курсы — в одном элементе списка: отступ под ошибкой появляется и исчезает вместе с ней
            Column {
                AnimatedMessage(state.error?.let { "${s.fetchError(state.source.title)}: $it" }) {
                    Column(Modifier.padding(bottom = 12.dp)) { ErrorBanner(it, onRetry = vm::refresh, onDismiss = vm::dismissError) }
                }
                RatesCard(state.rates, state.source, state.refreshSeconds, state.direction.pair, vm::onPairSelect)
            }
            AmountCard(state, vm)
            FeeCard(state, vm)
            ResultCard(state.conversion, state.rates != null, state.source)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Fl.dangerBackground)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            com.microsoft.fluentui.theme.token.Icon(
                FluentIcons.Error,
                contentDescription = null,
                modifier = Modifier.padding(top = 2.dp, end = 12.dp).size(20.dp),
                tint = Fl.dangerForeground,
            )
            FlText(message, TypographyTokens.Body2, Modifier.weight(1f).padding(end = 8.dp), color = Fl.fg1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = onDismiss, style = ButtonStyle.TextButton, text = s.dismiss)
            Button(onClick = onRetry, style = ButtonStyle.TextButton, text = s.retry)
        }
    }
}

/** Курсы трёх пар; нажатие на пару переключает конвертер. Выбранная — с подсветкой и полоской цвета бренда. */
@Composable
private fun RatesCard(
    rates: Rates?,
    source: RateSource,
    refreshSeconds: Int,
    selected: CurrencyPair,
    onSelect: (CurrencyPair) -> Unit,
) {
    val s = LocalStrings.current
    FlCard(padding = PaddingValues(vertical = 16.dp, horizontal = 8.dp), spacing = 2.dp) {
        FlText(s.ratesTitle(source.title), TypographyTokens.Body1Strong, Modifier.padding(horizontal = 8.dp))
        FlText(
            s.pairHint,
            TypographyTokens.Caption1,
            Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
            color = Fl.fg2,
        )
        CurrencyPair.entries.forEach { pair ->
            RateRow(
                pair = pair,
                price = rates?.let(pair::price),
                selected = pair == selected,
                onClick = { onSelect(pair) },
            )
        }
        Rolling(
            rates?.let {
                val refresh = if (refreshSeconds > 0) s.autoRefresh(s.interval(refreshSeconds)) else s.manualRefresh
                "${s.updated(formatTime(it.fetchedAtMillis))} · $refresh"
            } ?: s.loadingRates,
            Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
        ) {
            FlText(it, TypographyTokens.Caption1, color = Fl.fg2)
        }
    }
}

@Composable
private fun RateRow(pair: CurrencyPair, price: BigDecimal?, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(if (selected) Fl.selected else Color.Transparent, tween(250), label = "pairBg")
    val indicator by animateFloatAsState(if (selected) 1f else 0f, tween(250), label = "pairIndicator")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Полоска выбора, как у списков и навигации Windows 11
        Box(
            Modifier
                .padding(start = 2.dp, end = 6.dp)
                .width(3.dp)
                .height((16 * indicator).dp)
                .alpha(indicator)
                .clip(RoundedCornerShape(2.dp))
                .background(Fl.brandBackground),
        )
        FlText(
            pair.label,
            if (selected) TypographyTokens.Body2Strong else TypographyTokens.Body2,
            Modifier.width(76.dp),
            color = if (selected) Fl.fg1 else Fl.brand,
        )
        // Новый курс «прокручивается»: рост — снизу вверх, снижение — сверху вниз
        Rolling(price, Modifier.weight(1f), rise = ::priceRise) { p ->
            FlText(p?.let { "1 ${pair.base.code} = ${it.formatMoney(pair.quote)}" } ?: "—", TypographyTokens.Body1)
        }
        FlCopyButton(price?.plain(pair.quote), LocalStrings.current.copyRate(pair.label))
    }
}

/** Копирование в буфер обмена; значок на секунду меняется на галочку. */
@Composable
private fun FlCopyButton(value: String?, description: String) {
    val (copied, copy) = rememberCopyState()
    FlIconButton(
        if (copied) FluentIcons.Check else FluentIcons.Copy,
        description,
        onClick = { if (value != null) copy(value) },
        enabled = value != null,
        tint = if (copied) Fl.brand else Fl.fg2,
    )
}

@Composable
private fun AmountCard(state: UiState, vm: ConverterViewModel) {
    val s = LocalStrings.current
    FlCard {
        FlText(s.conversion, TypographyTokens.Body1Strong)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Два направления выбранной пары: из котировки в актив и обратно
            val options = listOf(state.direction.pair.direction(true), state.direction.pair.direction(false))
            Box(Modifier.weight(1f)) {
                FlSegmented(
                    options = options.map { "${it.from.code} → ${it.to.code}" },
                    selectedIndex = options.indexOf(state.direction),
                    onSelect = { vm.onDirectionChange(options[it]) },
                )
            }
            // Значок поворачивается вместе со сменой направления (и кнопкой, и переключателем)
            val turn by animateFloatAsState(if (state.direction.fromQuote) 0f else 180f, tween(MOTION_MS), label = "swap")
            Button(
                onClick = vm::swapDirection,
                style = ButtonStyle.OutlinedButton,
                icon = remember(turn) { FluentIcons.rotated(FluentIcons.Swap, turn) },
                contentDescription = s.swap,
            )
        }
        FlTextField(
            value = state.amountText,
            onValueChange = vm::onAmountChange,
            label = s.amount(state.direction.from.code),
            suffix = state.direction.from.symbol,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            // Смена направления или пары: поле с новой суммой и валютой въезжает снизу или сверху
            modifier = Modifier.fillMaxWidth().slideOnChange(state.direction, fromBelow = state.direction.fromQuote),
        )
    }
}

@Composable
private fun FeeCard(state: UiState, vm: ConverterViewModel) {
    val s = LocalStrings.current
    val step = state.feeStep
    val stepText = ConverterViewModel.formatFee(step)
    FlCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
        // Заголовок — кнопка сворачивания; в свёрнутом виде рядом видно текущую комиссию
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (state.feeExpanded) s.collapseFee else s.expandFee, onClick = vm::toggleFeeExpanded)
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlText(s.fee, TypographyTokens.Body1Strong, Modifier.weight(1f))
            Rolling(FeeValue(state.feeHundredths, state.feeMode), rise = ::feeRise) {
                FlText(
                    "${if (it.mode == FeeMode.ADD) "+" else "−"}${ConverterViewModel.formatFee(it.hundredths)} %",
                    TypographyTokens.Body2Strong,
                    color = Fl.brand,
                )
            }
            FlChevron(state.feeExpanded)
        }
        AnimatedVisibility(visible = state.feeExpanded, enter = ExpandIn, exit = ShrinkOut) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { vm.stepFee(up = false) },
                        style = ButtonStyle.OutlinedButton,
                        icon = FluentIcons.Subtract,
                        contentDescription = s.feeDecrease(stepText),
                    )
                    FlTextField(
                        value = state.feeText,
                        onValueChange = vm::onFeeTextChange,
                        suffix = "%",
                        assistiveText = s.feeHint(stepText),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .onFocusChanged { if (!it.hasFocus) vm.normalizeFeeText() },
                    )
                    Button(
                        onClick = { vm.stepFee(up = true) },
                        style = ButtonStyle.OutlinedButton,
                        icon = FluentIcons.Add,
                        contentDescription = s.feeIncrease(stepText),
                    )
                }
                // Как в Material-версии: от 0 до границы из настроек, значение кратно шагу; комиссия больше границы
                // не обрезается — бегунок просто стоит в крайнем положении
                val max = state.sliderMax
                val intervals = max / step
                FlSlider(
                    value = state.feeHundredths.coerceAtMost(max) / 100f,
                    onValueChange = { vm.setFee(((it * 100 / step).roundToInt() * step).coerceAtMost(max)) },
                    valueRange = 0f..max / 100f,
                    steps = if (max % step == 0 && intervals in 2..100) intervals - 1 else 0,
                )
                val modes = listOf(FeeMode.ADD to s.feeAdd, FeeMode.SUBTRACT to s.feeSubtract)
                FlSegmented(
                    options = modes.map { it.second },
                    selectedIndex = modes.indexOfFirst { it.first == state.feeMode },
                    onSelect = { vm.onFeeModeChange(modes[it].first) },
                )
            }
        }
    }
}

@Composable
private fun ResultCard(conversion: Conversion?, hasRates: Boolean, source: RateSource) {
    val s = LocalStrings.current
    FlCard(spacing = 10.dp) {
        FlText(s.result, TypographyTokens.Body1Strong)
        // Другое направление или знак комиссии — результат сменяется сдвигом (как и поле суммы);
        // ввод суммы обновляет числа на месте
        AnimatedContent(
            targetState = conversion,
            contentKey = { it.transitionKey() },
            transitionSpec = {
                val up = if (initialState == null || targetState == null) null else targetState?.direction?.fromQuote
                slideVertically(up) using SizeTransform(clip = false)
            },
            label = "result",
        ) { c ->
            if (c == null) {
                FlText(if (hasRates) s.enterAmount else s.waitingRates(source.title), TypographyTokens.Body2, color = Fl.fg2)
            } else {
                ResultValues(c)
            }
        }
    }
}

@Composable
private fun ResultValues(conversion: Conversion) {
    val s = LocalStrings.current
    val to = conversion.direction.to
    val from = conversion.direction.from
    val sign = if (conversion.feeMode == FeeMode.ADD) "+" else "−"
    val pct = Converter.percentText(conversion.feePercent)

    SelectionContainer {
        Column {
            // При комиссии 0 % строки о ней не нужны — остаётся только итог
            AnimatedVisibility(visible = conversion.hasFee, enter = ExpandIn, exit = ShrinkOut) {
                Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResultRow(s.withoutFee, conversion.withoutFee.formatMoney(to), conversion.withoutFee.plain(to))
                    ResultRow(
                        "${s.fee} $sign$pct %",
                        "${conversion.fee.formatMoney(to)}\n≈ ${conversion.feeInSource.formatMoney(from)}",
                        conversion.fee.plain(to),
                    )
                    Divider()
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Fl.brandTint)
                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Rolling(if (conversion.hasFee) s.withFee else s.total, Modifier.weight(1f)) {
                    FlText(it, TypographyTokens.Body2Strong, color = Fl.onBrandTint)
                }
                Column(horizontalAlignment = Alignment.End) {
                    FlText(conversion.withFee.formatMoney(to), TypographyTokens.Title2, color = Fl.fg1)
                    // Итог и в исходной валюте; при комиссии 0 % это просто введённая сумма — не показываем
                    AnimatedVisibility(visible = conversion.hasFee, enter = ExpandIn, exit = ShrinkOut) {
                        FlText("≈ ${conversion.withFeeInSource.formatMoney(from)}", TypographyTokens.Caption1, color = Fl.fg2)
                    }
                }
                FlCopyButton(conversion.withFee.plain(to), s.copyTotal)
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String, copyValue: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FlText(label, TypographyTokens.Body2, Modifier.weight(1f), color = Fl.fg2)
        FlText(value, TypographyTokens.Body1, style = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.End))
        FlCopyButton(copyValue, LocalStrings.current.copyLabel(label))
    }
}
