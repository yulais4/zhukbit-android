package ru.bcalc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.bcalc.domain.Conversion
import ru.bcalc.domain.Converter
import ru.bcalc.domain.CurrencyPair
import ru.bcalc.domain.FeeMode
import ru.bcalc.domain.RateSource
import ru.bcalc.domain.Rates
import java.math.BigDecimal
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterScreen(vm: ConverterViewModel, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = LocalStrings.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ZhukBit") },
                actions = {
                    IconSwap(state.loading) { loading ->
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(horizontal = 12.dp).size(24.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            IconButton(onClick = vm::refresh) {
                                Icon(Icons.Default.Refresh, contentDescription = s.refreshRates)
                            }
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = s.settings)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                // Свой фон у прокручиваемого содержимого: длинный снимок экрана (scroll capture) захватывает
                // только его, без фона Scaffold, — иначе промежутки между карточками выходят чёрными
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Ошибка и курсы — в одном элементе списка: отступ под ошибкой появляется и исчезает вместе с ней
            Column {
                AnimatedMessage(state.error?.let { "${s.fetchError(state.source.title)}: $it" }) {
                    Column(Modifier.padding(bottom = 12.dp)) { ErrorCard(it, onRetry = vm::refresh, onDismiss = vm::dismissError) }
                }
                RatesCard(state.rates, state.source, state.refreshSeconds, state.direction.pair, vm::onPairSelect)
            }
            AmountCard(state, vm)
            FeeCard(state, vm)
            ResultCard(state.conversion, state.rates != null, state.source)
            Spacer(Modifier.padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(s.dismiss) }
                TextButton(onClick = onRetry) { Text(s.retry) }
            }
        }
    }
}

/** Курсы трёх пар. Нажатие на пару переключает конвертер на неё; выбранная подсвечена. */
@Composable
private fun RatesCard(
    rates: Rates?,
    source: RateSource,
    refreshSeconds: Int,
    selected: CurrencyPair,
    onSelect: (CurrencyPair) -> Unit,
) {
    val s = LocalStrings.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 16.dp, horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                s.ratesTitle(source.title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Text(
                s.pairHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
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
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RateRow(
    pair: CurrencyPair,
    price: BigDecimal?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(250),
        label = "pairBackground",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            pair.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
            fontWeight = if (selected) FontWeight.Bold else null,
            modifier = Modifier.width(80.dp),
        )
        // Новый курс «прокручивается»: рост — снизу вверх, снижение — сверху вниз
        Rolling(price, Modifier.weight(1f), rise = ::priceRise) { p ->
            Text(
                p?.let { "1 ${pair.base.code} = ${it.formatMoney(pair.quote)}" } ?: "—",
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else Color.Unspecified,
            )
        }
        CopyButton(price?.plain(pair.quote), LocalStrings.current.copyRate(pair.label))
    }
}

/**
 * Копирование числа в буфер обмена (общее для обоих стилей). Возвращает признак «только что скопировано»
 * (иконка на секунду меняется на галочку) и действие копирования.
 */
@Composable
internal fun rememberCopyState(): Pair<Boolean, (String) -> Unit> {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val s = LocalStrings.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1200)
            copied = false
        }
    }
    return copied to { value ->
        clipboard.setText(AnnotatedString(value))
        copied = true
        // Android 13+ сам показывает уведомление о копировании
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, s.copied(value), Toast.LENGTH_SHORT).show()
        }
    }
}

