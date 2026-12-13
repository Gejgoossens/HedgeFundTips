package app.hedgefundtips.di

import app.hedgefundtips.data.episodes.EPISODES_BASE_URL
import app.hedgefundtips.data.episodes.EpisodeRemote
import app.hedgefundtips.data.market.YAHOO_BASE_URL
import app.hedgefundtips.data.market.YAHOO_COOKIE_URL
import app.hedgefundtips.data.market.YahooMarketDataSource
import app.hedgefundtips.data.market.YahooSession
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val TIMEOUT_SECONDS = 20L

    /** Shared by data/episodes and data/market, the only two places allowed to use the network. */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    @Provides
    @Named(EpisodeRemote.EPISODES_BASE_URL_NAME)
    fun provideEpisodesBaseUrl(): HttpUrl = EPISODES_BASE_URL.toHttpUrl()

    @Provides
    @Named(YahooMarketDataSource.YAHOO_BASE_URL_NAME)
    fun provideYahooBaseUrl(): HttpUrl = YAHOO_BASE_URL.toHttpUrl()

    @Provides
    @Named(YahooSession.YAHOO_COOKIE_URL_NAME)
    fun provideYahooCookieUrl(): HttpUrl = YAHOO_COOKIE_URL.toHttpUrl()
}
