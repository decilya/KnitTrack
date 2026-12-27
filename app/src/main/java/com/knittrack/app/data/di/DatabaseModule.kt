package com.knittrack.app.data.di

import com.knittrack.app.data.local.CraftCardDao
import com.knittrack.app.data.local.StarterPatternSeeder
import com.knittrack.app.data.local.DatabaseCallback

import android.content.Context
import androidx.room.Room
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.PatternDao
import com.knittrack.app.data.local.PatternRepeatDao
import com.knittrack.app.data.local.SymbolDao
import com.knittrack.app.data.local.ProjectDao
import com.knittrack.app.data.local.SessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt-модуль базы данных и её DAO. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /** База с проверками целостности и начальными данными. */
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        val starterPatterns = StarterPatternSeeder { context.getString(it) }
        return Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "knittrack_database"
        )
            .addCallback(DatabaseCallback)
            .addCallback(starterPatterns)
            .build()
    }

    /** DAO проектов. */
    @Provides
    @Singleton
    fun provideProjectDao(database: AppDatabase): ProjectDao {
        return database.projectDao()
    }

    /** DAO сессий. */
    @Provides
    @Singleton
    fun provideSessionDao(database: AppDatabase): SessionDao {
        return database.sessionDao()
    }

    /** DAO схем. */
    @Provides
    @Singleton
    fun providePatternDao(database: AppDatabase): PatternDao {
        return database.patternDao()
    }

    /** DAO символов. */
    @Provides
    @Singleton
    fun provideSymbolDao(database: AppDatabase): SymbolDao {
        return database.symbolDao()
    }

    /** DAO карточек вещей. */
    @Provides
    @Singleton
    fun provideCraftCardDao(database: AppDatabase): CraftCardDao {
        return database.craftCardDao()
    }

    /** DAO раппортов. */
    @Provides
    @Singleton
    fun providePatternRepeatDao(database: AppDatabase): PatternRepeatDao {
        return database.patternRepeatDao()
    }
}
