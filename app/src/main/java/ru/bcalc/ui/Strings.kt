package ru.bcalc.ui

import android.content.res.Resources
import androidx.compose.runtime.staticCompositionLocalOf
import ru.bcalc.domain.RateSource

/**
 * Язык интерфейса. Названия языков не переводятся — каждый подписан на самом себе;
 * SYSTEM — как язык системы (подпись `languageSystem` на текущем языке).
 */
enum class AppLanguage(private val nativeName: String?) {
    RU("Русский"),
    EN("English"),
    SYSTEM(null);

    fun label(s: Strings): String = nativeName ?: s.languageSystem

    /** SYSTEM — русский, если система на русском, иначе английский. */
    val strings: Strings
        get() = when (this) {
            RU -> RU_STRINGS
            EN -> EN_STRINGS
            SYSTEM -> if (Resources.getSystem().configuration.locales[0].language == "ru") RU_STRINGS else EN_STRINGS
        }
}

/**
 * Все тексты интерфейса. Хранятся в коде, а не в ресурсах Android, чтобы язык переключался
 * в настройках сразу, без перезапуска, и совпадал с Windows-версией (`Core/Strings.cs`).
 * Числа в обоих языках форматируются одинаково — с точкой (см. Format.kt).
 */
class Strings(
    val settings: String,
    val back: String,
    val refreshRates: String,
    val ratesTitle: (source: String) -> String,
    val pairHint: String,
    val updated: (time: String) -> String,
    val autoRefresh: (interval: String) -> String,
    val manualRefresh: String,
    val loadingRates: String,
    val copyRate: (pair: String) -> String,
    val conversion: String,
    val swap: String,
    val amount: (currency: String) -> String,
    val fee: String,
    val collapse: String,
    val expand: String,
    val collapseFee: String,
    val expandFee: String,
    val feeDecrease: (step: String) -> String,
    val feeIncrease: (step: String) -> String,
    val feeHint: (step: String) -> String,
    val feeAdd: String,
    val feeSubtract: String,
    val result: String,
    val enterAmount: String,
    val waitingRates: (source: String) -> String,
    val withoutFee: String,
    val withFee: String,
    val total: String,
    val copyTotal: String,
    val copyLabel: (label: String) -> String,
    val copied: (value: String) -> String,
    val fetchError: (source: String) -> String,
    val dismiss: String,
    val retry: String,
    // Настройки
    val language: String,
    val languageSystem: String,
    val theme: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    /** Стиль интерфейса: Material 3 или Fluent 2. */
    val uiStyle: String,
    val uiStyleHint: String,
    val rateSource: String,
    val rateSourceHint: String,
    val byDefault: String,
    val sourceNote: (RateSource) -> String,
    val refreshInterval: String,
    val refreshIntervalHint: String,
    /** Подпись интервала автообновления: 15 → «15 с», 60 → «1 мин», 0 → «Только вручную». */
    val interval: (seconds: Int) -> String,
    val feeStep: String,
    val feeStepHint: String,
    val sliderMax: String,
    val sliderMaxHint: String,
    val sliderMaxRange: String,
)

