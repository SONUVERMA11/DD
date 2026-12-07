package com.sonu.dd.di

import android.content.Context
import androidx.room.Room
import com.sonu.dd.core.data.datastore.DDPreferences
import com.sonu.dd.core.data.db.DDDatabase
import com.sonu.dd.core.data.db.DownloadDao
import com.sonu.dd.core.data.db.LibraryDao
import com.sonu.dd.core.data.db.SearchCacheDao
import com.sonu.dd.core.data.db.SearchHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import com.sonu.dd.BuildConfig
import com.sonu.dd.core.network.DynamicProxySelector
import com.sonu.dd.core.network.NetworkConfig
import com.sonu.dd.core.network.SmartDns
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import java.io.File
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DDDatabase {
        return Room.databaseBuilder(
            context,
            DDDatabase::class.java,
            "dd_database"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideSearchCacheDao(db: DDDatabase): SearchCacheDao = db.searchCacheDao()

    @Provides
    fun provideDownloadDao(db: DDDatabase): DownloadDao = db.downloadDao()

    @Provides
    fun provideLibraryDao(db: DDDatabase): LibraryDao = db.libraryDao()

    @Provides
    fun provideSearchHistoryDao(db: DDDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val bootstrap = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
        return bootstrap.newBuilder()
            .dns(SmartDns(bootstrap))
            .proxySelector(DynamicProxySelector())
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .dispatcher(Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 8 })
            .cache(Cache(File(context.cacheDir, "http"), 20L * 1024 * 1024))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request()
                val builder = req.newBuilder()
                if (req.header("User-Agent") == null) builder.header("User-Agent", NetworkConfig.USER_AGENT)
                if (req.header("Accept-Language") == null) builder.header("Accept-Language", "en-US,en;q=0.9")
                chain.proceed(builder.build())
            }
            .apply {
                if (BuildConfig.DEBUG) addInterceptor(HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                })
            }
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://yts.mx/api/v2/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun providePreferences(@ApplicationContext context: Context): DDPreferences {
        return DDPreferences(context)
    }
}
