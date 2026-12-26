package com.railtime.app.feature.result

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.FilterContext
import com.railtime.app.domain.provider.FilterOptionSpec
import com.railtime.app.domain.provider.TransitFilterCriteria
import com.railtime.app.domain.provider.TransitProviderRegistry
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.usecase.QueryTimetableUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Immutable
data class TimetableResultUiState(
    val operator: RailOperator,
    val origin: Station,
    val destination: Station,
    val serviceDate: LocalDate,
    val startTime: LocalTime?,
    val querySnapshotNow: LocalDateTime,
    val highlightTrainNumber: String? = null,
    val displayItems: List<TrainCardUiModel> = emptyList(),
    val orderedFares: List<FareOption> = emptyList(),
    val preferredFareTierId: String = "STANDARD",
    val initialScrollIndex: Int? = null,
    val showNonStopStations: Boolean = true,
    val supportsNonStopStations: Boolean = true,
    val filterSpecs: List<FilterOptionSpec> = emptyList(),
    val filterCriteria: TransitFilterCriteria = TransitFilterCriteria(),
    val defaultFilterCriteria: TransitFilterCriteria = TransitFilterCriteria(),
    val isFavorite: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val needsCredentialsSetup: Boolean = false,
    val selectedTrainDetail: TrainDetail? = null,
    val isLoadingTrainDetail: Boolean = false,
    val autoScrollTriggerId: Long = 0L
) {
    val isToday: Boolean get() = serviceDate == querySnapshotNow.toLocalDate()
    val hasActiveFilterIndicator: Boolean
        get() = filterCriteria.isCustomComparedTo(defaultFilterCriteria)
    val displayFare: FareOption?
        get() = orderedFares.firstOrNull { it.tierId == preferredFareTierId } ?: orderedFares.firstOrNull()
}

private data class ComputedDisplaySnapshot(
    val items: List<TrainCardUiModel>,
    val initialScrollIndex: Int?
)

