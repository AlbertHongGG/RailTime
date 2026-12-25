package com.railtime.app.core.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.railtime.app.core.designsystem.component.ToastController
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.core.time.TaipeiClockProvider
import com.railtime.app.data.local.cache.TimetableCacheSerializer
import com.railtime.app.data.local.db.RailTimeDatabase
import com.railtime.app.data.local.preferences.DataStoreUserPreferencesRepository
import com.railtime.app.data.network.RailNetworkInterceptor
import com.railtime.app.data.provider.thsr.ThsrApiService
import com.railtime.app.data.provider.thsr.ThsrTimetableMapper
import com.railtime.app.data.provider.thsr.ThsrWebTimetableProvider
import com.railtime.app.data.repository.ApiLogRepositoryImpl
import com.railtime.app.data.repository.FavoriteRouteRepositoryImpl
import com.railtime.app.data.repository.TimetableRepositoryImpl
import com.railtime.app.data.repository.WidgetConfigRepositoryImpl
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.ApiLogRepository
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.QueryTimetableUseCase
import com.railtime.app.domain.usecase.SwapWidgetDirectionUseCase
import com.railtime.app.feature.settings.SettingsViewModel
import com.railtime.app.feature.timetable.TimetableViewModel
import com.railtime.app.feature.widgetmanager.WidgetManagerViewModel
import com.railtime.app.widget.WidgetConfigViewModel
import com.railtime.app.widget.WidgetOrchestrator
import com.railtime.app.widget.WidgetScheduler
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 純 Kotlin 編譯期強型別依賴圖（零反射、零 ASM 位元組碼魔改、零靜態全域單例）。
 * 未來 Phase 6 接入台鐵時，僅需在 [timetableProviderRegistry] 註冊 TraTimetableProvider 即可全站生效。
 */
class RailTimeAppGraph(
    private val appContext: Context
) {
    companion object {
        private const val THSR_BASE_URL = "https://www.thsrc.com.tw/"
    }

    // Core
    val clockProvider: ClockProvider by lazy { TaipeiClockProvider() }

    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
    }

    val toastController: ToastController by lazy { ToastController() }

    // Local persistence
    private val database: RailTimeDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            RailTimeDatabase::class.java,
            "railtime.db"
        ).fallbackToDestructiveMigration().build()
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext)
    }

    val apiLogRepository: ApiLogRepository by lazy {
        ApiLogRepositoryImpl(database.apiLogDao())
    }

    val favoriteRouteRepository: FavoriteRouteRepository by lazy {
        FavoriteRouteRepositoryImpl(database.favoriteRouteDao(), clockProvider)
    }

    val widgetConfigRepository: WidgetConfigRepository by lazy {
        WidgetConfigRepositoryImpl(database.widgetConfigDao())
    }

    // Networking & Rail Providers
    private val networkInterceptor: RailNetworkInterceptor by lazy {
        RailNetworkInterceptor(
            preferencesRepository = userPreferencesRepository,
            apiLogRepository = apiLogRepository,
            clockProvider = clockProvider
        )
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(networkInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val thsrApiService: ThsrApiService by lazy {
        Retrofit.Builder()
            .baseUrl(THSR_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ThsrApiService::class.java)
    }

    private val thsrTimetableMapper: ThsrTimetableMapper by lazy { ThsrTimetableMapper() }

    private val thsrProvider: ThsrWebTimetableProvider by lazy {
        ThsrWebTimetableProvider(
            apiService = thsrApiService,
            mapper = thsrTimetableMapper,
            clockProvider = clockProvider
        )
    }

    val timetableProviderRegistry: TimetableProviderRegistry by lazy {
        TimetableProviderRegistry(
            providers = mapOf(
                RailOperator.THSR to thsrProvider
                // Phase 6: RailOperator.TRA to traProvider
            )
        )
    }

    private val cacheSerializer: TimetableCacheSerializer by lazy {
        TimetableCacheSerializer(json)
    }

    val timetableRepository: TimetableRepository by lazy {
        TimetableRepositoryImpl(
            registry = timetableProviderRegistry,
            cacheDao = database.timetableCacheDao(),
            cacheSerializer = cacheSerializer,
            clockProvider = clockProvider
        )
    }

    // UseCases
    val queryTimetableUseCase: QueryTimetableUseCase by lazy {
        QueryTimetableUseCase(timetableRepository)
    }

    val getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase by lazy {
        GetUpcomingWidgetTrainsUseCase(
            registry = timetableProviderRegistry,
            timetableRepository = timetableRepository,
            clockProvider = clockProvider
        )
    }

    val swapWidgetDirectionUseCase: SwapWidgetDirectionUseCase by lazy {
        SwapWidgetDirectionUseCase(widgetConfigRepository)
    }

    // Widget Engine
    val widgetScheduler: WidgetScheduler by lazy {
        WidgetScheduler(appContext)
    }

    val widgetOrchestrator: WidgetOrchestrator by lazy {
        WidgetOrchestrator(
            appContext = appContext,
            registry = timetableProviderRegistry,
            widgetConfigRepository = widgetConfigRepository,
            userPreferencesRepository = userPreferencesRepository,
            getUpcomingWidgetTrainsUseCase = getUpcomingWidgetTrainsUseCase,
            swapWidgetDirectionUseCase = swapWidgetDirectionUseCase,
            widgetScheduler = widgetScheduler
        )
    }

    // ViewModel Factories (Official AndroidX viewModelFactory, zero reflection)
    val timetableViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                TimetableViewModel(
                    registry = timetableProviderRegistry,
                    queryTimetableUseCase = queryTimetableUseCase,
                    favoriteRouteRepository = favoriteRouteRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    clockProvider = clockProvider,
                    toastController = toastController
                )
            }
        }
    }

    val widgetManagerViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                WidgetManagerViewModel(
                    widgetConfigRepository = widgetConfigRepository,
                    registry = timetableProviderRegistry,
                    widgetOrchestrator = widgetOrchestrator,
                    widgetScheduler = widgetScheduler,
                    toastController = toastController
                )
            }
        }
    }

    val settingsViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                SettingsViewModel(
                    preferencesRepository = userPreferencesRepository,
                    timetableRepository = timetableRepository,
                    apiLogRepository = apiLogRepository,
                    widgetScheduler = widgetScheduler,
                    toastController = toastController
                )
            }
        }
    }

    fun widgetConfigViewModelFactory(appWidgetId: Int): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                WidgetConfigViewModel(
                    appWidgetId = appWidgetId,
                    registry = timetableProviderRegistry,
                    widgetConfigRepository = widgetConfigRepository,
                    widgetOrchestrator = widgetOrchestrator
                )
            }
        }
}
