package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.ChartPoint
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.FxQuote
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.InstrumentType
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketDataException
import app.hedgefundtips.domain.market.MarketDataSource
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.NewsItem
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

const val YAHOO_BASE_URL = "https://query1.finance.yahoo.com/"
internal const val YAHOO_USER_AGENT = "Mozilla/5.0 (Linux; Android 15) HedgeFundTips"

/**
 * Yahoo Finance's unofficial JSON endpoints (ADR 0005). Only symbols and search text are sent.
 * The search and v8 chart endpoints work without a cookie or crumb; quoteSummary (key stats) needs both,
 * from [YahooSession]. If another endpoint starts requiring them, add it here so nothing outside changes.
 */
class YahooMarketDataSource @Inject constructor(
    private val client: OkHttpClient,
    @Named(YAHOO_BASE_URL_NAME) private val baseUrl: HttpUrl,
    private val session: YahooSession,
) : MarketDataSource {

    override suspend fun search(query: String): List<Instrument> {
        val url = baseUrl.newBuilder().addPathSegments("v1/finance/search")
            .addQueryParameter("q", query)
            .addQueryParameter("quotesCount", "10")
            .addQueryParameter("newsCount", "0")
            .build()
        return get(url, SearchResponseDto.serializer()).quotes.mapNotNull { it.toInstrument() }
    }

    override suspend fun quotes(symbols: List<String>): List<MarketQuote> {
        var lastError: MarketDataException? = null
        val quotes = mutableListOf<MarketQuote>()
        for (symbol in symbols.distinct()) {
            try {
                quotes += quote(symbol)
            } catch (e: MarketDataException) {
                lastError = e
                // After a rate limit, stop asking; the caller keeps cached quotes for the rest.
                if (e.rateLimited) break
            }
        }
        if (quotes.isEmpty()) lastError?.let { throw it }
        return quotes
    }

    override suspend fun chart(symbol: String, range: ChartRange): ChartSeries {
        val (yahooRange, interval) = range.toYahoo()
        val result = chartResult(symbol, yahooRange, interval)
        val closes = result.indicators?.quote?.firstOrNull()?.close.orEmpty()
        val points = result.timestamp.orEmpty().zip(closes).mapNotNull { (time, close) ->
            close?.let { ChartPoint(Instant.ofEpochSecond(time), it) }
        }
        return ChartSeries(symbol, range, result.meta.currency ?: "", points)
    }

    override suspend fun fxRate(from: String, to: String): FxQuote {
        val quote = quote("$from$to=X")
        return FxQuote(from, to, quote.price, quote.time)
    }

    override suspend fun keyStats(symbol: String): KeyStats {
        val response = withCrumb { credentials ->
            val url = baseUrl.newBuilder().addPathSegments("v10/finance/quoteSummary").addPathSegment(symbol)
                .addQueryParameter("modules", SUMMARY_MODULES)
                .addQueryParameter("crumb", credentials.crumb)
                .build()
            get(url, QuoteSummaryResponseDto.serializer(), credentials.cookie)
        }
        val result = response.quoteSummary.result?.firstOrNull()
            ?: throw MarketDataException(
                "No key stats for $symbol: ${response.quoteSummary.error?.description ?: "empty"}",
            )
        return result.toKeyStats(symbol)
    }

    override suspend fun news(symbol: String): List<NewsItem> {
        val url = baseUrl.newBuilder().addPathSegments("v1/finance/search")
            .addQueryParameter("q", symbol)
            .addQueryParameter("quotesCount", "0")
            .addQueryParameter("newsCount", NEWS_COUNT)
            .build()
        return get(url, NewsSearchResponseDto.serializer()).news.mapNotNull { it.toNewsItem() }
            .sortedByDescending { it.time }
    }

    /** Runs [call] with the session's credentials; when Yahoo refuses them, gets new ones and tries once more. */
    private suspend fun <T> withCrumb(call: suspend (YahooCredentials) -> T): T {
        val first = session.credentials()
        return try {
            call(first)
        } catch (ignored: YahooUnauthorizedException) {
            session.invalidate(first)
            try {
                call(session.credentials())
            } catch (again: YahooUnauthorizedException) {
                throw MarketDataException("Yahoo refused the session", again)
            }
        }
    }

    private suspend fun quote(symbol: String): MarketQuote {
        val meta = chartResult(symbol, "1d", "1d").meta
        val price = meta.regularMarketPrice.orFail("price", symbol)
        return MarketQuote(
            symbol = symbol,
            price = price,
            previousClose = meta.previousClose ?: meta.chartPreviousClose,
            currency = meta.currency.orFail("currency", symbol),
            time = Instant.ofEpochSecond(meta.regularMarketTime.orFail("time", symbol)),
        )
    }

    private suspend fun chartResult(symbol: String, range: String, interval: String): ChartResultDto {
        val url = baseUrl.newBuilder().addPathSegments("v8/finance/chart").addPathSegment(symbol)
            .addQueryParameter("range", range)
            .addQueryParameter("interval", interval)
            .build()
        val envelope = get(url, ChartResponseDto.serializer()).chart
        return envelope.result?.firstOrNull()
            ?: throw MarketDataException("No chart for $symbol: ${envelope.error?.description ?: "empty"}")
    }

    private suspend fun <T> get(url: HttpUrl, strategy: DeserializationStrategy<T>, cookie: String? = null): T =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url).header("User-Agent", YAHOO_USER_AGENT)
            if (cookie != null) builder.header("Cookie", cookie)
            try {
                client.newCall(builder.build()).execute().use { response ->
                    if (response.code == HTTP_UNAUTHORIZED && cookie != null) throw YahooUnauthorizedException()
                    if (response.code == HTTP_TOO_MANY_REQUESTS) {
                        throw MarketDataException(
                            "Rate limited by Yahoo",
                            rateLimited = true,
                        )
                    }
                    if (!response.isSuccessful) throw MarketDataException("HTTP ${response.code} from Yahoo")
                    YahooJson.decodeFromString(strategy, response.body?.string().orEmpty())
                }
            } catch (e: IOException) {
                ensureActive() // a cancelled call is cancellation, not a market data error
                throw MarketDataException("Network error", e)
            } catch (e: SerializationException) {
                throw MarketDataException("Unreadable Yahoo response", e)
            } catch (e: IllegalArgumentException) {
                throw MarketDataException("Unreadable Yahoo response", e)
            }
        }

    companion object {
        const val YAHOO_BASE_URL_NAME = "yahooBaseUrl"
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val SUMMARY_MODULES = "summaryDetail,assetProfile,calendarEvents,price"
        private const val NEWS_COUNT = "10"
    }
}

