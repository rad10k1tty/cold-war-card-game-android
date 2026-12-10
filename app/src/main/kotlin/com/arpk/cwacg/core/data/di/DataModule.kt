package com.arpk.cwacg.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.arpk.cwacg.core.data.db.AppDatabase
import com.arpk.cwacg.core.data.db.MatchDao
import com.arpk.cwacg.core.data.repo.AssetCatalogRepository
import com.arpk.cwacg.core.data.repo.DataStoreSettingsRepository
import com.arpk.cwacg.core.data.repo.RoomMatchRepository
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.DefaultDispatcher
import com.arpk.cwacg.core.domain.IoDispatcher
import com.arpk.cwacg.core.domain.MatchRepository
import com.arpk.cwacg.core.domain.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun catalog(impl: AssetCatalogRepository): CatalogRepository
    @Binds abstract fun matches(impl: RoomMatchRepository): MatchRepository
    @Binds abstract fun settings(impl: DataStoreSettingsRepository): SettingsRepository
}

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides
    fun matchDao(db: AppDatabase): MatchDao = db.matchDao()

    @Provides @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @DefaultDispatcher
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
