package ru.bcalc.ui

import ru.bcalc.domain.Currency
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RU = Locale.forLanguageTag("ru-RU")

/** Разряды — неразрывный пробел, дробная часть — точка. */
private val DISPLAY_SYMBOLS = DecimalFormatSymbols(RU).apply {
    decimalSeparator = '.'
    groupingSeparator = '\u00A0'
}

/** Для экрана: 3860111.8 → «3 860 111.80 ₽», 0.00012 → «0.00012000 BTC». */
fun BigDecimal.formatMoney(currency: Currency): String {
    val df = DecimalFormat("#,##0", DISPLAY_SYMBOLS).apply {
        minimumFractionDigits = currency.scale
        maximumFractionDigits = currency.scale
        roundingMode = RoundingMode.HALF_UP
    }
    return "${df.format(this)} ${currency.symbol}"
}

/** Для буфера обмена: только число, без разрядов и символа валюты — «3860111.80», «0.02629123». */
fun BigDecimal.plain(currency: Currency): String =
    setScale(currency.scale, RoundingMode.HALF_UP).toPlainString()

fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm:ss", RU).format(Date(millis))
