package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.AlertRulesDao
import com.example.data.local.AppDatabase
import com.example.data.local.CacheDao
import com.example.data.local.CodeMapDao
import com.example.data.local.RecentSearchesDao
import com.example.data.local.SavedOffersDao
import com.example.data.network.IsolatedCookieJar
import com.example.data.network.SearchCookieJar
import com.example.data.network.SearchHttpClient
import com.example.data.network.SearchNoRedirectHttpClient
import com.example.data.repository.AlertsRepositoryImpl
import com.example.data.repository.JobsRepositoryImpl
import com.example.data.repository.PreferencesRepositoryImpl
import com.example.domain.repository.AlertsRepository
import com.example.domain.repository.JobsRepository
import com.example.domain.repository.PreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @Provides
    @Singleton
    @SearchCookieJar
    fun provideSearchCookieJar(): IsolatedCookieJar = IsolatedCookieJar()

    @Provides
    @Singleton
    fun provideSharedConnectionPool(): ConnectionPool =
        // Short 30s keep-alive prevents reusing half-open TCP sockets dropped by NetScaler,
        // mobile carrier NAT, or Android Doze while still pooling bursts cleanly.
        ConnectionPool(maxIdleConnections = 5, keepAliveDuration = 30, TimeUnit.SECONDS)

    @Provides
    @Singleton
    fun provideBaseOkHttpClient(
        connectionPool: ConnectionPool
    ): OkHttpClient = OkHttpClient.Builder()
        .connectionPool(connectionPool)
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    @SearchHttpClient
    fun provideSearchOkHttpClient(
        baseClient: OkHttpClient,
        @SearchCookieJar cookieJar: IsolatedCookieJar
    ): OkHttpClient = baseClient.newBuilder()
        .cookieJar(cookieJar)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Provides
    @Singleton
    @SearchNoRedirectHttpClient
    fun provideSearchNoRedirectOkHttpClient(
        baseClient: OkHttpClient,
        @SearchCookieJar cookieJar: IsolatedCookieJar
    ): OkHttpClient = baseClient.newBuilder()
        .cookieJar(cookieJar)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "empleoec_local.db")
            .fallbackToDestructiveMigration(true)
            .build()

    @Provides
    fun provideCacheDao(db: AppDatabase): CacheDao = db.cacheDao()

    @Provides
    fun provideCodeMapDao(db: AppDatabase): CodeMapDao = db.codeMapDao()

    @Provides
    fun provideSavedOffersDao(db: AppDatabase): SavedOffersDao = db.savedOffersDao()

    @Provides
    fun provideRecentSearchesDao(db: AppDatabase): RecentSearchesDao = db.recentSearchesDao()

    @Provides
    fun provideAlertRulesDao(db: AppDatabase): AlertRulesDao = db.alertRulesDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindJobsRepository(impl: JobsRepositoryImpl): JobsRepository

    @Binds
    @Singleton
    abstract fun bindAlertsRepository(impl: AlertsRepositoryImpl): AlertsRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository
}
