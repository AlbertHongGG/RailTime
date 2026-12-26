package com.railtime.app.data.network.tdx

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.CachedAuthToken
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.TdxCredentials
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.repository.TdxCredentialsRepository
import com.railtime.app.data.network.RailIOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

class TdxAuthManagerTest {

    private var nowEpochMillis = 1_700_000_000_000L
    private val clock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
        override fun nowInstant(): Instant = Instant.ofEpochMilli(nowEpochMillis)
    }

    private class FakeTdxCredentialsRepository : TdxCredentialsRepository {
        private val credsFlow = MutableStateFlow(TdxCredentials())
        private var token: CachedAuthToken? = null

        override val credentials: Flow<TdxCredentials> = credsFlow
        override suspend fun getCurrentCredentials(): TdxCredentials = credsFlow.value
        override suspend fun getCachedToken(): CachedAuthToken? = token

        override suspend fun saveCredentials(clientId: String, clientSecret: String, isVerified: Boolean) {
            credsFlow.value = TdxCredentials(clientId, clientSecret, isVerified)
        }

        override suspend fun saveToken(token: String, expiresAtEpochMillis: Long) {
            this.token = CachedAuthToken(token, expiresAtEpochMillis)
        }

        override suspend fun clearToken() {
            token = null
        }

        override suspend fun clearCredentials() {
            credsFlow.value = TdxCredentials()
            token = null
        }
    }

    @Test
    fun `returns CredentialsMissing when credentials are empty`() = runTest {
        val fakeApi = object : TdxAuthApiService {
            override suspend fun requestToken(grantType: String, clientId: String, clientSecret: String) =
                TdxTokenResponseDto("tok", 3600)
        }
        val manager = TdxAuthManager(fakeApi, FakeTdxCredentialsRepository(), clock)

        val result = manager.getValidToken()
        assertTrue(result.isFailure)
        val err = (result.exceptionOrNull() as RailException).error
        assertTrue(err is RailError.CredentialsMissing)
    }

    @Test
    fun `verifyAndSave persists token and subsequent getValidToken reuses cached token until near expiry`() = runTest {
        val calls = AtomicInteger(0)
        val fakeApi = object : TdxAuthApiService {
            override suspend fun requestToken(grantType: String, clientId: String, clientSecret: String): TdxTokenResponseDto {
                val n = calls.incrementAndGet()
                return TdxTokenResponseDto("token_$n", expiresInSeconds = 3600L)
            }
        }
        val repo = FakeTdxCredentialsRepository()
        val manager = TdxAuthManager(fakeApi, repo, clock)

        assertTrue(manager.verifyAndSave("my-id", "my-secret").isSuccess)
        assertEquals(1, calls.get())
        assertTrue(repo.getCurrentCredentials().isVerified)

        // Within validity window -> reuses cached token (0 extra network calls)
        assertEquals("token_1", manager.getValidToken().getOrThrow())
        assertEquals(1, calls.get())

        // Advance time to within 5-minute refresh buffer -> refreshes token
        nowEpochMillis += 3_400_000L
        assertEquals("token_2", manager.getValidToken().getOrThrow())
        assertEquals(2, calls.get())
    }

    @Test
    fun `TdxAuthInterceptor delivers RailIOException through OkHttp async enqueue without crashing`() = runTest {
        val fakeApi = object : TdxAuthApiService {
            override suspend fun requestToken(grantType: String, clientId: String, clientSecret: String) =
                TdxTokenResponseDto("tok", 3600)
        }
        val manager = TdxAuthManager(fakeApi, FakeTdxCredentialsRepository(), clock)
        val client = OkHttpClient.Builder()
            .addInterceptor(TdxAuthInterceptor(manager))
            .build()

        val failureDeferred = CompletableDeferred<IOException>()
        val request = Request.Builder()
            .url("https://tdx.transportdata.tw/api/basic/v3/Rail/TRA/DailyTrainTimetable/OD/1000/to/4400/2026-12-26")
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                failureDeferred.complete(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.close()
                failureDeferred.completeExceptionally(AssertionError("Expected failure when credentials missing"))
            }
        })

        val thrown = failureDeferred.await()
        assertTrue(thrown is RailIOException)
        assertTrue(thrown.toRailError() is RailError.CredentialsMissing)
    }
}
