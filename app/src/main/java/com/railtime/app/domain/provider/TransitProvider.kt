package com.railtime.app.domain.provider

import androidx.compose.runtime.Immutable
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 選站互動模式：讓線型少站（高鐵）與網狀多站（台鐵／捷運）各自使用最適合的獨立 UI 元件。
 */
enum class StationPickerStyle {
    LINEAR_AXIS,
    SEARCHABLE_GROUPED
}

/**
 * 運具唯讀元資料描述元（純領域物件，零 UI 相依，對齊 Mekuru ProviderDescriptor）。
 */
@Immutable
data class TransitDescriptor(
    val operator: RailOperator,
    val maxAdvanceDays: Int,
    val stationPickerStyle: StationPickerStyle,
    val supportsNonStopStations: Boolean,
    val supportsFares: Boolean,
    val requiresTdxCredentials: Boolean = false
)

@Immutable
data class FilterContext(
    val serviceDate: LocalDate,
    val isToday: Boolean,
    val startTime: LocalTime?,
    val referenceNow: LocalDateTime
)

@Immutable
data class FilterChoice(
    val id: String,
    val label: String
)

/**
 * 各運具篩選項目宣告：UI 層僅負責渲染開關或晶片群組，零運具硬編碼。
 */
@Immutable
sealed interface FilterOptionSpec {
    val id: String
    val label: String

    @Immutable
    data class Toggle(
        override val id: String,
        override val label: String,
        val defaultValue: Boolean = false
    ) : FilterOptionSpec

    @Immutable
    data class MultiChoice(
        override val id: String,
        override val label: String,
        val choices: List<FilterChoice>
    ) : FilterOptionSpec
}

@Immutable
data class TransitFilterCriteria(
    val toggles: Map<String, Boolean> = emptyMap(),
    val multiChoices: Map<String, Set<String>> = emptyMap()
) {
    fun toggleValue(id: String, default: Boolean = false): Boolean = toggles[id] ?: default
    fun selectedChoices(id: String): Set<String> = multiChoices[id].orEmpty()

    fun isCustomComparedTo(default: TransitFilterCriteria): Boolean =
        toggles != default.toggles || multiChoices != default.multiChoices
}

/**
 * 運具專屬篩選策略契約：由各 Provider 實作，上層 ViewModel 不感知具體篩選規則。
 */
interface TransitFilterPolicy {
    fun buildSpecs(context: FilterContext): List<FilterOptionSpec>
    fun defaultCriteria(context: FilterContext): TransitFilterCriteria
    fun apply(
        services: List<TrainService>,
        criteria: TransitFilterCriteria,
        context: FilterContext
    ): List<TrainService>
}

/**
 * 所有軌道運具（高鐵、台鐵、未來捷運）統一實作的標準契約（對齊 Mekuru IComicProvider）。
 * 上層系統僅透過此介面索取資料，完全不關心內部 API 數量、認證細節或快取策略。
 */
interface TransitProvider {
    val descriptor: TransitDescriptor
    val filterPolicy: TransitFilterPolicy

    val operator: RailOperator get() = descriptor.operator

    fun getStations(): List<Station>
    fun defaultOrigin(): Station
    fun defaultDestination(): Station

    suspend fun getDailyTimetable(
        origin: Station,
        destination: Station,
        date: LocalDate,
        forceRefresh: Boolean = false
    ): Result<DailyTimetable>

    suspend fun getTrainDetail(
        service: TrainService
    ): Result<TrainDetail>

    suspend fun getFares(
        origin: Station,
        destination: Station,
        date: LocalDate,
        forceRefresh: Boolean = false
    ): Result<List<FareOption>>
}

/**
 * 運具提供者註冊中心（對齊 Mekuru ProviderRegistry），隔離上層與特定運具實作。
 */
class TransitProviderRegistry(
    private val providers: Map<RailOperator, TransitProvider>
) {
    val availableOperators: List<RailOperator>
        get() = RailOperator.entries.filter { it in providers }

    fun findProvider(operator: RailOperator): TransitProvider? = providers[operator]

    fun getProvider(operator: RailOperator): TransitProvider =
        providers[operator] ?: error("No TransitProvider registered for operator: $operator")

    fun getDescriptor(operator: RailOperator): TransitDescriptor =
        getProvider(operator).descriptor

    fun getStations(operator: RailOperator): List<Station> =
        getProvider(operator).getStations()

    fun findStation(stationId: StationId): Station? {
        val op = RailOperator.fromCode(stationId.operatorCode)
        return providers[op]?.getStations()?.firstOrNull { it.id == stationId }
    }

    fun resolveStationNameByCode(operator: RailOperator, code: String): String? =
        providers[operator]?.getStations()?.firstOrNull {
            it.code.equals(code, ignoreCase = true) || it.stationNo == code
        }?.nameZh
}
