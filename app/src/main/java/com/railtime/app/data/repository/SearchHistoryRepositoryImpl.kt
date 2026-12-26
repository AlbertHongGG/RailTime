package com.railtime.app.data.repository

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.db.SearchHistoryDao
import com.railtime.app.data.local.db.SearchHistoryEntity
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.SearchHistoryEntry
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SearchHistoryRepositoryImpl(
    private val dao: SearchHistoryDao,
    private val clockProvider: ClockProvider
) : SearchHistoryRepository {

    override fun observeByOperator(operator: RailOperator, limit: Int): Flow<List<SearchHistoryEntry>> =
        dao.observeByOperator(operator.code, limit).map { list ->
            list.map {
                SearchHistoryEntry(
                    id = it.id,
                    operator = RailOperator.fromCode(it.operatorCode),
                    originStationId = StationId(it.originStationId),
                    destinationStationId = StationId(it.destinationStationId),
                    lastSearchedAtEpochMillis = it.lastSearchedAtEpochMillis
                )
            }
        }

    override suspend fun recordSearch(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId
    ) {
        if (originId == destinationId) return
        dao.upsert(
            SearchHistoryEntity(
                operatorCode = operator.code,
                originStationId = originId.raw,
                destinationStationId = destinationId.raw,
                lastSearchedAtEpochMillis = clockProvider.nowInstant().toEpochMilli()
            )
        )
    }

    override suspend fun removeById(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun clearByOperator(operator: RailOperator) {
        dao.clearByOperator(operator.code)
    }
}