private val RU_STRINGS = Strings(
    settings = "Настройки",
    back = "Назад",
    refreshRates = "Обновить курс",
    ratesTitle = { "Курсы $it" },
    pairHint = "Нажмите на пару, чтобы считать по ней",
    updated = { "Обновлено в $it" },
    autoRefresh = { "автообновление: $it" },
    manualRefresh = "обновление вручную",
    loadingRates = "Загрузка курса…",
    copyRate = { "Копировать курс $it" },
    conversion = "Конвертация",
    swap = "Поменять направление",
    amount = { "Сумма, $it" },
    fee = "Комиссия",
    collapse = "Свернуть",
    expand = "Развернуть",
    collapseFee = "Свернуть комиссию",
    expandFee = "Развернуть комиссию",
    feeDecrease = { "Уменьшить на $it %" },
    feeIncrease = { "Увеличить на $it %" },
    feeHint = { "Шаг $it %" },
    feeAdd = "Прибавить",
    feeSubtract = "Вычесть",
    result = "Результат",
    enterAmount = "Введите сумму",
    waitingRates = { "Ждём курс $it…" },
    withoutFee = "Без комиссии",
    withFee = "С комиссией",
    total = "Итог",
    copyTotal = "Копировать итоговую сумму",
    copyLabel = { "Копировать: $it" },
    copied = { "Скопировано: $it" },
    fetchError = { "Не удалось получить курс $it" },
    dismiss = "Скрыть",
    retry = "Повторить",
    language = "Язык",
    languageSystem = "Как в системе",
    theme = "Тема",
    themeSystem = "Как в системе",
    themeLight = "Светлая",
    themeDark = "Тёмная",
    uiStyle = "Стиль интерфейса",
    uiStyleHint = "Material 3 — как в Android, Fluent 2 — как в Windows",
    rateSource = "Источник курса",
    rateSourceHint = "Откуда берутся курсы RUB/BTC, RUB/USD и USD/BTC",
    byDefault = "по умолчанию",
    sourceNote = {
        when (it) {
            RateSource.COINBASE -> "${it.host} · RUB/USD — прямой курс"
            RateSource.COINGECKO -> "${it.host} · средняя цена по биржам, RUB/USD — через BTC"
            RateSource.BLOCKCHAIN -> "${it.host} · RUB/USD — через BTC"
        }
    },
    refreshInterval = "Частота обновления",
    refreshIntervalHint = "Как часто запрашивать курс",
    interval = {
        when {
            it <= 0 -> "Только вручную"
            it < 60 -> "$it с"
            else -> "${it / 60} мин"
        }
    },
    feeStep = "Шаг комиссии",
    feeStepHint = "Шаг кнопок ± и ползунка. Вручную можно ввести с точностью до 0.01 %",
    sliderMax = "Диапазон ползунка",
    sliderMaxHint = "Ползунок комиссии идёт от 0 до этого значения. Комиссию больше можно ввести вручную",
    sliderMaxRange = "Целое число, от 1 %",
)

private val EN_STRINGS = Strings(
    settings = "Settings",
    back = "Back",
    refreshRates = "Refresh rates",
    ratesTitle = { "$it rates" },
    pairHint = "Tap a pair to convert with it",
    updated = { "Updated at $it" },
    autoRefresh = { "auto-refresh: $it" },
    manualRefresh = "manual refresh",
    loadingRates = "Loading rates…",
    copyRate = { "Copy $it rate" },
    conversion = "Conversion",
    swap = "Swap direction",
    amount = { "Amount, $it" },
    fee = "Fee",
    collapse = "Collapse",
    expand = "Expand",
    collapseFee = "Collapse fee",
    expandFee = "Expand fee",
    feeDecrease = { "Decrease by $it %" },
    feeIncrease = { "Increase by $it %" },
    feeHint = { "Step $it %" },
    feeAdd = "Add",
    feeSubtract = "Subtract",
    result = "Result",
    enterAmount = "Enter an amount",
    waitingRates = { "Waiting for $it rates…" },
    withoutFee = "Without fee",
    withFee = "With fee",
    total = "Total",
    copyTotal = "Copy total",
    copyLabel = { "Copy: $it" },
    copied = { "Copied: $it" },
    fetchError = { "Couldn't get $it rates" },
    dismiss = "Dismiss",
    retry = "Retry",
    language = "Language",
    languageSystem = "System default",
    theme = "Theme",
    themeSystem = "System default",
    themeLight = "Light",
    themeDark = "Dark",
    uiStyle = "Interface style",
    uiStyleHint = "Material 3 looks like Android, Fluent 2 looks like Windows",
    rateSource = "Rate source",
    rateSourceHint = "Where RUB/BTC, RUB/USD and USD/BTC rates come from",
    byDefault = "default",
    sourceNote = {
        when (it) {
            RateSource.COINBASE -> "${it.host} · direct RUB/USD rate"
            RateSource.COINGECKO -> "${it.host} · aggregated price, RUB/USD via BTC"
            RateSource.BLOCKCHAIN -> "${it.host} · RUB/USD via BTC"
        }
    },
    refreshInterval = "Refresh interval",
    refreshIntervalHint = "How often rates are requested",
    interval = {
        when {
            it <= 0 -> "Manual only"
            it < 60 -> "$it s"
            else -> "${it / 60} min"
        }
    },
    feeStep = "Fee step",
    feeStepHint = "Step of the ± buttons and the slider. You can type any value down to 0.01 %",
    sliderMax = "Slider range",
    sliderMaxHint = "The fee slider goes from 0 to this value. Larger fees can be typed in",
    sliderMaxRange = "Whole number, from 1 %",
)

/** Строки текущего языка; задаются в MainActivity по настройке. */
val LocalStrings = staticCompositionLocalOf { RU_STRINGS }
