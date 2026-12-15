package ru.bcalc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.bcalc.domain.Converter
import ru.bcalc.domain.Currency
import ru.bcalc.domain.CurrencyPair
import ru.bcalc.domain.Direction
import ru.bcalc.domain.FeeMode
import ru.bcalc.domain.Rates
import java.math.BigDecimal

class ConverterTest {

    private val rates = Rates(
        btcRub = BigDecimal("4000000"),
        btcUsd = BigDecimal("50000"),
        usdRub = BigDecimal("80"),
        fetchedAtMillis = 0,
    )

    @Test
    fun rubToBtc_addFee() {
        val c = Converter.convert(BigDecimal("100000"), Direction.RUB_TO_BTC, 150, FeeMode.ADD, rates)
        assertEquals(BigDecimal("0.02500000"), c.withoutFee)
        assertEquals(BigDecimal("0.00037500"), c.fee)
        assertEquals(BigDecimal("0.02537500"), c.withFee)
        assertEquals(BigDecimal("1500.00"), c.feeInSource)
        assertEquals(BigDecimal("101500.00"), c.withFeeInSource)
    }

    @Test
    fun btcToRub_subtractFee() {
        val c = Converter.convert(BigDecimal("0.5"), Direction.BTC_TO_RUB, 200, FeeMode.SUBTRACT, rates)
        assertEquals(BigDecimal("2000000.00"), c.withoutFee)
        assertEquals(BigDecimal("40000.00"), c.fee)
        assertEquals(BigDecimal("1960000.00"), c.withFee)
        assertEquals(BigDecimal("0.01000000"), c.feeInSource)
        assertEquals(BigDecimal("0.49000000"), c.withFeeInSource)
    }

    @Test
    fun feeAbove100Percent_subtractGoesNegative() {
        // 100 000 ₽ − 150 % → итог в минусе и в валюте результата, и в исходной
        val c = Converter.convert(BigDecimal("100000"), Direction.RUB_TO_BTC, 15_000, FeeMode.SUBTRACT, rates)
        assertEquals(BigDecimal("0.03750000"), c.fee)
        assertEquals(BigDecimal("-0.01250000"), c.withFee)
        assertEquals(BigDecimal("-50000.00"), c.withFeeInSource)
        assertEquals(c.withoutFee - c.fee, c.withFee)
    }

    @Test
    fun withFeeAlwaysEqualsBasePlusFee() {
        val odd = rates.copy(btcRub = BigDecimal("3860111.798275320515819261"))
        val c = Converter.convert(BigDecimal("12345.67"), Direction.RUB_TO_BTC, 70, FeeMode.ADD, odd)
        assertEquals(c.withoutFee + c.fee, c.withFee)
    }

    @Test
    fun rubToUsd_and_usdToBtc() {
        val usd = Converter.convert(BigDecimal("8000"), Direction.RUB_TO_USD, 100, FeeMode.ADD, rates)
        assertEquals(BigDecimal("100.00"), usd.withoutFee)
        assertEquals(BigDecimal("1.00"), usd.fee)
        assertEquals(BigDecimal("101.00"), usd.withFee)
        assertEquals(BigDecimal("80.00"), usd.feeInSource)

        val btc = Converter.convert(BigDecimal("1000"), Direction.USD_TO_BTC, 0, FeeMode.ADD, rates)
        assertEquals(BigDecimal("0.02000000"), btc.withoutFee)
        assertEquals(btc.withoutFee, btc.withFee)
        assertEquals(false, btc.hasFee)
        assertEquals(true, usd.hasFee)

        val back = Converter.convert(BigDecimal("0.02"), Direction.BTC_TO_USD, 0, FeeMode.ADD, rates)
        assertEquals(BigDecimal("1000.00"), back.withoutFee)
    }

    @Test
    fun pairDirections() {
        assertEquals(Direction.USD_TO_BTC, CurrencyPair.USD_BTC.direction(fromQuote = true))
        assertEquals(Direction.USD_TO_RUB, CurrencyPair.RUB_USD.direction(fromQuote = false))
        assertEquals(Direction.BTC_TO_USD, Direction.USD_TO_BTC.reversed())
        Direction.entries.forEach { assertEquals(it, it.reversed().reversed()) }
    }

    @Test
    fun exchangeBetweenCurrenciesForPairSwitch() {
        // 8 000 ₽ при смене RUB/BTC → USD/BTC превращаются в 100 $
        assertEquals(
            BigDecimal("100.00"),
            Converter.exchange(BigDecimal("8000"), Currency.RUB, Currency.USD, rates),
        )
        assertEquals(BigDecimal("5"), Converter.exchange(BigDecimal("5"), Currency.BTC, Currency.BTC, rates))
    }

    @Test
    fun feeRoundsToHundredthOfPercent() {
        assertEquals(146, Converter.percentToHundredths(BigDecimal("1.456")))
        assertEquals(0, Converter.percentToHundredths(BigDecimal("-3")))
        assertEquals(25_000, Converter.percentToHundredths(BigDecimal("250"))) // предела 100 % нет
        assertEquals(Converter.FEE_MAX_HUNDREDTHS, Converter.percentToHundredths(BigDecimal("1E15"))) // без переполнения Int
        assertEquals(BigDecimal("1.50"), Converter.hundredthsToPercent(150))
    }

    @Test
    fun parseAmountAcceptsCommaAndSpaces() {
        assertEquals(BigDecimal("1234.5"), Converter.parseAmount("1 234,5"))
        assertNull(Converter.parseAmount(""))
        assertNull(Converter.parseAmount("abc"))
    }

    @Test
    fun stepFeeSnapsToStep() {
        assertEquals(160, Converter.stepFee(150, 10, up = true))
        assertEquals(140, Converter.stepFee(150, 10, up = false))
        assertEquals(200, Converter.stepFee(155, 100, up = true))   // 1.55 % → 2 %
        assertEquals(100, Converter.stepFee(155, 100, up = false))  // 1.55 % → 1 %
        assertEquals(0, Converter.stepFee(3, 5, up = false))
        assertEquals(0, Converter.stepFee(0, 10, up = false))
        assertEquals(10_000, Converter.stepFee(9_990, 25, up = true))
    }

    @Test
    fun percentText() {
        assertEquals("0.0", Converter.percentText(Converter.hundredthsToPercent(0)))
        assertEquals("1.5", Converter.percentText(Converter.hundredthsToPercent(150)))
        assertEquals("1.25", Converter.percentText(Converter.hundredthsToPercent(125)))
        assertEquals("2.0", Converter.percentText(Converter.hundredthsToPercent(200)))
        assertEquals("100.0", Converter.percentText(Converter.hundredthsToPercent(10_000)))
    }
}