/** Кнопка копирования числа в буфер обмена; иконка на секунду меняется на галочку. */
@Composable
private fun CopyButton(value: String?, description: String) {
    val (copied, copy) = rememberCopyState()
    IconButton(
        enabled = value != null,
        onClick = { if (value != null) copy(value) },
    ) {
        IconSwap(copied) {
            Icon(
                if (it) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = description,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountCard(state: UiState, vm: ConverterViewModel) {
    val s = LocalStrings.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(s.conversion, style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Два направления выбранной пары: из котировки в актив и обратно
                val options = listOf(state.direction.pair.direction(true), state.direction.pair.direction(false))
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    options.forEachIndexed { index, dir ->
                        SegmentedButton(
                            selected = state.direction == dir,
                            onClick = { vm.onDirectionChange(dir) },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        ) { Text("${dir.from.code} → ${dir.to.code}") }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // Значок поворачивается вместе со сменой направления (и кнопкой, и переключателем)
                val turn by animateFloatAsState(if (state.direction.fromQuote) 0f else 180f, tween(MOTION_MS), label = "swap")
                FilledTonalIconButton(onClick = vm::swapDirection) {
                    Icon(Icons.Default.SwapVert, contentDescription = s.swap, modifier = Modifier.rotate(turn))
                }
            }
            OutlinedTextField(
                value = state.amountText,
                onValueChange = vm::onAmountChange,
                label = { Text(s.amount(state.direction.from.code)) },
                suffix = { Text(state.direction.from.symbol) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                // Смена направления или пары: поле с новой суммой и валютой въезжает снизу или сверху
                modifier = Modifier.fillMaxWidth().slideOnChange(state.direction, fromBelow = state.direction.fromQuote),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeeCard(state: UiState, vm: ConverterViewModel) {
    val arrow by animateFloatAsState(if (state.feeExpanded) 180f else 0f, tween(250), label = "feeArrow")
    val s = LocalStrings.current
    val step = state.feeStep
    val stepText = ConverterViewModel.formatFee(step)
    Card(Modifier.fillMaxWidth()) {
        // Заголовок — кнопка сворачивания; в свёрнутом виде рядом видно текущую комиссию
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (state.feeExpanded) s.collapse else s.expand, onClick = vm::toggleFeeExpanded)
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s.fee, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Rolling(FeeValue(state.feeHundredths, state.feeMode), rise = ::feeRise) {
                Text(
                    "${if (it.mode == FeeMode.ADD) "+" else "−"}${ConverterViewModel.formatFee(it.hundredths)} %",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = vm::toggleFeeExpanded) {
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = if (state.feeExpanded) s.collapseFee else s.expandFee,
                    modifier = Modifier.rotate(arrow),
                )
            }
        }
        AnimatedVisibility(visible = state.feeExpanded, enter = ExpandIn, exit = ShrinkOut) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { vm.stepFee(up = false) }) {
                        Icon(Icons.Default.Remove, contentDescription = s.feeDecrease(stepText))
                    }
                    OutlinedTextField(
                        value = state.feeText,
                        onValueChange = vm::onFeeTextChange,
                        suffix = { Text("%") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = { Text(s.feeHint(stepText)) },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .onFocusChanged { if (!it.isFocused) vm.normalizeFeeText() },
                    )
                    FilledTonalIconButton(onClick = { vm.stepFee(up = true) }) {
                        Icon(Icons.Default.Add, contentDescription = s.feeIncrease(stepText))
                    }
                }
                // Ползунок от 0 до границы из настроек (целые проценты, всегда кратны шагу), значение кратно шагу.
                // Если делений больше сотни (мелкий шаг или широкий диапазон), они слились бы в сплошную линию —
                // тогда ползунок без делений, но с привязкой к шагу.
                // Комиссия больше границы не обрезается: ползунок просто стоит в крайнем положении.
                val max = state.sliderMax
                val intervals = max / step
                Slider(
                    value = state.feeHundredths.coerceAtMost(max) / 100f,
                    onValueChange = { vm.setFee(((it * 100 / step).roundToInt() * step).coerceAtMost(max)) },
                    valueRange = 0f..max / 100f,
                    steps = if (max % step == 0 && intervals in 2..100) intervals - 1 else 0,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = listOf(FeeMode.ADD to s.feeAdd, FeeMode.SUBTRACT to s.feeSubtract)
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = state.feeMode == mode,
                            onClick = { vm.onFeeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                        ) { Text(label) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(conversion: Conversion?, hasRates: Boolean, source: RateSource) {
    val s = LocalStrings.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.result, style = MaterialTheme.typography.titleMedium)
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
                    Text(
                        if (hasRates) s.enterAmount else s.waitingRates(source.title),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ResultValues(c)
                }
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
                Column(
                    Modifier.padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ResultRow(
                        s.withoutFee,
                        conversion.withoutFee.formatMoney(to),
                        conversion.withoutFee.plain(to),
                    )
                    ResultRow(
                        "${s.fee} $sign$pct %",
                        "${conversion.fee.formatMoney(to)}\n≈ ${conversion.feeInSource.formatMoney(from)}",
                        conversion.fee.plain(to),
                    )
                    HorizontalDivider()
                }
            }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Rolling(if (conversion.hasFee) s.withFee else s.total, Modifier.weight(1f)) {
                        Text(it, style = MaterialTheme.typography.titleSmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            conversion.withFee.formatMoney(to),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        // Итог и в исходной валюте: BTC → ещё и в ₽, ₽ → ещё и в BTC.
                        // При комиссии 0 % это просто введённая сумма — не показываем.
                        AnimatedVisibility(visible = conversion.hasFee, enter = ExpandIn, exit = ShrinkOut) {
                            Text(
                                "≈ ${conversion.withFeeInSource.formatMoney(from)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    CopyButton(conversion.withFee.plain(to), s.copyTotal)
                }
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String, copyValue: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
        )
        CopyButton(copyValue, LocalStrings.current.copyLabel(label))
    }
}
