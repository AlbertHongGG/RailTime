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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 高效能 API 網路互動日誌管理器（對齊 LensWise / EquityTracker）：
 * - 獨立 Pretty-Print JSON 檔案儲存（避免 SQLite CursorWindow 爆表）。
 * - 支援 [logRawInteraction]：原始回應字串於背景 [Dispatchers.IO] 解析與寫檔，絕不阻塞 OkHttp 熱路徑。
 * - 寫入完成採記憶體增量 Prepend 更新列表，免除每次查詢全目錄重掃。
 * - 檔頭摘要解析之正則表達式皆為預編譯常數。
 */
class ApiLogManager(
    logDir: File,
    preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    private val maxFiles: Int = DEFAULT_MAX_FILES
) : ApiLogger {

    companion object {
        const val DEFAULT_MAX_FILES = 100

        private val REGEX_CATEGORY = """"category"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex()
        private val REGEX_TITLE = """"title"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex()
        private val REGEX_TIMESTAMP = """"timestamp"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex()
        private val REGEX_METHOD = """"method"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex()
        private val REGEX_URL = """"url"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex()
        private val REGEX_STATUS = """"status"\s*:\s*(-?\d+)""".toRegex()
        private val REGEX_DURATION = """"durationMs"\s*:\s*(-?\d+)""".toRegex()
        private val REGEX_SUCCESS = """"isSuccess"\s*:\s*(true|false)""".toRegex()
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

    /**
     * 非同步記錄原始網路回應：
     * 原始字串的 JSON 解析完全在背景 [Dispatchers.IO] 執行，零阻塞 Retrofit 回應交付。
     */
    fun logRawInteraction(
        category: ApiLogCategory,
        title: String,
        timestamp: String,
        method: String,
        url: String,
        status: Int,
        durationMs: Long,
        isSuccess: Boolean,
        error: String? = null,
        request: JsonElement?,
        rawResponseBody: String
    ) {
        if (!enabled.get()) return
        scope.launch {
            val responseElement = parseJsonOrString(rawResponseBody)
            writeSync(
                ApiLogRecord(
                    category = category.name,
                    title = title,
                    timestamp = timestamp,
                    method = method,
                    url = url,
                    status = status,
                    durationMs = durationMs,
                    isSuccess = isSuccess,
                    error = error,
                    request = request,
                    response = responseElement
                )
            )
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
            val writtenFile = store.write(
                tag = normalized.category,
                content = json.encodeToString(normalized),
                instant = nowInstant
            )
            val parsedTime = runCatching { LocalDateTime.parse(normalized.timestamp, isoFormatter) }.getOrNull()
            val displayTime = parsedTime?.format(displayFormatter) ?: localNow.format(displayFormatter)
            val millis = parsedTime?.atZone(clockProvider.zoneId)?.toInstant()?.toEpochMilli()
                ?: nowInstant.toEpochMilli()

            val newSummary = ApiLogSummary(
                id = writtenFile.name,
                category = ApiLogCategory.fromName(normalized.category),
                title = normalized.title.ifBlank { writtenFile.nameWithoutExtension },
                method = normalized.method,
                url = normalized.url,
                status = normalized.status,
                durationMs = normalized.durationMs,
                isSuccess = normalized.isSuccess,
                displayTime = displayTime,
                timestampMillis = millis
            )
            _logsFlow.update { current ->
                (listOf(newSummary) + current).take(maxFiles)
            }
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
        _logsFlow.update { list -> list.filterNot { it.id == logId } }
    }

    suspend fun clearByCategory(category: ApiLogCategory) = withContext(Dispatchers.IO) {
        if (category == ApiLogCategory.ALL) {
            store.clearAll()
            _logsFlow.value = emptyList()
        } else {
            val targets = _logsFlow.value.filter { it.category == category }.map { it.id }
            store.deleteAll(targets)
            _logsFlow.update { list -> list.filterNot { it.category == category } }
        }
    }

    private fun parseJsonOrString(raw: String): JsonElement {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JsonObject(emptyMap())
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching { json.parseToJsonElement(trimmed) }.getOrElse { JsonPrimitive(trimmed) }
        } else {
            JsonPrimitive(trimmed)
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

        val categoryStr = extractString(snippet, REGEX_CATEGORY)
        val title = extractString(snippet, REGEX_TITLE)?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val rawTimestamp = extractString(snippet, REGEX_TIMESTAMP).orEmpty()
        val method = extractString(snippet, REGEX_METHOD) ?: "GET"
        val url = extractString(snippet, REGEX_URL).orEmpty()
        val status = REGEX_STATUS.find(snippet)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val durationMs = REGEX_DURATION.find(snippet)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val isSuccess = REGEX_SUCCESS.find(snippet)?.groupValues?.get(1)?.toBooleanStrictOrNull()
            ?: (status in 200..299)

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

    private fun extractString(snippet: String, regex: Regex): String? {
        val raw = regex.find(snippet)?.groupValues?.get(1) ?: return null
        return runCatching {
            json.decodeFromString<String>("\"$raw\"")
        }.getOrDefault(raw)
    }
}
