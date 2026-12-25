package com.railtime.app.feature.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.component.ToastController
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.FavoriteRoute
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class TimetableUiState(
    val availableOperators: List<RailOperator>,
    val selectedOperator: RailOperator,
    val stations: List<Station>,
    val originStation: Station?,
    val destinationStation: Station?,
    val selectedDate: LocalDate,
    val selectedTime: LocalTime,
    val nowDateTime: LocalDateTime,
    val useTimeFilter: Boolean = false,
    val hideDeparted: Boolean = true,
    val onlyDiscounted: Boolean = false,
    val onlyDirect: Boolean = false,
    val allServices: List<TrainService> = emptyList(),
    val fares: List<FareOption> = emptyList(),
    val fetchedAt: Instant? = null,
    val isFromCache: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val favorites: List<FavoriteRoute> = emptyList(),
    val isCurrentRouteFavorite: Boolean = false,
    val showNonStopStationsByDefault: Boolean = true,
    val autoScrollToNextTrain: Boolean = true,
    val selectedTrainForStops: TrainService? = null
) {
    val isToday: Boolean get() = selectedDate == nowDateTime.toLocalDate()

    val displayedServices: List<TrainService>
        get() = allServices.filter { train ->
            val passDeparted = if (isToday && hideDeparted && !useTimeFilter) {
                !train.departureDateTime.isBefore(nowDateTime)
            } else {
                true
            }
            val passTimeFilter = if (useTimeFilter) {
                !train.departureDateTime.toLocalTime().isBefore(selectedTime)
            } else {
                true
            }
            val passDiscount = if (onlyDiscounted) {
                (train.extras as? TrainExtras.Thsr)?.discounts?.isNotEmpty() == true
            } else {
                true
            }
            val passDirect = if (onlyDirect) {
                train.isDirectBetweenJourney
            } else {
                true
            }
            passDeparted && passTimeFilter && passDiscount && passDirect
        }

    val nextUpcomingTrainIndex: Int
        get() = displayedServices.indexOfFirst { !it.departureDateTime.isBefore(nowDateTime) }
            .takeIf { it >= 0 } ?: 0
}

