package ru.bcalc

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.bcalc.data.RatesApi
import ru.bcalc.domain.Converter
import java.math.BigDecimal

/** Разбор ответов источников курса — на сокращённых реальных ответах API. */
class RatesApiTest {

    @Test
    fun coinbase_directUsdRub() {
        val btc = """{"data":{"currency":"BTC","rates":{"RUB":"3958946.290000000000000000","USD":"47713.090000000000000000"}}}"""
        val usd = """{"data":{"currency":"USD","rates":{"RUB":"82.977000000000000000"}}}"""
        val r = RatesApi.parseCoinbase(btc, usd, now = 0)
        assertEquals(0, BigDecimal("3958946.29").compareTo(r.btcRub))
        assertEquals(0, BigDecimal("47713.09").compareTo(r.btcUsd))
        assertEquals(0, BigDecimal("82.977").compareTo(r.usdRub)) // прямой курс, не кросс
    }

    @Test
    fun coinGecko_numbersAndCrossRate() {
        val r = RatesApi.parseCoinGecko("""{"bitcoin":{"usd":50000,"rub":4000000.5}}""", now = 0)
        assertEquals(0, BigDecimal("4000000.5").compareTo(r.btcRub))
        assertEquals(0, BigDecimal("50000").compareTo(r.btcUsd))
        assertEquals(BigDecimal("80.0000100000"), r.usdRub)
    }

    @Test
    fun blockchain_exponentNotation() {
        val json = """{"RUB":{"15m":4.0E6,"last":4.0E6,"symbol":"RUB"},"USD":{"last":50000.0,"symbol":"USD"}}"""
        val r = RatesApi.parseBlockchain(json, now = 0)
        assertEquals(0, BigDecimal("4000000").compareTo(r.btcRub))
        assertEquals(0, BigDecimal("80").compareTo(r.usdRub))
    }

    @Test(expected = java.io.IOException::class)
    fun missingRate_isError() {
        RatesApi.parseCoinGecko("""{"bitcoin":{"usd":50000}}""", now = 0)
    }

    @Test
    fun crossUsdRub() {
        assertEquals(BigDecimal("82.9772727273"), Converter.crossUsdRub(BigDecimal("3651000"), BigDecimal("44000")))
    }
}
