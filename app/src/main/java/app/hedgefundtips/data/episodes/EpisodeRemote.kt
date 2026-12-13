package app.hedgefundtips.data.episodes

import java.io.IOException
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Where the pipeline publishes episode files (ADR 0003). Public, read without a token. */
const val EPISODES_BASE_URL = "https://raw.githubusercontent.com/Gejgoossens/HedgeFundTips/data/"

class EpisodeRemoteException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Reads `index.json` and `episodes/<n>.json` from the `data` branch. The only network use in `data/episodes/`. */
class EpisodeRemote @Inject constructor(
    private val client: OkHttpClient,
    @Named(EPISODES_BASE_URL_NAME) private val baseUrl: HttpUrl,
) {
    internal suspend fun index(): IndexDto = get("index.json", IndexDto.serializer())

    internal suspend fun episode(number: Int): EpisodeDto = get("episodes/$number.json", EpisodeDto.serializer())

    private suspend fun <T> get(path: String, strategy: DeserializationStrategy<T>): T = withContext(Dispatchers.IO) {
        val url = baseUrl.resolve(path) ?: throw EpisodeRemoteException("Bad path $path")
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw EpisodeRemoteException("HTTP ${response.code} for $path")
            val body = response.body?.string() ?: throw EpisodeRemoteException("Empty body for $path")
            try {
                EpisodeJson.decodeFromString(strategy, body)
            } catch (e: SerializationException) {
                throw EpisodeRemoteException("Unreadable $path", e)
            } catch (e: IllegalArgumentException) {
                throw EpisodeRemoteException("Unreadable $path", e)
            }
        }
    }

    companion object {
        const val EPISODES_BASE_URL_NAME = "episodesBaseUrl"
    }
}
