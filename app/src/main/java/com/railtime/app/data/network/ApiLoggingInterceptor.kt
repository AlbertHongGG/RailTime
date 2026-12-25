package com.railtime.app.data.network

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.ApiLogEntry
import com.railtime.app.domain.repository.ApiLogRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 統一注入標準瀏覽器 User-Agent，並於使用者開啟除錯模式時自動記錄 API 請求與耗時至 Room。
 */
@Singleton
class RailNetworkInterceptor @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val apiLogRepository: ApiLogRepository,
    private val clockProvider: ClockProvider
) : Interceptor {

    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
            )
            .build()

        val loggingEnabled = runCatching {
            runBlocking { preferencesRepository.getCurrentPreferences().isApiLogEnabled }
        }.getOrDefault(false)

        if (!loggingEnabled) {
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

            logScope.launch {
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
            logScope.launch {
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
