package com.railtime.app.core.logging

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.log.RailLogger
import com.railtime.app.domain.model.log.SystemLogEntry
import com.railtime.app.domain.model.log.SystemLogLevel
import com.railtime.app.domain.model.log.SystemLogRecord
import com.railtime.app.domain.model.log.SystemLogSource
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 系統通知日誌管理器：
 * 實作 [RailLogger]，將 App 內所有通知與關鍵系統事件非同步序列化為獨立 JSON 檔並即時更新 [logsFlow]。
 */
class SystemLogManager(
    logDir: File,
    preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    maxFiles: Int = DEFAULT_MAX_FILES
) : RailLogger {

    companion object {
        const val DEFAULT_MAX_FILES = 200
    }

    private val store = JsonLogFileStore(logDir, maxFiles, clockProvider.zoneId)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }
    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")
    private val displayFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val enabled = AtomicBoolean(true)

    private val _logsFlow = MutableStateFlow<List<SystemLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<SystemLogEntry>> = _logsFlow.asStateFlow()

    init {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                enabled.set(prefs.isSystemLogEnabled)
            }
        }
        reload()
    }

    override fun log(level: SystemLogLevel, source: SystemLogSource, message: String) {
        if (!enabled.get() || message.isBlank()) return
        scope.launch {
            writeSync(level, source, message)
        }
    }

    internal fun writeSync(level: SystemLogLevel, source: SystemLogSource, message: String) {
        val nowInstant = clockProvider.nowInstant()
        val localNow = LocalDateTime.ofInstant(nowInstant, clockProvider.zoneId)
        val record = SystemLogRecord(
            timestamp = localNow.format(isoFormatter),
            level = level.name,
            source = source.name,
            message = message
        )
        runCatching {
            store.write(
                tag = "${source.name}_${level.name}",
                content = json.encodeToString(record),
                instant = nowInstant
            )
            _logsFlow.value = loadAllEntries()
        }
    }

    fun reload() {
        scope.launch {
            _logsFlow.value = loadAllEntries()
        }
    }

    suspend fun delete(logId: String) = withContext(Dispatchers.IO) {
        store.delete(logId)
        _logsFlow.value = _logsFlow.value.filterNot { it.id == logId }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        store.clearAll()
        _logsFlow.value = emptyList()
    }

    private fun loadAllEntries(): List<SystemLogEntry> {
        return store.listFilesNewestFirst().mapNotNull { file ->
            runCatching {
                val record = json.decodeFromString<SystemLogRecord>(file.readText(Charsets.UTF_8))
                val parsed = runCatching { LocalDateTime.parse(record.timestamp, isoFormatter) }.getOrNull()
                val displayTime = parsed?.format(displayFormatter) ?: record.timestamp
                val millis = parsed?.atZone(clockProvider.zoneId)?.toInstant()?.toEpochMilli()
                    ?: file.lastModified()

                SystemLogEntry(
                    id = file.name,
                    level = SystemLogLevel.fromName(record.level),
                    source = SystemLogSource.fromName(record.source),
                    message = record.message,
                    displayTime = displayTime,
                    timestampMillis = millis
                )
            }.getOrNull()
        }
    }
}
