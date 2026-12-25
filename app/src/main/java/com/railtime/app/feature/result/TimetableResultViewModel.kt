package com.railtime.app.feature.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.usecase.QueryTimetableUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class TimetableFilterState(
    val hideDeparted: Boolean = false,
    val onlyDirect: Boolean = false,
    val onlyDiscounted: Boolean = false
) {
    val hasCustomFilter: Boolean
        get() = hideDeparted || onlyDirect || onlyDiscounted
}

data class TimetableResultUiState(
    val operator: RailOperator,
    val origin: Station,
    val destination: Station,
    val serviceDate: LocalDate,
    val startTime: LocalTime?,
    val querySnapshotNow: LocalDateTime,
    val highlightTrainNumber: String? = null,
    val allServices: List<TrainService> = emptyList(),
    val fares: List<FareOption> = emptyList(),
    val showNonStopStations: Boolean = true,
    val filter: TimetableFilterState = TimetableFilterState(),
    val isFavorite: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedTrainForStops: TrainService? = null,
    val autoScrollTriggerId: Long = 0L
) {
    val isToday: Boolean get() = serviceDate == querySnapshotNow.toLocalDate()
    val hasActiveFilterIndicator: Boolean get() = filter.hasCustomFilter

    val orderedFares: List<FareOption>
        get() = fares.sortedBy { it.cabin.displayOrder }

    val displayedServices: List<TrainService>
        get() = allServices.filter { train ->
            val passStartTime = if (startTime != null) {
                !train.departureDateTime.toLocalTime().isBefore(startTime)
            } else {
                true
            }
            val passDeparted = if (isToday && startTime == null && filter.hideDeparted) {
                !train.departureDateTime.isBefore(querySnapshotNow)
            } else {
                true
            }
            val passDirect = if (filter.onlyDirect) train.isDirectBetweenJourney else true
            val passDiscount = if (filter.onlyDiscounted) {
                (train.extras as? TrainExtras.Thsr)?.discounts?.isNotEmpty() == true
            } else {
                true
            }
            passStartTime && passDeparted && passDirect && passDiscount
        }

    val focusResult: TimetableFocusResult
        get() = TimetableFocusPolicy.resolveFocus(
            services = displayedServices,
            isToday = isToday,
            startTime = startTime,
            hideDeparted = filter.hideDeparted,
            referenceNow = querySnapshotNow,
            highlightTrainNumber = highlightTrainNumber
        )
}

class TimetableResultViewModel(
    private val route: AppRoute.TimetableResult,
    private val registry: TimetableProviderRegistry,
    private val queryTimetableUseCase: QueryTimetableUseCase,
    private val favoriteRouteRepository: FavoriteRouteRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    private val notificationController: NotificationController
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<TimetableResultUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        observeFavorite()
        fetchTimetable()
    }

    private fun buildInitialState(): TimetableResultUiState {
        val op = RailOperator.fromCode(route.operatorCode)
        val provider = registry.getProvider(op)
        val origin = registry.findStation(StationId(route.originStationId)) ?: provider.defaultOrigin()
        val dest = registry.findStation(StationId(route.destinationStationId)) ?: provider.defaultDestination()
        val now = clockProvider.nowDateTime()
        val date = runCatching { LocalDate.parse(route.serviceDateIso) }.getOrDefault(now.toLocalDate())
        val startTime = route.startTimeIso?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

        return TimetableResultUiState(
            operator = op,
            origin = origin,
            destination = dest,
            serviceDate = date,
            startTime = startTime,
            querySnapshotNow = now,
            highlightTrainNumber = route.highlightTrainNumber
        )
    }

    private fun observePreferences() {
        viewModelScope.launch {
            userPreferencesRepository.preferences.collect { prefs ->
                _uiState.update {
                    it.copy(showNonStopStations = prefs.showNonStopStations)
                }
            }
        }
    }

    private fun observeFavorite() {
        viewModelScope.launch {
            favoriteRouteRepository.observeFavorites().collect { favs ->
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
        fetchTimetable()
    }

    fun applyFilter(newFilter: TimetableFilterState) {
        val current = _uiState.value
        if (newFilter == current.filter) return
        _uiState.update { it.copy(filter = newFilter) }
        if (newFilter.hasCustomFilter) {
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
        _uiState.update { it.copy(selectedTrainForStops = train) }
    }

    fun dismissTrainStops() {
        _uiState.update { it.copy(selectedTrainForStops = null) }
    }

    private fun fetchTimetable() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    querySnapshotNow = clockProvider.nowDateTime()
                )
            }

            val result = queryTimetableUseCase(
                operator = state.operator,
                originId = state.origin.id,
                destinationId = state.destination.id,
                date = state.serviceDate
            )

            result.fold(
                onSuccess = { data ->
                    val highlighted = route.highlightTrainNumber?.let { targetNo ->
                        data.services.firstOrNull { it.trainNumber == targetNo }
                    }
                    _uiState.update { prev ->
                        prev.copy(
                            allServices = data.services,
                            fares = data.fares,
                            isLoading = false,
                            errorMessage = null,
                            selectedTrainForStops = highlighted,
                            autoScrollTriggerId = prev.autoScrollTriggerId + 1L
                        )
                    }
                    if (data.services.isEmpty()) {
                        notificationController.showInfo("當日無可搭乘班次")
                    }
                },
                onFailure = { error ->
                    val message = error.toRailError().userMessage
                    notificationController.showError(message)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = message
                        )
                    }
                }
            )
        }
    }
}
