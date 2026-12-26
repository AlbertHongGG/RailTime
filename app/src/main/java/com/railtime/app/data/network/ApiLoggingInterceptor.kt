package com.railtime.app.data.network

import com.railtime.app.core.logging.ApiLogManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.log.ApiLogCategory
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
 * 零阻塞網路日誌攔截器：
 * - 僅於攔截熱路徑擷取原始回應字串，立即將 [Response] 歸還 Retrofit；解析與磁碟寫入交由背景 IO。
 * - 內建敏感資訊強制脫敏（遮蔽 `Authorization`、`client_secret`、`access_token` 等欄位），杜絕憑證外洩。
 * - 不直接相依特定運具站點表，透過 [stationNameResolver] 動態產生可讀標題。
 */
class RailNetworkInterceptor(
    private val apiLogManager: ApiLogManager,
    private val clockProvider: ClockProvider,
    private val json: Json,
    private val stationNameResolver: (RailOperator, String) -> String? = { _, _ -> null }
) : Interceptor {

    companion object {
        private const val MAX_RESPONSE_PEEK_BYTES = 512L * 1024L
        private const val REDACTED = "***REDACTED***"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

        private val SENSITIVE_HEADERS = setOf("authorization", "cookie", "set-cookie", "x-api-key")
        private val SENSITIVE_KEYS = setOf("client_secret", "password", "access_token", "refresh_token")
        private val TRA_OD_REGEX = Regex("/OD/([^/]+)/to/([^/]+)/", RegexOption.IGNORE_CASE)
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
            put("url", url)
            put("method", request.method)
            if (request.headers.size > 0) {
                put(
                    "headers",
                    buildJsonObject {
                        request.headers.forEach { (name, value) ->
                            val safeValue = if (name.lowercase() in SENSITIVE_HEADERS) REDACTED else value
                            put(name, safeValue)
                        }
                    }
                )
            }
            if (formParams.isNotEmpty()) {
                put(
                    "params",
                    buildJsonObject {
                        formParams.forEach { (k, v) ->
                            val safeValue = if (k.lowercase() in SENSITIVE_KEYS) REDACTED else v
                            put(k, safeValue)
                        }
                    }
                )
            } else if (rawBody.isNotBlank()) {
                put("body", parseAndRedactJsonOrString(rawBody))
            }
        }

        return try {
            val response = chain.proceed(request)
            val durationMs = System.currentTimeMillis() - startMs
            val bodyPreview = runCatching {
                response.peekBody(MAX_RESPONSE_PEEK_BYTES).string()
            }.getOrDefault("")
            val safeResponseBody = if (category == ApiLogCategory.TDX_AUTH || containsSensitiveJsonKey(bodyPreview)) {
                redactResponseBody(bodyPreview)
            } else {
                bodyPreview
            }

            apiLogManager.logRawInteraction(
                category = category,
                title = title,
                timestamp = timestamp,
                method = request.method,
                url = url,
                status = response.code,
                durationMs = durationMs,
                isSuccess = response.isSuccessful,
                request = requestElement,
                rawResponseBody = safeResponseBody
            )
            response
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startMs
            val errorMsg = e.message ?: e::class.java.simpleName
            apiLogManager.logRawInteraction(
                category = category,
                title = title,
                timestamp = timestamp,
                method = request.method,
                url = url,
                status = 0,
                durationMs = durationMs,
                isSuccess = false,
                error = errorMsg,
                request = requestElement,
                rawResponseBody = """{"error":${JsonPrimitive(errorMsg)}}"""
            )
            throw e
        }
    }

    internal fun classifyCategory(url: String): ApiLogCategory = when {
        url.contains("thsrc.com.tw", ignoreCase = true) -> ApiLogCategory.THSR
        url.contains("tdx.transportdata.tw/auth/", ignoreCase = true) -> ApiLogCategory.TDX_AUTH
        url.contains("/Rail/TRA/", ignoreCase = true) -> ApiLogCategory.TRA
        else -> ApiLogCategory.OTHER
    }

    private fun buildReadableTitle(
        category: ApiLogCategory,
        url: String,
        formParams: Map<String, String>
    ): String = when (category) {
        ApiLogCategory.THSR -> {
            if (url.contains("/TimeTable/Search", ignoreCase = true)) {
                val startCode = formParams["StartStation"]
                val endCode = formParams["EndStation"]
                val startName = startCode?.let { stationNameResolver(RailOperator.THSR, it) ?: it }
                val endName = endCode?.let { stationNameResolver(RailOperator.THSR, it) ?: it }
                if (!startName.isNullOrBlank() && !endName.isNullOrBlank()) {
                    "高鐵 · $startName → $endName"
                } else {
                    "高鐵 · 時刻表"
                }
            } else {
                "高鐵 · API"
            }
        }

        ApiLogCategory.TRA -> {
            val match = TRA_OD_REGEX.find(url)
            when {
                match != null -> {
                    val startCode = match.groupValues[1]
                    val endCode = match.groupValues[2]
                    val startName = stationNameResolver(RailOperator.TRA, startCode) ?: startCode
                    val endName = stationNameResolver(RailOperator.TRA, endCode) ?: endCode
                    val suffix = if (url.contains("ODFare", ignoreCase = true)) "票價" else "時刻表"
                    "台鐵 · $startName → $endName ($suffix)"
                }
                url.contains("DailyTrainTimetable/TrainDate/", ignoreCase = true) -> {
                    "台鐵 · 車次停靠明細"
                }
                else -> "台鐵 · TDX"
            }
        }

        ApiLogCategory.TDX_AUTH -> "TDX · OAuth Token"
        else -> url.substringAfter("://").substringAfter('/').substringBefore('?').ifBlank { "API Request" }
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

    private fun containsSensitiveJsonKey(raw: String): Boolean =
        SENSITIVE_KEYS.any { raw.contains("\"$it\"", ignoreCase = true) }

    private fun redactResponseBody(raw: String): String {
        val parsed = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: return REDACTED
        return redactJsonElement(parsed).toString()
    }

    private fun parseAndRedactJsonOrString(raw: String): JsonElement {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JsonObject(emptyMap())
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching { redactJsonElement(json.parseToJsonElement(trimmed)) }
                .getOrElse { JsonPrimitive(REDACTED) }
        } else {
            JsonPrimitive(trimmed)
        }
    }

    private fun redactJsonElement(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> buildJsonObject {
            element.forEach { (key, value) ->
                if (key.lowercase() in SENSITIVE_KEYS) {
                    put(key, REDACTED)
                } else {
                    put(key, redactJsonElement(value))
                }
            }
        }
        else -> element
    }
}
