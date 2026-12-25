package com.knittrack.app.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier
import javax.inject.Singleton

/** Квалификатор диспетчера ввода-вывода. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Hilt-модуль диспетчеров корутин. */
@Module
@InstallIn(SingletonComponent::class)
object DispatchersModule {
    
    /** Диспетчер ввода-вывода; в тестах подменяется. */
    @Provides
    @IoDispatcher
    @Singleton
    fun providesIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}