class TimetableViewModel(
    private val registry: TimetableProviderRegistry,
    private val queryTimetableUseCase: QueryTimetableUseCase,
    private val favoriteRouteRepository: FavoriteRouteRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    private val toastController: ToastController
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<TimetableUiState> = _uiState.asStateFlow()

    private var fetchJob: Job? = null
    private var pendingDeepLinkTrainNumber: String? = null

    init {
        observeFavorites()
        observePreferences()
        startClockTicker()
        loadTimetable(forceRefresh = false)
    }

    private fun buildInitialState(): TimetableUiState {
        val operators = registry.availableOperators
        val defaultOp = operators.firstOrNull() ?: RailOperator.THSR
        val provider = registry.getProvider(defaultOp)
        val now = clockProvider.nowDateTime()
        return TimetableUiState(
            availableOperators = operators,
            selectedOperator = defaultOp,
            stations = provider.getStations(),
            originStation = provider.defaultOrigin(),
            destinationStation = provider.defaultDestination(),
            selectedDate = now.toLocalDate(),
            selectedTime = now.toLocalTime().withSecond(0).withNano(0),
            nowDateTime = now
        )
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                refreshClock()
            }
        }
    }

    fun refreshClock() {
        val now = clockProvider.nowDateTime()
        val previousDate = _uiState.value.nowDateTime.toLocalDate()
        val currentSelectedDate = _uiState.value.selectedDate
        val crossedMidnightWhileOnToday = currentSelectedDate == previousDate &&
            now.toLocalDate().isAfter(previousDate)

        _uiState.update { state ->
            state.copy(
                nowDateTime = now,
                selectedDate = if (crossedMidnightWhileOnToday) now.toLocalDate() else state.selectedDate
            )
        }
        if (crossedMidnightWhileOnToday) {
            loadTimetable(forceRefresh = false)
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            favoriteRouteRepository.observeFavorites().collect { favs ->
                _uiState.update { state ->
                    val isFav = favs.any {
                        it.operator == state.selectedOperator &&
                            it.originStationId == state.originStation?.id &&
                            it.destinationStationId == state.destinationStation?.id
                    }
                    state.copy(favorites = favs, isCurrentRouteFavorite = isFav)
                }
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            userPreferencesRepository.preferences.collect { prefs ->
                _uiState.update {
                    it.copy(
                        showNonStopStationsByDefault = prefs.showNonStopStationsByDefault,
                        autoScrollToNextTrain = prefs.autoScrollToNextTrain
                    )
                }
            }
        }
    }

    fun selectOperator(operator: RailOperator) {
        if (_uiState.value.selectedOperator == operator) return
        val provider = registry.getProvider(operator)
        _uiState.update {
            it.copy(
                selectedOperator = operator,
                stations = provider.getStations(),
                originStation = provider.defaultOrigin(),
                destinationStation = provider.defaultDestination(),
                selectedTrainForStops = null
            )
        }
        syncFavoriteFlag()
        loadTimetable(forceRefresh = false)
    }

    fun selectOrigin(station: Station) {
        val current = _uiState.value
        val newDest = if (current.destinationStation?.id == station.id) {
            current.originStation
        } else {
            current.destinationStation
        }
        _uiState.update {
            it.copy(originStation = station, destinationStation = newDest, selectedTrainForStops = null)
        }
        syncFavoriteFlag()
        loadTimetable(forceRefresh = false)
    }

    fun selectDestination(station: Station) {
        val current = _uiState.value
        val newOrigin = if (current.originStation?.id == station.id) {
            current.destinationStation
        } else {
            current.originStation
        }
        _uiState.update {
            it.copy(originStation = newOrigin, destinationStation = station, selectedTrainForStops = null)
        }
        syncFavoriteFlag()
        loadTimetable(forceRefresh = false)
    }

    fun swapStations() {
        val current = _uiState.value
        val origin = current.originStation ?: return
        val dest = current.destinationStation ?: return
        _uiState.update {
            it.copy(originStation = dest, destinationStation = origin, selectedTrainForStops = null)
        }
        syncFavoriteFlag()
        loadTimetable(forceRefresh = false)
    }

    fun selectDate(date: LocalDate) {
        val now = clockProvider.nowDateTime()
        val isToday = date == now.toLocalDate()
        _uiState.update {
            it.copy(
                selectedDate = date,
                nowDateTime = now,
                hideDeparted = isToday,
                useTimeFilter = false,
                selectedTrainForStops = null
            )
        }
        loadTimetable(forceRefresh = false)
    }

    fun selectTimeFilter(time: LocalTime) {
        _uiState.update {
            it.copy(
                selectedTime = time,
                useTimeFilter = true,
                nowDateTime = clockProvider.nowDateTime()
            )
        }
    }

    fun clearTimeFilter() {
        val now = clockProvider.nowDateTime()
        _uiState.update {
            it.copy(
                selectedTime = now.toLocalTime().withSecond(0).withNano(0),
                useTimeFilter = false,
                nowDateTime = now
            )
        }
    }

    fun toggleHideDeparted() {
        _uiState.update {
            it.copy(
                hideDeparted = !it.hideDeparted,
                nowDateTime = clockProvider.nowDateTime()
            )
        }
    }

    fun toggleOnlyDiscounted() {
        _uiState.update { it.copy(onlyDiscounted = !it.onlyDiscounted) }
    }

    fun toggleOnlyDirect() {
        _uiState.update { it.copy(onlyDirect = !it.onlyDirect) }
    }

    fun applyFavorite(favorite: FavoriteRoute) {
        val provider = registry.getProvider(favorite.operator)
        val origin = registry.findStation(favorite.originStationId) ?: provider.defaultOrigin()
        val dest = registry.findStation(favorite.destinationStationId) ?: provider.defaultDestination()
        _uiState.update {
            it.copy(
                selectedOperator = favorite.operator,
                stations = provider.getStations(),
                originStation = origin,
                destinationStation = dest,
                selectedTrainForStops = null
            )
        }
        syncFavoriteFlag()
        loadTimetable(forceRefresh = false)
    }

    fun toggleCurrentFavorite() {
        val state = _uiState.value
        val origin = state.originStation ?: return
        val dest = state.destinationStation ?: return
        viewModelScope.launch {
            if (state.isCurrentRouteFavorite) {
                favoriteRouteRepository.removeFavorite(state.selectedOperator, origin.id, dest.id)
                toastController.showInfo("已移除常用路線 ${origin.nameZh} → ${dest.nameZh}")
            } else {
                favoriteRouteRepository.addFavorite(state.selectedOperator, origin.id, dest.id)
                toastController.showSuccess("已加入常用路線 ${origin.nameZh} → ${dest.nameZh}")
            }
        }
    }

    fun removeFavorite(favorite: FavoriteRoute) {
        viewModelScope.launch {
            favoriteRouteRepository.removeFavorite(
                favorite.operator,
                favorite.originStationId,
                favorite.destinationStationId
            )
            toastController.showInfo("已刪除常用路線")
        }
    }

    fun openTrainStops(train: TrainService) {
        _uiState.update { it.copy(selectedTrainForStops = train) }
    }

    fun dismissTrainStops() {
        _uiState.update { it.copy(selectedTrainForStops = null) }
    }

    fun refresh() {
        loadTimetable(forceRefresh = true)
    }

    fun openFromDeepLink(
        operatorCode: String,
        originIdRaw: String,
        destinationIdRaw: String,
        trainNumber: String? = null
    ) {
        val op = RailOperator.fromCode(operatorCode)
        val provider = registry.getProvider(op)
        val origin = registry.findStation(StationId(originIdRaw)) ?: provider.defaultOrigin()
        val dest = registry.findStation(StationId(destinationIdRaw)) ?: provider.defaultDestination()
        val now = clockProvider.nowDateTime()
        pendingDeepLinkTrainNumber = trainNumber

        _uiState.update {
            it.copy(
                selectedOperator = op,
                stations = provider.getStations(),
                originStation = origin,
                destinationStation = dest,
                selectedDate = now.toLocalDate(),
                nowDateTime = now,
                hideDeparted = true,
                useTimeFilter = false
            )
        }
        syncFavoriteFlag()
        loadTimetable(forceRefresh = false)
    }

    fun resolveStationName(stationId: StationId): String =
        registry.findStation(stationId)?.nameZh ?: stationId.stationCode

    private fun syncFavoriteFlag() {
        _uiState.update { state ->
            val isFav = state.favorites.any {
                it.operator == state.selectedOperator &&
                    it.originStationId == state.originStation?.id &&
                    it.destinationStationId == state.destinationStation?.id
            }
            state.copy(isCurrentRouteFavorite = isFav)
        }
    }

    private fun loadTimetable(forceRefresh: Boolean) {
        val state = _uiState.value
        val origin = state.originStation ?: return
        val dest = state.destinationStation ?: return

        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val now = clockProvider.nowDateTime()
            _uiState.update {
                it.copy(
                    isLoading = it.allServices.isEmpty() && !forceRefresh,
                    isRefreshing = forceRefresh || it.allServices.isNotEmpty(),
                    errorMessage = null,
                    nowDateTime = now
                )
            }

            val result = queryTimetableUseCase(
                operator = state.selectedOperator,
                originId = origin.id,
                destinationId = dest.id,
                date = state.selectedDate,
                forceRefresh = forceRefresh
            )

            result.fold(
                onSuccess = { data ->
                    val deepLinkedTrain = pendingDeepLinkTrainNumber?.let { targetNo ->
                        pendingDeepLinkTrainNumber = null
                        data.services.firstOrNull { it.trainNumber == targetNo }
                    }
                    _uiState.update {
                        it.copy(
                            allServices = data.services,
                            fares = data.fares,
                            fetchedAt = data.fetchedAt,
                            isFromCache = data.isFromCache,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            nowDateTime = clockProvider.nowDateTime(),
                            selectedTrainForStops = deepLinkedTrain ?: it.selectedTrainForStops
                        )
                    }
                    if (forceRefresh) {
                        toastController.showSuccess("時刻表已更新")
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.toRailError().userMessage
                        )
                    }
                }
            )
        }
    }
}