class TimetableResultViewModel(
    private val route: AppRoute.TimetableResult,
    private val registry: TransitProviderRegistry,
    private val timetableRepository: TimetableRepository,
    private val queryTimetableUseCase: QueryTimetableUseCase,
    private val favoriteRouteRepository: FavoriteRouteRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    private val notificationController: NotificationController
) : ViewModel() {

    private var cachedRawServices: List<TrainService> = emptyList()

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<TimetableResultUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        observeFavorite()
        fetchTimetable(forceRefresh = false)
    }

    private fun buildInitialState(): TimetableResultUiState {
        val op = RailOperator.fromCode(route.operatorCode)
        val provider = registry.getProvider(op)
        val origin = registry.findStation(StationId(route.originStationId)) ?: provider.defaultOrigin()
        val dest = registry.findStation(StationId(route.destinationStationId)) ?: provider.defaultDestination()
        val now = clockProvider.nowDateTime()
        val date = runCatching { LocalDate.parse(route.serviceDateIso) }.getOrDefault(now.toLocalDate())
        val startTime = route.startTimeIso?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

        val filterContext = FilterContext(
            serviceDate = date,
            isToday = date == now.toLocalDate(),
            startTime = startTime,
            referenceNow = now
        )
        val specs = provider.filterPolicy.buildSpecs(filterContext)
        val defaultCriteria = provider.filterPolicy.defaultCriteria(filterContext)

        return TimetableResultUiState(
            operator = op,
            origin = origin,
            destination = dest,
            serviceDate = date,
            startTime = startTime,
            querySnapshotNow = now,
            highlightTrainNumber = route.highlightTrainNumber,
            supportsNonStopStations = provider.descriptor.supportsNonStopStations,
            filterSpecs = specs,
            filterCriteria = defaultCriteria,
            defaultFilterCriteria = defaultCriteria
        )
    }

    private fun observePreferences() {
        viewModelScope.launch {
            userPreferencesRepository.preferences.collect { prefs ->
                _uiState.update {
                    it.copy(
                        preferredFareTierId = prefs.preferredFareTierId,
                        showNonStopStations = prefs.showNonStopStations
                    )
                }
            }
        }
    }

    private fun observeFavorite() {
        viewModelScope.launch {
            favoriteRouteRepository.observeByOperator(_uiState.value.operator).collect { favs ->
                val state = _uiState.value
                val isFav = favs.any {
                    it.operator == state.operator &&
                        it.originStationId == state.origin.id &&
                        it.destinationStationId == state.destination.id
                }
                _uiState.update { it.copy(isFavorite = isFav) }
            }
        }
    }

    fun retry() {
        fetchTimetable(forceRefresh = false)
    }

    fun refresh() {
        fetchTimetable(forceRefresh = true)
    }

    fun applyFilter(newCriteria: TransitFilterCriteria) {
        val current = _uiState.value
        if (newCriteria == current.filterCriteria) return

        val snapshot = buildDisplaySnapshot(
            operator = current.operator,
            rawServices = cachedRawServices,
            serviceDate = current.serviceDate,
            startTime = current.startTime,
            criteria = newCriteria,
            referenceNow = current.querySnapshotNow,
            highlightTrainNumber = current.highlightTrainNumber
        )
        _uiState.update {
            it.copy(
                filterCriteria = newCriteria,
                displayItems = snapshot.items,
                initialScrollIndex = snapshot.initialScrollIndex
            )
        }
        if (newCriteria.isCustomComparedTo(current.defaultFilterCriteria)) {
            notificationController.showInfo("已套用篩選條件")
        } else {
            notificationController.showInfo("已重設篩選條件")
        }
    }

    fun toggleFavorite() {
        val state = _uiState.value
        val routeLabel = "${state.origin.nameZh} → ${state.destination.nameZh}"
        viewModelScope.launch {
            if (state.isFavorite) {
                favoriteRouteRepository.removeFavorite(state.operator, state.origin.id, state.destination.id)
                notificationController.showInfo("已移除常用路線（$routeLabel）")
            } else {
                favoriteRouteRepository.addFavorite(state.operator, state.origin.id, state.destination.id)
                notificationController.showSuccess("已加入常用路線（$routeLabel）")
            }
        }
    }

    fun openTrainStops(train: TrainService) {
        val needsRemoteDetail = train.operator == RailOperator.TRA && train.stops.size <= 2
        _uiState.update {
            it.copy(
                selectedTrainDetail = TrainDetail(service = train, stops = train.stops),
                isLoadingTrainDetail = needsRemoteDetail
            )
        }
        viewModelScope.launch {
            val detail = timetableRepository.getTrainDetail(train)
                .getOrElse { TrainDetail(service = train, stops = train.stops) }
            _uiState.update { current ->
                if (current.selectedTrainDetail?.service?.trainNumber == train.trainNumber) {
                    current.copy(selectedTrainDetail = detail, isLoadingTrainDetail = false)
                } else {
                    current
                }
            }
        }
    }

    fun dismissTrainStops() {
        _uiState.update { it.copy(selectedTrainDetail = null, isLoadingTrainDetail = false) }
    }

    private fun fetchTimetable(forceRefresh: Boolean) {
        val state = _uiState.value
        val showInlineRefreshing = forceRefresh && state.displayItems.isNotEmpty()
        viewModelScope.launch {
            val snapshotNow = clockProvider.nowDateTime()
            _uiState.update {
                it.copy(
                    isLoading = !showInlineRefreshing,
                    isRefreshing = showInlineRefreshing,
                    errorMessage = null,
                    needsCredentialsSetup = false,
                    querySnapshotNow = snapshotNow
                )
            }

            val result = queryTimetableUseCase(
                operator = state.operator,
                originId = state.origin.id,
                destinationId = state.destination.id,
                date = state.serviceDate,
                forceRefresh = forceRefresh
            )

            result.fold(
                onSuccess = { data ->
                    cachedRawServices = data.services
                    val currentCriteria = _uiState.value.filterCriteria
                    val (snapshot, orderedFares, highlightedDetail) = withContext(Dispatchers.Default) {
                        val computed = buildDisplaySnapshot(
                            operator = state.operator,
                            rawServices = data.services,
                            serviceDate = state.serviceDate,
                            startTime = state.startTime,
                            criteria = currentCriteria,
                            referenceNow = snapshotNow,
                            highlightTrainNumber = route.highlightTrainNumber
                        )
                        val fares = data.fares.sortedBy { it.displayOrder }
                        val targetDetail = route.highlightTrainNumber?.let { targetNo ->
                            data.services.firstOrNull { it.trainNumber == targetNo }
                                ?.let { TrainDetail(service = it, stops = it.stops) }
                        }
                        Triple(computed, fares, targetDetail)
                    }

                    _uiState.update { prev ->
                        prev.copy(
                            displayItems = snapshot.items,
                            orderedFares = orderedFares,
                            initialScrollIndex = snapshot.initialScrollIndex,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            needsCredentialsSetup = false,
                            selectedTrainDetail = highlightedDetail,
                            autoScrollTriggerId = prev.autoScrollTriggerId + 1L
                        )
                    }

                    // 若班表本身不含票價（例如未來的台鐵 Provider），背景獨立拉取長效快取票價
                    if (orderedFares.isEmpty() && registry.getDescriptor(state.operator).supportsFares) {
                        fetchFaresAsync(state, forceRefresh)
                    }

                    if (forceRefresh) {
                        notificationController.showSuccess("已更新最新時刻表")
                    } else if (data.services.isEmpty()) {
                        notificationController.showInfo("當日無可搭乘班次")
                    }
                },
                onFailure = { error ->
                    val railError = error.toRailError()
                    val message = railError.userMessage
                    notificationController.showError(message)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = message,
                            needsCredentialsSetup = railError is RailError.CredentialsMissing ||
                                railError is RailError.AuthFailed
                        )
                    }
                }
            )
        }
    }

    private fun fetchFaresAsync(state: TimetableResultUiState, forceRefresh: Boolean) {
        viewModelScope.launch {
            timetableRepository.getFares(
                operator = state.operator,
                originId = state.origin.id,
                destinationId = state.destination.id,
                date = state.serviceDate,
                forceRefresh = forceRefresh
            ).onSuccess { fares ->
                if (fares.isNotEmpty()) {
                    _uiState.update { it.copy(orderedFares = fares.sortedBy { f -> f.displayOrder }) }
                }
            }
        }
    }

    private fun buildDisplaySnapshot(
        operator: RailOperator,
        rawServices: List<TrainService>,
        serviceDate: LocalDate,
        startTime: LocalTime?,
        criteria: TransitFilterCriteria,
        referenceNow: LocalDateTime,
        highlightTrainNumber: String?
    ): ComputedDisplaySnapshot {
        val isToday = serviceDate == referenceNow.toLocalDate()
        val filterContext = FilterContext(
            serviceDate = serviceDate,
            isToday = isToday,
            startTime = startTime,
            referenceNow = referenceNow
        )
        val filtered = registry.getProvider(operator).filterPolicy.apply(
            services = rawServices,
            criteria = criteria,
            context = filterContext
        )
        val hideDeparted = criteria.toggleValue("hide_departed", false)

        val focus = TimetableFocusPolicy.resolveFocus(
            services = filtered,
            isToday = isToday,
            startTime = startTime,
            hideDeparted = hideDeparted,
            referenceNow = referenceNow,
            highlightTrainNumber = highlightTrainNumber
        )

        val models = filtered.mapIndexed { index, train ->
            TrainCardUiModel.from(
                train = train,
                isToday = isToday,
                referenceNow = referenceNow,
                isNextUpcoming = focus.nextUpcomingIndex == index
            )
        }

        return ComputedDisplaySnapshot(
            items = models,
            initialScrollIndex = focus.initialScrollIndex
        )
    }
}
