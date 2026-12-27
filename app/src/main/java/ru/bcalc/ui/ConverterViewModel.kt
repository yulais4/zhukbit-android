package ru.bcalc.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.bcalc.data.RatesApi
import ru.bcalc.domain.Conversion
import ru.bcalc.domain.Converter
import ru.bcalc.domain.CurrencyPair
import ru.bcalc.domain.Direction
import ru.bcalc.domain.FeeMode
import ru.bcalc.domain.RateSource
import ru.bcalc.domain.Rates
import ru.bcalc.ui.theme.AppTheme
import ru.bcalc.ui.theme.UiStyle

data class UiState(
    val amountText: String = "",
    val direction: Direction = Direction.RUB_TO_BTC,
    /** Комиссия в сотых долях процента: 150 = 1.5 %. */
    val feeHundredths: Int = 0,
    /** Шаг кнопок ± и ползунка, в сотых долях процента (настройка). */
    val feeStep: Int = Converter.DEFAULT_FEE_STEP,
    /** Верхняя граница ползунка комиссии, в сотых долях процента; нижняя — 0 (настройка). */
    val sliderMax: Int = Converter.DEFAULT_SLIDER_MAX,
    /** Интервал автообновления в секундах; 0 — только вручную (настройка). */
    val refreshSeconds: Int = ConverterViewModel.DEFAULT_REFRESH_SECONDS,
    /** Текст в поле комиссии (может временно отличаться от feeHundredths, пока пользователь печатает). */
    val feeText: String = "0.0",
    val feeMode: FeeMode = FeeMode.ADD,
    /** Блок комиссии развёрнут (свёрнутый блок комиссию не отключает). */
    val feeExpanded: Boolean = true,
    val language: AppLanguage = AppLanguage.RU,
    val theme: AppTheme = AppTheme.SYSTEM,
    val style: UiStyle = UiStyle.MATERIAL,
    val source: RateSource = RateSource.COINBASE,
    val rates: Rates? = null,
    val loading: Boolean = false,
    /** Причина последней ошибки загрузки (текст сообщения собирает экран на выбранном языке). */
    val error: String? = null,
) {
    val conversion: Conversion?
        get() {
            val r = rates ?: return null
            val amount = Converter.parseAmount(amountText) ?: return null
            return Converter.convert(amount, direction, feeHundredths, feeMode, r)
        }
}

class ConverterViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("bcalc", Context.MODE_PRIVATE)
    private val refreshLock = Mutex()

    private val _state = MutableStateFlow(loadSettings())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var autoRefreshJob: Job? = null

    init {
        restartAutoRefresh(refreshFirst = true)
    }

    /** Цикл автообновления с текущим интервалом; при смене интервала перезапускается. */
    private fun restartAutoRefresh(refreshFirst: Boolean) {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            if (refreshFirst) refreshRates()
            while (isActive) {
                val seconds = _state.value.refreshSeconds
                if (seconds <= 0) break // только вручную
                delay(seconds * 1000L)
                refreshRates()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { refreshRates() }
    }

    fun onAmountChange(text: String) {
        // Разрешаем только цифры, пробелы и один десятичный разделитель
        val filtered = text.filter { it.isDigit() || it == ',' || it == '.' || it == ' ' }
        if (filtered.count { it == ',' || it == '.' } > 1) return
        _state.update { it.copy(amountText = filtered) }
    }

    fun onDirectionChange(direction: Direction) {
        if (direction == _state.value.direction) return
        _state.update { s ->
            // Как на Coinbase: при смене направления подставляем полученную сумму
            val carried = s.conversion?.withoutFee?.stripTrailingZeros()?.toPlainString()
            s.copy(direction = direction, amountText = carried ?: s.amountText)
        }
        saveSettings()
    }

    fun swapDirection() = onDirectionChange(_state.value.direction.reversed())

    /**
     * Нажатие на пару в блоке курсов: конвертер переключается на неё.
     * Ориентация сохраняется (RUB → BTC при выборе USD/BTC станет USD → BTC), а введённая сумма
     * пересчитывается в новую исходную валюту — на экране остаются «те же деньги».
     */
    fun onPairSelect(pair: CurrencyPair) {
        val s = _state.value
        if (pair == s.direction.pair) return
        val direction = pair.direction(s.direction.fromQuote)
        val amount = Converter.parseAmount(s.amountText)
        val rates = s.rates
        val amountText = if (amount != null && rates != null && direction.from != s.direction.from) {
            Converter.exchange(amount, s.direction.from, direction.from, rates)
                .stripTrailingZeros().toPlainString()
        } else {
            s.amountText
        }
        _state.update { it.copy(direction = direction, amountText = amountText) }
        saveSettings()
    }

    fun toggleFeeExpanded() {
        _state.update { it.copy(feeExpanded = !it.feeExpanded) }
        saveSettings()
    }

    fun onFeeTextChange(text: String) {
        val filtered = text.filter { it.isDigit() || it == ',' || it == '.' }
        if (filtered.count { it == ',' || it == '.' } > 1) return
        val parsed = Converter.parseAmount(filtered)
        _state.update { s ->
            s.copy(
                feeText = filtered,
                feeHundredths = parsed?.let(Converter::percentToHundredths) ?: 0,
            )
        }
        saveSettings()
    }

    /** Нормализует текст комиссии к точности 0.01 % (вызывается при потере фокуса). */
    fun normalizeFeeText() = setFee(_state.value.feeHundredths)

    /** Кнопки ±: к соседнему значению, кратному шагу из настроек. */
    fun stepFee(up: Boolean) = _state.value.let { setFee(Converter.stepFee(it.feeHundredths, it.feeStep, up)) }

    fun setFee(hundredths: Int) {
        val clamped = hundredths.coerceIn(0, Converter.FEE_MAX_HUNDREDTHS)
        _state.update { it.copy(feeHundredths = clamped, feeText = formatFee(clamped)) }
        saveSettings()
    }

    fun onFeeModeChange(mode: FeeMode) {
        _state.update { it.copy(feeMode = mode) }
        saveSettings()
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    // ---------- Настройки ----------

    fun setLanguage(language: AppLanguage) {
        _state.update { it.copy(language = language) }
        saveSettings()
    }

    fun setFeeStep(step: Int) {
        if (step !in Converter.FEE_STEPS) return
        _state.update { it.copy(feeStep = step) }
        saveSettings()
    }

    /**
     * Граница ползунка (вводится вручную, целые проценты от 1) не меняет саму комиссию:
     * если комиссия больше границы, ползунок стоит в крайнем положении.
     */
    fun setSliderMax(max: Int) {
        val clamped = Converter.clampSliderMax(max)
        if (clamped == _state.value.sliderMax) return
        _state.update { it.copy(sliderMax = clamped) }
        saveSettings()
    }

    /** Новый интервал действует сразу: отсчёт до следующего запроса начинается заново. */
    fun setRefreshInterval(seconds: Int) {
        if (seconds !in REFRESH_INTERVALS || seconds == _state.value.refreshSeconds) return
        _state.update { it.copy(refreshSeconds = seconds) }
        saveSettings()
        restartAutoRefresh(refreshFirst = false)
    }

    fun setTheme(theme: AppTheme) {
        _state.update { it.copy(theme = theme) }
        saveSettings()
    }

    fun setStyle(style: UiStyle) {
        _state.update { it.copy(style = style) }
        saveSettings()
    }

    /** Смена источника: курсы прежнего источника убираются и сразу запрашиваются новые. */
    fun setSource(source: RateSource) {
        if (source == _state.value.source) return
        _state.update { it.copy(source = source, rates = null, error = null) }
        saveSettings()
        refresh()
    }

    /**
     * Один запрос за раз. Если пока он шёл, пользователь выбрал другой источник, ответ (или ошибка)
     * прежнего не показывается — запрос повторяется к новому источнику.
     */
    private suspend fun refreshRates() {
        if (refreshLock.isLocked) return
        refreshLock.withLock {
            _state.update { it.copy(loading = true) }
            try {
                fetchCurrentSource()
            } finally {
                // В том числе при отмене цикла автообновления посреди запроса
                _state.update { it.copy(loading = false) }
            }
        }
    }

    private suspend fun fetchCurrentSource() {
        while (true) {
            val source = _state.value.source
            val result = runCatching { RatesApi.fetchRates(source) }
            (result.exceptionOrNull() as? CancellationException)?.let { throw it }
            if (source != _state.value.source) continue
            result
                .onSuccess { rates -> _state.update { it.copy(rates = rates, loading = false, error = null) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: e.javaClass.simpleName) } }
            break
        }
    }

    private fun loadSettings(): UiState {
        // Старые версии хранили комиссию в десятых долях процента (fee_tenths)
        val hundredths = (if (prefs.contains(KEY_FEE)) prefs.getInt(KEY_FEE, 0) else prefs.getInt(KEY_FEE_LEGACY, 0) * 10)
            .coerceIn(0, Converter.FEE_MAX_HUNDREDTHS)
        return UiState(
            feeHundredths = hundredths,
            feeText = formatFee(hundredths),
            feeStep = prefs.getInt(KEY_FEE_STEP, Converter.DEFAULT_FEE_STEP)
                .takeIf { it in Converter.FEE_STEPS } ?: Converter.DEFAULT_FEE_STEP,
            sliderMax = Converter.clampSliderMax(prefs.getInt(KEY_SLIDER_MAX, Converter.DEFAULT_SLIDER_MAX)),
            refreshSeconds = prefs.getInt(KEY_REFRESH, DEFAULT_REFRESH_SECONDS)
                .takeIf { it in REFRESH_INTERVALS } ?: DEFAULT_REFRESH_SECONDS,
            feeMode = runCatching { FeeMode.valueOf(prefs.getString(KEY_MODE, null)!!) }
                .getOrDefault(FeeMode.ADD),
            direction = runCatching { Direction.valueOf(prefs.getString(KEY_DIRECTION, null)!!) }
                .getOrDefault(Direction.RUB_TO_BTC),
            feeExpanded = prefs.getBoolean(KEY_FEE_EXPANDED, true),
            // По умолчанию русский — язык, на котором приложение было изначально
            language = enumPref(KEY_LANGUAGE, AppLanguage.RU),
            theme = enumPref(KEY_THEME, AppTheme.SYSTEM),
            style = enumPref(KEY_STYLE, UiStyle.MATERIAL),
            source = enumPref(KEY_SOURCE, RateSource.COINBASE),
        )
    }

    private fun saveSettings() {
        val s = _state.value
        prefs.edit()
            .putInt(KEY_FEE, s.feeHundredths)
            .putInt(KEY_FEE_STEP, s.feeStep)
            .putInt(KEY_SLIDER_MAX, s.sliderMax)
            .putInt(KEY_REFRESH, s.refreshSeconds)
            .putString(KEY_MODE, s.feeMode.name)
            .putString(KEY_DIRECTION, s.direction.name)
            .putBoolean(KEY_FEE_EXPANDED, s.feeExpanded)
            .putString(KEY_LANGUAGE, s.language.name)
            .putString(KEY_THEME, s.theme.name)
            .putString(KEY_STYLE, s.style.name)
            .putString(KEY_SOURCE, s.source.name)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): E =
        runCatching { enumValueOf<E>(prefs.getString(key, null)!!) }.getOrDefault(default)

    companion object {
        /** Варианты интервала автообновления в секундах; 0 — только вручную. Чаще 15 с не надо: CoinGecko ограничивает частоту. */
        val REFRESH_INTERVALS = listOf(15, 30, 60, 300, 900, 0)
        const val DEFAULT_REFRESH_SECONDS = 30

        private const val KEY_FEE = "fee_hundredths"
        private const val KEY_FEE_LEGACY = "fee_tenths"
        private const val KEY_FEE_STEP = "fee_step"
        private const val KEY_SLIDER_MAX = "slider_max"
        private const val KEY_REFRESH = "refresh_seconds"
        private const val KEY_MODE = "fee_mode"
        private const val KEY_DIRECTION = "direction"
        private const val KEY_FEE_EXPANDED = "fee_expanded"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme"
        private const val KEY_STYLE = "ui_style"
        private const val KEY_SOURCE = "rate_source"

        /** Комиссия для поля ввода и заголовка: 150 → «1.5», 125 → «1.25», 0 → «0.0». */
        fun formatFee(hundredths: Int): String = Converter.percentText(Converter.hundredthsToPercent(hundredths))
    }
}
