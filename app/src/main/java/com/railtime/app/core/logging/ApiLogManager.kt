package com.railtime.app.core.logging

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.log.ApiLogCategory
import com.railtime.app.domain.model.log.ApiLogRecord
import com.railtime.app.domain.model.log.ApiLogSummary
import com.railtime.app.domain.model.log.ApiLogger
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * API 網路互動日誌管理器（對齊 LensWise / EquityTracker）：
 * - 獨立 Pretty-Print JSON 檔案儲存（避免 SQLite CursorWindow 爆表）。
 * - 列表掃描僅讀取檔頭 2KB 提取摘要，絕不將數百 KB 回應載入記憶體。
 * - 詳情頁透過 [getRawJson] 按需單次讀取。
 */
class ApiLogManager(
    logDir: File,
    preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    maxFiles: Int = DEFAULT_MAX_FILES
) : ApiLogger {

    companion object {
        const val DEFAULT_MAX_FILES = 100
    }

    private val store = JsonLogFileStore(logDir, maxFiles, clockProvider.zoneId)
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }
    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")
    private val displayFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val enabled = AtomicBoolean(true)

    private val _logsFlow = MutableStateFlow<List<ApiLogSummary>>(emptyList())
    val logsFlow: StateFlow<List<ApiLogSummary>> = _logsFlow.asStateFlow()

    val isLoggingEnabled: Boolean
        get() = enabled.get()

    init {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                enabled.set(prefs.isApiLogEnabled)
            }
        }
        reload()
    }

    override fun logInteraction(record: ApiLogRecord) {
        if (!enabled.get()) return
        scope.launch {
            writeSync(record)
        }
    }

    internal fun writeSync(record: ApiLogRecord) {
        val nowInstant = clockProvider.nowInstant()
        val localNow = LocalDateTime.ofInstant(nowInstant, clockProvider.zoneId)
        val normalized = if (record.timestamp.isBlank()) {
            record.copy(timestamp = localNow.format(isoFormatter))
        } else {
            record
        }
        runCatching {
            store.write(
                tag = normalized.category,
                content = json.encodeToString(normalized),
                instant = nowInstant
            )
            _logsFlow.value = loadAllSummaries()
        }
    }

    fun reload() {
        scope.launch {
            _logsFlow.value = loadAllSummaries()
        }
    }

    fun getRawJson(logId: String): String? = store.readFullText(logId)

    suspend fun delete(logId: String) = withContext(Dispatchers.IO) {
        store.delete(logId)
        _logsFlow.value = _logsFlow.value.filterNot { it.id == logId }
    }

    suspend fun clearByCategory(category: ApiLogCategory) = withContext(Dispatchers.IO) {
        if (category == ApiLogCategory.ALL) {
            store.clearAll()
            _logsFlow.value = emptyList()
        } else {
            val targets = _logsFlow.value.filter { it.category == category }.map { it.id }
            store.deleteAll(targets)
            _logsFlow.value = loadAllSummaries()
        }
    }

    private fun loadAllSummaries(): List<ApiLogSummary> {
        return store.listFilesNewestFirst().mapNotNull { file ->
            parseSummaryFromHeader(file)
        }
    }

    internal fun parseSummaryFromHeader(file: File): ApiLogSummary? {
        val snippet = store.readHeaderSnippet(file, maxChars = 2048)
        if (snippet.isBlank()) return null

        val categoryStr = extractString(snippet, "category")
        val title = extractString(snippet, "title")?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val rawTimestamp = extractString(snippet, "timestamp").orEmpty()
        val method = extractString(snippet, "method") ?: "GET"
        val url = extractString(snippet, "url").orEmpty()
        val status = extractInt(snippet, "status") ?: 0
        val durationMs = extractLong(snippet, "durationMs") ?: 0L
        val isSuccess = extractBoolean(snippet, "isSuccess") ?: (status in 200..299)

        val parsedTime = runCatching { LocalDateTime.parse(rawTimestamp, isoFormatter) }.getOrNull()
        val displayTime = parsedTime?.format(displayFormatter)
            ?: displayFormatter.format(Instant.ofEpochMilli(file.lastModified()))
        val millis = parsedTime?.atZone(clockProvider.zoneId)?.toInstant()?.toEpochMilli()
            ?: file.lastModified()

        return ApiLogSummary(
            id = file.name,
            category = ApiLogCategory.fromName(categoryStr),
            title = title,
            method = method,
            url = url,
            status = status,
            durationMs = durationMs,
            isSuccess = isSuccess,
            displayTime = displayTime,
            timestampMillis = millis
        )
    }

    private fun extractString(snippet: String, key: String): String? {
        val regex = """"$key"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex()
        val raw = regex.find(snippet)?.groupValues?.get(1) ?: return null
        return runCatching {
            json.decodeFromString<String>("\"$raw\"")
        }.getOrDefault(raw)
    }

    private fun extractInt(snippet: String, key: String): Int? =
        """"$key"\s*:\s*(-?\d+)""".toRegex().find(snippet)?.groupValues?.get(1)?.toIntOrNull()

    private fun extractLong(snippet: String, key: String): Long? =
        """"$key"\s*:\s*(-?\d+)""".toRegex().find(snippet)?.groupValues?.get(1)?.toLongOrNull()

    private fun extractBoolean(snippet: String, key: String): Boolean? =
        """"$key"\s*:\s*(true|false)""".toRegex().find(snippet)?.groupValues?.get(1)?.toBooleanStrictOrNull()
}
