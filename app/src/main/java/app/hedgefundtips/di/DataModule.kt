package app.hedgefundtips.di

import android.content.Context
import androidx.room.Room
import app.hedgefundtips.data.episodes.EpisodeDao
import app.hedgefundtips.data.episodes.RoomEpisodeRepository
import app.hedgefundtips.data.portfolio.AppDatabase
import app.hedgefundtips.data.portfolio.Migrations
import app.hedgefundtips.data.portfolio.PositionDao
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.data.portfolio.RoomPositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "hedgefundtips.db")
            .addMigrations(
                Migrations.MIGRATION_1_2,
                Migrations.MIGRATION_2_3,
                Migrations.MIGRATION_3_4,
                Migrations.MIGRATION_4_5,
            )
            .build()

    @Provides
    fun providePositionDao(db: AppDatabase): PositionDao = db.positionDao()

    @Provides
    fun provideEpisodeDao(db: AppDatabase): EpisodeDao = db.episodeDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindPositionRepository(impl: RoomPositionRepository): PositionRepository

    @Binds
    @Singleton
    abstract fun bindEpisodeRepository(impl: RoomEpisodeRepository): EpisodeRepository
}
