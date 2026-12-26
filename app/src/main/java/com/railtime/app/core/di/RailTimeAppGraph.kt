package com.railtime.app.core.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.core.designsystem.notification.NotificationType
import com.railtime.app.core.logging.ApiLogManager
import com.railtime.app.core.logging.SystemLogManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.core.time.TaipeiClockProvider
import com.railtime.app.data.local.cache.LocalFareCacheStore
import com.railtime.app.data.local.cache.LocalTimetableCacheStore
import com.railtime.app.data.local.cache.RoomFareCacheStore
import com.railtime.app.data.local.cache.RoomTimetableCacheStore
import com.railtime.app.data.local.db.RailTimeDatabase
import com.railtime.app.data.local.preferences.DataStoreTdxCredentialsRepository
import com.railtime.app.data.local.preferences.DataStoreUserPreferencesRepository
import com.railtime.app.data.network.RailNetworkInterceptor
import com.railtime.app.data.network.tdx.TdxAuthApiService
import com.railtime.app.data.network.tdx.TdxAuthInterceptor
import com.railtime.app.data.network.tdx.TdxAuthManager
import com.railtime.app.data.network.tdx.TdxTokenAuthenticator
import com.railtime.app.data.provider.thsr.ThsrApiService
import com.railtime.app.data.provider.thsr.ThsrTimetableMapper
import com.railtime.app.data.provider.thsr.ThsrWebTimetableProvider
import com.railtime.app.data.provider.tra.TdxTraApiService
import com.railtime.app.data.provider.tra.TdxTraTimetableProvider
import com.railtime.app.data.provider.tra.TraStationCatalog
import com.railtime.app.data.provider.tra.TraTimetableMapper
import com.railtime.app.data.repository.FavoriteRouteRepositoryImpl
import com.railtime.app.data.repository.TimetableRepositoryImpl
import com.railtime.app.data.repository.WidgetConfigRepositoryImpl
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.log.SystemLogLevel
import com.railtime.app.domain.model.log.SystemLogSource
import com.railtime.app.domain.provider.TransitProviderRegistry
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.TdxCredentialsRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.QueryTimetableUseCase
import com.railtime.app.feature.result.TimetableResultViewModel
import com.railtime.app.feature.search.SearchViewModel
import com.railtime.app.feature.settings.SettingsViewModel
import com.railtime.app.feature.settings.TdxConfigViewModel
import com.railtime.app.widget.WidgetAdvanceScheduler
import com.railtime.app.widget.WidgetConfigViewModel
import com.railtime.app.widget.WidgetOrchestrator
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
        private const val TDX_BASE_URL = "https://tdx.transportdata.tw/"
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

    val tdxCredentialsRepository: TdxCredentialsRepository by lazy {
        DataStoreTdxCredentialsRepository(appContext)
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
        ).addMigrations(
            RailTimeDatabase.MIGRATION_3_4,
            RailTimeDatabase.MIGRATION_4_5
        ).build()
    }

    val favoriteRouteRepository: FavoriteRouteRepository by lazy {
        FavoriteRouteRepositoryImpl(database.favoriteRouteDao(), clockProvider)
    }

    val widgetConfigRepository: WidgetConfigRepository by lazy {
        WidgetConfigRepositoryImpl(database.widgetConfigDao())
    }

    val timetableCacheStore: LocalTimetableCacheStore by lazy {
        RoomTimetableCacheStore(database.timetableCacheDao(), json)
    }

    val fareCacheStore: LocalFareCacheStore by lazy {
        RoomFareCacheStore(database.fareCacheDao(), json)
    }

    private val networkInterceptor: RailNetworkInterceptor by lazy {
        RailNetworkInterceptor(
            apiLogManager = apiLogManager,
            clockProvider = clockProvider,
            json = json,
            stationNameResolver = { op, code ->
                transitProviderRegistry.resolveStationNameByCode(op, code)
            }
        )
    }

    private val baseOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(networkInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val tdxAuthApiService: TdxAuthApiService by lazy {
        Retrofit.Builder()
            .baseUrl(TDX_BASE_URL)
            .client(baseOkHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TdxAuthApiService::class.java)
    }

    val tdxAuthManager: TdxAuthManager by lazy {
        TdxAuthManager(
            authApiService = tdxAuthApiService,
            credentialsRepository = tdxCredentialsRepository,
            clockProvider = clockProvider
        )
    }

    /** 預留供 Milestone B（台鐵 / 未來 TDX 運具）共用的自動帶 Token OkHttpClient。 */
    val tdxAuthedOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(TdxAuthInterceptor(tdxAuthManager))
            .addInterceptor(networkInterceptor)
            .authenticator(TdxTokenAuthenticator(tdxAuthManager))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val thsrApiService: ThsrApiService by lazy {
        Retrofit.Builder()
            .baseUrl(THSR_BASE_URL)
            .client(baseOkHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ThsrApiService::class.java)
    }

    private val thsrTimetableMapper: ThsrTimetableMapper by lazy { ThsrTimetableMapper() }

    private val thsrProvider: ThsrWebTimetableProvider by lazy {
        ThsrWebTimetableProvider(
            apiService = thsrApiService,
            mapper = thsrTimetableMapper,
            timetableCacheStore = timetableCacheStore,
            fareCacheStore = fareCacheStore,
            clockProvider = clockProvider
        )
    }

    private val traStationCatalog: TraStationCatalog by lazy {
        TraStationCatalog.fromAssets(appContext, json)
    }

    private val tdxTraApiService: TdxTraApiService by lazy {
        Retrofit.Builder()
            .baseUrl(TDX_BASE_URL)
            .client(tdxAuthedOkHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TdxTraApiService::class.java)
    }

    private val traTimetableMapper: TraTimetableMapper by lazy { TraTimetableMapper() }

    private val traProvider: TdxTraTimetableProvider by lazy {
        TdxTraTimetableProvider(
            apiService = tdxTraApiService,
            mapper = traTimetableMapper,
            stationCatalog = traStationCatalog,
            timetableCacheStore = timetableCacheStore,
            fareCacheStore = fareCacheStore,
            clockProvider = clockProvider
        )
    }

    val transitProviderRegistry: TransitProviderRegistry by lazy {
        TransitProviderRegistry(
            providers = mapOf(
                RailOperator.THSR to thsrProvider,
                RailOperator.TRA to traProvider
            )
        )
    }

    val timetableRepository: TimetableRepository by lazy {
        TimetableRepositoryImpl(registry = transitProviderRegistry)
    }

    val queryTimetableUseCase: QueryTimetableUseCase by lazy {
        QueryTimetableUseCase(timetableRepository)
    }

    val getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase by lazy {
        GetUpcomingWidgetTrainsUseCase(
            registry = transitProviderRegistry,
            timetableRepository = timetableRepository,
            clockProvider = clockProvider
        )
    }

    val widgetAdvanceScheduler: WidgetAdvanceScheduler by lazy {
        WidgetAdvanceScheduler(appContext)
    }

    val widgetOrchestrator: WidgetOrchestrator by lazy {
        WidgetOrchestrator(
            appContext = appContext,
            registry = transitProviderRegistry,
            widgetConfigRepository = widgetConfigRepository,
            timetableRepository = timetableRepository,
            timetableCacheStore = timetableCacheStore,
            advanceScheduler = widgetAdvanceScheduler,
            clockProvider = clockProvider
        )
    }

    // ViewModel Factories
    val searchViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                SearchViewModel(
                    registry = transitProviderRegistry,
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
                    tdxCredentialsRepository = tdxCredentialsRepository,
                    notificationController = notificationController
                )
            }
        }
    }

    val tdxConfigViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                TdxConfigViewModel(
                    credentialsRepository = tdxCredentialsRepository,
                    authManager = tdxAuthManager,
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
                    registry = transitProviderRegistry,
                    timetableRepository = timetableRepository,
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
                    registry = transitProviderRegistry,
                    widgetConfigRepository = widgetConfigRepository,
                    widgetOrchestrator = widgetOrchestrator,
                    notificationController = notificationController,
                    railLogger = systemLogManager
                )
            }
        }
}
