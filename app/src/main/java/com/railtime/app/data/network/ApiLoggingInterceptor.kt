package com.railtime.app.data.network

import com.railtime.app.core.logging.ApiLogManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.provider.thsr.ThsrStationCatalog
import com.railtime.app.domain.model.log.ApiLogCategory
import com.railtime.app.domain.model.log.ApiLogRecord
import com.railtime.app.domain.model.log.RailLogger
import com.railtime.app.domain.model.log.SystemLogSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 無鎖結構化網路日誌攔截器：
 * - 自動解析 form-urlencoded 參數為易讀 JSON 物件。
 * - 自動將回應 JSON 嵌入為真實 [JsonElement]（上限 512 KB 防 OOM）。
 * - 自動產生可讀標題（例如 `高鐵時刻表 (台北 → 台南)`）。
 */
class RailNetworkInterceptor(
    private val apiLogManager: ApiLogManager,
    private val railLogger: RailLogger,
    private val clockProvider: ClockProvider,
    private val json: Json
) : Interceptor {

    companion object {
        private const val MAX_RESPONSE_PEEK_BYTES = 512L * 1024L
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
    }

    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("User-Agent", USER_AGENT)
            .build()

        if (!apiLogManager.isLoggingEnabled) {
            return chain.proceed(request)
        }

        val startMs = System.currentTimeMillis()
        val nowInstant = clockProvider.nowInstant()
        val timestamp = LocalDateTime.ofInstant(nowInstant, clockProvider.zoneId).format(isoFormatter)
        val url = request.url.toString()
        val category = classifyCategory(url)
        val rawBody = readRequestBody(request)
        val formParams = parseFormParams(rawBody)
        val title = buildReadableTitle(category, url, formParams)

        val requestElement = buildJsonObject {
            put("method", request.method)
            put("url", url)
            if (request.headers.size > 0) {
                put(
                    "headers",
                    buildJsonObject {
                        request.headers.forEach { (name, value) ->
                            put(name, value)
                        }
                    }
                )
            }
            if (formParams.isNotEmpty()) {
                put(
                    "params",
                    buildJsonObject {
                        formParams.forEach { (k, v) -> put(k, v) }
                    }
                )
            } else if (rawBody.isNotBlank()) {
                put("body", parseJsonOrString(rawBody))
            }
        }

        return try {
            val response = chain.proceed(request)
            val durationMs = System.currentTimeMillis() - startMs
            val bodyPreview = runCatching {
                response.peekBody(MAX_RESPONSE_PEEK_BYTES).string()
            }.getOrDefault("")

            apiLogManager.logInteraction(
                ApiLogRecord(
                    category = category.name,
                    title = title,
                    timestamp = timestamp,
                    method = request.method,
                    url = url,
                    status = response.code,
                    durationMs = durationMs,
                    isSuccess = response.isSuccessful,
                    request = requestElement,
                    response = parseJsonOrString(bodyPreview)
                )
            )
            response
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startMs
            val errorMsg = e.message ?: e::class.java.simpleName
            apiLogManager.logInteraction(
                ApiLogRecord(
                    category = category.name,
                    title = title,
                    timestamp = timestamp,
                    method = request.method,
                    url = url,
                    status = 0,
                    durationMs = durationMs,
                    isSuccess = false,
                    error = errorMsg,
                    request = requestElement,
                    response = buildJsonObject { put("error", errorMsg) }
                )
            )
            railLogger.error(SystemLogSource.NETWORK, "$title 連線失敗：$errorMsg")
            throw e
        }
    }

    private fun classifyCategory(url: String): ApiLogCategory = when {
        url.contains("thsrc.com.tw", ignoreCase = true) -> ApiLogCategory.THSR
        else -> ApiLogCategory.OTHER
    }

    private fun buildReadableTitle(
        category: ApiLogCategory,
        url: String,
        formParams: Map<String, String>
    ): String {
        if (category == ApiLogCategory.THSR && url.contains("/TimeTable/Search", ignoreCase = true)) {
            val startCode = formParams["StartStation"]
            val endCode = formParams["EndStation"]
            val startName = startCode?.let { ThsrStationCatalog.findByCode(it)?.nameZh ?: it }
            val endName = endCode?.let { ThsrStationCatalog.findByCode(it)?.nameZh ?: it }
            if (!startName.isNullOrBlank() && !endName.isNullOrBlank()) {
                return "高鐵時刻表 ($startName → $endName)"
            }
            return "高鐵時刻表查詢"
        }
        return url.substringAfter("://").substringAfter('/').substringBefore('?').ifBlank { "API Request" }
    }

    private fun readRequestBody(request: Request): String = runCatching {
        val body = request.body ?: return ""
        val buffer = Buffer()
        body.writeTo(buffer)
        buffer.readUtf8()
    }.getOrDefault("")

    private fun parseFormParams(rawBody: String): Map<String, String> {
        if (rawBody.isBlank() || !rawBody.contains("=")) return emptyMap()
        if (rawBody.trimStart().startsWith("{") || rawBody.trimStart().startsWith("[")) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawBody.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = decodeUrl(pair.substring(0, idx))
                val value = decodeUrl(pair.substring(idx + 1))
                if (value.isNotBlank()) {
                    result[key] = value
                }
            }
        }
        return result
    }

    private fun decodeUrl(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

    private fun parseJsonOrString(raw: String): JsonElement {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JsonObject(emptyMap())
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching { json.parseToJsonElement(trimmed) }.getOrElse { JsonPrimitive(trimmed) }
        } else {
            JsonPrimitive(trimmed)
        }
    }
}
