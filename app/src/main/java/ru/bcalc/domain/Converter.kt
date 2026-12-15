package ru.bcalc.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Валюта и число знаков после запятой, до которого округляется результат. */
enum class Currency(val code: String, val scale: Int, val symbol: String) {
    RUB("RUB", 2, "₽"),
    USD("USD", 2, "$"),
    BTC("BTC", 8, "BTC"),
}

/**
 * Валютная пара в записи пользователя «котировка/актив»: RUB/BTC — сколько рублей стоит 1 BTC.
 * @param quote валюта, в которой выражена цена
 * @param base актив, цена 1 единицы которого показывается
 */
enum class CurrencyPair(val label: String, val quote: Currency, val base: Currency) {
    RUB_BTC("RUB/BTC", Currency.RUB, Currency.BTC),
    RUB_USD("RUB/USD", Currency.RUB, Currency.USD),
    USD_BTC("USD/BTC", Currency.USD, Currency.BTC);

    /** Цена 1 [base] в [quote]. */
    fun price(rates: Rates): BigDecimal = when (this) {
        RUB_BTC -> rates.btcRub
        RUB_USD -> rates.usdRub
        USD_BTC -> rates.btcUsd
    }

    /** Направление этой пары: из котировки в актив (RUB → BTC) или обратно. */
    fun direction(fromQuote: Boolean): Direction =
        Direction.entries.first { it.pair == this && (it.from == quote) == fromQuote }
}

/** Направление конвертации: шесть вариантов, по два на каждую пару. */
enum class Direction(val from: Currency, val to: Currency, val pair: CurrencyPair) {
    RUB_TO_BTC(Currency.RUB, Currency.BTC, CurrencyPair.RUB_BTC),
    BTC_TO_RUB(Currency.BTC, Currency.RUB, CurrencyPair.RUB_BTC),
    RUB_TO_USD(Currency.RUB, Currency.USD, CurrencyPair.RUB_USD),
    USD_TO_RUB(Currency.USD, Currency.RUB, CurrencyPair.RUB_USD),
    USD_TO_BTC(Currency.USD, Currency.BTC, CurrencyPair.USD_BTC),
    BTC_TO_USD(Currency.BTC, Currency.USD, CurrencyPair.USD_BTC);

    /** Из котировки в актив (RUB → BTC, RUB → USD, USD → BTC). */
    val fromQuote: Boolean get() = from == pair.quote

    fun reversed(): Direction = pair.direction(!fromQuote)

    companion object {
        fun of(from: Currency, to: Currency): Direction? =
            entries.firstOrNull { it.from == from && it.to == to }
    }
}

/** Комиссия прибавляется к результату или вычитается из него. */
enum class FeeMode { ADD, SUBTRACT }

/**
 * Курсы Coinbase.
 * @param btcRub цена 1 BTC в рублях (пара RUB/BTC)
 * @param btcUsd цена 1 BTC в долларах (пара USD/BTC)
 * @param usdRub цена 1 USD в рублях (пара RUB/USD)
 */
data class Rates(
    val btcRub: BigDecimal,
    val btcUsd: BigDecimal,
    val usdRub: BigDecimal,
    val fetchedAtMillis: Long,
)

/**
 * Источник курсов (выбирается в настройках, по умолчанию Coinbase).
 * @param directUsdRub true — источник отдаёт RUB/USD напрямую; false — RUB/USD считается через BTC
 *   ([Converter.crossUsdRub]), у CoinGecko и Blockchain.com прямого курса доллара к рублю нет.
 */
enum class RateSource(val title: String, val host: String, val directUsdRub: Boolean) {
    COINBASE("Coinbase", "api.coinbase.com", true),
    COINGECKO("CoinGecko", "api.coingecko.com", false),
    BLOCKCHAIN("Blockchain.com", "blockchain.info", false),
}

/** Результат расчёта. Все суммы, кроме [feeInSource], — в валюте [Direction.to]. */
data class Conversion(
    val direction: Direction,
    val amount: BigDecimal,
    val feePercent: BigDecimal,
    val feeMode: FeeMode,
    /** Сумма по курсу источника, без комиссии. */
    val withoutFee: BigDecimal,
    /** Размер комиссии (всегда неотрицательный). */
    val fee: BigDecimal,
    /** Итог: без комиссии ± комиссия. При вычитании комиссии больше 100 % — отрицательный. */
    val withFee: BigDecimal,
    /** Размер комиссии в исходной валюте. */
    val feeInSource: BigDecimal,
    /** Итог в исходной валюте: введённая сумма ± комиссия в исходной валюте (≈ withFee по курсу). */
    val withFeeInSource: BigDecimal,
) {
    /** Комиссия 0 % — в результате показывается только итог, без строк о комиссии. */
    val hasFee: Boolean get() = feePercent.signum() != 0
}

object Converter {

    /** Кросс-курс RUB/USD через BTC: (₽ за 1 BTC) / ($ за 1 BTC). Для источников без прямого курса. */
    fun crossUsdRub(btcRub: BigDecimal, btcUsd: BigDecimal): BigDecimal =
        btcRub.divide(btcUsd, 10, RoundingMode.HALF_UP)

    /**
     * Комиссия хранится целым числом в сотых долях процента: 150 = 1.5 %. Это точность ввода (0.01 %);
     * шаг кнопок ± и ползунка выбирается в настройках ([FEE_STEPS]).
     * Верхнего предела для пользователя нет; [FEE_MAX_HUNDREDTHS] (10 000 000 %) — только защита от переполнения Int.
     */
    const val FEE_MAX_HUNDREDTHS = 1_000_000_000 // 10 000 000 %

