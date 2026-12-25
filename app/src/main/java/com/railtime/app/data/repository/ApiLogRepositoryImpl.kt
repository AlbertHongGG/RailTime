package com.railtime.app.data.repository

import com.railtime.app.data.local.db.ApiLogDao
import com.railtime.app.data.local.db.ApiLogEntity
import com.railtime.app.domain.model.ApiLogEntry
import com.railtime.app.domain.repository.ApiLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ApiLogRepositoryImpl(
    private val dao: ApiLogDao
) : ApiLogRepository {

    override fun observeLogs(): Flow<List<ApiLogEntry>> = dao.observeLatest().map { list ->
        list.map {
            ApiLogEntry(
                id = it.id,
                timestampMillis = it.timestampMillis,
                method = it.method,
                url = it.url,
                statusCode = it.statusCode,
                durationMs = it.durationMs,
                requestSummary = it.requestSummary,
                responseSummary = it.responseSummary,
                isSuccess = it.isSuccess
            )
        }
    }

    override suspend fun record(entry: ApiLogEntry) {
        dao.insert(
            ApiLogEntity(
                timestampMillis = entry.timestampMillis,
                method = entry.method,
                url = entry.url,
                statusCode = entry.statusCode,
                durationMs = entry.durationMs,
                requestSummary = entry.requestSummary,
                responseSummary = entry.responseSummary,
                isSuccess = entry.isSuccess
            )
        )
        dao.trimOldLogs()
    }

    override suspend fun clearAll() = dao.clearAll()
}
