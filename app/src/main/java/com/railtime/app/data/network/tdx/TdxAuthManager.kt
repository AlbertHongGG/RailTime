package com.railtime.app.data.network.tdx

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.network.RailIOException
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.repository.TdxCredentialsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@Serializable
data class TdxTokenResponseDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("expires_in") val expiresInSeconds: Long = 86_400L,
    @SerialName("token_type") val tokenType: String = "Bearer"
)

interface TdxAuthApiService {
    @FormUrlEncoded
    @POST("auth/realms/TDXConnect/protocol/openid-connect/token")
    suspend fun requestToken(
        @Field("grant_type") grantType: String = "client_credentials",
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String
    ): TdxTokenResponseDto
}

/**
 * TDX OAuth 2.0 Token 管理器：
 * - 以 [Mutex] 確保高並發下僅觸發單次換發請求（遵守 TDX `/oauth/token` 每分鐘 20 次上限）。
 * - 持久化 Token 與到期時間，提前 5 分鐘自動刷新，正常情況每天最多換發 1 次。
 */
class TdxAuthManager(
    private val authApiService: TdxAuthApiService,
    private val credentialsRepository: TdxCredentialsRepository,
    private val clockProvider: ClockProvider
) {
    companion object {
        private val REFRESH_BUFFER_MILLIS = TimeUnit.MINUTES.toMillis(5)
    }

    private val mutex = Mutex()

    suspend fun getValidToken(forceRefresh: Boolean = false): Result<String> = mutex.withLock {
        val creds = credentialsRepository.getCurrentCredentials()
        if (!creds.isConfigured) {
            return@withLock Result.failure(RailException(RailError.CredentialsMissing("TDX")))
        }

        val nowMillis = clockProvider.nowInstant().toEpochMilli()
        if (!forceRefresh) {
            val cached = credentialsRepository.getCachedToken()
            if (cached != null && nowMillis < cached.expiresAtEpochMillis - REFRESH_BUFFER_MILLIS) {
                return@withLock Result.success(cached.accessToken)
            }
        }

        fetchAndStoreToken(creds.clientId, creds.clientSecret, markVerified = false)
    }

    suspend fun verifyAndSave(clientId: String, clientSecret: String): Result<Unit> = mutex.withLock {
        val trimmedId = clientId.trim()
        val trimmedSecret = clientSecret.trim()
        if (trimmedId.isBlank() || trimmedSecret.isBlank()) {
            return@withLock Result.failure(
                RailException(RailError.AuthFailed("請完整填寫 Client ID 與 Client Secret"))
            )
        }

        fetchAndStoreToken(trimmedId, trimmedSecret, markVerified = true).map { Unit }
    }

    private suspend fun fetchAndStoreToken(
        clientId: String,
        clientSecret: String,
        markVerified: Boolean
    ): Result<String> {
        return try {
            val response = authApiService.requestToken(
                clientId = clientId,
                clientSecret = clientSecret
            )
            if (response.accessToken.isBlank()) {
                return Result.failure(RailException(RailError.AuthFailed("TDX 未回傳有效的 Access Token")))
            }
            val nowMillis = clockProvider.nowInstant().toEpochMilli()
            val expiresAt = nowMillis + TimeUnit.SECONDS.toMillis(response.expiresInSeconds.coerceAtLeast(60L))
            if (markVerified) {
                credentialsRepository.saveCredentials(
                    clientId = clientId,
                    clientSecret = clientSecret,
                    isVerified = true
                )
            }
            credentialsRepository.saveToken(response.accessToken, expiresAt)
            Result.success(response.accessToken)
        } catch (ce: CancellationException) {
            throw ce
        } catch (he: HttpException) {
            val error = when (he.code()) {
                400, 401, 403 -> RailError.AuthFailed()
                429 -> RailError.RateLimited
                else -> RailError.ServerError("TDX 認證服務暫時異常 (HTTP ${he.code()})")
            }
            Result.failure(RailException(error, he))
        } catch (e: Exception) {
            Result.failure(RailException(e.toRailError(), e))
        }
    }
}

class TdxAuthInterceptor(
    private val authManager: TdxAuthManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val tokenResult = runBlocking { authManager.getValidToken(forceRefresh = false) }
        val token = tokenResult.getOrElse { err ->
            throw RailIOException(err.toRailError(), err)
        }
        val authedRequest = chain.request().newBuilder()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        return chain.proceed(authedRequest)
    }
}

class TdxTokenAuthenticator(
    private val authManager: TdxAuthManager
) : Authenticator {
    companion object {
        private const val RETRY_HEADER = "X-TDX-Auth-Retry"
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.header(RETRY_HEADER) != null) return null
        val refreshed = runBlocking { authManager.getValidToken(forceRefresh = true) }.getOrNull()
            ?: return null
        return response.request.newBuilder()
            .header("Authorization", "Bearer $refreshed")
            .header(RETRY_HEADER, "1")
            .build()
    }
}
