package com.hadiaman.callsum.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.hadiaman.callsum.data.local.CallDao
import com.hadiaman.callsum.data.local.CallSumDatabase
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.repository.DefaultCallRepository
import com.hadiaman.callsum.data.settings.KeystoreSecretCipher
import com.hadiaman.callsum.data.settings.SecretCipher
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    abstract fun bindCallRepository(impl: DefaultCallRepository): CallRepository

    @Binds
    abstract fun bindSecretCipher(impl: KeystoreSecretCipher): SecretCipher

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): CallSumDatabase =
            Room.databaseBuilder(context, CallSumDatabase::class.java, CallSumDatabase.NAME).build()

        @Provides
        fun provideCallDao(db: CallSumDatabase): CallDao = db.callDao()

        @Provides
        @Singleton
        fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

        @Provides
        @Singleton
        fun provideClock(): Clock = Clock.systemUTC()
    }
}
