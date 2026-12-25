package com.railtime.app.data.di

import android.content.Context
import androidx.room.Room
import com.railtime.app.data.local.db.ApiLogDao
import com.railtime.app.data.local.db.FavoriteRouteDao
import com.railtime.app.data.local.db.RailTimeDatabase
import com.railtime.app.data.local.db.TimetableCacheDao
import com.railtime.app.data.local.db.WidgetConfigDao
import com.railtime.app.data.local.preferences.DataStoreUserPreferencesRepository
import com.railtime.app.data.network.RailNetworkInterceptor
import com.railtime.app.data.provider.thsr.ThsrApiService
import com.railtime.app.data.provider.thsr.ThsrWebTimetableProvider
import com.railtime.app.data.repository.ApiLogRepositoryImpl
import com.railtime.app.data.repository.FavoriteRouteRepositoryImpl
import com.railtime.app.data.repository.TimetableRepositoryImpl
import com.railtime.app.data.repository.WidgetConfigRepositoryImpl
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.provider.TimetableProvider
import com.railtime.app.domain.repository.ApiLogRepository
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import dagger.Binds
import dagger.MapKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@MapKey
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class RailOperatorKey(val value: RailOperator)

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindingsModule {

    @Binds
    @Singleton
    @IntoMap
    @RailOperatorKey(RailOperator.THSR)
    abstract fun bindThsrProvider(impl: ThsrWebTimetableProvider): TimetableProvider

    @Binds
    @Singleton
    abstract fun bindTimetableRepository(impl: TimetableRepositoryImpl): TimetableRepository

    @Binds
    @Singleton
    abstract fun bindFavoriteRouteRepository(impl: FavoriteRouteRepositoryImpl): FavoriteRouteRepository

    @Binds
    @Singleton
    abstract fun bindWidgetConfigRepository(impl: WidgetConfigRepositoryImpl): WidgetConfigRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: DataStoreUserPreferencesRepository
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindApiLogRepository(impl: ApiLogRepositoryImpl): ApiLogRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DataProvidesModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(interceptor: RailNetworkInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(interceptor)
            .build()

    @Provides
    @Singleton
    fun provideThsrApiService(okHttpClient: OkHttpClient, json: Json): ThsrApiService {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl("https://www.thsrc.com.tw/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(ThsrApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RailTimeDatabase =
        Room.databaseBuilder(
            context,
            RailTimeDatabase::class.java,
            "railtime.db"
        ).build()

    @Provides
    fun provideTimetableCacheDao(db: RailTimeDatabase): TimetableCacheDao = db.timetableCacheDao()

    @Provides
    fun provideFavoriteRouteDao(db: RailTimeDatabase): FavoriteRouteDao = db.favoriteRouteDao()

    @Provides
    fun provideWidgetConfigDao(db: RailTimeDatabase): WidgetConfigDao = db.widgetConfigDao()

    @Provides
    fun provideApiLogDao(db: RailTimeDatabase): ApiLogDao = db.apiLogDao()
}
