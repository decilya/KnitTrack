package com.knittrack.app.core.di
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import timber.log.Timber
import javax.inject.Singleton

/** Hilt-модуль общего DataStore настроек. */
@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    /**
     * Единственный на приложение DataStore: второй на тот же файл роняет приложение.
     * Испорченный файл заменяется пустым: иначе запись настроек и таймера отказывала бы всегда.
     */
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { error ->
                Timber.e(error, "Файл настроек испорчен, создаётся заново")
                emptyPreferences()
            }
        ) { context.preferencesDataStoreFile("settings") }
}
