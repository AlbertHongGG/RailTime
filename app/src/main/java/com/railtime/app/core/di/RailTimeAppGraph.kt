package com.railtime.app.core.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.core.designsystem.notification.NotificationType
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.logging.ApiLogManager
import com.railtime.app.core.logging.SystemLogManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.core.time.TaipeiClockProvider
import com.railtime.app.data.local.db.RailTimeDatabase
import com.railtime.app.data.local.preferences.DataStoreUserPreferencesRepository
import com.railtime.app.data.network.RailNetworkInterceptor
import com.railtime.app.data.provider.thsr.ThsrApiService
import com.railtime.app.data.provider.thsr.ThsrTimetableMapper
import com.railtime.app.data.provider.thsr.ThsrWebTimetableProvider
import com.railtime.app.data.repository.FavoriteRouteRepositoryImpl
import com.railtime.app.data.repository.TimetableRepositoryImpl
import com.railtime.app.data.repository.WidgetConfigRepositoryImpl
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.log.SystemLogLevel
import com.railtime.app.domain.model.log.SystemLogSource
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.QueryTimetableUseCase
import com.railtime.app.feature.result.TimetableResultViewModel
import com.railtime.app.feature.search.SearchViewModel
import com.railtime.app.feature.settings.SettingsViewModel
import com.railtime.app.widget.WidgetAdvanceScheduler
import com.railtime.app.widget.WidgetConfigViewModel
import com.railtime.app.widget.WidgetOrchestrator
import com.railtime.app.widget.WidgetScheduleStore
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class RailTimeAppGraph(
    private val appContext: Context
) {
    companion object {
        private const val THSR_BASE_URL = "https://www.thsrc.com.tw/"
    }

    val clockProvider: ClockProvider by lazy { TaipeiClockProvider() }

    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext)
    }

    val systemLogManager: SystemLogManager by lazy {
        SystemLogManager(
            logDir = File(appContext.filesDir, "logs/system"),
            preferencesRepository = userPreferencesRepository,
            clockProvider = clockProvider
        )
    }

    val apiLogManager: ApiLogManager by lazy {
        ApiLogManager(
            logDir = File(appContext.filesDir, "logs/api"),
            preferencesRepository = userPreferencesRepository,
            clockProvider = clockProvider
        )
    }

    val notificationController: NotificationController by lazy {
        NotificationController().also { controller ->
            controller.addListener { type, message ->
                val level = when (type) {
                    NotificationType.INFO -> SystemLogLevel.INFO
                    NotificationType.SUCCESS -> SystemLogLevel.SUCCESS
                    NotificationType.WARNING -> SystemLogLevel.WARNING
                    NotificationType.ERROR -> SystemLogLevel.ERROR
                }
                systemLogManager.log(level, SystemLogSource.TOAST, message)
            }
        }
    }

    private val database: RailTimeDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            RailTimeDatabase::class.java,
            "railtime.db"
        ).fallbackToDestructiveMigration().build()
    }

    val favoriteRouteRepository: FavoriteRouteRepository by lazy {
        FavoriteRouteRepositoryImpl(database.favoriteRouteDao(), clockProvider)
    }

    val widgetConfigRepository: WidgetConfigRepository by lazy {
        WidgetConfigRepositoryImpl(database.widgetConfigDao())
    }

    private val networkInterceptor: RailNetworkInterceptor by lazy {
        RailNetworkInterceptor(
            apiLogManager = apiLogManager,
            clockProvider = clockProvider,
            json = json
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
            mapper = thsrTimetableMapper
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

    val timetableRepository: TimetableRepository by lazy {
        TimetableRepositoryImpl(registry = timetableProviderRegistry)
    }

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

    val widgetScheduleStore: WidgetScheduleStore by lazy {
        WidgetScheduleStore(File(appContext.filesDir, "widget_schedules"))
    }

    val widgetAdvanceScheduler: WidgetAdvanceScheduler by lazy {
        WidgetAdvanceScheduler(appContext)
    }

    val widgetOrchestrator: WidgetOrchestrator by lazy {
        WidgetOrchestrator(
            appContext = appContext,
            registry = timetableProviderRegistry,
            widgetConfigRepository = widgetConfigRepository,
            timetableRepository = timetableRepository,
            scheduleStore = widgetScheduleStore,
            advanceScheduler = widgetAdvanceScheduler,
            clockProvider = clockProvider
        )
    }

    // ViewModel Factories
    val searchViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                SearchViewModel(
                    registry = timetableProviderRegistry,
                    favoriteRouteRepository = favoriteRouteRepository,
                    clockProvider = clockProvider,
                    notificationController = notificationController
                )
            }
        }
    }

    val settingsViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                SettingsViewModel(
                    preferencesRepository = userPreferencesRepository,
                    notificationController = notificationController
                )
            }
        }
    }

    fun timetableResultViewModelFactory(route: AppRoute.TimetableResult): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                TimetableResultViewModel(
                    route = route,
                    registry = timetableProviderRegistry,
                    queryTimetableUseCase = queryTimetableUseCase,
                    favoriteRouteRepository = favoriteRouteRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    clockProvider = clockProvider,
                    notificationController = notificationController
                )
            }
        }

    fun widgetConfigViewModelFactory(appWidgetId: Int): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                WidgetConfigViewModel(
                    appWidgetId = appWidgetId,
                    registry = timetableProviderRegistry,
                    widgetConfigRepository = widgetConfigRepository,
                    widgetOrchestrator = widgetOrchestrator,
                    notificationController = notificationController,
                    railLogger = systemLogManager
                )
            }
        }
}
