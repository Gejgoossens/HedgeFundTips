package app.hedgefundtips.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.hedgefundtips.data.system.AndroidEpisodeNotifier
import app.hedgefundtips.data.system.ContentResolverTextFileReader
import app.hedgefundtips.data.system.DataStoreAlertSettings
import app.hedgefundtips.data.system.DataStoreNotificationState
import app.hedgefundtips.data.system.EpisodeNotifier
import app.hedgefundtips.data.system.TextFileReader
import app.hedgefundtips.domain.episodes.NotificationState
import app.hedgefundtips.domain.settings.AlertSettings
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SettingsStoreModule {
    /** The app's one preferences file (notification state now, settings switches later). */
    @Provides
    @Singleton
    fun providePreferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SystemModule {
    @Binds
    abstract fun bindNotifier(impl: AndroidEpisodeNotifier): EpisodeNotifier

    @Binds
    abstract fun bindNotificationState(impl: DataStoreNotificationState): NotificationState

    @Binds
    abstract fun bindAlertSettings(impl: DataStoreAlertSettings): AlertSettings

    @Binds
    abstract fun bindTextFileReader(impl: ContentResolverTextFileReader): TextFileReader
}
