package com.railtime.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.SearchHistoryEntry
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.provider.StationPickerStyle
import com.railtime.app.domain.provider.TransitProviderRegistry
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class SearchUiState(
    val availableOperators: List<RailOperator>,
    val selectedOperator: RailOperator,
    val stationPickerStyle: StationPickerStyle,
    val maxAdvanceDays: Int,
    val stations: List<Station>,
    val originStation: Station,
    val destinationStation: Station,
    val selectedDate: LocalDate,
    val today: LocalDate,
    val selectedTime: LocalTime?,
    val favorites: List<FavoriteRoute> = emptyList(),
    val searchHistory: List<SearchHistoryEntry> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val registry: TransitProviderRegistry,
    private val favoriteRouteRepository: FavoriteRouteRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    private val clockProvider: ClockProvider,
    private val notificationController: NotificationController
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        val selectedOpFlow = _uiState.map { it.selectedOperator }.distinctUntilChanged()

        viewModelScope.launch {
            selectedOpFlow
                .flatMapLatest { op -> favoriteRouteRepository.observeByOperator(op) }
                .collect { favs ->
                    _uiState.update { it.copy(favorites = favs) }
                }
        }

        viewModelScope.launch {
            selectedOpFlow
                .flatMapLatest { op -> searchHistoryRepository.observeByOperator(op, limit = 6) }
                .collect { history ->
                    _uiState.update { it.copy(searchHistory = history) }
                }
        }
    }

    private fun buildInitialState(): SearchUiState {
        val operators = registry.availableOperators
        val defaultOp = operators.firstOrNull() ?: RailOperator.THSR
        val provider = registry.getProvider(defaultOp)
        val descriptor = provider.descriptor
        val today = clockProvider.today()
        return SearchUiState(
            availableOperators = operators,
            selectedOperator = defaultOp,
            stationPickerStyle = descriptor.stationPickerStyle,
            maxAdvanceDays = descriptor.maxAdvanceDays,
            stations = provider.getStations(),
            originStation = provider.defaultOrigin(),
            destinationStation = provider.defaultDestination(),
            selectedDate = today,
            today = today,
            selectedTime = null
        )
    }

    fun refreshToday() {
        val today = clockProvider.today()
        _uiState.update { state ->
            val adjustedDate = if (state.selectedDate.isBefore(today)) today else state.selectedDate
            state.copy(today = today, selectedDate = adjustedDate)
        }
    }

    fun selectOperator(operator: RailOperator) {
        if (_uiState.value.selectedOperator == operator) return
        val provider = registry.getProvider(operator)
        val descriptor = provider.descriptor
        _uiState.update { state ->
            val maxDate = state.today.plusDays(descriptor.maxAdvanceDays.toLong())
            val clampedDate = if (state.selectedDate.isAfter(maxDate)) maxDate else state.selectedDate
            state.copy(
                selectedOperator = operator,
                stationPickerStyle = descriptor.stationPickerStyle,
                maxAdvanceDays = descriptor.maxAdvanceDays,
                stations = provider.getStations(),
                originStation = provider.defaultOrigin(),
                destinationStation = provider.defaultDestination(),
                selectedDate = clampedDate
            )
        }
    }

    fun selectOrigin(station: Station) {
        _uiState.update { state ->
            val newDest = if (state.destinationStation.id == station.id) state.originStation else state.destinationStation
            state.copy(originStation = station, destinationStation = newDest)
        }
    }

    fun selectDestination(station: Station) {
        _uiState.update { state ->
            val newOrigin = if (state.originStation.id == station.id) state.destinationStation else state.originStation
            state.copy(originStation = newOrigin, destinationStation = station)
        }
    }

    fun swapStations() {
        _uiState.update { state ->
            state.copy(originStation = state.destinationStation, destinationStation = state.originStation)
        }
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun selectTime(time: LocalTime) {
        _uiState.update { it.copy(selectedTime = time) }
    }

    fun clearTime() {
        _uiState.update { it.copy(selectedTime = null) }
    }

    fun buildSearchRoute(): AppRoute.TimetableResult {
        val state = _uiState.value
        viewModelScope.launch {
            searchHistoryRepository.recordSearch(
                operator = state.selectedOperator,
                originId = state.originStation.id,
                destinationId = state.destinationStation.id
            )
        }
        return AppRoute.TimetableResult(
            operatorCode = state.selectedOperator.code,
            originStationId = state.originStation.id.raw,
            destinationStationId = state.destinationStation.id.raw,
            serviceDateIso = state.selectedDate.toString(),
            startTimeIso = state.selectedTime?.toString()
        )
    }

    fun applyFavorite(favorite: FavoriteRoute) {
        applyRoute(favorite.operator, favorite.originStationId, favorite.destinationStationId)
    }

    fun applyHistory(entry: SearchHistoryEntry) {
        applyRoute(entry.operator, entry.originStationId, entry.destinationStationId)
    }

    private fun applyRoute(operator: RailOperator, originId: StationId, destinationId: StationId) {
        val origin = registry.findStation(originId) ?: return
        val destination = registry.findStation(destinationId) ?: return
        if (origin.id == destination.id) return

        val provider = registry.getProvider(operator)
        val descriptor = provider.descriptor
        _uiState.update { state ->
            if (
                state.selectedOperator == operator &&
                state.originStation.id == origin.id &&
                state.destinationStation.id == destination.id
            ) {
                return@update state
            }
            state.copy(
                selectedOperator = operator,
                stationPickerStyle = descriptor.stationPickerStyle,
                maxAdvanceDays = descriptor.maxAdvanceDays,
                stations = provider.getStations(),
                originStation = origin,
                destinationStation = destination
            )
        }
    }

    fun removeFavorite(favorite: FavoriteRoute) {
        viewModelScope.launch {
            favoriteRouteRepository.removeFavorite(
                favorite.operator,
                favorite.originStationId,
                favorite.destinationStationId
            )
            val originName = resolveStationName(favorite.originStationId)
            val destName = resolveStationName(favorite.destinationStationId)
            notificationController.showInfo("已移除常用路線（$originName → $destName）")
        }
    }

    fun clearSearchHistory() {
        val op = _uiState.value.selectedOperator
        viewModelScope.launch {
            searchHistoryRepository.clearByOperator(op)
            notificationController.showInfo("已清除${op.shortNameZh}最近查詢紀錄")
        }
    }

    fun resolveStationName(stationId: StationId): String =
        registry.findStation(stationId)?.nameZh ?: stationId.stationCode

    fun nowTime(): LocalTime = clockProvider.nowTime().withSecond(0).withNano(0)
}
