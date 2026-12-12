package ru.bcalc.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.bcalc.domain.Converter
import ru.bcalc.domain.RateSource
import ru.bcalc.domain.Rates
import java.io.IOException
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL

/**
 * Публичные API курсов без ключа. Источник выбирается в настройках, по умолчанию Coinbase —
 * тот же, что у https://www.coinbase.com/ru/converter/btc/rub
 */
object RatesApi {
    private const val COINBASE_URL = "https://api.coinbase.com/v2/exchange-rates?currency="
    private const val COINGECKO_URL = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies=rub,usd"
    private const val BLOCKCHAIN_URL = "https://blockchain.info/ticker"

    suspend fun fetchRates(source: RateSource): Rates = when (source) {
        RateSource.COINBASE -> coroutineScope {
            val btc = async { get(COINBASE_URL + "BTC") }
            val usd = async { get(COINBASE_URL + "USD") }
            parseCoinbase(btc.await(), usd.await())
        }
        RateSource.COINGECKO -> parseCoinGecko(get(COINGECKO_URL))
        RateSource.BLOCKCHAIN -> parseBlockchain(get(BLOCKCHAIN_URL))
    }

    /** Coinbase: `data.rates.RUB` / `data.rates.USD` строками; RUB/USD — прямым запросом `currency=USD`. */
    fun parseCoinbase(btcJson: String, usdJson: String, now: Long = System.currentTimeMillis()): Rates {
        val btc = JSONObject(btcJson).getJSONObject("data").getJSONObject("rates")
        val usd = JSONObject(usdJson).getJSONObject("data").getJSONObject("rates")
        return Rates(btc.decimal("RUB"), btc.decimal("USD"), usd.decimal("RUB"), now)
    }

    /** CoinGecko: `{"bitcoin":{"rub":…,"usd":…}}` числами; RUB/USD — через BTC. */
    fun parseCoinGecko(json: String, now: Long = System.currentTimeMillis()): Rates {
        val btc = JSONObject(json).getJSONObject("bitcoin")
        return crossRates(btc.decimal("rub"), btc.decimal("usd"), now)
    }

    /** Blockchain.com: `{"RUB":{"last":…},"USD":{"last":…}}` числами; RUB/USD — через BTC. */
    fun parseBlockchain(json: String, now: Long = System.currentTimeMillis()): Rates {
        val root = JSONObject(json)
        return crossRates(
            root.getJSONObject("RUB").decimal("last"),
            root.getJSONObject("USD").decimal("last"),
            now,
        )
    }

    private fun crossRates(btcRub: BigDecimal, btcUsd: BigDecimal, now: Long) =
        Rates(btcRub, btcUsd, Converter.crossUsdRub(btcRub, btcUsd), now)

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ZhukBit/1.0")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Число из JSON без потери точности: значение берётся как текст (строка у Coinbase, число у остальных,
     * в том числе в записи `7.7E7`) и сразу переводится в BigDecimal.
     */
    private fun JSONObject.decimal(key: String): BigDecimal {
        if (!has(key)) throw IOException("$key: missing")
        val value = BigDecimal(get(key).toString())
        if (value.signum() <= 0) throw IOException("$key = $value")
        return value
    }
}
