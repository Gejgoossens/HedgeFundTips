package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.MarketDataException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

const val YAHOO_COOKIE_URL = "https://fc.yahoo.com/"

/** A Yahoo cookie plus the crumb that goes with it; quoteSummary needs both. Nothing personal is in either. */
data class YahooCredentials(val cookie: String, val crumb: String)

/**
 * Gets and keeps the cookie and crumb for Yahoo endpoints that need them (ADR 0005): the cookie from
 * fc.yahoo.com, then the crumb from v1/test/getcrumb with that cookie. Kept in memory only.
 */
@Singleton
class YahooSession @Inject constructor(
    private val client: OkHttpClient,
    @Named(YAHOO_COOKIE_URL_NAME) private val cookieUrl: HttpUrl,
    @Named(YahooMarketDataSource.YAHOO_BASE_URL_NAME) private val baseUrl: HttpUrl,
) {
    private val mutex = Mutex()
    private var current: YahooCredentials? = null

    suspend fun credentials(): YahooCredentials = mutex.withLock { current ?: fetch().also { current = it } }

    /** Forget [stale] after Yahoo refused it, so the next call fetches new credentials. */
    suspend fun invalidate(stale: YahooCredentials) = mutex.withLock {
        if (current == stale) current = null
    }

    private suspend fun fetch(): YahooCredentials = withContext(Dispatchers.IO) {
        try {
            val cookie = cookie() ?: throw MarketDataException("Yahoo sent no cookie")
            YahooCredentials(cookie, crumb(cookie))
        } catch (e: IOException) {
            ensureActive()
            throw MarketDataException("Network error", e)
        }
    }

    /** fc.yahoo.com answers 404 but still sets the cookie; only the cookie matters. */
    private fun cookie(): String? = client.newCall(request(cookieUrl)).execute().use { response ->
        response.headers("Set-Cookie").map { it.substringBefore(';').trim() }
            .filter { it.contains('=') }
            .joinToString("; ")
            .takeIf { it.isNotEmpty() }
    }

    private fun crumb(cookie: String): String {
        val url = baseUrl.newBuilder().addPathSegments("v1/test/getcrumb").build()
        return client.newCall(request(url, cookie)).execute().use { response ->
            if (response.code == HTTP_TOO_MANY_REQUESTS) {
                throw MarketDataException("Rate limited by Yahoo", rateLimited = true)
            }
            val body = response.body?.string().orEmpty().trim()
            body.takeIf { response.isSuccessful && it.isNotEmpty() && '<' !in it }
                ?: throw MarketDataException("Yahoo sent no crumb")
        }
    }

    private fun request(url: HttpUrl, cookie: String? = null): Request {
        val builder = Request.Builder().url(url).header("User-Agent", YAHOO_USER_AGENT)
        if (cookie != null) builder.header("Cookie", cookie)
        return builder.build()
    }

    companion object {
        const val YAHOO_COOKIE_URL_NAME = "yahooCookieUrl"
        private const val HTTP_TOO_MANY_REQUESTS = 429
    }
}
