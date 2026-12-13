package app.hedgefundtips.di

import app.hedgefundtips.data.market.CachedMarketRepository
import app.hedgefundtips.data.market.MarketCacheDao
import app.hedgefundtips.data.market.MarketCachePolicy
import app.hedgefundtips.data.market.YahooMarketDataSource
import app.hedgefundtips.data.portfolio.AppDatabase
import app.hedgefundtips.domain.market.MarketDataSource
import app.hedgefundtips.domain.market.MarketRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MarketModule {
    /** Swap this binding to change the market data source (ADR 0005). */
    @Binds
    abstract fun bindMarketDataSource(impl: YahooMarketDataSource): MarketDataSource

    @Binds
    @Singleton
    abstract fun bindMarketRepository(impl: CachedMarketRepository): MarketRepository

    companion object {
        @Provides
        fun provideMarketCacheDao(db: AppDatabase): MarketCacheDao = db.marketCacheDao()

        @Provides
        fun provideMarketCachePolicy(): MarketCachePolicy = MarketCachePolicy()
    }
}