private fun ChartRange.toYahoo(): Pair<String, String> = when (this) {
    ChartRange.DAY -> "1d" to "5m"
    ChartRange.WEEK -> "5d" to "30m"
    ChartRange.MONTH -> "1mo" to "1d"
    ChartRange.YEAR -> "1y" to "1d"
    ChartRange.MAX -> "max" to "1mo"
}

private fun SearchQuoteDto.toInstrument(): Instrument? {
    val symbol = symbol ?: return null
    val type = when (quoteType?.uppercase()) {
        "EQUITY" -> InstrumentType.STOCK
        "ETF" -> InstrumentType.ETF
        else -> InstrumentType.OTHER
    }
    return Instrument(symbol, longname ?: shortname ?: symbol, exchDisp ?: exchange.orEmpty(), type)
}

private fun <T : Any> T?.orFail(what: String, symbol: String): T =
    this ?: throw MarketDataException("No $what for $symbol")

/** Yahoo refused the cookie or crumb; [YahooMarketDataSource] gets new ones and retries once. */
private class YahooUnauthorizedException : Exception("Yahoo refused the cookie or crumb")

private fun QuoteSummaryResultDto.toKeyStats(symbol: String): KeyStats {
    val detail = summaryDetail
    return KeyStats(
        symbol = symbol,
        currency = detail?.currency ?: price?.currency,
        marketCap = detail?.marketCap?.raw ?: price?.marketCap?.raw,
        peRatio = detail?.trailingPE?.raw,
        dividendYield = detail?.dividendYield?.raw ?: detail?.yield?.raw,
        low52 = detail?.fiftyTwoWeekLow?.raw,
        high52 = detail?.fiftyTwoWeekHigh?.raw,
        nextEarnings = calendarEvents?.earnings?.earningsDate.orEmpty().mapNotNull { it.raw }.minOrNull()
            ?.let(Instant::ofEpochSecond),
        sector = assetProfile?.sector?.takeIf { it.isNotBlank() },
        industry = assetProfile?.industry?.takeIf { it.isNotBlank() },
    )
}

/** Only https links are kept: they open in the browser. */
private fun NewsDto.toNewsItem(): NewsItem? {
    val title = title?.takeIf { it.isNotBlank() }
    val link = link?.takeIf { it.startsWith("https://") }
    val time = providerPublishTime?.let(Instant::ofEpochSecond)
    return if (title == null || link == null || time == null) null else NewsItem(title, publisher.orEmpty(), time, link)
}
