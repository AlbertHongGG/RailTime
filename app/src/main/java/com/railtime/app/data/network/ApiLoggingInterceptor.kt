package com.railtime.app.data.network

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.ApiLogEntry
import com.railtime.app.domain.repository.ApiLogRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 無鎖零阻塞網路攔截器：
 * 1. 統一注入現代瀏覽器 User-Agent 以確保高鐵官方端點穩定回應。
 * 2. 透過背景協程訂閱偏好設定同步 [AtomicBoolean]，徹底免除 OkHttp 執行緒內的 runBlocking 阻塞。
 */
class RailNetworkInterceptor(
    preferencesRepository: UserPreferencesRepository,
    private val apiLogRepository: ApiLogRepository,
    private val clockProvider: ClockProvider
) : Interceptor {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isLoggingEnabled = AtomicBoolean(false)

    init {
        ioScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                isLoggingEnabled.set(prefs.isApiLogEnabled)
            }
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
            )
            .build()

        if (!isLoggingEnabled.get()) {
            return chain.proceed(request)
        }

        val startMs = System.currentTimeMillis()
        val requestPreview = runCatching {
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            buffer.readUtf8().take(400)
        }.getOrDefault("")

        return try {
            val response = chain.proceed(request)
            val durationMs = System.currentTimeMillis() - startMs
            val responsePreview = runCatching {
                response.peekBody(1024).string().take(600)
            }.getOrDefault("")

            ioScope.launch {
                apiLogRepository.record(
                    ApiLogEntry(
                        timestampMillis = clockProvider.nowInstant().toEpochMilli(),
                        method = request.method,
                        url = request.url.toString(),
                        statusCode = response.code,
                        durationMs = durationMs,
                        requestSummary = requestPreview,
                        responseSummary = responsePreview,
                        isSuccess = response.isSuccessful
                    )
                )
            }
            response
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startMs
            ioScope.launch {
                apiLogRepository.record(
                    ApiLogEntry(
                        timestampMillis = clockProvider.nowInstant().toEpochMilli(),
                        method = request.method,
                        url = request.url.toString(),
                        statusCode = -1,
                        durationMs = durationMs,
                        requestSummary = requestPreview,
                        responseSummary = e.message ?: e::class.java.simpleName,
                        isSuccess = false
                    )
                )
            }
            throw e
        }
    }
}
