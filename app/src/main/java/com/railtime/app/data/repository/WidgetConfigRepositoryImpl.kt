package com.railtime.app.data.repository

import com.railtime.app.data.local.db.WidgetConfigDao
import com.railtime.app.data.local.db.WidgetConfigEntity
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.domain.repository.WidgetConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WidgetConfigRepositoryImpl(
    private val dao: WidgetConfigDao
) : WidgetConfigRepository {

    override fun observeAll(): Flow<List<WidgetConfig>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<WidgetConfig> =
        dao.getAll().map { it.toDomain() }

    override suspend fun getByWidgetId(appWidgetId: Int): WidgetConfig? =
        dao.getById(appWidgetId)?.toDomain()

    override suspend fun upsert(config: WidgetConfig) {
        dao.upsert(
            WidgetConfigEntity(
                appWidgetId = config.appWidgetId,
                operatorCode = config.operator.code,
                originStationId = config.originStationId.raw,
                destinationStationId = config.destinationStationId.raw,
                displayCount = config.displayCount.coerceIn(2, 6),
                themeStyleName = config.themeStyle.name,
                showNonReservedCar = config.showNonReservedCar,
                customTitle = config.customTitle?.takeIf { it.isNotBlank() }
            )
        )
    }

    override suspend fun deleteByWidgetId(appWidgetId: Int) = dao.deleteById(appWidgetId)

    override suspend fun deleteNotIn(activeIds: Set<Int>) {
        if (activeIds.isEmpty()) {
            dao.deleteAll()
        } else {
            dao.deleteNotIn(activeIds.toList())
        }
    }

    private fun WidgetConfigEntity.toDomain() = WidgetConfig(
        appWidgetId = appWidgetId,
        operator = RailOperator.fromCode(operatorCode),
        originStationId = StationId(originStationId),
        destinationStationId = StationId(destinationStationId),
        displayCount = displayCount,
        themeStyle = WidgetThemeStyle.fromName(themeStyleName),
        showNonReservedCar = showNonReservedCar,
        customTitle = customTitle
    )
}