    /** Шаги комиссии для настроек, в сотых долях процента: 0.01, 0.05, 0.1, 0.25, 0.5 и 1 %. */
    val FEE_STEPS = listOf(1, 5, 10, 25, 50, 100)
    const val DEFAULT_FEE_STEP = 10 // 0.1 %

    /**
     * Верхняя граница ползунка комиссии вводится в настройках вручную — целым числом процентов от 1, без верхнего предела;
     * хранится, как и комиссия, в сотых долях (1000 = 10 %). Нижняя граница — всегда 0.
     * Все шаги из [FEE_STEPS] делят 1 % без остатка, поэтому граница всегда кратна шагу.
     */
    const val SLIDER_MAX_MIN = 100 // 1 %
    const val DEFAULT_SLIDER_MAX = 1_000 // 10 %

    /** Граница ползунка: округление до целого процента (половина вверх), не меньше 1 %. */
    fun clampSliderMax(hundredths: Int): Int = ((hundredths + 50) / 100 * 100).coerceIn(SLIDER_MAX_MIN, FEE_MAX_HUNDREDTHS)

    /** Граница ползунка текстом, в целых процентах: 1000 → «10». */
    fun limitText(hundredths: Int): String = (hundredths / 100).toString()

    private val HUNDRED = BigDecimal(100)

    /** Сотые доли процента → проценты (150 → 1.50). */
    fun hundredthsToPercent(hundredths: Int): BigDecimal = BigDecimal.valueOf(hundredths.toLong(), 2)

    /** Проценты → сотые доли с округлением до 0.01 % и ограничением 0…100 %. */
    fun percentToHundredths(percent: BigDecimal): Int =
        percent.movePointRight(2).setScale(0, RoundingMode.HALF_UP)
            .max(BigDecimal.ZERO).min(BigDecimal(FEE_MAX_HUNDREDTHS)).toInt()

    /**
     * Нажатие ± при шаге [step]: к соседнему кратному шагу в нужную сторону.
     * 1.55 % при шаге 1 %: «+» → 2 %, «−» → 1 % (а не 2.55 / 0.55).
     */
    fun stepFee(hundredths: Int, step: Int, up: Boolean): Int {
        val next = if (up) (hundredths / step + 1) * step else ((hundredths + step - 1) / step - 1) * step
        return next.coerceIn(0, FEE_MAX_HUNDREDTHS)
    }

    /** Процент для экрана: без лишних нулей, но хотя бы один знак после точки — 0.0, 1.5, 1.25. */
    fun percentText(percent: BigDecimal): String {
        val p = percent.stripTrailingZeros()
        return (if (p.scale() < 1) p.setScale(1) else p).toPlainString()
    }

    /** Разбор пользовательского ввода: допускаются пробелы и запятая как разделитель. */
    fun parseAmount(text: String): BigDecimal? {
        val cleaned = text.trim()
            .replace(" ", "")
            .replace(" ", "")
            .replace(',', '.')
        if (cleaned.isEmpty()) return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        return value.takeIf { it.signum() >= 0 }
    }

    /** Пересчёт по курсу без комиссии и без округления. */
    fun exchange(amount: BigDecimal, direction: Direction, rates: Rates): BigDecimal {
        val price = direction.pair.price(rates)
        return if (direction.fromQuote) {
            amount.divide(price, 20, RoundingMode.HALF_UP) // RUB → BTC: делим на цену 1 BTC
        } else {
            amount.multiply(price)                         // BTC → RUB: умножаем на цену
        }
    }

    /**
     * Сумма [amount] в валюте [from], пересчитанная в [to] и округлённая до знаков [to].
     * Нужна при смене пары, чтобы подставить в поле ту же сумму в новой валюте.
     */
    fun exchange(amount: BigDecimal, from: Currency, to: Currency, rates: Rates): BigDecimal {
        if (from == to) return amount
        val direction = Direction.of(from, to) ?: error("Нет пары $from/$to")
        return exchange(amount, direction, rates).setScale(to.scale, RoundingMode.HALF_UP)
    }

    fun convert(
        amount: BigDecimal,
        direction: Direction,
        feeHundredths: Int,
        feeMode: FeeMode,
        rates: Rates,
    ): Conversion {
        val percent = hundredthsToPercent(feeHundredths.coerceIn(0, FEE_MAX_HUNDREDTHS))
        val scale = direction.to.scale

        val raw = exchange(amount, direction, rates)

        // Сначала округляем базу и комиссию, итог считаем из округлённых —
        // так «без комиссии ± комиссия = с комиссией» сходится до последнего знака.
        val withoutFee = raw.setScale(scale, RoundingMode.HALF_UP)
        val fee = raw.multiply(percent).divide(HUNDRED, scale, RoundingMode.HALF_UP)
        val withFee = when (feeMode) {
            FeeMode.ADD -> withoutFee + fee
            FeeMode.SUBTRACT -> withoutFee - fee
        }
        val feeInSource = amount.multiply(percent)
            .divide(HUNDRED, direction.from.scale, RoundingMode.HALF_UP)
        val withFeeInSource = when (feeMode) {
            FeeMode.ADD -> amount + feeInSource
            FeeMode.SUBTRACT -> amount - feeInSource
        }.setScale(direction.from.scale, RoundingMode.HALF_UP)

        return Conversion(
            direction = direction,
            amount = amount,
            feePercent = percent,
            feeMode = feeMode,
            withoutFee = withoutFee,
            fee = fee,
            withFee = withFee,
            feeInSource = feeInSource,
            withFeeInSource = withFeeInSource,
        )
    }
}
