package com.railtime.app.data.repository

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.db.FavoriteRouteDao
import com.railtime.app.data.local.db.FavoriteRouteEntity
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.repository.FavoriteRouteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FavoriteRouteRepositoryImpl(
    private val dao: FavoriteRouteDao,
    private val clockProvider: ClockProvider
) : FavoriteRouteRepository {

    override fun observeFavorites(): Flow<List<FavoriteRoute>> = dao.observeAll().map { list ->
        list.map {
            FavoriteRoute(
                id = it.id,
                operator = RailOperator.fromCode(it.operatorCode),
                originStationId = StationId(it.originStationId),
                destinationStationId = StationId(it.destinationStationId),
                createdAtEpochMillis = it.createdAtEpochMillis
            )
        }
    }

    override suspend fun addFavorite(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId
    ) {
        dao.insert(
            FavoriteRouteEntity(
                operatorCode = operator.code,
                originStationId = originId.raw,
                destinationStationId = destinationId.raw,
                createdAtEpochMillis = clockProvider.nowInstant().toEpochMilli()
            )
        )
    }

    override suspend fun removeFavorite(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId
    ) {
        dao.deleteByRoute(operator.code, originId.raw, destinationId.raw)
    }

    override suspend fun removeFavoriteById(id: Long) {
        dao.deleteById(id)
    }
}
